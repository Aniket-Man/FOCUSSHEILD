package com.example

import android.app.UiAutomation
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.data.model.SessionMode
import com.example.feature.session.engine.FocusSessionManager
import com.example.feature.youtube.overlay.YouTubeHomeFeedOverlayManager
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StudyModeDeviceTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val automation = inst.getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)
    private val app = inst.targetContext.applicationContext as FocusShieldApp
    private val manager = FocusSessionManager.instance

    private fun cmd(s: String): String = ParcelFileDescriptor.AutoCloseInputStream(
        automation.executeShellCommand(s)
    ).bufferedReader().use { it.readText() }
    private fun waitFor(label: String, ms: Long = 16000, condition: () -> Boolean) {
        val until = SystemClock.elapsedRealtime() + ms
        do {
            if (condition()) { println("STUDY PASS: $label"); return }
            SystemClock.sleep(250)
        } while (SystemClock.elapsedRealtime() < until)
        fail("$label failed; focus logs: ${logs().takeLast(4500)}")
    }
    private fun logs() = cmd("logcat -d -s FocusAccessibility YouTubeOverlayManager")
    private fun launch(screen: String, fresh: Boolean = false) {
        val option = if (fresh) "-S " else ""
        val result = cmd("am start ${option}-W -n com.google.android.youtube/.ScenarioActivity --es screen $screen")
        assertFalse(result, result.contains("Error"))
    }
    private fun hasTitle(title: String): Boolean =
        automation.rootInActiveWindow?.findAccessibilityNodeInfosByText(title)?.isNotEmpty() == true
    private fun screenContains(text: String, forMs: Long): Boolean {
        val deadline = SystemClock.elapsedRealtime() + forMs
        do {
            if (hasTitle(text)) return true
            SystemClock.sleep(500)
        } while (SystemClock.elapsedRealtime() < deadline)
        return false
    }
    private fun clickTextOrDescription(root: android.view.accessibility.AccessibilityNodeInfo?, token: String): Boolean {
        if (root == null) return false
        if (root.text?.toString()?.equals(token,true) == true ||
            root.contentDescription?.toString()?.equals(token,true) == true) {
            val bounds = android.graphics.Rect()
            root.getBoundsInScreen(bounds)
            if (!bounds.isEmpty) {
                cmd("input tap ${bounds.centerX()} ${bounds.centerY()}")
                return true
            }
        }
        return (0 until root.childCount).any { clickTextOrDescription(root.getChild(it), token) }
    }
    private fun openRealVideo(id: String) {
        val yt = "com.google.android.youtube"
        val output = cmd("am start -W -a android.intent.action.VIEW -d vnd.youtube:$id -p $yt")
        println("STUDY official native video intent: " + output.replace('\n',' '))
        SystemClock.sleep(3000)
        if (automation.rootInActiveWindow?.packageName?.toString() != yt || output.contains("Error")) {
            cmd("monkey -p $yt -c android.intent.category.LAUNCHER 1")
            SystemClock.sleep(4000)
            if (clickTextOrDescription(automation.rootInActiveWindow,"Search")) {
                SystemClock.sleep(1500)
                val query = if (id == "fNk_zzaMoSs") "3Blue1Brown%sEssence%sof%scalculus" else "Me%sat%sthe%szoo"
                cmd("input text $query")
                cmd("input keyevent KEYCODE_ENTER")
                SystemClock.sleep(8000)
                val term = if (id == "fNk_zzaMoSs") "Essence of calculus" else "Me at the zoo"
                automation.rootInActiveWindow?.findAccessibilityNodeInfosByText(term)?.firstOrNull()?.let {
                    val r = android.graphics.Rect()
                    it.getBoundsInScreen(r)
                    if (!r.isEmpty) cmd("input tap ${r.centerX()} ${r.centerY()}")
                }
            }
        }
    }
    private fun denyOptionalYouTubeNotifications() {
        cmd("pm revoke com.google.android.youtube android.permission.POST_NOTIFICATIONS")
        cmd("pm set-permission-flags com.google.android.youtube android.permission.POST_NOTIFICATIONS user-set")
        val root = automation.rootInActiveWindow
        val buttons = listOf("com.google.android.permissioncontroller", "com.android.permissioncontroller").flatMap {
            root?.findAccessibilityNodeInfosByViewId("$it:id/permission_deny_button").orEmpty()
        }
        buttons.firstOrNull()?.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK)
    }

    private fun enableProtection() {
        val service = "${app.packageName}/com.example.core.accessibility.FocusAccessibilityService"
        cmd("settings put secure enabled_accessibility_services $service")
        cmd("settings put secure accessibility_enabled 1")
        cmd("appops set ${app.packageName} SYSTEM_ALERT_WINDOW allow")
        waitFor("FocusShield AccessibilityService bound") {
            logs().contains("FocusAccessibilityService connected safely and is active")
        }
    }

    @Test fun studyModeFixture() {
        enableProtection()
        runBlocking {
            app.studyChannelRepository.addChannel("Fixture Study Academy", "@FixtureStudyAcademy").getOrThrow()
            app.studyChannelRepository.refreshApprovedCache()
        }
        manager.startSession(mode=SessionMode.TIMER, subject="Native study-mode test",
            isStudyChannels=true, isAppBlocking=true).getOrThrow()
        val failures = mutableListOf<String>()
        fun scenario(name: String, verify: () -> Unit) {
            try { verify() } catch (t: AssertionError) {
                println("STUDY FAIL: $name: ${t.message}")
                failures.add(name)
            }
        }
        try {
            scenario("Home feed and overlay") {
                launch("home")
                waitFor("fixture Home feed is exposed to Android accessibility") {
                    com.example.feature.youtube.engine.YouTubeNodeExtractor.isHomeFeed(automation.rootInActiveWindow)
                }
                waitFor("Home feed shows Study Mode search prompt") { YouTubeHomeFeedOverlayManager.isShowing }
            }
            scenario("stationary Home break transition") {
                // The YouTube activity remains on exactly the same Home screen throughout.
                assertNotNull("Start break while YouTube Home is visible", manager.startBreak(1))
                waitFor("Home prompt hides without a YouTube tap when a break starts") {
                    !YouTubeHomeFeedOverlayManager.isShowing
                }
                assertNotNull("End break while YouTube Home is visible", manager.endBreakEarly())
                waitFor("Home prompt restores without reopening or tapping YouTube after a break") {
                    YouTubeHomeFeedOverlayManager.isShowing
                }
            }
            scenario("approved channel") {
                launch("approved")
                waitFor("approved lecture is visible without Home prompt") {
                    hasTitle("Fixture Algebra Lecture") && !YouTubeHomeFeedOverlayManager.isShowing
                }
                SystemClock.sleep(3500)
                assertTrue("Approved lecture should stay open", hasTitle("Fixture Algebra Lecture"))
                assertFalse(logs().contains("[BLOCK_UNAPPROVED_CHANNEL]"))
            }
            scenario("unapproved channel") {
                launch("unapproved")
                waitFor("unapproved lecture triggers native block") { logs().contains("[BLOCK_UNAPPROVED_CHANNEL]") }
                waitFor("unapproved lecture is dismissed") { !hasTitle("Fixture Entertainment Clip") }
            }
            SystemClock.sleep(3800)
            scenario("Shorts") {
                launch("shorts")
                waitFor("Shorts playback triggers native block") { logs().contains("[BLOCK_SHORTS]") }
                waitFor("Shorts playback is dismissed") { !hasTitle("Fixture Vertical Short") }
            }
            SystemClock.sleep(3800)
            scenario("manual break and resume") {
                assertNotNull("Manual break started", manager.startBreak(1))
                launch("unapproved")
                waitFor("unapproved lecture is available on break") { hasTitle("Fixture Entertainment Clip") && !YouTubeHomeFeedOverlayManager.isShowing }
                SystemClock.sleep(3000)
                assertTrue("Unapproved lecture stays open on break", hasTitle("Fixture Entertainment Clip"))
                assertNotNull("Manual break ended", manager.endBreakEarly())
                assertNull("Session no longer on break", manager.activeSession.value?.manualBreak)
                val oldViolations = logs().lineSequence().count { it.contains("violation detected [BLOCK_UNAPPROVED_CHANNEL]") }
                launch("unapproved", fresh=true)
                waitFor("return from break restores unapproved-channel blocking") {
                    logs().lineSequence().count { it.contains("violation detected [BLOCK_UNAPPROVED_CHANNEL]") } > oldViolations
                }
                waitFor("unapproved video is dismissed after the break") { !hasTitle("Fixture Entertainment Clip") }
                SystemClock.sleep(4000)
                launch("home", fresh=true)
                waitFor("fixture Home tree returns after exiting the blocked video") {
                    com.example.feature.youtube.engine.YouTubeNodeExtractor.isHomeFeed(automation.rootInActiveWindow)
                }
                waitFor("Home prompt returns on a fresh Home visit after break") { YouTubeHomeFeedOverlayManager.isShowing }
            }
        } finally {
            manager.endSession()
        }
        scenario("session end") {
            waitFor("ending the session removes the Home prompt") { !YouTubeHomeFeedOverlayManager.isShowing }
            launch("unapproved")
            waitFor("unapproved lecture is available outside the session") { hasTitle("Fixture Entertainment Clip") }
            SystemClock.sleep(3000)
            assertTrue("Outside-session playback stays open", hasTitle("Fixture Entertainment Clip"))
        }
        assertTrue("Failed scenarios: $failures", failures.isEmpty())
    }

    @Test fun realYouTubeGuest() {
        val yt = "com.google.android.youtube"
        org.junit.Assume.assumeTrue("Official YouTube app not installed in this Play image",
            cmd("pm path $yt").contains("package:"))
        cmd("dumpsys package $yt").lineSequence().firstOrNull { it.contains("versionName=") }?.let { println("STUDY real YouTube " + it.trim()) }
        enableProtection()
        denyOptionalYouTubeNotifications()
        cmd("monkey -p $yt -c android.intent.category.LAUNCHER 1")
        SystemClock.sleep(12000)
        denyOptionalYouTubeNotifications()
        SystemClock.sleep(3000)
        val nodes = automation.rootInActiveWindow
        val snippets = mutableListOf<String>()
        fun collect(n: android.view.accessibility.AccessibilityNodeInfo?, depth: Int) {
            if (n == null || depth > 16 || snippets.size > 30) return
            n.text?.toString()?.takeIf { it.isNotBlank() }?.let { snippets.add(it) }
            n.contentDescription?.toString()?.takeIf { it.isNotBlank() }?.let { snippets.add(it) }
            (0 until n.childCount).forEach { collect(n.getChild(it), depth + 1) }
        }
        collect(nodes, 0)
        println("STUDY official guest surface: " + snippets.joinToString(" / "))
        val hasHomeFeed = nodes?.findAccessibilityNodeInfosByViewId("$yt:id/home_feed")?.isNotEmpty() == true
        if (!hasHomeFeed) println("STUDY UNVERIFIED: official Home feed does not appear signed out")
        openRealVideo("jNQXAC9IVRw")
        val unapprovedVisibleOutside = screenContains("Me at the zoo", 33000)
        println("STUDY official unapproved title visible before session: $unapprovedVisibleOutside")
        openRealVideo("fNk_zzaMoSs")
        val playsOutsideStudy = screenContains("Essence of calculus", 26000) || screenContains("3Blue1Brown", 5000)
        if (!playsOutsideStudy) {
            snippets.clear()
            collect(automation.rootInActiveWindow, 0)
            println("STUDY official app before Study Mode, after public lecture link: " + snippets.joinToString(" / "))
        }
        org.junit.Assume.assumeTrue("Official app cannot expose the public lecture before Study Mode is enabled", playsOutsideStudy)
        println("STUDY PASS: official app opens a public lecture before the session")
        runBlocking {
            app.studyChannelRepository.addChannel("3Blue1Brown", "@3blue1brown")
            app.studyChannelRepository.refreshApprovedCache()
        }
        manager.startSession(mode=SessionMode.TIMER, subject="Native YouTube guest test",
            isStudyChannels=true, isAppBlocking=true).getOrThrow()
        try {
            if (hasHomeFeed) {
                cmd("input keyevent KEYCODE_BACK")
                cmd("monkey -p $yt -c android.intent.category.LAUNCHER 1")
                waitFor("official YouTube Home displays the Study Mode prompt", 22000) { YouTubeHomeFeedOverlayManager.isShowing }
            }
            openRealVideo("fNk_zzaMoSs")
            waitFor("official YouTube approved lecture opens", 45000) {
                !YouTubeHomeFeedOverlayManager.isShowing &&
                    (hasTitle("Essence of calculus") || hasTitle("3Blue1Brown"))
            }
            SystemClock.sleep(4000)
            assertFalse("Approved lecture must not be blocked", logs().contains("[BLOCK_UNAPPROVED_CHANNEL]"))
            openRealVideo("jNQXAC9IVRw")
            var unapprovedVisibleDuring = false
            val deadline = SystemClock.elapsedRealtime() + 35000
            while (SystemClock.elapsedRealtime() < deadline && !logs().contains("violation detected [BLOCK_UNAPPROVED_CHANNEL]")) {
                if (hasTitle("Me at the zoo")) unapprovedVisibleDuring = true
                SystemClock.sleep(500)
            }
            val denied = logs().contains("violation detected [BLOCK_UNAPPROVED_CHANNEL]")
            snippets.clear()
            collect(automation.rootInActiveWindow, 0)
            println("STUDY official post-switch surface: " + snippets.joinToString(" / "))
            println("STUDY official unapproved: before=$unapprovedVisibleOutside during=$unapprovedVisibleDuring blocked=$denied visibleAtEnd=${hasTitle("Me at the zoo")}")
            org.junit.Assume.assumeTrue("Unapproved control video never loaded and no block verdict was observed", denied || (unapprovedVisibleOutside && unapprovedVisibleDuring))
            assertTrue("Unapproved video loaded during Study Mode but wasn't blocked", denied)
            waitFor("official YouTube unapproved video is dismissed") { !hasTitle("Me at the zoo") }
        } finally {
            manager.endSession()
        }
        waitFor("ending the session clears the official YouTube overlay") { !YouTubeHomeFeedOverlayManager.isShowing }
    }

}
