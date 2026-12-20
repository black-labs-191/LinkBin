package com.blacklabs.linkbin.cleaner

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.blacklabs.linkbin.MainActivity

/**
 * LinkBin Cleaner: with the user's permission (Accessibility), it opens each chosen app's
 * "App info" page and taps Force stop (hibernate) or Storage → Clear cache, one app after another,
 * behind a LinkBin loading screen so the Settings pages don't flash in front of the user.
 */
open class AutoService : AccessibilityService() {

    enum class Mode { STOP, CACHE }

    private class Job(val mode: Mode, val pkgs: List<Pair<String, String>>)

    companion object {
        @Volatile var instance: AutoService? = null
        private var job: Job? = null
        var lastResult: String = ""

        fun isEnabled(ctx: Context): Boolean {
            val want = ComponentName(ctx, com.blacklabs.datashelf.cleaner.AutoService::class.java).flattenToString()
            val list = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
            val split = TextUtils.SimpleStringSplitter(':'); split.setString(list)
            for (s in split) if (s.equals(want, true)) return true
            return false
        }

        fun openSettings(ctx: Context) {
            try { ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) { }
        }

        /** Starts the job; returns false if the helper is not switched on. */
        fun start(ctx: Context, mode: Mode, apps: List<Pair<String, String>>): Boolean {
            val s = instance ?: return false
            if (apps.isEmpty()) return true
            job = Job(mode, apps)
            s.begin()
            return true
        }
    }

    private val main = Handler(Looper.getMainLooper())
    private var index = 0
    private var step = 0          // 0 = waiting for app info, 1 = confirm dialog / storage page, 2 = done with this app
    private var done = 0
    private var overlay: View? = null
    private var timeout: Runnable? = null

    override fun onServiceConnected() { instance = this }
    override fun onDestroy() { instance = null; removeOverlay(); super.onDestroy() }
    override fun onInterrupt() {}

    private val stopWords = listOf("force stop", "force-stop", "forcestop", "stop", "forzar detención", "arrêter", "beenden", "زبردستی روکیں", "إيقاف إجباري")
    private val okWords = listOf("ok", "force stop", "yes", "confirm", "stop", "aceptar", "تأكيد", "ٹھیک ہے")
    private val storageWords = listOf("storage & cache", "storage and cache", "storage", "storage usage", "اسٹوریج")
    private val clearCacheWords = listOf("clear cache", "delete cache", "clear the cache", "کیشے صاف کریں")

    fun begin() {
        index = 0; done = 0; step = 0
        showOverlay()
        next()
    }

