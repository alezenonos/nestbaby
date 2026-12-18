package com.alezenonos.nestbaby

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.alezenonos.nestbaby.ui.theme.NestBabyTheme
import com.android.tools.screenshot.PreviewTest

@PreviewTest
@Preview(showBackground = true)
@Composable
fun GreetingScreenshot() {
    NestBabyTheme {
        Greeting(name = "nestbaby")
    }
}
