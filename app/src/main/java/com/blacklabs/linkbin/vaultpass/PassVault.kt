package com.blacklabs.linkbin.vaultpass

import android.content.Context
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.ByteBuffer
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** One extra label/value pair on a login (e.g. "PIN" → "1234", "Recovery email" → "…"). */
data class PassField(val label: String = "", val value: String = "", val secret: Boolean = false) {
    fun toJson(): JSONObject = JSONObject().put("k", label).put("v", value).put("s", secret)
    companion object {
        fun from(o: JSONObject) = PassField(o.optString("k"), o.optString("v"), o.optBoolean("s"))
    }
}

/** One saved password, note or 2FA code. */
data class PassItem(
    val id: String,
    val title: String,
    val username: String = "",
    val password: String = "",
    val url: String = "",
    /** Android app this login belongs to (for autofill), e.g. com.instagram.android */
    val app: String = "",
    val notes: String = "",
    val folder: String = "",
    /** 2FA: base32 secret, digits, period, algorithm (SHA1/SHA256/SHA512) */
    val totp: String = "",
    val digits: Int = 6,
    val period: Int = 30,
    val algo: String = "SHA1",
    val favorite: Boolean = false,
    val created: Long = System.currentTimeMillis(),
    val updated: Long = System.currentTimeMillis(),
    /** Optional extra fields. Added after the first release — old vault files simply have none. */
    val custom: List<PassField> = emptyList()
) {
    /** Web host of [url], or "" for app logins (Google exports those as androidapp://package). */
    val host: String get() = if (url.startsWith("androidapp://", true)) "" else try {
        Uri.parse(if (url.contains("://")) url else "https://$url").host?.removePrefix("www.")?.lowercase() ?: ""
    } catch (e: Exception) { "" }

    /** Android package this login belongs to, from [app] or an androidapp:// URL in older imports. */
    val appPackage: String get() = app.ifBlank {
        if (url.startsWith("androidapp://", true)) url.substringAfter("://").substringBefore('/').trim() else ""
    }

    fun toJson(): JSONObject = JSONObject().put("id", id).put("title", title).put("username", username).put("password", password).put("url", url)
        .put("app", app).put("notes", notes).put("folder", folder).put("totp", totp).put("digits", digits).put("period", period).put("algo", algo)
        .put("favorite", favorite).put("created", created).put("updated", updated)
        .put("custom", JSONArray().also { a -> custom.forEach { a.put(it.toJson()) } })

    companion object {
        fun from(o: JSONObject): PassItem {
            val fields = o.optJSONArray("custom")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it)?.let(PassField::from) } } ?: emptyList()
            return PassItem(
                o.optString("id"), o.optString("title"), o.optString("username"), o.optString("password"), o.optString("url"), o.optString("app"),
                o.optString("notes"), o.optString("folder"), o.optString("totp"), o.optInt("digits", 6), o.optInt("period", 30), o.optString("algo", "SHA1"),
                o.optBoolean("favorite"), o.optLong("created"), o.optLong("updated"), fields
            )
        }
    }
}

/**
 * The password vault: AES-256-GCM, with the key kept in the Android Keystore (it never leaves the
 * phone's secure hardware). For moving to a new phone, an extra copy can be locked with a
 * password only the user knows (PBKDF2 → AES-GCM), and that copy travels in LinkBin backups.
 */
