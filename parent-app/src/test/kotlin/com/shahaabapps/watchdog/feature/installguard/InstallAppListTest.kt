package com.shahaabapps.watchdog.feature.installguard

import com.shahaabapps.core.model.InstalledApp
import org.junit.Assert.assertEquals
import org.junit.Test

class InstallAppListTest {
    private val chrome = InstalledApp(packageName = "com.android.chrome", label = "Chrome")
    private val zoom = InstalledApp(packageName = "us.zoom.videomeetings", label = "zoom")
    private val bare = InstalledApp(packageName = "com.example.bare", label = "")
    private val apps = listOf(zoom, chrome, bare)

    private fun pkgs(list: List<InstalledApp>) = list.map { it.packageName }

    @Test fun searchMatchesNameOrPackageAnyCase() {
        assertEquals(listOf("com.android.chrome"), pkgs(visibleInstallApps(apps, " CHROME ", AppSort.NAME_AZ, emptySet())))
        assertEquals(listOf("us.zoom.videomeetings"), pkgs(visibleInstallApps(apps, "videomeet", AppSort.NAME_AZ, emptySet())))
        assertEquals(3, visibleInstallApps(apps, "", AppSort.NAME_AZ, emptySet()).size)
    }

    @Test fun nameSortsUseThePackageWhenUnlabelled() {
        assertEquals(
            listOf("com.android.chrome", "com.example.bare", "us.zoom.videomeetings"),
            pkgs(visibleInstallApps(apps, "", AppSort.NAME_AZ, emptySet())),
        )
        assertEquals(
            listOf("us.zoom.videomeetings", "com.example.bare", "com.android.chrome"),
            pkgs(visibleInstallApps(apps, "", AppSort.NAME_ZA, emptySet())),
        )
    }

    @Test fun packageSort() {
        assertEquals(
            listOf("com.android.chrome", "com.example.bare", "us.zoom.videomeetings"),
            pkgs(visibleInstallApps(apps, "", AppSort.PACKAGE, emptySet())),
        )
    }

    @Test fun selectedFirstThenByName() {
        assertEquals(
            listOf("us.zoom.videomeetings", "com.android.chrome", "com.example.bare"),
            pkgs(visibleInstallApps(apps, "", AppSort.SELECTED_FIRST, setOf("us.zoom.videomeetings"))),
        )
    }

    @Test fun typedOnlyKeepsPackagesNotInTheList() {
        assertEquals(listOf("com.typed.app"), typedOnlyPackages(listOf("com.android.chrome", "com.typed.app"), apps))
        assertEquals(emptyList<String>(), typedOnlyPackages(emptyList(), apps))
    }
}
