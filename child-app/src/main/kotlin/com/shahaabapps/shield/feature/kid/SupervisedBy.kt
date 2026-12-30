package com.shahaabapps.shield.feature.kid

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.firebase.child.ChildRepository
import com.shahaabapps.core.ui.components.GrownUpCharacter
import com.shahaabapps.core.ui.components.GrownUpFigure
import com.shahaabapps.core.ui.components.grownUpCharactersOf
import com.shahaabapps.core.ui.icons.OkIcons
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.R
import com.shahaabapps.shield.ui.isAppDark
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * A parent account that supervises this phone: its email, which is what the child reads, and its account id,
 * which only chooses the picture beside it. An account with no email has a blank [email]; one kept by an
 * older version of the app has a blank [uid] until the list is read again.
 */
internal data class LinkedParent(val uid: String, val email: String)

/** The list as this phone keeps it for when it is offline: one parent a line, the id, a tab, the email. */
internal fun keepParents(parents: List<LinkedParent>): String = parents.joinToString("\n") { "${it.uid}\t${it.email}" }

/**
 * The kept list read back, or null when nothing is kept. [kept] is what [keepParents] wrote; [oldEmails] is
 * what older versions kept (emails only, "-" for an account with none), read only where [kept] is missing.
 */
internal fun keptParents(kept: String?, oldEmails: String?): List<LinkedParent>? = when {
    kept != null -> kept.split('\n').filter { it.isNotBlank() }.map {
        LinkedParent(uid = it.substringBefore('\t').trim(), email = it.substringAfter('\t', "").trim())
    }
    oldEmails != null -> oldEmails.split('\n').filter { it.isNotBlank() }.map {
        LinkedParent(uid = "", email = if (it == OLD_NO_EMAIL) "" else it)
    }
    else -> null
}

/**
 * The grown-up each parent is drawn as, in the order of [parents]: the one Okiddo draws for that account
 * (it follows from the account id alone), two parents never sharing one while there are enough. Null for a
 * parent whose id is not known yet: that one gets the plain sign, never somebody else's face.
 */
internal fun parentFaces(parents: List<LinkedParent>): List<GrownUpCharacter?> {
    val known = parents.map { it.uid }.filter { it.isNotBlank() }.distinct()
    val byUid = known.zip(grownUpCharactersOf(known)).toMap()
    return parents.map { byUid[it.uid] }
}

/** Older versions kept this in place of an account with no email. */
private const val OLD_NO_EMAIL = "-"

/**
 * The parent accounts supervising this phone, by email, so the child (and anyone
 * checking the phone) can always see exactly who is linked. Fetched from the
 * server and cached for offline display.
 */
@HiltViewModel
class SupervisedByViewModel @Inject constructor(
    private val childRepository: ChildRepository,
    @ApplicationContext context: Context,
) : ViewModel() {
    private val prefs = context.getSharedPreferences("supervised_by", Context.MODE_PRIVATE)

    private val _parents = MutableStateFlow(keptParents(prefs.getString(KEY, null), prefs.getString(OLD_KEY, null)))

    /** Null until known. A blank email is an account with none: its words are read when shown. */
    internal val parents: StateFlow<List<LinkedParent>?> = _parents.asStateFlow()

    private val _failed = MutableStateFlow(false)

    /** The last look failed and nothing is saved from before: say so, don't keep "Checking". */
    val failed: StateFlow<Boolean> = _failed.asStateFlow()

    /** Re-reads the list (call when the linked parents change). */
    fun refresh() {
        viewModelScope.launch {
            val r = childRepository.linkedParentInfo()
            if (r is AppResult.Success) {
                val list = r.data.map { LinkedParent(it.uid, it.email.trim()) }
                _parents.value = list
                prefs.edit().putString(KEY, keepParents(list)).remove(OLD_KEY).apply()
            }
            _failed.value = r !is AppResult.Success
        }
    }

    private companion object {
        const val KEY = "parents"

        /** Where older versions kept the emails alone. */
        const val OLD_KEY = "emails"
    }
}

