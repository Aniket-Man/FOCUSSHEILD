package com.example.feature.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.FocusShieldApp
import com.example.R
import com.example.data.preferences.FocusPreferences
import com.example.core.util.TimeFormatter
import com.example.data.local.entity.SubjectEntity
import com.example.data.model.SessionMode
import com.example.data.repository.SessionRepository
import com.example.feature.session.domain.FocusSession
import com.example.feature.session.domain.LapItem
import com.example.feature.session.domain.ManualBreakInfo
import com.example.feature.session.domain.PomodoroConfig
import com.example.feature.session.domain.PomodoroPhase
import com.example.feature.session.domain.SessionState
import com.example.feature.session.domain.SessionSummaryData
import com.example.feature.session.domain.StrictModeConfig
import com.example.feature.session.engine.FocusSessionManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.util.Collections

enum class SpecialAppOption {
    BLOCK_COMPLETELY,
    ALLOW_COMPLETELY,
    STUDY_MODE
}

private const val YOUTUBE_PACKAGE = "com.google.android.youtube"

data class SessionSetupState(
    val selectedMode: SessionMode = SessionMode.TIMER,
    val durationMinutes: Int = 25,
    val numberOfBreaks: Int = 1,
    val breakDurationMinutes: Int = 5,
    val youtubeOption: SpecialAppOption = SpecialAppOption.BLOCK_COMPLETELY,
    val browserOption: SpecialAppOption = SpecialAppOption.BLOCK_COMPLETELY,
    val isDistractingMasterEnabled: Boolean = true,
    val blockedAppPackages: Set<String> = emptySet(),
    val permanentBlockedPackages: Set<String> = emptySet(),
    val isYouTubeStudyModeEnabled: Boolean = false,
    val blockYouTubeShorts: Boolean = true,
    val blockYouTubeHomeFeed: Boolean = true,
    val isBrowserStudyModeEnabled: Boolean = false,
    val blockAdultWebsites: Boolean = false,
    val isBlockUninstallEnabled: Boolean = false,
    val isBlockSplitScreenEnabled: Boolean = false,
    val isBlockFloatingWindowEnabled: Boolean = false,
    val isDeepFocusExpanded: Boolean = true,
    val selectedSubject: String = "",
    val selectedTopic: String = "",
    val sessionGoal: String = "",
    val isAppBlockingEnabled: Boolean = true,
    val isStrictModeEnabled: Boolean = false,
    val strictModeConfig: StrictModeConfig = StrictModeConfig(),
    val isStudyChannelsEnabled: Boolean = false,
    val planId: String? = null,
    val startTime: String = "",
    val endTime: String = "",
    val scheduledEndTimeMillis: Long = 0L,
    val blockNotifications: Boolean = false,
    // Pomodoro specific configuration
    val pomodoroFocusMinutes: Int = 25,
    val pomodoroShortBreakMinutes: Int = 5,
    val pomodoroLongBreakMinutes: Int = 15,
    val pomodoroCycles: Int = 4,
    // Validation message
    val validationError: String? = null,
    val isLoadingPreferences: Boolean = true
)

data class ActiveSessionUiState(
    val hasActiveSession: Boolean = false,
    val activeSession: FocusSession? = null,
    val sessionState: SessionState = SessionState.IDLE,
    val mode: SessionMode = SessionMode.TIMER,
    val subject: String = "",
    val topic: String = "",
    val goal: String = "",
    val activeTimeString: String = "01:00:00",
    val isSessionRunning: Boolean = false,
    val isSessionPaused: Boolean = false,
    val isSessionCompleted: Boolean = false,
    val progress: Float = 0f,
    val pomodoroPhase: PomodoroPhase? = null,
    val currentCycle: Int = 1,
    val totalCycles: Int = 1,
    val laps: List<LapItem> = emptyList(),
    val isStrictModeEnabled: Boolean = false,
    val strictModeConfig: StrictModeConfig = StrictModeConfig(),
    val isAppBlockingEnabled: Boolean = true,
    val isStudyChannelsEnabled: Boolean = false,
    // Break information
    val isBreakActive: Boolean = false,
    val activeBreak: ManualBreakInfo? = null,
    val breakRemainingFormatted: String = "00:00",
    val breakProgress: Float = 0f,
    val defaultBreakMinutes: Int = 5,
    val maxBreaks: Int = Int.MAX_VALUE,
    val breaksTaken: Int = 0,
    val totalBreakDurationMillis: Long = 0L,
    // Formatted metrics for summary
    val elapsedDurationFormatted: String = "00:00:00"
)

