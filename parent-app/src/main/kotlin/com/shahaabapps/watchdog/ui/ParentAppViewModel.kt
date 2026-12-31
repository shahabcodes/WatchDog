package com.shahaabapps.watchdog.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.messaging.FirebaseMessaging
import com.shahaabapps.core.firebase.auth.AuthRepository
import com.shahaabapps.core.firebase.messaging.MessagingTokenRepository
import com.shahaabapps.core.firebase.profile.ProfileRepository
import com.shahaabapps.core.model.UserProfile
import com.shahaabapps.watchdog.feature.alerts.LastPlaces
import com.shahaabapps.watchdog.feature.auth.SignedOutNote
import com.shahaabapps.watchdog.feature.overview.DashboardMemory
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

/** Top-level UI state that decides which screen the parent app shows. */
sealed interface ParentAppState {
    data object Loading : ParentAppState
    data object SignedOut : ParentAppState
    data class NeedsProfile(val userId: String) : ParentAppState
    data class Ready(val profile: UserProfile) : ParentAppState
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ParentAppViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    profileRepository: ProfileRepository,
    private val messagingTokenRepository: MessagingTokenRepository,
    private val dashboardStore: com.shahaabapps.watchdog.feature.overview.DashboardStore,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    /** Stores this device's FCM token so the geofence function can push to it. */
    fun registerFcmToken(userId: String) {
        viewModelScope.launch {
            runCatching {
                val token = FirebaseMessaging.getInstance().token.await()
                messagingTokenRepository.registerToken(userId, token)
            }
        }
    }

    /** From the locked page: the password opens Okiddo then. */
    fun signOut() {
        viewModelScope.launch { authRepository.signOut() }
    }

    val state: StateFlow<ParentAppState> = authRepository.currentUserId
        .distinctUntilChanged()
        .onEach {
            // Signed out of an account this phone was signed in to: the sign-in page will say what that costs.
            SignedOutNote.onAccount(context, signedIn = it != null)
            if (it == null) {
                DashboardMemory.clear()
                LastPlaces.clear()
                dashboardStore.clear()
            }
        }
        .flatMapLatest { userId ->
            when {
                userId == null -> flowOf(ParentAppState.SignedOut)
                else -> profileRepository.observeProfile(userId).map { profile ->
                    if (profile == null || profile.name.isBlank()) {
                        ParentAppState.NeedsProfile(userId)
                    } else {
                        ParentAppState.Ready(profile)
                    }
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ParentAppState.Loading,
        )
}
