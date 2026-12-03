package com.example.feature.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.shadow
import com.example.core.util.DeviceUsageStatsHelper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.design.FocusCardStyle
import com.example.core.design.FocusColors
import com.example.core.design.FocusShapes
import com.example.core.design.FocusSpacing
import com.example.core.design.FocusType
import com.example.core.design.focusCard
import com.example.core.ui.BottomTab
import com.example.core.ui.FocusBottomNavigation
import com.example.core.ui.FocusHeader
import com.example.core.ui.FocusLottieAnimation
import com.example.core.ui.FocusSessionCard
import com.example.core.ui.QuickActionCard
import com.example.core.ui.StudyAndUsageStatsRow
import com.example.core.ui.StudyPlanRow
import com.example.core.ui.TodayPlanSummaryCard
import com.example.data.model.QuickActionType
import com.example.data.model.StudyPlanItem
import com.example.data.repository.StudyPlanRepository

/**
 * Screen 1: FocusShield Home Dashboard.
 * Accurately implements the reference design with comprehensive Today's Plan management.
 */

@Composable
private fun HomeSessionSection(
    viewModel: HomeViewModel,
    onNavigateToActiveSession: () -> Unit,
    onStartSession: () -> Unit
) {
    val session by viewModel.sessionUiState.collectAsStateWithLifecycle()

    Box(
        modifier = Modifier
            .padding(horizontal = FocusSpacing.screenHorizontal)
            .padding(bottom = 10.dp)
    ) {
        FocusSessionCard(
            isActive = session.isSessionActive,
            timeString = session.timeRemainingString,
            subjectName = session.subject.ifBlank { "Focus Session" },
            subtitleText = session.pomodoroCycleText
                ?: if (session.isSessionActive) {
                    if (session.topic.isNotBlank()) "${session.topic} • Active" else "Active Session"
                } else null,
            isPaused = session.isPaused,
            isStrictMode = session.isStrictModeEnabled,
            onTogglePause = { viewModel.toggleSessionPause() },
            onCardClick = {
                if (session.isSessionActive) {
                    onNavigateToActiveSession()
                } else {
                    onStartSession()
                }
            },
            onStartSessionClick = onStartSession
        )
    }
}


@Composable
private fun TodayPlanEmptyState(
    onNavigateToPlannerTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = FocusShapes.card,
        color = FocusColors.Surface,
        border = BorderStroke(1.dp, FocusColors.CardBorderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .clickable { onNavigateToPlannerTab() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.CalendarToday,
                contentDescription = null,
                tint = FocusColors.TextMuted,
                modifier = Modifier.size(32.dp)
            )
            Text(
                text = "No study plans for today",
                style = MaterialTheme.typography.titleMedium.copy(
                    color = FocusColors.TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            )
            Text(
                text = "Tap here to open the Planner and schedule your focus blocks for today",
                style = MaterialTheme.typography.bodySmall.copy(
                    color = FocusColors.TextSecondary,
                    textAlign = TextAlign.Center
                )
            )
        }
    }
}

