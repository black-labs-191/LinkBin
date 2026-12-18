package com.blacklabs.datashelf.ui.souls

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.blacklabs.datashelf.DataShelfApp
import com.blacklabs.datashelf.R
import com.blacklabs.datashelf.data.Prefs
import com.blacklabs.datashelf.ui.nav.SoulsBarIcon

private val logos = listOf(
    R.drawable.souls_choice_1,
    R.drawable.souls_choice_2,
    R.drawable.souls_choice_3,
    R.drawable.souls_choice_4,
    R.drawable.souls_choice_5,
    R.drawable.souls_choice_6,
    R.drawable.souls_choice_7,
    R.drawable.souls_choice_8,
    R.drawable.souls_choice_9,
    R.drawable.souls_choice_10,
    R.drawable.souls_choice_11,
    R.drawable.souls_choice_12,
    R.drawable.souls_choice_13,
    R.drawable.souls_choice_14,
    R.drawable.souls_choice_15,
    R.drawable.souls_choice_16,
    R.drawable.souls_choice_17,
    R.drawable.souls_choice_18,
    R.drawable.souls_choice_19,
    R.drawable.souls_choice_20,
    R.drawable.souls_choice_21,
    R.drawable.souls_choice_22,
    R.drawable.souls_choice_23,
    R.drawable.souls_choice_24
)

internal fun Prefs.soulLogo(small: Boolean = true): Int {
    val choice = custom("souls.logo.number", "0").toIntOrNull() ?: 0
    return logos.getOrNull(choice - 1) ?: if (small) R.drawable.linksouls_icon else R.drawable.linksouls_logo
}

@Composable
internal fun currentSoulLogo(small: Boolean = true): Int {
    val app = LocalContext.current.applicationContext as? DataShelfApp
    return app?.prefs?.soulLogo(small) ?: R.drawable.linksouls_icon
}

@Composable
internal fun LogoPicker(prefs: Prefs) {
    val active = prefs.soulLogo()
    val shape = RoundedCornerShape(16.dp)
    Text("LinkSouls logo", Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.titleMedium)
    LazyRow(contentPadding = PaddingValues(12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items((0..logos.size).toList()) { index ->
            val icon = logos.getOrNull(index - 1) ?: R.drawable.linksouls_icon
            val label = if (index == 0) "Default" else index.toString()
            Column(Modifier.clip(shape)
                .then(if (icon == active) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape) else Modifier)
                .clickable {
                    prefs.saveCustom("souls.logo.number", index.toString())
                    prefs.saveCustom("souls.mark", "logo")
                    SoulsBarIcon.style = "logo"
                }.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Image(painterResource(icon), "LinkSouls logo $label", Modifier.size(64.dp).clip(shape))
                Text(label, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
