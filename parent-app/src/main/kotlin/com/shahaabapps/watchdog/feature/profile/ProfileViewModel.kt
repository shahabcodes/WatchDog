package com.shahaabapps.watchdog.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.profile.ProfileRepository
import com.shahaabapps.core.model.UserProfile
import com.shahaabapps.core.model.UserRole
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.messaging.serverWords
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileUiState(
    val name: String = "",
    val photoUrl: String? = null,
    val dateOfBirthMillis: Long? = null,
    val isSaving: Boolean = false,
    val isUploadingPhoto: Boolean = false,
    val errorMessage: String? = null,
) {
    val canSave: Boolean get() = name.isNotBlank() && !isSaving
}

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val profileRepository: ProfileRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    init {
        // When a profile already exists (editing, not first-time setup), fill the fields
        // from it once. We only seed fields the parent hasn't touched, so a late snapshot
        // can't wipe out an edit in progress. During first-time setup no profile exists yet,
        // so this simply waits and seeds nothing.
        val userId = authRepository.currentUserIdOrNull()
        if (userId != null) {
            viewModelScope.launch {
                val profile = profileRepository.observeProfile(userId).filterNotNull().first()
                _uiState.update { state ->
                    state.copy(
                        name = state.name.ifBlank { profile.name },
                        photoUrl = state.photoUrl ?: profile.photoUrl,
                        dateOfBirthMillis = state.dateOfBirthMillis ?: profile.dateOfBirthMillis,
                    )
                }
            }
        }
    }

    fun onNameChange(value: String) = _uiState.update { it.copy(name = value, errorMessage = null) }

    fun onDateOfBirthSelected(millis: Long) = _uiState.update { it.copy(dateOfBirthMillis = millis) }

    fun onPhotoPicked(bytes: ByteArray) {
        val userId = authRepository.currentUserIdOrNull() ?: return
        _uiState.update { it.copy(isUploadingPhoto = true, errorMessage = null) }
        viewModelScope.launch {
            when (val result = profileRepository.uploadAvatar(userId, bytes)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(isUploadingPhoto = false, photoUrl = result.data)
                }
                is AppResult.Failure -> _uiState.update {
                    it.copy(isUploadingPhoto = false, errorMessage = str(R.string.p_photo_upload_failed))
                }
            }
        }
    }

    fun save(onSaved: () -> Unit) {
        val state = _uiState.value
        val userId = authRepository.currentUserIdOrNull() ?: return
        if (!state.canSave) return
        _uiState.update { it.copy(isSaving = true, errorMessage = null) }
        viewModelScope.launch {
            val profile = UserProfile(
                id = userId,
                name = state.name.trim(),
                photoUrl = state.photoUrl,
                dateOfBirthMillis = state.dateOfBirthMillis,
                role = UserRole.PARENT,
            )
            when (val result = profileRepository.saveProfile(profile)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(isSaving = false) }
                    onSaved()
                }
                is AppResult.Failure -> _uiState.update {
                    it.copy(isSaving = false, errorMessage = serverWords(result.error)
                        ?: result.error.message ?: str(R.string.p_could_not_save_profile))
                }
            }
        }
    }
}
