package com.appletv.clone.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.appletv.clone.MainActivity
import com.appletv.clone.R

object ContinueWatchingWidgetStore {
    private const val PREFS = "appletv_widget_cw"
    const val EXTRA_RESUME_TITLE_ID = "com.appletv.clone.EXTRA_RESUME_TITLE_ID"

    data class Snapshot(
        val titleId: String,
        val title: String,
        val subtitle: String,
        val progressPercent: Int
    )

    fun saveLatest(
        context: Context,
        titleId: String,
        title: String,
        subtitle: String,
        progressFraction: Float
    ) {
        val pct = (progressFraction.coerceIn(0f, 1f) * 100f).toInt()
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString("title_id", titleId)
            .putString("title", title)
            .putString("subtitle", subtitle)
            .putInt("progress_pct", pct)
            .apply()
        ContinueWatchingWidgetProvider.requestUpdate(context)
    }

    fun loadLatest(context: Context): Snapshot? {
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val id = sp.getString("title_id", null)?.takeIf { it.isNotBlank() } ?: return null
        val title = sp.getString("title", null)?.takeIf { it.isNotBlank() } ?: return null
        val sub = sp.getString("subtitle", null).orEmpty()
        val pct = sp.getInt("progress_pct", 0).coerceIn(0, 100)
        return Snapshot(id, title, sub, pct)
    }
}

class ContinueWatchingWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { widgetId ->
            updateAppWidget(context, appWidgetManager, widgetId)
        }
    }

    companion object {
        fun requestUpdate(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, ContinueWatchingWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                ids.forEach { updateAppWidget(context, mgr, it) }
            }
        }

        private fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val snap = ContinueWatchingWidgetStore.loadLatest(context)
            val views = RemoteViews(context.packageName, R.layout.widget_continue_watching)

            if (snap != null) {
                views.setTextViewText(R.id.widget_title, snap.title)
                views.setTextViewText(
                    R.id.widget_subtitle,
                    snap.subtitle.ifBlank { "${snap.progressPercent}% watched" }
                )
                views.setViewVisibility(R.id.widget_progress, View.VISIBLE)
                views.setProgressBar(R.id.widget_progress, 100, snap.progressPercent, false)
                views.setTextViewText(R.id.widget_cta, "Resume")
            } else {
                views.setTextViewText(R.id.widget_title, "Ready to Watch")
                views.setTextViewText(R.id.widget_subtitle, "Open Apple TV to start playing")
                views.setViewVisibility(R.id.widget_progress, View.GONE)
                views.setTextViewText(R.id.widget_cta, "Open")
            }

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                if (snap != null) {
                    putExtra(ContinueWatchingWidgetStore.EXTRA_RESUME_TITLE_ID, snap.titleId)
                }
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                appWidgetId,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)
            views.setOnClickPendingIntent(R.id.widget_cta, pendingIntent)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
