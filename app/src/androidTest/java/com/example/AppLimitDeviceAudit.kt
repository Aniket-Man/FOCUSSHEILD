package com.example

import android.app.UiAutomation
import android.accessibilityservice.AccessibilityServiceInfo
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.graphics.Rect
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.data.repository.AppLimitWriteResult
import com.example.feature.applimits.engine.AppLimitDecision
import com.example.feature.applimits.engine.AppLimitManager
import com.example.feature.applimits.ui.AddEditAppLimitDialog
import com.example.feature.applimits.ui.AppLimitOverlayActivity
import com.example.feature.applimits.ui.AppLimitFloatingOverlayManager
import com.example.feature.applimits.ui.AppLimitUiItem
import com.example.feature.applimits.ui.InstalledAppChoice
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppLimitDeviceAudit {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app get() = instrumentation.targetContext.applicationContext as FocusShieldApp
    private val repo get() = app.appLimitRepository
    private val manager get() = AppLimitManager.instance
    private val automation by lazy {
        instrumentation.getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES).apply {
            serviceInfo = serviceInfo.apply {
                flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            }
        }
    }
    private val pkg = "net.focusfixture.timer"
    private val name = "App Limit Fixture"

    private fun shell(command: String): String = ParcelFileDescriptor.AutoCloseInputStream(
        automation.executeShellCommand(command)
    ).bufferedReader().use { it.readText() }
    private fun log(message: String) = println("APP LIMIT PASS: " + message)
    private fun logs() = shell("logcat -d -s FocusAccessibility AppLimitManager AppLimitFloatingOverlay")
    private fun until(name: String, ms: Long = 20000, check: () -> Boolean) {
        val end = SystemClock.elapsedRealtime() + ms
        while (SystemClock.elapsedRealtime() < end) {
            if (check()) { log(name); return }
            SystemClock.sleep(250)
        }
        fail(name + " timed out; " + logs().takeLast(4000))
    }
    private fun clickWindowText(label: String): Boolean {
        val nodes = (listOfNotNull(automation.rootInActiveWindow) +
            automation.windows.mapNotNull { it.root }).asSequence()
            .flatMap { it.findAccessibilityNodeInfosByText(label).asSequence() }
        val node = nodes.firstOrNull {
            it.text?.toString() == label && it.isVisibleToUser && (it.isClickable || it.parent?.isClickable == true)
        }
        if (node != null) {
            val target = if (node.isClickable) node else node.parent
            if (target?.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK) == true) return true
        }
        if (!AppLimitFloatingOverlayManager.isShowingFor(pkg)) return false
        // A non-focusable overlay is not always exposed to UiAutomation. Invoke only the
        // installed native button's Android click callback; no fake engine decisions.
        var clicked = false
        instrumentation.runOnMainSync {
            val owner = AppLimitFloatingOverlayManager
            val field = owner.javaClass.getDeclaredField("overlayView").apply { isAccessible = true }
            fun find(v: View?): View? = when {
                v is TextView && v.text.toString() == label && v.isClickable && v.isShown -> v
                v is ViewGroup -> (0 until v.childCount).asSequence()
                    .mapNotNull { find(v.getChildAt(it)) }.firstOrNull()
                else -> null
            }
            val view = find(field.get(owner) as? View)
            if (view != null && view.isAttachedToWindow) clicked = view.performClick()
        }
        if (clicked) println("APP LIMIT harness exercised attached Android view callback for " + label)
        return clicked
    }
    private fun launch() {
        val result = shell("am start -W -n " + pkg + "/.FixtureActivity")
        assertFalse(result, "Error" in result)
    }
    private fun showing() = AppLimitFloatingOverlayManager.isShowingFor(pkg) || AppLimitOverlayActivity.isVisibleFor(pkg)
    private fun applied(result: AppLimitWriteResult) = assertTrue(result.toString(), result is AppLimitWriteResult.Applied)

    @Test fun addEditAndEnforce() {
        runBlocking { app.preferencesRepository.setOnboardingCompleted(true) }
        val editor = mutableStateOf(1)
        val saveIntents = mutableListOf<Boolean>()
        val existing = AppLimitUiItem(pkg, name, 45, 0, 45, 0f, false, false, false, true, 0, false, 0)
        compose.setContent {
            MaterialTheme {
                val isEdit = editor.value == 2
                if (editor.value > 0) AddEditAppLimitDialog(
                    installedApps = listOf(InstalledAppChoice(pkg, name, isAlreadyLimited = isEdit)),
                    editingItem = null,
                    existingLimits = if (isEdit) listOf(existing) else emptyList(),
                    forceRequireExisting = false,
                    onDismiss = { editor.value = 0 },
                    onSave = { target, label, minutes, strict, reminders, emergency, requireExisting ->
                        saveIntents.add(requireExisting)
                        repo.saveLimit(target, label, minutes, isStrictOverride = strict,
                            showRemindersBeforeLimit = reminders, emergencyUsesAllowed = emergency,
                            requireExisting = requireExisting)
                    }
                )
            }
        }
        fun editFromPicker() {
            compose.onNodeWithTag("limit_app_" + pkg).assertIsDisplayed().performClick()
            compose.onNodeWithTag("save_app_limit").performScrollTo().performClick()
            compose.waitUntil(6000) { editor.value == 0 }
        }
        editFromPicker()
        runBlocking {
            assertEquals(45, repo.getLimitByPackage(pkg)?.dailyLimitMinutes)
            assertEquals(true, repo.getLimitByPackage(pkg)?.isEnabled)
            assertEquals(listOf(false), saveIntents)
            applied(repo.setLimitEnabledResult(pkg, false))
            applied(repo.bypassLimitForToday(pkg))
        }
        log("Created limit via the actual Compose Add picker")
        compose.runOnIdle { editor.value = 2 }
        editFromPicker()
        runBlocking {
            assertEquals(listOf(false, true), saveIntents)
            assertEquals(1, repo.getAllLimits().count { it.packageName == pkg })
            assertEquals(false, repo.getLimitByPackage(pkg)?.isEnabled)
            assertEquals(true, repo.getUsage(pkg)?.isBypassedForToday)
        }
        log("Add picker opens existing limit as an edit; saving preserves paused state and today's bypass")

        val target = app.packageName
        val service = target + "/com.example.core.accessibility.FocusAccessibilityService"
        shell("settings put secure enabled_accessibility_services " + service)
        shell("settings put secure accessibility_enabled 1")
        shell("appops set " + target + " SYSTEM_ALERT_WINDOW allow")
        shell("appops set " + target + " GET_USAGE_STATS allow")
        until("Accessibility service bound") { logs().contains("FocusAccessibilityService connected safely and is active") }

        // One minute real clock, configured through the same durable repo as the edit dialog.
        runBlocking {
            applied(repo.saveLimit(pkg, name, 1, requireExisting = true))
            applied(repo.resetUsage(pkg))
            assertTrue(repo.setBypassedForToday(pkg, bypassed = false))
            applied(repo.setLimitEnabledResult(pkg, true))
        }
        var countdownFailed: AssertionError? = null
        try {
            launch()
            until("First entry displayed native app-limit chooser") { showing() }
            until("Selected one minute from native chooser") { clickWindowText("1 min") }
            until("Temporary session became active and chooser closed") { manager.isSessionActiveFor(pkg) && !showing() }
            SystemClock.sleep(2200)
            shell("input keyevent KEYCODE_HOME")
            until("Moving to Android Home paused session") { manager.activeSession.value?.isPaused == true }
            val parked = manager.activeSession.value?.elapsedMillis
            SystemClock.sleep(2000)
            assertEquals("Parked timer must not accrue", parked, manager.activeSession.value?.elapsedMillis)
            log("Parked timer did not accrue time off-app")
            launch()
            until("Returning to fixture resumed elapsed timer") { manager.activeSession.value?.isPaused == false && !showing() }
            until("Real countdown expiry brought back a native blocker", 76000) { !manager.isSessionActiveFor(pkg) && showing() }
            val usage = runBlocking { manager.checkAppLimitDecision(pkg) }
            println("APP LIMIT OBSERVED after timer: " + usage)
        } catch (failure: AssertionError) {
            countdownFailed = failure
            println("APP LIMIT FAIL: countdown path " + failure.message)
            runBlocking {
                applied(repo.setLimitEnabledResult(pkg, false))
                applied(repo.setLimitEnabledResult(pkg, true))
            }
        }

        // Force an exact daily usage boundary through the repository fallback; this separately
        // exercises the daily-lock gate if UsageStats for the very first run is still rolling up.
        shell("input keyevent KEYCODE_HOME")
        until("Previous overlay cleared after leaving") { !showing() }
        shell("appops set " + target + " GET_USAGE_STATS deny")
        runBlocking { repo.syncSystemUsage(pkg, name, 60_000L) }
        assertTrue(runBlocking { manager.checkAppLimitDecision(pkg) } is AppLimitDecision.REQUIRE_DAILY_LIMIT_BLOCK)
        launch()
        until("Daily threshold raised an actual Android blocking overlay") { showing() }
        assertTrue(runBlocking { manager.checkAppLimitDecision(pkg) } is AppLimitDecision.REQUIRE_DAILY_LIMIT_BLOCK)
        until("Turn off action was available on native blocker") { clickWindowText("Turn off") }
        val today = app.getString(R.string.limits_turn_off_today_action)
        until("Today's bypass selected in the real blocker") { clickWindowText(today) }
        until("Bypass cleared the blocker") { !showing() }
        assertEquals(AppLimitDecision.ALLOW_BYPASSED_TODAY, runBlocking { manager.checkAppLimitDecision(pkg) })
        shell("input keyevent KEYCODE_HOME")
        SystemClock.sleep(1200)
        launch()
        SystemClock.sleep(2300)
        assertFalse("Bypassed app must not block on reentry", showing())
        log("Bypassed app stayed usable when reopened")
        countdownFailed?.let { throw it }
    }
}
