package com.blacklabs.datashelf.chat

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.Blob
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

data class ChatUser(val uid: String, val name: String, val email: String, val photo: String, val code: String)

data class Chat(
    val id: String,
    val members: List<String>,
    val names: Map<String, String>,
    val photos: Map<String, String>,
    val group: Boolean,
    val title: String,
    val lastText: String,
    val lastFrom: String,
    val lastAt: Long,
    val read: Map<String, Long>
) {
    fun titleFor(me: String): String = if (group) title.ifBlank { "Group" } else names.entries.firstOrNull { it.key != me }?.value ?: title.ifBlank { "Chat" }
    fun photoFor(me: String): String = if (group) "" else photos.entries.firstOrNull { it.key != me }?.value ?: ""
    fun unread(me: String): Boolean = lastFrom.isNotBlank() && lastFrom != me && lastAt > (read[me] ?: 0L)
}

data class Message(
    val id: String,
    val from: String,
    val fromName: String,
    val kind: String,          // text · link · image · file · folder
    val text: String,
    val url: String,
    val fileName: String,
    val fileSize: Long,
    val mime: String,
    val parts: Int,
    val uploading: Boolean,
    val at: Long,
    val deleted: Boolean
)

/**
 * Chat on the free Firebase plan: everything lives in Firestore.
 *   users/{uid}                          profile, email (lowercase) and friend code for finding people
 *   chats/{id}                           members, names, last message, read times
 *   chats/{id}/messages/{mid}            one message
 *   chats/{id}/messages/{mid}/parts/{n}  pieces of an attached file (≤ 700 KB each, up to 15 MB)
 */
object ChatRepo {
    const val MAX_FILE = 15L * 1024 * 1024
    private const val PART = 700 * 1024

    fun db(): FirebaseFirestore? = try { FirebaseFirestore.getInstance() } catch (e: Throwable) { null }

    fun uid(): String? = try { FirebaseAuth.getInstance().currentUser?.uid } catch (e: Throwable) { null }