@Composable
private fun HomeUpdateBanner(
    updateState: com.example.feature.update.domain.UpdateState,
    onPrimaryAction: () -> Unit,
    onOpenDetails: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accentColor = when (updateState) {
        is com.example.feature.update.domain.UpdateState.Downloaded -> FocusColors.EmeraldSuccess
        is com.example.feature.update.domain.UpdateState.Downloading -> FocusColors.CyanBlue
        else -> FocusColors.Primary
    }

    val titleText = when (updateState) {
        is com.example.feature.update.domain.UpdateState.UpdateAvailable ->
            "Update v${updateState.info.versionName} Available"
        is com.example.feature.update.domain.UpdateState.Downloading -> {
            val pct = updateState.progress.percent
            if (pct != null) "Downloading Update ($pct%)" else "Downloading Update…"
        }
        is com.example.feature.update.domain.UpdateState.Downloaded ->
            "Update v${updateState.info.versionName} Ready — Restart App"
        else -> "Update Available"
    }

    val subtitleText = when (updateState) {
        is com.example.feature.update.domain.UpdateState.UpdateAvailable ->
            "A new GitHub release is ready to download and install."
        is com.example.feature.update.domain.UpdateState.Downloading ->
            "Downloading in the background. Tap to view live progress."
        is com.example.feature.update.domain.UpdateState.Downloaded ->
            "Download complete! Tap to install and restart FocusShield."
        else -> ""
    }

    val actionLabel = when (updateState) {
        is com.example.feature.update.domain.UpdateState.UpdateAvailable -> "Update"
        is com.example.feature.update.domain.UpdateState.Downloading -> "Progress"
        is com.example.feature.update.domain.UpdateState.Downloaded -> "Restart"
        else -> "Open"
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(FocusShapes.card)
            .background(accentColor.copy(alpha = 0.10f))
            .border(1.dp, accentColor.copy(alpha = 0.30f), FocusShapes.card)
            .clickable { onOpenDetails() }
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("home_update_banner")
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentColor.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = androidx.compose.material.icons.Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = FocusColors.TextPrimary,
                            fontSize = 14.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = FocusColors.TextSecondary,
                            fontSize = 11.sp
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accentColor,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onPrimaryAction() }
                        .testTag("home_update_banner_action_button")
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = FocusColors.TextOnDark,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        ),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }

            if (updateState is com.example.feature.update.domain.UpdateState.Downloading) {
                Spacer(modifier = Modifier.height(8.dp))
                val barModifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(50))
                if (updateState.progress.isDeterminate) {
                    androidx.compose.material3.LinearProgressIndicator(
                        progress = { updateState.progress.fraction },
                        modifier = barModifier,
                        color = accentColor,
                        trackColor = FocusColors.SurfaceSubtle
                    )
                } else {
                    androidx.compose.material3.LinearProgressIndicator(
                        modifier = barModifier,
                        color = accentColor,
                        trackColor = FocusColors.SurfaceSubtle
                    )
                }
            }
        }
    }
}

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    sessionViewModel: com.example.feature.session.SessionViewModel = androidx.lifecycle.viewmodel.compose.viewModel(),
    onNavigateToStartSession: () -> Unit,
    onNavigateToActiveSession: () -> Unit,
    onNavigateToModeSelection: () -> Unit,
    onNavigateToPlannerTab: () -> Unit,
    onNavigateToStatsTab: () -> Unit,
    onNavigateToBlocksTab: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onNavigateToStudyChannels: () -> Unit = {},
    onNavigateToBlockedApps: () -> Unit = {},
    onNavigateToAppLimits: () -> Unit = {},
    onNavigateToStrictMode: () -> Unit = {},
    onNavigateToDigitalWellbeing: () -> Unit = onNavigateToStatsTab,
    onStartPlanSession: (StudyPlanItem) -> Unit = {},
    onNavigateToUpdate: () -> Unit = {},
    showUpdateDot: Boolean = false,
    updateState: com.example.feature.update.domain.UpdateState = com.example.feature.update.domain.UpdateState.Idle,
    onUpdateBannerAction: () -> Unit = onNavigateToUpdate,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val dockState = com.example.core.design.rememberFocusDockState()
    var showAddEditDialog by remember { mutableStateOf(false) }
    var editingPlan by remember { mutableStateOf<StudyPlanItem?>(null) }
    var planToDelete by remember { mutableStateOf<StudyPlanItem?>(null) }
    var showFocusSetupSheet by remember { mutableStateOf(false) }

    if (showFocusSetupSheet) {
        com.example.feature.session.ui.FocusSessionSetupSheet(
            viewModel = sessionViewModel,
            onDismiss = { showFocusSetupSheet = false },
            onStartFocus = {
                showFocusSetupSheet = false
                onNavigateToActiveSession()
            }
        )
    }

    // The reference recording uses a calm, immersive focus dashboard as its home surface. Keep
    // the existing HomeViewModel/session plumbing and navigation callbacks, but render the new
    // visual shell here so every existing action remains connected.
    RegainFocusHome(
        viewModel = viewModel,
        onStartFocus = {
            val active = com.example.feature.session.engine.FocusSessionManager.instance.activeSession.value
            if (active != null && (active.isRunning || active.isPaused)) onNavigateToActiveSession()
            else showFocusSetupSheet = true
        },
        onNavigateToActiveSession = onNavigateToActiveSession,
        onNavigateToPlanner = onNavigateToPlannerTab,
        onNavigateToChat = onNavigateToStatsTab,
        onNavigateToBlocks = onNavigateToBlocksTab,
        onProfile = onNavigateToProfile,
        modifier = modifier
    )
    return

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(FocusColors.Background)
            .testTag("home_screen")
    ) {
        run {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
                // The floating bottom dock is drawn as an overlay, so content extends behind it,
                // while the clearance padding ensures the final items rest above the dock.
                contentPadding = PaddingValues(bottom = dockState.contentPadding),
                // 10dp between items; the four sections above Today's Plan add another 10dp so their
                // original 20dp rhythm is unchanged, while plan rows keep the tighter 10dp spacing.
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
            // 1. Header (Logo, Brand, Slogan, Quick Theme Switcher, Notifications, Avatar)
            item(key = "home_header", contentType = "header") {
                Box(modifier = Modifier.padding(bottom = 10.dp)) {
                    FocusHeader(
                        photoUri = uiState.userPhotoUri,
                        avatarPresetId = uiState.userAvatarPreset,
                        // The bell always opens the update section. Gating it on showUpdateDot made the
                        // button inert whenever nothing was pending, which reads as a broken tap; the
                        // update screen already renders a truthful "up to date" state.
                        onNotificationClick = onNavigateToUpdate,
                        onProfileClick = onNavigateToProfile,
                        onThemeToggle = { viewModel.toggleThemeMode() },
                        showNotificationDot = showUpdateDot,
                        showProfileDot = showUpdateDot
                    )
                }
            }

            // 1b. Persistent Update Push Banner (shown when an update is available, downloading, or ready to restart)
            val showBanner = updateState is com.example.feature.update.domain.UpdateState.UpdateAvailable ||
                updateState is com.example.feature.update.domain.UpdateState.Downloading ||
                updateState is com.example.feature.update.domain.UpdateState.Downloaded
            if (showBanner) {
                item(key = "home_update_banner", contentType = "update_banner") {
                    HomeUpdateBanner(
                        updateState = updateState,
                        onPrimaryAction = onUpdateBannerAction,
                        onOpenDetails = onNavigateToUpdate,
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 6.dp)
                    )
                }
            }

            // 2. Focus Session Banner Card (purple gradient card)
            item(key = "home_session_section", contentType = "session_card") {
                HomeSessionSection(
                    viewModel = viewModel,
                    onNavigateToActiveSession = onNavigateToActiveSession,
                    onStartSession = {
                        val active = com.example.feature.session.engine.FocusSessionManager.instance.activeSession.value
                        if (active != null && (active.isRunning || active.isPaused)) {
                            onNavigateToActiveSession()
                        } else {
                            showFocusSetupSheet = true
                        }
                    }
                )
            }

            // 3. Two Stats Cards Row: Today's Study & Phone Usage
            item(key = "home_stats_row", contentType = "stats_row") {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 10.dp)
                ) {
                    StudyAndUsageStatsRow(
                        studyTime = uiState.todayStudyTime,
                        progressPercentage = uiState.todayProgressPercentage,
                        phoneUsageTime = uiState.totalScreenTime,
                        onPhoneUsageClick = onNavigateToDigitalWellbeing
                    )
                }
            }

            // 4. Quick Actions Section (Balanced 2-Column Grid matching screenshot)
            item(key = "home_quick_actions", contentType = "quick_actions") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 10.dp)
                ) {
                    Text(
                        text = "Quick Actions",
                        style = androidx.compose.material3.MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = FocusColors.TextPrimary
                        )
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Row 1: Start (Focus timer) | Study (Educational videos)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickActionCard(
                            item = uiState.quickActions.getOrElse(0) {
                                com.example.data.model.QuickActionItem("1", "Start", "Focus timer", QuickActionType.START_POMODORO)
                            },
                            modifier = Modifier.weight(1f),
                            onClick = {
                                val active = com.example.feature.session.engine.FocusSessionManager.instance.activeSession.value
                                if (active != null && (active.isRunning || active.isPaused)) {
                                    onNavigateToActiveSession()
                                } else {
                                    showFocusSetupSheet = true
                                }
                            }
                        )
                        QuickActionCard(
                            item = uiState.quickActions.getOrElse(1) {
                                com.example.data.model.QuickActionItem("2", "Study", "Educational videos", QuickActionType.STUDY_CHANNELS)
                            },
                            modifier = Modifier.weight(1f),
                            onClick = onNavigateToStudyChannels
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Row 2: Blocked Apps (Manage blocking) | App Limits (Daily budgets)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickActionCard(
                            item = uiState.quickActions.getOrElse(2) {
                                com.example.data.model.QuickActionItem("3", "Blocked Apps", "Manage blocking", QuickActionType.BLOCKED_APPS)
                            },
                            modifier = Modifier.weight(1f),
                            onClick = onNavigateToBlockedApps
                        )
                        QuickActionCard(
                            item = uiState.quickActions.getOrElse(3) {
                                com.example.data.model.QuickActionItem("4", "App Limits", "Daily budgets", QuickActionType.APP_LIMITS)
                            },
                            modifier = Modifier.weight(1f),
                            onClick = onNavigateToAppLimits
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Row 3: Strict Mode (Anti-cheating) | Sessions (View analytics)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickActionCard(
                            item = uiState.quickActions.getOrElse(4) {
                                com.example.data.model.QuickActionItem("5", "Strict Mode", "Anti-cheating", QuickActionType.STRICT_MODE)
                            },
                            modifier = Modifier.weight(1f),
                            onClick = onNavigateToStrictMode
                        )
                        QuickActionCard(
                            item = uiState.quickActions.getOrElse(5) {
                                com.example.data.model.QuickActionItem("6", "Sessions", "View analytics", QuickActionType.SESSION_HISTORY)
                            },
                            modifier = Modifier.weight(1f),
                            onClick = onNavigateToStatsTab
                        )
                    }
                }
            }

            // 5. Today's Plan Section
            //
            // Only the section header/summary is one item; every plan row is its own lazy item.
            // Previously the whole list lived inside a single Column item, so it was composed and
            // measured in full on every dashboard update.
            item(key = "today_plan_header", contentType = "plan_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Section Header: "Today's Plan" + "+ Add Study" Pill button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Today's Plan",
                            style = androidx.compose.material3.MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = FocusColors.TextPrimary
                            )
                        )

                        // Subtle Planner Sync Badge / Link (Add Study button removed as Today's Plan syncs from Planner)
                        Surface(
                            shape = CircleShape,
                            color = FocusColors.Primary.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, FocusColors.Primary.copy(alpha = 0.3f)),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { onNavigateToPlannerTab() }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarToday,
                                    contentDescription = "Open Planner",
                                    tint = FocusColors.Primary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Planner",
                                    color = FocusColors.Primary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }

                    // Summary Progress Card
                    TodayPlanSummaryCard(
                        totalPlannedTime = uiState.totalPlannedTime,
                        totalCompletedTime = uiState.totalCompletedTime,
                        remainingTime = uiState.remainingPlanTime,
                        completionPercentage = uiState.planCompletionPercentage,
                        onClick = onNavigateToPlannerTab
                    )

                    // Overlap Warning Banner (if overlaps exist)
                    if (uiState.hasOverlapWarnings) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = FocusColors.CoralWarning.copy(alpha = 0.1f),
                            border = BorderStroke(1.dp, FocusColors.CoralWarning.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = FocusColors.CoralWarning,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Time Overlap Detected: Some scheduled study blocks overlap in time.",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = FocusColors.CoralText,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp
                                    )
                                )
                            }
                        }
                    }
                }
            }

            if (uiState.studyPlan.isEmpty()) {
                item(key = "today_plan_empty", contentType = "plan_empty") {
                    TodayPlanEmptyState(
                        onNavigateToPlannerTab = onNavigateToPlannerTab,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            } else {
                items(
                    items = uiState.studyPlan,
                    key = { plan -> "today_plan_${plan.id}" },
                    contentType = { "study_plan_row" }
                ) { planItem ->
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        StudyPlanRow(
                            item = planItem,
                            onStartClick = {
                                val active = com.example.feature.session.engine.FocusSessionManager.instance.activeSession.value
                                if (active != null && (active.isRunning || active.isPaused)) {
                                    onNavigateToActiveSession()
                                } else {
                                    onStartPlanSession(planItem)
                                }
                            },
                            onEditClick = {
                                onNavigateToPlannerTab()
                            },
                            onDeleteClick = {
                                planToDelete = planItem
                            },
                            onToggleComplete = {
                                viewModel.togglePlanCompletion(planItem.id, !planItem.isCompleted)
                            }
                        )
                    }
                }
            }

            }
        }
        
        FocusBottomNavigation(
            selectedTab = BottomTab.FOCUS,
            onTabSelected = { tab ->
                when (tab) {
                    BottomTab.FOCUS -> { /* already on home */ }
                    BottomTab.PLANNER -> onNavigateToPlannerTab()
                    BottomTab.CHAT -> onNavigateToStatsTab()
                    BottomTab.BLOCKS -> onNavigateToBlocksTab()
                }
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .onSizeChanged(dockState::onSizeChanged)
        )
    }

    // Add / Edit Study Plan Dialog
    androidx.activity.compose.BackHandler(enabled = planToDelete != null) {
        planToDelete = null
    }

    androidx.activity.compose.BackHandler(enabled = showAddEditDialog) {
        showAddEditDialog = false
        editingPlan = null
    }

    if (showAddEditDialog) {
        StudyPlanDialog(
            initialPlan = editingPlan,
            existingPlans = uiState.studyPlan,
            onDismiss = {
                showAddEditDialog = false
                editingPlan = null
            },
            onSave = { subject, topic, startTime, endTime, notes ->
                if (editingPlan != null) {
                    viewModel.updateStudyPlan(
                        id = editingPlan!!.id,
                        subjectName = subject,
                        topicName = topic,
                        startTime = startTime,
                        endTime = endTime,
                        targetDate = editingPlan!!.targetDate,
                        notes = notes,
                        isCompleted = editingPlan!!.isCompleted
                    )
                } else {
                    viewModel.addStudyPlan(
                        subjectName = subject,
                        topicName = topic,
                        startTime = startTime,
                        endTime = endTime,
                        notes = notes
                    )
                }
                showAddEditDialog = false
                editingPlan = null
            }
        )
    }

    // Delete Confirmation Dialog
    if (planToDelete != null) {
        AlertDialog(
            onDismissRequest = { planToDelete = null },
            title = {
                Text(
                    text = "Delete Study Plan?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text("Are you sure you want to remove \"${planToDelete?.subject} - ${planToDelete?.topic}\" from today's plan?",
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        planToDelete?.let { viewModel.deleteStudyPlan(it.id) }
                        planToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FocusColors.CoralText
                    )
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { planToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Milestone Reward Celebration Dialog (2 Hours Lifetime Study Badge)
    uiState.pendingRewardBadge?.let { badge ->
        com.example.feature.rewards.ui.RewardCelebrationDialog(
            badge = badge,
            onClaimReward = { viewModel.claimReward(badge.id) },
            onNavigateToProfileRewards = {
                viewModel.claimReward(badge.id)
                onNavigateToProfile()
            }
        )
    }


    // Scratch Card / Mystery Box Reward Dialog (earned upon completing eligible study session)
    val pendingScratchCard by sessionViewModel.pendingScratchCard.collectAsStateWithLifecycle()
    pendingScratchCard?.let { card ->
        com.example.feature.rewards.scratch.ScratchCardDialog(
            card = card,
            onRevealed = { sessionViewModel.onScratchCardRevealed() },
            onDismiss = { sessionViewModel.dismissScratchCard() }
        )
    }
}

/**
 * The live session banner, and the only composable that observes [HomeViewModel.sessionUiState].
 *
 * Keeping the collection here means the 500 ms ticker invalidates this card alone; the dashboard
 * above and below it is not recomposed while a session runs.
 */


/**
 * Comprehensive Dialog for Adding & Editing Study Plans
 * with Subject selectors, Start/End time inputs, live duration preview, and overlap detection.
 */
@Composable
fun StudyPlanDialog(
    initialPlan: StudyPlanItem?,
    existingPlans: List<StudyPlanItem>,
    onDismiss: () -> Unit,
    onSave: (subject: String, topic: String, startTime: String, endTime: String, notes: String) -> Unit
) {
    val subjects = listOf("Physics", "Chemistry", "Mathematics", "Biology")
    var selectedSubject by remember { mutableStateOf(initialPlan?.subject ?: "Physics") }
    var topicText by remember { mutableStateOf(initialPlan?.topic ?: "") }
    var startTimeText by remember { mutableStateOf(initialPlan?.startTime ?: "08:00") }
    var endTimeText by remember { mutableStateOf(initialPlan?.endTime ?: "10:00") }
    var notesText by remember { mutableStateOf(initialPlan?.notes ?: "") }
    var customSubjectText by remember { mutableStateOf("") }
    var isCustomSubject by remember { mutableStateOf(!subjects.contains(initialPlan?.subject ?: "Physics")) }

    // Strictly parsed. The write path used to read these through `parseTimeToMinutes`, whose 08:00
    // placeholder came from the same silent-default family as the scheduler's: typing "9" into the
    // start field was saved as 08:00 and produced a five-minute plan. The form now refuses it.
    val startMins = StudyPlanRepository.parseTimeToMinutesOrNull(startTimeText)
    val endMins = StudyPlanRepository.parseTimeToMinutesOrNull(endTimeText)
    val timesError = when {
        startMins == null || endMins == null -> "Enter both times as HH:mm"
        startMins == endMins -> "Start and end time must differ"
        else -> null
    }
    val durationMins: Int? = if (startMins != null && endMins != null && startMins != endMins) {
        StudyPlanRepository.calculateDurationMinutes(startMins, endMins)
    } else {
        null
    }
    val durationDisplay = durationMins
        ?.let { StudyPlanRepository.formatDurationHoursMins(it) }
        ?: "—"

    // Overlap check in dialog. A stored plan whose times cannot be parsed is skipped instead of
    // being assumed to start at 08:00, which could both hide and invent a collision.
    val hasOverlap = if (startMins != null && endMins != null && startMins != endMins) {
        existingPlans.any { other ->
            if (initialPlan != null && other.id == initialPlan.id) return@any false
            val otherStart = StudyPlanRepository.parseTimeToMinutesOrNull(other.startTime)
                ?: return@any false
            val otherEnd = StudyPlanRepository.parseTimeToMinutesOrNull(other.endTime)
                ?: return@any false
            // Checks collision
            startMins < otherEnd && endMins > otherStart
        }
    } else {
        false
    }

    val finalSubject = if (isCustomSubject && customSubjectText.isNotBlank()) customSubjectText else selectedSubject
    val isFormValid = topicText.isNotBlank() && finalSubject.isNotBlank() && timesError == null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialPlan != null) "Edit Study Plan" else "Add Study Plan",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    color = FocusColors.TextPrimary
                )
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Subject Selector Chips
                Column {
                    Text(
                        text = "Subject",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = FocusColors.TextSecondary
                        )
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        subjects.take(3).forEach { subj ->
                            val isSelected = !isCustomSubject && selectedSubject == subj
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(FocusShapes.pill)
                                    .background(if (isSelected) FocusColors.Primary else FocusColors.SurfaceVariant)
                                    .clickable {
                                        isCustomSubject = false
                                        selectedSubject = subj
                                    }
                                    .padding(vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = subj,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (isSelected) Color.White else FocusColors.TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    )
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val isBio = !isCustomSubject && selectedSubject == "Biology"
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(FocusShapes.pill)
                                .background(if (isBio) FocusColors.Primary else FocusColors.SurfaceVariant)
                                .clickable {
                                    isCustomSubject = false
                                    selectedSubject = "Biology"
                                }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Biology",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (isBio) Color.White else FocusColors.TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(FocusShapes.pill)
                                .background(if (isCustomSubject) FocusColors.Primary else FocusColors.SurfaceVariant)
                                .clickable {
                                    isCustomSubject = true
                                }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Other / Custom",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (isCustomSubject) Color.White else FocusColors.TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            )
                        }
                    }

                    if (isCustomSubject) {
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = customSubjectText,
                            onValueChange = { customSubjectText = it },
                            placeholder = { Text("Enter subject name") },
                            singleLine = true,
                            shape = FocusShapes.small,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Topic Input
                OutlinedTextField(
                    value = topicText,
                    onValueChange = { topicText = it },
                    label = { Text("Topic / Chapter") },
                    placeholder = { Text("e.g. Electrostatics, Chemical Bonding") },
                    singleLine = true,
                    shape = FocusShapes.small,
                    modifier = Modifier.fillMaxWidth().testTag("plan_topic_input")
                )

                // Time Pickers (Start Time & End Time)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = startTimeText,
                        onValueChange = { startTimeText = it },
                        label = { Text("Start Time") },
                        placeholder = { Text("08:00") },
                        singleLine = true,
                        shape = FocusShapes.small,
                        modifier = Modifier.weight(1f).testTag("plan_start_time_input")
                    )

                    OutlinedTextField(
                        value = endTimeText,
                        onValueChange = { endTimeText = it },
                        label = { Text("End Time") },
                        placeholder = { Text("10:00") },
                        singleLine = true,
                        shape = FocusShapes.small,
                        modifier = Modifier.weight(1f).testTag("plan_end_time_input")
                    )
                }

                // Calculated Duration Pill & Overlap Alert
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = FocusColors.Primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = durationMins?.let { "Duration: $durationDisplay ($it min)" }
                                ?: "Duration: $durationDisplay",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = FocusColors.Primary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        )
                    }

                    if (hasOverlap) {
                        Text(
                            text = "⚠️ Overlaps existing",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = FocusColors.CoralText,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        )
                    }
                }

                if (timesError != null) {
                    Text(
                        text = timesError,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = FocusColors.CoralText,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp
                        ),
                        modifier = Modifier.testTag("plan_time_error")
                    )
                }

                // Optional Notes
                OutlinedTextField(
                    value = notesText,
                    onValueChange = { notesText = it },
                    label = { Text("Notes / Goals (Optional)") },
                    placeholder = { Text("e.g. Solve 20 JEE Advanced questions") },
                    maxLines = 2,
                    shape = FocusShapes.small,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isFormValid) {
                        onSave(finalSubject, topicText.trim(), startTimeText.trim(), endTimeText.trim(), notesText.trim())
                    }
                },
                enabled = isFormValid,
                colors = ButtonDefaults.buttonColors(
                    containerColor = FocusColors.Primary
                ),
                modifier = Modifier.testTag("save_study_plan_button")
            ) {
                Text(if (initialPlan != null) "Update Plan" else "Save Plan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun TodayPhoneUsageVsFocusCard(
    totalScreenTime: String,
    todayFocusTime: String,
    completedTimerSessions: Int,
    focusRatioPct: Int,
    hasUsagePermission: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(FocusShapes.card)
            .border(1.dp, FocusColors.CardBorderSubtle, FocusShapes.card)
            .testTag("today_phone_usage_vs_focus_card"),
        color = FocusColors.Surface
    ) {
        Column(modifier = Modifier.padding(FocusSpacing.lg)) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(FocusColors.PrimaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Smartphone,
                            contentDescription = null,
                            tint = FocusColors.Primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "TODAY'S USAGE VS FOCUS",
                        style = FocusType.sectionLabel
                    )
                }

                Surface(
                    shape = FocusShapes.pill,
                    color = FocusColors.EmeraldSuccess.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, FocusColors.EmeraldSuccess.copy(alpha = 0.3f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(FocusColors.EmeraldSuccess)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "$completedTimerSessions Sessions Online",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = FocusColors.EmeraldText,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Two main stat columns: Total Phone Usage vs Focus Study Time
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Left Stat Column: Phone Usage Time
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(FocusShapes.medium)
                        .clickable { DeviceUsageStatsHelper.openDigitalWellbeingSettings(context) },
                    color = FocusColors.SurfaceSubtle,
                    border = BorderStroke(1.dp, FocusColors.CardBorderSubtle)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Total Phone Usage",
                                style = FocusType.secondary
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            Icon(
                                imageVector = Icons.Rounded.OpenInNew,
                                contentDescription = "Digital Wellbeing",
                                tint = FocusColors.TextMuted,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (hasUsagePermission) totalScreenTime else "Tap to sync",
                            style = FocusType.statNumber.copy(
                                color = if (hasUsagePermission) FocusColors.TextPrimary else FocusColors.Primary
                            )
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (hasUsagePermission) "Total daily screen-on" else "Grant usage access permission",
                            style = FocusType.caption
                        )
                    }
                }

                // Right Stat Column: Focus Time Today
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(FocusShapes.medium),
                    color = FocusColors.PrimaryContainer.copy(alpha = 0.4f),
                    border = BorderStroke(1.dp, FocusColors.Primary.copy(alpha = 0.25f))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Focus Time Today",
                            style = FocusType.secondary.copy(
                                color = FocusColors.Primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = todayFocusTime,
                            style = FocusType.statNumber.copy(color = FocusColors.Primary)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Timer online focus",
                            style = FocusType.caption.copy(color = FocusColors.Primary.copy(alpha = 0.8f))
                        )
                    }
                }
            }

            if (hasUsagePermission && focusRatioPct > 0) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Focus Ratio: $focusRatioPct% of daily screen time spent studying",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = FocusColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                )
            }
        }
    }
}

