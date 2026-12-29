package com.shahaabapps.shield.feature.settings

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.components.OkVersionChip
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.shield.R
import com.shahaabapps.shield.feature.kid.kidColors

/**
 * One line of "What's new" in Okiddo Kids. [version] is the release it came in, or null while it
 * is the newest thing: then the chip says "New". [words] is the note itself, in `strings.xml` so it
 * is said in the app's language.
 */
internal class KidNote(val version: String?, @StringRes val words: Int)

/**
 * What changed in Okiddo Kids, written for the child who uses it: short, plain, and only things
 * they can see or do themselves. Okiddo's own list is written for parents and is not shown here.
 * Newest first. When a release goes out, give its "New" notes that release's number and put the
 * next ones above them.
 */
internal object KidNews {
    val notes: List<KidNote> = listOf(
        KidNote(null, R.string.kw3_note_picture_and_colour),
        KidNote(null, R.string.kw3_note_evenings),
        KidNote(null, R.string.kw3_note_quiet_time),
        KidNote(null, R.string.kw3_note_ask_again),
        KidNote(null, R.string.kw3_note_closed_page),
        KidNote(null, R.string.kw3_note_stay_up),
        KidNote(null, R.string.kw3_note_home_apps),
        KidNote(null, R.string.kw3_note_ring_face),
        KidNote(null, R.string.kw3_note_text_size),
        KidNote(null, R.string.kw3_note_home_card),
    )
}

/** The "What's new" page: each note behind a soft chip, one under the other. It only shows words. */
@Composable
internal fun KidNewsPage(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    Column(modifier = Modifier.fillMaxSize().background(AppTheme.colors.groupedBackground)) {
        GuardianHeader(title = str(R.string.kw3_whats_new), onBack = onBack)
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 24.dp),
        ) {
            KidNews.notes.forEach { note ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp),
                ) {
                    OkVersionChip(note.version ?: str(R.string.kw3_new))
                    Text(str(note.words), style = OkType.body, color = kidColors.ink, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
