package com.alezenonos.nestbaby.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.alezenonos.nestbaby.R
import com.alezenonos.nestbaby.logbook.Category
import com.alezenonos.nestbaby.reports.Part
import com.alezenonos.nestbaby.ui.printing.PrintHost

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
    NAPPY_PHOTOS,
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

/** The page [over] shows in place of the tabs; null when it shows none, or not to this person. */
internal fun pageOver(
    over: Over?,
    shown: Shown,
    actions: MainActions,
): (@Composable () -> Unit)? {
    val nappyPhotos = shown.nappyPhotos
    val onClose = { actions.onOver(null) }
    return when {
        over == Over.GROWTH -> (
            {
                val onAdd = { actions.onForm(LogChoice.GROWTH) }
                Box(Modifier.fillMaxSize()) {
                    GrowthHost(shown, GrowthActions(onClose, onAdd, actions.onOpen))
                    Messages(actions.quick.messages, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
                }
            }
        )
        over == Over.PRINT && !shown.guest -> ({ PrintHost(shown, onClose) })
        over == Over.NAPPY_PHOTOS && nappyPhotos != null -> ({ NappyPhotosHost(shown, nappyPhotos, onClose) })
        else -> null
    }
}
