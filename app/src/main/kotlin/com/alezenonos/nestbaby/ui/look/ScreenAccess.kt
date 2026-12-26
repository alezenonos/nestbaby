package com.alezenonos.nestbaby.ui.look

import androidx.compose.runtime.staticCompositionLocalOf

/** The Family tab's way to the Screen screen: what is chosen now ([summary]), and opening and closing it. */
internal class ScreenAccess(
    val summary: String,
    val onOpen: () -> Unit,
    val onClose: () -> Unit,
)

/** This phone's screen choice; null, as in screenshot tests, leaves its row out. */
internal val LocalScreen = staticCompositionLocalOf<ScreenAccess?> { null }
