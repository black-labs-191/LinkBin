package com.blacklabs.linkbin.ui.clone

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blacklabs.linkbin.apps.AppInfo
import com.blacklabs.linkbin.clone.CloneRecord
import com.blacklabs.linkbin.clone.MicroG
import com.blacklabs.linkbin.ui.common.Icon

/**
 * The guided part of Clone Space: the numbered setup steps, the microG
 * service cards, the WhatsApp restore walkthrough and the honest-limits
 * card. Everything here is plain language on purpose — no step claims a
 * success LinkBin cannot actually see.
 */

internal val CloneGreen = Color(0xFF2B9348)

internal enum class StepStatus { DONE, TODO, OPTIONAL, CHECKING }

@Composable
internal fun StatusPill(status: StepStatus, text: String? = null) {
    val (bg, fg, label) = when (status) {
        StepStatus.DONE -> Triple(
            CloneGreen.copy(alpha = 0.16f), CloneGreen, text ?: "Done"
        )
        StepStatus.TODO -> Triple(
            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
            MaterialTheme.colorScheme.primary, text ?: "To do"
        )
        StepStatus.OPTIONAL -> Triple(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant, text ?: "Optional"
        )
        StepStatus.CHECKING -> Triple(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant, text ?: "Checking…"
        )
    }
    Surface(shape = RoundedCornerShape(50), color = bg) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            if (status == StepStatus.DONE) {
                Icon(Icons.Rounded.Check, null, Modifier.size(13.dp), tint = fg)
                Spacer(Modifier.width(3.dp))
            }
            Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = fg)
        }
    }
}

/** One numbered wizard step: big number badge, title, status pill, expandable body. */
@Composable
internal fun StepShell(
    number: Int,
    title: String,
    subtitle: String,
    status: StepStatus,
    statusText: String? = null,
    expanded: Boolean,
    onToggle: (() -> Unit)?,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
                    .then(if (onToggle != null) Modifier.clickable { onToggle() } else Modifier)
                    .padding(start = 16.dp, end = 10.dp, top = 16.dp, bottom = 16.dp)
            ) {
                Box(
                    Modifier.size(44.dp).clip(CircleShape).background(
                        when (status) {
                            StepStatus.DONE -> Brush.linearGradient(
                                listOf(CloneGreen, CloneGreen.copy(alpha = 0.75f))
                            )
                            StepStatus.TODO -> Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.secondary
                                )
                            )
                            else -> Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.surfaceVariant,
                                    MaterialTheme.colorScheme.surfaceVariant
                                )
                            )
                        }
                    ),
                    contentAlignment = Alignment.Center
                ) {
                    if (status == StepStatus.DONE) {
                        Icon(
                            Icons.Rounded.Check, "Done",
                            tint = Color.White, modifier = Modifier.size(24.dp)
                        )
                    } else {
                        Text(
                            "$number",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (status == StepStatus.TODO) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Text(
                        "Step $number",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        subtitle,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusPill(status, statusText)
                if (onToggle != null) Icon(
                    if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    if (expanded) "Collapse step" else "Expand step",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 18.dp)) {
                    content()
                }
            }
        }
    }
}

@Composable
internal fun GuideNote(text: String, icon: ImageVector = Icons.Rounded.Info) {
    Row(Modifier.padding(top = 10.dp)) {
        Icon(
            icon, null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(17.dp).padding(top = 1.dp)
        )
        Text(
            text,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp)
        )
    }
}

