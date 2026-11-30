package com.example.feature.session.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.FocusShieldApp
import com.example.R
import com.example.core.accessibility.AccessibilityFeaturePromptInfo
import com.example.core.accessibility.AccessibilityHelper
import com.example.core.accessibility.AccessibilityPermissionRequiredDialog
import com.example.core.design.FocusColors
import com.example.core.permission.FocusPermissionManager
import com.example.data.model.SessionMode
import com.example.feature.session.SessionViewModel
import com.example.feature.session.SpecialAppOption
import kotlinx.coroutines.launch

/**
 * The pages of the session setup flow. All of them live inside the **one** ModalBottomSheet opened
 * by [FocusSessionSetupSheet].
 *
 * Ordinals are preserved (`SetupSubViewNavigationTest`) for state restoration.
 */
internal enum class SetupSubView {
    MAIN,
    FOCUS_TIME,
    BREAK,
    SELECT_APPS,
    WEBSITE_BLOCKER,
    YOUTUBE_CHANNELS,
    ULTRA_FOCUS
}

internal fun SetupSubView.backTarget(): SetupSubView? = when (this) {
    SetupSubView.MAIN -> null
    SetupSubView.FOCUS_TIME,
    SetupSubView.BREAK,
    SetupSubView.SELECT_APPS,
    SetupSubView.ULTRA_FOCUS -> SetupSubView.MAIN
    SetupSubView.WEBSITE_BLOCKER,
    SetupSubView.YOUTUBE_CHANNELS -> SetupSubView.SELECT_APPS
}

