package com.shahaabapps.shield.feature.pairing

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.model.PairingCodec
import com.shahaabapps.core.model.PairingData
import com.shahaabapps.core.ui.components.AppDialog
import com.shahaabapps.core.ui.components.AppLoader
import com.shahaabapps.core.ui.components.ChildFigure
import com.shahaabapps.core.ui.components.GrownUpFigure
import com.shahaabapps.core.ui.icons.BackArrow
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.shield.R
import com.shahaabapps.shield.ui.PageButton
import com.shahaabapps.shield.ui.PageButtonKind
import com.shahaabapps.shield.ui.StartSky
import com.shahaabapps.shield.ui.StartType
import com.shahaabapps.shield.ui.pageWash

@Composable
fun PairingScreen(
    child: ChildAccount,
    modifier: Modifier = Modifier,
    keysViewModel: PairingKeysViewModel = hiltViewModel(),
    /** Leaves "Welcome back" for "Who is this phone for?". Null: no way back is offered. */
    onBack: (() -> Unit)? = null,
) {
    val publicKey by keysViewModel.publicKeyB64.collectAsStateWithLifecycle()
    val code by keysViewModel.code.collectAsStateWithLifecycle()
    val codeError by keysViewModel.error.collectAsStateWithLifecycle()
    val restoring by keysViewModel.restoring.collectAsStateWithLifecycle()
    if (restoring) {
        // Nothing to tap: the app restarts by itself when the parent's restore is done.
        AppDialog(
            onDismiss = { },
            title = str(R.string.k_bringing_your_rules_back),
            icon = OkIcons.Refresh,
            dismissText = null,
            dismissOnOutsideTouch = false,
        ) {
            Text(
                str(R.string.k_your_parent_is_restoring_this),
                style = OkType.body,
                color = AppTheme.colors.secondaryLabel,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    val qrBitmap = remember(child.childId, code, publicKey) {
        code?.let { QrCodeGenerator.generate(PairingCodec.encode(PairingData(child.childId, it, publicKey))) }
    }

    // No name yet means "This phone was here before": the parent brings the rules back.
    if (child.profile.name.isBlank()) {
        WelcomeBack(qrBitmap, code, codeError, modifier, onBack)
    } else {
        FirstPairing(child.childId, qrBitmap, code, codeError, modifier)
    }
}

/**
 * The blue sky with the child standing on it filling the top, and a card at the
 * bottom holding the words, the code to scan with the code to type beside it,
 * and the "waiting" bar.
 */
@Composable
private fun FirstPairing(childId: String, qr: ImageBitmap?, code: String?, codeError: String?, modifier: Modifier) {
    Column(modifier.fillMaxSize().background(StartSky)) {
        // A parent and the child stand side by side on the sky, as drawn: the parent to the left of
        // the middle and a little higher, the child to the right. Only a picture.
        Box(
            contentAlignment = Alignment.BottomCenter,
            modifier = Modifier.fillMaxWidth().weight(1f).statusBarsPadding().clipToBounds(),
        ) {
            GrownUpFigure(width = 240.dp, modifier = Modifier.absoluteOffset(x = PARENT_ACROSS, y = -PARENT_UP))
            ChildFigure(childId, width = 206.dp, modifier = Modifier.absoluteOffset(x = CHILD_ACROSS, y = -CHILD_UP), fade = false)
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                .background(AppTheme.colors.groupedBackground)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 22.dp, end = 22.dp, top = 28.dp, bottom = 36.dp),
        ) {
            Text(
                str(R.string.k_let_a_parent_scan_this),
                style = OkType.headline.copy(lineHeight = 30.sp, letterSpacing = TITLE_TRACKING.em),
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                str(R.string.kc_they_open_okiddo),
                style = OkType.body.copy(fontSize = 16.5.sp, lineHeight = 23.sp),
                color = AppTheme.colors.secondaryLabel,
            )
            codeError?.let { Text(it, style = OkType.body, color = AppTheme.colors.destructive) }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                QrSquare(qr, side = 132.dp, corner = 12.dp)
                Column(verticalArrangement = Arrangement.spacedBy(CODE_GAP + 4.dp), modifier = Modifier.weight(1f)) {
                    CodeLetters(code)
                    CodeHint(TextAlign.Start)
                }
            }
            // The prototype's soft bar. It says something and does nothing, so it is not a button here.
            PageButton(str(R.string.k_waiting_for_a_parent), PageButtonKind.Soft)
        }
    }
}

/**
 * A phone that was set up before: a plain page under a bar, with the picture, the
 * title, the words and the code for the parent's "Bring rules back" in its card.
 */
@Composable
private fun WelcomeBack(qr: ImageBitmap?, code: String?, codeError: String?, modifier: Modifier, onBack: (() -> Unit)?) {
    val wash = AppTheme.colors.wash
    // The phone's own Back does the same as the arrow.
    BackHandler(enabled = onBack != null) { onBack?.invoke() }
    Column(modifier.fillMaxSize().background(AppTheme.colors.groupedBackground)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxWidth().background(wash).statusBarsPadding().height(56.dp),
        ) {
            Text(
                str(R.string.ky_welcome_back),
                style = OkType.childName.copy(fontSize = 19.sp, lineHeight = 23.sp, letterSpacing = TITLE_TRACKING.em),
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() },
            )
            if (onBack != null) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 10.dp)
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onBack),
                ) {
                    Icon(
                        OkIcons.BackArrow,
                        contentDescription = str(com.shahaabapps.core.ui.R.string.ui_back),
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                // The bar's colour fades into the page under it.
                .pageWash(AppTheme.colors.groupedBackground, wash, WASH_FADE)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 48.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(88.dp).clip(RoundedCornerShape(30.dp)).background(AppTheme.colors.selected),
            ) {
                Icon(OkIcons.Refresh, contentDescription = null, tint = AppTheme.colors.primary, modifier = Modifier.size(42.dp))
            }
            Text(
                str(R.string.ky_your_parent_is_bringing_your_rules_back),
                style = StartType.title,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Text(
                str(R.string.ky_they_scan_this_bring_rules_back),
                style = OkType.body,
                color = AppTheme.colors.secondaryLabel,
                textAlign = TextAlign.Center,
            )
            codeError?.let { Text(it, style = OkType.body, color = AppTheme.colors.destructive, textAlign = TextAlign.Center) }
            Box(Modifier.clip(RoundedCornerShape(34.dp)).background(AppTheme.colors.card).padding(22.dp)) {
                QrSquare(qr, side = 182.dp, corner = 19.dp)
            }
            // Not in the prototype's picture, kept: a parent without a camera types this.
            // One row of eight at the prototype's cell size, under the code to scan.
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(CODE_GAP + 4.dp),
                modifier = Modifier.widthIn(max = ONE_ROW),
            ) {
                CodeLetters(code)
                CodeHint(TextAlign.Center)
            }
        }
    }
}

