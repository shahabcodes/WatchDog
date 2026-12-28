package com.shahaabapps.watchdog.feature.geofence

import androidx.lifecycle.ViewModel
import com.shahaabapps.core.firebase.device.DeviceRepository
import com.shahaabapps.core.model.ChildLocation
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import javax.inject.Inject

/** Where the other children are, so the Map shows the whole family and not one child alone. */
@HiltViewModel
class FamilyPinsViewModel @Inject constructor(private val devices: DeviceRepository) : ViewModel() {

    /** The last known location of each of [childIds] that has one. */
    fun locations(childIds: List<String>): Flow<Map<String, ChildLocation>> {
        if (childIds.isEmpty()) return flowOf(emptyMap())
        val each = childIds.map { id ->
            devices.observeLocation(id).onStart { emit(null) }.map { id to it }
        }
        return combine(each) { pairs -> pairs.mapNotNull { (id, location) -> location?.let { id to it } }.toMap() }
    }
}
