package com.alezenonos.nestbaby.ui.account

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.alezenonos.nestbaby.account.UnfinishedAccount
import com.alezenonos.nestbaby.ui.theme.NestBabyTheme
import com.android.tools.screenshot.PreviewTest

private const val EMAIL = "alex@example.com"
private val quiet = FormStatus()
private val noActions = CodeActions({}, {}, {}, {})

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun WelcomeScreenshot() = NestBabyTheme { WelcomeScreen({}, {}) }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun WelcomeWithGoogleScreenshot() = NestBabyTheme { WelcomeScreen({}, {}, quiet, onGoogle = {}) }

/** On its side the phone is too short for everything: the screen scrolls and no button is squeezed away. */
@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 844, heightDp = 360)
@Composable
fun WelcomeOnItsSideScreenshot() = NestBabyTheme { WelcomeScreen({}, {}, quiet, onGoogle = {}) }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun WelcomeNoGoogleOnPhoneScreenshot() =
    NestBabyTheme {
        WelcomeScreen({}, {}, FormStatus("Google sign-in isn't available on this phone."), onGoogle = {})
    }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun FinishAccountScreenshot() =
    NestBabyTheme {
        FinishAccountScreen(UnfinishedAccount(EMAIL, "Alex Smith", asksName = true), quiet, {}, {}) { _, _ -> }
    }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun FinishAccountNamedScreenshot() =
    NestBabyTheme {
        val status = FormStatus("Tick the box to go on.")
        FinishAccountScreen(UnfinishedAccount(EMAIL, "Alex", asksName = false), status, {}, {}) { _, _ -> }
    }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun CreateAccountScreenshot() = NestBabyTheme { CreateAccountScreen(quiet, {}, {}) { _, _, _, _ -> } }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun CreateAccountEmailTakenScreenshot() =
    NestBabyTheme {
        CreateAccountScreen(FormStatus("That email already has an account. Sign in instead."), {}, {}) { _, _, _, _ -> }
    }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun CodeScreenshot() = NestBabyTheme { CodeScreen(EMAIL, resendIn = 42, quiet, noActions) }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun CodeWrongScreenshot() =
    NestBabyTheme {
        CodeScreen(EMAIL, resendIn = 0, FormStatus("That code didn't work. Check it or send a new one."), noActions)
    }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun SignInScreenshot() = NestBabyTheme { SignInScreen(quiet, {}, {}) { _, _ -> } }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun SignInWrongPairScreenshot() =
    NestBabyTheme { SignInScreen(FormStatus("That email and password don't match an account."), {}, {}) { _, _ -> } }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun ForgotPasswordScreenshot() = NestBabyTheme { ForgotPasswordScreen(quiet, {}) {} }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun ResetPasswordScreenshot() =
    NestBabyTheme {
        ResetPasswordScreen(EMAIL, FormStatus("If that address has an account, we have sent a code."), {}) { _, _ -> }
    }

@PreviewTest
@Preview(showBackground = true, backgroundColor = 0xFFFAF7F2, widthDp = 390, heightDp = 844)
@Composable
fun LoadingScreenshot() = NestBabyTheme { LoadingScreen {} }
