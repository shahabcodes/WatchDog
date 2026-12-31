package com.shahaabapps.watchdog.feature.home

import android.os.Bundle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.DEFAULT_ARGS_KEY
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.shahaabapps.watchdog.feature.screenshot.ScreenshotViewModel
import com.shahaabapps.watchdog.feature.screenshot.SeeScreenWatch

/**
 * "See screen" asked from Home or from "Find anything". The page stays as it is while the
 * device is asked, and the picture opens over it when it arrives.
 */
@Stable
internal class SeeScreenAsk {
    /** The device asked last; null before the first ask. */
    var phoneId by mutableStateOf<String?>(null)
        private set

    /** Counts up with every ask. */
    var count by mutableIntStateOf(0)
        private set
    private var sent = 0

    fun ask(phoneId: String) {
        this.phoneId = phoneId
        count++
    }

    /** True once for each ask: the device is asked one time, however often the page is drawn again. */
    fun take(): Boolean = (sent != count).also { sent = count }
}

/**
 * Asks the device of [ask] for its screen, says how that is going at the foot of the page and
 * opens the picture by itself when it arrives: what the device's own page does, done here.
 */
@Composable
internal fun SeeScreenHost(ask: SeeScreenAsk) {
    val phone = ask.phoneId ?: return
    key(phone) { SeeScreenOf(ask, phone) }
}

@Composable
private fun SeeScreenOf(ask: SeeScreenAsk, phoneId: String) {
    val store = LocalViewModelStoreOwner.current ?: return
    val defaults = store as? HasDefaultViewModelProviderFactory ?: return
    val owner = remember(store) { DeviceOwner(store, defaults, phoneId) }
    val viewModel: ScreenshotViewModel = hiltViewModel(owner, key = SEE_KEY + phoneId)
    LaunchedEffect(ask.count) { if (ask.take()) viewModel.request() }
    SeeScreenWatch(viewModel)
}

/**
 * The page's own store of view models, handing out one device's id as "childId": the screenshot
 * view model is made for a page of one device, and Home has every device at once.
 */
private class DeviceOwner(
    private val store: ViewModelStoreOwner,
    private val defaults: HasDefaultViewModelProviderFactory,
    phoneId: String,
) : ViewModelStoreOwner, HasDefaultViewModelProviderFactory {
    private val device = Bundle().apply { putString(CHILD_ARG, phoneId) }

    override val viewModelStore: ViewModelStore get() = store.viewModelStore

    override val defaultViewModelProviderFactory: ViewModelProvider.Factory get() = defaults.defaultViewModelProviderFactory

    override val defaultViewModelCreationExtras: CreationExtras
        get() = MutableCreationExtras(defaults.defaultViewModelCreationExtras).apply { set(DEFAULT_ARGS_KEY, device) }
}

private const val CHILD_ARG = "childId"
private const val SEE_KEY = "see:"
