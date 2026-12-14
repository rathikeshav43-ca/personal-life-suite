package com.dayroutine.app
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
class FinanceQuickWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        if(!Suite.finance)return
        val intent=PendingIntent.getActivity(context,8931,Intent(context,MainActivity::class.java).putExtra("open","financeQuick").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        manager.updateAppWidget(ids,RemoteViews(context.packageName,R.layout.widget_finance_quick).apply { setOnClickPendingIntent(R.id.finance_widget_root,intent) })
    }
}
