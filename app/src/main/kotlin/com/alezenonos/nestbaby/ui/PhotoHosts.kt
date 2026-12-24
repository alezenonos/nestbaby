package com.alezenonos.nestbaby.ui

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.alezenonos.nestbaby.logbook.Memory
import com.alezenonos.nestbaby.photos.Photo
import com.alezenonos.nestbaby.photos.PhotoDraft
import com.alezenonos.nestbaby.photos.PhotoSize
import com.alezenonos.nestbaby.photos.PhotoStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** The photos of [store] as they are now, for the screens; null without a store. */
@Composable
internal fun shownPhotos(store: PhotoStore?): ShownPhotos? {
    if (store == null) return null
    val saved by store.photos.collectAsState()
    val art =
        remember(store) {
            PhotoArt(
                saved = { photo, size, modifier -> SavedPhoto(store, photo, size, modifier) },
                picked = { address, modifier -> PickedPhoto(store, address, modifier) },
            )
        }
    return ShownPhotos(saved, art) { memoryId, draft ->
        store.remove(draft.removed)
        store.add(memoryId, draft.picked)
    }
}

/** The memory form with its [photos], when there are any to keep; they are saved with the memory. */
@Composable
internal fun MemoryEditor(
    initial: Memory?,
    today: LocalDate,
    photos: ShownPhotos?,
    onBack: () -> Unit,
    onSave: (Memory) -> Unit,
) {
    if (photos == null) {
        MemoryFormScreen(initial, today, onBack, onSave = onSave)
        return
    }
    var draft by rememberSaveable { mutableStateOf(PhotoDraft()) }
    val saved = photos.of(initial?.id)
    val picker =
        rememberLauncherForActivityResult(PickPhotos()) { picked ->
            draft = draft.pick(picked.map(Uri::toString), saved)
        }
    val fields: @Composable () -> Unit = {
        PhotoFields(saved, draft, photos.art, onAdd = { picker.launch(draft.room(saved)) }) { draft = it }
    }
    MemoryFormScreen(initial, today, onBack, fields) { memory ->
        onSave(memory)
        photos.change(memory.id, draft)
    }
}

/** The phone's own photo picker, for as many pictures as the number given; it needs no permission. */
private class PickPhotos : ActivityResultContract<Int, List<Uri>>() {
    override fun createIntent(
        context: Context,
        input: Int,
    ): Intent {
        val images = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        // Asked for several, the picker takes no fewer than two.
        return if (input == 1) {
            ActivityResultContracts.PickVisualMedia().createIntent(context, images)
        } else {
            ActivityResultContracts.PickMultipleVisualMedia(input).createIntent(context, images)
        }
    }

    override fun parseResult(
        resultCode: Int,
        intent: Intent?,
    ): List<Uri> = ActivityResultContracts.PickMultipleVisualMedia().parseResult(resultCode, intent)
}

/** A photo from the store: the small copy first, then the full one when [size] asks for it and it can be had. */
@Composable
private fun SavedPhoto(
    store: PhotoStore,
    photo: Photo,
    size: PhotoSize,
    modifier: Modifier,
) = key(photo.id) {
    val image by produceState<ImageBitmap?>(null, photo.here, size) {
        if (photo.here) {
            value = store.picture(photo.id, PhotoSize.SMALL)?.drawable()
            if (size == PhotoSize.FULL) store.picture(photo.id, size)?.drawable()?.let { value = it }
        }
    }
    Picture(image, if (size == PhotoSize.FULL) ContentScale.Fit else ContentScale.Crop, modifier)
}

@Composable
private fun PickedPhoto(
    store: PhotoStore,
    address: String,
    modifier: Modifier,
) = key(address) {
    val image by produceState<ImageBitmap?>(null) { value = store.preview(address)?.drawable() }
    Picture(image, ContentScale.Crop, modifier)
}

@Composable
private fun Picture(
    image: ImageBitmap?,
    scale: ContentScale,
    modifier: Modifier,
) {
    if (image == null) {
        PhotoPlaceholder(modifier)
    } else {
        Image(image, contentDescription = "Photo", contentScale = scale, modifier = modifier)
    }
}

private suspend fun ByteArray.drawable(worker: CoroutineDispatcher = Dispatchers.Default): ImageBitmap? =
    withContext(worker) { BitmapFactory.decodeByteArray(this@drawable, 0, size)?.asImageBitmap() }
