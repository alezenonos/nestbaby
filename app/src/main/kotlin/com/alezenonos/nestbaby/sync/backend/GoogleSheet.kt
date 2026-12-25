package com.alezenonos.nestbaby.sync.backend

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.alezenonos.nestbaby.account.GoogleAnswer
import com.alezenonos.nestbaby.account.GoogleClosed
import com.alezenonos.nestbaby.account.GoogleFailed
import com.alezenonos.nestbaby.account.GoogleSignIn
import com.alezenonos.nestbaby.account.GoogleUnavailable
import com.alezenonos.nestbaby.account.hashedNonce
import com.alezenonos.nestbaby.account.newNonce
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * The phone's own sheet for choosing a Google account. [webClientId] names NestBaby to Google. The answer is
 * waited for in [scope], which outlives a rotation, so a choice made after one is not lost.
 */
class GoogleSheet(
    private val webClientId: String,
    private val scope: CoroutineScope,
) {
    private var asking: Job? = null

    /**
     * Opens the sheet over [activity], which must be the activity on screen, and hands its answer to
     * [onAnswer]. Asking again closes the sheet before, so there is never more than one answer.
     */
    fun ask(
        activity: Context,
        onAnswer: (GoogleAnswer) -> Unit,
    ) {
        asking?.cancel()
        asking = scope.launch(Dispatchers.Main) { onAnswer(answer(activity)) }
    }

    private suspend fun answer(activity: Context): GoogleAnswer {
        val nonce = newNonce()
        val option = GetSignInWithGoogleOption.Builder(webClientId).setNonce(hashedNonce(nonce)).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        return try {
            val chosen = CredentialManager.create(activity).getCredential(activity, request).credential
            if (chosen is CustomCredential && chosen.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                GoogleSignIn(GoogleIdTokenCredential.createFrom(chosen.data).idToken, nonce)
            } else {
                GoogleFailed
            }
        } catch (refused: GetCredentialException) {
            answerFor(refused)
        } catch (_: GoogleIdTokenParsingException) {
            GoogleFailed
        }
    }

    /** Forgets, at sign-out, which account was chosen, so the phone's next person is asked afresh. */
    fun forget(context: Context) {
        scope.launch {
            try {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            } catch (_: ClearCredentialException) {
                // The sheet asks every time anyway; the sign-out itself has already happened.
            }
        }
    }

    private fun answerFor(refused: GetCredentialException): GoogleAnswer =
        when (refused) {
            is GetCredentialCancellationException -> GoogleClosed
            is NoCredentialException,
            is GetCredentialProviderConfigurationException,
            is GetCredentialUnsupportedException,
            -> GoogleUnavailable
            else -> GoogleFailed
        }
}
