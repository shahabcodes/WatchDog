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

/** The centred square of a [width] x [height] picture: left, top and side. */
internal fun centreSquare(width: Int, height: Int): Triple<Int, Int, Int> {
    val side = minOf(width, height)
    return Triple((width - side) / 2, (height - side) / 2, side)
}

/**
 * The picture at [uri] as a small square JPEG, or null when it can't be read.
 * Cropped to its centre; the original never leaves the phone.
 */
internal fun squareJpeg(context: Context, uri: Uri): ByteArray? = runCatching {
    val source = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        // Decoded at a reduced size: a 12-megapixel photo isn't needed for a 256 px avatar.
        val shortest = minOf(info.size.width, info.size.height)
        decoder.setTargetSampleSize(maxOf(1, shortest / (PHOTO_SIDE_PX * 2)))
    }
    val (left, top, side) = centreSquare(source.width, source.height)
    val square = Bitmap.createBitmap(source, left, top, side, side)
    val small = Bitmap.createScaledBitmap(square, PHOTO_SIDE_PX, PHOTO_SIDE_PX, true)
    fun jpeg(quality: Int) = ByteArrayOutputStream().also { small.compress(Bitmap.CompressFormat.JPEG, quality, it) }.toByteArray()
    jpeg(JPEG_QUALITY).takeIf { it.size <= MAX_CHILD_PHOTO_BYTES } ?: jpeg(LOWER_JPEG_QUALITY)
}.getOrNull()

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

    /** Sets the picture at [uri] as [childId]'s profile picture. */
    fun set(childId: String, uri: Uri) {
        viewModelScope.launch {
            val jpeg = withContext(Dispatchers.IO) { squareJpeg(context, uri) }
            val saved = jpeg?.let { photos.save(childId, it) }
            _messages.tryEmit(
                when {
                    jpeg == null -> "That picture couldn't be opened"
                    saved is AppResult.Success -> "Picture saved"
                    else -> "Couldn't save the picture. Verify this child's phone, then try again."
                },
            )
        }
    }

    fun remove(childId: String) {
        viewModelScope.launch {
            val removed = photos.remove(childId)
            _messages.tryEmit(if (removed is AppResult.Success) "Picture removed" else "Couldn't remove the picture")
        }
    }

    private companion object {
        const val STOP_AFTER_MS = 5_000L
    }
}
