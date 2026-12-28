package com.shahaabapps.watchdog.feature.childphoto

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.child.ChildRepository
import com.shahaabapps.core.firebase.childphoto.ChildPhotoRepository
import com.shahaabapps.core.firebase.childphoto.MAX_CHILD_PHOTO_BYTES
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.widget.WidgetRefreshWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import javax.inject.Inject

/** The stored picture's side, in pixels: sharp on an avatar and the map pin, small to store. */
internal const val PHOTO_SIDE_PX = 256
private const val JPEG_QUALITY = 85
private const val LOWER_JPEG_QUALITY = 60

/** The longest the shorter side of a picture is while it is being cropped. */
private const val CROP_SHORT_SIDE_PX = 1080

/** The picture at [uri], decoded at a size fit for cropping, or null when it can't be read. */
internal fun pictureForCrop(context: Context, uri: Uri): Bitmap? = runCatching {
    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        // A 12-megapixel photo isn't needed to choose a 256 px avatar.
        val shortest = minOf(info.size.width, info.size.height)
        decoder.setTargetSampleSize(maxOf(1, shortest / CROP_SHORT_SIDE_PX))
    }
}.getOrNull()

/** The [crop] square of [source] as a small JPEG; only this ever leaves the phone, sealed. */
internal fun avatarJpeg(source: Bitmap, crop: CropSquare): ByteArray {
    val square = Bitmap.createBitmap(source, crop.left, crop.top, crop.side, crop.side)
    val small = Bitmap.createScaledBitmap(square, PHOTO_SIDE_PX, PHOTO_SIDE_PX, true)
    fun jpeg(quality: Int) = ByteArrayOutputStream().also { small.compress(Bitmap.CompressFormat.JPEG, quality, it) }.toByteArray()
    return jpeg(JPEG_QUALITY).takeIf { it.size <= MAX_CHILD_PHOTO_BYTES } ?: jpeg(LOWER_JPEG_QUALITY)
}

/**
 * The children's profile pictures, decrypted in memory only (nothing is written
 * to this phone's storage), keyed by both the phone's child id and the kid key
 * so any avatar finds them. Also saves and removes a picture.
 */
@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class)
class ChildPhotosViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    authRepository: AuthRepository,
    childRepository: ChildRepository,
    private val photos: ChildPhotoRepository,
) : ViewModel() {

    val byKey: StateFlow<Map<String, ImageBitmap>> = authRepository.currentUserId
        .flatMapLatest { uid -> if (uid == null) flowOf(emptyList()) else childRepository.observeLinkedChildren(uid) }
        .map { children -> children.map { it.childId to it.kidKey } }
        .distinctUntilChanged()
        .flatMapLatest { ids ->
            if (ids.isEmpty()) return@flatMapLatest flowOf(emptyMap())
            combine(
                ids.map { (childId, kidKey) ->
                    photos.observe(childId)
                        .map { jpeg -> jpeg?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }?.asImageBitmap() }
                        .catch { emit(null) }
                        .onStart { emit(null) }
                        .map { Triple(childId, kidKey, it) }
                },
            ) { all ->
                buildMap {
                    all.forEach { (childId, kidKey, picture) ->
                        if (picture != null) {
                            put(childId, picture)
                            // A kid with two phones: either phone's picture stands for the kid.
                            putIfAbsent(kidKey, picture)
                        }
                    }
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), emptyMap())

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    /** The picture at [uri], ready for the "move and zoom" step; null when it can't be opened. */
    suspend fun open(uri: Uri): Bitmap? = withContext(Dispatchers.IO) { pictureForCrop(context, uri) }
        .also { if (it == null) _messages.tryEmit(str(R.string.p_that_picture_couldnt_be_opened)) }

    /** Saves the [crop] square of [picture] as [childId]'s profile picture. */
    fun set(childId: String, picture: Bitmap, crop: CropSquare) {
        viewModelScope.launch {
            val jpeg = withContext(Dispatchers.Default) { runCatching { avatarJpeg(picture, crop) }.getOrNull() }
            val saved = jpeg?.let { photos.save(childId, it) }
            if (saved is AppResult.Success) WidgetRefreshWorker.refreshNow(context)
            _messages.tryEmit(
                when {
                    jpeg == null -> str(R.string.p_that_picture_couldnt_be_used)
                    saved is AppResult.Success -> str(R.string.p_picture_saved)
                    else -> str(R.string.p_couldnt_save_the_picture_verify)
                },
            )
        }
    }

    /** Deletes [childId]'s picture, here and on the server. */
    fun remove(childId: String) {
        viewModelScope.launch {
            val removed = photos.remove(childId)
            if (removed is AppResult.Success) WidgetRefreshWorker.refreshNow(context)
            _messages.tryEmit(if (removed is AppResult.Success) str(R.string.p_picture_deleted) else str(
                R.string.p_couldnt_delete_the_picture,
            ))
        }
    }

    private companion object {
        const val STOP_AFTER_MS = 5_000L
    }
}
