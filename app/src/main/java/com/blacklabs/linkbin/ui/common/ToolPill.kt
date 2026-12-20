package com.blacklabs.linkbin.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.blacklabs.linkbin.ui.theme.*

val LocalPill = compositionLocalOf { "theme" }

@Composable
internal fun ToolPill(
    selected: Boolean, onClick: () -> Unit, label: @Composable () -> Unit,
    modifier: Modifier = Modifier, enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null, trailingIcon: (@Composable () -> Unit)? = null,
    shape: Shape? = null, colors: SelectableChipColors? = null
) {
    val cs = MaterialTheme.colorScheme
    val art = if (shape != null) null else Studio.parse(LocalPill.current) ?: LocalLook.current.design?.art
    FilterChip(selected, onClick, label, modifier.ornament(art, if (selected) cs.onPrimary else cs.primary),
        enabled = enabled, leadingIcon = leadingIcon, trailingIcon = trailingIcon,
        shape = shape ?: art?.shape ?: RoundedCornerShape(16.dp, 16.dp, 16.dp, 5.dp),
        border = BorderStroke(1.dp, if (selected) cs.primary else cs.primary.copy(alpha = .24f)),
        colors = colors ?: FilterChipDefaults.filterChipColors(
            containerColor = cs.surfaceContainerLowest, labelColor = cs.onSurface,
            selectedContainerColor = cs.primary, selectedLabelColor = cs.onPrimary,
            selectedLeadingIconColor = cs.onPrimary, selectedTrailingIconColor = cs.onPrimary
        )
    )
}
