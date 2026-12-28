package com.shahaabapps.watchdog.messaging

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import com.shahaabapps.core.model.RequestKind
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.watchdog.R
import com.shahaabapps.watchdog.widget.WidgetRefreshWorker
import com.shahaabapps.watchdog.widget.WidgetRequest
import com.shahaabapps.watchdog.widget.WidgetStore
import com.shahaabapps.watchdog.widget.Widgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * An ask shows in three places on a parent's phone: Android's notification, the
 * bell in the app and the Requests widget. Once it's answered or withdrawn,
 * wherever that happened (here, the widget, a notification button, another
 * phone, the other parent, or the child), it goes from all three. The bell
 * follows the database by itself; this clears the other two.
 */
object RequestNotices {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** The notification tag of a new app awaiting review. */
    fun newAppTag(childId: String, pkg: String) = "newapp:$childId:$pkg"

    /** A new app was reviewed somewhere: its notification goes. */
    fun newAppReviewed(context: Context, childId: String, pkg: String) {
        runCatching { NotificationManagerCompat.from(context.applicationContext).cancel(newAppTag(childId, pkg), 0) }
        WidgetRefreshWorker.refreshNow(context.applicationContext)
    }

    /**
     * A new ask's push arrived: put it on the Requests widget now, instead of
     * after the background refresh (about 25 s later, while the notification
     * was already showing).
     */
    fun arrived(context: Context, data: Map<String, String>) {
        val app = context.applicationContext
        val childId = data["childId"]?.ifBlank { null } ?: return
        val requestId = data["requestId"]?.ifBlank { null } ?: return
        val kind = runCatching { RequestKind.valueOf(data["kind"].orEmpty()) }
            .getOrDefault(RequestKind.MORE_TIME)
        val appLabel = data["appLabel"].orEmpty().takeIf { it != "an app" }.orEmpty()
        val minutes = data["minutes"]?.toIntOrNull() ?: 0
        scope.launch {
            runCatching {
                // The kid's colour, from the last refresh (the phone id until then).
                val kidKey = WidgetStore.load(app).children.firstOrNull { it.id == childId }?.kidKey ?: childId
                WidgetStore.addRequest(
                    app,
                    WidgetRequest(
                        childId = childId,
                        childName = data["childName"]?.ifBlank { null } ?: str(R.string.p_your_child),
                        requestId = requestId,
                        text = AskText.asks(kind, appLabel, minutes),
                        createdAtMillis = System.currentTimeMillis(),
                        kidKey = kidKey,
                        approveMinutes = AskText.quickApproveMinutes(kind, minutes),
                    ),
                )
                Widgets.updateAll(app)
            }
        }
    }

    fun answered(context: Context, requestId: String, childId: String? = null, appPackage: String? = null) {
        val app = context.applicationContext
        runCatching { NotificationManagerCompat.from(app).cancel(requestId.hashCode()) }
        // The "tried to open" alert for the same app is answered too.
        if (!childId.isNullOrBlank() && !appPackage.isNullOrBlank()) {
            runCatching { NotificationManagerCompat.from(app).cancel(WatchdogNotifications.blockedTag(childId, appPackage), 0) }
        }
        scope.launch {
            runCatching {
                if (WidgetStore.load(app).requests.any { it.requestId == requestId }) {
                    WidgetStore.removeRequest(app, requestId)
                    Widgets.updateAll(app)
                }
            }
        }
    }
}
