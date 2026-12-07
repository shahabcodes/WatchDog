package com.shahaabapps.watchdog.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.updateAll

// The widget receivers (named in the manifest) and redrawing every widget.
// Each widget lives in its own file: ChildMapWidget, RecentAppsWidget and
// RequestsWidget; WidgetParts holds the shared look, WidgetActions the taps.

abstract class WatchDogWidgetReceiver : GlanceAppWidgetReceiver() {
    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetRefreshWorker.schedule(context)
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        WidgetRefreshWorker.schedule(context)
        WidgetRefreshWorker.refreshNow(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        if (!Widgets.anyPlaced(context)) WidgetRefreshWorker.cancel(context)
    }
}

class ChildMapWidgetReceiver : WatchDogWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ChildMapWidget()
}

class RecentAppsWidgetReceiver : WatchDogWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RecentAppsWidget()
}

class RequestsWidgetReceiver : WatchDogWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RequestsWidget()
}

object Widgets {
    private val receivers = listOf(
        ChildMapWidgetReceiver::class.java,
        RecentAppsWidgetReceiver::class.java,
        RequestsWidgetReceiver::class.java,
    )

    fun anyPlaced(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context) ?: return false
        return receivers.any { runCatching { manager.getAppWidgetIds(ComponentName(context, it)).isNotEmpty() }.getOrDefault(false) }
    }

    /**
     * A child was renamed: refresh the widgets now, so the map and New apps
     * widgets don't keep the old name until the next 30-minute refresh. Call it
     * from the rename's success path.
     */
    fun childRenamed(context: Context) = WidgetRefreshWorker.refreshNow(context.applicationContext)

    suspend fun updateAll(context: Context) {
        runCatching { ChildMapWidget().updateAll(context) }
        runCatching { RecentAppsWidget().updateAll(context) }
        runCatching { RequestsWidget().updateAll(context) }
    }
}
