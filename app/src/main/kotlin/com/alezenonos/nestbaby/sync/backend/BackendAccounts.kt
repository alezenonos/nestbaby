package com.alezenonos.nestbaby.sync.backend

import com.alezenonos.nestbaby.account.AccountResult
import com.alezenonos.nestbaby.account.AccountService
import com.alezenonos.nestbaby.account.resultForRefusal
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.OtpType
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.exception.AuthRestException
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.postgrest
import io.ktor.client.plugins.HttpRequestTimeoutException
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** The key the parent's display name is kept under in the account's own details. */
const val DISPLAY_NAME_KEY = "display_name"

/**
 * The key the agreed version of the policy and terms is kept under in the account's own details. The
 * account's creation time says when.
 */
const val AGREED_POLICY_KEY = "agreed_policy"

/** What the server says when the family is no longer as the person deleting their account was told. */
private const val FAMILY_CHANGED = "the family has changed"

/** [AccountService] over the backend's sign-in service; [onDeleted] hears that the account is gone. */
internal class BackendAccounts(
    private val client: SupabaseClient,
    private val onDeleted: () -> Unit,
) : AccountService {
    override suspend fun signUp(
        name: String,
        email: String,
        password: String,
        agreedPolicy: String,
    ): AccountResult =
        attempt {
            val user =
                client.auth.signUpWith(Email) {
                    this.email = email
                    this.password = password
                    data =
                        buildJsonObject {
                            put(DISPLAY_NAME_KEY, name)
                            put(AGREED_POLICY_KEY, agreedPolicy)
                        }
                }
            when {
                // Signed in at once: the service is not asking for confirmation.
                user == null -> AccountResult.DONE
                // For an address that already has an account the service answers with a user that
                // has no sign-in identity, instead of an error.
                user.identities.isNullOrEmpty() -> AccountResult.EMAIL_TAKEN
                else -> AccountResult.NEEDS_CONFIRMATION
            }
        }

    override suspend fun confirmEmail(
        email: String,
        code: String,
    ): AccountResult =
        attempt {
            client.auth.verifyEmailOtp(OtpType.Email.SIGNUP, email, code)
            AccountResult.DONE
        }

    override suspend fun resendCode(email: String): AccountResult =
        attempt {
            client.auth.resendEmail(OtpType.Email.SIGNUP, email)
            AccountResult.DONE
        }

    override suspend fun signIn(
        email: String,
        password: String,
    ): AccountResult =
        attempt {
            client.auth.signInWith(Email) {
                this.email = email
                this.password = password
            }
            AccountResult.DONE
        }

    override suspend fun requestReset(email: String): AccountResult =
        attempt {
            client.auth.resetPasswordForEmail(email)
            AccountResult.DONE
        }

    override suspend fun resetPassword(
        email: String,
        code: String,
        newPassword: String,
    ): AccountResult =
        attempt {
            // The code signs the parent in; the new password is then set on their own account.
            client.auth.verifyEmailOtp(OtpType.Email.RECOVERY, email, code)
            val saved =
                attempt {
                    client.auth.updateUser { password = newPassword }
                    AccountResult.DONE
                }
            if (saved == AccountResult.DONE) {
                saved
            } else {
                // Signed in on a used-up code with the old password still set: start over instead.
                client.auth.signOut()
                AccountResult.PASSWORD_NOT_SAVED
            }
        }

    override suspend fun deleteAccount(
        password: String,
        deletesLog: Boolean,
    ): AccountResult {
        val email = client.auth.currentUserOrNull()?.email ?: return AccountResult.FAILED
        // Signing in again checks the password and records when it was typed, which the server asks for.
        val checked = signIn(email, password)
        return if (checked == AccountResult.DONE) deleteOnServer(deletesLog) else checked
    }

    private suspend fun deleteOnServer(deletesLog: Boolean): AccountResult =
        attempt {
            client.postgrest.rpc("delete_account", buildJsonObject { put("deletes_log", deletesLog) })
            onDeleted()
            // Only on the phone: the server's side of the session went with the account.
            client.auth.clearSession()
            AccountResult.DONE
        }

    private suspend fun attempt(call: suspend () -> AccountResult): AccountResult =
        try {
            call()
        } catch (refused: AuthRestException) {
            resultForRefusal(refused.errorCode?.value)
        } catch (refused: RestException) {
            if (refused.error == FAMILY_CHANGED) AccountResult.FAMILY_CHANGED else AccountResult.FAILED
        } catch (_: HttpRequestException) {
            AccountResult.OFFLINE
        } catch (_: HttpRequestTimeoutException) {
            AccountResult.OFFLINE
        }
}
