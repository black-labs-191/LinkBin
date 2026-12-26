package com.blacklabs.linkbin.services

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.blacklabs.linkbin.MainActivity
import com.blacklabs.linkbin.QuickSaveActivity
import com.blacklabs.linkbin.R

/**
 * Puts a LinkBin feature or service on the phone's home screen (long-press → "Add to home screen").
 * Works from Android 7: on 8+ the launcher asks to place it, on 7 it is added straight away
 * (if the launcher supports shortcuts at all).
 *
 * Every built-in tool has its own colourful logo-style icon (res/drawable/ic_sc_*.xml) —
 * never a letter. The six everyday defaults are AppClone, Passwords, Speed test,
 * File explorer, Cleaner and LinkShare; the picker sheet lets the user choose any of the rest too.
 */
object HomeShortcuts {
    const val ACTION = "com.blacklabs.linkbin.OPEN"
    const val EXTRA = "target"

    /** One pickable home-screen shortcut. [target] is routed by VaultViewModel.openTarget. */
    class Def(
        val id: String,
        val target: String,
        val label: String,
        val sub: String,
        val iconRes: Int,
        val color: Long,
        val isDefault: Boolean = false,
        /** Set when the shortcut opens by intent action instead of an openTarget string. */
        val intentAction: String? = null
    )

    val catalog: List<Def> = listOf(
        // The everyday seven (pre-selected; the first five are also the static long-press
        // shortcuts — launchers cap those at five, so LinkShare is picker/pin only).
        Def("clone", "tab:CLONE", "AppClone", "Clone any app", R.drawable.ic_sc_clone, 0xFF7B2FF7, true),
        Def("passwords", "page:PASSWORDS", "Passwords", "Vault & 2FA codes", R.drawable.ic_sc_passwords, 0xFF6C47E0, true),
        Def("speed", "page:NETWORK", "Speed test", "Internet & signal", R.drawable.ic_sc_speed, 0xFF00A8A8, true),
        Def("explorer", "page:FILEMANAGER", "File explorer", "Every file on your phone", R.drawable.ic_sc_explorer, 0xFF0BA5C4, true),
        Def("cleaner", "page:CLEANER", "Cleaner", "Hibernate & clear cache", R.drawable.ic_sc_cleaner, 0xFF2E9E5B, true),
        Def("linkshare", "open:linkshare", "LinkShare", "Share apps & files nearby", R.drawable.ic_linkshare, 0xFFF76B15, true, "com.blacklabs.linkbin.OPEN_LINKSHARE"),
        Def("keyboard", "page:LINKKEYS", "Keyboard", "LinkKeys themes & typing", R.drawable.ic_linkkeys, 0xFF3949AB, true),
        // Everything else the user can pick.
        Def("wallpapers", "page:WALLPAPERS", "Wallpapers", "Unlimited home & lock art", R.drawable.ic_wallpapers, 0xFF6C47E0),
        Def("browser", "web:https://www.google.com", "Browser", "Search & browse", R.drawable.ic_sc_browser, 0xFF1E6BD6),
        Def("souls", "page:CHATS", "LinkSouls", "Chat by Soul ID", R.drawable.ic_sc_souls, 0xFF0B7A75),
        Def("linkfiles", "tab:FILES", "LinkFiles", "Files & bins", R.drawable.ic_sc_linkfiles, 0xFF12857A),
        Def("links", "tab:VAULT", "My links", "Your saved links", R.drawable.ic_sc_links, 0xFF0B7A75),
        Def("add", "action:add", "Add link", "Save a new link", R.drawable.ic_sc_add, 0xFFE8561A),
        Def("save", "action:save", "Save copied", "Save the copied link", R.drawable.ic_sc_save, 0xFF12857A),
        Def("installer", "action:installApk", "Installer", "Install APK files", R.drawable.ic_sc_installer, 0xFF5B6CFF),
        Def("apps", "tab:APPS", "Apps", "Extract & manage apps", R.drawable.ic_sc_apps, 0xFF3DAA5C),
        Def("video", "action:editVideo", "Video editor", "Trim, join & effects", R.drawable.ic_sc_video, 0xFFD6336C),
        Def("photo", "action:editPhoto", "Photo editor", "Crop, filters & draw", R.drawable.ic_sc_photo, 0xFFF2A60D),
        Def("media", "tab:MEDIA", "Media", "Photos, videos & music", R.drawable.ic_sc_media, 0xFF8259DC),
        Def("office", "tab:OFFICE", "Office", "Docs, sheets & PDF", R.drawable.ic_sc_office, 0xFF2F6BD6),
        Def("backup", "page:BACKUP", "Backup", "Backup & restore", R.drawable.ic_sc_backup, 0xFF3D5AFE),
        Def("services", "page:SERVICES", "Services", "Apps & web services", R.drawable.ic_sc_services, 0xFF00A8A8),
        Def("themes", "page:THEME", "Themes", "Styles & colours", R.drawable.ic_sc_themes, 0xFFE91E63),
        Def("tools", "tab:TOOLS", "Tools", "Every mini app", R.drawable.ic_sc_tools, 0xFF475569),
        Def("linksolution", "open:linksolution", "LinkSolution", "70+ tools in one place", R.drawable.ic_linksolution, 0xFF5B5BD6, false, "com.blacklabs.linkbin.OPEN_LINKSOLUTION"),
        Def("hibernate", "action:hibernate", "Hibernate", "Stop my app list", R.drawable.ic_sc_hibernate, 0xFF3D5AFE),
        Def("gemini", "web:https://gemini.google.com", "Gemini", "Google AI chat", R.drawable.ic_sc_gemini, 0xFF2B3A8F),
        Def("chatgpt", "web:https://chatgpt.com", "ChatGPT", "OpenAI chat", R.drawable.ic_sc_chatgpt, 0xFF10A37F),
        Def("claude", "web:https://claude.ai", "Claude", "Anthropic AI chat", R.drawable.ic_sc_claude, 0xFFD97757),
        Def("youtube", "web:https://m.youtube.com", "YouTube", "Watch videos", R.drawable.ic_sc_youtube, 0xFFFF0000)
    )