    private fun next() {
        val j = job ?: return
        timeout?.let { main.removeCallbacks(it) }
        if (index >= j.pkgs.size) { finish(); return }
        val (pkg, name) = j.pkgs[index]
        step = 0
        updateOverlay("${if (j.mode == Mode.STOP) "Hibernating" else "Cleaning"} ${index + 1} of ${j.pkgs.size}", name, index, j.pkgs.size)
        try {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_HISTORY or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            )
        } catch (e: Exception) { index++; main.postDelayed({ next() }, 200); return }
        val t = Runnable { index++; next() }       // skip an app that gets stuck
        timeout = t
        main.postDelayed(t, 7000)
        main.postDelayed({ act() }, 700)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (job == null || event == null) return
        if (event.packageName?.toString() == packageName) return
        main.removeCallbacks(actRunnable)
        main.postDelayed(actRunnable, 250)
    }

    private val actRunnable = Runnable { act() }

    private fun find(root: AccessibilityNodeInfo?, words: List<String>, ids: List<String>): AccessibilityNodeInfo? {
        if (root == null) return null
        for (id in ids) {
            val hits = root.findAccessibilityNodeInfosByViewId(id) ?: continue
            for (n in hits) if (n.isVisibleToUser) return n
        }
        for (w in words) {
            val hits = root.findAccessibilityNodeInfosByText(w) ?: continue
            for (n in hits) if ((n.text?.toString() ?: "").trim().equals(w, true) && n.isVisibleToUser) return n
        }
        return null
    }

    private fun clickable(n: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var c: AccessibilityNodeInfo? = n
        var guard = 0
        while (c != null && !c.isClickable && guard++ < 6) c = c.parent
        return c
    }

    private fun tap(n: AccessibilityNodeInfo?): Boolean {
        val c = n?.let { clickable(it) } ?: return false
        if (!c.isEnabled) return false
        return c.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    private fun act() {
        val j = job ?: return
        val root = rootInActiveWindow ?: return
        when (j.mode) {
            Mode.STOP -> when (step) {
                0 -> {
                    val btn = find(root, stopWords, listOf("com.android.settings:id/force_stop_button", "com.android.settings:id/right_button", "com.miui.securitycenter:id/am_force_stop"))
                    if (btn != null) {
                        val target = clickable(btn)
                        if (target != null && !target.isEnabled) { done++; advance(); return }   // already stopped
                        if (tap(btn)) step = 1
                    }
                }
                1 -> {
                    val ok = find(root, okWords, listOf("android:id/button1", "com.miui.securitycenter:id/ok"))
                    if (ok != null && tap(ok)) { done++; step = 2; advance() }
                }
            }
            Mode.CACHE -> when (step) {
                0 -> {
                    val clear = find(root, clearCacheWords, listOf("com.android.settings:id/button2"))
                    if (clear != null) { step = 1; act(); return }
                    val st = find(root, storageWords, emptyList())
                    if (st != null && tap(st)) step = 1
                }
                1 -> {
                    val clear = find(root, clearCacheWords, listOf("com.android.settings:id/button2"))
                    if (clear != null) {
                        val target = clickable(clear)
                        if (target != null && !target.isEnabled) { done++; advance(); return }  // nothing to clear
                        if (tap(clear)) {
                            step = 2
                            // some phones ask to confirm
                            main.postDelayed({
                                val r = rootInActiveWindow
                                find(r, okWords, listOf("android:id/button1"))?.let { if (it.text?.toString()?.equals("ok", true) == true || it.viewIdResourceName == "android:id/button1") tap(it) }
                                done++; advance()
                            }, 500)
                        }
                    }
                }
            }
        }
    }

    private fun advance() {
        timeout?.let { main.removeCallbacks(it) }
        index++
        main.postDelayed({ next() }, 350)
    }

    private fun finish() {
        val j = job
        job = null
        timeout?.let { main.removeCallbacks(it) }
        lastResult = if (j == null) "" else "${if (j.mode == Mode.STOP) "Hibernated" else "Cleaned the cache of"} $done of ${j.pkgs.size} apps"
        removeOverlay()
        try {
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                .putExtra("cleaner_result", lastResult))
        } catch (_: Exception) { }
    }

    fun cancel() { index = Int.MAX_VALUE / 2; finish() }

    // ------------------------------------------------------------------ loading screen on top

    private fun showOverlay() {
        if (overlay != null) return
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val view = CleanerView(this) { cancel() }
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        try { wm.addView(view, lp); overlay = view; cleanerView = view } catch (_: Exception) { }
    }

    private var cleanerView: CleanerView? = null

    private fun updateOverlay(head: String, app: String, i: Int, n: Int) {
        val v = cleanerView ?: return
        v.mode = if (head.startsWith("Hibernating")) "Hibernating" else "Cleaning"
        v.appName = app; v.done = i; v.total = n
        val pkg = job?.pkgs?.getOrNull(i)?.first
        v.icon = try { if (pkg != null) packageManager.getApplicationIcon(pkg) else null } catch (_: Exception) { null }
    }

    private fun removeOverlay() {
        val v = overlay ?: return
        try { (getSystemService(WINDOW_SERVICE) as WindowManager).removeView(v) } catch (_: Exception) { }
        overlay = null; cleanerView = null
    }
}