@Composable
internal fun ConfirmRow(
    checked: Boolean,
    title: String,
    subtitle: String,
    onToggle: () -> Unit
) {
    Surface(
        onClick = onToggle,
        shape = RoundedCornerShape(18.dp),
        color = if (checked) CloneGreen.copy(alpha = 0.12f)
        else MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().padding(top = 14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(14.dp)
        ) {
            Icon(
                if (checked) Icons.Rounded.CheckBox else Icons.Rounded.RadioButtonUnchecked,
                null,
                tint = if (checked) CloneGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(26.dp)
            )
            Column(Modifier.padding(start = 12.dp)) {
                Text(title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Text(
                    subtitle,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// ---------- Step 1: microG services ----------

private enum class ServiceState { GOOD, NEUTRAL, MISSING, WARN }

@Composable
private fun ServiceCard(
    icon: ImageVector,
    name: String,
    whatItDoes: String,
    state: ServiceState,
    stateLabel: String,
    detail: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null
) {
    val accent = when (state) {
        ServiceState.GOOD -> CloneGreen
        ServiceState.WARN -> MaterialTheme.colorScheme.tertiary
        ServiceState.MISSING -> MaterialTheme.colorScheme.primary
        ServiceState.NEUTRAL -> MaterialTheme.colorScheme.secondary
    }
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(54.dp).clip(RoundedCornerShape(17.dp))
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, null, tint = accent, modifier = Modifier.size(30.dp))
                }
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Text(name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(
                        whatItDoes,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 12.dp)
            ) {
                Box(
                    Modifier.size(10.dp).clip(CircleShape).background(
                        when (state) {
                            ServiceState.GOOD -> CloneGreen
                            ServiceState.WARN -> MaterialTheme.colorScheme.tertiary
                            ServiceState.MISSING -> MaterialTheme.colorScheme.outline
                            ServiceState.NEUTRAL -> MaterialTheme.colorScheme.secondary
                        }
                    )
                )
                Text(
                    "  $stateLabel",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accent
                )
            }
            if (detail.isNotBlank()) {
                Text(
                    detail,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            if (actionLabel != null && onAction != null) {
                Button(
                    onClick = onAction,
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                ) {
                    Icon(Icons.Rounded.Download, null, Modifier.size(18.dp))
                    Text("  $actionLabel")
                }
            }
            if (secondaryLabel != null && onSecondary != null) {
                TextButton(onClick = onSecondary) { Text(secondaryLabel) }
            }
        }
    }
}

@Composable
internal fun Step1Services(
    status: MicroG.Status?,
    onDownload: () -> Unit,
    onAurora: () -> Unit,
    onAuroraFdroid: () -> Unit,
    onSettings: () -> Unit,
    onRefresh: () -> Unit
) {
    if (status == null) {
        Text(
            "Checking what is already on your phone…",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }

    Text(
        when {
            status.hasMicroGCore ->
                "microG is on this phone, so cloned apps can sign in to Google and " +
                    "restore Drive backups through it. Nothing more to install here."
            status.hasGoogleCore ->
                "Good news: this phone already has Google Play services built in, so " +
                    "clones can use Google sign-in and Drive restore right away. " +
                    "You do not need microG — and on a normal phone microG cannot replace " +
                    "Google's built-in services anyway."
            status.needsMicroG ->
                "This phone has no Google services at all. Install microG (free and " +
                    "open-source) so cloned apps can sign in to Google, restore Drive " +
                    "backups, use maps and get notifications."
            else ->
                "Something is sitting where Google services normally live, but it is " +
                    "neither microG nor Google's. Cloned apps may not be able to sign " +
                    "in to Google until that is sorted out."
        },
        fontSize = 14.sp
    )

    // microG core
    ServiceCard(
        icon = Icons.Rounded.CloudSync,
        name = "microG core",
        whatItDoes = "The engine. Lets cloned apps use Google sign-in, Drive " +
            "restore, maps and notifications without Google's own software.",
        state = when (status.core.kind) {
            MicroG.Kind.MICROG -> ServiceState.GOOD
            MicroG.Kind.GOOGLE -> ServiceState.NEUTRAL
            MicroG.Kind.MISSING -> ServiceState.MISSING
            MicroG.Kind.UNKNOWN -> ServiceState.WARN
        },
        stateLabel = when (status.core.kind) {
            MicroG.Kind.MICROG -> "Installed"
            MicroG.Kind.GOOGLE -> "Google's version is installed instead"
            MicroG.Kind.MISSING -> "Not installed"
            MicroG.Kind.UNKNOWN -> "Installed, but not recognised"
        },
        detail = when (status.core.kind) {
            MicroG.Kind.MICROG ->
                "${status.core.label} ${status.core.versionName}".trim() +
                    " — this is what your clones will talk to for Google sign-in."
            MicroG.Kind.GOOGLE ->
                "Google Play services ${status.core.versionName}. Your clones use " +
                    "this, exactly like your normal apps do."
            MicroG.Kind.MISSING ->
                "Download it from the official microG page, install it, then come " +
                    "back here and tap \"Check again\" below."
            MicroG.Kind.UNKNOWN ->
                "${status.core.label} ${status.core.versionName}".trim() +
                    " is in the Play services slot. LinkBin cannot tell what it is, " +
                    "so Google sign-in inside clones may or may not work."
        },
        actionLabel = when {
            status.hasMicroGCore -> "Open microG settings"
            status.needsMicroG -> "Download from microg.org"
            else -> null
        },
        onAction = when {
            status.hasMicroGCore -> onSettings
            status.needsMicroG -> onDownload
            else -> null
        }
    )

    // Store companion
    ServiceCard(
        icon = Icons.Rounded.Apps,
        name = "microG Companion",
        whatItDoes = "Stands in for the Play Store so apps that check for a store " +
            "do not break. It is not the real Play Store and does not download apps by itself.",
        state = when (status.companion.kind) {
            MicroG.Kind.MICROG -> ServiceState.GOOD
            MicroG.Kind.GOOGLE -> ServiceState.NEUTRAL
            MicroG.Kind.MISSING -> ServiceState.MISSING
            MicroG.Kind.UNKNOWN -> ServiceState.WARN
        },
        stateLabel = when (status.companion.kind) {
            MicroG.Kind.MICROG -> "Installed"
            MicroG.Kind.GOOGLE -> "Google Play Store is installed"
            MicroG.Kind.MISSING -> "Not installed"
            MicroG.Kind.UNKNOWN -> "Installed, but not recognised"
        },
        detail = when (status.companion.kind) {
            MicroG.Kind.MICROG ->
                "${status.companion.label} ${status.companion.versionName}".trim()
            MicroG.Kind.GOOGLE ->
                "The real Play Store only installs and updates apps under their " +
                    "original names, so it will never update a clone. That is normal — " +
                    "see the honest limits at the bottom."
            MicroG.Kind.MISSING -> if (status.hasGoogleCore) {
                "No store found. Clones still work; you just cannot install new " +
                    "original apps from a store until one is present."
            } else {
                "Recommended together with microG core, from the same official page."
            }
            MicroG.Kind.UNKNOWN ->
                "${status.companion.label} ${status.companion.versionName}".trim()
        },
        actionLabel = if (status.companion.kind == MicroG.Kind.MISSING && !status.hasGoogleCore) {
            "Download from microg.org"
        } else {
            null
        },
        onAction = if (status.companion.kind == MicroG.Kind.MISSING && !status.hasGoogleCore) {
            onDownload
        } else {
            null
        }
    )

    // Aurora Store
    ServiceCard(
        icon = Icons.Rounded.CloudDownload,
        name = "Aurora Store",
        whatItDoes = "A real app store that downloads apps from Google's servers, " +
            "with your Google account or anonymously. Get the original app here, " +
            "then clone it in Step 3.",
        state = if (status.hasAurora) ServiceState.GOOD else ServiceState.MISSING,
        stateLabel = if (status.hasAurora) "Installed" else "Not installed (optional)",
        detail = if (status.hasAurora) {
            "${status.aurora.label} ${status.aurora.versionName}".trim()
        } else {
            "Only needed if you have no Play Store. Downloads come from Aurora's " +
                "official site or F-Droid."
        },
        actionLabel = if (status.hasAurora) "Open Aurora Store" else "Get Aurora Store",
        onAction = onAurora,
        secondaryLabel = if (status.hasAurora) null else "Get it from F-Droid instead",
        onSecondary = if (status.hasAurora) null else onAuroraFdroid
    )

    if (!status.hasGoogleServices || !status.hasAurora) {
        OutlinedButton(
            onClick = onRefresh,
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp)
        ) {
            Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp))
            Text("  I installed it — check again")
        }
    }
    GuideNote(
        "LinkBin never bundles or fakes Google software. Every download above " +
            "goes to the project's own official page."
    )
}

// ---------- Step 2: Google sign-in for clones ----------

@Composable
internal fun Step2GoogleSignIn(
    status: MicroG.Status?,
    accountVisible: Boolean,
    confirmed: Boolean,
    onSignIn: () -> Unit,
    onSettings: () -> Unit,
    onToggleConfirmed: () -> Unit
) {
    if (status == null) {
        Text(
            "Checking what is already on your phone…",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }

    Text(
        when {
            status.hasMicroGCore ->
                "Sign in to Google once inside microG. From then on, when a cloned " +
                    "app asks \"which Google account?\" — for Google login or to restore " +
                    "a Drive backup — it can use that account."
            status.hasGoogleCore ->
                "This phone uses Google's own services, so your clones sign in with " +
                    "the Google account that is already on the phone. There is no " +
                    "separate Clone Space account to create — when a clone asks, you " +
                    "simply pick your account."
            else ->
                "Finish Step 1 first. Until microG (or Google's services) is on the " +
                    "phone, cloned apps have nothing to sign in through."
        },
        fontSize = 14.sp
    )

    Spacer(Modifier.height(6.dp))
    GuideNote(
        "Signing in here does not touch the login inside your original apps. " +
            "Each clone still has its own separate login and data.",
        Icons.Rounded.Shield
    )
    GuideNote(
        "Use the same Google account that holds your backups. A WhatsApp Drive " +
            "backup, for example, is tied to one account and one phone number — " +
            "the clone can only restore it with that same account.",
        Icons.Rounded.AccountCircle
    )

    if (accountVisible) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 14.dp)
        ) {
            Icon(Icons.Rounded.CheckCircle, null, tint = CloneGreen, modifier = Modifier.size(20.dp))
            Text(
                "  A Google account is signed in on this phone.",
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp
            )
        }
    }

    Button(
        onClick = onSignIn,
        enabled = status.hasGoogleServices,
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
    ) {
        Icon(Icons.AutoMirrored.Rounded.Login, null, Modifier.size(19.dp))
        Text(
            when {
                status.hasMicroGCore -> "  Sign in to Google in microG"
                status.hasGoogleCore -> "  Add or check Google account"
                else -> "  Install services first (Step 1)"
            }
        )
    }
    if (status.hasMicroGCore) {
        OutlinedButton(
            onClick = onSettings,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
        ) {
            Icon(Icons.Rounded.Settings, null, Modifier.size(18.dp))
            Text("  Open microG settings")
        }
        GuideNote(
            "If the sign-in screen does not open, open microG settings above and " +
                "sign in there — it is the same account either way."
        )
    }

    if (!accountVisible) {
        ConfirmRow(
            checked = confirmed,
            title = "I've signed in",
            subtitle = "Android hides your accounts from LinkBin, so this step is " +
                "marked done by you — LinkBin cannot check it.",
            onToggle = onToggleConfirmed
        )
    }
}

