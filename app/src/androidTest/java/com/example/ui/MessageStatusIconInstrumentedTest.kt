package com.example.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import com.example.data.MsgStatus
import com.example.ui.components.MessageStatusIcon
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4

/**
 * Instrumented behavior test for the delivery indicator, covering every
 * [MsgStatus] against the real Compose runtime on a device or emulator.
 */
@RunWith(AndroidJUnit4::class)
class MessageStatusIconInstrumentedTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun pendingMessage_showsWaitingIcon() {
        composeRule.setContent {
            MessageStatusIcon(
                status = MsgStatus.PENDING,
                deliveredTint = androidx.compose.ui.graphics.Color.Gray,
                readTint = androidx.compose.ui.graphics.Color.Blue,
            )
        }
        composeRule.onNodeWithContentDescription("pending").assertIsDisplayed()
    }

    @Test
    fun sentMessage_showsSingleCheck() {
        composeRule.setContent {
            MessageStatusIcon(
                status = MsgStatus.SENT,
                deliveredTint = androidx.compose.ui.graphics.Color.Gray,
                readTint = androidx.compose.ui.graphics.Color.Blue,
            )
        }
        composeRule.onNodeWithContentDescription("sent").assertIsDisplayed()
    }

    @Test
    fun deliveredMessage_showsDoubleCheck() {
        composeRule.setContent {
            MessageStatusIcon(
                status = MsgStatus.DELIVERED,
                deliveredTint = androidx.compose.ui.graphics.Color.Gray,
                readTint = androidx.compose.ui.graphics.Color.Blue,
            )
        }
        composeRule.onNodeWithContentDescription("delivered").assertIsDisplayed()
    }

    @Test
    fun readMessage_showsDoubleCheck() {
        composeRule.setContent {
            MessageStatusIcon(
                status = MsgStatus.READ,
                deliveredTint = androidx.compose.ui.graphics.Color.Gray,
                readTint = androidx.compose.ui.graphics.Color.Blue,
            )
        }
        composeRule.onNodeWithContentDescription("read").assertIsDisplayed()
    }
}
