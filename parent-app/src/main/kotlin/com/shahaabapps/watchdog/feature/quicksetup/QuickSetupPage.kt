package com.shahaabapps.watchdog.feature.quicksetup

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.feature.focus.RulesSubPage
import com.shahaabapps.watchdog.feature.kids.ChildChoice
import com.shahaabapps.watchdog.ui.PawLoading

/**
 * Quick setup on a route of its own ("Find anything" opens it straight away):
 * the same page Rules and the child's page open in place. Until the child's
 * rules and bedtime have been read the page only says it is loading, so no
 * answer is offered over rules that are not known yet. The page stays until
 * what was chosen has been written, then [onDone] leaves it.
 */
@Composable
fun QuickSetupPage(
    /** The device Quick setup writes to. */
    childId: String,
    childName: String,
    /** The other children, whose rules can be copied. */
    siblings: List<ChildChoice>,
    onDone: () -> Unit,
    viewModel: QuickSetupViewModel = hiltViewModel(),
) {
    LaunchedEffect(childId) { viewModel.show(childId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // The writes run in this page's view model: the page waits for them, so leaving does not cut them short.
    var writing by remember { mutableStateOf(false) }
    val written: (Boolean) -> Unit = { ok ->
        val said = if (ok) str(R.string.p_x_s_first_rules_are_set, childName) else str(R.string.p_some_of_it_didnt_go_through_check)
        Toast.makeText(context, said, Toast.LENGTH_LONG).show()
        onDone()
    }
    val ready = state?.takeIf { it.childId == childId && !writing }
    if (ready == null) {
        RulesSubPage(title = str(R.string.p_quick_setup), onBack = { if (!writing) onDone() }) {
            // While the choice is being written there is nothing to say but to wait.
            PawLoading(label = if (writing) null else str(R.string.p_loading_x_s_phone, childName))
        }
    } else {
        QuickSetupSheet(
            childName = childName,
            state = ready,
            siblings = siblings,
            onUse = { answers ->
                writing = true
                viewModel.use(answers, written)
            },
            onCopy = { other ->
                writing = true
                viewModel.copyFrom(other.id, written)
            },
            onDismiss = onDone,
        )
    }
}
