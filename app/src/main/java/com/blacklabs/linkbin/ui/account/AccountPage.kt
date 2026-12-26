package com.blacklabs.linkbin.ui.account

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tune
import com.blacklabs.linkbin.ui.common.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.blacklabs.linkbin.Page
import com.blacklabs.linkbin.PinAsk
import com.blacklabs.linkbin.SnackEvent
import com.blacklabs.linkbin.Tab
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.ui.common.ChatMark
import com.blacklabs.linkbin.ui.common.AlertDialog
import com.blacklabs.linkbin.ui.common.sizeText
import com.blacklabs.linkbin.ui.settings.Group
import com.blacklabs.linkbin.ui.settings.SettingsPage
import com.blacklabs.linkbin.ui.theme.LocalLook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Account: profile, what is stored, backups, security, looks, services, sharing and help. */
@Composable
fun AccountScreen(vm: VaultViewModel) {
    val shellBack = com.blacklabs.linkbin.ui.nav.LocalShellBack.current
    val prefs = vm.prefs
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val a = vm.auth.account
    val links by vm.allLinks.collectAsStateWithLifecycle()
    val files by vm.files.collectAsStateWithLifecycle()
    val folders by vm.folders.collectAsStateWithLifecycle()
    val tags by vm.tagCounts.collectAsStateWithLifecycle()
    val photoFile = remember { File(ctx.filesDir, "profile/photo.jpg") }
    var photoStamp by remember { mutableStateOf(prefs.custom("profile.photo", "")) }
    var editName by remember { mutableStateOf(false) }
    var signOutAsk by remember { mutableStateOf(false) }
    val name = prefs.custom("profile.name", "").ifBlank { a?.name ?: "LinkBin user" }
    val photoPick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    photoFile.parentFile?.mkdirs()
                    ctx.contentResolver.openInputStream(uri)?.use { i -> photoFile.outputStream().use { o -> i.copyTo(o) } }
                    true
                } catch (e: Exception) { false }
            }
            if (ok) { photoStamp = System.currentTimeMillis().toString(); prefs.saveCustom("profile.photo", photoStamp) }
        }
    }
    fun pin(target: String, label: String) { vm.pinAsk = PinAsk(target, label, 0xFF12857A) }

    SettingsPage("Account", null, onBack = { shellBack?.invoke() }) {
        // profile card
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Brush.linearGradient(listOf(Color(0xFF10243E), Color(0xFF075750))))) {
            Column(Modifier.fillMaxWidth().padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(
                        Modifier.size(68.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.25f)).clickable { photoPick.launch("image/*") },
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            photoStamp.isNotBlank() && photoFile.exists() -> AsyncImage(coil.request.ImageRequest.Builder(ctx).data(photoFile).memoryCacheKey("profile$photoStamp").diskCacheKey("profile$photoStamp").build(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            a != null && a.photo.isNotBlank() -> AsyncImage(a.photo, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            else -> Text(name.take(1).uppercase(), color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Column(Modifier.weight(1f).clickable { editName = true }) {
                        Text(if (a == null) "LOCAL PROFILE" else "MY ACCOUNT", color = Color(0xFF88EDE0), fontSize = 11.sp, letterSpacing = 1.sp)
                        Text(name, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
                        if (a != null && a.email.isNotBlank()) Text(a.email, color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
                        Text(
                            if (a != null) "Signed in with ${providerLabel(a.provider)}" else "Not signed in · everything stays on this phone",
                            color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 16.dp).clip(RoundedCornerShape(18.dp))
                    .background(Color.White.copy(alpha=.1f)).padding(vertical=12.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Stat("${links.size}", "Links"); Stat("${files.size}", "Files"); Stat("${folders.size}", "Bins"); Stat("${tags.size}", "Tags")
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton({ editName = true }) { Text("Edit profile", color = Color.White) }
                    TextButton({ vm.page = Page.BACKUP }) { Text("Backup & restore", color = Color(0xFF92F4DF)) }
                }
            }
        }

        Group("Profile") {
            Item(Icons.Rounded.Edit, "Display name", name) { editName = true }
            Item(Icons.Rounded.Photo, "Profile photo", if (photoStamp.isNotBlank()) "Tap to change · hold to remove" else "Pick a photo from your phone",
                onLong = { photoFile.delete(); photoStamp = ""; prefs.saveCustom("profile.photo", "") }) { photoPick.launch("image/*") }
            if (a == null) Item(Icons.AutoMirrored.Rounded.Login, "Sign in", "Google and more · needed for Google Drive backups") { vm.page = Page.AUTH }
        }
        Group("Your data") {
            Item(Icons.Rounded.CloudSync, "Backup & restore", "Phone, file and Google Drive · automatic schedules", onLong = { pin("page:BACKUP", "Backup") }) { vm.page = Page.BACKUP }
            Item(Icons.Rounded.Storage, "Storage used", sizeText(files.sumOf { it.size }) + " in ${files.size} files") { vm.page = null; vm.tab = Tab.FILES }
            Item(Icons.Rounded.Bookmarks, "Import Chrome bookmarks", "Bring your bookmarks into LinkBin") { vm.page = Page.CHROME }
            Item(Icons.Rounded.DeleteForever, "Erase everything", "Start fresh (in Backup & restore, with a safety question)") { vm.page = Page.BACKUP }
        }
        Group("Security") {
            Item(Icons.Rounded.Lock, "App lock", "PIN and fingerprint for LinkBin") { vm.page = null; vm.tab = Tab.SETTINGS }
            Item(Icons.Rounded.Key, "Passwords & 2FA codes", "Locked password manager, authenticator and autofill", onLong = { pin("page:PASSWORDS", "Passwords") }) { vm.page = Page.PASSWORDS }
        }
        Group("Make it yours") {
            Item(Icons.Rounded.Tune, "Customizations", "Themes, bottom bar, icon, fonts, popups", onLong = { pin("page:CUSTOMS", "Customizations") }) { vm.page = Page.CUSTOMS }
            Item(Icons.Rounded.Palette, "Themes", "Pick one or let it change by itself", onLong = { pin("page:THEME", "Themes") }) { vm.page = Page.THEME }
            Item(Icons.Rounded.Apps, "App icon", "Shape and colour on your home screen") { vm.page = Page.ICONS }
        }
        Group("Chat & phone care") {
            Item({ ChatMark(Modifier.size(40.dp)) }, "Chat", "Talk with LinkBin users · send links, files and folders", onLong = { pin("page:CHATS", "Chat") }) { vm.page = Page.CHATS }
            Item(Icons.Rounded.Storage, "Cleaner & hibernator", "Stop background apps and clear cache", onLong = { pin("page:CLEANER", "Cleaner") }) { vm.page = Page.CLEANER }
            Item(Icons.Rounded.Speed, "Speed test & network", "Internet speed, signal, Wi-Fi, ping", onLong = { pin("page:NETWORK", "Speed test") }) { vm.page = Page.NETWORK }
            Item(Icons.Rounded.SdStorage, "File explorer", "Every file on your phone", onLong = { pin("page:FILEMANAGER", "Files") }) { vm.page = Page.FILEMANAGER }
        }
        Group("Apps & web") {
            Item(Icons.Rounded.Language, "Apps & services", "Canva, Adobe, Gemini, YouTube… in folders", onLong = { pin("page:SERVICES", "Services") }) { vm.page = Page.SERVICES }
            Item(Icons.Rounded.Public, "Browser", "Mobile and desktop sites inside LinkBin", onLong = { pin("web:https://www.google.com", "Browser") }) { vm.openWeb("https://www.google.com") }
        }
        Group("Share & help") {
            Item(Icons.Rounded.Share, "Share LinkBin", "Send this app to a friend (APK)") {
                scope.launch {
                    val f = withContext(Dispatchers.IO) {
                        try {
                            val out = File(ctx.cacheDir, "share/LinkBin.apk"); out.parentFile?.mkdirs()
                            File(ctx.applicationInfo.sourceDir).copyTo(out, overwrite = true); out
                        } catch (e: Exception) { null }
                    }
                    if (f == null) vm.say("Could not prepare the app file") else {
                        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", f)
                        ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("application/vnd.android.package-archive")
                            .putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Share LinkBin"))
                    }
                }
            }
            Item(Icons.Rounded.Email, "Send feedback", "Tell Mr Malic Muneeb what to add next") {
                try {
                    ctx.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).putExtra(Intent.EXTRA_SUBJECT, "LinkBin feedback"))
                } catch (e: Exception) { vm.say("No email app found") }
            }
            Item(Icons.Rounded.Info, "About LinkBin", "Version, features and credits") { vm.page = Page.ABOUT }
            Item(Icons.Rounded.Brush, "Made by", "Mr Malic Muneeb · Black Labs Tech") { }
        }
        if (a != null) Group("Sign out") {
            Item(Icons.AutoMirrored.Rounded.Logout, "Sign out", "Your links and files stay on this phone") { signOutAsk = true }
        }
    }

    if (editName) {
        var t by remember { mutableStateOf(name) }
        AlertDialog(
            onDismissRequest = { editName = false },
            title = { Text("Display name") },
            text = { OutlinedTextField(t, { t = it }, singleLine = true) },
            confirmButton = { TextButton(onClick = { prefs.saveCustom("profile.name", t.trim()); editName = false }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { editName = false }) { Text("Cancel") } }
        )
    }
    if (signOutAsk) {
        AlertDialog(
            onDismissRequest = { signOutAsk = false },
            title = { Text("Sign out?") },
            text = { Text("Your links, files and settings stay on this phone. Google Drive backups stop until you sign in again.") },
            confirmButton = { TextButton(onClick = { signOutAsk = false; vm.auth.signOut(); vm.page = null; vm.snack = SnackEvent("Signed out. Your links stay on this phone") }) { Text("Sign out") } },
            dismissButton = { TextButton(onClick = { signOutAsk = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun Stat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text(label, color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
    }
}

@Composable
private fun Item(icon: ImageVector, title: String, sub: String, onLong: (() -> Unit)? = null, onClick: () -> Unit) {
    val look = LocalLook.current
    Item({
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(look.accent.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = look.accent, modifier = Modifier.size(21.dp))
        }
    }, title, sub, onLong, onClick)
}

@Composable
private fun Item(leading: @Composable () -> Unit, title: String, sub: String, onLong: (() -> Unit)? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).combinedClickable(onClick = onClick, onLongClick = onLong).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        leading()
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(sub, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
