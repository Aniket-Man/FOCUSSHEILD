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


    private val engine get() = com.example.feature.youtube.engine.YouTubeNodeExtractor
    private val yt = "com.google.android.youtube"
    private fun activeYoutubeRoot() = automation.rootInActiveWindow
        ?.takeIf { it.packageName?.toString() == yt }

    private fun launchLiveVideo(id: String, fresh: Boolean) {
        val flag = if (fresh) "-S " else ""
        val result = cmd("am start ${flag}-W -a android.intent.action.VIEW -d vnd.youtube:$id -p $yt")
        println("LIVE launching $id fresh=$fresh :: " + result.replace('\n', ' '))
    }

    private fun playerHas(title: String): Boolean {
        val root = activeYoutubeRoot() ?: return false
        if (!engine.detectWatchPage(root) || engine.detectShorts(root, null)) return false
        val actual = engine.extractWatchHeaderTitle(root) ?: engine.extractVideoTitle(root) ?: return false
        return actual.contains(title, ignoreCase=true)
    }

    private fun waitCondition(milliseconds: Long, condition: () -> Boolean): Boolean {
        val until = SystemClock.elapsedRealtime() + milliseconds
        do {
            if (condition()) return true
            SystemClock.sleep(400)
        } while (SystemClock.elapsedRealtime() < until)
        return false
    }

    private fun dumpSurface() {
        val root = automation.rootInActiveWindow ?: return
        val rows = mutableListOf<String>()
        fun scan(node: android.view.accessibility.AccessibilityNodeInfo?, depth: Int) {
            if (node == null || depth > 20 || rows.size >= 25) return
            val text = node.text?.toString() ?: node.contentDescription?.toString()
            if (!text.isNullOrBlank()) rows.add(text.take(140))
            for (i in 0 until node.childCount) scan(node.getChild(i), depth+1)
        }
        scan(root, 0)
        println("LIVE surface package=" + root.packageName + " player=" + engine.detectWatchPage(root) + " :: " + rows.joinToString(" / "))
    }

    @Test fun realYouTubeGuest() {
        assertTrue("Official YouTube APK is installed", cmd("pm path $yt").contains("package:"))
        println("LIVE version " + cmd("dumpsys package $yt").lineSequence().firstOrNull { it.contains("versionName=") }?.trim())
        cmd("pm revoke $yt android.permission.POST_NOTIFICATIONS")
        cmd("pm set-permission-flags $yt android.permission.POST_NOTIFICATIONS user-set")
        cmd("monkey -p $yt -c android.intent.category.LAUNCHER 1")
        SystemClock.sleep(5000)
        denyOptionalYouTubeNotifications()
        enableProtection()


        // Use the official Play Store update only, without touching any account on the emulator.
        launchLiveVideo("WUvTyaaNkzM", fresh=true)
        if (waitCondition(7000) { hasTitle("Update your app") }) {
            println("LIVE bundled YouTube requests a required update")
            if (clickTextOrDescription(automation.rootInActiveWindow, "UPDATE")) {
                SystemClock.sleep(3500)
                dumpSurface()
                val root = automation.rootInActiveWindow
                if (root?.packageName?.toString() == "com.android.vending" &&
                    clickTextOrDescription(root, "Update")
                ) {
                    waitCondition(50000) { hasTitle("Open") }
                }
                println("LIVE version after Play Store attempt " + cmd("dumpsys package $yt").lineSequence().firstOrNull { it.contains("versionName=") }?.trim())
            }
            cmd("am force-stop $yt")
            cmd("monkey -p $yt -c android.intent.category.LAUNCHER 1")
            SystemClock.sleep(6000)
        }

        val approved = "WUvTyaaNkzM"
        val approvedTitle = "The essence of calculus"
        val unapproved = "jNQXAC9IVRw"
        val unapprovedTitle = "Me at the zoo"
        val failures = mutableListOf<String>()

        fun verify(name: String, prerequisite: Boolean = true, test: () -> Boolean) {
            if (!prerequisite) {
                println("LIVE UNVERIFIED: $name (baseline screen never reached the official player)")
            } else if (test()) {
                println("LIVE PASS: $name")
            } else {
                failures.add(name)
                println("LIVE FAIL: $name")
                dumpSurface()
            }
        }

        val homeAvailable = engine.isHomeFeed(activeYoutubeRoot())
        println("LIVE baseline Home feed available=$homeAvailable")
        launchLiveVideo(approved, fresh=true)
        val approvedBaseline = waitCondition(34000) { playerHas(approvedTitle) }
        println("LIVE baseline approved video player=$approvedBaseline")
        if (!approvedBaseline) dumpSurface()
        launchLiveVideo(unapproved, fresh=true)
        val unapprovedBaseline = waitCondition(34000) { playerHas(unapprovedTitle) }
        println("LIVE baseline unapproved video player=$unapprovedBaseline")
        if (!unapprovedBaseline) dumpSurface()

        cmd("am force-stop $yt")
        cmd("monkey -p $yt -c android.intent.category.LAUNCHER 1")
        val shortsTab = waitCondition(6500) { clickTextOrDescription(activeYoutubeRoot(), "Shorts") }
        val shortsBaseline = shortsTab && waitCondition(14000) { engine.detectShorts(activeYoutubeRoot(), null) }
        println("LIVE baseline Shorts player=$shortsBaseline")
        if (!shortsBaseline) dumpSurface()

        runBlocking {
            app.studyChannelRepository.addChannel("3Blue1Brown", "@3blue1brown").getOrThrow()
            app.studyChannelRepository.refreshApprovedCache()
        }
        manager.startSession(mode=SessionMode.TIMER, subject="Official YouTube device test",
            isStudyChannels=true, isAppBlocking=true).getOrThrow()
        try {
            if (homeAvailable) {
                cmd("am force-stop $yt")
                cmd("monkey -p $yt -c android.intent.category.LAUNCHER 1")
                verify("Home feed shows the Study Mode prompt") {
                    waitCondition(13000) { YouTubeHomeFeedOverlayManager.isShowing }
                }
            } else println("LIVE UNVERIFIED: Home overlay; signed-out official app did not expose its feed")
            launchLiveVideo(approved, fresh=true)
            verify("approved video reaches the official player and stays open", approvedBaseline) {
                val reachesPlayer = waitCondition(30000) { playerHas(approvedTitle) }
                SystemClock.sleep(3500)
                reachesPlayer && playerHas(approvedTitle)
            }
            val approvedTransition = playerHas(approvedTitle)
            val beforeBlocks = logs().lineSequence().count { it.contains("violation detected [BLOCK_UNAPPROVED_CHANNEL]") }
            launchLiveVideo(unapproved, fresh=!approvedTransition)
            verify(
                if (approvedTransition) "switching from approved to unapproved triggers and completes a block"
                else "unapproved video opened directly triggers and completes a block",
                unapprovedBaseline
            ) {
                waitCondition(30000) {
                    logs().lineSequence().count { it.contains("violation detected [BLOCK_UNAPPROVED_CHANNEL]") } > beforeBlocks
                } && waitCondition(7500) { !playerHas(unapprovedTitle) }
            }
            if (!approvedTransition) println("LIVE UNVERIFIED: direct transition from an approved player")
            if (shortsBaseline) {
                val beforeShorts = logs().lineSequence().count { it.contains("violation detected [BLOCK_SHORTS]") }
                cmd("am force-stop $yt")
                cmd("monkey -p $yt -c android.intent.category.LAUNCHER 1")
                verify("official Shorts playback is dismissed") {
                    waitCondition(8000) { clickTextOrDescription(activeYoutubeRoot(), "Shorts") } &&
                        waitCondition(17000) {
                            logs().lineSequence().count { it.contains("violation detected [BLOCK_SHORTS]") } > beforeShorts
                        } && waitCondition(7500) { !engine.detectShorts(activeYoutubeRoot(), null) }
                }
            } else println("LIVE UNVERIFIED: Shorts playback not available in the signed-out baseline")

            if (unapprovedBaseline) {
                val breakStarted = manager.startBreak(1) != null
                launchLiveVideo(unapproved, fresh=true)
                verify("study restriction is lifted during a manual break") {
                    breakStarted && waitCondition(28000) { playerHas(unapprovedTitle) }
                }
                manager.endBreakEarly()
            } else println("LIVE UNVERIFIED: break playback; baseline unapproved player not available")
        } finally {
            manager.endSession()
        }
        verify("ending the session clears the YouTube overlay") {
            waitCondition(5000) { !YouTubeHomeFeedOverlayManager.isShowing }
        }
        if (unapprovedBaseline) {
            launchLiveVideo(unapproved, fresh=true)
            verify("unapproved video opens again when the session ends") {
                waitCondition(28000) { playerHas(unapprovedTitle) }
            }
        }
        assertTrue("Official YouTube scenarios failed: $failures", failures.isEmpty())
    }
}
