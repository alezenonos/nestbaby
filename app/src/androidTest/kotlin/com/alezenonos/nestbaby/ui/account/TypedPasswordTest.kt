package com.alezenonos.nestbaby.ui.account

import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.alezenonos.nestbaby.ui.theme.NestBabyTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Android writes a screen's saved state to disk, so a typed password must not be in it; the email may be. */
@RunWith(AndroidJUnit4::class)
class TypedPasswordTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val restoration = StateRestorationTester(composeRule)
    private val status = FormStatus(message = null, busy = false)

    @Test
    fun signingInKeepsTheEmailAndNotThePassword() {
        restore { SignInScreen(status, onBack = {}, onForgot = {}) { _, _ -> } }
        type("Email", "mia@example.com")
        type("Password", "a secret one")
        restoration.emulateSavedInstanceStateRestore()
        assertEquals("mia@example.com", typed("Email"))
        assertEquals("", typed("Password"))
    }

    @Test
    fun creatingAnAccountDoesNotKeepThePassword() {
        restore { CreateAccountScreen(status, onBack = {}, onSignIn = {}) { _, _, _, _ -> } }
        type("Password", "a secret one")
        restoration.emulateSavedInstanceStateRestore()
        assertEquals("", typed("Password"))
    }

    @Test
    fun aNewPasswordIsNotKept() {
        restore { ResetPasswordScreen("mia@example.com", status, onBack = {}) { _, _ -> } }
        type("New password", "a secret one")
        restoration.emulateSavedInstanceStateRestore()
        assertEquals("", typed("New password"))
    }

    private fun restore(content: @Composable () -> Unit) = restoration.setContent { NestBabyTheme { content() } }

    private fun field(label: String) = composeRule.onNode(hasSetTextAction() and hasText(label))

    private fun type(
        label: String,
        text: String,
    ) = field(label).performTextInput(text)

    // What was typed, before the field shows it as dots.
    private fun typed(label: String): String? =
        field(label)
            .fetchSemanticsNode()
            .config
            .getOrNull(SemanticsProperties.InputText)
            ?.text
}