/** "Supervised by" card: one row per linked parent account, its picture and its email. */
@Composable
fun SupervisedByCard(linkedParentIds: List<String>, viewModel: SupervisedByViewModel = hiltViewModel()) {
    LaunchedEffect(linkedParentIds) { viewModel.refresh() }
    val parents by viewModel.parents.collectAsStateWithLifecycle()
    val failed by viewModel.failed.collectAsStateWithLifecycle()
    KidCard(padding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 10.dp), spacing = 2.dp) {
        KidLabel(str(R.string.kz_supervised_by))
        val list = parents
        when {
            list == null && failed -> SupervisedNote(str(R.string.kc5_couldnt_check_right_now))
            list == null -> SupervisedNote(str(R.string.k_checking))
            list.isEmpty() -> SupervisedNote(str(R.string.k_no_parent_is_linked))
            else -> {
                val faces = remember(list) { parentFaces(list) }
                list.forEachIndexed { i, parent ->
                    if (i > 0) HorizontalDivider(color = kidColors.line, modifier = Modifier.padding(start = FACE + FACE_GAP))
                    ParentRow(parent.email.ifBlank { str(R.string.k_a_parent_account_no_email) }, faces[i])
                }
            }
        }
    }
}

/** A line in place of the list: still checking, could not check, nobody linked. */
@Composable
private fun SupervisedNote(text: String) {
    Text(text, color = kidColors.muted, fontSize = 15.sp, lineHeight = 20.sp, modifier = Modifier.padding(bottom = 4.dp))
}

/** One parent: their picture and, always in full, the email of the account. Nothing to tap. */
@Composable
private fun ParentRow(email: String, face: GrownUpCharacter?) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FACE_GAP),
        modifier = Modifier.fillMaxWidth().heightIn(min = 62.dp).padding(vertical = 9.dp).semantics(mergeDescendants = true) {},
    ) {
        ParentFace(face)
        Text(
            email,
            color = kidColors.ink,
            fontSize = 16.5.sp,
            lineHeight = 22.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * A parent's grown-up character, head and shoulders, on that character's colour as on Okiddo's Family page.
 * It is a character, not a likeness: no photo or name of a parent is kept. With no [character] it is the plain sign.
 */
@Composable
private fun ParentFace(character: GrownUpCharacter?) {
    if (character == null) {
        KidIconBox(OkIcons.User, KidHues.Neutral, size = FACE)
        return
    }
    val tint = FACE_TINTS[character.ordinal % FACE_TINTS.size]
    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier
            .size(FACE)
            .clip(FACE_SHAPE)
            .background(Brush.verticalGradient(if (isAppDark) tint.dark else tint.light)),
    ) {
        GrownUpFigure(
            width = FACE_FIGURE,
            character = character,
            modifier = Modifier.wrapContentSize(Alignment.TopCenter, unbounded = true),
        )
    }
}

/** A grown-up character's colour, top to bottom, in light and in dark. */
private class FaceTint(val light: List<Color>, val dark: List<Color>)

/** In the order of the grown-up characters: each one's colour on Okiddo's Family page. */
private val FACE_TINTS = listOf(
    FaceTint(listOf(Color(0xFFDDF7F1), Color(0xFFB0E9DB)), listOf(Color(0xFF10585B), Color(0xFF133E4D))),
    FaceTint(listOf(Color(0xFFE3E8FF), Color(0xFFC2CDFF)), listOf(Color(0xFF253885), Color(0xFF1E2D63))),
    FaceTint(listOf(Color(0xFFEFE9FF), Color(0xFFD9CDFF)), listOf(Color(0xFF4A3D91), Color(0xFF313069))),
)

private val FACE = 44.dp
private val FACE_GAP = 14.dp
private val FACE_SHAPE = RoundedCornerShape(15.dp)

/** The figure is drawn wider than its square, so the square shows the head and shoulders. */
private val FACE_FIGURE = 62.dp