/** The code to scan on its white square (the quiet zone is part of the picture). Dark on white on any theme, so it scans. */
@Composable
private fun QrSquare(qr: ImageBitmap?, side: Dp, corner: Dp) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(side).clip(RoundedCornerShape(corner)).background(Color.White),
    ) {
        if (qr != null) {
            Image(
                bitmap = qr,
                contentDescription = str(R.string.k_pairing_qr_code),
                // The picture is much larger than the square: smooth it down instead of dropping pixels.
                filterQuality = FilterQuality.Medium,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            AppLoader(size = 28.dp, color = QR_INK, strokeWidth = 3.dp)
        }
    }
}

/**
 * The code to type, laid out as the prototype's: one letter per cell, 3 dp between
 * cells, always left to right. The prototype's six fit one row; this code has
 * eight, so it is one row where eight cells of the prototype's width fit and two
 * rows of four where they do not. Every letter is real text; together they are
 * read out, and found by a test, as the one code.
 */
@Composable
private fun CodeLetters(code: String?) {
    if (code == null) {
        Text("\u2026", style = CODE_STYLE, color = MaterialTheme.colorScheme.onBackground)
        return
    }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = code }) {
            val rows = if (maxWidth >= CODE_CELL * code.length + CODE_GAP * (code.length - 1)) {
                listOf(code)
            } else {
                code.chunked(HALF_CODE)
            }
            Column(verticalArrangement = Arrangement.spacedBy(CODE_GAP), modifier = Modifier.fillMaxWidth()) {
                rows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(CODE_GAP), modifier = Modifier.fillMaxWidth()) {
                        row.forEach { letter ->
                            Text(
                                letter.toString(),
                                style = CODE_STYLE,
                                color = MaterialTheme.colorScheme.onBackground,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CodeHint(align: TextAlign) {
    Text(
        str(R.string.ky_or_enter_this_code),
        style = OkType.small.copy(fontWeight = FontWeight.Normal, lineHeight = 19.sp),
        color = AppTheme.colors.secondaryLabel,
        textAlign = align,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** `.pc b`: 27 px bold in the display face. */
private val CODE_STYLE = OkType.headline.copy(fontWeight = FontWeight.Bold, lineHeight = 31.sp)
private val QR_INK = Color(0xFF14213D)
private val WASH_FADE = 160.dp
private const val HALF_CODE = 4
private const val TITLE_TRACKING = -0.028

/** Where the two figures stand on the first page's sky: from the middle, and up from the card's top edge. */
private val PARENT_ACROSS = (-76).dp
private val PARENT_UP = 34.dp
private val CHILD_ACROSS = 79.dp
private val CHILD_UP = 14.dp

/** Between the code's cells, across and down. */
private val CODE_GAP = 3.dp

/** One cell of the prototype's code: six share 196 dp, less the gaps between them. */
private val CODE_CELL = 30.dp

/** Eight cells and their gaps: the code as one row. */
private val ONE_ROW = 261.dp
