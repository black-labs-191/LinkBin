package com.blacklabs.linkbin

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.blacklabs.linkbin.ui.save.SaveToFolderHost
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.view.WindowManager
import android.widget.Toast
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.blacklabs.linkbin.data.SaveResult
import com.blacklabs.linkbin.data.UrlUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object QuickSaver {
    /** Saves the first link found in [text]; returns a short message for the user. */
    suspend fun saveText(app: LinkBinApp, text: String?, subject: String?): String {
        val url = UrlUtils.extractUrl(text) ?: return "No link found to save"
        val title = subject?.takeIf { it.isNotBlank() && UrlUtils.extractUrl(it) == null }
        return when (app.repo.saveUrl(url, title = title)) {
            is SaveResult.Added -> "Saved to LinkBin"
            is SaveResult.Duplicate -> "Already saved"
            SaveResult.Invalid -> "That doesn't look like a valid link"
        }
    }

    fun toast(app: LinkBinApp, msg: String) {
        app.appScope.launch {
            withContext(Dispatchers.Main) { Toast.makeText(app, msg, Toast.LENGTH_SHORT).show() }
        }
    }
}

/** Receives Share (ACTION_SEND) and Process-text, then asks which folder to save into. */
class ShareReceiverActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as LinkBinApp
        val i = intent
        val text: String? = when (i?.action) {
            Intent.ACTION_PROCESS_TEXT ->
                (i.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT) ?: i.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT_READONLY))?.toString()
            else -> i?.getStringExtra(Intent.EXTRA_TEXT)
        }
        val subject = i?.getStringExtra(Intent.EXTRA_SUBJECT) ?: i?.getStringExtra(Intent.EXTRA_TITLE)
        setContent { SaveToFolderHost(app, text.orEmpty(), subject.orEmpty()) { finish() } }
    }
}

/** Notification, tile and shortcut: reads the clipboard once the window has focus, then asks where to save. */
class QuickSaveActivity : ComponentActivity() {
    private var clip by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The notification / tile is meant to be usable straight from the lock screen.
        if (Build.VERSION.SDK_INT >= 27) setShowWhenLocked(true)
        else window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
        val app = application as LinkBinApp
        setContent {
            val text = clip
            if (text != null) SaveToFolderHost(app, text, "") { finish() }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus || clip != null) return
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val c = cm.primaryClip
        clip = if (c != null && c.itemCount > 0) c.getItemAt(0).coerceToText(this)?.toString().orEmpty() else ""
    }
}

open class SaveClipboardTile : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        qsTile?.let {
            it.state = Tile.STATE_INACTIVE
            it.label = getString(R.string.tile_label)
            it.updateTile()
        }
    }

    @Suppress("DEPRECATION")
    override fun onClick() {
        super.onClick()
        val i = Intent(this, QuickSaveActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            val pi = PendingIntent.getActivity(this, 0, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            startActivityAndCollapse(pi)
        } else {
            startActivityAndCollapse(i)
        }
    }
}

object QuickSaveNotification {
    private const val CHANNEL = "quick_save"
    private const val ID = 4242

    fun show(context: Context) {
        val nm = NotificationManagerCompat.from(context)
        if (!nm.areNotificationsEnabled()) return
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(CHANNEL, "Quick save", NotificationManager.IMPORTANCE_LOW)
            (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        }
        val i = Intent(context, QuickSaveActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pi = PendingIntent.getActivity(context, 1, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(context, CHANNEL)
            // The LinkBin chain link as a clean silhouette: this is the icon shown
            // at the top of the status bar (Android always tints it monochrome).
            .setSmallIcon(R.drawable.ic_stat_link)
            .setColor(0xFF0B7A75.toInt())
            .setSubText("LinkBin")
            // The full-colour LinkBin logo beside the text.
            .setLargeIcon(try { android.graphics.BitmapFactory.decodeResource(context.resources, R.drawable.linkbin_logo)?.let { source ->
                val side = (minOf(source.width, source.height) * .90f).toInt().coerceAtLeast(1)
                android.graphics.Bitmap.createBitmap(source, (source.width-side)/2, (source.height-side)/2, side, side)
            } } catch (e: Throwable) { null })
            .setContentTitle("Save a link to LinkBin")
            .setContentText("Copy a link, then tap to choose a folder and save")
            .setStyle(NotificationCompat.BigTextStyle()
                .setBigContentTitle("Save a link to LinkBin")
                .bigText("Copy a link anywhere, then tap here to choose a folder and save it to LinkBin."))
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(pi)
            .addAction(R.drawable.ic_stat_link, "Save copied link…", pi)
            .build()
        try {
            nm.notify(ID, n)
        } catch (e: SecurityException) {
            // notification permission not granted
        }
    }

    fun hide(context: Context) {
        NotificationManagerCompat.from(context).cancel(ID)
    }
}

object Opener {
    fun open(context: Context, url: String, mode: String): Boolean {
        return try {
            val uri = Uri.parse(url)
            if (mode == "tab") {
                val tab = CustomTabsIntent.Builder().setShowTitle(true).build()
                tab.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                tab.launchUrl(context, uri)
            } else {
                context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            true
        } catch (e: Exception) {
            false
        }
    }
}
