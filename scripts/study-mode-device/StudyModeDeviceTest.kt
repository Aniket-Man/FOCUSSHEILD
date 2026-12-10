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
    private fun launch(screen: String) {
        val result = cmd("am start -W -n com.google.android.youtube/.ScenarioActivity --es screen $screen")
        assertFalse(result, result.contains("Error"))
    }
    private fun hasTitle(title: String): Boolean =
        automation.rootInActiveWindow?.findAccessibilityNodeInfosByText(title)?.isNotEmpty() == true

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
        try {
            launch("home")
            waitFor("Home feed shows Study Mode search prompt") { YouTubeHomeFeedOverlayManager.isShowing }
            launch("approved")
            waitFor("approved lecture is visible without Home prompt") {
                hasTitle("Fixture Algebra Lecture") && !YouTubeHomeFeedOverlayManager.isShowing
            }
            SystemClock.sleep(3500)
            assertTrue("Approved lecture should stay open", hasTitle("Fixture Algebra Lecture"))
            launch("unapproved")
            waitFor("unapproved lecture triggers native block") { logs().contains("[BLOCK_UNAPPROVED_CHANNEL]") }
            waitFor("unapproved lecture is dismissed") { !hasTitle("Fixture Entertainment Clip") }
            SystemClock.sleep(3800)
            launch("shorts")
            waitFor("Shorts playback triggers native block") { logs().contains("[BLOCK_SHORTS]") }
            waitFor("Shorts playback is dismissed") { !hasTitle("Fixture Vertical Short") }
            SystemClock.sleep(3800)
            launch("home")
            waitFor("Home prompt reappears during the session") { YouTubeHomeFeedOverlayManager.isShowing }
            assertNotNull("Manual break started", manager.startBreak(1))
            launch("unapproved")
            waitFor("unapproved lecture is available on break") { hasTitle("Fixture Entertainment Clip") && !YouTubeHomeFeedOverlayManager.isShowing }
            manager.endBreakEarly()
            launch("home")
            waitFor("Home prompt returns when break ends") { YouTubeHomeFeedOverlayManager.isShowing }
        } finally {
            manager.endSession()
        }
        waitFor("ending the session removes the Home prompt") { !YouTubeHomeFeedOverlayManager.isShowing }
        launch("unapproved")
        waitFor("unapproved lecture is available outside the session") { hasTitle("Fixture Entertainment Clip") }
        SystemClock.sleep(3000)
        assertTrue("Outside-session playback stays open", hasTitle("Fixture Entertainment Clip"))
    }
    @Test fun realYouTubeGuest() {
        val yt = "com.google.android.youtube"
        org.junit.Assume.assumeTrue("Official YouTube app not installed in this Play image",
            cmd("pm path $yt").contains("package:"))
        cmd("dumpsys package $yt").lineSequence().firstOrNull { it.contains("versionName=") }?.let { println("STUDY real YouTube " + it.trim()) }
        enableProtection()
        cmd("monkey -p $yt -c android.intent.category.LAUNCHER 1")
        SystemClock.sleep(12000)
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
        org.junit.Assume.assumeTrue("No Home feed in this signed-out session",
            nodes?.findAccessibilityNodeInfosByViewId("$yt:id/home_feed")?.isNotEmpty() == true)
        runBlocking {
            app.studyChannelRepository.addChannel("3Blue1Brown", "@3blue1brown")
            app.studyChannelRepository.refreshApprovedCache()
        }
        manager.startSession(mode=SessionMode.TIMER, subject="Native YouTube guest test",
            isStudyChannels=true, isAppBlocking=true).getOrThrow()
        try {
            cmd("input swipe 260 420 260 610 400")
            waitFor("official YouTube Home displays the Study Mode prompt", 22000) { YouTubeHomeFeedOverlayManager.isShowing }
            cmd("am start -a android.intent.action.VIEW -d https://www.youtube.com/watch?v=fNk_zzaMoSs -p $yt")
            waitFor("official YouTube approved lecture opens", 45000) {
                !YouTubeHomeFeedOverlayManager.isShowing &&
                    (hasTitle("Essence of calculus") || hasTitle("3Blue1Brown"))
            }
            SystemClock.sleep(4000)
            assertFalse("Approved lecture must not be blocked", logs().contains("[BLOCK_UNAPPROVED_CHANNEL]"))
            cmd("am start -a android.intent.action.VIEW -d https://www.youtube.com/watch?v=jNQXAC9IVRw -p $yt")
            waitFor("official YouTube unapproved video triggers block", 45000) {
                logs().contains("[BLOCK_UNAPPROVED_CHANNEL]")
            }
        } finally {
            manager.endSession()
        }
        waitFor("ending the session clears the official YouTube overlay") { !YouTubeHomeFeedOverlayManager.isShowing }
    }

}
