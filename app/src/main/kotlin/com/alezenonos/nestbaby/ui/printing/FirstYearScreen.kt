package com.alezenonos.nestbaby.ui.printing

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.createBitmap
import com.alezenonos.nestbaby.logbook.Memory
import com.alezenonos.nestbaby.photos.Photo
import com.alezenonos.nestbaby.photos.PhotoSize
import com.alezenonos.nestbaby.photos.picture
import com.alezenonos.nestbaby.printing.FirstYear
import com.alezenonos.nestbaby.printing.PageSize
import com.alezenonos.nestbaby.printing.PrintKind
import com.alezenonos.nestbaby.printing.firstYear
import com.alezenonos.nestbaby.printing.firstYearTitle
import com.alezenonos.nestbaby.printing.hadFirstYear
import com.alezenonos.nestbaby.printing.paperOf
import com.alezenonos.nestbaby.printing.startWith
import com.alezenonos.nestbaby.ui.FormScreen
import com.alezenonos.nestbaby.ui.FullScreen
import com.alezenonos.nestbaby.ui.SaveButton
import com.alezenonos.nestbaby.ui.Shown
import com.alezenonos.nestbaby.ui.ShownPhotos
import com.alezenonos.nestbaby.ui.fitOnOneLine
import com.alezenonos.nestbaby.ui.importing.Quiet
import com.alezenonos.nestbaby.ui.importing.Working
import com.alezenonos.nestbaby.ui.theme.Line
import com.alezenonos.nestbaby.ui.theme.Muted
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.seconds

/** The first year of the baby of [shown], once it is over and counted; null before that, or without anything logged. */
@Composable
internal fun firstYearOf(
    shown: Shown,
    worker: CoroutineDispatcher = Dispatchers.Default,
): State<FirstYear?> {
    val (book, born, me) = Triple(shown.book, shown.born, shown.me)
    val over = hadFirstYear(born, shown.now.toLocalDate())
    return produceState<FirstYear?>(null, book, born, me, over) {
        // A year holds thousands of entries.
        value = if (over) withContext(worker) { book.firstYear(born, me) } else null
    }
}

/** A photo to pick for the page, and the memory it belongs to. */
internal class PagePhoto(
    val memory: Memory,
    val photo: Photo,
)

/** Every photo of the memories of [shown], in their order. */
private fun Shown.pagePhotos() =
    memories.flatMap { memory ->
        photos?.of(memory.id).orEmpty().map { PagePhoto(memory, it) }
    }

/** Marks that the parent wants no photo on the page. */
private const val NO_PHOTO = ""

/**
 * The page of the baby's first [year], null while that is being counted: the parent picks a photo, then prints it or
 * saves it for a studio.
 */
@Composable
internal fun FirstYearHost(
    shown: Shown,
    year: FirstYear?,
    onBack: () -> Unit,
) {
    if (year == null) {
        BackHandler(onBack = onBack)
        FullScreen { FormScreen(firstYearTitle(shown.babyName), onBack, bottom = {}) { Working("Counting the year…") } }
        return
    }
    val choices = remember(shown.memories, shown.photos) { shown.pagePhotos() }
    var pickedId by rememberSaveable { mutableStateOf<String?>(null) }
    val suggested = remember(choices) { choices.map { it.memory }.startWith(year.born)?.id }
    val picked =
        when (pickedId) {
            NO_PHOTO -> null
            else -> choices.firstOrNull { it.photo.id == pickedId } ?: choices.firstOrNull { it.memory.id == suggested }
        }
    val title = firstYearTitle(shown.babyName)
    val way =
        PrintedAs(
            photos = { listOfNotNull(picked?.photo) },
            name = { title },
            layout = firstYearLayout(year, shown.babyName),
            kind = PrintKind.FIRST_YEAR,
        )
    val memories = listOfNotNull(picked?.memory)
    val printer = rememberMemoryPrinter(shown, way)
    var forStudio by rememberSaveable { mutableStateOf(shown.studio?.unseen == PrintKind.FIRST_YEAR) }
    if (forStudio && shown.studio != null) {
        StudioHost(shown, shown.studio, memories, way) { forStudio = false }
        return
    }
    BackHandler(onBack = onBack)
    val page by pageOf(year, shown, picked?.photo)
    val actions =
        FirstYearActions(
            onBack = onBack,
            onPick = { pickedId = it?.photo?.id ?: NO_PHOTO },
            onPrint = { printer?.print(memories) },
            onStudio = { forStudio = true }.takeIf { shown.studio != null },
        )
    FullScreen { FirstYearScreen(FirstYearShown(title, year, page), PhotoPick(choices, picked, shown.photos), actions) }
    printer?.let { PrinterDialogs(it) }
}

