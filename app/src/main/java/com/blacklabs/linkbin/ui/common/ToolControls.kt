package com.blacklabs.linkbin.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Scroll horizontally when a translated label or larger system font needs more room. */
@Composable
internal fun ToolControls(
    summary: String,
    options: List<String>,
    selected: String = "",
    onPick: (String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    LazyRow(
        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(20.dp)).background(Brush.horizontalGradient(
                listOf(cs.primaryContainer, cs.surfaceContainerHigh))),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(horizontal = 10.dp)
    ) {
        item { Text(summary, Modifier.padding(end = 6.dp), color = cs.onPrimaryContainer,
            style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold) }
        items(options.size) { i ->
            val option = options[i]
            FilterChip(selected = selected == option, onClick = { onPick(option) }, label = { Text(option) },
                shape = RoundedCornerShape(14.dp),
                colors = FilterChipDefaults.filterChipColors(containerColor = cs.surface,
                    selectedContainerColor = cs.primary, selectedLabelColor = cs.onPrimary))
        }
    }
}
