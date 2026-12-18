package com.blacklabs.datashelf.souls

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import com.blacklabs.datashelf.chat.ChatRepo
import com.google.firebase.Timestamp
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
import java.security.SecureRandom

/** A LinkSouls user. [code] is the Soul ID people use to find each other (like a phone number, but private). */
data class Soul(
    val uid: String,
    val name: String,
    val username: String = "",
    val bio: String = "",
    val photo: String = "",
    val avatar: ByteArray? = null,
    val code: String = "",
    val email: String = "",
    val seen: Long = 0L,
    val hideSeen: Boolean = false
) {
    val online: Boolean get() = !hideSeen && seen > 0 && System.currentTimeMillis() - seen < 90_000
    override fun equals(other: Any?) = other is Soul && other.uid == uid && other.name == name && other.username == username &&
        other.bio == bio && other.photo == photo && other.seen == seen && other.hideSeen == hideSeen && (other.avatar?.size ?: 0) == (avatar?.size ?: 0)
    override fun hashCode() = uid.hashCode()
}

data class PinnedMsg(val id: String, val text: String)

data class SoulChat(
    val id: String,
    val type: String,                 // direct · group · channel · saved
    val members: List<String>,
    val admins: List<String>,
    val owner: String,
    val names: Map<String, String>,
    val photos: Map<String, String>,
    val title: String,
    val about: String,
    val avatar: ByteArray?,
    val lastText: String,
    val lastFrom: String,
    val lastAt: Long,
    val read: Map<String, Long>,
    val typing: Map<String, Long>,
    val count: Long,
    val readCount: Map<String, Long>,
    val pinned: PinnedMsg?,
    val invite: String,
    val joinable: Boolean
) {
    val isGroup get() = type == "group"
    val isChannel get() = type == "channel"
    val isSaved get() = type == "saved"
    val isDirect get() = type == "direct"
    fun other(me: String) = members.firstOrNull { it != me } ?: me
    fun titleFor(me: String): String = when {
        isSaved -> "Saved Messages"
        isDirect -> names[other(me)]?.ifBlank { null } ?: title.ifBlank { "Soul" }
        else -> title.ifBlank { if (isChannel) "Channel" else "Group" }
    }
    fun photoFor(me: String): String = if (isDirect) photos[other(me)] ?: "" else ""
    fun unread(me: String): Int {
        if (lastFrom.isBlank() || lastFrom == me) return 0
        if (count > 0) return (count - (readCount[me] ?: 0L)).coerceIn(0L, 999L).toInt()
        return if (lastAt > (read[me] ?: 0L)) 1 else 0
    }
    fun isAdmin(me: String) = isDirect || isSaved || owner == me || me in admins
    fun canPost(me: String) = !isChannel || isAdmin(me)
    fun typingNames(me: String): List<String> =
        typing.filter { it.key != me && System.currentTimeMillis() - it.value < 6_000 }.keys.map { names[it]?.substringBefore(' ') ?: "Someone" }
    /** Has everyone else read up to [at]? (ticks) */
    fun seenBy(me: String, at: Long): Boolean = members.filter { it != me }.let { o -> o.isNotEmpty() && o.all { (read[it] ?: 0L) >= at } }
    fun seenByAny(me: String, at: Long): Boolean = members.any { it != me && (read[it] ?: 0L) >= at }
    override fun equals(other: Any?) = other is SoulChat && other.id == id && other.lastAt == lastAt && other.read == read && other.typing == typing &&
        other.members == members && other.title == title && other.pinned == pinned && other.count == count && other.readCount == readCount &&
        other.names == names && other.admins == admins && other.about == about && (other.avatar?.size ?: 0) == (avatar?.size ?: 0)
    override fun hashCode() = id.hashCode()
}

data class SoulMsg(
    val id: String,
    val from: String,
    val fromName: String,
    val kind: String,                 // text · link · image · video · voice · audio · file · folder · sticker · location · contact · poll · system
    val text: String,
    val url: String,
    val fileName: String,
    val fileSize: Long,
    val mime: String,
    val parts: Int,
    val uploading: Boolean,
    val at: Long,
    val deleted: Boolean,
    val edited: Long,
    val replyId: String,
    val replyName: String,
    val replyText: String,
    val fwd: String,
    val reactions: Map<String, String>,
    val dur: Int,
    val thumb: ByteArray?,
    val w: Int,
    val h: Int,
    val options: List<String>,
    val votes: Map<String, Long>,
    val lat: Double,
    val lng: Double
) {
    val hasFile get() = parts > 0
    fun preview(): String = when {
        deleted -> "Message deleted"
        kind == "image" -> "📷 Photo" + if (text.isNotBlank()) " · $text" else ""
        kind == "video" -> "🎬 Video" + if (text.isNotBlank()) " · $text" else ""
        kind == "voice" -> "🎤 Voice message"
        kind == "audio" -> "🎵 " + fileName
        kind == "file" -> "📎 " + fileName
        kind == "folder" -> "🗂 " + text.lineSequence().firstOrNull().orEmpty()
        kind == "link" -> "🔗 " + text.ifBlank { url }
        kind == "sticker" -> text
        kind == "location" -> "📍 Location"
        kind == "contact" -> "👤 " + text
        kind == "poll" -> "📊 " + text
        else -> text
    }
    override fun equals(other: Any?) = other is SoulMsg && other.id == id && other.text == text && other.deleted == deleted && other.edited == edited &&
        other.reactions == reactions && other.uploading == uploading && other.votes == votes && other.parts == parts
    override fun hashCode() = id.hashCode()
}

