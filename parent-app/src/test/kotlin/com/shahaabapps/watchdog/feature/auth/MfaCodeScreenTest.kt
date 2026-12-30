package com.shahaabapps.watchdog.feature.auth

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.ui.theme.AppTheme
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.lang.reflect.Proxy

/** The two-step sign-in page, run on the JVM (no phone): the local test server has no authenticator codes. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class, qualifiers = "w411dp-h891dp")
class MfaCodeScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private fun viewModel(): AuthViewModel {
        val repo = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(AuthRepository::class.java)) { _, method, _ ->
            if (method.name == "getCurrentUserId") emptyFlow<String?>() else null
        } as AuthRepository
        return AuthViewModel(repo)
    }

    @Test
    fun thePageOpensWithItsCountdown() {
        val vm = viewModel()
        compose.setContent { AppTheme { MfaCodeScreen(AuthUiState(mfaRequired = true), vm, onBack = {}) } }
        compose.onNodeWithText("Enter your 6-digit code").assertIsDisplayed()
        // The line that counts down to the next code once crashed the page: its number is put in as text.
        compose.onNodeWithText("A new code comes in", substring = true).assertIsDisplayed()
    }

    @Test
    fun aWrongCodeAsksAgain() {
        val vm = viewModel()
        compose.setContent {
            val state = AuthUiState(mfaRequired = true, mfaCode = "123456", errorMessage = "That code isn't right.")
            AppTheme { MfaCodeScreen(state, vm, onBack = {}) }
        }
        compose.onNodeWithText("That code isn't right.").assertIsDisplayed()
    }
}
