package com.blacklabs.linkbin.ui.tags

import com.blacklabs.linkbin.ui.common.ToolPill
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.OpenInNew
import com.blacklabs.linkbin.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.blacklabs.linkbin.VaultViewModel
import com.blacklabs.linkbin.ui.common.Favicon
import com.blacklabs.linkbin.ui.common.SingleInputDialog

@Composable
fun TagsScreen(vm: VaultViewModel, padding: PaddingValues) {
    val ctx = LocalContext.current
    val tags by vm.tagCounts.collectAsStateWithLifecycle()
    val domains by vm.domainCounts.collectAsStateWithLifecycle()
    val links by vm.allLinks.collectAsStateWithLifecycle()
    var showDomains by remember { mutableStateOf(false) }
    var term by remember { mutableStateOf("") }
    com.blacklabs.linkbin.InnerBackHandler(showDomains || term.isNotEmpty()) { showDomains = false; term = "" }
    var renaming by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            ToolPill(selected = !showDomains, onClick = { showDomains = false }, label = { Text("Tags (${tags.size})") })
            ToolPill(selected = showDomains, onClick = { showDomains = true }, label = { Text("Domains (${domains.size})") }, modifier = Modifier.padding(start = 8.dp))
        }
        androidx.compose.material3.OutlinedTextField(term, { term = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            placeholder = { Text(if (showDomains) "Find a domain" else "Find a tag") }, singleLine = true,
            shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
        if (!showDomains) {
            if (tags.isEmpty()) {
                Text("No tags yet. Add tags when saving a link, or set an auto-tag rule for a domain in Settings.", modifier = Modifier.padding(16.dp))
            }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = padding.calculateBottomPadding())) {
                items(tags.filter { it.first.contains(term.trim(), true) }, key = { it.first }) { (tag, count) ->
                    ListItem(
                        headlineContent = { Text("#$tag") },
                        supportingContent = { Text("$count link(s)") },
                        trailingContent = { IconButton(onClick = { renaming = tag }) { Icon(Icons.Rounded.Edit, "Rename or merge") } },
                        modifier = Modifier.clickable { vm.clearFilters(); vm.filterTag(tag) }
                    )
                }
            }
        } else {
            val icons = links.groupBy { it.domain }.mapValues { e -> e.value.firstOrNull { it.faviconUrl.isNotBlank() }?.faviconUrl ?: "" }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = padding.calculateBottomPadding())) {
                items(domains.filter { it.first.contains(term.trim(), true) }, key = { it.first }) { (domain, count) ->
                    val unread = links.filter { it.domain == domain && !it.read && !it.archived }
                    ListItem(
                        headlineContent = { Text(domain) },
                        supportingContent = { Text("$count link(s), ${unread.size} unread") },
                        leadingContent = { Favicon(icons[domain] ?: "", domain, 32.dp) },
                        trailingContent = {
                            if (unread.isNotEmpty()) {
                                IconButton(onClick = { vm.requestBatchOpen(ctx, unread) }) { Icon(Icons.Rounded.OpenInNew, "Open unread links of this domain") }
                            }
                        },
                        modifier = Modifier.clickable { vm.clearFilters(); vm.filterDomain(domain) }
                    )
                }
            }
        }
    }

    renaming?.let { old ->
        SingleInputDialog("Rename tag", "New name (blank removes the tag)", old, "Apply", { renaming = null }) { vm.renameTag(old, it) }
    }
}