    val defaults: List<Def> get() = catalog.filter { it.isDefault }

    fun byTarget(target: String): Def? = catalog.firstOrNull { it.target == target }

    /** Saved selection ("clone,passwords,…"); blank = the everyday seven, "none" = nothing picked. */
    fun parseSelection(saved: String): Set<String> = when {
        saved.isBlank() -> defaults.map { it.id }.toSet()
        saved == "none" -> emptySet()
        else -> saved.split(',').map { it.trim() }.filter { id -> catalog.any { it.id == id } }.toSet()
    }

    fun formatSelection(ids: Set<String>): String =
        if (ids.isEmpty()) "none" else catalog.filter { it.id in ids }.joinToString(",") { it.id }

    fun supported(ctx: Context): Boolean = ShortcutManagerCompat.isRequestPinShortcutSupported(ctx)

    fun pinDef(ctx: Context, def: Def): Boolean = pin(ctx, def.target, def.label, def.color)

    private fun buildInfo(ctx: Context, target: String, label: String, color: Long, icon: Bitmap? = null): ShortcutInfoCompat {
        val def = byTarget(target)
        val intent = if (def?.intentAction != null) {
            Intent(ctx, MainActivity::class.java).setAction(def.intentAction)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        } else if (target == "action:save") {
            Intent(ctx, QuickSaveActivity::class.java).setAction(Intent.ACTION_VIEW)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            Intent(ctx, MainActivity::class.java).setAction(ACTION).putExtra(EXTRA, target)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val shortcutIcon = when {
            def != null -> IconCompat.createWithResource(ctx, def.iconRes)
            else -> IconCompat.createWithBitmap(badge(label, color, icon))
        }
        return ShortcutInfoCompat.Builder(ctx, def?.let { "pin-sc-" + it.id } ?: ("pin-" + target.hashCode()))
            .setShortLabel(label.take(24))
            .setLongLabel(if (def != null) "Open " + def.label + " in LinkBin" else label)
            .setIcon(shortcutIcon)
            .setIntent(intent)
            .build()
    }

    /** target: "page:THEME", "tab:FILES", "web:https://…", "service:<id>", "action:add", "action:save" */
    fun pin(ctx: Context, target: String, label: String, color: Long, icon: Bitmap? = null): Boolean {
        if (!supported(ctx)) return false
        return try {
            ShortcutManagerCompat.requestPinShortcut(ctx, buildInfo(ctx, target, label, color, icon), null)
        } catch (e: Exception) { false }
    }

    // ------------------------------------------------------------ pin queue
    //
    // Launchers only show ONE pin confirmation at a time: firing several
    // requestPinShortcut calls back to back drops all but one. So selected
    // shortcuts are queued and sent one at a time. Each request carries a
    // callback PendingIntent; when the launcher confirms that shortcut the
    // callback advances the queue. If the user cancels the launcher dialog
    // no callback arrives, so the queue also advances when the host screen
    // resumes (dialog dismissed), on a long timeout, or when the user taps
    // "Next" — cancelling one shortcut never drops the rest.

    /** Live queue progress for the picker UI: "Adding [current] of [total]". */
    class PinProgress(val current: Int, val total: Int, val label: String, val confirmed: Int)

    var pinProgress by mutableStateOf<PinProgress?>(null)
        private set

    private const val ACTION_PIN_RESULT = "com.blacklabs.linkbin.PIN_RESULT"
    private const val EXTRA_PIN_TOKEN = "pin_token"
    private val mainHandler = Handler(Looper.getMainLooper())
    private var queueCtx: Context? = null
    private var queue: List<Def> = emptyList()
    private var queueIndex = 0
    private var queueConfirmed = 0
    private var queueTotal = 0
    private var awaitingToken = 0
    private var nextToken = 1
    private var sentAtMs = 0L
    private var queueDone: ((confirmed: Int, total: Int) -> Unit)? = null
    private var pinReceiver: BroadcastReceiver? = null
    private var timeoutRunnable: Runnable? = null

    val pinQueueActive: Boolean get() = pinProgress != null

    /**
     * Queues [defs] and asks the launcher to pin them one by one.
     * [onDone] runs on the main thread with how many the launcher confirmed
     * out of the total queued. Returns false when a queue is already
     * running, the list is empty, or the launcher cannot pin shortcuts.
     */
    fun pinMany(ctx: Context, defs: List<Def>, onDone: (confirmed: Int, total: Int) -> Unit): Boolean {
        if (pinQueueActive || defs.isEmpty() || !supported(ctx)) return false
        queueCtx = ctx.applicationContext
        queue = defs.distinctBy { it.id }
        queueIndex = 0
        queueConfirmed = 0
        queueTotal = queue.size
        queueDone = onDone
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                advanceQueue(intent?.getIntExtra(EXTRA_PIN_TOKEN, 0) ?: 0, confirmed = true)
            }
        }
        pinReceiver = receiver
        try {
            ContextCompat.registerReceiver(
                queueCtx!!, receiver, IntentFilter(ACTION_PIN_RESULT),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        } catch (e: Exception) {
            // No callback channel: the resume/timeout path still advances.
            pinReceiver = null
        }
        sendNextPin()
        return true
    }

