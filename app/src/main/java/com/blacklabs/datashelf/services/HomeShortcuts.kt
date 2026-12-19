package com.blacklabs.datashelf.services

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.blacklabs.datashelf.MainActivity
import com.blacklabs.datashelf.R

/**
 * Puts a LinkBin feature or service on the phone's home screen (long-press → "Add to home screen").
 * Works from Android 7: on 8+ the launcher asks to place it, on 7 it is added straight away
 * (if the launcher supports shortcuts at all).
 */
object HomeShortcuts {
    const val ACTION = "com.blacklabs.datashelf.OPEN"
    const val EXTRA = "target"

    fun supported(ctx: Context): Boolean = ShortcutManagerCompat.isRequestPinShortcutSupported(ctx)

    /** target: "page:THEME", "tab:FILES", "web:https://…", "service:<id>", "action:add" */
    fun pin(ctx: Context, target: String, label: String, color: Long, icon: Bitmap? = null): Boolean {
        if (!supported(ctx)) return false
        val intent = Intent(ctx, MainActivity::class.java).setAction(ACTION).putExtra(EXTRA, target)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val shortcutIcon = when (target) {
            "page:CHATS" -> IconCompat.createWithResource(ctx, R.drawable.linksouls_logo)
            "action:add" -> IconCompat.createWithResource(ctx, R.drawable.ic_add_link)
            else -> IconCompat.createWithBitmap(badge(label, color, icon))
        }
        val info = ShortcutInfoCompat.Builder(ctx, "pin-" + target.hashCode())
            .setShortLabel(label.take(24))
            .setLongLabel(label)
            .setIcon(shortcutIcon)
            .setIntent(intent)
            .build()
        return try { ShortcutManagerCompat.requestPinShortcut(ctx, info, null) } catch (e: Exception) { false }
    }

    /** A round coloured badge with the first letter, or the service's own icon on white. */
    fun badge(label: String, color: Long, icon: Bitmap?): Bitmap {
        val size = 192
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        if (icon != null) {
            p.color = 0xFFFFFFFF.toInt()
            c.drawCircle(size / 2f, size / 2f, size / 2f, p)
            val inset = size * 0.2f
            c.drawBitmap(icon, null, android.graphics.RectF(inset, inset, size - inset, size - inset), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        } else {
            val col = color.toInt()
            val light = android.graphics.Color.argb(255,
                minOf(255, android.graphics.Color.red(col) + 50), minOf(255, android.graphics.Color.green(col) + 50), minOf(255, android.graphics.Color.blue(col) + 50))
            p.shader = LinearGradient(0f, 0f, size.toFloat(), size.toFloat(), light, col, Shader.TileMode.CLAMP)
            c.drawCircle(size / 2f, size / 2f, size / 2f, p)
            val t = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = 0xFFFFFFFF.toInt(); textSize = size * 0.46f; textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val letter = label.trim().firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "L"
            c.drawText(letter, size / 2f, size / 2f - (t.descent() + t.ascent()) / 2f, t)
        }
        return bmp
    }
}