private val SetupSubViewSaver: Saver<SetupSubView, Int> = Saver(
    save = { it.ordinal },
    restore = { ordinal -> SetupSubView.entries.getOrNull(ordinal) ?: SetupSubView.MAIN }
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusSessionSetupSheet(
    viewModel: SessionViewModel,
    onDismiss: () -> Unit,
    onStartFocus: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val setupState by viewModel.setupState.collectAsStateWithLifecycle()
    val protectionError by viewModel.protectionError.collectAsStateWithLifecycle()
    val customSubjects by viewModel.customSubjects.collectAsStateWithLifecycle()
    val isSavingProtection by viewModel.isSavingProtection.collectAsStateWithLifecycle()
    val approvedChannels by FocusShieldApp.instance.studyChannelRepository.approvedChannels
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val youtubePromptTitle = stringResource(R.string.session_sheet_youtube_prompt)
    val youtubePromptReason = stringResource(R.string.session_sheet_youtube_reason)
    val browserPromptTitle = stringResource(R.string.session_sheet_browser_prompt)
    val browserPromptReason = stringResource(R.string.session_sheet_browser_reason)
    val uninstallPromptTitle = stringResource(R.string.session_sheet_uninstall_prompt)
    val uninstallPromptReason = stringResource(R.string.session_sheet_uninstall_reason)
    val splitPromptTitle = stringResource(R.string.session_sheet_split_prompt)
    val splitPromptReason = stringResource(R.string.session_sheet_split_reason)
    val floatingPromptTitle = stringResource(R.string.session_sheet_floating_prompt)
    val floatingPromptReason = stringResource(R.string.session_sheet_floating_reason)

    var activeSubView by rememberSaveable(stateSaver = SetupSubViewSaver) {
        mutableStateOf(SetupSubView.MAIN)
    }
    var pendingAccessibilityPrompt by remember { mutableStateOf<AccessibilityFeaturePromptInfo?>(null) }

    var showProtectionSetupDialog by remember { mutableStateOf(false) }
    var permissionStatus by remember {
        mutableStateOf(FocusPermissionManager.getProtectionPermissionStatus(context))
    }
    val refreshPermissions: () -> Unit = {
        permissionStatus = FocusPermissionManager.getProtectionPermissionStatus(context)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                AccessibilityHelper.updateState(context)
                refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val pendingDeviceAdminRequest by viewModel.pendingDeviceAdminRequest.collectAsStateWithLifecycle()
    val deviceAdminLauncher = rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.onDeviceAdminRequestResult()
    }

    LaunchedEffect(pendingDeviceAdminRequest) {
        if (pendingDeviceAdminRequest) {
            viewModel.onDeviceAdminRequestLaunched()
            deviceAdminLauncher.launch(viewModel.getDeviceAdminIntent())
        }
    }

    val tryStartFocus: () -> Unit = {
        val effectivePackages = setupState.blockedAppPackages + setupState.permanentBlockedPackages
        val requiresProtection = setupState.isAppBlockingEnabled && (
            effectivePackages.isNotEmpty() ||
                setupState.isYouTubeStudyModeEnabled ||
                setupState.isBrowserStudyModeEnabled
            )
        val hasMandatory = FocusPermissionManager.areMandatoryPermissionsGranted(
            context,
            requiresBlocking = requiresProtection
        )
        if (requiresProtection && !hasMandatory) {
            refreshPermissions()
            showProtectionSetupDialog = true
        } else if (viewModel.startSession()) {
            onStartFocus()
        }
    }

    val coroutineScope = rememberCoroutineScope()
    val closeSheet: () -> Unit = {
        coroutineScope.launch {
            try {
                sheetState.hide()
            } finally {
                onDismiss()
            }
        }
    }

    val handleSheetDismissRequest: () -> Unit = {
        val back = activeSubView.backTarget()
        if (back != null) {
            activeSubView = back
            coroutineScope.launch { sheetState.show() }
        } else {
            onDismiss()
        }
    }

    ModalBottomSheet(
        onDismissRequest = handleSheetDismissRequest,
        sheetState = sheetState,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false),
        containerColor = FocusColors.Surface,
        contentColor = FocusColors.TextPrimary,
        dragHandle = null,
        modifier = modifier
    ) {
        androidx.activity.compose.BackHandler(enabled = true) {
            val back = activeSubView.backTarget()
            if (back != null) {
                activeSubView = back
            } else {
                closeSheet()
            }
        }

        AnimatedContent(
            targetState = activeSubView,
            transitionSpec = {
                if (targetState == SetupSubView.MAIN || initialState == SetupSubView.MAIN) {
                    ContentTransform(
                        targetContentEnter = slideInVertically(tween(220)) { it / 6 } + fadeIn(tween(220)),
                        initialContentExit = slideOutVertically(tween(180)) { -it / 6 } + fadeOut(tween(180)),
                        sizeTransform = null
                    )
                } else {
                    ContentTransform(
                        targetContentEnter = fadeIn(tween(160)),
                        initialContentExit = fadeOut(tween(120)),
                        sizeTransform = null
                    )
                }
            },
            contentKey = { it },
            modifier = Modifier.fillMaxWidth()
        ) { subView ->
            when (subView) {
                SetupSubView.MAIN -> {
                    ReferenceSessionSetupContent(
                        setupState = setupState,
                        customSubjects = customSubjects,
                        onToggleSubjectTag = viewModel::toggleSubjectTag,
                        onAddSubjectTag = viewModel::addCustomSubjectTag,
                        onModeSelected = { viewModel.selectMode(it) },
                        onOpenFocusTimePicker = { activeSubView = SetupSubView.FOCUS_TIME },
                        onOpenBreakPicker = { activeSubView = SetupSubView.BREAK },
                        onOpenSelectApps = { activeSubView = SetupSubView.SELECT_APPS },
                        onOpenUltraFocus = { activeSubView = SetupSubView.ULTRA_FOCUS },
                        errorMessage = protectionError ?: setupState.validationError,
                        onDismissError = {
                            viewModel.clearProtectionError()
                            viewModel.clearSetupError()
                        },
                        onContinue = tryStartFocus
                    )
                }

                SetupSubView.FOCUS_TIME -> {
                    val currentMinutes = if (setupState.selectedMode == SessionMode.POMODORO) {
                        setupState.pomodoroFocusMinutes
                    } else {
                        setupState.durationMinutes
                    }
                    FocusTimePickerSheet(
                        selectedMinutes = currentMinutes,
                        onMinutesSelect = { mins ->
                            if (setupState.selectedMode == SessionMode.POMODORO) {
                                viewModel.setPomodoroFocusMinutes(mins)
                            }
                            viewModel.setDuration(mins)
                        },
                        onClose = { activeSubView = SetupSubView.MAIN }
                    )
                }

                SetupSubView.BREAK -> {
                    BreakSetupSheet(
                        numberOfBreaks = setupState.numberOfBreaks,
                        breakDurationMinutes = setupState.breakDurationMinutes,
                        onNumberOfBreaksChange = { viewModel.setNumberOfBreaks(it) },
                        onBreakDurationChange = { viewModel.setBreakDuration(it) },
                        onBack = { activeSubView = SetupSubView.MAIN }
                    )
                }

                SetupSubView.SELECT_APPS -> {
                    SelectAppsToBlockSheet(
                        youtubeOption = setupState.youtubeOption,
                        browserOption = setupState.browserOption,
                        isDistractingMasterEnabled = setupState.isDistractingMasterEnabled,
                        blockedAppPackages = setupState.blockedAppPackages,
                        permanentBlockedPackages = setupState.permanentBlockedPackages,
                        approvedChannelCount = approvedChannels.size,
                        blockYouTubeShorts = setupState.blockYouTubeShorts,
                        onBlockYouTubeShortsChange = viewModel::toggleYouTubeBlockShorts,
                        blockYouTubeHomeFeed = setupState.blockYouTubeHomeFeed,
                        onBlockYouTubeHomeFeedChange = viewModel::toggleYouTubeBlockHomeFeed,
                        blockAdultWebsites = setupState.blockAdultWebsites,
                        onBlockAdultWebsitesChange = viewModel::toggleBlockAdultWebsites,
                        onToggleOtherApps = viewModel::toggleAppGroupBlocked,
                        onYoutubeOptionChange = { option ->
                            if (option == SpecialAppOption.STUDY_MODE && !AccessibilityHelper.isAccessibilityServiceEnabled(context)) {
                                pendingAccessibilityPrompt = AccessibilityFeaturePromptInfo(
                                    title = youtubePromptTitle,
                                    description = youtubePromptReason,
                                    onGranted = { viewModel.setYoutubeOption(SpecialAppOption.STUDY_MODE) }
                                )
                            } else {
                                viewModel.setYoutubeOption(option)
                            }
                        },
                        onBrowserOptionChange = { option ->
                            if (option == SpecialAppOption.STUDY_MODE && !AccessibilityHelper.isAccessibilityServiceEnabled(context)) {
                                pendingAccessibilityPrompt = AccessibilityFeaturePromptInfo(
                                    title = browserPromptTitle,
                                    description = browserPromptReason,
                                    onGranted = { viewModel.setBrowserOption(SpecialAppOption.STUDY_MODE) }
                                )
                            } else {
                                viewModel.setBrowserOption(option)
                            }
                        },
                        onToggleDistractingMaster = { enabled, allPkgs -> viewModel.toggleDistractingMaster(enabled, allPkgs) },
                        onToggleAppBlocked = { pkg, blocked -> viewModel.toggleAppBlocked(pkg, blocked) },
                        onOpenYouTubeChannels = { activeSubView = SetupSubView.YOUTUBE_CHANNELS },
                        onOpenWebsiteBlocker = { activeSubView = SetupSubView.WEBSITE_BLOCKER },
                        onClose = { activeSubView = SetupSubView.MAIN }
                    )
                }

                SetupSubView.WEBSITE_BLOCKER -> {
                    com.example.feature.websiteblocker.ui.WebsiteBlockerSheetContent(
                        onDismiss = { activeSubView = SetupSubView.SELECT_APPS },
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(0.84f)
                    )
                }

                SetupSubView.YOUTUBE_CHANNELS -> {
                    com.example.feature.channels.YouTubeStudyChannelContent(
                        onDismiss = { activeSubView = SetupSubView.SELECT_APPS },
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(0.84f)
                    )
                }

                SetupSubView.ULTRA_FOCUS -> {
                    UltraFocusSettingsContent(
                        setupState = setupState,
                        isSaving = isSavingProtection,
                        onBack = { activeSubView = SetupSubView.MAIN },
                        onToggleStrict = viewModel::toggleSessionStrictMode,
                        onToggleStudyMode = { enabled ->
                            if (enabled && !AccessibilityHelper.isAccessibilityServiceEnabled(context)) {
                                pendingAccessibilityPrompt = AccessibilityFeaturePromptInfo(
                                    title = youtubePromptTitle,
                                    description = youtubePromptReason,
                                    onGranted = { viewModel.toggleYouTubeStudyMode(true) }
                                )
                            } else {
                                viewModel.toggleYouTubeStudyMode(enabled)
                            }
                        },
                        onToggleUninstall = { enabled ->
                            if (enabled && !AccessibilityHelper.isAccessibilityServiceEnabled(context)) {
                                pendingAccessibilityPrompt = AccessibilityFeaturePromptInfo(
                                    title = uninstallPromptTitle,
                                    description = uninstallPromptReason,
                                    onGranted = { viewModel.toggleBlockUninstall(true) }
                                )
                            } else {
                                viewModel.toggleBlockUninstall(enabled)
                            }
                        },
                        onToggleNotifications = viewModel::toggleBlockNotifications,
                        onToggleSplitScreen = { enabled ->
                            if (enabled && !AccessibilityHelper.isAccessibilityServiceEnabled(context)) {
                                pendingAccessibilityPrompt = AccessibilityFeaturePromptInfo(
                                    title = splitPromptTitle,
                                    description = splitPromptReason,
                                    onGranted = { viewModel.toggleBlockSplitScreen(true) }
                                )
                            } else {
                                viewModel.toggleBlockSplitScreen(enabled)
                            }
                        },
                        onToggleFloatingWindow = { enabled ->
                            if (enabled && !AccessibilityHelper.isAccessibilityServiceEnabled(context)) {
                                pendingAccessibilityPrompt = AccessibilityFeaturePromptInfo(
                                    title = floatingPromptTitle,
                                    description = floatingPromptReason,
                                    onGranted = { viewModel.toggleBlockFloatingWindow(true) }
                                )
                            } else {
                                viewModel.toggleBlockFloatingWindow(enabled)
                            }
                        },
                        errorMessage = protectionError ?: setupState.validationError,
                        onDismissError = {
                            viewModel.clearProtectionError()
                            viewModel.clearSetupError()
                        },
                        onStartFocus = tryStartFocus
                    )
                }
            }
        }
    }

    if (showProtectionSetupDialog) {
        ProtectionSetupDialog(
            permissionStatus = permissionStatus,
            onRefreshPermissions = refreshPermissions,
            onConfirmStart = {
                showProtectionSetupDialog = false
                if (viewModel.startSession()) onStartFocus()
            },
            onStartWithoutBlocking = {
                showProtectionSetupDialog = false
                viewModel.toggleAppBlocking(false)
                viewModel.setYoutubeOption(SpecialAppOption.ALLOW_COMPLETELY)
                viewModel.setBrowserOption(SpecialAppOption.ALLOW_COMPLETELY)
                if (viewModel.startSession()) onStartFocus()
            },
            onDismiss = { showProtectionSetupDialog = false }
        )
    }

    pendingAccessibilityPrompt?.let { promptInfo ->
        AccessibilityPermissionRequiredDialog(
            featureTitle = promptInfo.title,
            featureDescription = promptInfo.description,
            onDismissRequest = { pendingAccessibilityPrompt = null },
            onPermissionGranted = {
                promptInfo.onGranted()
                pendingAccessibilityPrompt = null
            }
        )
    }
}