/** The page as it will print, with the small copy of [photo]; null until it is drawn. */
@Composable
private fun pageOf(
    year: FirstYear,
    shown: Shown,
    photo: Photo?,
    worker: CoroutineDispatcher = Dispatchers.Default,
): State<Bitmap?> =
    produceState<Bitmap?>(null, year, shown.babyName, photo?.id) {
        while (true) {
            val picture =
                withContext(worker) {
                    photo?.let { shown.photos?.picture?.invoke(it, PhotoSize.SMALL) }?.picture(PREVIEW.width)
                }
            value = withContext(worker) { drawnPage(year, shown.babyName, photo, picture) }
            if (photo == null || picture != null) break
            // The photo may still be on its way from the other parent's phone.
            delay(RETRY)
        }
    }

private val RETRY = 5.seconds

/** A4, large enough for a phone's screen. */
private val PREVIEW = PageSize(width = 1240, height = 1754)

/** The page of the [year], with this [picture] of [photo]. */
internal fun drawnPage(
    year: FirstYear,
    name: String,
    photo: Photo?,
    picture: Bitmap?,
): Bitmap {
    val printed =
        picture?.let { found ->
            photo?.let { PrintedPhoto(it, PhotoSize.SMALL, found.width.toFloat() / found.height) }
        }
    val page = FirstYearPage(year, name, printed, paperOf(PREVIEW, 0f))
    return createBitmap(PREVIEW.width, PREVIEW.height).also {
        page.drawPhotos(Canvas(it), listOfNotNull(picture))
        page.drawWords(Canvas(it), alone = false)
    }
}

/** The [year] on show under its [title], and its [page] once that is drawn. */
internal class FirstYearShown(
    val title: String,
    val year: FirstYear,
    val page: Bitmap?,
)

/** The photos to pick from, and the [picked] one, if any; [photos] draws them. */
internal class PhotoPick(
    val choices: List<PagePhoto>,
    val picked: PagePhoto?,
    val photos: ShownPhotos?,
)

/** What the first year's screen can do; [onPick] takes null for no photo. Without [onStudio] it saves no files. */
internal class FirstYearActions(
    val onBack: () -> Unit = {},
    val onPick: (PagePhoto?) -> Unit = {},
    val onPrint: () -> Unit = {},
    val onStudio: (() -> Unit)? = null,
)

/** The page as it will print, the photos to [pick] from, and the ways to print it. */
@Composable
internal fun FirstYearScreen(
    shown: FirstYearShown,
    pick: PhotoPick,
    actions: FirstYearActions,
) {
    val bottom: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SaveButton("Print", onClick = actions.onPrint)
            actions.onStudio?.let {
                TextButton(it, Modifier.fillMaxWidth()) { Text("Save for a print studio", fontSize = 16.sp) }
            }
        }
    }
    FormScreen(shown.title, actions.onBack, bottom = bottom) {
        if (pick.choices.isNotEmpty()) PhotoRow(pick, actions.onPick)
        val spoken = shown.year.totals.joinToString(", ") { "${it.number} ${it.label}" }
        val sheet =
            Modifier
                .fillMaxWidth()
                .aspectRatio(PREVIEW.width.toFloat() / PREVIEW.height)
                .background(Color.White)
                .border(1.dp, Line)
        Box(sheet.semantics { contentDescription = "The page as it prints: $spoken" }) {
            shown.page?.let { Image(it.asImageBitmap(), contentDescription = null, Modifier.fillMaxSize()) }
        }
        Quiet("Made for A4 paper or larger.")
    }
}

@Composable
private fun PhotoRow(
    pick: PhotoPick,
    onPick: (PagePhoto?) -> Unit,
) = Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Text("Photo", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    // After "None", so that the picked one shows at once.
    val at = rememberLazyListState(pick.choices.indexOfFirst { it.photo.id == pick.picked?.photo?.id }.coerceAtLeast(0))
    LazyRow(
        state = at,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.selectableGroup(),
    ) {
        item {
            Choice("No photo", pick.picked == null, { onPick(null) }) {
                Text("None", color = Muted, maxLines = 1, autoSize = fitOnOneLine(14.sp))
            }
        }
        items(pick.choices, key = { it.photo.id }) { choice ->
            Choice(choice.memory.title, choice.photo.id == pick.picked?.photo?.id, { onPick(choice) }) {
                pick.photos
                    ?.art
                    ?.saved
                    ?.invoke(choice.photo, PhotoSize.SMALL, Modifier.fillMaxSize())
            }
        }
    }
}

@Composable
private fun Choice(
    name: String,
    picked: Boolean,
    onPick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    val (width, colour) = if (picked) 3.dp to MaterialTheme.colorScheme.primary else 1.dp to Line
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .size(72.dp)
                .border(width, colour, shape)
                .selectable(picked, role = Role.RadioButton, onClick = onPick)
                .semantics { contentDescription = name }
                .padding(if (picked) 5.dp else 1.dp)
                .clip(shape),
    ) { content() }
}