data class Story(
    val id: String, val uid: String, val name: String, val photo: String, val kind: String, val text: String,
    val bg: Long, val img: ByteArray?, val at: Long, val views: Map<String, Long>
) {
    override fun equals(other: Any?) = other is Story && other.id == id && other.views == views
    override fun hashCode() = id.hashCode()
}

/**
 * LinkSouls on the free Firebase plan. Everything is in Firestore (no paid storage):
 *   users/{uid}                     profile: name, @username, bio, Soul ID ("code"), small photo, last seen
 *   usernames/{name}                who owns an @username
 *   chats/{id}                      direct, group, channel or saved; members, admins, last message, read state
 *   chats/{id}/messages/{mid}       one message (reply, forward, reactions, poll votes…)
 *   chats/{id}/messages/{mid}/parts files in 700 KB pieces (up to 10 MB)
 *   invites/{code}                  invite codes for groups and channels
 *   stories/{id}                    24-hour stories
 */
object SoulsRepo {
    const val PART = 700 * 1024
    const val MAX_FILE = 10L * 1024 * 1024

    fun db(): FirebaseFirestore? = ChatRepo.db()
    fun uid(): String? = ChatRepo.uid()
    fun signedIn(): Boolean = uid() != null

    // ------------------------------------------------------------------ reading documents

    private fun time(d: DocumentSnapshot, k: String): Long = when (val v = d.get(k)) {
        is Timestamp -> v.toDate().time
        is Number -> v.toLong()
        else -> 0L
    }

    @Suppress("UNCHECKED_CAST")
    private fun strMap(d: DocumentSnapshot, k: String): Map<String, String> = ((d.get(k) as? Map<String, Any?>) ?: emptyMap()).mapValues { it.value?.toString() ?: "" }

    @Suppress("UNCHECKED_CAST")
    private fun longMap(d: DocumentSnapshot, k: String): Map<String, Long> = ((d.get(k) as? Map<String, Any?>) ?: emptyMap()).mapValues {
        when (val v = it.value) { is Number -> v.toLong(); is Timestamp -> v.toDate().time; else -> 0L }
    }

    @Suppress("UNCHECKED_CAST")
    private fun strList(d: DocumentSnapshot, k: String): List<String> = (d.get(k) as? List<Any?>)?.mapNotNull { it?.toString() } ?: emptyList()

    fun soul(d: DocumentSnapshot) = Soul(
        d.id, d.getString("name") ?: "LinkBin user", d.getString("username") ?: "", d.getString("bio") ?: "", d.getString("photo") ?: "",
        d.getBlob("avatar")?.toBytes(), d.getString("code") ?: ChatRepo.codeFor(d.id), d.getString("email") ?: "", time(d, "seen"),
        d.getBoolean("hideSeen") ?: false
    )

    fun chat(d: DocumentSnapshot): SoulChat {
        @Suppress("UNCHECKED_CAST")
        val pin = (d.get("pinned") as? Map<String, Any?>)?.let { m -> m["id"]?.toString()?.takeIf { it.isNotBlank() }?.let { PinnedMsg(it, m["text"]?.toString() ?: "") } }
        val type = d.getString("type") ?: when {
            d.id.startsWith("saved_") -> "saved"
            d.getBoolean("group") == true -> "group"
            else -> "direct"
        }
        return SoulChat(
            d.id, type, strList(d, "members"), strList(d, "admins"), d.getString("owner") ?: "", strMap(d, "names"), strMap(d, "photos"),
            d.getString("title") ?: "", d.getString("about") ?: "", d.getBlob("avatar")?.toBytes(), d.getString("lastText") ?: "",
            d.getString("lastFrom") ?: "", d.getLong("lastAt") ?: 0L, longMap(d, "read"), longMap(d, "typing"), d.getLong("count") ?: 0L,
            longMap(d, "readCount"), pin, d.getString("invite") ?: "", d.getBoolean("joinable") ?: false
        )
    }

