package com.alezenonos.nestbaby.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.alezenonos.nestbaby.account.AccountFlow
import com.alezenonos.nestbaby.account.AccountScreen
import com.alezenonos.nestbaby.account.Landing
import com.alezenonos.nestbaby.account.landing
import com.alezenonos.nestbaby.account.lastKnown
import com.alezenonos.nestbaby.sync.AuthState
import com.alezenonos.nestbaby.sync.backend.Backend
import com.alezenonos.nestbaby.ui.account.AccountHost
import com.alezenonos.nestbaby.ui.account.ChoiceScreen
import com.alezenonos.nestbaby.ui.account.LoadingScreen
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.launch

/**
 * The app behind a real account: the welcome and sign-in screens for a signed-out parent, and the
 * tabs once they are in a family. [flow] holds the signed-out screens' state.
 */
@Composable
fun AppRoot(
    backend: Backend,
    flow: AccountFlow,
) {
    // Not the raw state: offline, a failed session refresh must not take a signed-in parent off Today.
    val known = remember { backend.authState.runningFold(AuthState.Unknown, ::lastKnown) }
    val auth by known.collectAsState(AuthState.Unknown)
    val userId = (auth as? AuthState.SignedIn)?.userId
    val inFamily by remember(userId) { userId?.let(backend::inFamily) ?: flowOf(null) }.collectAsState(null)
    val scope = rememberCoroutineScope()
    val signOut: () -> Unit = { scope.launch { backend.endSession() } }

    val landing = landing(auth, inFamily)
    // Once signed in, start from the welcome screen the next time this phone is signed out. Not
    // while loading: a rotation passes through loading and must keep the screen being filled in.
    LaunchedEffect(userId) { if (userId != null) flow.show(AccountScreen.Welcome) }
    when (landing) {
        Landing.TODAY -> NestBabyApp()
        Landing.WELCOME -> FullScreen { AccountHost(flow, System::currentTimeMillis) }
        Landing.CHOICE -> FullScreen { ChoiceScreen(onSignOut = signOut) }
        Landing.LOADING -> FullScreen { LoadingScreen(onSignOut = signOut.takeIf { userId != null }) }
    }
}
