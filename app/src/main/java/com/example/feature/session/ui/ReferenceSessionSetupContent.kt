package com.example.feature.session.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.design.FocusColors
import com.example.core.design.FocusSpacing
import com.example.core.ui.FocusStatusMessage
import com.example.data.local.entity.SubjectEntity
import com.example.data.model.SessionMode
import com.example.feature.session.SessionSetupState

/**
 * Compact setup surface matching the supplied reference while retaining FocusShield's live session
 * draft as the single source of truth.
 */
@Composable
internal fun ReferenceSessionSetupContent(
    setupState: SessionSetupState,
    customSubjects: List<SubjectEntity> = emptyList(),
    onToggleSubjectTag: (String) -> Unit = {},
    onAddSubjectTag: (String) -> Unit = {},
    onModeSelected: (SessionMode) -> Unit,
    onOpenFocusTimePicker: () -> Unit,
    onOpenBreakPicker: () -> Unit,
    onOpenSelectApps: () -> Unit,
    onOpenUltraFocus: () -> Unit,
    errorMessage: String?,
    onDismissError: () -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddTagDialog by remember { mutableStateOf(false) }
    var newTagName by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .fillMaxHeight(0.84f)
            .background(FocusColors.Surface)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = FocusSpacing.screenHorizontal)
            .padding(top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            Modifier
                .align(Alignment.CenterHorizontally)
                .width(44.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(FocusColors.ControlBorder)
        )

        SessionModeTabs(
            selected = setupState.selectedMode,
            onSelected = onModeSelected
        )

        SubjectTagStrip(
            selectedSubject = setupState.selectedSubject,
            customSubjects = customSubjects,
            onToggleSubjectTag = onToggleSubjectTag,
            onOpenAddTag = {
                newTagName = ""
                showAddTagDialog = true
            }
        )

        Surface(
            color = FocusColors.SurfaceVariant,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                val isStopwatch = setupState.selectedMode == SessionMode.STOPWATCH
                val isPomodoro = setupState.selectedMode == SessionMode.POMODORO
                SetupActionRow(
                    label = stringResource(R.string.session_sheet_focus_time),
                    value = if (isStopwatch) {
                        stringResource(R.string.session_sheet_open_ended)
                    } else {
                        val mins = if (isPomodoro) setupState.pomodoroFocusMinutes else setupState.durationMinutes
                        pluralStringResource(R.plurals.session_sheet_minutes, mins, mins)
                    },
                    onClick = if (isStopwatch) null else onOpenFocusTimePicker
                )
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(1.dp)
                        .background(FocusColors.CardBorderSubtle)
                )
                SetupActionRow(
                    label = stringResource(R.string.session_sheet_breaks),
                    value = if (isPomodoro) {
                        stringResource(R.string.session_setup_break_minutes, setupState.pomodoroShortBreakMinutes)
                    } else {
                        pluralStringResource(
                            R.plurals.session_sheet_break_count,
                            setupState.numberOfBreaks,
                            setupState.numberOfBreaks
                        )
                    },
                    onClick = if (isPomodoro) null else onOpenBreakPicker
                )
            }
        }

        val effectiveBlockedCount = (setupState.blockedAppPackages + setupState.permanentBlockedPackages).size
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BlockedAppsSetupCard(
                blockedCount = effectiveBlockedCount,
                onClick = onOpenSelectApps,
                modifier = Modifier.weight(1f)
            )
            UltraFocusSetupCard(
                onClick = onOpenUltraFocus,
                modifier = Modifier.weight(1f)
            )
        }

        FocusStatusMessage(
            message = errorMessage,
            isError = true,
            onDismiss = onDismissError
        )

        ReferencePrimaryButton(
            text = stringResource(R.string.session_sheet_start_now),
            onClick = onContinue,
            enabled = !setupState.isLoadingPreferences,
            testTag = "session_setup_continue_button"
        )
    }

    if (showAddTagDialog) {
        AlertDialog(
            onDismissRequest = { showAddTagDialog = false },
            containerColor = FocusColors.Surface,
            titleContentColor = FocusColors.TextPrimary,
            textContentColor = FocusColors.TextSecondary,
            title = {
                Text(
                    text = stringResource(R.string.session_sheet_new_tag_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                OutlinedTextField(
                    value = newTagName,
                    onValueChange = { newTagName = it },
                    label = { Text(stringResource(R.string.session_sheet_tag_name)) },
                    placeholder = { Text(stringResource(R.string.session_sheet_tag_example)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = FocusColors.Primary,
                        unfocusedBorderColor = FocusColors.CardBorderSubtle,
                        focusedTextColor = FocusColors.TextPrimary,
                        unfocusedTextColor = FocusColors.TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newTagName.isNotBlank()) {
                            onAddSubjectTag(newTagName.trim())
                            showAddTagDialog = false
                            newTagName = ""
                        }
                    },
                    enabled = newTagName.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FocusColors.Primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text(stringResource(R.string.session_sheet_save_tag), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddTagDialog = false }) {
                    Text(stringResource(R.string.action_cancel), color = FocusColors.TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun SubjectTagStrip(
    selectedSubject: String,
    customSubjects: List<SubjectEntity>,
    onToggleSubjectTag: (String) -> Unit,
    onOpenAddTag: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.session_sheet_subject_tag),
            color = FocusColors.TextSecondary,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
        )
        customSubjects.forEach { subject ->
            val selected = selectedSubject.equals(subject.name, ignoreCase = true)
            SubjectChipPill(
                label = subject.name,
                selected = selected,
                onClick = { onToggleSubjectTag(subject.name) }
            )
        }
        if (selectedSubject.isNotBlank() &&
            customSubjects.none { it.name.equals(selectedSubject, ignoreCase = true) }
        ) {
            SubjectChipPill(
                label = selectedSubject,
                selected = true,
                onClick = { onToggleSubjectTag(selectedSubject) }
            )
        }
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(FocusColors.SurfaceVariant)
                .border(1.dp, FocusColors.CardBorderSubtle, CircleShape)
                .clickable(role = Role.Button, onClick = onOpenAddTag)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = FocusColors.Primary,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = stringResource(R.string.session_sheet_add_tag),
                color = FocusColors.Primary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun SubjectChipPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) FocusColors.EmeraldLight else FocusColors.SurfaceVariant)
            .border(
                width = 1.dp,
                color = if (selected) FocusColors.EmeraldSuccess else FocusColors.CardBorderSubtle,
                shape = CircleShape
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = if (selected) FocusColors.EmeraldText else FocusColors.TextPrimary,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun SessionModeTabs(selected: SessionMode, onSelected: (SessionMode) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup()
            .clip(RoundedCornerShape(18.dp))
            .background(FocusColors.SurfaceVariant)
            .padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        listOf(
            SessionMode.TIMER to R.string.schedule_mode_timer,
            SessionMode.STOPWATCH to R.string.schedule_mode_stopwatch,
            SessionMode.POMODORO to R.string.schedule_mode_pomodoro
        ).forEach { (mode, labelRes) ->
            val checked = selected == mode
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 56.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(if (checked) FocusColors.EmeraldLight else Color.Transparent)
                    .selectable(
                        selected = checked,
                        role = Role.Tab,
                        onClick = { onSelected(mode) }
                    )
                    .padding(horizontal = 6.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(labelRes),
                    color = if (checked) FocusColors.EmeraldText else FocusColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SetupActionRow(label: String, value: String, onClick: (() -> Unit)?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier
            )
            .padding(horizontal = 18.dp, vertical = 19.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = FocusColors.TextPrimary,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            color = FocusColors.TextSecondary,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1
        )
        if (onClick != null) {
            Spacer(Modifier.width(6.dp))
            Icon(Icons.Rounded.ChevronRight, null, tint = FocusColors.TextMuted)
        }
    }
}

@Composable
private fun BlockedAppsSetupCard(
    blockedCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = FocusColors.EmeraldLight,
        shape = RoundedCornerShape(22.dp),
        modifier = modifier
            .height(190.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("blocked_apps_setup_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(FocusColors.EmeraldSuccess),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Security, null, tint = Color.White)
                }
                Spacer(Modifier.weight(1f))
                Icon(Icons.Rounded.ChevronRight, null, tint = FocusColors.EmeraldText)
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    pluralStringResource(R.plurals.session_sheet_blocked_app_count, blockedCount, blockedCount),
                    color = FocusColors.EmeraldText,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(FocusColors.Surface.copy(alpha = 0.75f))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                )
                Text(
                    stringResource(R.string.session_sheet_blocked_apps),
                    color = FocusColors.EmeraldText,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp
                )
            }
        }
    }
}

@Composable
private fun UltraFocusSetupCard(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        color = FocusColors.ProGold,
        shape = RoundedCornerShape(22.dp),
        modifier = modifier
            .height(190.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("ultra_focus_setup_card")
    ) {
        Box(Modifier.fillMaxSize().padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Bolt, null, tint = FocusColors.ProGold)
                }
                Spacer(Modifier.weight(1f))
                Icon(Icons.Rounded.ChevronRight, null, tint = Color.Black)
            }
            Icon(
                Icons.Rounded.Bolt,
                contentDescription = null,
                tint = Color.Black.copy(alpha = 0.10f),
                modifier = Modifier
                    .size(118.dp)
                    .align(Alignment.CenterEnd)
            )
            Column(
                modifier = Modifier.align(Alignment.BottomStart),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    stringResource(R.string.session_ultra_focus),
                    color = Color.Black,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 23.sp
                )
                Text(
                    stringResource(R.string.session_ultra_focus_body),
                    color = Color.Black.copy(alpha = 0.66f),
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
internal fun UltraFocusSettingsContent(
    setupState: SessionSetupState,
    isSaving: Boolean,
    onBack: () -> Unit,
    onToggleStrict: (Boolean) -> Unit,
    onToggleStudyMode: (Boolean) -> Unit,
    onToggleUninstall: (Boolean) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onToggleSplitScreen: (Boolean) -> Unit,
    onToggleFloatingWindow: (Boolean) -> Unit,
    errorMessage: String?,
    onDismissError: () -> Unit,
    onStartFocus: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .fillMaxHeight(0.86f)
            .background(FocusColors.Surface)
            .padding(horizontal = FocusSpacing.screenHorizontal)
            .padding(top = 14.dp, bottom = 24.dp)
    ) {
        Box(
            Modifier
                .align(Alignment.CenterHorizontally)
                .width(44.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(FocusColors.ControlBorder)
        )
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("ultra_focus_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = FocusColors.TextPrimary
                )
            }
            Text(
                text = stringResource(R.string.session_ultra_focus_settings),
                color = FocusColors.TextPrimary,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.semantics { heading() }
            )
        }
        Spacer(Modifier.height(14.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (setupState.selectedMode != SessionMode.STOPWATCH) {
                UltraFocusToggleCard(
                    icon = Icons.Rounded.Bolt,
                    title = stringResource(R.string.session_ultra_strict),
                    body = stringResource(R.string.session_ultra_strict_body),
                    checked = setupState.isStrictModeEnabled,
                    enabled = !isSaving,
                    onCheckedChange = onToggleStrict
                )
            }
            UltraFocusToggleCard(
                icon = Icons.Rounded.SmartDisplay,
                title = stringResource(R.string.session_ultra_youtube),
                badge = stringResource(R.string.session_ultra_favorite),
                checked = setupState.isYouTubeStudyModeEnabled,
                enabled = !isSaving,
                onCheckedChange = onToggleStudyMode
            )
            UltraFocusToggleCard(
                icon = Icons.Rounded.DeleteOutline,
                title = stringResource(R.string.session_ultra_uninstall),
                body = stringResource(R.string.session_ultra_uninstall_body),
                checked = setupState.isBlockUninstallEnabled,
                enabled = !isSaving,
                onCheckedChange = onToggleUninstall
            )
            UltraFocusToggleCard(
                icon = Icons.Rounded.NotificationsOff,
                title = stringResource(R.string.session_ultra_notifications),
                body = stringResource(R.string.session_ultra_notifications_body),
                checked = setupState.blockNotifications,
                enabled = !isSaving,
                onCheckedChange = onToggleNotifications
            )
            UltraFocusToggleCard(
                icon = Icons.Rounded.Layers,
                title = stringResource(R.string.session_sheet_split),
                body = stringResource(R.string.session_sheet_split_body),
                checked = setupState.isBlockSplitScreenEnabled,
                enabled = !isSaving,
                onCheckedChange = onToggleSplitScreen
            )
            UltraFocusToggleCard(
                icon = Icons.Rounded.PictureInPictureAlt,
                title = stringResource(R.string.session_sheet_floating),
                body = stringResource(R.string.session_sheet_floating_body),
                checked = setupState.isBlockFloatingWindowEnabled,
                enabled = !isSaving,
                onCheckedChange = onToggleFloatingWindow
            )
        }
        Spacer(Modifier.height(18.dp))
        FocusStatusMessage(
            message = errorMessage,
            isError = true,
            onDismiss = onDismissError
        )
        ReferencePrimaryButton(
            text = stringResource(R.string.session_sheet_start_now),
            onClick = onStartFocus,
            enabled = !isSaving && !setupState.isLoadingPreferences,
            testTag = "ultra_focus_start_button"
        )
    }
}

@Composable
private fun ReferencePrimaryButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean,
    testTag: String
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(
            containerColor = FocusColors.OverlayTextPrimary,
            contentColor = FocusColors.OverlayBackground
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 62.dp)
            .testTag(testTag)
    ) {
        Text(text, fontWeight = FontWeight.Bold, fontSize = 17.sp)
    }
}

@Composable
private fun UltraFocusToggleCard(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    body: String? = null,
    badge: String? = null
) {
    Surface(
        color = FocusColors.SurfaceVariant,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(
                    value = checked,
                    enabled = enabled,
                    role = Role.Switch,
                    onValueChange = onCheckedChange
                )
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = FocusColors.TextMuted,
                modifier = Modifier.size(32.dp)
            )
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = FocusColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                )
                if (body != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(body, color = FocusColors.TextSecondary, fontSize = 14.sp)
                }
                if (badge != null) {
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = badge,
                        color = Color.White,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xFF9D174D))
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
            Switch(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
                colors = FocusColors.SwitchColors,
                modifier = Modifier.clearAndSetSemantics { }
            )
        }
    }
}