    fun msg(d: DocumentSnapshot): SoulMsg = SoulMsg(
        d.id, d.getString("from") ?: "", d.getString("fromName") ?: "", d.getString("kind") ?: "text", d.getString("text") ?: "",
        d.getString("url") ?: "", d.getString("fileName") ?: "", d.getLong("fileSize") ?: 0L, d.getString("mime") ?: "",
        (d.getLong("parts") ?: 0L).toInt(), d.getBoolean("uploading") ?: false, d.getLong("at") ?: 0L, d.getBoolean("deleted") ?: false,
        d.getLong("edited") ?: 0L, d.getString("replyId") ?: "", d.getString("replyName") ?: "", d.getString("replyText") ?: "",
        d.getString("fwd") ?: "", strMap(d, "reactions"), (d.getLong("dur") ?: 0L).toInt(), d.getBlob("thumb")?.toBytes(),
        (d.getLong("w") ?: 0L).toInt(), (d.getLong("h") ?: 0L).toInt(), strList(d, "options"), longMap(d, "votes"),
        d.getDouble("lat") ?: 0.0, d.getDouble("lng") ?: 0.0
    )

    private fun story(d: DocumentSnapshot) = Story(
        d.id, d.getString("uid") ?: "", d.getString("name") ?: "", d.getString("photo") ?: "", d.getString("kind") ?: "text",
        d.getString("text") ?: "", d.getLong("bg") ?: 0xFF12857A, d.getBlob("img")?.toBytes(), d.getLong("at") ?: 0L, longMap(d, "views")
    )

    // ------------------------------------------------------------------ profile

    /** Makes sure the profile exists and returns it. */
    suspend fun ensureMe(fallbackName: String, fallbackPhoto: String): Soul? {
        val d = db() ?: return null
        val u = FirebaseAuth.getInstance().currentUser ?: return null
        val ref = d.collection("users").document(u.uid)
        val snap = try { ref.get().await() } catch (e: Exception) { null }
        val base = mutableMapOf<String, Any>(
            "email" to (u.email ?: ""), "emailLower" to (u.email ?: "").lowercase(), "code" to ChatRepo.codeFor(u.uid), "seen" to FieldValue.serverTimestamp()
        )
        if (snap == null || !snap.exists() || snap.getString("name").isNullOrBlank()) base["name"] = fallbackName.ifBlank { u.displayName ?: "LinkBin user" }
        if (snap == null || !snap.exists() || snap.getString("photo") == null) base["photo"] = fallbackPhoto.ifBlank { u.photoUrl?.toString() ?: "" }
        ref.set(base, SetOptions.merge()).await()
        return try { soul(ref.get().await()) } catch (e: Exception) { null }
    }

    suspend fun saveProfile(name: String, bio: String, hideSeen: Boolean) {
        val d = db() ?: return
        val me = uid() ?: return
        d.collection("users").document(me).set(mapOf("name" to name.trim().ifBlank { "LinkBin user" }, "bio" to bio.trim().take(140), "hideSeen" to hideSeen), SetOptions.merge()).await()
        // keep my name fresh in my chats
        try {
            d.collection("chats").whereArrayContains("members", me).get().await().documents.forEach { c ->
                c.reference.update("names.$me", name.trim()).await()
            }
        } catch (_: Exception) { }
    }

    suspend fun setAvatar(bytes: ByteArray?) {
        val d = db() ?: return
        val me = uid() ?: return
        d.collection("users").document(me).update(mapOf("avatar" to (bytes?.let { Blob.fromBytes(it) } ?: FieldValue.delete()))).await()
    }

    private val USERNAME = Regex("^[a-z][a-z0-9_]{4,31}$")

    /** Claims an @username. Returns an error message, or null when it worked. */
    suspend fun setUsername(raw: String): String? {
        val d = db() ?: return "Not connected"
        val me = uid() ?: return "Sign in first"
        val name = raw.trim().removePrefix("@").lowercase()
        val old = try { d.collection("users").document(me).get().await().getString("username") ?: "" } catch (e: Exception) { "" }
        if (name.isEmpty()) {
            if (old.isNotBlank()) try { d.collection("usernames").document(old).delete().await() } catch (_: Exception) { }
            d.collection("users").document(me).update("username", "").await()
            return null
        }
        if (!USERNAME.matches(name)) return "Use 5–32 letters, numbers or _ and start with a letter"
        if (name == old) return null
        return try {
            d.runTransaction { t ->
                val ref = d.collection("usernames").document(name)
                val snap = t.get(ref)
                if (snap.exists() && snap.getString("uid") != me) throw IllegalStateException("taken")
                t.set(ref, mapOf("uid" to me))
                t.update(d.collection("users").document(me), "username", name)
                true
            }.await()
            if (old.isNotBlank()) try { d.collection("usernames").document(old).delete().await() } catch (_: Exception) { }
            null
        } catch (e: Exception) {
            if (e.message?.contains("taken") == true || e.cause?.message?.contains("taken") == true) "@$name is taken" else (e.message ?: "Could not save")
        }
    }

    /** "I'm here": updates last seen. */
    suspend fun ping() {
        val me = uid() ?: return
        try { db()?.collection("users")?.document(me)?.update("seen", FieldValue.serverTimestamp())?.await() } catch (_: Exception) { }
    }

    private val cache = HashMap<String, Soul>()

