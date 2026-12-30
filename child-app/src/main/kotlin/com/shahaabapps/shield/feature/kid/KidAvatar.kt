package com.shahaabapps.shield.feature.kid

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.childphoto.ChildPhotoRepository
import com.shahaabapps.core.model.ChildAccount
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

private const val KEEP_MS = 5_000L

/**
 * The picture a parent chose for this child in Watch Dog. It is stored sealed
 * with this phone's own data key, so Shield can open it; Shield only shows it.
 */
@HiltViewModel
class KidPhotoViewModel @Inject constructor(
    authRepository: AuthRepository,
    photos: ChildPhotoRepository,
) : ViewModel() {
    private val _mark = MutableStateFlow<Int?>(null)

    /**
     * A number that differs when the picture does (null while there is none, or none was read yet),
     * so a page can tell a new picture from the one it showed last. Set by the same read as [photo].
     */
    val mark: StateFlow<Int?> = _mark

    val photo: StateFlow<ImageBitmap?> =
        (authRepository.currentUserIdOrNull()?.let(photos::observe) ?: flowOf(null))
            .map { jpeg ->
                jpeg?.let { _mark.value = it.contentHashCode() }
                jpeg?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }?.asImageBitmap()
            }
            // No picture is a normal answer; a failed read just leaves the initial.
            .catch { emit(null) }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_MS), null)
}

/** The child's picture in a gold ring, or their initial on their colours when there is none. */
@Composable
internal fun KidAvatar(child: ChildAccount, size: Dp, initialSize: TextUnit, viewModel: KidPhotoViewModel = hiltViewModel()) {
    val photo by viewModel.photo.collectAsStateWithLifecycle()
    Box(
        modifier = Modifier.size(size).clip(CircleShape).background(avatarBrush(child)).border(3.dp, KidGold, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        val picture = photo
        if (picture != null) {
            Image(
                bitmap = picture,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(CircleShape).border(3.dp, KidGold, CircleShape),
            )
        } else {
            Text(
                child.profile.name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = initialSize,
            )
        }
    }
}
