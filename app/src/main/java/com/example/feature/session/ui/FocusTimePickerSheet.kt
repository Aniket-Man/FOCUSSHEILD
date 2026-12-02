package com.example.feature.session.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.feature.blocks.UsageLimitPickerSheet

@Composable
fun FocusTimePickerSheet(
    selectedMinutes: Int,
    onMinutesSelect: (Int) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier) {
        UsageLimitPickerSheet(
            appName = "Focus time", appIcon = null,
            initialHours = (selectedMinutes / 60).coerceIn(0, 23),
            initialMinutes = (selectedMinutes % 60).coerceIn(0, 59),
            onClose = onClose,
            onConfirm = { hours, minutes ->
                onMinutesSelect(hours * 60 + minutes)
                onClose()
            },
            title = "Focus time", confirmLabel = "Confirm time"
        )
    }
}
