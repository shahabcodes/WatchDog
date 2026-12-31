package com.shahaabapps.watchdog.feature.kids

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.firebase.rules.AppRulesRepository
import com.shahaabapps.core.firebase.usage.ChildDay
import com.shahaabapps.core.firebase.usage.UsageRepository
import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.model.DeviceKind
import com.shahaabapps.core.ui.components.softShadow
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.icons.Tablet
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.home.duration
import com.shahaabapps.watchdog.feature.home.timeLeft
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * One device in the switch: what it is called ("Phone", "Tablet", or its own name, "Pixel 7a"), the time left on
 * it today ("1h 45m left"), "" until known, and what it is, null when the device has not said.
 */
data class DeviceChoice(val id: String, val label: String, val line: String, val kind: DeviceKind? = null)

/**
 * The switch's devices for [phones], in their order. A child with one phone and one tablet sees "Phone" and
 * "Tablet"; when a device has not said what it is, or two are the same kind, each goes by its own name so
 * they can be told apart. [lines] is the time left by device id.
 */
internal fun deviceChoices(phones: List<ChildAccount>, lines: Map<String, String>): List<DeviceChoice> {
    val kinds = phones.map(::kindOf)
    val kindNamesAll = kinds.none { it == null } && kinds.distinct().size == kinds.size
    return phones.mapIndexed { i, phone ->
        val kind = kinds[i]
        val label = if (kindNamesAll && kind != null) deviceKindName(kind) else phoneLabel(phone, phones)
        DeviceChoice(phone.childId, label, lines[phone.childId].orEmpty(), kind)
    }
}

/** "Phone" or "Tablet". */
internal fun deviceKindName(kind: DeviceKind): String = when (kind) {
    DeviceKind.PHONE -> str(R.string.pd2_phone)
    DeviceKind.TABLET -> str(R.string.pd2_tablet)
}

/** The devices of the child a page is about, the one it shows, and how to show another. */
class DeviceSwitchState(val devices: List<DeviceChoice>, val selectedId: String, val onSelect: (String) -> Unit)

/** Set by the shell while the page's child has more than one device; null otherwise. */
val LocalDeviceSwitch = staticCompositionLocalOf<DeviceSwitchState?> { null }

/** What the switch says under a device's name. Null [left] has not loaded; a device with no limits says so. */
internal fun deviceLine(hasLimits: Boolean?, left: Int?): String = when {
    hasLimits == null || left == null -> ""
    !hasLimits -> str(R.string.p_no_limits)
    left > 0 -> str(R.string.pb_x_left, duration(left))
    else -> str(R.string.p_no_time_left)
}

/**
 * The device switch at the top of a child's page, Apps and the Map: each device
 * by its own name, with the time left on it. Place, battery, time used and time
 * left on the page belong to the chosen one. Not drawn for a child with one
 * device. With three or more it scrolls sideways.
 */
@Composable
fun DeviceSwitch(modifier: Modifier = Modifier) {
    val state = LocalDeviceSwitch.current ?: return
    if (state.devices.size < 2) return
    val scrolls = state.devices.size > 2
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(AppTheme.colors.soft)
            .then(if (scrolls) Modifier.horizontalScroll(rememberScrollState()) else Modifier)
            .padding(5.dp)
            .selectableGroup()
            .semantics { contentDescription = str(R.string.p_which_device_2) },
    ) {
        state.devices.forEach { device ->
            val selected = device.id == state.selectedId
            val shape = RoundedCornerShape(19.dp)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = (if (scrolls) Modifier.widthIn(min = 150.dp) else Modifier.weight(1f))
                    .heightIn(min = 58.dp)
                    .then(if (selected) Modifier.softShadow(4.dp, shape) else Modifier)
                    .clip(shape)
                    .background(if (selected) AppTheme.colors.card else AppTheme.colors.soft)
                    .selectable(selected = selected, role = Role.Tab) { if (!selected) state.onSelect(device.id) }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
            ) {
                Icon(
                    if (device.kind == DeviceKind.TABLET) OkIcons.Tablet else OkIcons.Phone,
                    contentDescription = null,
                    tint = if (selected) MaterialTheme.colorScheme.onSurface else AppTheme.colors.secondaryLabel,
                    modifier = Modifier.size(26.dp),
                )
                Column(Modifier.padding(start = 10.dp)) {
                    // One line, as drawn: a long model name is cut short, it does not make the pill taller.
                    Text(
                        // The mark beside it and the narrow pill leave no need, or room, for the "Galaxy".
                        device.label.removePrefix("Galaxy "),
                        style = OkType.label.copy(fontSize = 16.5.sp),
                        color = if (selected) MaterialTheme.colorScheme.onSurface else AppTheme.colors.secondaryLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (device.line.isNotEmpty()) {
                        val line = OkType.small.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Normal)
                        Text(
                            device.line,
                            style = line,
                            color = AppTheme.colors.secondaryLabel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/** The time left today on each device of the child whose pages are open, for the switch. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DeviceTimesViewModel @Inject constructor(
    private val usageRepository: UsageRepository,
    private val appRulesRepository: AppRulesRepository,
    private val childDay: ChildDay,
) : ViewModel() {
    private val ids = MutableStateFlow<List<String>>(emptyList())

    /** The devices to follow; fewer than two follows nothing. */
    fun show(phoneIds: List<String>) {
        ids.value = if (phoneIds.size > 1) phoneIds else emptyList()
    }

    /** By device id: "1h 45m left", "No limits"; a device missing from the map has not loaded. */
    val lines: StateFlow<Map<String, String>> = ids
        .flatMapLatest { phones ->
            if (phones.isEmpty()) flowOf(emptyMap())
            else combine(phones.map { id -> lineOf(id).map { id to it } }) { it.toMap() }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MS), emptyMap())

    private fun lineOf(id: String) = childDay.today(id)
        .flatMapLatest { day -> usageRepository.observeUsage(id, day.toString()) }
        .combine(appRulesRepository.observeAppRules(id)) { usage, rules -> timeLeft(rules, usage) }
        .map { deviceLine(it.any, it.left) }
        .onStart { emit("") }

    private companion object {
        const val STOP_AFTER_MS = 5_000L
    }
}
