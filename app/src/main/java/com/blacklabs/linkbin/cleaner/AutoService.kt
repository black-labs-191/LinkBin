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
        /** Per-app outcome of the last run: "App name — cleared" / "App name — skipped (reason)". */
        @Volatile var lastResults: List<String> = emptyList()
        @Volatile var lastScore: Int = 0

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
    private val results = mutableListOf<String>()
    private var freedBytes = 0L
    private var cacheBefore = -1L
    private var overlay: View? = null
    private var timeout: Runnable? = null

    override fun onServiceConnected() { instance = this }
    override fun onDestroy() { instance = null; removeOverlay(); super.onDestroy() }
    override fun onInterrupt() {}

    private val stopWords = listOf("force stop", "force-stop", "forcestop", "forzar detención", "arrêter", "beenden", "زبردستی روکیں", "إيقاف إجباري")
    private val storageWords = listOf("storage & cache", "storage and cache", "storage", "storage usage", "اسٹوریج")
    private val clearCacheWords = listOf("clear cache", "delete cache", "clear the cache", "کیشے صاف کریں")

    fun begin() {
        index = 0; done = 0; step = 0; results.clear(); freedBytes = 0L
        showOverlay()
        next()
    }

    private fun next() {
        val j = job ?: return
        timeout?.let { main.removeCallbacks(it) }
        if (index >= j.pkgs.size) { finish(); return }
        val (pkg, name) = j.pkgs[index]
        step = 0
        cacheBefore = if (j.mode == Mode.CACHE) cacheBytes(pkg) else -1L
        updateOverlay("${if (j.mode == Mode.STOP) "Hibernating" else "Cleaning"} ${index + 1} of ${j.pkgs.size}", name, index, j.pkgs.size)
        try {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_HISTORY or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            )
        } catch (e: Exception) { index++; main.postDelayed({ next() }, 200); return }
        val t = Runnable { skip(name, "screen did not match") }       // skip an app that gets stuck — never guess-tap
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

    /** Buttons the cleaner must NEVER tap, whatever mode it is in. */
    private val neverWords = listOf("uninstall", "delete app", "remove app", "clear data", "clear storage", "erase", "disable")

    private fun labelOf(n: AccessibilityNodeInfo): String =
        (n.text?.toString() ?: n.contentDescription?.toString() ?: "").trim().lowercase()

    /**
     * Finds a button ONLY by its exact visible label. View IDs are deliberately not trusted:
     * the same Settings ID is "Clear cache" on one page and "Uninstall" on another, which is
     * how cache cleaning could uninstall apps. If the label does not match exactly, or matches
     * a never-tap word, the app is skipped instead.
     */
    private fun find(root: AccessibilityNodeInfo?, words: List<String>): AccessibilityNodeInfo? {
        if (root == null) return null
        val queue = ArrayDeque<AccessibilityNodeInfo>(); queue.add(root)
        var guard = 0
        while (queue.isNotEmpty() && guard++ < 4000) {
            val n = queue.removeFirst()
            if (n.isVisibleToUser) {
                val label = labelOf(n)
                if (label.isNotEmpty() && neverWords.none { label.contains(it) } && words.any { label == it }) return n
            }
            for (i in 0 until n.childCount) n.getChild(i)?.let { queue.add(it) }
        }
        return null
    }

    private fun skip(name: String, reason: String) {
        results += "$name — skipped ($reason)"
        advance()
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
        // Only ever act inside the system Settings app.
        val rootPkg = root.packageName?.toString() ?: ""
        if (!rootPkg.contains("settings") && !rootPkg.contains("securitycenter")) return
        val name = j.pkgs.getOrNull(index)?.second ?: return
        when (j.mode) {
            Mode.STOP -> when (step) {
                0 -> {
                    val btn = find(root, stopWords)
                    if (btn != null) {
                        val target = clickable(btn)
                        if (target != null && !target.isEnabled) { done++; results += "$name — already stopped"; advance(); return }
                        if (tap(btn)) step = 1
                    }
                }
                1 -> {
                    val ok = find(root, listOf("ok", "force stop", "تأكيد", "ٹھیک ہے"))
                    if (ok != null && tap(ok)) { done++; results += "$name — hibernated"; step = 2; advance() }
                }
            }
            Mode.CACHE -> when (step) {
                0 -> {
                    // Already on the Storage page? Only an exact "Clear cache" label counts.
                    if (find(root, clearCacheWords) != null) { step = 1; act(); return }
                    val st = find(root, storageWords)
                    if (st != null && tap(st)) step = 1
                }
                1 -> {
                    val clear = find(root, clearCacheWords)
                    if (clear != null) {
                        val target = clickable(clear)
                        if (target != null && !target.isEnabled) { done++; results += "$name — cache already empty"; advance(); return }
                        if (tap(clear)) {
                            step = 2
                            val pkg = j.pkgs[index].first
                            // Some phones ask to confirm. Only confirm a dialog that is
                            // clearly about cache; anything else is left untouched.
                            main.postDelayed({
                                if (job !== j) return@postDelayed   // cancelled meanwhile
                                val r = rootInActiveWindow
                                val dialogText = r?.let { collectText(it) } ?: ""
                                if (dialogText.contains("cache") && !dialogText.contains("uninstall")) {
                                    find(r, listOf("ok", "clear cache", "delete cache"))?.let { tap(it) }
                                }
                                val after = cacheBytes(pkg)
                                if (cacheBefore > 0 && after in 0 until cacheBefore) freedBytes += cacheBefore - after
                                done++; results += "$name — cache cleared"; advance()
                            }, 500)
                        }
                    }
                }
            }
        }
    }

    private fun collectText(root: AccessibilityNodeInfo): String {
        val sb = StringBuilder(); val queue = ArrayDeque<AccessibilityNodeInfo>(); queue.add(root)
        var guard = 0
        while (queue.isNotEmpty() && guard++ < 2000) {
            val n = queue.removeFirst()
            sb.append(labelOf(n)).append(' ')
            for (i in 0 until n.childCount) n.getChild(i)?.let { queue.add(it) }
        }
        return sb.toString()
    }

    private fun cacheBytes(pkg: String): Long = try {
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            val ssm = getSystemService(android.content.Context.STORAGE_STATS_SERVICE) as android.app.usage.StorageStatsManager
            ssm.queryStatsForPackage(android.os.storage.StorageManager.UUID_DEFAULT, pkg, android.os.Process.myUserHandle()).cacheBytes
        } else -1L
    } catch (e: Exception) { -1L }

    private fun advance() {
        timeout?.let { main.removeCallbacks(it) }
        index++
        main.postDelayed({ next() }, 350)
    }

    private fun finish() {
        val j = job
        job = null
        timeout?.let { main.removeCallbacks(it) }
        lastResults = results.toList()
        lastScore = cleanerView?.score ?: 0
        lastResult = if (j == null) "" else "${if (j.mode == Mode.STOP) "Hibernated" else "Cleaned the cache of"} $done of ${j.pkgs.size} apps" +
            (if (results.size > done) " · ${results.size - done} skipped" else "") +
            (if (lastScore > 0) " · game score $lastScore" else "")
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
        v.appName = app; v.done = i; v.total = n; v.freedBytes = freedBytes
        val pkg = job?.pkgs?.getOrNull(i)?.first
        v.icon = try { if (pkg != null) packageManager.getApplicationIcon(pkg) else null } catch (_: Exception) { null }
    }

    private fun removeOverlay() {
        val v = overlay ?: return
        try { (getSystemService(WINDOW_SERVICE) as WindowManager).removeView(v) } catch (_: Exception) { }
        overlay = null; cleanerView = null
    }
}
