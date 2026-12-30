package com.shahaabapps.shield.feature.kid

import android.content.Context
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.firebase.child.ChildRepository
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.R
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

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

    private val _emails = MutableStateFlow(
        prefs.getString(KEY, null)?.split('\n')?.filter { it.isNotBlank() }?.map { if (it == NO_EMAIL) "" else it },
    )
    /** Null until known. An empty entry is an account with no email: its words are read when shown. */
    val emails: StateFlow<List<String>?> = _emails.asStateFlow()

    private val _failed = MutableStateFlow(false)

    /** The last look failed and nothing is saved from before: say so, don't keep "Checking…". */
    val failed: StateFlow<Boolean> = _failed.asStateFlow()

    /** Re-reads the list (call when the linked parents change). */
    fun refresh() {
        viewModelScope.launch {
            val r = childRepository.linkedParentInfo()
            if (r is AppResult.Success) {
                val list = r.data.map { it.email.ifBlank { "" } }
                _emails.value = list
                prefs.edit().putString(KEY, list.joinToString("\n") { it.ifBlank { NO_EMAIL } }).apply()
            }
            _failed.value = r !is AppResult.Success
        }
    }

    private companion object {
        const val KEY = "emails"

        /** Kept in place of an account with no email, so the saved list never holds words in one language. */
        const val NO_EMAIL = "-"
    }
}

/** "Supervised by" card: one line per linked parent account. */
@Composable
fun SupervisedByCard(linkedParentIds: List<String>, viewModel: SupervisedByViewModel = hiltViewModel()) {
    LaunchedEffect(linkedParentIds) { viewModel.refresh() }
    val emails by viewModel.emails.collectAsStateWithLifecycle()
    val failed by viewModel.failed.collectAsStateWithLifecycle()
    KidCard(padding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 14.dp), spacing = 2.dp) {
        KidLabel(str(R.string.kz_supervised_by))
        val list = emails
        when {
            list == null && failed -> Text(str(R.string.kc5_couldnt_check_right_now), color = kidColors.muted, fontSize = 15.sp)
            list == null -> Text(str(R.string.k_checking), color = kidColors.muted, fontSize = 15.sp)
            list.isEmpty() -> Text(str(R.string.k_no_parent_is_linked), color = kidColors.muted, fontSize = 15.sp)
            else -> list.forEach {
                Text(
                    it.ifBlank { str(R.string.k_a_parent_account_no_email) },
                    color = kidColors.ink,
                    fontSize = 16.5.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
