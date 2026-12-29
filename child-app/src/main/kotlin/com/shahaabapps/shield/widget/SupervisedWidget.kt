package com.shahaabapps.shield.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.shahaabapps.core.ui.text.AppText
import com.shahaabapps.core.ui.text.str
import com.shahaabapps.shield.MainActivity
import com.shahaabapps.shield.R

/**
 * The home-screen card "This phone is supervised": the same two lines as the lasting notice, for
 * whoever holds the phone to see without opening anything. A tap opens Okiddo Kids.
 *
 * It shows fixed words only. It reads no rule and no state, and nothing it does changes one. Whoever
 * holds the phone can put it on the home screen or take it off, so the app never relies on it: the
 * lasting notification stays the notice that counts.
 */
class SupervisedWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { appWidgetManager.updateAppWidget(it, card(context)) }
    }

    companion object {
        /** Draws every card on the home screen again, so its words follow the app's language. */
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = runCatching { manager.getAppWidgetIds(ComponentName(context, SupervisedWidget::class.java)) }.getOrNull()
            ids?.forEach { id -> runCatching { manager.updateAppWidget(id, card(context)) } }
        }

        private fun card(context: Context): RemoteViews {
            val open = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            return RemoteViews(context.packageName, R.layout.widget_supervised).apply {
                setOnClickPendingIntent(R.id.widget_supervised, open)
                // The layout carries the words in the phone's language. Only a language picked in
                // Okiddo Kids needs them written in: on "Auto" they keep following the phone by themselves.
                if (AppText.language(context) != AppText.AUTO) {
                    setTextViewText(R.id.widget_supervised_title, str(R.string.kc_this_phone_is_supervised))
                    setTextViewText(R.id.widget_supervised_line, str(R.string.kc_a_parent_can_see_location_and_app_use))
                }
            }
        }
    }
}
