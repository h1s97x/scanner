package com.zenkit.scanner.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.zenkit.scanner.MainActivity
import com.zenkit.scanner.R

/** 桌面小组件：点击主体打开扫一扫，点击右侧按钮直接进入相册选图。 */
class ScannerWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        appWidgetIds.forEach { appWidgetId ->
            val views = RemoteViews(context.packageName, R.layout.widget_scanner)
            views.setOnClickPendingIntent(
                R.id.widget_scanner_root,
                launchIntent(context, MainActivity.ACTION_SCAN, MainActivity.ACTION_SCAN.hashCode()),
            )
            views.setOnClickPendingIntent(
                R.id.widget_scanner_pick,
                launchIntent(context, MainActivity.ACTION_PICK_IMAGE, MainActivity.ACTION_PICK_IMAGE.hashCode()),
            )
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }

    private fun launchIntent(context: Context, action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            this.action = action
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