// ---------- Step 4: restore guide (WhatsApp) ----------

@Composable
private fun NumberedGuideStep(number: Int, title: String, body: String) {
    Row(Modifier.padding(top = 14.dp)) {
        Box(
            Modifier.size(30.dp).clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "$number",
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                fontSize = 14.sp
            )
        }
        Column(Modifier.padding(start = 12.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Text(
                body,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

@Composable
internal fun WhatsAppRestoreGuide(
    whatsapp: AppInfo?,
    whatsappReason: String?,
    whatsappClone: CloneRecord?,
    cloneInstalled: Boolean,
    restoredConfirmed: Boolean,
    onCloneWhatsApp: () -> Unit,
    onFindWhatsApp: () -> Unit,
    onOpenClone: () -> Unit,
    onToggleRestored: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CloneGreen.copy(alpha = 0.10f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(14.dp)
        ) {
            Icon(
                Icons.Rounded.ChatBubble, null,
                tint = CloneGreen, modifier = Modifier.size(28.dp)
            )
            Text(
                "  Restoring WhatsApp into a clone takes about five minutes. " +
                    "The backup comes back through WhatsApp itself — LinkBin just " +
                    "makes the second copy it restores into.",
                fontSize = 13.sp
            )
        }
    }

    GuideNote(
        "Before you start: in your current WhatsApp open Settings → Chats → " +
            "Chat backup and tap Back up, so a fresh backup exists in Google " +
            "Drive. Note which Google account it saved to — you will pick that " +
            "same account inside the clone.",
        Icons.Rounded.CloudDownload
    )

    NumberedGuideStep(
        1, "Clone WhatsApp",
        "In Step 3 below, find WhatsApp and tap Clone. WhatsApp is a split " +
            "app, so its base APK and installed splits are merged into one " +
            "APK, renamed and signed (if Android rejects the merged APK, " +
            "LinkBin retries with the base + splits set and shows Android's " +
            "exact result). The clone is a " +
            "separate app with empty chats — your original WhatsApp is not changed."
    )
    NumberedGuideStep(
        2, "Open the clone and verify your number",
        "Open the WhatsApp clone, agree, and enter the same phone number the " +
            "backup belongs to. WhatsApp sends a code by SMS or call, exactly " +
            "like a fresh install."
    )
    NumberedGuideStep(
        3, "Tap Restore and pick your Google account",
        "WhatsApp then says a backup was found. Tap Restore and choose the " +
            "Google account from Step 2 — the one the backup was saved to. " +
            "Wait for the download to finish, then tap Next. Do not skip this " +
            "screen: WhatsApp only offers restore during setup."
    )
    NumberedGuideStep(
        4, "Finish setup",
        "Add your name and photo. Your chats appear, and photos and videos " +
            "keep downloading in the background for a while."
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
    ) {
        Row(Modifier.padding(14.dp)) {
            Icon(
                Icons.Rounded.Warning, null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(22.dp)
            )
            Text(
                "  One number, one WhatsApp: verifying the same number in the " +
                    "clone signs the original WhatsApp out — the account moves to " +
                    "the clone. If you want two WhatsApps side by side, verify the " +
                    "clone with a second number instead; a backup can only be " +
                    "restored to its own number.",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onTertiaryContainer
            )
        }
    }

    GuideNote(
        "A clone is signed with LinkBin's key, not WhatsApp's, so WhatsApp " +
            "can treat it as a modified/unofficial app and may restrict the " +
            "number. That check is WhatsApp's and LinkBin does not bypass it — " +
            "prefer a second number you can afford to lose over your main number.",
        Icons.Rounded.Shield
    )
    GuideNote(
        "No Google Drive backup? WhatsApp can also restore a local backup file. " +
            "Before verifying, copy your backup into the clone's own folder — " +
            "Android/media/" + (whatsappClone?.clonePackage ?: "com.whatsapp.clone1") +
            "/WhatsApp/Databases — using LinkBin's file explorer, then open the " +
            "clone and verify. WhatsApp finds the local backup during setup.",
        Icons.Rounded.Folder
    )
    GuideNote(
        "Backup not found? It is almost always one of three things: a different " +
            "phone number, a different Google account than the backup was saved " +
            "to, or no backup was ever made. Check all three in the original " +
            "WhatsApp under Settings → Chats → Chat backup.",
        Icons.Rounded.Info
    )
    GuideNote(
        "Other apps work the same way: open the clone, sign in inside it, and " +
            "the app restores from its own cloud backup as normal. The clone's " +
            "data is separate, so signing in there never signs the original out " +
            "(WhatsApp's one-number rule above is WhatsApp's, not LinkBin's).",
        Icons.Rounded.Restore
    )

    when {
        whatsappClone != null && cloneInstalled -> Button(
            onClick = onOpenClone,
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
        ) {
            Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, Modifier.size(18.dp))
            Text("  Open your WhatsApp clone")
        }
        whatsappClone != null -> GuideNote(
            "Your WhatsApp clone is built but not installed yet — install it " +
                "from My clones above, then open it and follow the steps.",
            Icons.Rounded.Smartphone
        )
        whatsapp != null && whatsappReason != null -> {
            GuideNote(
                "WhatsApp on this phone can't be cloned yet: $whatsappReason",
                Icons.Rounded.Warning
            )
            OutlinedButton(
                onClick = onFindWhatsApp,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
            ) { Text("See WhatsApp in Step 3") }
        }
        whatsapp != null -> {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 16.dp)
            ) {
                Button(onClick = onCloneWhatsApp, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.ContentCopy, null, Modifier.size(18.dp))
                    Text("  Clone WhatsApp")
                }
                OutlinedButton(onClick = onFindWhatsApp, modifier = Modifier.weight(1f)) {
                    Text("Find it in Step 3")
                }
            }
        }
        else -> GuideNote(
            "WhatsApp is not installed on this phone yet. Install the original " +
                "first (Play Store, or Aurora Store in Step 1), set it up and back " +
                "it up, then clone it here.",
            Icons.Rounded.Smartphone
        )
    }

    ConfirmRow(
        checked = restoredConfirmed,
        title = "My chats are restored",
        subtitle = "Only you can see inside the clone, so mark this yourself.",
        onToggle = onToggleRestored
    )
}

