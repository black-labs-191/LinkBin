package com.blacklabs.linkbin.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

/**
 * Runs [block] every time the host activity comes back to the foreground.
 *
 * Permission banners must use this: the user leaves LinkBin, flips a switch
 * in Android Settings (install unknown apps, accessibility, all-files
 * access, autofill, keyboard, notifications…), and returns. Nothing in
 * Compose recomposes just because a system setting changed, so a value
 * read once in `remember { }` stays stale and the banner keeps showing
 * after the permission was allowed. Re-checking on ON_RESUME makes the
 * banner disappear the moment the user is back.
 */
@Composable
fun OnResumeEffect(block: () -> Unit) {
    val current = rememberUpdatedState(block)
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { current.value() }
}

/**
 * Live state for a system permission/setting read by [check] — for example
 * `packageManager.canRequestPackageInstalls()`, `Environment
 * .isExternalStorageManager()`, `Settings.System.canWrite()`, or whether
 * LinkBin is the enabled autofill service / keyboard.
 *
 * The value is read on first composition, re-read on every ON_RESUME (so
 * returning from the system Settings screen updates it immediately), and
 * can also be re-read at any time with the returned refresh function
 * (wire it to a manual "Refresh" button as a belt-and-braces fallback).
 *
 * Returns `value to refresh`.
 */
@Composable
fun rememberSystemSetting(check: () -> Boolean): Pair<Boolean, () -> Unit> {
    val state = remember { mutableStateOf(check()) }
    val currentCheck = rememberUpdatedState(check)
    val refresh = remember { { state.value = currentCheck.value() } }
    OnResumeEffect { refresh() }
    return state.value to refresh
}