@Composable
fun AllTimeStudyBatchCard(
    allTimeStudyTime: String,
    allTimeSessionsCount: Int,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(FocusShapes.card)
            .border(1.dp, FocusColors.CardBorderSubtle, FocusShapes.card)
            .testTag("all_time_study_batch_card"),
        color = FocusColors.Surface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FocusSpacing.lg),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Lottie Streak Celebration Animation
            FocusLottieAnimation(
                rawRes = R.raw.streak_celebration,
                modifier = Modifier.size(52.dp),
                iterations = 1
            )

            Spacer(modifier = Modifier.width(14.dp))

            // Text Info
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "ALL-TIME STUDY",
                        style = FocusType.sectionLabel,
                        maxLines = 1
                    )
                    // The badge sits in the row's leftover space and never shrinks, so its single
                    // word can't be squeezed onto two lines the way the old fixed padding allowed.
                    Surface(
                        shape = FocusShapes.pill,
                        color = FocusColors.Primary.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = "Lifetime",
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            style = FocusType.caption.copy(
                                color = FocusColors.Primary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = allTimeStudyTime,
                    style = FocusType.statNumberLarge
                )

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = "$allTimeSessionsCount overall study sessions tracked since installation",
                    style = FocusType.caption
                )
            }
        }
    }
}
