package com.blacklabs.linkbin.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.blacklabs.linkbin.MainActivity
import com.blacklabs.linkbin.QuickSaveActivity
import com.blacklabs.linkbin.R
import com.blacklabs.linkbin.services.HomeShortcuts

/** Shared helpers for the LinkBin home-screen widgets. */
private object W {
    fun open(ctx: Context, target: String, code: Int): PendingIntent =
        PendingIntent.getActivity(
            ctx, code,
            Intent(ctx, MainActivity::class.java).setAction(HomeShortcuts.ACTION).putExtra(HomeShortcuts.EXTRA, target)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    fun quickSave(ctx: Context, code: Int): PendingIntent =
        PendingIntent.getActivity(
            ctx, code,
            Intent(ctx, QuickSaveActivity::class.java).setAction(Intent.ACTION_VIEW).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
}

/** 4×1: Add link · Save copied link · Files · Browser · Services. */
open class QuickWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val v = RemoteViews(context.packageName, R.layout.widget_quick)
        v.setOnClickPendingIntent(R.id.w_logo, W.open(context, "tab:HOME", 9001))
        v.setOnClickPendingIntent(R.id.w_add, W.open(context, "action:add", 9002))
        v.setOnClickPendingIntent(R.id.w_paste, W.quickSave(context, 9003))
        v.setOnClickPendingIntent(R.id.w_files, W.open(context, "tab:FILES", 9004))
        v.setOnClickPendingIntent(R.id.w_web, W.open(context, "web:https://www.google.com", 9005))
        v.setOnClickPendingIntent(R.id.w_apps, W.open(context, "page:SERVICES", 9006))
        ids.forEach { manager.updateAppWidget(it, v) }
    }
}

/** 4×1 search bar that opens LinkBin's browser, with an add-link button. */
open class SearchWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val v = RemoteViews(context.packageName, R.layout.widget_search)
        v.setOnClickPendingIntent(R.id.w_logo, W.open(context, "tab:HOME", 9101))
        v.setOnClickPendingIntent(R.id.w_search, W.open(context, "web:https://www.google.com", 9102))
        v.setOnClickPendingIntent(R.id.w_add, W.open(context, "action:add", 9103))
        ids.forEach { manager.updateAppWidget(it, v) }
    }
}

/** 4×2: Cleaner, Hibernate, Chat, Browser, Services, Files, Backup, Themes. */
open class ToolsWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val v = RemoteViews(context.packageName, R.layout.widget_tools)
        v.setOnClickPendingIntent(R.id.w_logo, W.open(context, "tab:HOME", 9201))
        v.setOnClickPendingIntent(R.id.w_t1, W.open(context, "page:CLEANER", 9202))
        v.setOnClickPendingIntent(R.id.w_t2, W.open(context, "action:hibernate", 9203))
        v.setOnClickPendingIntent(R.id.w_t3, W.open(context, "page:CHATS", 9204))
        v.setOnClickPendingIntent(R.id.w_t4, W.open(context, "web:https://www.google.com", 9205))
        v.setOnClickPendingIntent(R.id.w_t5, W.open(context, "page:SERVICES", 9206))
        v.setOnClickPendingIntent(R.id.w_t6, W.open(context, "tab:FILES", 9207))
        v.setOnClickPendingIntent(R.id.w_t7, W.open(context, "page:BACKUP", 9208))
        v.setOnClickPendingIntent(R.id.w_t8, W.open(context, "page:THEME", 9209))
        ids.forEach { manager.updateAppWidget(it, v) }
    }
}

/** 4×1: Gemini, ChatGPT, Claude, YouTube, Chat. */
open class AiWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val v = RemoteViews(context.packageName, R.layout.widget_ai)
        v.setOnClickPendingIntent(R.id.w_a1, W.open(context, "service-catalog:Gemini", 9301))
        v.setOnClickPendingIntent(R.id.w_a2, W.open(context, "service-catalog:ChatGPT", 9302))
        v.setOnClickPendingIntent(R.id.w_a3, W.open(context, "service-catalog:Claude", 9303))
        v.setOnClickPendingIntent(R.id.w_a4, W.open(context, "service-catalog:YouTube", 9304))
        v.setOnClickPendingIntent(R.id.w_a5, W.open(context, "page:CHATS", 9305))
        ids.forEach { manager.updateAppWidget(it, v) }
    }
}

/** 1×1: the LinkBin basket, one tap to add a link. */
open class BasketWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val v = RemoteViews(context.packageName, R.layout.widget_basket)
        v.setOnClickPendingIntent(R.id.w_basket, W.open(context, "action:add", 9401))
        ids.forEach { manager.updateAppWidget(it, v) }
    }
}
