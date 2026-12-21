package com.alezenonos.nestbaby.ui

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * For a short label in a tight space (a tab, a tile): at the phone's largest font sizes it shrinks
 * just enough to stay on one line, whole, instead of breaking mid-word or being cut off (issue #73).
 * [size] is the label's usual size, which it keeps whenever it fits.
 */
internal fun fitOnOneLine(size: TextUnit) = TextAutoSize.StepBased(minFontSize = 6.sp, maxFontSize = size)