class SessionViewModel(
    val sessionManager: FocusSessionManager = FocusSessionManager.instance,
    private val sessionRepositoryProvider: () -> SessionRepository = { FocusShieldApp.instance.sessionRepository }
) : ViewModel() {

    private val persistedSessionIds = Collections.synchronizedSet(mutableSetOf<String>())

    private val _setupState = MutableStateFlow(SessionSetupState())
    val setupState: StateFlow<SessionSetupState> = _setupState
    private val _isSavingProtection = MutableStateFlow(false)
    val isSavingProtection = _isSavingProtection.asStateFlow()
    private val _protectionError = MutableStateFlow<String?>(null)
    val protectionError = _protectionError.asStateFlow()

    fun clearProtectionError() { _protectionError.value = null }

    private fun applyProtectionPreferences(prefs: FocusPreferences) {
        _setupState.update { state -> state.copy(
            isStrictModeEnabled = prefs.isStrictModeDefault,
            strictModeConfig = state.strictModeConfig.copy(enabled = prefs.isStrictModeDefault),
            isBlockUninstallEnabled = prefs.isBlockUninstallEnabled,
            isBlockSplitScreenEnabled = prefs.isBlockSplitScreenEnabled,
            isBlockFloatingWindowEnabled = prefs.isBlockFloatingWindowEnabled,
            isLoadingPreferences = false
        ) }
    }

    private fun changeProtection(weakening: Boolean = false, block: suspend () -> Unit) {
        if (_isSavingProtection.value || _setupState.value.isLoadingPreferences) return
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            _isSavingProtection.value = true
            try {
                val active = sessionManager.activeSession.value
                val strictSession = active != null && (active.isRunning || active.isPaused) && active.isStrictModeEnabled
                if (weakening && strictSession) {
                    _protectionError.value = FocusShieldApp.instance.getString(R.string.protection_locked_error)
                } else withContext(NonCancellable) {
                    block()
                    // Publish the committed values, not an optimistic switch position.
                    applyProtectionPreferences(FocusShieldApp.instance.preferencesRepository.preferencesFlow.first())
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (exception: Exception) {
                android.util.Log.e("SessionViewModel", "Unable to save protection settings", exception)
                _protectionError.value = FocusShieldApp.instance.getString(R.string.protection_save_error)
            } finally { _isSavingProtection.value = false }
        }
    }

    private val _pendingSessionSummary = MutableStateFlow<SessionSummaryData?>(null)
    /**
     * Session summary data shown on the post-session summary screen.
     * Contains all metrics taken during the session, allowing the user to Save or Discard.
     */
    val pendingSessionSummary: StateFlow<SessionSummaryData?> = _pendingSessionSummary.asStateFlow()

    private val _isSavingSession = MutableStateFlow(false)
    val isSavingSession = _isSavingSession.asStateFlow()
    private val _sessionSaveError = MutableStateFlow<String?>(null)
    val sessionSaveError = _sessionSaveError.asStateFlow()

    fun clearSessionSaveError() { _sessionSaveError.value = null }

    private val _customSubjects = MutableStateFlow<List<SubjectEntity>>(emptyList())
    val customSubjects: StateFlow<List<SubjectEntity>> = _customSubjects.asStateFlow()

    init {
        // A summary the user never answered (app swiped away on the summary screen) is restored
        // before any collector runs, so the splash redirect can open it again on this launch.
        restorePendingSessionSummary()

        // Observe user-created subject tags from SubjectRepository
        viewModelScope.launch {
            try {
                FocusShieldApp.instance.subjectRepository.activeSubjects.collectLatest { subjects ->
                    _customSubjects.value = subjects
                }
            } catch (e: Exception) {
                // Ignore in isolated unit test environments without Application context
            }
        }
        // Take one default snapshot. After setup opens, its app choices are session-scoped and
        // must not be overwritten by later repository emissions (except always-blocked permanent apps).
        viewModelScope.launch {
            try {
                val prefs = FocusShieldApp.instance.preferencesRepository.preferencesFlow.first()
                applyProtectionPreferences(prefs)
                _setupState.update { it.copy(isLoadingPreferences = true) }
                val permanentPackages = FocusShieldApp.instance.blockedAppRepository.enabledBlockedApps
                    .first()
                    .mapTo(mutableSetOf()) { it.packageName }
                val appLimitPackages = runCatching {
                    FocusShieldApp.instance.appLimitRepository.getAllLimits()
                        .filter { it.isEnabled }
                        .mapTo(mutableSetOf()) { it.packageName }
                }.getOrElse { mutableSetOf() }
                val initialPackages = permanentPackages + appLimitPackages
                _setupState.update { state ->
                    if (state.planId != null) {
                        state.copy(
                            permanentBlockedPackages = permanentPackages,
                            blockedAppPackages = state.blockedAppPackages + permanentPackages,
                            isLoadingPreferences = false
                        )
                    } else {
                        val studyMode = prefs.isStudyChannelsDefault
                        val shortsEnabled = studyMode ||
                            prefs.isYouTubeShortsBlockingEnabled ||
                            prefs.isShortsReelsAlwaysBlocked
                        state.copy(
                            blockedAppPackages = initialPackages,
                            permanentBlockedPackages = permanentPackages,
                            isAppBlockingEnabled = prefs.isAppBlockingDefault || initialPackages.isNotEmpty() || studyMode,
                            isYouTubeStudyModeEnabled = studyMode,
                            blockYouTubeShorts = shortsEnabled,
                            blockYouTubeHomeFeed = studyMode,
                            isStudyChannelsEnabled = studyMode,
                            blockNotifications = prefs.isBlockNotificationsEnabled,
                            blockAdultWebsites = prefs.isAutoAdultWebsiteBlockingEnabled,
                            isLoadingPreferences = false,
                            youtubeOption = when {
                                studyMode -> SpecialAppOption.STUDY_MODE
                                YOUTUBE_PACKAGE in initialPackages -> SpecialAppOption.BLOCK_COMPLETELY
                                else -> SpecialAppOption.ALLOW_COMPLETELY
                            },
                            browserOption = if (initialPackages.any(com.example.core.detector.BrowserUrlDetector::isBrowserPackage)) {
                                SpecialAppOption.BLOCK_COMPLETELY
                            } else {
                                SpecialAppOption.ALLOW_COMPLETELY
                            }
                        )
                    }
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (exception: Exception) {
                _setupState.update { it.copy(isLoadingPreferences = false) }
                android.util.Log.e("SessionViewModel", "Protection preferences are unavailable", exception)
            }
        }

        // Keep permanently blocked apps (managed in Blocks tab) reflected as locked during setup.
        viewModelScope.launch {
            try {
                FocusShieldApp.instance.blockedAppRepository.enabledBlockedApps.collectLatest { enabledApps ->
                    val permanent = enabledApps.mapTo(mutableSetOf()) { it.packageName }
                    _setupState.update { state ->
                        val removedPermanent = state.permanentBlockedPackages - permanent
                        state.copy(
                            permanentBlockedPackages = permanent,
                            blockedAppPackages = (state.blockedAppPackages - removedPermanent) + permanent
                        )
                    }
                }
            } catch (_: Exception) {
                // Ignore in isolated unit test environments without Application context
            }
        }

        // When natural completion occurs (e.g. Timer 0 reached, Pomodoro cycles complete),
        // prepare session summary data for the post-session review screen so the user can review
        // and choose to Save or Don't Save.
        viewModelScope.launch {
            sessionManager.activeSession.collectLatest { session ->
                if (session != null && session.state == SessionState.COMPLETED) {
                    if (_pendingSessionSummary.value?.sessionId != session.id) {
                        val summary = buildSummaryData(session, isCompleted = true, isCancelled = false)
                        cachePendingSessionSummary(summary)
                        fetchDistractionsBlockedCountAsync(session.id)
                    }
                    try {
                        val context = FocusShieldApp.instance
                        com.example.feature.session.engine.StrictModeEngine.instance.onSessionCompleted(context)
                        sessionManager.clearActiveSessionFromDisk(context)
                        com.example.feature.session.service.FocusSessionForegroundService.stop(context)
                    } catch (e: Exception) { }
                }
            }
        }

        // Attach notification triggers for Timer & Pomodoro completions
        sessionManager.onNotificationEvent = { event ->
            try {
                val context = FocusShieldApp.instance
                when (event) {
                    is com.example.feature.session.engine.SessionNotificationEvent.TimerCompleted -> {
                        val durationMinutes = (event.session.plannedDurationMillis / 60000L).toInt().coerceAtLeast(1)
                        com.example.feature.session.notification.SessionNotificationHelper.notifyTimerCompleted(
                            context = context,
                            subject = event.session.subject,
                            topic = event.session.topic,
                            durationMinutes = durationMinutes
                        )
                    }
                    is com.example.feature.session.engine.SessionNotificationEvent.PomodoroPhaseTransition -> {
                        com.example.feature.session.notification.SessionNotificationHelper.notifyPomodoroPhaseTransition(
                            context = context,
                            completedPhase = event.previousPhase,
                            newPhase = event.newPhase,
                            cycle = event.currentCycle,
                            totalCycles = event.totalCycles,
                            isFullComplete = event.isFullCompleted,
                            subject = event.subject
                        )
                    }
                    is com.example.feature.session.engine.SessionNotificationEvent.BreakExpired -> {
                        com.example.feature.session.notification.SessionNotificationHelper.notifyBreakExpired(context)
                    }
                }
            } catch (e: Exception) {
                // Ignore in isolated unit test environments without Application context
            }
        }
    }

    val activeSessionState: StateFlow<ActiveSessionUiState> = combine(
        sessionManager.activeSession,
        sessionManager.sessionState,
        _setupState
    ) { session, state, setup ->
        if (session != null) {
            val displayTime = TimeFormatter.formatDisplayTime(
                remainingMillis = session.remainingDurationMillis,
                elapsedMillis = session.elapsedDurationMillis,
                mode = session.mode
            )
            val breakInfo = session.manualBreak
            val isBreakActive = breakInfo?.isActive == true
            val breakRemainingMillis = breakInfo?.calculateRemainingMillis(System.currentTimeMillis()) ?: 0L
            val breakTotalMillis = breakInfo?.requestedDurationMillis ?: 0L
            val breakProgress = if (breakTotalMillis > 0L) {
                ((breakTotalMillis - breakRemainingMillis).toFloat() / breakTotalMillis.toFloat()).coerceIn(0f, 1f)
            } else 0f
            val breakDisplay = TimeFormatter.formatDigital(breakRemainingMillis, alwaysShowHours = false)

            ActiveSessionUiState(
                hasActiveSession = true,
                activeSession = session,
                sessionState = state,
                mode = session.mode,
                subject = session.subject,
                topic = session.topic,
                goal = session.goal,
                activeTimeString = displayTime,
                isSessionRunning = state == SessionState.RUNNING && !isBreakActive,
                isSessionPaused = state == SessionState.PAUSED,
                isSessionCompleted = state == SessionState.COMPLETED,
                progress = session.progress,
                pomodoroPhase = session.pomodoroPhase,
                currentCycle = session.currentCycle,
                totalCycles = session.totalCycles,
                laps = session.laps,
                isStrictModeEnabled = session.isStrictModeEnabled,
                strictModeConfig = session.strictModeConfig,
                isAppBlockingEnabled = session.isAppBlockingEnabled,
                isStudyChannelsEnabled = session.isStudyChannelsEnabled,
                isBreakActive = isBreakActive,
                activeBreak = breakInfo,
                breakRemainingFormatted = breakDisplay,
                breakProgress = breakProgress,
                defaultBreakMinutes = session.defaultBreakMinutes,
                maxBreaks = session.maxBreaks,
                breaksTaken = session.breaksTaken,
                totalBreakDurationMillis = session.totalBreakDurationMillis,
                elapsedDurationFormatted = TimeFormatter.formatDigital(session.elapsedDurationMillis, true)
            )
        } else {
            ActiveSessionUiState(
                hasActiveSession = false,
                activeSession = null,
                sessionState = SessionState.IDLE,
                mode = setup.selectedMode,
                subject = setup.selectedSubject,
                topic = setup.selectedTopic,
                goal = setup.sessionGoal,
                activeTimeString = when (setup.selectedMode) {
                    SessionMode.TIMER -> String.format(java.util.Locale.US, "%02d:%02d:00", setup.durationMinutes / 60, setup.durationMinutes % 60)
                    SessionMode.POMODORO -> String.format(java.util.Locale.US, "%02d:00", setup.pomodoroFocusMinutes)
                    SessionMode.STOPWATCH -> "00:00:00"
                },
                isSessionRunning = false,
                isSessionPaused = false,
                isSessionCompleted = false,
                progress = 0f,
                pomodoroPhase = if (setup.selectedMode == SessionMode.POMODORO) PomodoroPhase.FOCUS else null,
                currentCycle = 1,
                totalCycles = setup.pomodoroCycles,
                laps = emptyList(),
                isStrictModeEnabled = setup.isStrictModeEnabled,
                strictModeConfig = setup.strictModeConfig,
                isAppBlockingEnabled = setup.isAppBlockingEnabled,
                isStudyChannelsEnabled = setup.isStudyChannelsEnabled,
                isBreakActive = false,
                activeBreak = null,
                breakRemainingFormatted = "00:00",
                totalBreakDurationMillis = 0L,
                elapsedDurationFormatted = "00:00:00"
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ActiveSessionUiState()
    )

    fun selectMode(mode: SessionMode) {
        _setupState.update {
            it.copy(
                selectedMode = mode,
                durationMinutes = if (mode.defaultMinutes > 0) mode.defaultMinutes else it.durationMinutes,
                scheduledEndTimeMillis = 0L,
                validationError = null
            )
        }
    }

    /**
     * Pre-configures the session setup using details from a scheduled Study Plan notification or user selection.
     */
    fun configureForStudyPlan(
        subjectName: String,
        topicName: String,
        durationMinutes: Int,
        planId: String? = null,
        notes: String = "",
        startTime: String = "",
        endTime: String = "",
        scheduledEndTimeMillis: Long = 0L,
        blockedAppPackages: Set<String> = emptySet(),
        breakMinutes: Int = 5,
        blockNotifications: Boolean = false
    ) {
        _setupState.update {
            val effectiveBlocked = blockedAppPackages + it.permanentBlockedPackages
            val youtubeBlocked = YOUTUBE_PACKAGE in effectiveBlocked
            val studyChannelsOn = !youtubeBlocked && it.isStudyChannelsEnabled
            it.copy(
                selectedMode = SessionMode.TIMER,
                selectedSubject = subjectName,
                selectedTopic = topicName,
                durationMinutes = durationMinutes.coerceAtLeast(1),
                numberOfBreaks = if (breakMinutes > 0) 1 else 0,
                breakDurationMinutes = breakMinutes.coerceAtLeast(1),
                blockedAppPackages = effectiveBlocked,
                isAppBlockingEnabled = effectiveBlocked.isNotEmpty() || studyChannelsOn,
                youtubeOption = when {
                    youtubeBlocked -> SpecialAppOption.BLOCK_COMPLETELY
                    studyChannelsOn -> SpecialAppOption.STUDY_MODE
                    else -> SpecialAppOption.ALLOW_COMPLETELY
                },
                isYouTubeStudyModeEnabled = studyChannelsOn,
                isStudyChannelsEnabled = studyChannelsOn,
                browserOption = if (effectiveBlocked.any(com.example.core.detector.BrowserUrlDetector::isBrowserPackage)) {
                    SpecialAppOption.BLOCK_COMPLETELY
                } else {
                    SpecialAppOption.ALLOW_COMPLETELY
                },
                isBrowserStudyModeEnabled = false,
                blockNotifications = blockNotifications,
                sessionGoal = notes,
                planId = planId,
                startTime = startTime,
                endTime = endTime,
                scheduledEndTimeMillis = scheduledEndTimeMillis,
                validationError = null
            )
        }
    }

    fun setDuration(minutes: Int) {
        _setupState.update { it.copy(durationMinutes = minutes, scheduledEndTimeMillis = 0L, validationError = null) }
    }

    fun setPomodoroFocusMinutes(minutes: Int) {
        _setupState.update { it.copy(pomodoroFocusMinutes = minutes, validationError = null) }
    }

    fun setSubject(subject: String) {
        _setupState.update { it.copy(selectedSubject = subject) }
    }

    fun toggleSubjectTag(tagName: String) {
        _setupState.update {
            val next = if (it.selectedSubject.equals(tagName, ignoreCase = true)) "" else tagName
            it.copy(selectedSubject = next)
        }
    }

    fun clearSetupError() {
        _setupState.update { it.copy(validationError = null) }
    }

    private fun showSetupError(messageRes: Int) {
        _setupState.update {
            it.copy(validationError = FocusShieldApp.instance.getString(messageRes))
        }
    }

    fun addCustomSubjectTag(name: String) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return
        // The subject is free text for this session, so keep the selection even if saving the
        // reusable tag fails; tell the user that only the saved library entry is missing.
        _setupState.update { it.copy(selectedSubject = trimmed, validationError = null) }
        val existing = _customSubjects.value.firstOrNull { it.name.equals(trimmed, ignoreCase = true) }
        if (existing != null) return
        viewModelScope.launch {
            try {
                FocusShieldApp.instance.subjectRepository.addSubject(trimmed)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                android.util.Log.e("SessionViewModel", "Unable to add subject tag", exception)
                showSetupError(R.string.session_subject_add_error)
            }
        }
    }

    fun renameCustomSubjectTag(subject: SubjectEntity, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isBlank()) return
        // Rename first and only then move the selection. If the write fails the old tag (and the
        // user's selected subject) stay exactly as they were.
        viewModelScope.launch {
            try {
                FocusShieldApp.instance.subjectRepository.renameSubject(subject, trimmed)
                _setupState.update {
                    if (it.selectedSubject.equals(subject.name, ignoreCase = true)) {
                        it.copy(selectedSubject = trimmed)
                    } else {
                        it
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                android.util.Log.e("SessionViewModel", "Unable to rename subject tag", exception)
                showSetupError(R.string.session_subject_rename_error)
            }
        }
    }

    fun deleteCustomSubjectTag(subject: SubjectEntity) {
        viewModelScope.launch {
            try {
                FocusShieldApp.instance.subjectRepository.deleteSubject(subject.id)
                _setupState.update {
                    if (it.selectedSubject.equals(subject.name, ignoreCase = true)) {
                        it.copy(selectedSubject = "")
                    } else {
                        it
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                android.util.Log.e("SessionViewModel", "Unable to delete subject tag", exception)
                showSetupError(R.string.session_subject_delete_error)
            }
        }
    }

    fun setTopic(topic: String) {
        _setupState.update { it.copy(selectedTopic = topic) }
    }

    fun setSessionGoal(goal: String) {
        _setupState.update { it.copy(sessionGoal = goal) }
    }

    fun setPomodoroConfig(
        focusMinutes: Int,
        shortBreakMinutes: Int,
        longBreakMinutes: Int,
        cycles: Int
    ) {
        _setupState.update {
            it.copy(
                pomodoroFocusMinutes = focusMinutes,
                pomodoroShortBreakMinutes = shortBreakMinutes,
                pomodoroLongBreakMinutes = longBreakMinutes,
                pomodoroCycles = cycles,
                validationError = null
            )
        }
    }

    fun toggleAppBlocking(enabled: Boolean) {
        _setupState.update { it.copy(isAppBlockingEnabled = enabled, validationError = null) }
    }

    fun toggleStrictMode(enabled: Boolean) {
        changeProtection(weakening = !enabled) { FocusShieldApp.instance.preferencesRepository.updateStrictModeDefault(enabled) }
    }

    /** Session-scoped strict mode toggle (does not mutate global protection defaults). */
    fun toggleSessionStrictMode(enabled: Boolean) {
        _setupState.update {
            it.copy(
                isStrictModeEnabled = enabled,
                strictModeConfig = it.strictModeConfig.copy(enabled = enabled),
                validationError = null
            )
        }
    }

    fun updateStrictModeConfig(config: StrictModeConfig) {
        // Legacy flags are retained in saved session snapshots, not offered as unenforced controls.
        toggleStrictMode(config.enabled)
    }

    fun toggleStudyChannels(enabled: Boolean) {
        _setupState.update {
            val nextYoutubeOption = if (enabled) SpecialAppOption.STUDY_MODE else SpecialAppOption.BLOCK_COMPLETELY
            val nextBlocked = if (enabled) {
                (it.blockedAppPackages - YOUTUBE_PACKAGE) + it.permanentBlockedPackages
            } else {
                it.blockedAppPackages + YOUTUBE_PACKAGE
            }
            it.copy(
                isStudyChannelsEnabled = enabled,
                isYouTubeStudyModeEnabled = enabled,
                blockYouTubeShorts = if (enabled) true else it.blockYouTubeShorts,
                blockYouTubeHomeFeed = if (enabled) true else it.blockYouTubeHomeFeed,
                youtubeOption = nextYoutubeOption,
                blockedAppPackages = nextBlocked,
                isAppBlockingEnabled = if (enabled) true else it.isAppBlockingEnabled,
                validationError = null
            )
        }
    }

    fun setNumberOfBreaks(count: Int) {
        _setupState.update { it.copy(numberOfBreaks = count.coerceAtLeast(0)) }
    }

    fun setBreakDuration(minutes: Int) {
        _setupState.update { it.copy(breakDurationMinutes = minutes.coerceAtLeast(1)) }
    }

    fun setYoutubeOption(option: SpecialAppOption) {
        val isStudyMode = (option == SpecialAppOption.STUDY_MODE)
        _setupState.update {
            val updatedBlocked = when (option) {
                SpecialAppOption.BLOCK_COMPLETELY -> it.blockedAppPackages + YOUTUBE_PACKAGE
                SpecialAppOption.ALLOW_COMPLETELY,
                SpecialAppOption.STUDY_MODE -> (it.blockedAppPackages - YOUTUBE_PACKAGE) + it.permanentBlockedPackages
            }
            it.copy(
                youtubeOption = option,
                isYouTubeStudyModeEnabled = isStudyMode,
                isStudyChannelsEnabled = isStudyMode,
                blockYouTubeShorts = if (isStudyMode && !it.isYouTubeStudyModeEnabled) true else it.blockYouTubeShorts,
                blockYouTubeHomeFeed = if (isStudyMode && !it.isYouTubeStudyModeEnabled) true else it.blockYouTubeHomeFeed,
                isAppBlockingEnabled = if (option != SpecialAppOption.ALLOW_COMPLETELY) true else it.isAppBlockingEnabled,
                blockedAppPackages = updatedBlocked,
                validationError = null
            )
        }
    }

    fun toggleYouTubeBlockShorts(enabled: Boolean) {
        _setupState.update { it.copy(blockYouTubeShorts = enabled, validationError = null) }
    }

    fun toggleYouTubeBlockHomeFeed(enabled: Boolean) {
        _setupState.update { it.copy(blockYouTubeHomeFeed = enabled, validationError = null) }
    }

    fun setBrowserOption(option: SpecialAppOption) {
        val isStudyMode = (option == SpecialAppOption.STUDY_MODE)
        _setupState.update {
            val updatedBlocked = when (option) {
                SpecialAppOption.BLOCK_COMPLETELY ->
                    it.blockedAppPackages + com.example.core.detector.BrowserUrlDetector.KNOWN_BROWSER_PACKAGES
                SpecialAppOption.ALLOW_COMPLETELY,
                SpecialAppOption.STUDY_MODE ->
                    (it.blockedAppPackages - com.example.core.detector.BrowserUrlDetector.KNOWN_BROWSER_PACKAGES) +
                        it.permanentBlockedPackages
            }
            it.copy(
                browserOption = option,
                isBrowserStudyModeEnabled = isStudyMode,
                isAppBlockingEnabled = if (option != SpecialAppOption.ALLOW_COMPLETELY) true else it.isAppBlockingEnabled,
                blockedAppPackages = updatedBlocked,
                validationError = null
            )
        }
    }

    fun toggleBlockAdultWebsites(enabled: Boolean) {
        _setupState.update { it.copy(blockAdultWebsites = enabled, validationError = null) }
    }

    fun toggleDistractingMaster(enabled: Boolean, allAppPackages: Set<String>) {
        _setupState.update {
            val newBlocked = if (enabled) {
                it.blockedAppPackages + allAppPackages
            } else {
                (it.blockedAppPackages - allAppPackages) + it.permanentBlockedPackages
            }
            it.copy(
                isDistractingMasterEnabled = enabled,
                blockedAppPackages = newBlocked,
                isAppBlockingEnabled = if (enabled) true else it.isAppBlockingEnabled
            )
        }
    }

    fun toggleAppGroupBlocked(enabled: Boolean, groupPackages: Set<String>) {
        _setupState.update {
            val newBlocked = if (enabled) {
                it.blockedAppPackages + groupPackages
            } else {
                (it.blockedAppPackages - groupPackages) + it.permanentBlockedPackages
            }
            it.copy(
                blockedAppPackages = newBlocked,
                isAppBlockingEnabled = if (enabled) true else it.isAppBlockingEnabled
            )
        }
    }

    fun toggleAppBlocked(packageName: String, isBlocked: Boolean) {
        _setupState.update {
            if (!isBlocked && packageName in it.permanentBlockedPackages) {
                return@update it
            }
            val updated = if (isBlocked) {
                it.blockedAppPackages + packageName
            } else {
                it.blockedAppPackages - packageName
            }
            it.copy(
                blockedAppPackages = updated,
                isAppBlockingEnabled = if (isBlocked) true else it.isAppBlockingEnabled
            )
        }
    }

    fun toggleYouTubeStudyMode(enabled: Boolean) {
        setYoutubeOption(if (enabled) SpecialAppOption.STUDY_MODE else SpecialAppOption.BLOCK_COMPLETELY)
    }

    fun toggleBrowserStudyMode(enabled: Boolean) {
        setBrowserOption(if (enabled) SpecialAppOption.STUDY_MODE else SpecialAppOption.BLOCK_COMPLETELY)
    }

    fun toggleBlockNotifications(enabled: Boolean) {
        _setupState.update { it.copy(blockNotifications = enabled) }
    }

    fun toggleBlockUninstall(enabled: Boolean) {
        if (enabled) {
            val engine = com.example.core.engine.AntiUninstallEngine.getInstance(
                FocusShieldApp.instance.applicationContext
            )
            if (!engine.isDeviceAdminActive()) {
                _pendingDeviceAdminRequest.value = true
                return
            }
        }
        changeProtection(weakening = !enabled) {
            FocusShieldApp.instance.preferencesRepository.updateBlockUninstall(enabled)
        }
    }

    private val _pendingDeviceAdminRequest = MutableStateFlow(false)
    val pendingDeviceAdminRequest: StateFlow<Boolean> = _pendingDeviceAdminRequest

    fun getDeviceAdminIntent(): android.content.Intent {
        val engine = com.example.core.engine.AntiUninstallEngine.getInstance(
            FocusShieldApp.instance.applicationContext
        )
        return engine.createEnableAdminIntent()
    }

    /**
     * Marks the pending device-admin request as consumed at the moment the system screen is
     * launched.
     *
     * Without this the flag stayed true for the whole round trip, so any recomposition that
     * re-ran the launching effect — a rotation being the obvious one — launched the device-admin
     * screen a second time (issue #28).
     */
    fun onDeviceAdminRequestLaunched() {
        _pendingDeviceAdminRequest.value = false
    }

    fun onDeviceAdminRequestResult() {
        _pendingDeviceAdminRequest.value = false
        val engine = com.example.core.engine.AntiUninstallEngine.getInstance(
            FocusShieldApp.instance.applicationContext
        )
        if (engine.isDeviceAdminActive()) {
            changeProtection(weakening = false) {
                FocusShieldApp.instance.preferencesRepository.updateBlockUninstall(true)
            }
        }
    }

    fun toggleBlockSplitScreen(enabled: Boolean) {
        changeProtection(weakening = !enabled) {
                FocusShieldApp.instance.preferencesRepository.updateBlockSplitScreen(enabled)
        }
    }

    fun toggleBlockFloatingWindow(enabled: Boolean) {
        changeProtection(weakening = !enabled) {
                FocusShieldApp.instance.preferencesRepository.updateBlockFloatingWindow(enabled)
        }
    }

    fun toggleDeepFocusExpanded() {
        _setupState.update { it.copy(isDeepFocusExpanded = !it.isDeepFocusExpanded) }
    }

    /**
     * Validates and starts the configured study session.
     * Returns true if successfully started, false otherwise.
     */
    fun startSession(): Boolean {
        val state = _setupState.value
        if (state.isLoadingPreferences || _isSavingProtection.value) {
            _setupState.update { it.copy(validationError = FocusShieldApp.instance.getString(R.string.protection_wait_error)) }
            return false
        }

        val pomodoroConfig = PomodoroConfig.fromMinutes(
            focusMinutes = state.pomodoroFocusMinutes,
            shortBreakMinutes = state.pomodoroShortBreakMinutes,
            longBreakMinutes = state.pomodoroLongBreakMinutes,
            cycles = state.pomodoroCycles
        )

        val effectiveStrictMode = if (state.selectedMode == SessionMode.STOPWATCH) false else state.isStrictModeEnabled

        val nowMillis = System.currentTimeMillis()
        val effectiveScheduledEndTime = if (state.selectedMode == SessionMode.TIMER && state.scheduledEndTimeMillis > nowMillis) {
            state.scheduledEndTimeMillis
        } else {
            0L
        }

        val plannedDurationMillis = when (state.selectedMode) {
            SessionMode.TIMER -> if (effectiveScheduledEndTime > 0L) {
                (effectiveScheduledEndTime - nowMillis).coerceAtLeast(1_000L)
            } else {
                state.durationMinutes * 60 * 1000L
            }
            SessionMode.POMODORO -> pomodoroConfig.focusDurationMillis
            SessionMode.STOPWATCH -> 0L
        }

        val effectiveBlocked = state.blockedAppPackages + state.permanentBlockedPackages
        val result = sessionManager.startSession(
            mode = state.selectedMode,
            subject = state.selectedSubject,
            topic = state.selectedTopic,
            goal = state.sessionGoal,
            plannedDurationMillis = plannedDurationMillis,
            pomodoroConfig = pomodoroConfig,
            isAppBlocking = state.isAppBlockingEnabled,
            isStrictMode = effectiveStrictMode,
            strictModeConfig = state.strictModeConfig.copy(enabled = effectiveStrictMode),
            isStudyChannels = state.isStudyChannelsEnabled,
            isBrowserStudyMode = state.isBrowserStudyModeEnabled,
            blockYouTubeShorts = state.blockYouTubeShorts,
            blockYouTubeHomeFeed = state.blockYouTubeHomeFeed,
            blockAdultWebsites = state.blockAdultWebsites,
            blockedAppPackages = effectiveBlocked,
            blockNotifications = state.blockNotifications,
            defaultBreakMinutes = state.breakDurationMinutes.coerceAtLeast(1),
            scheduledEndTimeMillis = effectiveScheduledEndTime,
            maxBreaks = if (state.selectedMode != SessionMode.POMODORO) state.numberOfBreaks else Int.MAX_VALUE
        )

        return result.fold(
            onSuccess = { session ->
                _setupState.update { it.copy(validationError = null, scheduledEndTimeMillis = 0L) }
                try {
                    val context = FocusShieldApp.instance
                    if (effectiveStrictMode) {
                        val strictDuration = when (state.selectedMode) {
                            SessionMode.TIMER -> plannedDurationMillis
                            SessionMode.POMODORO -> pomodoroConfig.focusDurationMillis * pomodoroConfig.totalCycles
                            SessionMode.STOPWATCH -> 0L
                        }
                        com.example.feature.session.engine.StrictModeEngine.instance.startStrictMode(
                            context = context,
                            sessionId = session.id,
                            mode = state.selectedMode,
                            durationMillis = strictDuration
                        )
                    }
                    sessionManager.saveActiveSessionToDisk(context)
                    com.example.feature.session.service.FocusSessionForegroundService.start(context)
                    val durationMin = if (session.plannedDurationMillis > 0) ((session.plannedDurationMillis + 59_999L) / 60000L).toInt() else state.durationMinutes
                    com.example.feature.session.notification.SessionNotificationHelper.notifySessionStarted(
                        context = context,
                        subject = session.subject,
                        topic = session.topic,
                        durationMinutes = durationMin
                    )
                } catch (e: Exception) {
                    // Ignore in headless test environments
                }
                true
            },
            onFailure = { error ->
                _setupState.update { it.copy(validationError = error.message) }
                false
            }
        )
    }

    fun startBreak(durationMinutes: Int = sessionManager.activeSession.value?.defaultBreakMinutes ?: 5): ManualBreakInfo? {
        val result = sessionManager.startBreak(durationMinutes)
        try {
            sessionManager.saveActiveSessionToDisk(FocusShieldApp.instance)
        } catch (e: Exception) { }
        return result
    }

    fun endBreakEarly(): ManualBreakInfo? {
        val result = sessionManager.endBreakEarly()
        try {
            sessionManager.saveActiveSessionToDisk(FocusShieldApp.instance)
        } catch (e: Exception) { }
        return result
    }

    fun togglePause() {
        val active = activeSessionState.value
        if (active.isStrictModeEnabled && active.mode != SessionMode.STOPWATCH && !active.isSessionCompleted) {
            // Strict Mode: pause is guarded
            return
        }
        sessionManager.togglePause()
        try {
            sessionManager.saveActiveSessionToDisk(FocusShieldApp.instance)
        } catch (e: Exception) { }
    }

    fun pauseSession() {
        val active = activeSessionState.value
        if (active.isStrictModeEnabled && active.mode != SessionMode.STOPWATCH && !active.isSessionCompleted) {
            return
        }
        sessionManager.pauseSession()
        try {
            sessionManager.saveActiveSessionToDisk(FocusShieldApp.instance)
        } catch (e: Exception) { }
    }

    fun resumeSession() {
        sessionManager.resumeSession()
        try {
            sessionManager.saveActiveSessionToDisk(FocusShieldApp.instance)
        } catch (e: Exception) { }
    }

    fun recordLap(): LapItem? {
        return sessionManager.recordLap()
    }

    fun skipPomodoroPhase() {
        sessionManager.skipPomodoroPhase()
        try {
            sessionManager.saveActiveSessionToDisk(FocusShieldApp.instance)
        } catch (e: Exception) { }
    }

    fun endSession(): FocusSession? {
        val active = activeSessionState.value
        if (active.isStrictModeEnabled && active.mode != SessionMode.STOPWATCH && !active.isSessionCompleted) {
            if (!com.example.feature.session.engine.StrictModeEngine.instance.canEndSession()) {
                return null
            }
        }
        val current = sessionManager.endSession()
        try {
            val context = FocusShieldApp.instance
            com.example.feature.session.engine.StrictModeEngine.instance.onSessionCompleted(context)
            sessionManager.clearActiveSessionFromDisk(context)
            com.example.feature.session.service.FocusSessionForegroundService.stop(context)
        } catch (e: Exception) { }
        if (current != null && _pendingSessionSummary.value?.sessionId != current.id) {
            // Build summary data for user review and explicit Save/Don't Save decision
            val summary = buildSummaryData(current, isCompleted = true, isCancelled = false)
            cachePendingSessionSummary(summary)
            fetchDistractionsBlockedCountAsync(current.id)
        }
        return current
    }

    fun cancelSession(): FocusSession? {
        val active = activeSessionState.value
        if (active.isStrictModeEnabled && active.mode != SessionMode.STOPWATCH && !active.isSessionCompleted) {
            if (!com.example.feature.session.engine.StrictModeEngine.instance.canEndSession()) {
                return null
            }
        }
        val current = sessionManager.cancelSession()
        try {
            val context = FocusShieldApp.instance
            com.example.feature.session.engine.StrictModeEngine.instance.onSessionCompleted(context)
            sessionManager.clearActiveSessionFromDisk(context)
            com.example.feature.session.service.FocusSessionForegroundService.stop(context)
        } catch (e: Exception) { }
        if (current != null) {
            // Build summary data for user review and explicit Save/Don't Save decision
            val summary = buildSummaryData(current, isCompleted = false, isCancelled = true)
            cachePendingSessionSummary(summary)
            fetchDistractionsBlockedCountAsync(current.id)
        }
        return current
    }

    /**
     * Builds complete telemetry and metrics summary from a finished FocusSession.
     */
    fun buildSummaryData(
        session: FocusSession,
        isCompleted: Boolean,
        isCancelled: Boolean
    ): SessionSummaryData {
        val actualStudyTime = com.example.feature.analytics.domain.ActualStudyTimeCalculator.calculatePureStudyDuration(
            session = session,
            isCompleted = isCompleted
        )
        val now = System.currentTimeMillis()
        val completedCycles = if (session.mode == SessionMode.POMODORO) {
            if (isCompleted) session.totalCycles else (session.currentCycle - 1).coerceAtLeast(0)
        } else 0

        val isYouTubeStudyMode = _setupState.value.isYouTubeStudyModeEnabled || session.isStudyChannelsEnabled

        return SessionSummaryData(
            sessionId = session.id,
            mode = session.mode,
            subject = session.subject,
            topic = session.topic,
            goal = session.goal,
            startedAt = session.startedAt,
            endedAt = now,
            plannedDurationMillis = session.plannedDurationMillis,
            pureStudyDurationMillis = actualStudyTime,
            totalBreakDurationMillis = session.totalBreakDurationMillis,
            isCompleted = isCompleted,
            isCancelled = isCancelled,
            isStrictModeEnabled = session.isStrictModeEnabled,
            isAppBlockingEnabled = session.isAppBlockingEnabled,
            isStudyChannelsEnabled = session.isStudyChannelsEnabled,
            isYouTubeStudyModeEnabled = isYouTubeStudyMode,
            isBrowserStudyModeEnabled = session.isBrowserStudyModeEnabled || _setupState.value.isBrowserStudyModeEnabled,
            blockedAppsCount = session.blockedAppPackages.size,
            distractionsBlockedCount = 0,
            completedPomodoroCycles = completedCycles,
            totalPomodoroCycles = session.totalCycles,
            lapsCount = session.laps.size,
            rawSession = session
        )
    }

    private fun restorePendingSessionSummary() {
        try {
            val restored = PendingSessionSummaryStore.load(FocusShieldApp.instance) ?: return
            _pendingSessionSummary.value = restored
            fetchDistractionsBlockedCountAsync(restored.sessionId)
        } catch (e: Exception) {
            // Ignore in isolated unit test environments without Application context
        }
    }

    /**
     * Shows [summary] and mirrors it to disk until the user answers Save / Don't Save.
     */
    private fun cachePendingSessionSummary(summary: SessionSummaryData) {
        _pendingSessionSummary.value = summary
        try {
            PendingSessionSummaryStore.save(FocusShieldApp.instance, summary)
        } catch (e: Exception) {
            // Ignore in isolated unit test environments without Application context
        }
    }

    private fun fetchDistractionsBlockedCountAsync(sessionId: String) {
        viewModelScope.launch {
            try {
                val db = FocusShieldApp.instance.database
                val count = db.blockedAttemptDao().getAttemptCountForSession(sessionId)
                _pendingSessionSummary.update { current ->
                    current?.copy(distractionsBlockedCount = count)?.also { updated ->
                        // Keep the persisted copy in step with the async count so a relaunch
                        // restores the same summary the user was looking at.
                        try {
                            PendingSessionSummaryStore.save(FocusShieldApp.instance, updated)
                        } catch (e: Exception) {
                            // Ignore in isolated unit test environments
                        }
                    }
                }
            } catch (e: Exception) {
                // Ignore in isolated unit test environments
            }
        }
    }

    /**
     * User clicked "Save Session": stores the session data into local Room database and cloud sync.
     * Suspends until the database write completes before triggering the navigation callback.
     */
    fun savePendingSession(onComplete: () -> Unit = {}) {
        val summary = _pendingSessionSummary.value
        val session = summary?.rawSession ?: sessionManager.activeSession.value
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            if (_isSavingSession.value) return@launch
            _isSavingSession.value = true
            _sessionSaveError.value = null
            val saved = if (session != null) {
                withContext(NonCancellable) {
                    persistSessionRecordSync(
                        session = session,
                        isCompleted = summary?.isCompleted ?: true,
                        isCancelled = summary?.isCancelled ?: false,
                        forcedActualDuration = summary?.pureStudyDurationMillis,
                        // A restored summary can be saved hours after the session actually ended;
                        // keep the history row on the time the user saw, not the save tap.
                        forcedEndTime = summary?.endedAt?.takeIf { it > 0L }
                    )
                }
            } else {
                true
            }
            _isSavingSession.value = false
            if (!saved) {
                // Keep the summary (and its Save button) on screen so the user can retry instead
                // of silently discarding a session that was never recorded.
                _sessionSaveError.value = FocusShieldApp.instance.getString(R.string.session_save_error)
                return@launch
            }
            resetToIdle(force = true)
            onComplete()
            // Clear pending summary state after navigation completes so no blank screen flashes
            _pendingSessionSummary.value = null
        }
    }

    /**
     * User clicked "Don't Save": discards session data without writing to database.
     */
    fun discardPendingSession(onComplete: () -> Unit = {}) {
        resetToIdle(force = true)
        onComplete()
        _pendingSessionSummary.value = null
    }

    fun resetToIdle(force: Boolean = false) {
        if (!force) {
            val current = sessionManager.activeSession.value
            val state = sessionManager.sessionState.value
            if (current != null &&
                !current.isCompleted &&
                !current.isCancelled &&
                (state == SessionState.RUNNING || state == SessionState.PAUSED)
            ) {
                return
            }
        }
        sessionManager.resetToIdle()
        _setupState.update {
            it.copy(
                planId = null,
                selectedSubject = "",
                selectedTopic = "",
                sessionGoal = "",
                startTime = "",
                endTime = "",
                scheduledEndTimeMillis = 0L,
                validationError = null
            )
        }
        try {
            val context = FocusShieldApp.instance
            sessionManager.clearActiveSessionFromDisk(context)
            PendingSessionSummaryStore.clear(context)
            com.example.feature.session.service.FocusSessionForegroundService.stop(context)
        } catch (e: Exception) { }
    }

    /**
     * Returns true when the session is safely recorded (or was already recorded). A failed write
     * returns false and leaves the summary available for a retry.
     */
    private suspend fun persistSessionRecordSync(
        session: FocusSession,
        isCompleted: Boolean,
        isCancelled: Boolean,
        forcedActualDuration: Long? = null,
        forcedEndTime: Long? = null
    ): Boolean {
        // Atomic check-and-add: add() returns false if already present, preventing duplicate persists.
        if (!persistedSessionIds.add(session.id)) return true

        val calculatedStudyTime = com.example.feature.analytics.domain.ActualStudyTimeCalculator.calculatePureStudyDuration(
            session = session,
            isCompleted = isCompleted
        )

        // Ensure test sessions (e.g. running for 2-10 seconds) record valid positive elapsed time
        val elapsedFromStart = (System.currentTimeMillis() - session.startedAt).coerceAtLeast(0L)
        val finalStudyTime = when {
            forcedActualDuration != null && forcedActualDuration > 0L -> forcedActualDuration
            calculatedStudyTime > 0L -> calculatedStudyTime
            elapsedFromStart > 0L -> elapsedFromStart
            else -> 1000L // Minimum 1 second for a recorded session
        }

        try {
            sessionRepositoryProvider().recordSession(
                session = session,
                actualStudyDurationMillis = finalStudyTime,
                isCompleted = isCompleted,
                isCancelled = isCancelled,
                endTime = forcedEndTime ?: System.currentTimeMillis()
            )
        } catch (cancelled: CancellationException) {
            persistedSessionIds.remove(session.id)
            throw cancelled
        } catch (exception: Exception) {
            // Let a retry try again instead of remembering a write that never landed.
            persistedSessionIds.remove(session.id)
            android.util.Log.e("SessionViewModel", "Unable to record completed session", exception)
            return false
        }

        // Offer a scratch card reward for eligible completed sessions
        if (isCompleted) {
            try {
                val app = FocusShieldApp.instance
                val studyMinutes = (finalStudyTime / 60_000L).toInt()
                val summary = app.analyticsRepository.todaySummaryFlow.first()
                val card = app.scratchCardRepository.createCardIfEligible(
                    sessionId = session.id,
                    subject = session.subject,
                    studyMinutes = studyMinutes,
                    currentStreak = summary.currentStreakDays,
                    allTimeStudyMillis = summary.allTimeStudyTimeMillis
                )
                if (card != null) {
                    _pendingScratchCard.value = card
                }
            } catch (e: Exception) {
                // Scratch card is a bonus feature; never let it break session persistence
            }
        }
        return true
    }

    // ---------------------------------------------------------------------
    // Scratch Card Rewards
    // ---------------------------------------------------------------------

    private val _pendingScratchCard = MutableStateFlow<com.example.data.local.entity.ScratchCardEntity?>(null)

    /** Latest un-revealed scratch card earned by a completed session. */
    val pendingScratchCard: StateFlow<com.example.data.local.entity.ScratchCardEntity?> = _pendingScratchCard.asStateFlow()

    /** Called when the user finishes scratching: persists the reveal state. */
    fun onScratchCardRevealed() {
        val card = _pendingScratchCard.value ?: return
        try {
            FocusShieldApp.instance.scratchCardRepository.markRevealedAsync(card.sessionId)
        } catch (e: Exception) {
            // Ignore in isolated unit test environments
        }
    }

    /** Clears the dialog without marking it revealed (used on Collect/dismiss). */
    fun dismissScratchCard() {
        _pendingScratchCard.value = null
    }
}
