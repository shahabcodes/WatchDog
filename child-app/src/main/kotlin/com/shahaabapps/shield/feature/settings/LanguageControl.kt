package com.shahaabapps.shield.feature.settings

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.text.AppText
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.shield.MainActivity
import com.shahaabapps.shield.R
import com.shahaabapps.shield.feature.kid.kidColors

/** Auto (the phone's language), English or Arabic. Only the screen opens again: protection keeps running. */
@Composable
internal fun LanguageControl() {
    val context = LocalContext.current
    val current = remember { AppText.language(context) }
    // The two languages are written in themselves, so each can be found by someone who reads only that one.
    val choices = listOf(AppText.AUTO to str(R.string.kl_auto), AppText.ENGLISH to "English", AppText.ARABIC to "العربية")
    Column {
        SegmentedChoice(choices, current) { if (it != current) changeLanguage(context, it) }
        Text(
            str(R.string.kl_language_note),
            style = MaterialTheme.typography.bodySmall,
            color = AppTheme.colors.secondaryLabel,
            modifier = Modifier.padding(top = 8.dp, start = 2.dp),
        )
    }
}

/** One row of segments where exactly one is chosen; the chosen one stands out in both themes. */
@Composable
internal fun <T> SegmentedChoice(choices: List<Pair<T, String>>, current: T, onSelect: (T) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(kidColors.track)
            .padding(3.dp)
            .selectableGroup(),
    ) {
        choices.forEach { (value, label) ->
            val selected = value == current
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (selected) kidColors.segment else Color.Transparent)
                    .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(value) })
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) MaterialTheme.colorScheme.onSurface else AppTheme.colors.secondaryLabel,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/**
 * Saves the language and opens the main screen again, so no page is left in the old one.
 * The app itself is never closed (the parent app does close itself here): the
 * protection service lives in it and must keep running.
 */
private fun changeLanguage(context: Context, tag: String) {
    AppText.setLanguage(context, tag)
    ChannelNames.refresh(context.applicationContext)
    val activity = context.findActivity()
    if (activity == null) {
        // No screen to open again: the words already follow the choice, the direction does next time.
        return
    }
    // A fresh screen rather than recreate(): words kept by the old screen's view models go with it.
    val again = Intent(activity, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    runCatching { activity.startActivity(again) }.onFailure { activity.recreate() }
}

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
