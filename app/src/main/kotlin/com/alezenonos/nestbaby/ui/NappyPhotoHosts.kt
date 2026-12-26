package com.alezenonos.nestbaby.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import com.alezenonos.nestbaby.logbook.Entry
import com.alezenonos.nestbaby.photos.CameraPhotos
import com.alezenonos.nestbaby.photos.NO_KEY_YET
import com.alezenonos.nestbaby.photos.PhotoDraft
import com.alezenonos.nestbaby.photos.nappiesWithPhoto
import com.alezenonos.nestbaby.photos.on
import com.alezenonos.nestbaby.photos.toAskAbout
import com.alezenonos.nestbaby.ui.theme.Muted
import kotlinx.coroutines.launch

/** The nappy form, with a place for a photo when this phone's parent keeps photos; it is saved with the nappy. */
@Composable
internal fun NappyEditor(
    initial: Entry.Nappy?,
    shown: Shown,
    onBack: () -> Unit,
    onSave: (Entry.Nappy) -> Unit,
) {
    val photos = shown.nappyPhotos
    if (photos == null) {
        NappyScreen(initial, shown.now, onBack, NappyHelp(shown.babyName, shown.born), onSave)
        return
    }
    var draft by rememberSaveable { mutableStateOf(PhotoDraft()) }
    var adding by rememberSaveable { mutableStateOf(false) }
    val saved = photos.of(initial?.id)
    val left = draft.left(saved)
    val leave = {
        draft.picked.forEach(photos.nappies.drop)
        onBack()
    }
    val field: @Composable () -> Unit = {
        val hasPhoto = left.isNotEmpty() || draft.picked.isNotEmpty()
        NappyPhotoField(hasPhoto, shown.otherParent, onAdd = { adding = true }) {
            draft.picked.forEach(photos.nappies.drop)
            draft = PhotoDraft(removed = saved.map { it.id }.toSet())
        }
    }
    BackHandler(onBack = leave)
    NappyScreen(initial, shown.now, leave, NappyHelp(shown.babyName, shown.born, field)) { nappy ->
        val change = draft.on(nappy, saved)
        (draft.picked - change.picked.toSet()).forEach(photos.nappies.drop)
        onSave(nappy)
        photos.nappies.change(nappy.id, change)
    }
    if (adding) {
        BackHandler { adding = false }
        // Over the form, which keeps what was filled in.
        FullScreen {
            PhotoSources(shown.babyName, photos.nappies, onBack = { adding = false }) { address ->
                draft = draft.copy(picked = listOf(address))
                adding = false
            }
        }
    }
}

/** Takes a photo with the phone's camera or has one picked, and gives its address to [onPicked]. */
@Composable
private fun PhotoSources(
    babyName: String,
    nappies: NappyChanges,
    onBack: () -> Unit,
    onPicked: (String) -> Unit,
) {
    val context = LocalContext.current
    var hasCamera by rememberSaveable {
        mutableStateOf(context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY))
    }
    // Kept here, as the phone may stop the app while its camera is open.
    var taking by rememberSaveable { mutableStateOf<String?>(null) }
    val camera =
        rememberLauncherForActivityResult(TakePhoto()) { taken ->
            taking?.let { if (taken) onPicked(it) else nappies.drop(it) }
            taking = null
        }
    val picker =
        rememberLauncherForActivityResult(PickPhotos()) { picked -> picked.firstOrNull()?.let { onPicked("$it") } }
    var noKey by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val open = {
        val address = CameraPhotos(context).newAddress()
        taking = address.toString()
        try {
            camera.launch(address)
        } catch (
            @Suppress("SwallowedException") none: ActivityNotFoundException,
        ) {
            // No camera app: the parent can still choose a photo.
            hasCamera = false
        }
    }
    val onTake: () -> Unit = {
        scope.launch {
            // The app has the only copy of a photo it takes, so not when it could not be saved.
            noKey = !nappies.canAdd()
            if (!noKey) open()
        }
    }
    AddNappyPhotoScreen(babyName, onBack, onTake.takeIf { hasCamera }, NO_KEY_YET.takeIf { noKey }) { picker.launch(1) }
}

/** The phone's own camera, told to write into the app's file; from Android 17 on an app must grant that itself. */
private class TakePhoto : ActivityResultContracts.TakePicture() {
    override fun createIntent(
        context: Context,
        input: Uri,
    ): Intent =
        super
            .createIntent(context, input)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            .apply { clipData = ClipData.newRawUri(null, input) }
}

/** The list of nappies with a photo, and one of the photos over the whole screen once it is tapped. */
@Composable
internal fun NappyPhotosHost(
    shown: Shown,
    photos: ShownPhotos,
    onClose: () -> Unit,
) {
    var viewing by rememberSaveable { mutableStateOf<String?>(null) }
    val nappies = nappiesOf(shown, photos)
    val viewed = nappies.flatMap { photos.of(it.id) }.firstOrNull { it.id == viewing }
    BackHandler(onBack = onClose)
    FullScreen { NappyPhotosScreen(nappies, photos, onClose) { viewing = it.id } }
    if (viewed != null) {
        BackHandler { viewing = null }
        PhotoViewer(listOf(viewed), 0, photos.art) { viewing = null }
    }
}

// Kept while nothing changes: the log can be thousands of entries, and the clock redraws each second.
@Composable
private fun nappiesOf(
    shown: Shown,
    photos: ShownPhotos,
): List<Entry.Nappy> = remember(shown.book, photos.saved) { shown.book.nappiesWithPhoto(photos.saved) }

/** What the Timeline shows about nappy photos; null for a guest, who is not told of them. */
@Composable
internal fun timelinePhotos(
    shown: Shown,
    onList: () -> Unit,
): TimelinePhotos? {
    val photos = shown.nappyPhotos ?: return null
    val nappies = nappiesOf(shown, photos)
    val ids = remember(nappies) { nappies.map { it.id }.toSet() }
    var answer by rememberSaveable { mutableStateOf<String?>(null) }
    val quietUntil =
        photos.nappies.old
            ?.quietUntil
            ?.collectAsState()
            ?.value
    val today = shown.now.toLocalDate()
    val old = nappies.toAskAbout(today, quietUntil)
    val question: (@Composable () -> Unit)? =
        when {
            answer != null -> ({ Text(answer.orEmpty(), fontSize = 15.sp, color = Muted) })
            old.isEmpty() || photos.nappies.old == null -> null
            else -> (
                {
                    val onDelete = {
                        old.forEach { photos.nappies.change(it.id, removalOf(photos, it.id)) }
                        answer = shown.otherParent?.let { "Deleted. They go from $it's phone too." } ?: "Deleted."
                    }
                    OldPhotosCard(old.size, onDelete) {
                        photos.nappies.old.keep(today)
                        answer = "Kept. We'll ask again in 30 days."
                    }
                }
            )
        }
    return TimelinePhotos(ids, onList, question)
}

/** Takes every photo off the nappy with [entryId]. */
internal fun removalOf(
    photos: ShownPhotos,
    entryId: String,
) = PhotoDraft(removed = photos.of(entryId).map { it.id }.toSet())
