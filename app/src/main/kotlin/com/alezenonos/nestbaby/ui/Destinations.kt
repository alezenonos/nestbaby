package com.alezenonos.nestbaby.ui

import androidx.annotation.DrawableRes
import com.alezenonos.nestbaby.R
import com.alezenonos.nestbaby.logbook.Category
import com.alezenonos.nestbaby.reports.Part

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

/** What can be shown over the tabs: the + sheet, a short one for one [card] on Today, or a whole screen. */
internal enum class Over(
    val card: Category? = null,
) {
    LOG_SHEET,
    FEED_SHEET(Category.FEED),
    NAPPY_SHEET(Category.NAPPY),
    HEALTH_SHEET(Category.HEALTH),
    GROWTH,
    PRINT,
}

/** The forms the + sheet opens. */
internal enum class LogChoice(
    /** What closing the form without saving counts under; null when it is not counted. */
    val part: Part? = null,
) {
    // Leaving the timer is not leaving a form: the feed runs on.
    TIMER,
    BREASTFEED(Part.FEEDING),
    BOTTLE(Part.FEEDING),
    SOLIDS(Part.FEEDING),
    NAPPY(Part.NAPPIES),
    MEDICINE,
    TEMPERATURE,
    VACCINE,
    GROWTH(Part.GROWTH),
    MEMORY(Part.MEMORIES),
}
