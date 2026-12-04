package com.shahaabapps.watchdog.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.updateAll
import com.shahaabapps.core.common.AppResult
import com.shahaabapps.core.common.Diag
import com.shahaabapps.watchdog.messaging.RequestNotices
import com.shahaabapps.watchdog.util.MINUTE_MS
import kotlinx.coroutines.withTimeoutOrNull

class RefreshAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        // Redraw from what's saved at once (relative times move on), then fetch.
        Widgets.updateAll(context)
        WidgetRefreshWorker.refreshNow(context)
    }
}

/** Shows the next child on the map widgets. */
class NextChildAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val next = nextChildId(WidgetStore.load(context).children, WidgetStore.mapChildId(context)) ?: return
        WidgetStore.setMapChildId(context, next)
        ChildMapWidget().updateAll(context)
    }
}

/** Shows the tapped child on the map widgets. */
class SelectChildAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val childId = parameters[CHILD] ?: return
        WidgetStore.setMapChildId(context, childId)
        ChildMapWidget().updateAll(context)
    }

    companion object {
        val CHILD = ActionParameters.Key<String>("childId")
    }
}

/** Approve / Not now on a request, straight from the widget. */
class RespondAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val childId = parameters[CHILD] ?: return
        val requestId = parameters[REQUEST] ?: return
        val approved = parameters[APPROVED] ?: return
        val minutes = parameters[MINUTES] ?: 0
        // Hide it at once (here and in the notification shade); a failed answer
        // comes back with the next refresh.
        WidgetStore.removeRequest(context, requestId)
        RequestsWidget().updateAll(context)
        RequestNotices.answered(context, requestId)
        val grantUntil = if (approved && minutes > 0) System.currentTimeMillis() + minutes * MINUTE_MS else 0L
        val result = withTimeoutOrNull(RESPOND_TIMEOUT_MS) {
            WidgetRefresher.deps(context).requests().respond(childId, requestId, approved, grantUntil)
        }
        Diag.action("widget.respond", "approved=$approved ok=${result is AppResult.Success}")
        if (result !is AppResult.Success) WidgetRefreshWorker.refreshNow(context)
    }

    companion object {
        val CHILD = ActionParameters.Key<String>("childId")
        val REQUEST = ActionParameters.Key<String>("requestId")
        val APPROVED = ActionParameters.Key<Boolean>("approved")
        val MINUTES = ActionParameters.Key<Int>("minutes")
        private const val RESPOND_TIMEOUT_MS = 8_000L
    }
}
