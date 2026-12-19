package com.alezenonos.nestbaby

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.alezenonos.nestbaby.ui.AppRoot
import com.alezenonos.nestbaby.ui.Flows
import com.alezenonos.nestbaby.ui.NestBabyApp
import com.alezenonos.nestbaby.ui.theme.NestBabyTheme

/**
 * The app's single activity. With backend settings it opens on the parent's account; without
 * them it hosts the draft app over sample data.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as NestBabyApplication
        val backend = app.backend
        val account = app.accountFlow
        val family = app.familyFlow
        setContent {
            NestBabyTheme {
                if (backend != null && account != null && family != null) {
                    AppRoot(backend, Flows(account, family))
                } else {
                    NestBabyApp()
                }
            }
        }
    }
}
