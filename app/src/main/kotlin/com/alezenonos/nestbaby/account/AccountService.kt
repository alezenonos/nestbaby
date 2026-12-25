package com.alezenonos.nestbaby.account

/** How the sign-in service answered. */
enum class AccountResult {
    /** It worked; where the parent is now signed in, the app's first screen follows. */
    DONE,

    /** The address already has an account. */
    EMAIL_TAKEN,

    /** The account exists but its email has not been confirmed with a code yet. */
    NEEDS_CONFIRMATION,

    /** The email and password do not match an account. */
    WRONG_PAIR,

    /** The code is wrong or has expired. */
    BAD_CODE,

    /** The reset code was accepted, but the new password could not be saved; the code is now used up. */
    PASSWORD_NOT_SAVED,

    /** The service is refusing more tries or more emails for now. */
    TOO_MANY,

    /** The family is not as the person was told when they asked to delete their account; nothing was deleted. */
    FAMILY_CHANGED,

    /** Google's sheet was answered with an account other than the signed-in one. */
    OTHER_ACCOUNT,

    /** No connection to the service. */
    OFFLINE,

    /** Anything else. */
    FAILED,
}

/**
 * The result for a refusal from the sign-in service, by its error [code]. A wrong and an expired
 * code share one code there, so they share one result here.
 */
fun resultForRefusal(code: String?): AccountResult =
    when (code) {
        "email_exists", "user_already_exists" -> AccountResult.EMAIL_TAKEN
        "email_not_confirmed" -> AccountResult.NEEDS_CONFIRMATION
        "invalid_credentials" -> AccountResult.WRONG_PAIR
        "otp_expired" -> AccountResult.BAD_CODE
        "over_email_send_rate_limit", "over_request_rate_limit" -> AccountResult.TOO_MANY
        else -> AccountResult.FAILED
    }

/** The sign-in service, as the account screens use it. Emails are already trimmed and lower-cased. */
interface AccountService {
    /**
     * Creates an account and emails a 6-digit code. [name] is kept with the account for the family step,
     * and [agreedPolicy], the version of the policy and terms the parent agreed to, as the record of it.
     */
    suspend fun signUp(
        name: String,
        email: String,
        password: String,
        agreedPolicy: String,
    ): AccountResult

    /** Confirms a new account's email with the emailed [code]; on [AccountResult.DONE] the parent is signed in. */
    suspend fun confirmEmail(
        email: String,
        code: String,
    ): AccountResult

    /** Emails a fresh confirmation code. */
    suspend fun resendCode(email: String): AccountResult

    suspend fun signIn(
        email: String,
        password: String,
    ): AccountResult

    /** Signs in with the account chosen in Google's sheet, making a new one if its address has none. */
    suspend fun signInWithGoogle(google: GoogleSignIn): AccountResult

    /**
     * Keeps what a new Google account's owner was asked: the [agreedPolicy] version, and their [name] unless it
     * is null because the account already has one.
     */
    suspend fun finishAccount(
        name: String?,
        agreedPolicy: String,
    ): AccountResult

    /** Emails a password-reset code if the address has an account. */
    suspend fun requestReset(email: String): AccountResult

    /**
     * Sets a new password using an emailed reset [code]. On [AccountResult.DONE] the parent is
     * signed in; on [AccountResult.PASSWORD_NOT_SAVED] they are left signed out.
     */
    suspend fun resetPassword(
        email: String,
        code: String,
        newPassword: String,
    ): AccountResult

    /**
     * Deletes the signed-in account after checking the [proof] that it is theirs, and signs the phone out.
     * [deletesLog] is what the person was told: whether their family's log goes too, as it does when they
     * are its only parent. If that is no longer so the answer is [AccountResult.FAMILY_CHANGED].
     */
    suspend fun deleteAccount(
        proof: Proof,
        deletesLog: Boolean,
    ): AccountResult
}
