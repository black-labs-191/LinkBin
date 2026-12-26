package com.blacklabs.linkbin.chat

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

data class ChatUser(
    val uid: String, val name: String, val email: String, val photo: String, val code: String,
    val about: String = "", val username: String = "", val statusEmoji: String = "",
    val lastSeenAt: Long = 0L, val onlineUntil: Long = 0L,
    val hideLastSeen: Boolean = false, val hidePhoto: Boolean = false, val hideAbout: Boolean = false,
    val receiptsOff: Boolean = false, val groupAdd: String = "everyone"
) {
    val online: Boolean get() = onlineUntil > System.currentTimeMillis()
}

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
    val read: Map<String, Long>,
    // LinkSouls additions (all optional in Firestore; old documents simply lack them)
    val channel: Boolean = false,
    val description: String = "",
    val photo: String = "",
    val admins: List<String> = emptyList(),
    val createdBy: String = "",
    val delivered: Map<String, Long> = emptyMap(),
    val typing: Map<String, Long> = emptyMap(),
    val pinnedMsgId: String = "",
    val pinnedText: String = "",
    val sendPolicy: String = "all",       // all · admins
    val editInfoPolicy: String = "admins", // all · admins
    val inviteCode: String = "",
    val disappearSecs: Long = 0L,
    val lastMentions: List<String> = emptyList()
) {
    fun titleFor(me: String): String = when {
        channel -> title.ifBlank { "Channel" }
        group -> title.ifBlank { "Group" }
        else -> names.entries.firstOrNull { it.key != me }?.value ?: title.ifBlank { "LinkSouls" }
    }
    fun photoFor(me: String): String = if (group || channel) photo else photos.entries.firstOrNull { it.key != me }?.value ?: ""
    fun unread(me: String): Boolean = lastFrom.isNotBlank() && lastFrom != me && lastAt > (read[me] ?: 0L)
    fun isAdmin(me: String): Boolean = admins.isEmpty() || me in admins || createdBy == me
    fun canPost(me: String): Boolean = when {
        channel -> me in admins || createdBy == me || admins.isEmpty()
        group && sendPolicy == "admins" -> isAdmin(me)
        else -> true
    }
    fun otherUid(me: String): String = members.firstOrNull { it != me } ?: ""
}

data class Message(
    val id: String,
    val from: String,
    val fromName: String,
    val kind: String,          // text · link · image · file · folder · voice · sticker · video
    val text: String,
    val url: String,
    val fileName: String,
    val fileSize: Long,
    val mime: String,
    val parts: Int,
    val uploading: Boolean,
    val at: Long,
    val deleted: Boolean,
    // LinkSouls additions (optional fields)
    val replyToId: String = "",
    val replyText: String = "",
    val replyFrom: String = "",
    val reactions: Map<String, String> = emptyMap(),
    val editedAt: Long = 0L,
    val deletedFor: List<String> = emptyList(),
    val forwarded: Boolean = false,
    val mentions: List<String> = emptyList(),
    val durationMs: Long = 0L,
    val waveform: String = "",
    val views: Long = 0L,
    val disappearAt: Long = 0L
)

data class SoulStatus(val uid: String, val name: String, val photo: String, val text: String, val at: Long, val expiresAt: Long)

/**
 * LinkSouls on the free Firebase plan: everything lives in Firestore.
 *   users/{uid}                          profile, email (lowercase), Soul ID, about, privacy, presence
 *   usernames/{name}                     @username uniqueness claim -> {uid}
 *   status/{uid}                         24-hour text status
 *   codes/{code}                         group/channel invite code -> {chatId, title, kind, owner}
 *   reports/{id}                         user reports
 *   chats/{id}                           members, names, last message, read/delivered times, typing, settings
 *   chats/{id}/messages/{mid}            one message (reactions/reply/edit fields are optional)
 *   chats/{id}/messages/{mid}/parts/{n}  pieces of an attached file (≤ 700 KB each, up to 15 MB)
 * Channels are chats with channel=true (members = subscribers, only admins post).
 * Old documents keep working: every new field is optional and read with a default.
 */
object ChatRepo {
    const val MAX_FILE = 15L * 1024 * 1024
    private const val PART = 700 * 1024

    fun db(): FirebaseFirestore? = try { FirebaseFirestore.getInstance() } catch (e: Throwable) { null }

    fun uid(): String? = try { FirebaseAuth.getInstance().currentUser?.uid } catch (e: Throwable) { null }

    /** Soul ID: a short code others can type to find you (no phone number or email needed). */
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

    private const val NEED_RULES = "Firestore is created, but the LinkSouls rules are missing or old. Tap Copy rules, then in Firebase console open Firestore Database → Rules, paste them over everything and tap Publish. Then tap Check again."

    /** The Firebase project this build talks to (from google-services.json). */
    fun projectId(): String? = try { com.google.firebase.FirebaseApp.getInstance().options.projectId } catch (e: Throwable) { null }

    /** Opens straight on this project's Firestore page. */
    fun consoleUrl(): String = projectId()?.let { "https://console.firebase.google.com/project/$it/firestore" } ?: "https://console.firebase.google.com"

