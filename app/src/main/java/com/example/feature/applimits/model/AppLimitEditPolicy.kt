package com.example.feature.applimits.model

/** Editing a limit is not the same operation as enabling it or resetting today's override. */
object AppLimitEditPolicy {
    fun requiresExisting(fixedApp: Boolean, explicitEdit: Boolean?, existing: Boolean): Boolean =
        if (fixedApp && explicitEdit != null) explicitEdit else fixedApp || existing

    fun savedEnabled(existing: Boolean?, enabledForNew: Boolean, strict: Boolean): Boolean =
        strict || (existing ?: enabledForNew)

    fun clearsDailyBypass(creating: Boolean, strict: Boolean): Boolean = creating || strict
}