    suspend fun user(id: String, fresh: Boolean = false): Soul? {
        if (!fresh) cache[id]?.let { return it }
        val d = db() ?: return null
        return try { soul(d.collection("users").document(id).get().await()).also { cache[id] = it } } catch (e: Exception) { cache[id] }
    }

    fun listenUser(id: String, cb: (Soul) -> Unit): ListenerRegistration? =
        db()?.collection("users")?.document(id)?.addSnapshotListener { s, _ -> if (s != null && s.exists()) soul(s).also { cache[id] = it; cb(it) } }

    private suspend fun byUsername(name: String): Soul? {
        val d = db() ?: return null
        val id = d.collection("usernames").document(name.removePrefix("@").lowercase()).get().await().getString("uid") ?: return null
        return user(id, fresh = true)
    }

    /** Finds someone by Soul ID, @username or email. */
    suspend fun find(query: String): Soul? {
        val d = db() ?: return null
        val q = query.trim()
        if (q.isEmpty()) return null
        return try {
            when {
                q.startsWith("@") -> byUsername(q)
                q.contains('@') -> d.collection("users").whereEqualTo("emailLower", q.lowercase()).limit(1).get().await().documents.firstOrNull()?.let { soul(it) }
                else -> {
                    val clean = q.uppercase().replace(" ", "").replace("-", "").removePrefix("SOUL")
                    val byCode = if (clean.length in 6..8 && clean.all { it.isLetterOrDigit() })
                        d.collection("users").whereEqualTo("code", clean).limit(1).get().await().documents.firstOrNull()?.let { soul(it) } else null
                    byCode ?: if (USERNAME.matches(q.lowercase())) byUsername(q) else null
                }
            }
        } catch (e: Exception) { null }
    }

    // ------------------------------------------------------------------ chats

    suspend fun openDirect(me: Soul, other: Soul): String {
        val d = db() ?: throw IllegalStateException("Not connected")
        if (other.uid == me.uid) return savedChat(me)
        val id = listOf(me.uid, other.uid).sorted().joinToString("_")
        d.collection("chats").document(id).set(
            mapOf(
                "members" to listOf(me.uid, other.uid).sorted(), "type" to "direct", "group" to false,
                "names" to mapOf(me.uid to me.name, other.uid to other.name), "photos" to mapOf(me.uid to me.photo, other.uid to other.photo)
            ), SetOptions.merge()
        ).await()
        return id
    }

    suspend fun savedChat(me: Soul): String {
        val d = db() ?: throw IllegalStateException("Not connected")
        val id = "saved_" + me.uid
        d.collection("chats").document(id).set(
            mapOf("members" to listOf(me.uid), "type" to "saved", "group" to false, "names" to mapOf(me.uid to me.name), "title" to "Saved Messages"),
            SetOptions.merge()
        ).await()
        return id
    }

    private fun randomCode(n: Int = 8): String {
        val a = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; val r = SecureRandom()
        return (1..n).map { a[r.nextInt(a.length)] }.joinToString("")
    }

    /** New group or channel. Channels: only admins post; anyone with the invite code can join. */
    suspend fun createRoom(me: Soul, title: String, about: String, people: List<Soul>, channel: Boolean, avatar: ByteArray?): String {
        val d = db() ?: throw IllegalStateException("Not connected")
        val all = (people + me).distinctBy { it.uid }
        val ref = d.collection("chats").document()
        val code = randomCode()
        val now = System.currentTimeMillis()
        val data = mutableMapOf<String, Any>(
            "type" to if (channel) "channel" else "group", "group" to true, "members" to all.map { it.uid }, "admins" to listOf(me.uid), "owner" to me.uid,
            "names" to all.associate { it.uid to it.name }, "photos" to all.associate { it.uid to it.photo }, "title" to title.trim().ifBlank { if (channel) "Channel" else "Group" },
            "about" to about.trim(), "lastText" to if (channel) "Channel created" else "${me.name} created the group", "lastFrom" to me.uid, "lastAt" to now,
            "invite" to code, "joinable" to channel, "count" to 0L
        )
        if (avatar != null) data["avatar"] = Blob.fromBytes(avatar)
        ref.set(data).await()
        try { d.collection("invites").document(code).set(mapOf("chat" to ref.id, "title" to data["title"]!!, "type" to data["type"]!!, "by" to me.uid)).await() } catch (_: Exception) { }
        ref.collection("messages").add(mapOf("from" to me.uid, "fromName" to me.name, "kind" to "system", "text" to data["lastText"]!!, "at" to now)).await()
        return ref.id
    }

