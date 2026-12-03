package com.example.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.design.FocusColors
import com.example.core.ui.BottomTab
import com.example.core.ui.FocusBottomNavigation

/** Focus home visual system based on the supplied reference recording. */
@Composable
fun RegainFocusHome(
    viewModel: HomeViewModel,
    onStartFocus: () -> Unit,
    onNavigateToActiveSession: () -> Unit,
    onNavigateToPlanner: () -> Unit,
    onNavigateToChat: () -> Unit,
    onNavigateToBlocks: () -> Unit,
    onProfile: () -> Unit,
    modifier: Modifier = Modifier
) {
    val session by viewModel.sessionUiState.collectAsStateWithLifecycle()
    val isActive = session.isSessionActive
    val timer = session.timeRemainingString.ifBlank { "0m" }

    Box(
        modifier = modifier.fillMaxSize().background(
            Brush.verticalGradient(
                listOf(Color(0xFF07100A), Color(0xFF0D2514), Color(0xFF061008))
            )
        )
    ) {
        // Aurora layers visible in the recording's focus dashboard.
        Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFF42D96A).copy(alpha = .40f), Color.Transparent), radius = 850f), alpha = .85f))
        Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFFB2F76D).copy(alpha = .18f), Color.Transparent), radius = 560f), alpha = .8f))

        Column(Modifier.fillMaxSize().navigationBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = {}) { Icon(Icons.Rounded.Menu, "Menu", tint = Color.White) }
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF14371D).copy(alpha = .88f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF7DEB67).copy(alpha = .45f)),
                    modifier = Modifier.clickable { onNavigateToChat() }
                ) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(FocusColors.Primary))
                        Spacer(Modifier.size(7.dp))
                        Text("3.1k+ focusing", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Icon(Icons.Rounded.KeyboardArrowRight, null, tint = Color.White, modifier = Modifier.size(17.dp))
                    }
                }
                IconButton(onClick = onProfile) { Icon(Icons.Rounded.Person, "Profile", tint = Color.White) }
            }

            Column(
                Modifier.weight(1f).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Surface(shape = RoundedCornerShape(14.dp), color = Color.Black.copy(alpha = .22f)) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Timer, null, tint = FocusColors.Primary, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Untagged", color = Color.White, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(18.dp))
                Box(
                    Modifier.size(250.dp).shadow(18.dp, CircleShape, ambientColor = Color(0xFF8CFF69).copy(alpha = .18f), spotColor = Color(0xFF8CFF69).copy(alpha = .25f))
                        .clip(CircleShape)
                        .background(Color(0xFF0D2816).copy(alpha = .86f))
                        .border(2.dp, Color(0xFFB3FF84).copy(alpha = .72f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Focus Time", color = Color(0xFFC8EFC1), fontSize = 13.sp)
                        Text(timer, color = Color.White, fontSize = 46.sp, fontWeight = FontWeight.Bold)
                        Text(if (isActive) "Focus in progress" else "Focus goal 8h", color = Color(0xFFAAD4A0), fontSize = 12.sp)
                        Spacer(Modifier.height(7.dp))
                        Text("• • • •", color = Color.White.copy(alpha = .75f), letterSpacing = 4.sp)
                    }
                }
                Spacer(Modifier.height(28.dp))
                Text(
                    if (isActive) "Your focus timer is running" else "Your potential is endless. Go do what you were created to do.",
                    color = Color.White.copy(alpha = .85f), fontSize = 13.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 42.dp)
                )
            }

            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    modifier = Modifier.weight(1f).clickable { if (isActive) onNavigateToActiveSession() else onStartFocus() },
                    shape = RoundedCornerShape(28.dp), color = Color(0xFF0E3B1A), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF69D85C).copy(alpha = .55f))
                ) {
                    Row(Modifier.padding(vertical = 14.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (isActive) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, tint = FocusColors.Primary)
                        Spacer(Modifier.size(7.dp))
                        Text(if (isActive) "Pause" else "Start focus timer", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
                IconButton(onClick = {}, modifier = Modifier.size(52.dp).clip(CircleShape).background(Color(0xFF0E2414))) {
                    Icon(Icons.Rounded.Lock, "Strict mode", tint = Color.White)
                }
            }
            Spacer(Modifier.height(8.dp))
            FocusBottomNavigation(
                selectedTab = BottomTab.FOCUS,
                onTabSelected = { tab ->
                    when (tab) {
                        BottomTab.FOCUS -> Unit
                        BottomTab.PLANNER -> onNavigateToPlanner()
                        BottomTab.CHAT -> onNavigateToChat()
                        BottomTab.BLOCKS -> onNavigateToBlocks()
                    }
                }
            )
        }
    }
}
