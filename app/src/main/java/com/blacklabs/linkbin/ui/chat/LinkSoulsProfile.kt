package com.blacklabs.linkbin.ui.chat

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Help
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QrCode
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.chat.Chat
import com.blacklabs.linkbin.chat.ChatRepo
import com.blacklabs.linkbin.chat.ChatUser
import com.blacklabs.linkbin.ui.common.AlertDialog
import com.blacklabs.linkbin.ui.common.Icon
import com.blacklabs.linkbin.ui.common.ToolPill
import com.blacklabs.linkbin.ui.common.sizeText
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

/** Full LinkSouls profile & settings. */
@Composable
fun LinkSoulsProfile(vm: VaultViewModel, me: ChatUser, chats: List<Chat>, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = vm.prefs
    var section by remember { mutableStateOf("") }
    var name by remember { mutableStateOf(prefs.custom("profile.name", me.name)) }
    var about by remember { mutableStateOf(me.about) }
    var username by remember { mutableStateOf(me.username) }
    var statusEmoji by remember { mutableStateOf(me.statusEmoji) }
    var photo by remember { mutableStateOf(prefs.custom("profile.photo", me.photo)) }
    var qrAsk by remember { mutableStateOf(false) }
    var cropBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var deleteAsk by remember { mutableStateOf(false) }
    var logoutAsk by remember { mutableStateOf(false) }
    var logsAsk by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        ChatRepo.me()?.let { fresh ->
            about = fresh.about; username = fresh.username; statusEmoji = fresh.statusEmoji
            if (fresh.photo.isNotBlank()) photo = fresh.photo
            if (fresh.name.isNotBlank() && prefs.custom("profile.name", "").isBlank()) name = fresh.name
        }
    }
    BackHandler { if (section.isNotBlank()) section = "" else onBack() }

    val photoPick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            val bmp = withContext(Dispatchers.IO) {
                try {
                    val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@withContext null
                    val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
                    var sample = 1
                    while (o.outWidth / sample > 1200 || o.outHeight / sample > 1200) sample *= 2
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
                } catch (_: Exception) { null }
            }
            if (bmp != null) cropBitmap = bmp else vm.say("Could not open that photo")
        }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { if (section.isNotBlank()) section = "" else onBack() }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
                }
                Column {
                    Text(if (section.isBlank()) "LinkSouls profile" else section, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                    if (section.isBlank()) Text("Chat with other LinkBin users by Soul ID. No phone number needed.",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 30.dp)) {
                when (section) {
                    "" -> {
                        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(contentAlignment = Alignment.BottomEnd) {
                                Avatar(name.ifBlank { me.name }, photo, 104)
                                Box(
                                    Modifier.size(34.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary)
                                        .clickable { photoPick.launch("image/*") },
                                    contentAlignment = Alignment.Center
                                ) { Icon(Icons.Rounded.CameraAlt, "Change photo", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onPrimary) }
                            }
                            Text(name.ifBlank { me.name }, fontWeight = FontWeight.Bold, fontSize = 21.sp, modifier = Modifier.padding(top = 10.dp))
                            if (username.isNotBlank()) Text("@$username", color = MaterialTheme.colorScheme.primary, fontSize = 14.sp)
                            if (about.isNotBlank()) Text(about, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 30.dp, vertical = 2.dp))
                            if (statusEmoji.isNotBlank()) Text(statusEmoji, fontSize = 20.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { photoPick.launch("image/*") }) { Text("Change photo") }
                                if (photo.isNotBlank()) TextButton(onClick = {
                                    photo = ""; prefs.saveCustom("profile.photo", "")
                                    scope.launch { ChatRepo.updateProfile(null, null, null, ""); vm.say("Photo removed") }
                                }) { Text("Remove") }
                            }
                        }
                        SoulIdCard(me.code, username,
                            onCopy = { vm.say("Soul ID copied") },
                            onShare = { shareText(ctx, inviteText(me, username)) },
                            onQr = { qrAsk = true })
                        Text(
                            "Anyone with your Soul ID or @username can message you on LinkSouls. Your chats and Soul ID stay the same across LinkBin updates.",
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                        )
                        SectionRow(Icons.Rounded.Person, "Profile", "Name, @username, about, status") { section = "Profile" }
                        SectionRow(Icons.Rounded.Lock, "Privacy", "Last seen, photo, receipts, blocked") { section = "Privacy" }
                        SectionRow(Icons.Rounded.Notifications, "Notifications", "Tone, vibration, popup, mute all") { section = "Notifications" }
                        SectionRow(Icons.Rounded.Palette, "Chats", "Theme, wallpaper, text size, downloads") { section = "Chats" }
                        SectionRow(Icons.Rounded.Storage, "Storage & data", "Usage per chat, cache, network") { section = "Storage & data" }
                        SectionRow(Icons.Rounded.Person, "Account", "Sign-in, log out, delete LinkSouls data") { section = "Account" }
                        SectionRow(Icons.Rounded.Help, "Help", "What is LinkSouls, FAQ, version") { section = "Help" }
                    }
                    "Profile" -> {
                        SettingsCard {
                            Text("Display name", fontWeight = FontWeight.SemiBold)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(name, { name = it }, singleLine = true, modifier = Modifier.weight(1f))
                                TextButton(onClick = {
                                    prefs.saveCustom("profile.name", name.trim())
                                    scope.launch { ChatRepo.updateProfile(name.trim(), null, null, null); vm.say("Name saved") }
                                }) { Text("Save") }
                            }
                            Text("@username", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
                            Text("Optional. Unique across LinkSouls — people can find you by @username instead of Soul ID.",
                                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(username, { username = it.removePrefix("@").lowercase() }, singleLine = true,
                                    placeholder = { Text("username") }, modifier = Modifier.weight(1f))
                                TextButton(onClick = {
                                    scope.launch {
                                        if (username.isBlank()) { ChatRepo.releaseUsername(); vm.say("Username removed") }
                                        else vm.say(ChatRepo.claimUsername(username) ?: "You are now @$username")
                                    }
                                }) { Text("Claim") }
                            }
                            Text("About / bio", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
                            OutlinedTextField(about, { about = it.take(160) }, placeholder = { Text("Hey! I'm on LinkSouls") }, modifier = Modifier.fillMaxWidth())
                            Text("Status emoji", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf("😀", "🎧", "📚", "💼", "🌙", "✈️", "🏋️", "❤️").forEach { e ->
                                    Box(
                                        Modifier.size(40.dp).clip(CircleShape)
                                            .background(if (statusEmoji == e) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer)
                                            .clickable { statusEmoji = if (statusEmoji == e) "" else e },
                                        contentAlignment = Alignment.Center
                                    ) { Text(e, fontSize = 20.sp) }
                                }
                            }
                            Button(onClick = {
                                scope.launch { ChatRepo.updateProfile(null, about.trim(), statusEmoji, null); vm.say("Profile saved") }
                            }, modifier = Modifier.padding(top = 12.dp)) { Text("Save about & status") }
                        }
                    }
                    "Privacy" -> PrivacySection(vm, me)
                    "Notifications" -> NotificationsSection(vm)
                    "Chats" -> ChatsSettingsSection(vm)
                    "Storage & data" -> StorageSection(vm, me, chats)
                    "Account" -> {
                        val user = try { FirebaseAuth.getInstance().currentUser } catch (_: Throwable) { null }
                        SettingsCard {
                            Text("Signed in", fontWeight = FontWeight.SemiBold)
                            Text(
                                when {
                                    user == null -> "Not signed in"
                                    !user.email.isNullOrBlank() -> user.email!!
                                    else -> user.displayName ?: "LinkBin account"
                                },
                                fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val providers = user?.providerData?.map { it.providerId }?.filter { it != "firebase" }.orEmpty()
                            if (providers.isNotEmpty()) Text("Sign-in: ${providers.joinToString(", ")}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Soul ID ${me.code}" + if (username.isNotBlank()) " · @$username" else "", fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                            Text(
                                "LinkSouls messages live in Firestore, not in LinkBin file backups. Signing in on another phone restores your chats, groups, channels and Soul ID.",
                                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp)
                            )
                            TextButton(onClick = { logoutAsk = true }) {
                                Icon(Icons.Rounded.Logout, null); Text("  Log out")
                            }
                            TextButton(onClick = { deleteAsk = true }) {
                                Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error)
                                Text("  Delete my LinkSouls data", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                    "Help" -> {
                        val version = remember {
                            try { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "" } catch (_: Exception) { "" }
                        }
                        SettingsCard {
                            Text("What is LinkSouls?", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text("LinkSouls — chat with other LinkBin users by Soul ID. No phone number needed. Share links, files, photos, voice notes, groups and channels, all inside LinkBin.", fontSize = 14.sp)
                            Faq("How do I add someone?", "Tap New chat and type their Soul ID (like ${me.code}), @username or email. Or scan/share the QR from their Soul ID card.")
                            Faq("What is a Soul ID?", "Your permanent LinkSouls address. It never changes, even if you change your name, photo or @username.")
                            Faq("Groups vs channels?", "In a group everyone can talk. In a channel only admins post and subscribers read and react — good for announcements.")
                            Faq("Are calls available?", "Not yet. Voice and video calls are coming in a future update; voice messages work today.")
                            Faq("Where do messages live?", "In Firestore under your account. They are not part of LinkBin file backups, and signing in restores them.")
                            Faq("Why do notifications arrive late?", "LinkSouls checks for new messages about every 15 minutes (Android decides the exact time), because there is no push server yet.")
                            Text("LinkBin version $version", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 10.dp))
                            TextButton(onClick = { logsAsk = true }) { Text("Share diagnostics for support") }
                        }
                    }
                }
            }
        }
    }

    if (qrAsk) AlertDialog(
        onDismissRequest = { qrAsk = false },
        title = { Text("Your Soul ID") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                QrImage("linksouls:${me.code}")
                Text(me.code, fontWeight = FontWeight.Bold, fontSize = 22.sp, letterSpacing = 3.sp, modifier = Modifier.padding(top = 10.dp))
                if (username.isNotBlank()) Text("@$username", color = MaterialTheme.colorScheme.primary)
                Text("Scan or type this Soul ID in LinkBin → LinkSouls → New chat.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = { copyText(ctx, "Soul ID", me.code); vm.say("Soul ID copied") }) {
                    Icon(Icons.Rounded.ContentCopy, null); Text(" Copy")
                }
                TextButton(onClick = { shareText(ctx, inviteText(me, username)) }) {
                    Icon(Icons.Rounded.Share, null); Text(" Share invite")
                }
            }
        },
        dismissButton = { TextButton(onClick = { qrAsk = false }) { Text("Close") } }
    )
    cropBitmap?.let { bmp ->
        var zoom by remember { mutableFloatStateOf(1f) }
        AlertDialog(
            onDismissRequest = { cropBitmap = null },
            title = { Text("Crop photo") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(bmp.asImageBitmap(), null, Modifier.size(240.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                    Text("Zoom", fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                    Slider(zoom, { zoom = it }, valueRange = 1f..3f)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val source = bmp
                    cropBitmap = null
                    scope.launch {
                        val b64 = withContext(Dispatchers.IO) {
                            try {
                                val side = (minOf(source.width, source.height) / zoom).toInt().coerceAtLeast(32)
                                val cropped = Bitmap.createBitmap(source, (source.width - side) / 2, (source.height - side) / 2, side, side)
                                val scaled = Bitmap.createScaledBitmap(cropped, 320, 320, true)
                                val bytes = ByteArrayOutputStream().use { out -> scaled.compress(Bitmap.CompressFormat.JPEG, 80, out); out.toByteArray() }
                                "b64:" + android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
                            } catch (_: Throwable) { null }
                        }
                        if (b64 != null) {
                            photo = b64
                            prefs.saveCustom("profile.photo", b64)
                            ChatRepo.updateProfile(null, null, null, b64)
                            vm.say("Photo updated")
                        } else vm.say("Could not save that photo")
                    }
                }) { Text("Use photo") }
            },
            dismissButton = { TextButton(onClick = { cropBitmap = null }) { Text("Cancel") } }
        )
    }
    if (logoutAsk) AlertDialog(
        onDismissRequest = { logoutAsk = false },
        title = { Text("Log out?") },
        text = { Text("You'll stop receiving LinkSouls messages on this phone until you sign in again. Your chats, groups and Soul ID stay safe in your account.") },
        confirmButton = {
            TextButton(onClick = {
                logoutAsk = false
                scope.launch { ChatRepo.setPresence(false, prefs.custom("chat.privacy.hideLastSeen", "0") == "1") }
                try { FirebaseAuth.getInstance().signOut() } catch (_: Throwable) { }
                vm.say("Logged out")
                onBack()
            }) { Text("Log out") }
        },
        dismissButton = { TextButton(onClick = { logoutAsk = false }) { Text("Cancel") } }
    )
    if (deleteAsk) AlertDialog(
        onDismissRequest = { deleteAsk = false },
        title = { Text("Delete LinkSouls data?") },
        text = {
            Text("This removes your LinkSouls profile, @username and status, leaves every group and channel, and deletes messages you sent where possible. Other people's copies of chats remain. This cannot be undone.")
        },
        confirmButton = {
            TextButton(onClick = {
                deleteAsk = false
                scope.launch {
                    vm.say("Deleting LinkSouls data…")
                    ChatRepo.deleteMyData()
                    prefs.saveCustom("profile.photo", "")
                    vm.say("LinkSouls data deleted")
                    onBack()
                }
            }) { Text("Delete everything", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = { deleteAsk = false }) { Text("Cancel") } }
    )
    if (logsAsk) AlertDialog(
        onDismissRequest = { logsAsk = false },
        title = { Text("Share diagnostics?") },
        text = { Text("Only with your OK: this shares the app version, Android version and phone model as text so support can help. No messages, links or Soul ID are included.") },
        confirmButton = {
            TextButton(onClick = {
                logsAsk = false
                val version = try { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "?" } catch (_: Exception) { "?" }
                shareText(ctx, "LinkBin $version · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · ${Build.MANUFACTURER} ${Build.MODEL}")
            }) { Text("Share") }
        },
        dismissButton = { TextButton(onClick = { logsAsk = false }) { Text("Cancel") } }
    )
}

private fun inviteText(me: ChatUser, username: String): String =
    "Chat with me on LinkSouls! Open LinkBin → LinkSouls → New chat and enter my Soul ID ${me.code}" +
        if (username.isNotBlank()) " (or find @$username)" else ""

@Composable
private fun SectionRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(21.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SettingsCard(content: @Composable ColumnScopeContent) {
    Surface(
        shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { content() }
    }
}

private typealias ColumnScopeContent = androidx.compose.foundation.layout.ColumnScope.() -> Unit

@Composable
private fun Faq(q: String, a: String) {
    Column(Modifier.padding(top = 10.dp)) {
        Text(q, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Text(a, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ToggleRow(label: String, subtitle: String = "", checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, fontSize = 14.sp)
            if (subtitle.isNotBlank()) Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun PrivacySection(vm: VaultViewModel, me: ChatUser) {
    val prefs = vm.prefs
    val scope = rememberCoroutineScope()
    var hideLastSeen by remember { mutableStateOf(prefs.custom("chat.privacy.hideLastSeen", "0") == "1") }
    var hidePhoto by remember { mutableStateOf(prefs.custom("chat.privacy.hidePhoto", "0") == "1") }
    var hideAbout by remember { mutableStateOf(prefs.custom("chat.privacy.hideAbout", "0") == "1") }
    var receiptsOff by remember { mutableStateOf(prefs.custom("chat.privacy.receiptsOff", "0") == "1") }
    var groupAdd by remember { mutableStateOf(prefs.custom("chat.privacy.groupAdd", "everyone")) }
    var disappearDefault by remember { mutableStateOf(prefs.custom("chat.disappearDefault", "0").toLongOrNull() ?: 0L) }
    fun save() {
        prefs.saveCustom("chat.privacy.hideLastSeen", if (hideLastSeen) "1" else "0")
        prefs.saveCustom("chat.privacy.hidePhoto", if (hidePhoto) "1" else "0")
        prefs.saveCustom("chat.privacy.hideAbout", if (hideAbout) "1" else "0")
        prefs.saveCustom("chat.privacy.receiptsOff", if (receiptsOff) "1" else "0")
        prefs.saveCustom("chat.privacy.groupAdd", groupAdd)
        scope.launch {
            ChatRepo.setPrivacy(hideLastSeen, hidePhoto, hideAbout, receiptsOff, groupAdd)
            if (hideLastSeen) ChatRepo.setPresence(false, true)
        }
    }
    SettingsCard {
        ToggleRow("Hide last seen & online", "Others won't see when you were last active", hideLastSeen) { hideLastSeen = it; save() }
        ToggleRow("Hide profile photo", "Your photo is hidden in your profile view", hidePhoto) { hidePhoto = it; save() }
        ToggleRow("Hide about", "Your bio is hidden from other people", hideAbout) { hideAbout = it; save() }
        ToggleRow("Read receipts off", "Others won't see blue ticks from you — and you won't see theirs", receiptsOff) { receiptsOff = it; save() }
        Text("Who can add me to groups", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ToolPill(selected = groupAdd == "everyone", onClick = { groupAdd = "everyone"; save() }, label = { Text("Everyone") })
            ToolPill(selected = groupAdd == "nobody", onClick = { groupAdd = "nobody"; save() }, label = { Text("Nobody") })
        }
        Text("Default disappearing timer for new chats", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(0L to "Off", 24 * 3600L to "24 hours", 7 * 24 * 3600L to "7 days").forEach { (secs, label) ->
                ToolPill(selected = disappearDefault == secs, onClick = {
                    disappearDefault = secs
                    prefs.saveCustom("chat.disappearDefault", secs.toString())
                }, label = { Text(label) })
            }
        }
        Text("Existing chats keep their own timer (chat ⋮ → info).", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    SettingsCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Block, null, Modifier.size(20.dp))
            Text("  Blocked people", fontWeight = FontWeight.SemiBold)
        }
        val blocked = SoulLocal.all(prefs, SoulLocal.BLOCKED)
        val names = SoulLocal.blockedNames(prefs)
        var refresh by remember { mutableStateOf(0) }
        if (blocked.isEmpty()) Text("Nobody is blocked.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        blocked.forEach { uid ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(names[uid] ?: "LinkBin user", Modifier.weight(1f), fontSize = 14.sp)
                TextButton(onClick = {
                    SoulLocal.remove(prefs, SoulLocal.BLOCKED, uid)
                    SoulLocal.setBlockedName(prefs, uid, "")
                    refresh++
                    vm.say("Unblocked")
                }) { Text("Unblock") }
            }
        }
        if (refresh < 0) Text("")
    }
}

@Composable
private fun NotificationsSection(vm: VaultViewModel) {
    val ctx = LocalContext.current
    val prefs = vm.prefs
    var notify by remember { mutableStateOf(prefs.custom("chat.notify", "1") == "1") }
    var vibrate by remember { mutableStateOf(prefs.custom("chat.notify.vibrate", "1") == "1") }
    var popup by remember { mutableStateOf(prefs.custom("chat.notify.popup", "1") == "1") }
    var toneName by remember { mutableStateOf(prefs.custom("chat.notify.toneName", "Default")) }
    val tonePicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri: Uri? = if (Build.VERSION.SDK_INT >= 33)
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            else @Suppress("DEPRECATION") result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            if (uri != null) {
                val title = try { RingtoneManager.getRingtone(ctx, uri)?.getTitle(ctx) ?: "Custom" } catch (_: Exception) { "Custom" }
                prefs.saveCustom("chat.notify.tone", uri.toString())
                prefs.saveCustom("chat.notify.toneName", title)
                toneName = title
            } else {
                prefs.saveCustom("chat.notify.tone", "")
                prefs.saveCustom("chat.notify.toneName", "Silent")
                toneName = "Silent"
            }
        }
    }
    SettingsCard {
        ToggleRow("Message notifications", "Checked about every 15 minutes", notify) {
            notify = it; prefs.saveCustom("chat.notify", if (it) "1" else "0")
        }
        ToggleRow("Mute all", "Silence every LinkSouls chat", !notify) {
            notify = !it; prefs.saveCustom("chat.notify", if (notify) "1" else "0")
        }
        ToggleRow("Vibration", "", vibrate) { vibrate = it; prefs.saveCustom("chat.notify.vibrate", if (it) "1" else "0") }
        ToggleRow("Popup (heads-up)", "Show a banner at the top of the screen", popup) {
            popup = it; prefs.saveCustom("chat.notify.popup", if (it) "1" else "0")
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Notification tone", fontSize = 14.sp)
                Text(toneName, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = {
                val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                    putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
                    putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "LinkSouls tone")
                    putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
                    putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                }
                try { tonePicker.launch(intent) } catch (_: Exception) { vm.say("No tone picker on this phone") }
            }) { Text("Choose") }
        }
        Text("Per-chat mute lives in each chat's ⋮ menu and long-press on the chat list.",
            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun ChatsSettingsSection(vm: VaultViewModel) {
    val prefs = vm.prefs
    var theme by remember { mutableStateOf(prefs.custom("chat.theme", "app")) }
    var bubble by remember { mutableStateOf(prefs.custom("chat.bubble", "round")) }
    var textSize by remember { mutableStateOf(prefs.custom("chat.text", "m")) }
    var enterSend by remember { mutableStateOf(prefs.custom("chat.enter", "") == "1") }
    var ticks by remember { mutableStateOf(prefs.custom("chat.ticks", "1") == "1") }
    var autoWifi by remember { mutableStateOf(prefs.custom("chat.autoWifi", "1") == "1") }
    var autoMobile by remember { mutableStateOf(prefs.custom("chat.autoMobile", "0") == "1") }
    var saveGallery by remember { mutableStateOf(prefs.custom("chat.saveGallery", "0") == "1") }
    SettingsCard {
        Text("Default theme / wallpaper", fontWeight = FontWeight.SemiBold)
        ThemeChips(theme) { theme = it; prefs.saveCustom("chat.theme", it) }
        Text("Each chat can have its own theme (chat ⋮ → Chat theme / wallpaper).",
            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Bubbles", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("round" to "Round", "tail" to "With tail", "square" to "Square", "pill" to "Pill").forEach { (k, l) ->
                ToolPill(selected = bubble == k, onClick = { bubble = k; prefs.saveCustom("chat.bubble", k) }, label = { Text(l) })
            }
        }
        Text("Font size", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("s" to "Small", "m" to "Normal", "l" to "Large").forEach { (k, l) ->
                ToolPill(selected = textSize == k, onClick = { textSize = k; prefs.saveCustom("chat.text", k) }, label = { Text(l) })
            }
        }
        ToggleRow("Enter key sends", "", enterSend) { enterSend = it; prefs.saveCustom("chat.enter", if (it) "1" else "0") }
        ToggleRow("Show read ticks", "", ticks) { ticks = it; prefs.saveCustom("chat.ticks", if (it) "1" else "0") }
        Text("Media auto-download", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
        ToggleRow("On Wi-Fi", "", autoWifi) { autoWifi = it; prefs.saveCustom("chat.autoWifi", if (it) "1" else "0") }
        ToggleRow("On mobile data", "", autoMobile) { autoMobile = it; prefs.saveCustom("chat.autoMobile", if (it) "1" else "0") }
        ToggleRow("Save downloaded media to gallery", "Pictures/LinkSouls", saveGallery) {
            saveGallery = it; prefs.saveCustom("chat.saveGallery", if (it) "1" else "0")
        }
    }
}

@Composable
private fun StorageSection(vm: VaultViewModel, me: ChatUser, chats: List<Chat>) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var perChat by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    var sentBytes by remember { mutableStateOf(0L) }
    var receivedBytes by remember { mutableStateOf(0L) }
    var cacheBytes by remember { mutableStateOf(0L) }
    var loading by remember { mutableStateOf(true) }
    fun measureCache() {
        cacheBytes = File(ctx.cacheDir, "chat").walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }
    LaunchedEffect(chats.size) {
        loading = true
        val map = mutableMapOf<String, Long>()
        var sent = 0L; var received = 0L
        chats.forEach { c ->
            val msgs = ChatRepo.messagesOnce(c.id, 400)
            map[c.id] = msgs.sumOf { it.fileSize }
            sent += msgs.filter { it.from == me.uid }.sumOf { it.fileSize }
            received += msgs.filter { it.from != me.uid }.sumOf { it.fileSize }
        }
        perChat = map; sentBytes = sent; receivedBytes = received
        measureCache()
        loading = false
    }
    SettingsCard {
        Text("Attachment storage (estimate)", fontWeight = FontWeight.SemiBold)
        if (loading) Text("Measuring…", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        chats.sortedByDescending { perChat[it.id] ?: 0L }.forEach { c ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(c.titleFor(me.uid), c.photoFor(me.uid), 32)
                Text("  " + c.titleFor(me.uid), Modifier.weight(1f), fontSize = 14.sp, maxLines = 1)
                Text(sizeText(perChat[c.id] ?: 0L), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text("Downloaded cache on this phone: ${sizeText(cacheBytes)}", fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
        TextButton(onClick = {
            scope.launch {
                withContext(Dispatchers.IO) { File(ctx.cacheDir, "chat").deleteRecursively() }
                measureCache()
                vm.say("LinkSouls cache cleared")
            }
        }) { Text("Clear cache") }
        Text("Network usage (attachments, estimate)", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
        Text("Sent about ${sizeText(sentBytes)} · Received about ${sizeText(receivedBytes)}", fontSize = 13.sp)
        Text("Based on attachment sizes in your chats; message text is tiny by comparison.",
            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            "Backup note: LinkSouls history is stored in Firestore under your account and is not included in LinkBin file backups. Sign in to restore it.",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp)
        )
    }
}