    /** Joins a group or channel with its invite code. Returns the chat id. */
    suspend fun join(me: Soul, rawCode: String): String {
        val d = db() ?: throw IllegalStateException("Not connected")
        val code = rawCode.trim().substringAfterLast('/').substringAfterLast(':').uppercase()
        val inv = d.collection("invites").document(code).get().await()
        val chatId = inv.getString("chat") ?: throw IllegalStateException("That invite code doesn't exist")
        d.collection("chats").document(chatId).update(
            mapOf("members" to FieldValue.arrayUnion(me.uid), "names.${me.uid}" to me.name, "photos.${me.uid}" to me.photo)
        ).await()
        try {
            d.collection("chats").document(chatId).collection("messages")
                .add(mapOf("from" to me.uid, "fromName" to me.name, "kind" to "system", "text" to "${me.name} joined", "at" to System.currentTimeMillis())).await()
        } catch (_: Exception) { }
        return chatId
    }

    suspend fun setJoinable(chatId: String, on: Boolean) { db()?.collection("chats")?.document(chatId)?.update("joinable", on)?.await() }

    suspend fun newInvite(chat: SoulChat, me: Soul): String {
        val d = db() ?: throw IllegalStateException("Not connected")
        if (chat.invite.isNotBlank()) try { d.collection("invites").document(chat.invite).delete().await() } catch (_: Exception) { }
        val code = randomCode()
        d.collection("invites").document(code).set(mapOf("chat" to chat.id, "title" to chat.title, "type" to chat.type, "by" to me.uid)).await()
        d.collection("chats").document(chat.id).update(mapOf("invite" to code, "joinable" to true)).await()
        return code
    }

    suspend fun editRoom(chatId: String, title: String, about: String, avatar: ByteArray?, clearAvatar: Boolean) {
        val m = mutableMapOf<String, Any>("title" to title.trim(), "about" to about.trim())
        if (avatar != null) m["avatar"] = Blob.fromBytes(avatar) else if (clearAvatar) m["avatar"] = FieldValue.delete()
        db()?.collection("chats")?.document(chatId)?.update(m)?.await()
    }

    suspend fun addMembers(chatId: String, people: List<Soul>, me: Soul) {
        if (people.isEmpty()) return
        val m = mutableMapOf<String, Any>("members" to FieldValue.arrayUnion(*people.map { it.uid }.toTypedArray()))
        people.forEach { m["names.${it.uid}"] = it.name; m["photos.${it.uid}"] = it.photo }
        val d = db() ?: return
        d.collection("chats").document(chatId).update(m).await()
        d.collection("chats").document(chatId).collection("messages").add(
            mapOf("from" to me.uid, "fromName" to me.name, "kind" to "system", "text" to "${me.name} added ${people.joinToString { it.name }}", "at" to System.currentTimeMillis())
        ).await()
    }

    suspend fun removeMember(chatId: String, uid: String) { db()?.collection("chats")?.document(chatId)?.update(mapOf("members" to FieldValue.arrayRemove(uid), "admins" to FieldValue.arrayRemove(uid)))?.await() }
    suspend fun setAdmin(chatId: String, uid: String, on: Boolean) {
        db()?.collection("chats")?.document(chatId)?.update("admins", if (on) FieldValue.arrayUnion(uid) else FieldValue.arrayRemove(uid))?.await()
    }

    suspend fun leave(chat: SoulChat, me: Soul) {
        val d = db() ?: return
        if (!chat.isDirect && !chat.isSaved) try {
            d.collection("chats").document(chat.id).collection("messages")
                .add(mapOf("from" to me.uid, "fromName" to me.name, "kind" to "system", "text" to "${me.name} left", "at" to System.currentTimeMillis())).await()
        } catch (_: Exception) { }
        try { d.collection("chats").document(chat.id).update(mapOf("members" to FieldValue.arrayRemove(me.uid), "admins" to FieldValue.arrayRemove(me.uid))).await() } catch (_: Exception) { }
    }

    fun listenChats(cb: (List<SoulChat>) -> Unit, err: (String) -> Unit): ListenerRegistration? {
        val d = db() ?: return null
        val me = uid() ?: return null
        return d.collection("chats").whereArrayContains("members", me).addSnapshotListener { s, e ->
            if (e != null) { err(e.message ?: "error"); return@addSnapshotListener }
            cb(s?.documents?.map { chat(it) }?.sortedByDescending { it.lastAt } ?: emptyList())
        }
    }

    fun listenChat(id: String, cb: (SoulChat) -> Unit): ListenerRegistration? =
        db()?.collection("chats")?.document(id)?.addSnapshotListener { s, _ -> if (s != null && s.exists()) cb(chat(s)) }

    fun listenMessages(chatId: String, limit: Long, cb: (List<SoulMsg>) -> Unit, err: (String) -> Unit): ListenerRegistration? {
        val d = db() ?: return null
        return d.collection("chats").document(chatId).collection("messages").orderBy("at", Query.Direction.ASCENDING).limitToLast(limit)
            .addSnapshotListener { s, e ->
                if (e != null) { err(e.message ?: "error"); return@addSnapshotListener }
                cb(s?.documents?.map { msg(it) } ?: emptyList())
            }
    }

    // ------------------------------------------------------------------ sending

