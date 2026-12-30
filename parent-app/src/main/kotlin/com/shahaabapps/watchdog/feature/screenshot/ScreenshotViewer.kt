package com.shahaabapps.watchdog.feature.screenshot

import android.view.Gravity
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.core.view.WindowCompat
import com.shahaabapps.core.ui.components.ConfirmDialog
import com.shahaabapps.core.ui.components.rememberReducedMotion
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.OkWeight
import com.shahaabapps.watchdog.R
import kotlinx.coroutines.launch

/** The viewer's night-blue page, the same in light and dark. */
private val ViewerNight = Color(0xFF0E1730)

/**
 * One screenshot, full screen (prototype "One screenshot"): what and when at the
 * top, the picture with rounded corners, "1 of 4" between two arrows, then Save,
 * Share and Delete. Swipe to the next one, pinch to zoom, drag down to close; a
 * tap on the picture hides the bars.
 */
@Composable
internal fun ScreenshotViewer(
    shots: List<LocalShot>,
    startIndex: Int,
    onClose: () -> Unit,
    onDelete: (LocalShot) -> Unit,
    /** The page's title for a shot (e.g. which app, and when); else just when. */
    caption: ((LocalShot) -> String)? = null,
) {
    if (shots.isEmpty()) {
        LaunchedEffect(Unit) { onClose() }
        return
    }
    val context = LocalContext.current
    // Deleting one screenshot asks first, with the same dialog as deleting several
    // (it used to delete at once, a tap away from Share and Save).
    var confirmDelete by remember { mutableStateOf<LocalShot?>(null) }
    confirmDelete?.let { shot ->
        ConfirmDialog(
            title = str(R.string.p_delete_this_screenshot),
            message = str(R.string.p_its_removed_from_this_phone_and),
            confirmText = str(R.string.p_delete),
            destructive = true,
            onConfirm = {
                confirmDelete = null
                onDelete(shot)
            },
            onDismiss = { confirmDelete = null },
        )
    }
    val pagerState = rememberPagerState(
        initialPage = startIndex.coerceIn(0, shots.lastIndex),
        pageCount = { shots.size },
    )
    val scope = rememberCoroutineScope()
    // The picture the viewer opens on prints in, once; the ones swiped to are simply there.
    val firstPage = remember { pagerState.currentPage }
    val printed = rememberPrintIn()
    // A tap on the picture hides the bars, like a photo gallery.
    var barsVisible by remember { mutableStateOf(true) }
    // 0 = normal, 1 = at the dismiss threshold; fades the page as you drag down.
    var dismissProgress by remember { mutableFloatStateOf(0f) }

    // The child's screen can be private: keep it out of screenshots and Recents.
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            // Edge to edge, so the page is as tall as its window and Save, Share and Delete stay on it.
            decorFitsSystemWindows = false,
            securePolicy = SecureFlagPolicy.SecureOn,
        ),
    ) {
        ViewerWindow()
        val page = pagerState.currentPage.coerceIn(0, shots.lastIndex)
        val current = shots[page]
        Column(modifier = Modifier.fillMaxSize().background(ViewerNight.copy(alpha = 1f - dismissProgress * 0.75f))) {
            ViewerBars(barsVisible, dismissProgress) {
                ViewerHeader(title = caption?.invoke(current) ?: shotCaption(current.capturedAtMillis), onBack = onClose)
            }
            HorizontalPager(state = pagerState, modifier = Modifier.weight(1f).fillMaxWidth()) { index ->
                Box(if (index == firstPage) Modifier.printIn { printed.value } else Modifier) {
                    ZoomableImage(
                        shot = shots[index],
                        onTap = { barsVisible = !barsVisible },
                        onDismissProgress = { dismissProgress = it },
                        onDismiss = onClose,
                    )
                }
            }
            ViewerBars(barsVisible, dismissProgress) {
                PageStepper(page = page, count = shots.size) { to -> scope.launch { pagerState.animateScrollToPage(to) } }
                Row(modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 22.dp, end = 22.dp, bottom = 16.dp)) {
                    ViewerAction(Icons.Outlined.SaveAlt, str(R.string.p_save), str(R.string.p_save_to_gallery)) {
                        saveToGallery(context, current)
                    }
                    ViewerAction(Icons.Outlined.Share, str(R.string.p_share)) { shareLocalShot(context, current) }
                    ViewerAction(Icons.Outlined.Delete, str(R.string.p_delete)) { confirmDelete = current }
                }
            }
        }
    }
}

