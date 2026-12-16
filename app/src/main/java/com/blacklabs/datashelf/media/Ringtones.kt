package com.blacklabs.datashelf.media

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import java.io.File

/**
 * Makes a song from LinkBin a ringtone, notification or alarm sound.
 * The sound is copied into the phone's Ringtones / Notifications / Alarms folder, so it also shows
 * up in every app's own sound picker (WhatsApp, Telegram, Messages…).
 */
object Ringtones {
    enum class Kind(val label: String, val type: Int, val dir: String) {
        RINGTONE("Ringtone", RingtoneManager.TYPE_RINGTONE, Environment.DIRECTORY_RINGTONES),
        NOTIFICATION("Notification sound", RingtoneManager.TYPE_NOTIFICATION, Environment.DIRECTORY_NOTIFICATIONS),
        ALARM("Alarm sound", RingtoneManager.TYPE_ALARM, Environment.DIRECTORY_ALARMS)
    }

    /** Android 6+ asks once for "Modify system settings" before the default sound can change. */
    fun canSetDefault(ctx: Context): Boolean = Build.VERSION.SDK_INT < 23 || Settings.System.canWrite(ctx)

    fun askSettingsPermission(ctx: Context) {
        try {
            ctx.startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) { }
    }

    /** Android 7–9 need storage permission to write into the shared sound folders. */
    fun needsStoragePermission(): Boolean = Build.VERSION.SDK_INT < 29

    /** Copies the song into the right sound folder and returns its address in the phone's media list. */
    fun publish(ctx: Context, file: File, title: String, kind: Kind): Uri? {
        val mime = when (file.extension.lowercase()) { "mp3" -> "audio/mpeg"; "ogg" -> "audio/ogg"; "wav" -> "audio/wav"; "m4a", "aac" -> "audio/mp4"; "flac" -> "audio/flac"; else -> "audio/*" }
        val name = title.ifBlank { file.nameWithoutExtension } + "." + file.extension.ifBlank { "mp3" }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.TITLE, title.ifBlank { file.nameWithoutExtension })
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.Audio.AudioColumns.IS_RINGTONE, kind == Kind.RINGTONE)
            put(MediaStore.Audio.AudioColumns.IS_NOTIFICATION, kind == Kind.NOTIFICATION)
            put(MediaStore.Audio.AudioColumns.IS_ALARM, kind == Kind.ALARM)
            put(MediaStore.Audio.AudioColumns.IS_MUSIC, false)
        }
        val resolver = ctx.contentResolver
        return try {
            if (Build.VERSION.SDK_INT >= 29) {
                values.put(MediaStore.MediaColumns.RELATIVE_PATH, kind.dir + "/LinkBin")
                values.put(MediaStore.MediaColumns.IS_PENDING, 1)
                val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values) ?: return null
                resolver.openOutputStream(uri)?.use { o -> file.inputStream().use { it.copyTo(o) } }
                resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
                uri
            } else {
                @Suppress("DEPRECATION")
                val dir = File(Environment.getExternalStoragePublicDirectory(kind.dir), "LinkBin").apply { mkdirs() }
                val out = File(dir, name)
                file.copyTo(out, overwrite = true)
                @Suppress("DEPRECATION")
                values.put(MediaStore.MediaColumns.DATA, out.absolutePath)
                @Suppress("DEPRECATION")
                resolver.delete(MediaStore.Audio.Media.getContentUriForPath(out.absolutePath) ?: MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    MediaStore.MediaColumns.DATA + "=?", arrayOf(out.absolutePath))
                resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
            }
        } catch (e: Exception) { null }
    }

    /** Makes it the phone's default ringtone / notification / alarm. */
    fun setDefault(ctx: Context, uri: Uri, kind: Kind): Boolean = try {
        RingtoneManager.setActualDefaultRingtoneUri(ctx, kind.type, uri); true
    } catch (e: Exception) { false }

    /** Opens another app's sound settings (Android 8+), or the app itself, to pick the new sound there. */
    fun openAppSoundSettings(ctx: Context, pkg: String) {
        val i = if (Build.VERSION.SDK_INT >= 26)
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, pkg)
        else ctx.packageManager.getLaunchIntentForPackage(pkg)
        try { ctx.startActivity(i?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e: Exception) {
            try { ctx.packageManager.getLaunchIntentForPackage(pkg)?.let { ctx.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } } catch (_: Exception) { }
        }
    }

    /** Messaging apps people usually want a custom tone for (only the installed ones are shown). */
    val apps = listOf(
        "com.whatsapp" to "WhatsApp", "com.whatsapp.w4b" to "WhatsApp Business", "org.telegram.messenger" to "Telegram",
        "com.facebook.orca" to "Messenger", "com.instagram.android" to "Instagram", "com.google.android.apps.messaging" to "Messages",
        "com.samsung.android.messaging" to "Samsung Messages", "com.google.android.gm" to "Gmail", "com.snapchat.android" to "Snapchat",
        "com.viber.voip" to "Viber", "com.imo.android.imoim" to "imo", "com.Slack" to "Slack"
    )
}
