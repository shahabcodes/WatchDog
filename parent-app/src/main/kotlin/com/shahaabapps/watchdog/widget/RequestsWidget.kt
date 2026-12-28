package com.shahaabapps.watchdog.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.Action
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.RowScope
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.messaging.WatchdogMessagingService

/** The children's open asks, answered right from the home screen. */
class RequestsWidget : GlanceAppWidget() {
    override val sizeMode = RESPONSIVE

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            @Suppress("UNUSED_VARIABLE") val version = WidgetStore.changes.collectAsState().value
            RequestsContent(WidgetStore.load(context))
        }
    }
}

@Composable
private fun RequestsContent(snapshot: WidgetSnapshot) {
    val context = LocalContext.current
    val narrow = narrow()
    val short = short()
    val n = snapshot.requests.size
    fun view(r: WidgetRequest) = openApp(context, r.childId, WatchdogMessagingService.ACTION_VIEW, requestId = r.requestId)
    Card {
        when {
            !snapshot.signedIn -> SignedOut()
            // 2 x 2: how many, and the newest ask (tap to answer in the app).
            narrow && short -> {
                val first = snapshot.requests.firstOrNull()
                if (first == null) {
                    Empty(R.drawable.ic_widget_check_circle, str(R.string.p_all_caught_up), null)
                } else {
                    BigNumber(n, requestsNoun(n), "${first.childName} ${first.text}", view(first))
                }
            }
            // One message, not the same thing in the header and the body.
            n == 0 -> {
                Header(str(R.string.p_asks), null)
                Empty(R.drawable.ic_widget_check_circle, str(R.string.p_all_caught_up), str(R.string.p_no_asks_right_now))
            }
            // Short, or narrow: the newest ask whole, with its buttons; the rest
            // are counted (a second card would be cut off half-way).
            short || narrow -> {
                val first = snapshot.requests.first()
                val more = moreLabel(n)
                Header(str(R.string.p_asks), if (!narrow) more else null, badge = n, refresh = !narrow)
                RequestCard(first, compactButtons = narrow, onOpen = view(first))
                if (narrow && more != null) {
                    Text(
                        more,
                        modifier = GlanceModifier.fillMaxWidth().padding(
                            top = 8.dp,
                            start = 4.dp,
                        ).clickable(actionStartActivity(view(first))),
                        style = TextStyle(color = Accent, fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        maxLines = 1,
                    )
                }
            }
            else -> {
                Header(str(R.string.p_asks), requestsWaiting(n), badge = n)
                LazyColumn {
                    items(snapshot.requests, itemId = { it.requestId.hashCode().toLong() }) { r ->
                        Column {
                            RequestCard(r, compactButtons = false, onOpen = view(r))
                            Spacer(GlanceModifier.height(8.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RequestCard(r: WidgetRequest, compactButtons: Boolean, onOpen: Intent) {
    val context = LocalContext.current
    Column(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(ImageProvider(R.drawable.widget_row))
            .padding(if (compactButtons) 10.dp else 12.dp),
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth().clickable(actionStartActivity(onOpen)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!compactButtons) {
                Avatar(r.childName, r.kidKey, 32)
                Spacer(GlanceModifier.width(10.dp))
            }
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(r.childName, style = TextStyle(color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                Text(r.text, style = TextStyle(color = Ink, fontSize = 13.sp), maxLines = if (compactButtons) 3 else 2)
            }
            if (!compactButtons) Text(clock(r.createdAtMillis), style = TextStyle(color = Muted, fontSize = 11.sp))
        }
        Spacer(GlanceModifier.height(if (compactButtons) 6.dp else 8.dp))
        // Approve grants what one tap in the app would (see AskText); asks that
        // change a rule for good open the app's confirm instead.
        val approve = if (r.approveMinutes > 0) {
            actionRunCallback<RespondAction>(
                actionParametersOf(
                    RespondAction.CHILD to r.childId,
                    RespondAction.REQUEST to r.requestId,
                    RespondAction.APPROVED to true,
                    RespondAction.MINUTES to r.approveMinutes,
                ),
            )
        } else {
            actionStartActivity(openApp(context, r.childId, WatchdogMessagingService.ACTION_APPROVE, requestId = r.requestId))
        }
        val notNow = actionRunCallback<RespondAction>(
            actionParametersOf(
                RespondAction.CHILD to r.childId,
                RespondAction.REQUEST to r.requestId,
                RespondAction.APPROVED to false,
            ),
        )
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            ActionButton(
                if (compactButtons) null else str(R.string.p_approve),
                widgetApproveLabel(r.approveMinutes),
                R.drawable.ic_widget_check,
                primary = true,
                approve,
            )
            Spacer(GlanceModifier.width(8.dp))
            ActionButton(if (compactButtons) null else str(
                R.string.p_not_now,
            ), str(R.string.p_not_now), R.drawable.ic_widget_close, primary = false, notNow)
        }
    }
}

/** A 48dp-high answer button: its label, or (when narrow) just its icon. */
@Composable
private fun RowScope.ActionButton(
    label: String?,
    description: String,
    icon: Int,
    primary: Boolean,
    action: Action,
) {
    val color = if (primary) OnPrimary else Accent
    Box(
        modifier = GlanceModifier
            .defaultWeight()
            .height(48.dp)
            .background(ImageProvider(if (primary) R.drawable.widget_btn_primary else R.drawable.widget_btn_secondary))
            .clickable(action)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        if (label == null) {
            Image(
                provider = ImageProvider(icon),
                contentDescription = null,
                colorFilter = ColorFilter.tint(color),
                modifier = GlanceModifier.size(22.dp),
            )
        } else {
            Text(
                label,
                style = TextStyle(color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                maxLines = 1,
            )
        }
    }
}
