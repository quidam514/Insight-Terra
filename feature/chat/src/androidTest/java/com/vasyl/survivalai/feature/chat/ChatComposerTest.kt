package com.vasyl.survivalai.feature.chat

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import com.vasyl.survivalai.core.ui.theme.AppTheme
import org.junit.Rule
import org.junit.Test

class ChatComposerTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun compactComposerKeepsOnlyAttachmentInputAndSendSurfaces() {
        composeTestRule.setContent {
            AppTheme {
                CompactChatComposer(
                    input = "",
                    attachments = emptyList(),
                    onValueChange = {},
                    onSend = {},
                    onStop = {},
                    onRemoveAttachment = {},
                    sendEnabled = false,
                    isGenerating = false,
                    statusMessage = null,
                    onDismissStatus = {},
                    onUploadPicture = {},
                    onCapturePhoto = {},
                    onUploadFile = {},
                    onShareLocation = {},
                    sendBlockedReason = null,
                )
            }
        }

        composeTestRule.onNodeWithTag(chatComposerTag).assertIsDisplayed()
        composeTestRule.onNodeWithTag(chatComposerAttachButtonTag).assertIsDisplayed()
        composeTestRule.onNodeWithTag(chatComposerInputTag).assertIsDisplayed()
        composeTestRule.onNodeWithTag(chatComposerSendButtonTag).assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Vision").assertCountEquals(0)
        composeTestRule.onAllNodesWithText("Plant ID").assertCountEquals(0)
    }
}
