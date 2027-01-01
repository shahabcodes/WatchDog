package com.shahaabapps.watchdog.feature.websites

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.firebase.sites.SitesRepository
import com.shahaabapps.core.model.SiteAlert
import com.shahaabapps.core.model.VisitedSite
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The websites a child's computer looked up, and the flagged ones (proxy/anonymiser). */
@HiltViewModel
class WebsitesViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val sitesRepository: SitesRepository,
) : ViewModel() {

    private val childId: String = checkNotNull(savedStateHandle["childId"])

    /** The latest report, or null until it has really been read (so nothing shows as empty too soon). */
    val sites: StateFlow<List<VisitedSite>?> = sitesRepository.observeRecentSites(childId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The flagged look-ups, newest first. */
    val alerts: StateFlow<List<SiteAlert>> = sitesRepository.observeAlerts(childId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Parent clears one flagged-site alert (the site stays in the list below). */
    fun clearAlert(alertId: String) {
        viewModelScope.launch { sitesRepository.clearAlert(childId, alertId) }
    }
}