    private suspend fun touch(chatId: String, me: Soul, preview: String, at: Long) {
        db()?.collection("chats")?.document(chatId)?.update(
            mapOf(
                "lastText" to preview.take(140), "lastFrom" to me.uid, "lastAt" to at, "read.${me.uid}" to at,
                "count" to FieldValue.increment(1), "readCount.${me.uid}" to FieldValue.increment(1), "typing.${me.uid}" to FieldValue.delete()
            )
        )?.await()
    }

    private fun base(me: Soul, kind: String, reply: SoulMsg?, fwd: String): MutableMap<String, Any> {
        val m = mutableMapOf<String, Any>("from" to me.uid, "fromName" to me.name, "kind" to kind, "at" to System.currentTimeMillis())
        if (reply != null) { m["replyId"] = reply.id; m["replyName"] = reply.fromName; m["replyText"] = reply.preview().take(120) }
        if (fwd.isNotBlank()) m["fwd"] = fwd
        return m
    }

    suspend fun send(chatId: String, me: Soul, kind: String, text: String, extra: Map<String, Any> = emptyMap(), reply: SoulMsg? = null, fwd: String = "") {
        val d = db() ?: throw IllegalStateException("Not connected")
        val m = base(me, kind, reply, fwd)
        m["text"] = text
        m.putAll(extra)
        d.collection("chats").document(chatId).collection("messages").add(m).await()
        val probe = SoulMsg("", me.uid, me.name, kind, text, extra["url"]?.toString() ?: "", extra["fileName"]?.toString() ?: "", 0, "", 0, false, 0, false, 0, "", "", "", "", emptyMap(), 0, null, 0, 0, emptyList(), emptyMap(), 0.0, 0.0)
        touch(chatId, me, probe.preview(), m["at"] as Long)
    }

    private fun scaled(bmp: Bitmap, max: Int): Bitmap {
        val s = minOf(1f, max.toFloat() / maxOf(bmp.width, bmp.height))
        return if (s >= 1f) bmp else Bitmap.createScaledBitmap(bmp, (bmp.width * s).toInt().coerceAtLeast(1), (bmp.height * s).toInt().coerceAtLeast(1), true)
    }