object PassVault {
    private const val ALIAS = "linkbin_vault_key"
    private const val FILE = "vault/vault.bin"
    const val TRANSFER_FILE = "vault-transfer.lbv"

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build()
        )
        return gen.generateKey()
    }

    private fun seal(k: SecretKey, plain: ByteArray): ByteArray {
        val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE, k)
        val iv = c.iv; val body = c.doFinal(plain)
        return ByteBuffer.allocate(1 + iv.size + body.size).put(iv.size.toByte()).put(iv).put(body).array()
    }

    private fun open(k: SecretKey, data: ByteArray): ByteArray {
        val n = data[0].toInt()
        val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE, k, GCMParameterSpec(128, data, 1, n))
        return c.doFinal(data, 1 + n, data.size - 1 - n)
    }

    private fun file(ctx: Context) = File(ctx.filesDir, FILE)

    @Synchronized
    fun load(ctx: Context): List<PassItem> {
        val f = file(ctx)
        if (!f.exists()) return emptyList()
        return try {
            val a = JSONArray(String(open(key(), f.readBytes())))
            (0 until a.length()).map { PassItem.from(a.getJSONObject(it)) }
        } catch (e: Exception) { emptyList() }
    }

    /** True when the vault file exists but this phone's key can't open it (e.g. restored from another phone). */
    fun lockedFromOtherPhone(ctx: Context): Boolean = file(ctx).exists() && load(ctx).isEmpty() && file(ctx).length() > 40

    @Synchronized
    fun save(ctx: Context, items: List<PassItem>) {
        val a = JSONArray(); items.forEach { a.put(it.toJson()) }
        val f = file(ctx); f.parentFile?.mkdirs()
        val tmp = File(f.path + ".tmp"); tmp.writeBytes(seal(key(), a.toString().toByteArray())); tmp.renameTo(f)
        writeTransferCopy(ctx, a.toString())
    }

    // ---------------- custom folders
    // A login's folder lives in its own "folder" field (already in the vault format, so it
    // travels in backups and CSV). This small encrypted sidecar only remembers folders that
    // are currently empty, so creating a folder before filling it is not lost.

    private fun foldersFile(ctx: Context) = File(ctx.filesDir, "vault/folders.bin")

    @Synchronized
    fun loadFolders(ctx: Context): List<String> {
        val f = foldersFile(ctx)
        if (!f.exists()) return emptyList()
        return try {
            val a = JSONArray(String(open(key(), f.readBytes())))
            (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() }
        } catch (e: Exception) { emptyList() }
    }

    @Synchronized
    fun saveFolders(ctx: Context, folders: List<String>) {
        try {
            val a = JSONArray(); folders.distinct().forEach { a.put(it) }
            val f = foldersFile(ctx); f.parentFile?.mkdirs()
            val tmp = File(f.path + ".tmp"); tmp.writeBytes(seal(key(), a.toString().toByteArray())); tmp.renameTo(f)
        } catch (_: Exception) { }
    }

    // ---------------- moving to another phone

    private fun derive(password: CharArray, salt: ByteArray): SecretKey {
        val f = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1")
        return SecretKeySpec(f.generateSecret(PBEKeySpec(password, salt, 120_000, 256)).encoded, "AES")
    }

    private fun sp(ctx: Context) = ctx.getSharedPreferences("linkbin_vault", Context.MODE_PRIVATE)

    fun hasTransferPassword(ctx: Context) = sp(ctx).getString("tk", null) != null

    /** Remembers (locked by the Keystore) a key made from the user's transfer password, so copies update by themselves. */
    fun setTransferPassword(ctx: Context, password: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val k = derive(password.toCharArray(), salt).encoded
        sp(ctx).edit().putString("tk", Base64.encodeToString(seal(key(), k), Base64.NO_WRAP)).putString("ts", Base64.encodeToString(salt, Base64.NO_WRAP)).apply()
        save(ctx, load(ctx))
    }

    private fun writeTransferCopy(ctx: Context, json: String) {
        val tk = sp(ctx).getString("tk", null) ?: return
        val salt = Base64.decode(sp(ctx).getString("ts", "") ?: "", Base64.NO_WRAP)
        try {
            val k = SecretKeySpec(open(key(), Base64.decode(tk, Base64.NO_WRAP)), "AES")
            val body = seal(k, json.toByteArray())
            val out = File(ctx.filesDir, TRANSFER_FILE); out.parentFile?.mkdirs()
            out.writeBytes("LBV1".toByteArray() + byteArrayOf(salt.size.toByte()) + salt + body)
        } catch (_: Exception) { }
    }

    /** Opens a transfer copy (from a backup or a file) with the user's transfer password. */
    fun openTransfer(bytes: ByteArray, password: String): List<PassItem>? = try {
        if (String(bytes, 0, 4) != "LBV1") null else {
            val n = bytes[4].toInt(); val salt = bytes.copyOfRange(5, 5 + n)
            val k = derive(password.toCharArray(), salt)
            val a = JSONArray(String(open(k, bytes.copyOfRange(5 + n, bytes.size))))
            (0 until a.length()).map { PassItem.from(a.getJSONObject(it)) }
        }
    } catch (e: Exception) { null }

    fun transferBytes(ctx: Context): ByteArray? = File(ctx.filesDir, TRANSFER_FILE).takeIf { it.exists() }?.readBytes()

    // ---------------- 2FA codes (RFC 6238)

    private fun base32(s: String): ByteArray {
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
        val clean = s.uppercase().replace(" ", "").replace("-", "").trimEnd('=')
        val out = java.io.ByteArrayOutputStream()
        var buffer = 0; var bits = 0
        for (ch in clean) {
            val v = alphabet.indexOf(ch); if (v < 0) continue
            buffer = (buffer shl 5) or v; bits += 5
            if (bits >= 8) { out.write((buffer shr (bits - 8)) and 0xff); bits -= 8 }
        }
        return out.toByteArray()
    }

    fun code(item: PassItem, time: Long = System.currentTimeMillis()): String {
        if (item.totp.isBlank()) return ""
        return try {
            val counter = time / 1000 / item.period
            val algo = when (item.algo.uppercase()) { "SHA256" -> "HmacSHA256"; "SHA512" -> "HmacSHA512"; else -> "HmacSHA1" }
            val mac = Mac.getInstance(algo); mac.init(SecretKeySpec(base32(item.totp), algo))
            val h = mac.doFinal(ByteBuffer.allocate(8).putLong(counter).array())
            val o = h[h.size - 1].toInt() and 0xf
            val bin = ((h[o].toInt() and 0x7f) shl 24) or ((h[o + 1].toInt() and 0xff) shl 16) or ((h[o + 2].toInt() and 0xff) shl 8) or (h[o + 3].toInt() and 0xff)
            var m = 1; repeat(item.digits) { m *= 10 }
            (bin % m).toString().padStart(item.digits, '0')
        } catch (e: Exception) { "------" }
    }

    /** Reads an otpauth:// link (from a QR code). */
    fun fromOtpUri(uri: String): PassItem? = try {
        val u = Uri.parse(uri.trim())
        if (u.scheme != "otpauth") null else {
            val label = Uri.decode(u.path?.trimStart('/') ?: "")
            val issuer = u.getQueryParameter("issuer") ?: label.substringBefore(':', "")
            PassItem(
                id = "t" + System.nanoTime(), title = issuer.ifBlank { label }, username = label.substringAfter(':', label),
                totp = u.getQueryParameter("secret") ?: "", digits = u.getQueryParameter("digits")?.toIntOrNull() ?: 6,
                period = u.getQueryParameter("period")?.toIntOrNull() ?: 30, algo = u.getQueryParameter("algorithm") ?: "SHA1", folder = "2FA"
            )
        }
    } catch (e: Exception) { null }

    // ---------------- import / export

    /** Reads a CSV from Google Password Manager, Chrome, Samsung Pass, Bitwarden, 1Password, LastPass, Firefox… */
    fun importCsv(text: String): List<PassItem> {
        val rows = parseCsv(text)
        if (rows.isEmpty()) return emptyList()
        val head = rows[0].map { it.trim().lowercase() }
        fun col(vararg names: String) = names.firstNotNullOfOrNull { n -> head.indexOf(n).takeIf { it >= 0 } } ?: -1
        val cName = col("name", "title", "account"); val cUrl = col("url", "login_uri", "website", "origin_url", "hostname")
        val cUser = col("username", "login_username", "login", "email", "user"); val cPass = col("password", "login_password")
        val cNote = col("note", "notes", "extra", "comments"); val cTotp = col("login_totp", "totp", "otp", "otpauth")
        val cFolder = col("folder", "grouping", "group"); val cApp = col("app", "android_app", "package")
        val cCustom = col("custom", "custom_fields", "fields")
        return rows.drop(1).mapIndexedNotNull { index, r ->
            fun g(i: Int) = if (i in r.indices) r[i].trim() else ""
            val pass = g(cPass); val user = g(cUser); var url = g(cUrl); var app = g(cApp)
            if (pass.isBlank() && user.isBlank()) return@mapIndexedNotNull null
            // Google exports app logins with an androidapp://package URL instead of a website.
            if (url.startsWith("androidapp://", true)) {
                if (app.isBlank()) app = url.substringAfter("://").substringBefore('/').trim()
                url = ""
            }
            val totpRaw = g(cTotp)
            val otp = if (totpRaw.startsWith("otpauth")) fromOtpUri(totpRaw) else null
            val fields = try {
                val a = JSONArray(g(cCustom)); (0 until a.length()).mapNotNull { a.optJSONObject(it)?.let(PassField::from) }
            } catch (e: Exception) { emptyList() }
            PassItem(
                id = "p" + System.nanoTime() + "_" + index,
                title = g(cName).ifBlank { try { Uri.parse(url).host?.removePrefix("www.") ?: url } catch (e: Exception) { url } }
                    .ifBlank { PassGroups.appName(app) },
                username = user, password = pass, url = url, app = app, notes = g(cNote),
                // No folder in the file → no folder here; the screen groups by site/app instead.
                // (Older imports were stamped "Imported"; grouping ignores that legacy label.)
                folder = g(cFolder).takeUnless { PassGroups.isLegacyFolder(it) } ?: "",
                totp = otp?.totp ?: totpRaw.takeIf { !it.startsWith("otpauth") } ?: "",
                custom = fields
            )
        }
    }

    fun exportCsv(items: List<PassItem>): String {
        fun q(s: String) = "\"" + s.replace("\"", "\"\"") + "\""
        return "name,url,username,password,note,folder,totp,app,custom\n" + items.joinToString("\n") { p ->
            val url = p.url.ifBlank { if (p.appPackage.isNotBlank()) "androidapp://" + p.appPackage else "" }
            val fields = JSONArray().also { a -> p.custom.forEach { a.put(it.toJson()) } }.toString()
            listOf(p.title, url, p.username, p.password, p.notes, p.folder, p.totp, p.appPackage, fields).joinToString(",") { v -> q(v) }
        }
    }

    private fun parseCsv(text: String): List<List<String>> {
        val rows = ArrayList<List<String>>(); var row = ArrayList<String>(); val cell = StringBuilder(); var q = false; var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                q && c == '"' && i + 1 < text.length && text[i + 1] == '"' -> { cell.append('"'); i++ }
                c == '"' -> q = !q
                !q && c == ',' -> { row.add(cell.toString()); cell.clear() }
                !q && (c == '\n' || c == '\r') -> { if (c == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++; row.add(cell.toString()); cell.clear(); if (row.any { it.isNotBlank() }) rows.add(row); row = ArrayList() }
                else -> cell.append(c)
            }
            i++
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) { row.add(cell.toString()); if (row.any { it.isNotBlank() }) rows.add(row) }
        return rows
    }

    // ---------------- helpers

    fun generate(length: Int, upper: Boolean, digits: Boolean, symbols: Boolean): String {
        val pool = StringBuilder("abcdefghijkmnopqrstuvwxyz")
        if (upper) pool.append("ABCDEFGHJKLMNPQRSTUVWXYZ"); if (digits) pool.append("23456789"); if (symbols) pool.append("!@#$%^&*-_=+?")
        val r = SecureRandom()
        return (1..length.coerceIn(6, 64)).map { pool[r.nextInt(pool.length)] }.joinToString("")
    }

    /** 0 weak … 4 very strong */
    fun strength(p: String): Int {
        var s = 0
        if (p.length >= 8) s++; if (p.length >= 12) s++
        if (p.any { it.isUpperCase() } && p.any { it.isLowerCase() }) s++
        if (p.any { it.isDigit() } && p.any { !it.isLetterOrDigit() }) s++
        return s.coerceAtMost(4)
    }
}
