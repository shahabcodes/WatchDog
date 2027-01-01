package com.shahaabapps.watchdog.ui.shell

import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.model.DeviceKind
import com.shahaabapps.core.ui.components.ChildFigure
import com.shahaabapps.core.ui.components.CupertinoPrimaryButton
import com.shahaabapps.core.ui.components.RisingPage
import com.shahaabapps.core.ui.components.rise
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Shapes
import com.shahaabapps.core.ui.theme.childColorOf
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.auth.skyBrush
import com.shahaabapps.watchdog.feature.kids.StageTile
import com.shahaabapps.watchdog.feature.kids.deviceUnderline
import com.shahaabapps.watchdog.feature.kids.fullRows
import com.shahaabapps.watchdog.ui.Anim
import com.shahaabapps.watchdog.ui.LottieAnim

/**
 * "Leo is connected": shown right after a child is paired, the first and every later one. The
 * child stands on their own colour; the sheet says what comes next.
 * [childKey] picks the colour and the picture; without it the first child's are used.
 * The design has two buttons here, so the tour is not offered (it stays on Home's "?").
 */
@Composable
internal fun ConnectedChildScreen(
    childName: String?,
    onRules: () -> Unit,
    onContinue: () -> Unit,
    childKey: String? = null,
    /** What their device is: on a computer there is nothing to set up. */
    kind: DeviceKind? = null,
) {
    val name = childName?.ifBlank { null }
    ChildArrivedPage(
        childKey = childKey,
        title = name?.let { str(R.string.pc_x_is_connected, it) } ?: str(R.string.pc_your_child_is_connected),
        body = when {
            kind == DeviceKind.COMPUTER -> str(R.string.pw_the_computer_is_ready)
            name != null -> str(R.string.px_finish_the_setup_on_xs_phone, name)
            else -> str(R.string.px_finish_the_setup_on_their_phone)
        },
        primary = str(R.string.pq_set_the_first_rules),
        onPrimary = onRules,
        secondary = str(R.string.pq_later_go_home),
        onSecondary = onContinue,
    )
}

/**
 * "Leo has two devices now": shown after a newly paired device was joined to a child already here.
 * [devices] are the names of the child's devices, two to a row.
 */
@Composable
internal fun JoinedDeviceScreen(
    childName: String,
    childKey: String?,
    devices: List<String>,
    onHome: () -> Unit,
    onOpenPage: () -> Unit,
    /** What each of [devices] said it is, in the same order; one not given is drawn as a phone. */
    kinds: List<DeviceKind?> = emptyList(),
) {
    val two = devices.size <= 2
    ChildArrivedPage(
        childKey = childKey,
        title = if (two) {
            str(R.string.pu_x_has_two_devices_now, childName)
        } else {
            str(R.string.pu_x_has_x_devices_now, childName, devices.size.toString())
        },
        body = str(if (two) R.string.pu_the_same_rules_work_on_both else R.string.pu_the_same_rules_work_on_every_device),
        primary = str(R.string.pu_go_home),
        onPrimary = onHome,
        secondary = str(R.string.p_open_x_s_page, childName),
        onSecondary = onOpenPage,
    ) {
        if (devices.isNotEmpty()) DeviceTiles(devices, kinds)
    }
}

/** The child's devices on pale tiles, side by side under the words. */
@Composable
private fun DeviceTiles(devices: List<String>, kinds: List<DeviceKind?>) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        fullRows(devices.withIndex().toList(), TILES_PER_ROW).forEach { row ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { (index, name) ->
                    val kind = kinds.getOrNull(index)
                    StageTile(
                        name,
                        deviceUnderline(name, kind, unknown = ""),
                        kind,
                        Modifier.weight(1f).fillMaxHeight(),
                        ground = AppTheme.colors.soft,
                    )
                }
            }
        }
    }
}

/**
 * A child on their own colour over a white sheet: [title], [body], whatever [extra] adds, then the
 * main button and a quiet second one. The sheet's lines rise in, one after the other.
 */
