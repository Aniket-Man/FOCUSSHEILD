package com.example.feature.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.design.FocusColors
import com.example.core.design.FocusShapes
import com.example.core.ui.BottomTab
import com.example.core.ui.FocusBottomNavigation

/**
 * Community/chat surface replacing the reference app's Groups destination.
 * The visual shell is intentionally complete even before chat networking is wired.
 */
@Composable
fun ChatScreen(
    onTabSelected: (BottomTab) -> Unit,
    modifier: Modifier = Modifier
) {
    var draft by remember { mutableStateOf("") }
    val messages = remember {
        listOf(
            "Welcome to FocusShield chat",
            "Share a study goal and keep each other accountable.",
            "Your focus circle is ready when you are."
        )
    }

    Scaffold(
        containerColor = FocusColors.Background,
        modifier = modifier,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Chat", style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = FocusColors.TextPrimary)
                    Text("Stay focused together", style = MaterialTheme.typography.bodySmall, color = FocusColors.TextSecondary)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = CircleShape, color = FocusColors.PrimaryContainer) {
                        IconButton(onClick = {}) { Icon(Icons.Rounded.Add, "New chat", tint = FocusColors.Primary) }
                    }
                    IconButton(onClick = {}) { Icon(Icons.Rounded.Settings, "Chat settings", tint = FocusColors.TextSecondary) }
                }
            }
        },
        bottomBar = {
            FocusBottomNavigation(
                selectedTab = BottomTab.CHAT,
                onTabSelected = onTabSelected,
                modifier = Modifier.navigationBarsPadding()
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                shape = RoundedCornerShape(18.dp),
                color = FocusColors.SurfaceVariant,
                border = androidx.compose.foundation.BorderStroke(1.dp, FocusColors.CardBorderSubtle)
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).clip(CircleShape).background(FocusColors.PrimaryContainer), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.ChatBubble, null, tint = FocusColors.Primary)
                    }
                    Spacer(Modifier.size(12.dp))
                    Column {
                        Text("Focus circle", fontWeight = FontWeight.Bold, color = FocusColors.TextPrimary)
                        Text("3 members active now", style = MaterialTheme.typography.bodySmall, color = FocusColors.EmeraldText)
                    }
                }
            }
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(messages) { message ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = FocusColors.Surface,
                        border = androidx.compose.foundation.BorderStroke(1.dp, FocusColors.CardBorderSubtle)
                    ) { Text(message, Modifier.padding(16.dp), color = FocusColors.TextPrimary) }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    placeholder = { Text("Message your focus circle") },
                    shape = FocusShapes.pill
                )
                IconButton(onClick = { draft = "" }, enabled = draft.isNotBlank()) {
                    Icon(Icons.Rounded.Send, "Send", tint = if (draft.isBlank()) FocusColors.TextMuted else FocusColors.Primary)
                }
            }
        }
    }
}