    private fun sendNextPin() {
        val ctx = queueCtx ?: return
        if (queueIndex >= queue.size) { finishQueue(); return }
        val def = queue[queueIndex]
        pinProgress = PinProgress(queueIndex + 1, queueTotal, def.label, queueConfirmed)
        val token = nextToken++
        awaitingToken = token
        sentAtMs = System.currentTimeMillis()
        val callback = PendingIntent.getBroadcast(
            ctx, token,
            Intent(ACTION_PIN_RESULT).setPackage(ctx.packageName).putExtra(EXTRA_PIN_TOKEN, token),
            PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
        )
        val sent = try {
            ShortcutManagerCompat.requestPinShortcut(
                ctx, buildInfo(ctx, def.target, def.label, def.color), callback.intentSender
            )
        } catch (e: Exception) { false }
        if (!sent) {
            // Launcher refused this one outright; move on to the next.
            mainHandler.post { advanceQueue(token, confirmed = false) }
            return
        }
        // Safety net: if neither the callback nor a resume arrives (some
        // launchers swallow both), do not stall the queue forever.
        val timeout = Runnable { advanceQueue(token, confirmed = false) }
        timeoutRunnable = timeout
        mainHandler.postDelayed(timeout, 60_000L)
    }

    private fun advanceQueue(token: Int, confirmed: Boolean) {
        if (token == 0 || token != awaitingToken) return
        awaitingToken = 0
        timeoutRunnable?.let { mainHandler.removeCallbacks(it) }
        timeoutRunnable = null
        if (confirmed) queueConfirmed++
        queueIndex++
        sendNextPin()
    }

