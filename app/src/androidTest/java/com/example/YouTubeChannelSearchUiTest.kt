package com.example

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.feature.channels.YouTubeStudyChannelContent
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class YouTubeChannelSearchUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun typoShowsMainPhysicsWallahAndBundledLogoWhileTyping() {
        compose.setContent {
            MaterialTheme { YouTubeStudyChannelContent(onDismiss = {}) }
        }
        compose.onNodeWithTag("youtube_live_search_field").performTextInput("phisics wallah")
        compose.waitUntil(4000) {
            compose.onAllNodesWithTag("search_result_UCiGyWN6DEbnj2alu7iapuKQ")
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("search_result_UCiGyWN6DEbnj2alu7iapuKQ").assertIsDisplayed()
        compose.onNodeWithTag("verified_search_logo_channel_physics_wallah", useUnmergedTree = true)
            .assertIsDisplayed()
    }
}
