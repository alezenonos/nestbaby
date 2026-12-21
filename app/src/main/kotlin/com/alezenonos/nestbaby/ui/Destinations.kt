package com.alezenonos.nestbaby.ui

import androidx.annotation.DrawableRes
import com.alezenonos.nestbaby.R

/** The four tabs of the bottom bar. */
enum class Tab(
    val label: String,
    @param:DrawableRes val icon: Int,
) {
    TODAY("Today", R.drawable.ic_home),
    TIMELINE("Timeline", R.drawable.ic_timeline),
    MEMORIES("Memories", R.drawable.ic_star),
    FAMILY("Family", R.drawable.ic_family),
}

/** What can be shown over the tabs: the + sheet or the Growth screen. */
internal enum class Over { LOG_SHEET, GROWTH }

/** The forms the + sheet opens. */
internal enum class LogChoice {
    TIMER,
    BREASTFEED,
    BOTTLE,
    SOLIDS,
    NAPPY,
    MEDICINE,
    TEMPERATURE,
    VACCINE,
    GROWTH,
    MEMORY,
}