    /**
     * Call when the screen that started the queue resumes. The launcher
     * confirmation dialog pauses that screen; resuming without a callback
     * means the user cancelled (or the launcher never sends callbacks), so
     * after a short grace period for a late callback the queue moves on.
     */
    fun onHostResumed() {
        val token = awaitingToken
        if (token == 0) return
        if (System.currentTimeMillis() - sentAtMs < 1_500L) return
        mainHandler.postDelayed({ advanceQueue(token, confirmed = false) }, 1_200L)
    }

    /** Skips the shortcut currently being confirmed (e.g. it was cancelled). */
    fun skipCurrentPin() = advanceQueue(awaitingToken, confirmed = false)

    /** Stops the queue; shortcuts already confirmed stay on the home screen. */
    fun cancelPinQueue() {
        if (!pinQueueActive) return
        awaitingToken = 0
        queueIndex = queue.size
        finishQueue()
    }

    private fun finishQueue() {
        timeoutRunnable?.let { mainHandler.removeCallbacks(it) }
        timeoutRunnable = null
        pinReceiver?.let { receiver ->
            try { queueCtx?.unregisterReceiver(receiver) } catch (e: Exception) { }
        }
        pinReceiver = null
        pinProgress = null
        val done = queueDone
        val confirmed = queueConfirmed
        val total = queueTotal
        queue = emptyList(); queueCtx = null; queueDone = null
        done?.invoke(confirmed, total)
    }

    /**
     * A round coloured badge for things without their own logo (a bin, a file, a web page):
     * the service's own icon on white, or the LinkBin chain link — never a letter.
     */
    fun badge(label: String, color: Long, icon: Bitmap?): Bitmap {
        val size = 192
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        if (icon != null) {
            p.color = 0xFFFFFFFF.toInt()
            c.drawCircle(size / 2f, size / 2f, size / 2f, p)
            val inset = size * 0.2f
            c.drawBitmap(icon, null, RectF(inset, inset, size - inset, size - inset), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        } else {
            val col = color.toInt()
            val light = android.graphics.Color.argb(255,
                minOf(255, android.graphics.Color.red(col) + 50), minOf(255, android.graphics.Color.green(col) + 50), minOf(255, android.graphics.Color.blue(col) + 50))
            p.shader = LinearGradient(0f, 0f, size.toFloat(), size.toFloat(), light, col, Shader.TileMode.CLAMP)
            c.drawCircle(size / 2f, size / 2f, size / 2f, p)
            // The chain link from the LinkBin logo, tilted like the original.
            c.save()
            c.rotate(-45f, size / 2f, size / 2f)
            val link = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeWidth = size * 0.085f
            }
            link.color = 0xFFFFFFFF.toInt()
            c.drawRoundRect(RectF(size * 0.20f, size * 0.38f, size * 0.56f, size * 0.62f), size * 0.12f, size * 0.12f, link)
            link.color = 0xFFFFB020.toInt()
            c.drawRoundRect(RectF(size * 0.44f, size * 0.38f, size * 0.80f, size * 0.62f), size * 0.12f, size * 0.12f, link)
            c.restore()
        }
        return bmp
    }
}

