package com.blacklabs.linkbin.ui.reader

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import com.blacklabs.linkbin.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import com.blacklabs.linkbin.Opener
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.ui.common.Favicon

@Composable
fun ReaderScreen(vm: VaultViewModel, id: Long) {
    val ctx = LocalContext.current
    val link by vm.repo.observeLink(id).collectAsStateWithLifecycle(null)
    var fetching by remember { mutableStateOf(false) }
    val l = link
    LaunchedEffect(fetching) {
        if (fetching) {
            delay(20_000)
            fetching = false
        }
    }
    val hasSnapshot = l?.hasSnapshot ?: false
    val text by produceState<String?>(null, id, hasSnapshot) {
        value = if (hasSnapshot) vm.repo.snapshotText(id) else null
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { vm.closeOverlay() }) { Icon(Icons.Rounded.ArrowBack, "Back") }
                Text(
                    l?.domain ?: "", style = MaterialTheme.typography.titleMedium, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
                )
                if (l != null) {
                    IconButton(onClick = { Opener.open(ctx, l.url, "external") }) { Icon(Icons.Rounded.OpenInNew, "Open original") }
                }
            }
            if (l == null) {
                CircularProgressIndicator(Modifier.padding(24.dp))
            } else {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                    if (l.imageUrl.isNotBlank()) {
                        AsyncImage(
                            model = l.imageUrl, contentDescription = null, contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(16.dp))
                        )
                    }
                    Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Favicon(l.faviconUrl, l.domain, 24.dp)
                        Text(l.domain, modifier = Modifier.padding(start = 8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(l.displayTitle(), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 8.dp))
                    if (l.description.isNotBlank()) {
                        Text(l.description, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
                    }
                    if (l.notes.isNotBlank()) {
                        Text("Notes: ${l.notes}", color = MaterialTheme.colorScheme.tertiary, modifier = Modifier.padding(top = 8.dp))
                    }
                    val body = text
                    if (hasSnapshot && body != null) {
                        val words = remember(body) { Regex("\\S+").findAll(body).count() }
                        val size = vm.prefs.custom("reader.size", "17").toIntOrNull()?.coerceIn(14, 28) ?: 17
                        com.blacklabs.linkbin.ui.common.ToolControls("${(words + 199) / 200} min read", listOf("A−", "Reset", "A+")) {
                            vm.prefs.saveCustom("reader.size", when (it) { "A−" -> size - 2; "A+" -> size + 2; else -> 17 }.coerceIn(14, 28).toString())
                        }
                        Text(body, fontSize = size.sp, lineHeight = (size * 1.6f).sp, modifier = Modifier.padding(top = 16.dp, bottom = 24.dp))
                        OutlinedButton(onClick = { vm.setKeepOffline(id, false) }, modifier = Modifier.padding(bottom = 24.dp)) {
                            Text("Remove offline copy")
                        }
                    } else if (fetching && !hasSnapshot) {
                        CircularProgressIndicator(Modifier.padding(24.dp))
                    } else {
                        Text(
                            "No offline copy yet. Save the page text to read it without internet.",
                            modifier = Modifier.padding(top = 16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(Modifier.padding(top = 8.dp, bottom = 24.dp)) {
                            Button(onClick = { fetching = true; vm.setKeepOffline(id, true) }) { Text("Save offline copy") }
                            OutlinedButton(onClick = { Opener.open(ctx, l.url, "external") }, modifier = Modifier.padding(start = 8.dp)) { Text("Open page") }
                        }
                    }
                }
            }
        }
    }
}
