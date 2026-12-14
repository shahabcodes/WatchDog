package com.shahaabapps.watchdog.feature.overview

import com.shahaabapps.core.model.ChildLocation
import java.util.concurrent.ConcurrentHashMap

/**
 * What each child's Dashboard last showed, for as long as the app runs. A
 * Dashboard built again (the tabs rebuilt, the child switched back) starts from
 * this and updates live, instead of "Finding …" until every listener answers.
 * Memory only, cleared on sign-out.
 */
internal object DashboardMemory {
    private val states = ConcurrentHashMap<String, OverviewUiState>()
    private val locations = ConcurrentHashMap<String, ChildLocation>()

    fun state(childId: String): OverviewUiState? = states[childId]
    fun location(childId: String): ChildLocation? = locations[childId]

    fun remember(childId: String, state: OverviewUiState) {
        if (!state.loading) states[childId] = state
    }

    fun remember(childId: String, location: ChildLocation?) {
        if (location != null) locations[childId] = location
    }

    fun clear() {
        states.clear()
        locations.clear()
    }
}