private val BrandTeal = Color(0xFF0B7A75)
private val BrandDeep = Color(0xFF083F4D)
private val BrandOrange = Color(0xFFE8561A)

/**
 * The shortcuts picker: a bottom sheet with the LinkBin logo header and a grid of
 * logo tiles the user can tick. The everyday six start ticked; the choice is
 * remembered through [onPersist] and "Add selected" pins each one to the home screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShortcutSheet(
    savedSelection: String,
    onPersist: (String) -> Unit,
    onMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    var selected by remember { mutableStateOf(HomeShortcuts.parseSelection(savedSelection)) }
    val canPin = remember { HomeShortcuts.supported(ctx) }
    val pinProgress = HomeShortcuts.pinProgress
    // The launcher confirmation dialog pauses this screen; when it resumes
    // without a pin callback the user cancelled, so the queue moves on.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) HomeShortcuts.onHostResumed()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun toggle(id: String) {
        selected = if (id in selected) selected - id else selected + id
        onPersist(HomeShortcuts.formatSelection(selected))
    }

    ModalBottomSheet(
        // While shortcuts are being added the sheet stays up so the
        // "Adding 3 of 8" progress and Stop button remain reachable.
        onDismissRequest = { if (pinProgress == null) onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 18.dp).padding(bottom = 18.dp)) {
            // Gradient header with the LinkBin logo.
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
                    .background(Brush.linearGradient(listOf(BrandDeep, BrandTeal, Color(0xFF12A594))))
                    .padding(18.dp)
            ) {
                Box(
                    Modifier.align(Alignment.TopEnd).size(92.dp).clip(CircleShape)
                        .background(Brush.radialGradient(listOf(BrandOrange.copy(alpha = 0.55f), Color.Transparent)))
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(62.dp).clip(RoundedCornerShape(18.dp)).background(Color.White),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(painterResource(R.drawable.linkbin_logo), "LinkBin logo", Modifier.size(56.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Home screen shortcuts", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                        Text(
                            "Pick your tools — one tap from your home screen, straight into LinkBin.",
                            color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp, lineHeight = 17.sp
                        )
                    }
                    Box(
                        Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.18f))
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text("${selected.size} picked", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (!canPin) {
                Text(
                    "Your launcher does not allow adding shortcuts from inside apps. Long-press the LinkBin icon instead — the everyday shortcuts are already there.",
                    color = MaterialTheme.colorScheme.error, fontSize = 13.sp, lineHeight = 17.sp,
                    modifier = Modifier.padding(top = 14.dp)
                )
            }

            Column(
                Modifier.fillMaxWidth()
                    .heightIn(max = minOf(430f, LocalConfiguration.current.screenHeightDp * 0.42f).dp)
                    .verticalScroll(rememberScrollState())
            ) {
                ShortcutSection("Your everyday seven", HomeShortcuts.defaults, selected) { toggle(it) }
                ShortcutSection("More tools — pick any you like", HomeShortcuts.catalog.filter { !it.isDefault }, selected) { toggle(it) }
                Spacer(Modifier.height(6.dp))
            }

            if (pinProgress != null) {
                Column(
                    Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 10.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(BrandTeal.copy(alpha = 0.10f))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Text(
                        "Adding ${pinProgress.current} of ${pinProgress.total} — ${pinProgress.label}",
                        fontWeight = FontWeight.ExtraBold, fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    LinearProgressIndicator(
                        progress = { pinProgress.current.toFloat() / pinProgress.total.coerceAtLeast(1) },
                        color = BrandTeal,
                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(50))
                    )
                    Text(
                        "Android only lets your launcher add one shortcut at a time, so it will ask " +
                            "you to confirm each one separately. Confirm or cancel — the next " +
                            "shortcut follows either way, and cancelling one does not cancel the rest.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, lineHeight = 16.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { HomeShortcuts.skipCurrentPin() }) { Text("Skip this one") }
                        TextButton(onClick = { HomeShortcuts.cancelPinQueue() }) { Text("Stop adding") }
                    }
                }
            } else {
                Text(
                    "Your launcher will ask you to confirm each shortcut one by one — " +
                        "pick as many as you like and they are added in turn.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp,
                    modifier = Modifier.padding(top = 4.dp, bottom = 10.dp)
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TextButton(enabled = pinProgress == null, onClick = {
                    selected = HomeShortcuts.defaults.map { it.id }.toSet()
                    onPersist(HomeShortcuts.formatSelection(selected))
                }) { Text("Defaults") }
                Button(
                    onClick = {
                        val picked = HomeShortcuts.catalog.filter { it.id in selected }
                        onPersist(HomeShortcuts.formatSelection(selected))
                        val started = HomeShortcuts.pinMany(ctx, picked) { confirmed, total ->
                            when {
                                total == 1 && confirmed == 1 ->
                                    onMessage("${picked.first().label} shortcut added to your home screen")
                                confirmed == total ->
                                    onMessage("All $total shortcuts added to your home screen")
                                confirmed > 0 ->
                                    onMessage("Added $confirmed of $total shortcuts to your home screen")
                                else ->
                                    onMessage("No shortcuts were added — confirm each one when your launcher asks")
                            }
                            if (confirmed > 0) onDismiss()
                        }
                        if (!started) onMessage("Your launcher does not allow shortcuts")
                    },
                    enabled = canPin && selected.isNotEmpty() && pinProgress == null,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BrandTeal, contentColor = Color.White),
                    modifier = Modifier.weight(1f).height(52.dp)
                ) {
                    Icon(Icons.Rounded.AddToHomeScreen, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        when {
                            pinProgress != null -> "Adding ${pinProgress.current} of ${pinProgress.total}…"
                            selected.isEmpty() -> "Pick at least one"
                            else -> "Add selected (${selected.size})"
                        },
                        fontWeight = FontWeight.Bold, fontSize = 15.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun ShortcutSection(
    title: String,
    defs: List<HomeShortcuts.Def>,
    selected: Set<String>,
    onToggle: (String) -> Unit
) {
    Text(
        title, fontWeight = FontWeight.Bold, fontSize = 14.sp,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(top = 16.dp, bottom = 10.dp)
    )
    defs.chunked(4).forEach { row ->
        Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            row.forEach { def ->
                ShortcutTile(def, def.id in selected, Modifier.weight(1f)) { onToggle(def.id) }
            }
            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun ShortcutTile(def: HomeShortcuts.Def, picked: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val accent = Color(def.color)
    val border by animateColorAsState(
        if (picked) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
        label = "shortcutBorder"
    )
    val scale by animateFloatAsState(if (picked) 1f else 0.94f, label = "shortcutScale")
    Column(
        modifier.clip(RoundedCornerShape(20.dp)).clickable(onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Image(
                painterResource(def.iconRes), def.label,
                Modifier.size(62.dp).graphicsLayer { scaleX = scale; scaleY = scale; alpha = if (picked) 1f else 0.55f }
                    .clip(RoundedCornerShape(19.dp))
                    .border(if (picked) 2.5.dp else 1.dp, border, RoundedCornerShape(19.dp))
            )
            if (picked) {
                Box(
                    Modifier.size(22.dp).clip(CircleShape).background(BrandOrange)
                        .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Check, "Selected", tint = Color.White, modifier = Modifier.size(13.dp))
                }
            }
        }
        Text(
            def.label, fontSize = 11.5.sp, lineHeight = 14.sp, textAlign = TextAlign.Center, maxLines = 2,
            fontWeight = if (picked) FontWeight.Bold else FontWeight.Medium,
            color = if (picked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}
