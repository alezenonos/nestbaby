package com.alezenonos.nestbaby.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable

/** The app's Material 3 theme. It applies Material's defaults until the product design sets its own. */
@Composable
fun NestBabyTheme(content: @Composable () -> Unit) {
    MaterialTheme(content = content)
}