    private fun jpeg(bmp: Bitmap, q: Int): ByteArray = ByteArrayOutputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, q, it); it.toByteArray() }

    /** Decodes and shrinks a photo file. */
    fun loadScaled(f: File, max: Int): Bitmap? = try {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, o)
        var sample = 1
        while (o.outWidth / sample > max * 2 || o.outHeight / sample > max * 2) sample *= 2
        BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample })?.let { scaled(it, max) }
    } catch (e: Throwable) { null }

    fun smallJpeg(f: File, max: Int, q: Int): ByteArray? = loadScaled(f, max)?.let { jpeg(it, q) }

    /**
     * Sends a photo, video, voice note or any file in 700 KB pieces (free plan, no Firebase Storage).
     * Photos are shrunk to 1600 px. Anything over 10 MB is refused.
     */
    suspend fun sendFile(
        ctx: Context, chatId: String, me: Soul, file: File, name: String, mime: String, kind: String, caption: String = "",
        dur: Int = 0, reply: SoulMsg? = null, fwd: String = "", progress: (Float) -> Unit = {}
    ): String? = withContext(Dispatchers.IO) {
        val d = db() ?: return@withContext "Not connected"
        val isImage = kind == "image" && !mime.contains("gif")
        var w = 0; var h = 0; var thumb: ByteArray? = null; var duration = dur
        val bytes: ByteArray = if (isImage) {
            val bmp = loadScaled(file, 1600) ?: return@withContext "Can't read this photo"
            w = bmp.width; h = bmp.height
            thumb = jpeg(scaled(bmp, 48), 40)
            jpeg(bmp, 82)
        } else {
            if (file.length() > MAX_FILE) return@withContext "Files can be up to 10 MB on the free plan"
            if (kind == "video") try {
                val r = MediaMetadataRetriever(); r.setDataSource(file.path)
                r.frameAtTime?.let { f -> w = f.width; h = f.height; thumb = jpeg(scaled(f, 320), 60) }
                duration = ((r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L) / 1000).toInt()
                r.release()
            } catch (_: Throwable) { }
            file.readBytes()
        }
        if (bytes.isEmpty()) return@withContext "The file is empty"
        if (bytes.size > MAX_FILE) return@withContext "Files can be up to 10 MB on the free plan"
        val parts = (bytes.size + PART - 1) / PART
        val m = base(me, kind, reply, fwd)
        m["text"] = caption
        m["fileName"] = if (isImage && !name.endsWith(".jpg", true)) name.substringBeforeLast('.') + ".jpg" else name
        m["fileSize"] = bytes.size.toLong(); m["mime"] = if (isImage) "image/jpeg" else mime; m["parts"] = parts; m["uploading"] = true
        if (w > 0) { m["w"] = w; m["h"] = h }
        if (duration > 0) m["dur"] = duration
        thumb?.let { m["thumb"] = Blob.fromBytes(it) }
        val ref = d.collection("chats").document(chatId).collection("messages").document()
        try {
            ref.set(m).await()
            for (i in 0 until parts) {
                val chunk = bytes.copyOfRange(i * PART, minOf(bytes.size, (i + 1) * PART))
                ref.collection("parts").document(String.format(java.util.Locale.ROOT, "%05d", i)).set(mapOf("data" to Blob.fromBytes(chunk))).await()
                withContext(Dispatchers.Main) { progress((i + 1f) / parts) }
            }
            ref.update("uploading", false).await()
            // keep a copy so my own message opens instantly
            try {
                AttachmentCache.write(AttachmentCache.target(ctx.cacheDir, chatId, ref.id), bytes.size.toLong(), 1) { bytes }
            } catch (_: java.io.IOException) { }
            val probe = msgPreviewFor(kind, caption, m["fileName"].toString())
            touch(chatId, me, probe, m["at"] as Long)
            null
        } catch (e: Exception) { e.message ?: "Not sent" }
    }

    private fun msgPreviewFor(kind: String, caption: String, name: String) = when (kind) {
        "image" -> "📷 Photo" + if (caption.isNotBlank()) " · $caption" else ""
        "video" -> "🎬 Video" + if (caption.isNotBlank()) " · $caption" else ""
        "voice" -> "🎤 Voice message"
        "audio" -> "🎵 $name"
        else -> "📎 $name"
    }

    fun attachmentName(name: String): String = AttachmentCache.safeName(name)

    private fun complete(m: SoulMsg) = !m.deleted && !m.uploading &&
        m.fileSize in 1L..ChatRepo.MAX_FILE && m.parts.toLong() == (m.fileSize + PART - 1) / PART

    fun cached(ctx: Context, chatId: String, m: SoulMsg): File? {
        if (!complete(m)) return null
        return AttachmentCache.target(ctx.cacheDir, chatId, m.id).takeIf { it.isFile && it.length() == m.fileSize }
    }

    suspend fun file(ctx: Context, chatId: String, m: SoulMsg): File? = withContext(Dispatchers.IO) {
        if (!complete(m)) return@withContext null
        cached(ctx, chatId, m)?.let { return@withContext it }
        val d = db() ?: return@withContext null
        try {
            val docs = d.collection("chats").document(chatId).collection("messages").document(m.id)
                .collection("parts").limit(m.parts + 1L).get().await().documents
            if (docs.size != m.parts) return@withContext null
            // Older clients formatted part numbers using the sender's locale.
            val ordered = docs.sortedBy { it.id.toIntOrNull() ?: -1 }
            AttachmentCache.write(AttachmentCache.target(ctx.cacheDir, chatId, m.id), m.fileSize, m.parts) { i ->
                val part = ordered[i]
                val expected = minOf(PART, m.fileSize.toInt() - i * PART)
                if (part.id.toIntOrNull() != i) null
                else part.getBlob("data")?.toBytes()?.takeIf { it.size == expected }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) { null }
    }

    suspend fun namedCopy(ctx: Context, chatId: String, m: SoulMsg): File? = withContext(Dispatchers.IO) {
        val src = file(ctx, chatId, m) ?: return@withContext null
        val out = File(ctx.cacheDir, "souls/open/${src.name}/${attachmentName(m.fileName.ifBlank { m.id })}")
        try {
            if (!out.isFile || out.length() != m.fileSize) {
                AttachmentCache.write(out, m.fileSize, 1) { src.readBytes() }
            }
            out
        } catch (_: java.io.IOException) { null }
    }

    suspend fun edit(chatId: String, m: SoulMsg, text: String) {
        db()?.collection("chats")?.document(chatId)?.collection("messages")?.document(m.id)?.update(mapOf("text" to text, "edited" to System.currentTimeMillis()))?.await()
    }

    suspend fun deleteForAll(chatId: String, m: SoulMsg) {
        val d = db() ?: return
        val ref = d.collection("chats").document(chatId).collection("messages").document(m.id)
        try {
            if (m.parts > 0) ref.collection("parts").get().await().documents.forEach { it.reference.delete().await() }
            ref.update(mapOf("deleted" to true, "text" to "", "url" to "", "parts" to 0, "thumb" to FieldValue.delete(), "options" to FieldValue.delete())).await()
        } catch (_: Exception) { }
    }

    suspend fun react(chatId: String, m: SoulMsg, emoji: String?) {
        val me = uid() ?: return
        db()?.collection("chats")?.document(chatId)?.collection("messages")?.document(m.id)
            ?.update("reactions.$me", if (emoji.isNullOrBlank() || m.reactions[me] == emoji) FieldValue.delete() else emoji)?.await()
    }

    suspend fun vote(chatId: String, m: SoulMsg, option: Int) {
        val me = uid() ?: return
        db()?.collection("chats")?.document(chatId)?.collection("messages")?.document(m.id)
            ?.update("votes.$me", if (m.votes[me]?.toInt() == option) FieldValue.delete() else option.toLong())?.await()
    }

    suspend fun pin(chatId: String, m: SoulMsg?) {
        db()?.collection("chats")?.document(chatId)?.update("pinned", if (m == null) FieldValue.delete() else mapOf("id" to m.id, "text" to m.preview().take(100)))?.await()
    }

    suspend fun typing(chatId: String) {
        val me = uid() ?: return
        try { db()?.collection("chats")?.document(chatId)?.update("typing.$me", System.currentTimeMillis())?.await() } catch (_: Exception) { }
    }

    suspend fun markRead(chat: SoulChat, receipts: Boolean) {
        val me = uid() ?: return
        val m = mutableMapOf<String, Any>("readCount.$me" to chat.count)
        if (receipts || chat.isSaved) m["read.$me"] = System.currentTimeMillis()
        try { db()?.collection("chats")?.document(chat.id)?.update(m)?.await() } catch (_: Exception) { }
    }

    // ------------------------------------------------------------------ stories (24 hours)

    suspend fun postStory(me: Soul, kind: String, text: String, bg: Long, img: ByteArray?) {
        val d = db() ?: throw IllegalStateException("Not connected")
        val now = System.currentTimeMillis()
        val m = mutableMapOf<String, Any>("uid" to me.uid, "name" to me.name, "photo" to me.photo, "kind" to kind, "text" to text, "bg" to bg, "at" to now, "until" to now + 24 * 3600_000L)
        if (img != null) m["img"] = Blob.fromBytes(img)
        d.collection("stories").add(m).await()
    }

    fun listenStories(cb: (List<Story>) -> Unit): ListenerRegistration? {
        val d = db() ?: return null
        return d.collection("stories").whereGreaterThan("until", System.currentTimeMillis()).orderBy("until", Query.Direction.ASCENDING).limit(300)
            .addSnapshotListener { s, _ -> if (s != null) cb(s.documents.map { story(it) }.sortedBy { it.at }) }
    }

    suspend fun viewStory(s: Story) {
        val me = uid() ?: return
        if (s.uid == me || s.views.containsKey(me)) return
        try { db()?.collection("stories")?.document(s.id)?.update("views.$me", System.currentTimeMillis())?.await() } catch (_: Exception) { }
    }

    suspend fun deleteStory(s: Story) { try { db()?.collection("stories")?.document(s.id)?.delete()?.await() } catch (_: Exception) { } }

    /** Security rules for LinkSouls (paste in Firebase console → Firestore Database → Rules). */
    val RULES = """rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    function signedIn() { return request.auth != null; }
    match /users/{uid} {
      allow read: if signedIn();
      allow write: if signedIn() && request.auth.uid == uid;
    }
    match /usernames/{name} {
      allow read: if signedIn();
      allow create: if signedIn() && request.resource.data.uid == request.auth.uid;
      allow delete: if signedIn() && resource.data.uid == request.auth.uid;
    }
    match /invites/{code} {
      allow read: if signedIn();
      allow create: if signedIn() && request.resource.data.by == request.auth.uid;
      allow delete: if signedIn() && resource.data.by == request.auth.uid;
    }
    match /stories/{id} {
      allow read: if signedIn();
      allow create: if signedIn() && request.resource.data.uid == request.auth.uid;
      allow delete: if signedIn() && resource.data.uid == request.auth.uid;
      allow update: if signedIn() && (resource.data.uid == request.auth.uid || request.resource.data.diff(resource.data).affectedKeys().hasOnly(['views']));
    }
    match /chats/{chatId} {
      function chatDoc() { return get(/databases/$(database)/documents/chats/$(chatId)).data; }
      function isMember() { return signedIn() && request.auth.uid in chatDoc().members; }
      function canPost() { return chatDoc().get('type', 'direct') != 'channel' || request.auth.uid in chatDoc().get('admins', []); }
      allow read: if signedIn() && request.auth.uid in resource.data.members;
      allow create: if signedIn() && request.auth.uid in request.resource.data.members;
      allow update: if signedIn() && (request.auth.uid in resource.data.members ||
        (resource.data.get('joinable', false) == true && request.resource.data.diff(resource.data).affectedKeys().hasOnly(['members', 'names', 'photos'])
          && request.resource.data.members.hasAll(resource.data.members) && request.resource.data.members.size() == resource.data.members.size() + 1
          && request.auth.uid in request.resource.data.members));
      match /messages/{m} {
        allow read: if isMember();
        allow create: if isMember() && request.resource.data.from == request.auth.uid && (canPost() || request.resource.data.kind == 'system');
        allow update: if isMember() && (resource.data.from == request.auth.uid || request.resource.data.diff(resource.data).affectedKeys().hasOnly(['reactions', 'votes']));
        allow delete: if isMember() && resource.data.from == request.auth.uid;
        match /parts/{p} {
          allow read: if isMember();
          allow create, delete: if isMember() && get(/databases/$(database)/documents/chats/$(chatId)/messages/$(m)).data.from == request.auth.uid;
        }
      }
    }
  }
}"""
}