    /** A short code others can type to find you (no email needed). */
    fun codeFor(uid: String): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        var h = uid.hashCode().toLong() and 0xffffffffL
        val sb = StringBuilder()
        repeat(7) { sb.append(chars[(h % chars.length).toInt()]); h /= chars.length; if (h == 0L) h = uid.length * 7919L + sb.length }
        return sb.toString()
    }

    /** You, built on the phone (works even before Firestore answers). */
    fun localMe(name: String): ChatUser? {
        val u = try { FirebaseAuth.getInstance().currentUser } catch (e: Throwable) { null } ?: return null
        return ChatUser(u.uid, name.ifBlank { u.displayName ?: "LinkBin user" }, u.email ?: "", u.photoUrl?.toString() ?: "", codeFor(u.uid))
    }

    /** Tests the connection: null = all good, otherwise what to fix. */
    private const val NEED_RULES = "Firestore is created, but the chat rules are missing or old. Tap Copy rules, then in Firebase console open Firestore Database → Rules, paste them over everything and tap Publish. Then tap Check again."

    /** The Firebase project this build talks to (from google-services.json). */
    fun projectId(): String? = try { com.google.firebase.FirebaseApp.getInstance().options.projectId } catch (e: Throwable) { null }

    /** Opens straight on this project's Firestore page. */
    fun consoleUrl(): String = projectId()?.let { "https://console.firebase.google.com/project/$it/firestore" } ?: "https://console.firebase.google.com"

    /**
     * Checks that chat can reach Firestore. "The client is offline" from Firebase usually means the
     * database was never created (or its API is off), so when that happens we ask Firestore's web
     * address directly and turn the answer into plain steps.
     */
    suspend fun check(): String? {
        val d = db() ?: return "Firebase is not set up in this build (google-services.json missing)."
        val id = uid() ?: return "Sign in first (Account → Sign in), then open Chat again."
        try { d.enableNetwork().await() } catch (_: Exception) { }
        val err: String = try {
            kotlinx.coroutines.withTimeout(12_000) {
                d.collection("users").document(id).get(com.google.firebase.firestore.Source.SERVER).await()
            }
            return null
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) { "timeout" } catch (e: Exception) { e.message ?: "error" }
        if (err.contains("PERMISSION_DENIED", true) || err.contains("insufficient permissions", true)) return NEED_RULES
        if (err.contains("does not exist", true)) return noDatabase()
        return diagnose() ?: if (err == "timeout") "No answer from Firestore after 12 seconds. Check the internet and tap Check again." else err
    }

    private fun noDatabase(): String {
        val p = projectId() ?: "your project"
        return "The chat database is not created yet in Firebase project \"$p\".\n\n" +
            "1. Tap Open Firebase (sign in with the Google account that owns the project).\n" +
            "2. Build → Firestore Database → Create database.\n" +
            "3. Pick a location near you (for Pakistan: asia-south1, Mumbai) → Start in production mode → Create.\n" +
            "4. Open the Rules tab, paste the rules (Copy rules button here) → Publish.\n" +
            "5. Come back and tap Check again."
    }

    private suspend fun diagnose(): String? = withContext(Dispatchers.IO) {
        val o = try { com.google.firebase.FirebaseApp.getInstance().options } catch (e: Throwable) { return@withContext null }
        val project = o.projectId ?: return@withContext null
        val url = "https://firestore.googleapis.com/v1/projects/$project/databases/(default)/documents/linkbin_check/ping?key=" + o.apiKey
        try {
            val c = (java.net.URL(url).openConnection() as java.net.HttpURLConnection).apply { connectTimeout = 10_000; readTimeout = 10_000 }
            val code = c.responseCode
            val body = try { (if (code >= 400) c.errorStream else c.inputStream)?.bufferedReader()?.readText() ?: "" } catch (e: Exception) { "" }
            c.disconnect()
            when {
                body.contains("does not exist for project", true) || body.contains("datastore/setup", true) -> noDatabase()
                body.contains("SERVICE_DISABLED", true) || body.contains("has not been used in project", true) || body.contains("API has not been", true) ->
                    "The Cloud Firestore API is turned off for project \"$project\". Tap Open Firebase → Build → Firestore Database (creating the database turns it on), then tap Check again."
                body.contains("API key not valid", true) || body.contains("API_KEY_INVALID", true) ->
                    "The Firebase key in this app doesn't match project \"$project\". Download google-services.json again from Firebase → Project settings, put it in the build, and rebuild."
                body.contains("API_KEY_ANDROID_APP_BLOCKED", true) || body.contains("are blocked", true) -> null
                code == 403 || code == 404 || code == 200 ->
                    "Your chat database exists and answers. If you haven't pasted the rules yet, tap Copy rules and publish them in Firestore Database → Rules. If you have, the phone's connection to Firestore is being blocked: turn off any VPN, ad-blocker or Private DNS, switch between Wi-Fi and mobile data, then tap Check again."
                else -> null
            }
        } catch (e: java.io.IOException) {
            "This phone can't reach Google's servers right now. Check the internet (and any VPN or Private DNS), then tap Check again."
        }
    }

    suspend fun ensureProfile(name: String, photo: String) {
        val d = db() ?: return
        val u = FirebaseAuth.getInstance().currentUser ?: return
        d.collection("users").document(u.uid).set(
            mapOf(
                "name" to name.ifBlank { u.displayName ?: "LinkBin user" },
                "email" to (u.email ?: ""), "emailLower" to (u.email ?: "").lowercase(),
                "photo" to photo.ifBlank { u.photoUrl?.toString() ?: "" },
                "code" to codeFor(u.uid), "seen" to FieldValue.serverTimestamp()
            ), SetOptions.merge()
        ).await()
    }

    private fun user(d: DocumentSnapshot) = ChatUser(
        d.id, d.getString("name") ?: "LinkBin user", d.getString("email") ?: "", d.getString("photo") ?: "", d.getString("code") ?: ""
    )

    /** Finds a person by email or friend code. */
    suspend fun find(query: String): ChatUser? {
        val d = db() ?: return null
        val q = query.trim()
        val snap = if (q.contains('@')) d.collection("users").whereEqualTo("emailLower", q.lowercase()).limit(1).get().await()
        else d.collection("users").whereEqualTo("code", q.uppercase().replace(" ", "")).limit(1).get().await()
        return snap.documents.firstOrNull()?.let { user(it) }
    }

    suspend fun me(): ChatUser? {
        val d = db() ?: return null
        val id = uid() ?: return null
        return try { user(d.collection("users").document(id).get().await()) } catch (e: Exception) { null }
    }

    /** Opens (or creates) the one-to-one chat with [other]. */
    suspend fun openDirect(meUser: ChatUser, other: ChatUser): String {
        val d = db() ?: throw IllegalStateException("no firebase")
        val id = listOf(meUser.uid, other.uid).sorted().joinToString("_")
        d.collection("chats").document(id).set(
            mapOf(
                "members" to listOf(meUser.uid, other.uid).sorted(),
                "names" to mapOf(meUser.uid to meUser.name, other.uid to other.name),
                "photos" to mapOf(meUser.uid to meUser.photo, other.uid to other.photo),
                "group" to false
            ), SetOptions.merge()
        ).await()
        return id
    }

    suspend fun createGroup(meUser: ChatUser, title: String, others: List<ChatUser>): String {
        val d = db() ?: throw IllegalStateException("no firebase")
        val all = (others + meUser).distinctBy { it.uid }
        val ref = d.collection("chats").document()
        ref.set(
            mapOf(
                "members" to all.map { it.uid }, "names" to all.associate { it.uid to it.name }, "photos" to all.associate { it.uid to it.photo },
                "group" to true, "title" to title.ifBlank { "Group" }, "lastText" to "${meUser.name} made the group", "lastFrom" to meUser.uid,
                "lastAt" to System.currentTimeMillis()
            )
        ).await()
        return ref.id
    }

    private fun chat(d: DocumentSnapshot): Chat {
        @Suppress("UNCHECKED_CAST")
        fun map(k: String) = (d.get(k) as? Map<String, Any?>) ?: emptyMap()
        @Suppress("UNCHECKED_CAST")
        val members = (d.get("members") as? List<String>) ?: emptyList()
        return Chat(
            d.id, members, map("names").mapValues { it.value?.toString() ?: "" }, map("photos").mapValues { it.value?.toString() ?: "" },
            d.getBoolean("group") ?: false, d.getString("title") ?: "", d.getString("lastText") ?: "", d.getString("lastFrom") ?: "",
            d.getLong("lastAt") ?: 0L, map("read").mapValues { (it.value as? Number)?.toLong() ?: 0L }
        )
    }

    fun listenChats(onChange: (List<Chat>) -> Unit, onError: (String) -> Unit): ListenerRegistration? {
        val d = db() ?: return null
        val me = uid() ?: return null
        return d.collection("chats").whereArrayContains("members", me).addSnapshotListener { s, e ->
            if (e != null) { onError(e.message ?: "error"); return@addSnapshotListener }
            onChange(s?.documents?.map { chat(it) }?.sortedByDescending { it.lastAt } ?: emptyList())
        }
    }

    suspend fun chatsOnce(): List<Chat> {
        val d = db() ?: return emptyList()
        val me = uid() ?: return emptyList()
        return d.collection("chats").whereArrayContains("members", me).get().await().documents.map { chat(it) }
    }

    private fun message(d: DocumentSnapshot) = Message(
        d.id, d.getString("from") ?: "", d.getString("fromName") ?: "", d.getString("kind") ?: "text", d.getString("text") ?: "",
        d.getString("url") ?: "", d.getString("fileName") ?: "", d.getLong("fileSize") ?: 0L, d.getString("mime") ?: "",
        (d.getLong("parts") ?: 0L).toInt(), d.getBoolean("uploading") ?: false, d.getLong("at") ?: 0L, d.getBoolean("deleted") ?: false
    )

    fun listenMessages(chatId: String, onChange: (List<Message>) -> Unit, onError: (String) -> Unit): ListenerRegistration? {
        val d = db() ?: return null
        return d.collection("chats").document(chatId).collection("messages").orderBy("at", Query.Direction.ASCENDING).limitToLast(400)
            .addSnapshotListener { s, e ->
                if (e != null) { onError(e.message ?: "error"); return@addSnapshotListener }
                onChange(s?.documents?.map { message(it) } ?: emptyList())
            }
    }

    private suspend fun touch(chatId: String, me: ChatUser, preview: String, at: Long) {
        db()?.collection("chats")?.document(chatId)?.update(
            mapOf("lastText" to preview.take(120), "lastFrom" to me.uid, "lastAt" to at, "read.${me.uid}" to at)
        )?.await()
    }

    suspend fun send(chatId: String, me: ChatUser, kind: String, text: String, url: String = "") {
        val d = db() ?: return
        val at = System.currentTimeMillis()
        d.collection("chats").document(chatId).collection("messages").add(
            mapOf("from" to me.uid, "fromName" to me.name, "kind" to kind, "text" to text, "url" to url, "at" to at)
        ).await()
        touch(chatId, me, if (kind == "link") "🔗 " + text.ifBlank { url } else text, at)
    }

    /** Shrinks big photos before sending, so they arrive fast and stay small. */
    private fun shrinkImage(f: File): ByteArray? = try {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, o)
        var sample = 1
        while (o.outWidth / sample > 2200 || o.outHeight / sample > 2200) sample *= 2
        val bmp = BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample })
        ByteArrayOutputStream().use { out -> bmp.compress(Bitmap.CompressFormat.JPEG, 82, out); bmp.recycle(); out.toByteArray() }
    } catch (e: Throwable) { null }

    /** Sends a file in pieces. Photos are shrunk; anything bigger than 15 MB is refused. */
    suspend fun sendFile(chatId: String, me: ChatUser, file: File, name: String, mime: String, progress: (Float) -> Unit): Boolean = withContext(Dispatchers.IO) {
        val d = db() ?: return@withContext false
        val image = mime.startsWith("image/") && !mime.contains("gif")
        val bytes = (if (image && file.length() > 600 * 1024) shrinkImage(file) else null) ?: run {
            if (file.length() > MAX_FILE) return@withContext false
            file.readBytes()
        }
        val parts = (bytes.size + PART - 1) / PART
        val at = System.currentTimeMillis()
        val msg = d.collection("chats").document(chatId).collection("messages").document()
        msg.set(
            mapOf(
                "from" to me.uid, "fromName" to me.name, "kind" to if (image) "image" else "file", "text" to "",
                "fileName" to if (image && !name.endsWith(".jpg", true)) name.substringBeforeLast('.') + ".jpg" else name,
                "fileSize" to bytes.size.toLong(), "mime" to if (image) "image/jpeg" else mime, "parts" to parts, "uploading" to true, "at" to at
            )
        ).await()
        for (i in 0 until parts) {
            val chunk = bytes.copyOfRange(i * PART, minOf(bytes.size, (i + 1) * PART))
            msg.collection("parts").document(String.format("%05d", i)).set(mapOf("data" to Blob.fromBytes(chunk))).await()
            progress((i + 1f) / parts)
        }
        msg.update("uploading", false).await()
        touch(chatId, me, if (image) "📷 Photo" else "📎 $name", at)
        true
    }

    /** Downloads an attachment to [out] (kept in a cache so it is fetched once). */
    suspend fun download(ctx: Context, chatId: String, m: Message): File? = withContext(Dispatchers.IO) {
        val out = File(ctx.cacheDir, "chat/${m.id}_${m.fileName.replace('/', '_')}")
        if (out.exists() && out.length() == m.fileSize) return@withContext out
        val d = db() ?: return@withContext null
        try {
            val snap = d.collection("chats").document(chatId).collection("messages").document(m.id).collection("parts").get().await()
            out.parentFile?.mkdirs()
            out.outputStream().use { o -> snap.documents.sortedBy { it.id }.forEach { p -> p.getBlob("data")?.toBytes()?.let { o.write(it) } } }
            out
        } catch (e: Exception) { null }
    }

    suspend fun markRead(chatId: String) {
        val me = uid() ?: return
        try { db()?.collection("chats")?.document(chatId)?.update("read.$me", System.currentTimeMillis())?.await() } catch (_: Exception) { }
    }

    suspend fun deleteMessage(chatId: String, m: Message) {
        val d = db() ?: return
        val ref = d.collection("chats").document(chatId).collection("messages").document(m.id)
        try {
            if (m.parts > 0) ref.collection("parts").get().await().documents.forEach { it.reference.delete().await() }
            ref.update(mapOf("deleted" to true, "text" to "", "url" to "", "parts" to 0)).await()
        } catch (_: Exception) { }
    }

    suspend fun leave(chatId: String) {
        val me = uid() ?: return
        try { db()?.collection("chats")?.document(chatId)?.update("members", FieldValue.arrayRemove(me))?.await() } catch (_: Exception) { }
    }

    /** Security rules to paste in Firebase console → Firestore Database → Rules. */
    val RULES = """rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    match /users/{uid} {
      allow read: if request.auth != null;
      allow write: if request.auth != null && request.auth.uid == uid;
    }
    match /chats/{chatId} {
      function isMember() { return request.auth != null && request.auth.uid in get(/databases/$(database)/documents/chats/$(chatId)).data.members; }
      allow read, update: if request.auth != null && request.auth.uid in resource.data.members;
      allow create: if request.auth != null && request.auth.uid in request.resource.data.members;
      match /messages/{m} {
        allow read: if isMember();
        allow create: if isMember() && request.resource.data.from == request.auth.uid;
        allow update, delete: if isMember() && resource.data.from == request.auth.uid;
        match /parts/{p} {
          allow read: if isMember();
          allow create, delete: if isMember() && get(/databases/$(database)/documents/chats/$(chatId)/messages/$(m)).data.from == request.auth.uid;
        }
      }
    }
  }
}"""
}