/** How far the first picture has printed in: 0 as the viewer opens, 1 once it is all there. Always 1 with animations off. */
@Composable
private fun rememberPrintIn(): Animatable<Float, AnimationVector1D> {
    val still = rememberReducedMotion()
    val printed = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) { printed.animateTo(1f, tween(PRINT_MS, easing = PrintEasing)) }
    return printed
}

/**
 * A picture coming out of a printer: it shows from its top edge down while it slides up into
 * place, washed out at first and then in its own colours. [printed] runs from 0 to 1.
 */
private fun Modifier.printIn(printed: () -> Float): Modifier = this
    // Its own layer while it prints, so the wash lies on the picture alone and not on the night around it.
    .graphicsLayer { compositingStrategy = if (printed() < 1f) CompositingStrategy.Offscreen else CompositingStrategy.Auto }
    .drawWithContent {
        val done = printed().coerceIn(0f, 1f)
        if (done >= 1f) {
            drawContent()
            return@drawWithContent
        }
        translate(top = (1f - done) * PRINT_RISE.toPx()) {
            clipRect(bottom = size.height * done) {
                this@drawWithContent.drawContent()
                drawRect(Color.White.copy(alpha = (1f - done) * PRINT_WASH), blendMode = BlendMode.SrcAtop)
            }
        }
    }

private const val PRINT_MS = 1000
private val PrintEasing = CubicBezierEasing(0.2f, 0.8f, 0.3f, 1f)

/** The picture starts this far below its place. */
private val PRINT_RISE = 70.dp

/** How much white lies on the picture as it starts to print. */
private const val PRINT_WASH = 0.7f

/**
 * The viewer's window: the whole screen, the strip beside the camera included. A dialog is otherwise
 * kept out of the status bar while its page is measured for the whole screen, which pushed Save,
 * Share and Delete off the bottom.
 */
@Composable
private fun ViewerWindow() {
    val view = LocalView.current
    SideEffect {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
        window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN)
        window.setGravity(Gravity.TOP)
        val bars = WindowCompat.getInsetsController(window, view)
        bars.isAppearanceLightStatusBars = false
        bars.isAppearanceLightNavigationBars = false
    }
}

/** The bars above and under the picture: gone after a tap, and fading while it is dragged away. */
@Composable
private fun ColumnScope.ViewerBars(visible: Boolean, dismissProgress: Float, content: @Composable ColumnScope.() -> Unit) {
    AnimatedVisibility(visible = visible) {
        Column(modifier = Modifier.graphicsLayer { alpha = 1f - dismissProgress }, content = content)
    }
}

/** Back at the start and the shot's name in the middle, in white on the night page. */
@Composable
private fun ViewerHeader(title: String, onBack: () -> Unit) {
    Box(modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 4.dp).heightIn(min = 52.dp)) {
        Text(
            title,
            style = OkType.label.copy(fontSize = 18.sp, lineHeight = 22.sp),
            fontWeight = OkWeight.Title,
            color = Color.White,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = 56.dp).semantics { heading() },
        )
        RoundIcon(OkIcons.Back, str(R.string.p_back), enabled = true, onClick = onBack, modifier = Modifier.align(Alignment.CenterStart))
    }
}

/** "1 of 4" between an arrow to the one before and an arrow to the one after. */
@Composable
private fun PageStepper(page: Int, count: Int, onGo: (Int) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
    ) {
        RoundIcon(OkIcons.Back, str(R.string.pv_previous_screenshot), enabled = page > 0, onClick = { onGo(page - 1) })
        Text(str(R.string.pv_x_of_x, page + 1, count), style = OkType.label, color = Color.White)
        RoundIcon(OkIcons.Next, str(R.string.pv_next_screenshot), enabled = page < count - 1, onClick = { onGo(page + 1) })
    }
}

/** A white icon on the night page, 48 dp to touch; faint when there is nowhere to go. */
@Composable
private fun RoundIcon(
    icon: ImageVector,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(48.dp).clip(CircleShape).clickable(enabled = enabled, role = Role.Button, onClick = onClick),
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = Color.White.copy(alpha = if (enabled) 1f else 0.3f),
            modifier = Modifier.size(24.dp),
        )
    }
}

/** One of the three things to do with the shot: its icon with its name under it. */
@Composable
private fun RowScope.ViewerAction(icon: ImageVector, label: String, clickLabel: String? = null, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically),
        modifier = Modifier
            .weight(1f)
            .heightIn(min = 58.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClickLabel = clickLabel, role = Role.Button, onClick = onClick),
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
        Text(label, style = OkType.small, fontWeight = OkWeight.Label, color = Color.White, maxLines = 1)
    }
}
