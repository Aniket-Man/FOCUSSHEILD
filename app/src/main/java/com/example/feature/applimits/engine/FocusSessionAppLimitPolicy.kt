package com.example.feature.applimits.engine

import com.example.core.detector.BrowserUrlDetector
import com.example.feature.session.domain.SessionState
import com.example.feature.youtube.detector.YouTubeDetectionRules

/**
 * Whether a Focus Session — rather than the timed app-limit engine — is the blocking
 * authority for [packageName] right now (issue #73).
 *
 * A running session owns ONLY:
 * - Packages explicitly included in [blockedPackages] while the session is RUNNING and NOT on break,
 *   provided neither YouTube Study Mode nor Browser Study Mode exempts the package for study use.
 *
 * During breaks, YouTube Study Mode, and Browser Study Mode, the app remains accessible so
 * Daily App Limits continue to enforce the user's daily time budget.
 */
internal object FocusSessionAppLimitPolicy {

    /**
     * @param sessionState the live Focus Session state.
     * @param blockedPackages the packages the running session itself blocks.
     * @param packageName the foreground package being decided.
     * @param isBreakActive true when a manual or Pomodoro break is currently active.
     * @param isYouTubeStudyModeEnabled true when YouTube Study Mode governs YouTube in this session.
     * @param isBrowserStudyModeEnabled true when Browser Study Mode governs browsers in this session.
     */
    fun sessionOwnsPackage(
        sessionState: SessionState,
        blockedPackages: Set<String>,
        packageName: String,
        isBreakActive: Boolean = false,
        isYouTubeStudyModeEnabled: Boolean = false,
        isBrowserStudyModeEnabled: Boolean = false
    ): Boolean {
        if (sessionState != SessionState.RUNNING || isBreakActive) return false
        if (isYouTubeStudyModeEnabled && YouTubeDetectionRules.isYouTubePackage(packageName)) {
            return false
        }
        if (isBrowserStudyModeEnabled && BrowserUrlDetector.isBrowserPackage(packageName)) {
            return false
        }
        return blockedPackages.contains(packageName)
    }
}
