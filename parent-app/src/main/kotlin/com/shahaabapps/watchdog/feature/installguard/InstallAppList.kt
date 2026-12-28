package com.shahaabapps.watchdog.feature.installguard

import com.shahaabapps.core.model.InstalledApp
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R

/** The sort orders offered as pills above the app list. */
internal enum class AppSort(val label: String) {
    SELECTED_FIRST(str(R.string.p_selected_first)),
    NAME_AZ(str(R.string.p_name_a_z)),
    NAME_ZA(str(R.string.p_name_z_a)),
    PACKAGE(str(R.string.p_t_package)),
}

/**
 * The app list as shown: [apps] matching [query] (name or package, any case), in
 * [sort] order. For [AppSort.SELECTED_FIRST], [orderSelected] (a snapshot, so a
 * toggle doesn't re-sort) comes first, then by name.
 */
internal fun visibleInstallApps(
    apps: List<InstalledApp>,
    query: String,
    sort: AppSort,
    orderSelected: Set<String>,
): List<InstalledApp> {
    val q = query.trim().lowercase()
    val name = { a: InstalledApp -> a.label.ifBlank { a.packageName }.lowercase() }
    val filtered = apps.filter {
        q.isEmpty() || it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
    }
    return when (sort) {
        AppSort.SELECTED_FIRST -> filtered.sortedWith(
            compareByDescending<InstalledApp> { it.packageName in orderSelected }.thenBy(name),
        )
        AppSort.NAME_AZ -> filtered.sortedBy(name)
        AppSort.NAME_ZA -> filtered.sortedByDescending(name)
        AppSort.PACKAGE -> filtered.sortedBy { it.packageName.lowercase() }
    }
}

/** Picked packages that aren't in the child's app list (added by typing the name). */
internal fun typedOnlyPackages(packages: List<String>, apps: List<InstalledApp>): List<String> =
    packages.filter { pkg -> apps.none { it.packageName == pkg } }
