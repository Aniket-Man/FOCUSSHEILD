package com.example.feature.applimits

import com.example.feature.applimits.model.AppLimitEditPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLimitEditPolicyTest {
    @Test
    fun existingRowInAddPickerStillOpensAsAnEdit() {
        assertTrue(AppLimitEditPolicy.requiresExisting(false, false, true))
        assertFalse(AppLimitEditPolicy.requiresExisting(false, false, false))
    }

    @Test
    fun fixedRoutesRetainIntentWhileRowsAreLoading() {
        assertTrue(AppLimitEditPolicy.requiresExisting(true, true, false))
        assertFalse(AppLimitEditPolicy.requiresExisting(true, false, false))
    }

    @Test
    fun normalEditsPreserveDisabledStatusAndDailyBypass() {
        assertFalse(AppLimitEditPolicy.savedEnabled(false, true, false))
        assertTrue(AppLimitEditPolicy.savedEnabled(true, true, false))
        assertFalse(AppLimitEditPolicy.clearsDailyBypass(creating = false, strict = false))
    }

    @Test
    fun newLimitAndExplicitlyConfirmedStrictModeStillTakeEffect() {
        assertTrue(AppLimitEditPolicy.savedEnabled(null, true, false))
        assertTrue(AppLimitEditPolicy.clearsDailyBypass(creating = true, strict = false))
        assertTrue(AppLimitEditPolicy.savedEnabled(false, true, true))
        assertTrue(AppLimitEditPolicy.clearsDailyBypass(creating = false, strict = true))
    }
}