// ---------- Honest limits ----------

@Composable
private fun LimitRow(icon: ImageVector, title: String, body: String) {
    Row(Modifier.padding(top = 14.dp)) {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(13.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon, null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(21.dp)
            )
        }
        Column(Modifier.padding(start = 12.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(
                body,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 1.dp)
            )
        }
    }
}

@Composable
internal fun HonestLimitsCard() {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.Shield, null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Text(
                    "  Honest limits — read this once",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            LimitRow(
                Icons.Rounded.Block,
                "The Play Store itself can't be cloned",
                "It is Google's closed app and checks its own signature. LinkBin " +
                    "does not fake it: installs come from the real Play Store, " +
                    "microG Companion or Aurora Store."
            )
            LimitRow(
                Icons.Rounded.CloudSync,
                "microG is not the real Play Store or Play services",
                "It is a free, open-source stand-in that speaks the same language " +
                    "to apps. Most apps are happy with it; some Google apps check " +
                    "signatures and refuse."
            )
            LimitRow(
                Icons.Rounded.Smartphone,
                "On a normal phone, Google's services stay in charge",
                "If your phone came with Google Play services built in, microG " +
                    "cannot replace it — that needs a custom system (ROM) with " +
                    "signature-spoofing support, which no ordinary app can grant. " +
                    "Your clones simply use the built-in services and your " +
                    "phone's Google account."
            )
            LimitRow(
                Icons.Rounded.Warning,
                "Some apps refuse to be clones",
                "A clone is signed with LinkBin's key, not the developer's. " +
                    "Banking, DRM, licence-checked and Play Integrity-checked " +
                    "apps may notice and refuse to run or sign in, and Google " +
                    "API keys restricted to the original package + signature " +
                    "may refuse the clone. Installing is not a promise the app " +
                    "will accept it, and LinkBin does not bypass those checks."
            )
            LimitRow(
                Icons.Rounded.Apps,
                "Split apps are merged into one APK; system apps are refused",
                "Apps installed as a base APK plus splits (WhatsApp, Facebook, " +
                    "Messenger and most large Play Store apps) have every split " +
                    "this phone uses merged into a single APK, renamed and " +
                    "signed. Only the base resource table can be kept when " +
                    "merging, so a split-heavy app may miss some resources in " +
                    "the clone; if Android rejects the merged APK, the base + " +
                    "splits set is tried instead. System apps and Google core apps " +
                    "would still break as copies, so LinkBin says why and " +
                    "suggests an alternative instead of making a broken clone."
            )
            LimitRow(
                Icons.Rounded.Sync,
                "Clones don't auto-update",
                "The Play Store updates the original, never the clone. To move " +
                    "to a newer version, clone the updated original again and " +
                    "sign in fresh in the new clone — data does not carry over " +
                    "by itself, so back up first (Step 4)."
            )
        }
    }
}
