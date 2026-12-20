package com.blacklabs.linkbin.backup

/** A snapshot can predate sign-in. Never roll back the current setup or restart a restore. */
internal object RestorePolicy {
    fun portable(key: String) = key !in setOf("onboarded", "last_auto_backup", "last_drive_backup",
        "c.theme.welcome", "c.backup.resume", "c.backup.setup") && !key.startsWith("c.restore.")

    fun due(now: Long, hours: Long, last: Long, resume: Long) =
        hours in 1..8760 && now - maxOf(last, resume) >= hours * 3_600_000L
}
