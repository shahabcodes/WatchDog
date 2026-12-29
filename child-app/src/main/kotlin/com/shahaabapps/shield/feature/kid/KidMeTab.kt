package com.shahaabapps.shield.feature.kid

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.ChildAccount
import com.shahaabapps.core.ui.components.ChildFigure
import com.shahaabapps.core.ui.components.LocalChildCharacters
import com.shahaabapps.core.ui.components.LocalChildPhotos
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.R
import com.shahaabapps.shield.feature.status.rememberSetupStepsLeft
import com.shahaabapps.shield.ui.isAppDark

// Kid tabs follow Shield's Appearance setting (light or dark), see KidColors.
private val NAVY: Color @Composable get() = kidColors.ink
private val MUTED: Color @Composable get() = kidColors.muted

@Composable
internal fun KidMe(child: ChildAccount, onSettings: () -> Unit, onRules: () -> Unit, onSetup: () -> Unit) {
    val setup = rememberSetupStatus()
    val stepsLeft = rememberSetupStepsLeft()
    // Either check finding a step off is enough to warn.
    val unfinished = !setup.complete || (stepsLeft ?: 0) > 0
    val context = LocalContext.current
    var character by remember { mutableStateOf(KidPicture.character(context, child.childId)) }
    var choosingPicture by remember { mutableStateOf(false) }
    val photo by hiltViewModel<KidPhotoViewModel>().photo.collectAsStateWithLifecycle()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .kidWash()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 16.dp + LocalKidMenuInset.current),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        KidPageTitle(str(R.string.k_me))
        MeCard(
            name = child.profile.name.ifBlank { str(R.string.k_me) },
            look = KidLook(child.childId, character, photo),
            onPicture = { choosingPicture = true },
        )
        SupervisedByCard(linkedParentIds = child.linkedParents)
        Text(
            str(R.string.kz_they_look_after),
            color = MUTED,
            fontSize = 15.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        KidCard(padding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 16.dp), spacing = 8.dp) {
            KidLabel(str(R.string.kz_what_they_can_see))
            Column {
                SeeLine(OkIcons.Map, str(R.string.k_where_this_phone_is))
                SeeLine(OkIcons.Clock, str(R.string.kz_which_apps_how_long))
                SeeLine(OkIcons.Screen, str(R.string.kz_your_screen_when_they_ask))
                SeeLine(OkIcons.Eye, str(R.string.k_apps_with_screenshots))
                SeeLine(OkIcons.Battery, str(R.string.kz_your_battery))
            }
            HorizontalDivider(color = kidColors.line)
            Column {
                SeeLine(OkIcons.Chat, str(R.string.kz_not_your_messages), seen = false)
                SeeLine(OkIcons.Picture, str(R.string.kz_not_your_photos), seen = false)
            }
            Text(str(R.string.kz_screenshot_shows), color = MUTED, fontSize = 15.sp, lineHeight = 20.sp)
        }
        // Setup, the rules and Settings. Unfinished setup shows in the warning colour.
        val setupLine = when {
            stepsLeft == null -> null
            stepsLeft == 1 -> str(R.string.kp_setup_step_left)
            stepsLeft > 1 -> str(R.string.kp_setup_steps_left, stepsLeft.toString())
            // A check found something off: don't say everything is on.
            unfinished -> null
            else -> str(R.string.kq_all_on)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
            val half = Modifier.weight(1f)
            if (unfinished) {
                KidLeaf(OkIcons.Alert, KidHues.Coral, str(R.string.kp_setup), setupLine, onSetup, half)
            } else {
                KidLeaf(OkIcons.Shield, KidHues.Green, str(R.string.kp_setup), setupLine, onSetup, half)
            }
            KidLeaf(OkIcons.Rules, KidHues.Blue, str(R.string.k_all_my_rules), str(R.string.kz_set_for_this_phone), onRules, half)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
            val half = Modifier.weight(1f)
            KidLeaf(OkIcons.Settings, KidHues.Neutral, str(R.string.k_settings), str(R.string.kz_look_secure_code), onSettings, half)
            Box(half)
        }
    }
    if (choosingPicture) {
        KidPictureSheet(
            childId = child.childId,
            current = character,
            hasPhoto = photo != null,
            onPick = { KidPicture.pick(context, child.childId, it); character = it },
            onDismiss = { choosingPicture = false },
        )
    }
}

/** The child on their own colour: tapping it changes the picture. */
@Composable
private fun MeCard(name: String, look: KidLook, onPicture: () -> Unit) {
    val dark = isAppDark
    Box(
        modifier = Modifier
            .padding(top = 26.dp)
            .fillMaxWidth()
            .height(138.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(kidColorOf(look.childId).brush(dark))
            .clickable(role = Role.Button, onClickLabel = str(R.string.k_change_my_picture), onClick = onPicture),
    ) {
        CompositionLocalProvider(
            LocalChildPhotos provides (look.photo?.let { mapOf(look.childId to it) } ?: emptyMap()),
            LocalChildCharacters provides mapOf(look.childId to look.character),
        ) {
            ChildFigure(
                childKey = look.childId,
                width = 118.dp,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = if (look.photo != null) 44.dp else 32.dp),
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 6.dp, end = 6.dp, bottom = 12.dp),
        ) {
            Text(
                name,
                color = if (dark) Color.White else CARD_INK,
                fontSize = 17.5.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Text(
                str(R.string.k_my_picture),
                color = if (dark) CARD_SUB_DARK else CARD_SUB,
                fontSize = 14.5.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

/** One thing a parent can see, or (greyed) cannot. */
@Composable
private fun SeeLine(icon: ImageVector, text: String, seen: Boolean = true) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(13.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 42.dp),
    ) {
        Icon(icon, contentDescription = null, tint = if (seen) kidColors.accent else MUTED, modifier = Modifier.size(22.dp))
        Text(text, color = if (seen) NAVY else MUTED, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold)
    }
}

private val CARD_INK = Color(0xFF14213D)
private val CARD_SUB = Color(0xFF33415F)
private val CARD_SUB_DARK = Color(0xFFD6E1F6)
