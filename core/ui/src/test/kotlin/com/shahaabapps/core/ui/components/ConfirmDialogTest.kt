package com.shahaabapps.core.ui.components

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.shahaabapps.core.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
// Native graphics: a sheet sits in a layer whose matrix Robolectric's legacy graphics can't invert, so taps never reach it.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ConfirmDialogTest {
    @get:Rule
    val compose = createComposeRule()

    private var confirmed = 0
    private var dismissed = 0

    private fun show() = compose.setContent {
        AppTheme {
            ConfirmDialog(
                title = "Delete this screenshot?",
                message = "It will be removed for good.",
                confirmText = "Delete",
                onConfirm = { confirmed++ },
                onDismiss = { dismissed++ },
            )
        }
    }

    @Test
    fun showsTitleMessageAndButtons() {
        show()
        compose.onNodeWithText("Delete this screenshot?").assertIsDisplayed()
        compose.onNodeWithText("It will be removed for good.").assertIsDisplayed()
        compose.onNodeWithText("Cancel").assertIsDisplayed()
        compose.onNodeWithText("Delete").assertIsDisplayed()
    }

    @Test
    fun confirmCallsOnConfirmOnly() {
        show()
        compose.onNodeWithText("Delete").performClick()
        assertEquals(1, confirmed)
        assertEquals(0, dismissed)
    }

    @Test
    fun cancelCallsOnDismissOnly() {
        show()
        compose.onNodeWithText("Cancel").performClick()
        assertEquals(0, confirmed)
        assertEquals(1, dismissed)
    }
}