@Composable
private fun ChildArrivedPage(
    childKey: String?,
    title: String,
    body: String,
    primary: String,
    onPrimary: () -> Unit,
    secondary: String,
    onSecondary: () -> Unit,
    extra: @Composable () -> Unit = {},
) {
    val key = childKey.orEmpty()
    val cover = COVERS[childColorOf(key).ordinal % COVERS.size]
    val sky = remember(cover) { skyBrush(cover, listOf(0f, COVER_MID_STOP, 1f)) }
    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds().background(sky)) {
        // The child is as wide as the height left over allows: between 176 and 300 dp.
        val figure = (maxHeight - 540.dp).coerceIn(176.dp, 300.dp)
        Column(Modifier.fillMaxSize()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .drawBehind {
                        val middle = size.width / 2f
                        drawCircle(Color.White.copy(alpha = 0.15f), 230.dp.toPx(), Offset(middle - 5.dp.toPx(), 290.dp.toPx()))
                        drawCircle(Color.White.copy(alpha = 0.17f), 150.dp.toPx(), Offset(middle, 280.dp.toPx()))
                    }
                    .statusBarsPadding(),
            ) {
                // Their feet go 30 dp under the sheet's top edge.
                ChildFigure(key, width = figure, modifier = Modifier.align(Alignment.BottomCenter).offset(y = 30.dp), fade = false)
                // A one-time tick and confetti burst over them: once, not again when the phone is turned.
                var celebrating by rememberSaveable { mutableStateOf(true) }
                androidx.compose.animation.AnimatedVisibility(
                    visible = celebrating,
                    exit = fadeOut(),
                ) {
                    LottieAnim(
                        anim = Anim.CONFETTI_CHECK,
                        loop = false,
                        onFinished = { celebrating = false },
                        modifier = Modifier.size(220.dp),
                    )
                }
            }
            RisingPage(title) { ArrivedSheet(title, body, primary, onPrimary, secondary, onSecondary, extra) }
        }
    }
}

@Composable
private fun ArrivedSheet(
    title: String,
    body: String,
    primary: String,
    onPrimary: () -> Unit,
    secondary: String,
    onSecondary: () -> Unit,
    extra: @Composable () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp))
            .background(AppTheme.colors.card)
            .navigationBarsPadding()
            .padding(start = 22.dp, end = 22.dp, top = 30.dp, bottom = 34.dp),
    ) {
        Text(
            title,
            style = OkType.pageTitle.copy(fontSize = 31.sp, lineHeight = 35.sp),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.rise().semantics { heading() },
        )
        Text(body, style = OkType.body, color = AppTheme.colors.secondaryLabel, textAlign = TextAlign.Center, modifier = Modifier.rise())
        extra()
        CupertinoPrimaryButton(primary, onClick = onPrimary, modifier = Modifier.rise())
        Text(
            secondary,
            style = OkType.button.copy(fontSize = 17.sp),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .rise()
                .fillMaxWidth()
                .heightIn(min = 46.dp)
                .clip(Shapes.mainButton)
                .clickable(role = Role.Button, onClick = onSecondary)
                .padding(vertical = 12.dp),
        )
    }
}

/** The deep covers behind a child, one for each child colour, in the same order. */
private val COVERS = listOf(
    listOf(Color(0xFF1F5FE6), Color(0xFF3B82F6), Color(0xFF7CC6FF)),
    listOf(Color(0xFFCF4534), Color(0xFFEE6D58), Color(0xFFFFA593)),
    listOf(Color(0xFF0A7560), Color(0xFF12957A), Color(0xFF5FD3B0)),
    listOf(Color(0xFF5440CF), Color(0xFF7560EC), Color(0xFFB3A4FF)),
    listOf(Color(0xFF8A5A00), Color(0xFFB97A06), Color(0xFFFFC23D)),
    listOf(Color(0xFFB72465), Color(0xFFDC3F7E), Color(0xFFF98CB6)),
)
private const val COVER_MID_STOP = 0.55f
private const val TILES_PER_ROW = 2
