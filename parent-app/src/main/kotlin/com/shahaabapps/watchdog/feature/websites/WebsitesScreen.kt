package com.shahaabapps.watchdog.feature.websites

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shahaabapps.core.model.SiteAlert
import com.shahaabapps.core.model.SiteConcern
import com.shahaabapps.core.model.VisitedSite
import com.shahaabapps.core.ui.components.CupertinoCard
import com.shahaabapps.core.ui.components.CupertinoListRow
import com.shahaabapps.core.ui.components.GuardianHeader
import com.shahaabapps.core.ui.components.LoadingView
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.core.ui.theme.AppTheme
import com.shahaabapps.core.ui.theme.OkType
import com.shahaabapps.core.ui.theme.Spacing
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.ui.IconEmpty
import java.text.DateFormat
import java.util.Date

/**
 * "Leo's websites": the sites their computer's browsers looked up, flagged ones
 * (proxy/anonymiser) first. Caught from the system's own DNS look-ups, so it
 * covers private windows too; the list is end-to-end encrypted.
 */
@Composable
fun WebsitesScreen(
    onBack: () -> Unit,
    childName: String? = null,
    viewModel: WebsitesViewModel = hiltViewModel(),
) {
    val sites by viewModel.sites.collectAsStateWithLifecycle()
    val alerts by viewModel.alerts.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.colors.groupedBackground)
            .navigationBarsPadding(),
    ) {
        val title = childName?.let { str(R.string.px_x_websites, it) } ?: str(R.string.px_websites)
        GuardianHeader(title = title, onBack = onBack)
        val list = sites
        if (list == null) {
            LoadingView()
            return@Column
        }
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.lg).padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                str(R.string.px_sites_their_browsers_looked_up),
                style = OkType.body.copy(fontSize = 17.sp, lineHeight = 25.sp),
                color = AppTheme.colors.secondaryLabel,
            )
            if (alerts.isNotEmpty()) {
                Text(
                    str(R.string.px_flagged),
                    style = OkType.label.copy(fontSize = 15.sp),
                    color = AppTheme.colors.secondaryLabel,
                )
                CupertinoCard {
                    alerts.forEachIndexed { i, alert ->
                        AlertRow(alert, showDivider = i < alerts.lastIndex) { viewModel.clearAlert(alert.id) }
                    }
                }
            }
            when {
                list.isEmpty() && alerts.isEmpty() -> CupertinoCard {
                    IconEmpty(
                        icon = com.shahaabapps.core.ui.icons.OkIcons.Globe,
                        title = str(R.string.px_nothing_yet),
                        body = str(R.string.px_sites_appear_here_once_the_computer_browses),
                    )
                }
                list.isNotEmpty() -> CupertinoCard {
                    list.forEachIndexed { i, site ->
                        SiteRow(site, showDivider = i < list.lastIndex)
                    }
                }
            }
        }
    }
}

@Composable
private fun AlertRow(alert: SiteAlert, showDivider: Boolean, onClear: () -> Unit) {
    CupertinoListRow(
        title = alert.host.ifBlank { str(R.string.px_a_flagged_site) },
        subtitle = buildString {
            append(concernText(alert.concern))
            if (alert.browser.isNotBlank()) append(str(R.string.px_in_x_browser, alert.browser))
            if (alert.atMillis > 0) append(" · ").also { append(whenText(alert.atMillis)) }
        },
        leadingIcon = Icons.Filled.Warning,
        showDivider = showDivider,
        trailing = {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(AppTheme.colors.soft)
                    .clickable(onClick = onClear)
                    .padding(horizontal = 15.dp),
            ) {
                Text(str(R.string.px_clear), style = OkType.label.copy(fontSize = 15.sp), color = MaterialTheme.colorScheme.onSurface)
            }
        },
    )
}

@Composable
private fun SiteRow(site: VisitedSite, showDivider: Boolean) {
    CupertinoListRow(
        title = site.host,
        subtitle = buildString {
            if (site.browser.isNotBlank()) append(site.browser)
            if (site.times > 1) {
                if (isNotEmpty()) append(" · ")
                append(str(R.string.px_x_visits, site.times))
            }
            if (site.lastAtMillis > 0) {
                if (isNotEmpty()) append(" · ")
                append(whenText(site.lastAtMillis))
            }
            site.concern?.let {
                if (isNotEmpty()) append(" · ")
                append(concernText(it))
            }
        },
        leadingIcon = if (site.concern != null) Icons.Filled.Warning else Icons.Filled.Public,
        showDivider = showDivider,
    )
}

@Composable
private fun concernText(concern: SiteConcern): String = when (concern) {
    SiteConcern.PROXY -> str(R.string.px_proxy_site)
    SiteConcern.ANONYMIZER -> str(R.string.px_vpn_or_anonymiser)
}

private fun whenText(atMillis: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(atMillis))