    /**
     * Checks that LinkSouls can reach Firestore. "The client is offline" from Firebase usually means the
     * database was never created (or its API is off), so when that happens we ask Firestore's web
     * address directly and turn the answer into plain steps.
     */
    suspend fun check(): String? {
        val d = db() ?: return "Firebase is not set up in this build (google-services.json missing)."
        val id = uid() ?: return "Sign in first (Account → Sign in), then open LinkSouls again."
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
        return "The LinkSouls database is not created yet in Firebase project \"$p\".\n\n" +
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
                    "Your LinkSouls database exists and answers. If you haven't pasted the rules yet, tap Copy rules and publish them in Firestore Database → Rules. If you have, the phone's connection to Firestore is being blocked: turn off any VPN, ad-blocker or Private DNS, switch between Wi-Fi and mobile data, then tap Check again."
                else -> null
            }
        } catch (e: java.io.IOException) {
            "This phone can't reach Google's servers right now. Check the internet (and any VPN or Private DNS), then tap Check again."
        }
    }

    suspend fun ensureProfile(name: String, photo: String) {
        val d = db() ?: return
        val u = FirebaseAuth.getInstance().currentUser ?: return
        val fields = mutableMapOf<String, Any>(
            "name" to name.ifBlank { u.displayName ?: "LinkBin user" },
            "email" to (u.email ?: ""), "emailLower" to (u.email ?: "").lowercase(),
            "code" to codeFor(u.uid), "seen" to FieldValue.serverTimestamp()
        )
        // Only write a photo when we have one, so a custom LinkSouls photo is never wiped by a blank.
        val p = photo.ifBlank { u.photoUrl?.toString() ?: "" }
        if (p.isNotBlank()) fields["photo"] = p
        d.collection("users").document(u.uid).set(fields, SetOptions.merge()).await()
    }

    /** Profile fields: display name, about/bio, status emoji and photo ("b64:…" for an uploaded photo, "" removes). */
    suspend fun updateProfile(name: String?, about: String?, statusEmoji: String?, photo: String?) {
        val d = db() ?: return
        val id = uid() ?: return
        val f = mutableMapOf<String, Any>()
        if (name != null) f["name"] = name
        if (about != null) f["about"] = about.take(160)
        if (statusEmoji != null) f["statusEmoji"] = statusEmoji.take(8)
        if (photo != null) f["photo"] = photo
        if (f.isNotEmpty()) d.collection("users").document(id).set(f, SetOptions.merge()).await()
    }

    suspend fun setPrivacy(hideLastSeen: Boolean, hidePhoto: Boolean, hideAbout: Boolean, receiptsOff: Boolean, groupAdd: String) {
        val d = db() ?: return
        val id = uid() ?: return
        d.collection("users").document(id).set(
            mapOf("privacy" to mapOf(
                "lastSeen" to hideLastSeen, "photo" to hidePhoto, "about" to hideAbout,
                "receiptsOff" to receiptsOff, "groupAdd" to groupAdd
            )), SetOptions.merge()
        ).await()
    }

    /** Presence heartbeat. When last-seen is hidden we publish nothing but a stale marker. */
    suspend fun setPresence(online: Boolean, hideLastSeen: Boolean) {
        val d = db() ?: return
        val id = uid() ?: return
        try {
            val now = System.currentTimeMillis()
            val f = if (hideLastSeen) mapOf<String, Any>("onlineUntil" to 0L, "lastSeenAt" to 0L)
            else mapOf<String, Any>("onlineUntil" to if (online) now + 90_000 else 0L, "lastSeenAt" to now)
            d.collection("users").document(id).set(f, SetOptions.merge()).await()
        } catch (_: Exception) { }
    }

    private fun user(d: DocumentSnapshot): ChatUser {
        @Suppress("UNCHECKED_CAST")
        val priv = (d.get("privacy") as? Map<String, Any?>) ?: emptyMap()
        fun b(k: String) = priv[k] as? Boolean ?: false
        return ChatUser(
            d.id, d.getString("name") ?: "LinkBin user", d.getString("email") ?: "", d.getString("photo") ?: "", d.getString("code") ?: "",
            about = d.getString("about") ?: "", username = d.getString("username") ?: "", statusEmoji = d.getString("statusEmoji") ?: "",
            lastSeenAt = d.getLong("lastSeenAt") ?: 0L, onlineUntil = d.getLong("onlineUntil") ?: 0L,
            hideLastSeen = b("lastSeen"), hidePhoto = b("photo"), hideAbout = b("about"),
            receiptsOff = b("receiptsOff"), groupAdd = priv["groupAdd"]?.toString() ?: "everyone"
        )
    }

    /** Finds a person by Soul ID, @username or email. */
    suspend fun find(query: String): ChatUser? {
        val d = db() ?: return null
        val q = query.trim()
        if (q.startsWith("@")) {
            val claim = try { d.collection("usernames").document(q.drop(1).lowercase()).get().await() } catch (_: Exception) { null }
            val owner = claim?.getString("uid") ?: return null
            return try { user(d.collection("users").document(owner).get().await()) } catch (_: Exception) { null }
        }
        val snap = if (q.contains('@')) d.collection("users").whereEqualTo("emailLower", q.lowercase()).limit(1).get().await()
        else d.collection("users").whereEqualTo("code", q.uppercase().replace(" ", "").replace("-", "")).limit(1).get().await()
        return snap.documents.firstOrNull()?.let { user(it) }
    }

    suspend fun me(): ChatUser? {
        val d = db() ?: return null
        val id = uid() ?: return null
        return try { val s = d.collection("users").document(id).get().await(); if (s.exists()) user(s) else null } catch (e: Exception) { null }
    }

    suspend fun userById(id: String): ChatUser? {
        val d = db() ?: return null
        return try { val s = d.collection("users").document(id).get().await(); if (s.exists()) user(s) else null } catch (_: Exception) { null }
    }

    fun listenUser(id: String, onChange: (ChatUser?) -> Unit): ListenerRegistration? {
        val d = db() ?: return null
        if (id.isBlank()) return null
        return d.collection("users").document(id).addSnapshotListener { s, _ -> onChange(if (s != null && s.exists()) user(s) else null) }
    }

    /** Claims an @username (unique via the usernames collection). Returns an error message, or null on success. */
    suspend fun claimUsername(raw: String): String? {
        val d = db() ?: return "LinkSouls is not connected"
        val id = uid() ?: return "Sign in first"
        val name = raw.trim().removePrefix("@").lowercase()
        if (!name.matches(Regex("[a-z0-9_]{3,24}"))) return "Use 3–24 letters, numbers or _"
        val current = me()?.username ?: ""
        if (current == name) return null
        return try {
            d.runTransaction { tx ->
                val ref = d.collection("usernames").document(name)
                val snap = tx.get(ref)
                if (snap.exists() && snap.getString("uid") != id) throw IllegalStateException("taken")
                tx.set(ref, mapOf("uid" to id, "at" to System.currentTimeMillis()))
                if (current.isNotBlank()) tx.delete(d.collection("usernames").document(current))
                tx.set(d.collection("users").document(id), mapOf("username" to name), SetOptions.merge())
                true
            }.await()
            null
        } catch (e: Exception) {
            if ((e.message ?: "").contains("taken")) "@$name is already taken" else "Could not claim @$name (${e.message ?: "error"})"
        }
    }

    suspend fun releaseUsername() {
        val d = db() ?: return
        val id = uid() ?: return
        val current = me()?.username ?: ""
        try {
            if (current.isNotBlank()) d.collection("usernames").document(current).delete().await()
            d.collection("users").document(id).set(mapOf("username" to ""), SetOptions.merge()).await()
        } catch (_: Exception) { }
    }

    /** Opens (or creates) the one-to-one chat with [other]. Same document id as before, so history is kept. */
    suspend fun openDirect(meUser: ChatUser, other: ChatUser, disappearSecs: Long = 0L): String {
        val d = db() ?: throw IllegalStateException("no firebase")
        val id = listOf(meUser.uid, other.uid).sorted().joinToString("_")
        val f = mutableMapOf<String, Any>(
            "members" to listOf(meUser.uid, other.uid).sorted(),
            "names" to mapOf(meUser.uid to meUser.name, other.uid to other.name),
            "photos" to mapOf(meUser.uid to meUser.photo, other.uid to other.photo),
            "group" to false
        )
        if (disappearSecs > 0) f["disappearSecs"] = disappearSecs
        d.collection("chats").document(id).set(f, SetOptions.merge()).await()
        return id
    }

    suspend fun createGroup(meUser: ChatUser, title: String, others: List<ChatUser>, disappearSecs: Long = 0L): String =
        createRoom(meUser, title, others, channel = false, disappearSecs = disappearSecs)

    suspend fun createChannel(meUser: ChatUser, title: String, description: String): String =
        createRoom(meUser, title, emptyList(), channel = true, description = description)

    private suspend fun createRoom(meUser: ChatUser, title: String, others: List<ChatUser>, channel: Boolean, description: String = "", disappearSecs: Long = 0L): String {
        val d = db() ?: throw IllegalStateException("no firebase")
        val all = (others + meUser).distinctBy { it.uid }
        val ref = d.collection("chats").document()
        ref.set(
            mapOf(
                "members" to all.map { it.uid }, "names" to all.associate { it.uid to it.name }, "photos" to all.associate { it.uid to it.photo },
                "group" to !channel, "channel" to channel,
                "title" to title.ifBlank { if (channel) "Channel" else "Group" },
                "description" to description, "admins" to listOf(meUser.uid), "createdBy" to meUser.uid,
                "sendPolicy" to if (channel) "admins" else "all", "editInfoPolicy" to "admins",
                "disappearSecs" to disappearSecs,
                "lastText" to if (channel) "${meUser.name} made the channel" else "${meUser.name} made the group",
                "lastFrom" to meUser.uid, "lastAt" to System.currentTimeMillis()
            )
        ).await()
        return ref.id
    }

    private fun chat(d: DocumentSnapshot): Chat {
        @Suppress("UNCHECKED_CAST")
        fun map(k: String) = (d.get(k) as? Map<String, Any?>) ?: emptyMap()
        @Suppress("UNCHECKED_CAST")
        fun list(k: String) = (d.get(k) as? List<String>) ?: emptyList()
        fun longMap(k: String) = map(k).mapValues { (it.value as? Number)?.toLong() ?: 0L }
        return Chat(
            d.id, list("members"), map("names").mapValues { it.value?.toString() ?: "" }, map("photos").mapValues { it.value?.toString() ?: "" },
            d.getBoolean("group") ?: false, d.getString("title") ?: "", d.getString("lastText") ?: "", d.getString("lastFrom") ?: "",
            d.getLong("lastAt") ?: 0L, longMap("read"),
            channel = d.getBoolean("channel") ?: false,
            description = d.getString("description") ?: "",
            photo = d.getString("photo") ?: "",
            admins = list("admins"), createdBy = d.getString("createdBy") ?: "",
            delivered = longMap("delivered"), typing = longMap("typing"),
            pinnedMsgId = d.getString("pinnedMsgId") ?: "", pinnedText = d.getString("pinnedText") ?: "",
            sendPolicy = d.getString("sendPolicy") ?: if (d.getBoolean("channel") == true) "admins" else "all",
            editInfoPolicy = d.getString("editInfoPolicy") ?: "admins",
            inviteCode = d.getString("inviteCode") ?: "",
            disappearSecs = d.getLong("disappearSecs") ?: 0L,
            lastMentions = list("lastMentions")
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

    suspend fun chatOnce(chatId: String): Chat? {
        val d = db() ?: return null
        return try { val s = d.collection("chats").document(chatId).get().await(); if (s.exists()) chat(s) else null } catch (_: Exception) { null }
    }

    private fun message(d: DocumentSnapshot): Message {
        @Suppress("UNCHECKED_CAST")
        fun list(k: String) = (d.get(k) as? List<String>) ?: emptyList()
        @Suppress("UNCHECKED_CAST")
        val reactions = ((d.get("reactions") as? Map<String, Any?>) ?: emptyMap()).mapValues { it.value?.toString() ?: "" }.filterValues { it.isNotBlank() }
        return Message(
            d.id, d.getString("from") ?: "", d.getString("fromName") ?: "", d.getString("kind") ?: "text", d.getString("text") ?: "",
            d.getString("url") ?: "", d.getString("fileName") ?: "", d.getLong("fileSize") ?: 0L, d.getString("mime") ?: "",
            (d.getLong("parts") ?: 0L).toInt(), d.getBoolean("uploading") ?: false, d.getLong("at") ?: 0L, d.getBoolean("deleted") ?: false,
            replyToId = d.getString("replyToId") ?: "", replyText = d.getString("replyText") ?: "", replyFrom = d.getString("replyFrom") ?: "",
            reactions = reactions, editedAt = d.getLong("editedAt") ?: 0L, deletedFor = list("deletedFor"),
            forwarded = d.getBoolean("forwarded") ?: false, mentions = list("mentions"),
            durationMs = d.getLong("durationMs") ?: 0L, waveform = d.getString("waveform") ?: "",
            views = d.getLong("views") ?: 0L, disappearAt = d.getLong("disappearAt") ?: 0L
        )
    }

    fun listenMessages(chatId: String, onChange: (List<Message>) -> Unit, onError: (String) -> Unit): ListenerRegistration? {
        val d = db() ?: return null
        return d.collection("chats").document(chatId).collection("messages").orderBy("at", Query.Direction.ASCENDING).limitToLast(400)
            .addSnapshotListener { s, e ->
                if (e != null) { onError(e.message ?: "error"); return@addSnapshotListener }
                onChange(s?.documents?.map { message(it) } ?: emptyList())
            }
    }

    suspend fun messagesOnce(chatId: String, limit: Long = 400): List<Message> {
        val d = db() ?: return emptyList()
        return try {
            d.collection("chats").document(chatId).collection("messages").orderBy("at", Query.Direction.DESCENDING).limit(limit)
                .get().await().documents.map { message(it) }
        } catch (_: Exception) { emptyList() }
    }

    /** Unread count for a badge (capped look-back so it stays cheap). */
    suspend fun unreadCount(chatId: String, me: String, since: Long): Int {
        val d = db() ?: return 0
        return try {
            d.collection("chats").document(chatId).collection("messages")
                .whereGreaterThan("at", since).limit(100).get().await()
                .documents.count { it.getString("from") != me && it.getBoolean("deleted") != true }
        } catch (_: Exception) { 0 }
    }

    private suspend fun touch(chatId: String, me: ChatUser, preview: String, at: Long, mentions: List<String> = emptyList()) {
        val f = mutableMapOf<String, Any>(
            "lastText" to preview.take(120), "lastFrom" to me.uid, "lastAt" to at, "read.${me.uid}" to at, "delivered.${me.uid}" to at
        )
        if (mentions.isNotEmpty()) f["lastMentions"] = mentions
        db()?.collection("chats")?.document(chatId)?.update(f)?.await()
    }

    suspend fun send(chatId: String, me: ChatUser, kind: String, text: String, url: String = "") =
        sendRich(chatId, me, kind, text, url)

    suspend fun sendRich(
        chatId: String, me: ChatUser, kind: String, text: String, url: String = "",
        reply: Message? = null, mentions: List<String> = emptyList(), forwarded: Boolean = false, disappearSecs: Long = 0L
    ) {
        val d = db() ?: return
        val at = System.currentTimeMillis()
        val f = mutableMapOf<String, Any>(
            "from" to me.uid, "fromName" to me.name, "kind" to kind, "text" to text, "url" to url, "at" to at
        )
        if (reply != null) {
            f["replyToId"] = reply.id
            f["replyText"] = (reply.text.ifBlank { reply.fileName }).take(160)
            f["replyFrom"] = reply.fromName
        }
        if (mentions.isNotEmpty()) f["mentions"] = mentions
        if (forwarded) f["forwarded"] = true
        if (disappearSecs > 0) f["disappearAt"] = at + disappearSecs * 1000
        d.collection("chats").document(chatId).collection("messages").add(f).await()
        val preview = when (kind) {
            "link" -> "🔗 " + text.ifBlank { url }
            "sticker" -> text.ifBlank { "Sticker" }
            "folder" -> "📁 " + text.lineSequence().firstOrNull().orEmpty()
            else -> text
        }
        touch(chatId, me, preview, at, mentions)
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

    /** Small square JPEG as a "b64:…" string for profile / group / channel photos. */
    fun photoB64(file: File, px: Int = 320): String? = try {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, o)
        var sample = 1
        while (o.outWidth / sample > px * 2 || o.outHeight / sample > px * 2) sample *= 2
        val src = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
        val side = minOf(src.width, src.height)
        val cropped = Bitmap.createBitmap(src, (src.width - side) / 2, (src.height - side) / 2, side, side)
        val scaled = Bitmap.createScaledBitmap(cropped, px, px, true)
        val bytes = ByteArrayOutputStream().use { out -> scaled.compress(Bitmap.CompressFormat.JPEG, 80, out); out.toByteArray() }
        if (scaled !== cropped) scaled.recycle()
        if (cropped !== src) cropped.recycle()
        src.recycle()
        "b64:" + android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
    } catch (e: Throwable) { null }

    suspend fun sendFile(chatId: String, me: ChatUser, file: File, name: String, mime: String, progress: (Float) -> Unit): Boolean =
        sendFileRich(chatId, me, file, name, mime, progress = progress)

    /** Sends a file in pieces. Photos are shrunk; anything bigger than 15 MB is refused. */
    suspend fun sendFileRich(
        chatId: String, me: ChatUser, file: File, name: String, mime: String,
        kindOverride: String = "", caption: String = "", durationMs: Long = 0L, waveform: String = "",
        reply: Message? = null, forwarded: Boolean = false, disappearSecs: Long = 0L,
        progress: (Float) -> Unit = {}
    ): Boolean = withContext(Dispatchers.IO) {
        val d = db() ?: return@withContext false
        val image = mime.startsWith("image/") && !mime.contains("gif") && kindOverride.isBlank()
        val bytes = (if (image && file.length() > 600 * 1024) shrinkImage(file) else null) ?: run {
            if (file.length() > MAX_FILE) return@withContext false
            file.readBytes()
        }
        val parts = (bytes.size + PART - 1) / PART
        val at = System.currentTimeMillis()
        val kind = kindOverride.ifBlank { if (image) "image" else if (mime.startsWith("video/")) "video" else "file" }
        val msg = d.collection("chats").document(chatId).collection("messages").document()
        val f = mutableMapOf<String, Any>(
            "from" to me.uid, "fromName" to me.name, "kind" to kind, "text" to caption,
            "fileName" to if (image && !name.endsWith(".jpg", true)) name.substringBeforeLast('.') + ".jpg" else name,
            "fileSize" to bytes.size.toLong(), "mime" to if (image) "image/jpeg" else mime,
            "parts" to parts, "uploading" to true, "at" to at
        )
        if (durationMs > 0) f["durationMs"] = durationMs
        if (waveform.isNotBlank()) f["waveform"] = waveform
        if (forwarded) f["forwarded"] = true
        if (disappearSecs > 0) f["disappearAt"] = at + disappearSecs * 1000
        if (reply != null) {
            f["replyToId"] = reply.id
            f["replyText"] = (reply.text.ifBlank { reply.fileName }).take(160)
            f["replyFrom"] = reply.fromName
        }
        msg.set(f).await()
        for (i in 0 until parts) {
            val chunk = bytes.copyOfRange(i * PART, minOf(bytes.size, (i + 1) * PART))
            msg.collection("parts").document(String.format("%05d", i)).set(mapOf("data" to Blob.fromBytes(chunk))).await()
            progress((i + 1f) / parts)
        }
        msg.update("uploading", false).await()
        val preview = when (kind) {
            "image" -> "📷 Photo"; "video" -> "🎬 Video"; "voice" -> "🎤 Voice message"
            else -> "📎 $name"
        }
        touch(chatId, me, if (caption.isNotBlank()) caption else preview, at)
        true
    }

    /** Downloads an attachment to a cache file (fetched once), reporting progress. Calling again retries. */
    suspend fun download(ctx: Context, chatId: String, m: Message): File? = download(ctx, chatId, m) {}

    suspend fun download(ctx: Context, chatId: String, m: Message, progress: (Float) -> Unit): File? = withContext(Dispatchers.IO) {
        val out = File(ctx.cacheDir, "chat/${m.id}_${m.fileName.replace('/', '_')}")
        if (out.exists() && out.length() == m.fileSize) { progress(1f); return@withContext out }
        val d = db() ?: return@withContext null
        try {
            val snap = d.collection("chats").document(chatId).collection("messages").document(m.id).collection("parts").get().await()
            val docs = snap.documents.sortedBy { it.id }
            if (docs.isEmpty()) return@withContext null
            out.parentFile?.mkdirs()
            val tmp = File(out.path + ".part")
            tmp.outputStream().use { o ->
                docs.forEachIndexed { i, p ->
                    p.getBlob("data")?.toBytes()?.let { o.write(it) }
                    progress((i + 1f) / docs.size)
                }
            }
            if (m.fileSize > 0 && tmp.length() != m.fileSize) { tmp.delete(); return@withContext null }
            if (out.exists()) out.delete()
            tmp.renameTo(out)
            out
        } catch (e: Exception) { null }
    }

    fun cachedFile(ctx: Context, m: Message): File? {
        val out = File(ctx.cacheDir, "chat/${m.id}_${m.fileName.replace('/', '_')}")
        return if (out.exists() && (m.fileSize == 0L || out.length() == m.fileSize)) out else null
    }

    suspend fun markRead(chatId: String) {
        val me = uid() ?: return
        try {
            val now = System.currentTimeMillis()
            db()?.collection("chats")?.document(chatId)?.update(mapOf("read.$me" to now, "delivered.$me" to now))?.await()
        } catch (_: Exception) { }
    }

    suspend fun markDelivered(chatId: String) {
        val me = uid() ?: return
        try { db()?.collection("chats")?.document(chatId)?.update("delivered.$me", System.currentTimeMillis())?.await() } catch (_: Exception) { }
    }

    suspend fun setTyping(chatId: String) {
        val me = uid() ?: return
        try { db()?.collection("chats")?.document(chatId)?.update("typing.$me", System.currentTimeMillis() + 6_000)?.await() } catch (_: Exception) { }
    }

    suspend fun react(chatId: String, m: Message, emoji: String?) {
        val me = uid() ?: return
        try {
            val ref = db()?.collection("chats")?.document(chatId)?.collection("messages")?.document(m.id) ?: return
            if (emoji.isNullOrBlank()) ref.update("reactions.$me", FieldValue.delete()).await()
            else ref.update("reactions.$me", emoji).await()
        } catch (_: Exception) { }
    }

    suspend fun editMessage(chatId: String, m: Message, newText: String) {
        try {
            db()?.collection("chats")?.document(chatId)?.collection("messages")?.document(m.id)
                ?.update(mapOf("text" to newText, "editedAt" to System.currentTimeMillis()))?.await()
        } catch (_: Exception) { }
    }

    /** Delete for everyone: tombstone the message and drop its file pieces. */
    suspend fun deleteMessage(chatId: String, m: Message) {
        val d = db() ?: return
        val ref = d.collection("chats").document(chatId).collection("messages").document(m.id)
        try {
            if (m.parts > 0) ref.collection("parts").get().await().documents.forEach { it.reference.delete().await() }
            ref.update(mapOf("deleted" to true, "text" to "", "url" to "", "fileName" to "", "parts" to 0, "reactions" to emptyMap<String, String>()))
                .await()
        } catch (_: Exception) { }
    }

    suspend fun deleteForMe(chatId: String, m: Message) {
        val me = uid() ?: return
        try {
            db()?.collection("chats")?.document(chatId)?.collection("messages")?.document(m.id)
                ?.update("deletedFor", FieldValue.arrayUnion(me))?.await()
        } catch (_: Exception) { }
    }

    suspend fun pinMessage(chatId: String, m: Message?) {
        try {
            db()?.collection("chats")?.document(chatId)?.update(
                mapOf("pinnedMsgId" to (m?.id ?: ""), "pinnedText" to (m?.let { it.text.ifBlank { it.fileName } }?.take(120) ?: ""))
            )?.await()
        } catch (_: Exception) { }
    }

    suspend fun countView(chatId: String, m: Message) {
        try {
            db()?.collection("chats")?.document(chatId)?.collection("messages")?.document(m.id)
                ?.update("views", FieldValue.increment(1))?.await()
        } catch (_: Exception) { }
    }

    suspend fun leave(chatId: String) {
        val me = uid() ?: return
        try {
            db()?.collection("chats")?.document(chatId)?.update(
                mapOf("members" to FieldValue.arrayRemove(me), "admins" to FieldValue.arrayRemove(me))
            )?.await()
        } catch (_: Exception) { }
    }

    // ---- groups & channels ----

    suspend fun addMembers(chatId: String, people: List<ChatUser>) {
        val d = db() ?: return
        val ref = d.collection("chats").document(chatId)
        val f = mutableMapOf<String, Any>("members" to FieldValue.arrayUnion(*people.map { it.uid }.toTypedArray()))
        people.forEach { f["names.${it.uid}"] = it.name; f["photos.${it.uid}"] = it.photo }
        try { ref.update(f).await() } catch (_: Exception) { }
    }

    suspend fun removeMember(chatId: String, memberUid: String) {
        try {
            db()?.collection("chats")?.document(chatId)?.update(
                mapOf("members" to FieldValue.arrayRemove(memberUid), "admins" to FieldValue.arrayRemove(memberUid))
            )?.await()
        } catch (_: Exception) { }
    }

    suspend fun setAdmin(chatId: String, memberUid: String, admin: Boolean) {
        try {
            db()?.collection("chats")?.document(chatId)
                ?.update("admins", if (admin) FieldValue.arrayUnion(memberUid) else FieldValue.arrayRemove(memberUid))?.await()
        } catch (_: Exception) { }
    }

    suspend fun updateRoomInfo(chatId: String, title: String?, description: String?, photo: String?) {
        val f = mutableMapOf<String, Any>()
        if (title != null) f["title"] = title
        if (description != null) f["description"] = description.take(300)
        if (photo != null) f["photo"] = photo
        if (f.isEmpty()) return
        try { db()?.collection("chats")?.document(chatId)?.update(f)?.await() } catch (_: Exception) { }
    }

    suspend fun updateRoomSettings(chatId: String, sendPolicy: String?, editInfoPolicy: String?, disappearSecs: Long?) {
        val f = mutableMapOf<String, Any>()
        if (sendPolicy != null) f["sendPolicy"] = sendPolicy
        if (editInfoPolicy != null) f["editInfoPolicy"] = editInfoPolicy
        if (disappearSecs != null) f["disappearSecs"] = disappearSecs
        if (f.isEmpty()) return
        try { db()?.collection("chats")?.document(chatId)?.update(f)?.await() } catch (_: Exception) { }
    }

    /** Creates (or returns) a shareable invite code for a group/channel. */
    suspend fun makeInvite(chat: Chat): String? {
        val d = db() ?: return null
        val me = uid() ?: return null
        if (chat.inviteCode.isNotBlank()) return chat.inviteCode
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        repeat(5) {
            val code = (1..8).map { chars.random() }.joinToString("")
            try {
                val ref = d.collection("codes").document(code)
                if (!ref.get().await().exists()) {
                    ref.set(mapOf("chatId" to chat.id, "title" to chat.title, "kind" to if (chat.channel) "channel" else "group", "owner" to me)).await()
                    d.collection("chats").document(chat.id).update("inviteCode", code).await()
                    return code
                }
            } catch (_: Exception) { return null }
        }
        return null
    }

    /** Joins a group / follows a channel by invite code. Returns chatId, or null. */
    suspend fun joinByCode(codeRaw: String, meUser: ChatUser): String? {
        val d = db() ?: return null
        val code = codeRaw.trim().uppercase().replace(" ", "").replace("-", "")
        if (code.isBlank()) return null
        return try {
            val snap = d.collection("codes").document(code).get().await()
            val chatId = snap.getString("chatId") ?: return null
            d.collection("chats").document(chatId).update(
                mapOf(
                    "members" to FieldValue.arrayUnion(meUser.uid),
                    "names.${meUser.uid}" to meUser.name,
                    "photos.${meUser.uid}" to meUser.photo
                )
            ).await()
            chatId
        } catch (_: Exception) { null }
    }

    suspend fun inviteTitle(codeRaw: String): String? {
        val d = db() ?: return null
        val code = codeRaw.trim().uppercase().replace(" ", "").replace("-", "")
        return try { d.collection("codes").document(code).get().await().getString("title") } catch (_: Exception) { null }
    }

    // ---- status (24h text) ----

    suspend fun postStatus(meUser: ChatUser, text: String): Boolean {
        val d = db() ?: return false
        val now = System.currentTimeMillis()
        return try {
            d.collection("status").document(meUser.uid).set(
                mapOf("name" to meUser.name, "photo" to meUser.photo, "text" to text.take(200), "at" to now, "expiresAt" to now + 24 * 3600_000L)
            ).await()
            true
        } catch (_: Exception) { false }
    }

    suspend fun deleteStatus() {
        val me = uid() ?: return
        try { db()?.collection("status")?.document(me)?.delete()?.await() } catch (_: Exception) { }
    }

    fun listenStatus(onChange: (List<SoulStatus>) -> Unit): ListenerRegistration? {
        val d = db() ?: return null
        return try {
            d.collection("status").whereGreaterThan("expiresAt", System.currentTimeMillis()).limit(60)
                .addSnapshotListener { s, e ->
                    if (e != null) { onChange(emptyList()); return@addSnapshotListener }
                    onChange(s?.documents?.map {
                        SoulStatus(it.id, it.getString("name") ?: "", it.getString("photo") ?: "", it.getString("text") ?: "",
                            it.getLong("at") ?: 0L, it.getLong("expiresAt") ?: 0L)
                    }?.sortedByDescending { it.at } ?: emptyList())
                }
        } catch (_: Exception) { null }
    }

    suspend fun report(reportedUid: String, chatId: String, reason: String): Boolean {
        val d = db() ?: return false
        val me = uid() ?: return false
        return try {
            d.collection("reports").add(
                mapOf("reporter" to me, "reported" to reportedUid, "chatId" to chatId, "reason" to reason.take(300), "at" to System.currentTimeMillis())
            ).await()
            true
        } catch (_: Exception) { false }
    }

    /** Best-effort removal of my LinkSouls footprint: profile, status, username, memberships, my messages. */
    suspend fun deleteMyData() {
        val d = db() ?: return
        val me = uid() ?: return
        try { releaseUsername() } catch (_: Exception) { }
        try { deleteStatus() } catch (_: Exception) { }
        try {
            chatsOnce().forEach { c ->
                try {
                    messagesOnce(c.id, 400).filter { it.from == me && !it.deleted }.forEach { deleteMessage(c.id, it) }
                } catch (_: Exception) { }
                leave(c.id)
            }
        } catch (_: Exception) { }
        try { d.collection("users").document(me).delete().await() } catch (_: Exception) { }
    }

    /** Security rules to paste in Firebase console → Firestore Database → Rules. Keep in sync with firestore.rules. */
    val RULES = """rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    function signedIn() { return request.auth != null; }
    function me() { return request.auth.uid; }

    match /users/{uid} {
      allow read: if signedIn();
      allow write: if signedIn() && me() == uid;
    }
    match /usernames/{name} {
      allow read: if signedIn();
      allow create: if signedIn() && request.resource.data.uid == me()
                    && !exists(/databases/$(database)/documents/usernames/$(name));
      allow update: if signedIn() && resource.data.uid == me() && request.resource.data.uid == me();
      allow delete: if signedIn() && resource.data.uid == me();
    }
    match /status/{uid} {
      allow read: if signedIn();
      allow write: if signedIn() && me() == uid;
    }
    match /codes/{code} {
      allow get: if signedIn();
      allow list: if false;
      allow create: if signedIn() && request.resource.data.owner == me();
      allow update, delete: if signedIn() && resource.data.owner == me();
    }
    match /reports/{id} {
      allow create: if signedIn() && request.resource.data.reporter == me();
      allow read, update, delete: if false;
    }
    match /chats/{chatId} {
      function chatData() { return get(/databases/$(database)/documents/chats/$(chatId)).data; }
      function isMember() { return signedIn() && me() in chatData().members; }
      function isAdminData(data) {
        return !('admins' in data) || data.admins.size() == 0
               || me() in data.admins
               || ('createdBy' in data && data.createdBy == me());
      }
      function selfJoin() {
        return signedIn()
          && !(me() in resource.data.members)
          && me() in request.resource.data.members
          && request.resource.data.members.hasAll(resource.data.members)
          && request.resource.data.members.size() == resource.data.members.size() + 1
          && request.resource.data.diff(resource.data).affectedKeys().hasOnly(['members', 'names', 'photos']);
      }
      function memberUpdate() {
        return signedIn() && me() in resource.data.members
          && (!request.resource.data.diff(resource.data).affectedKeys()
                .hasAny(['admins', 'sendPolicy', 'createdBy', 'channel', 'group'])
              || isAdminData(resource.data))
          && (
          request.resource.data.members == resource.data.members
          || isAdminData(resource.data)
          || (request.resource.data.members.size() == resource.data.members.size() - 1
              && !(me() in request.resource.data.members)
              && resource.data.members.hasAll(request.resource.data.members))
        );
      }
      allow read: if signedIn() && (me() in resource.data.members
                    || ('channel' in resource.data && resource.data.channel == true));
      allow create: if signedIn() && me() in request.resource.data.members;
      allow update: if memberUpdate() || selfJoin();
      allow delete: if signedIn() && 'createdBy' in resource.data && resource.data.createdBy == me();

      match /messages/{m} {
        function canRead() {
          return isMember() || ('channel' in chatData() && chatData().channel == true);
        }
        function canPost() {
          return isMember() && request.resource.data.from == me() && (
            !('sendPolicy' in chatData()) || chatData().sendPolicy != 'admins' || isAdminData(chatData())
          );
        }
        allow read: if canRead();
        allow create: if canPost();
        allow update: if isMember() && (
          resource.data.from == me()
          || isAdminData(chatData())
          || request.resource.data.diff(resource.data).affectedKeys().hasOnly(['reactions', 'deletedFor', 'views'])
        );
        allow delete: if isMember() && (resource.data.from == me() || isAdminData(chatData()));
        match /parts/{p} {
          allow read: if canRead();
          allow create, delete: if isMember()
            && get(/databases/$(database)/documents/chats/$(chatId)/messages/$(m)).data.from == me();
        }
      }
    }
  }
}"""
}
