package com.shahaabapps.shield.feature.kid

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.shield.R
import com.shahaabapps.shield.feature.status.SetupList

private val ROW_SHAPE = RoundedCornerShape(18.dp)

/** Protection setup on a page of its own. "Done" and Back only leave: nothing is marked done. */
@Composable
internal fun KidSetupPage(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.colors.groupedBackground)
            .verticalScroll(rememberScrollState()),
    ) {
        GuardianHeader(title = str(R.string.kp_setup), onBack = onBack)
        SetupList(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(start = Spacing.lg, end = Spacing.lg, top = Spacing.md, bottom = Spacing.xl),
            onDone = onBack,
        )
    }
}

/**
 * The Me tab's way into the setup page. [warn] draws it in the warning colour
 * with a border, so a step that is off is never easy to miss.
 * [stepsLeft] is null while the number is not known: then no second line.
 */
@Composable
internal fun KidSetupRow(stepsLeft: Int?, warn: Boolean, onClick: () -> Unit) {
    val bad = AppTheme.colors.destructive
    val line = when {
        stepsLeft == null -> null
        stepsLeft == 1 -> str(R.string.kp_setup_step_left)
        stepsLeft > 1 -> str(R.string.kp_setup_steps_left, stepsLeft.toString())
        // A check found something off: don't say everything is on.
        warn -> null
        else -> str(R.string.kq_all_on)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(ROW_SHAPE)
            .background(kidColors.card)
            .then(if (warn) Modifier.border(2.dp, bad, ROW_SHAPE) else Modifier)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(16.dp),
    ) {
        Icon(if (warn) OkIcons.Alert else OkIcons.Shield, contentDescription = null, tint = if (warn) bad else kidColors.accent)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(str(R.string.kp_setup), color = kidColors.ink, fontWeight = FontWeight.SemiBold)
            if (line != null) {
                Text(
                    line,
                    color = if (warn) bad else kidColors.muted,
                    fontSize = if (warn) 13.sp else 12.sp,
                    fontWeight = if (warn) FontWeight.Bold else FontWeight.Normal,
                )
            }
        }
    }
}
