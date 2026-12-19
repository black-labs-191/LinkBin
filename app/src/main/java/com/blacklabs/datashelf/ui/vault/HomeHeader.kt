package com.blacklabs.datashelf.ui.vault

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import com.blacklabs.datashelf.ui.common.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.blacklabs.datashelf.R
import com.blacklabs.datashelf.VaultViewModel

val HeaderStyles = listOf(
    "logo" to "Logo, name and search",
    "title" to "Big title and search",
    "inline" to "Logo inside the search bar",
    "card" to "Welcome card with counts",
    "compact" to "Compact, logo and search in one row",
    "search" to "Search only"
)

@Composable
private fun SearchField(text: String, onText: (String) -> Unit, modifier: Modifier = Modifier, leading: @Composable () -> Unit = { Icon(Icons.Rounded.Search, null) }) {
    OutlinedTextField(
        value = text, onValueChange = onText,
        placeholder = { Text("Search title, URL, domain, notes, tags", maxLines = 1) },
        leadingIcon = leading,
        trailingIcon = { if (text.isNotEmpty()) IconButton(onClick = { onText("") }) { Icon(Icons.Rounded.Close, "Clear") } },
        singleLine = true, shape = RoundedCornerShape(28.dp), modifier = modifier
    )
}

/** The top part of the Vault: logo, name and the search bar, in the style chosen in Settings. */
@Composable
fun HomeHeader(vm: VaultViewModel, text: String, onText: (String) -> Unit) {
    val links by vm.allLinks.collectAsStateWithLifecycle()
    val folders by vm.folders.collectAsStateWithLifecycle()
    val logo = painterResource(R.drawable.linkbin_logo)
    val pad = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
    when (vm.prefs.headerStyle) {
        "search" -> SearchField(text, onText, pad.padding(vertical = 6.dp))
        "title" -> Column(pad.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column {
                Text("LinkBin", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold)
                Text("by Black Labs Tech", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            SearchField(text, onText, Modifier.fillMaxWidth())
        }
        "inline" -> SearchField(text, onText, pad.padding(vertical = 6.dp)) {
            Image(logo, null, Modifier.padding(start = 2.dp).size(26.dp), contentScale = androidx.compose.ui.layout.ContentScale.Fit)
        }
        "card" -> Surface(
            shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.primaryContainer,
            modifier = pad.padding(vertical = 6.dp)
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(logo, null, Modifier.size(46.dp), contentScale = androidx.compose.ui.layout.ContentScale.Fit)
                    Column(Modifier.padding(start = 12.dp)) {
                        Text("Your bin", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text("${links.count { !it.archived }} links · ${folders.size} folders", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
                SearchField(text, onText, Modifier.fillMaxWidth())
            }
        }
        "compact" -> Row(pad.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Image(logo, null, Modifier.size(38.dp), contentScale = androidx.compose.ui.layout.ContentScale.Fit)
            SearchField(text, onText, Modifier.weight(1f))
        }
        else -> Column(pad.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                com.blacklabs.datashelf.ui.common.LogoTitle(Modifier.weight(1f))
                com.blacklabs.datashelf.ui.common.ProfileAvatar(vm.auth.account, 40.dp) {
                    vm.page = if (vm.auth.account == null) com.blacklabs.datashelf.Page.AUTH else com.blacklabs.datashelf.Page.ACCOUNT
                }
            }
            SearchField(text, onText, Modifier.fillMaxWidth())
        }
    }
}
