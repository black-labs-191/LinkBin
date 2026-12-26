package com.blacklabs.linkbin.ui.nav

import androidx.compose.runtime.compositionLocalOf

/**
 * Back-navigation rules for the whole app, kept as pure functions so they can be
 * unit-tested without Android.
 *
 * The required order for one Back press (gesture or key) is exactly one level:
 *   dialog/sheet (handled by its own window) → previous page/folder inside the
 *   tool → tool root → Home tab → exit (only at Home root).
 *
 * Two mechanisms enforce it:
 *  1. [LocalBackScope] — the shell marks only the top-most visible layer as
 *     active. Tab content stays composed under an open page/overlay/web view,
 *     and AnimatedContent keeps the exiting screen composed during its exit
 *     animation; without gating, those hidden screens' back handlers are still
 *     registered and (being composed after the shell's) steal Back from the
 *     visible screen, popping invisible state instead of the page on screen.
 *     Every screen must therefore register through InnerBackHandler, which
 *     ANDs its enabled flag with this scope.
 *  2. The page chain ([stackAfterNavigate] / [backTarget]) — tools open other
 *     tools by replacing the current page, so the shell remembers the chain
 *     and Back returns to the previous page instead of dropping to the tab
 *     underneath. Screens must not close themselves with `page = null` at
 *     their root; they either register no root handler (the shell pops the
 *     chain) or call the [LocalShellBack] lambda for their header arrow.
 *     [interceptClose] is the safety net for legacy screens that still null
 *     the page: a close-to-null from deeper than one page is turned back into
 *     a one-level pop, unless it arrived together with a tab switch or a
 *     newly opened overlay/web view (forward navigation, not Back).
 */

/** True only for the top-most visible layer; see file doc. */
val LocalBackScope = compositionLocalOf { true }

/** Pops one level of the shell page chain (previous page, or close to the tab). */
val LocalShellBack = compositionLocalOf<(() -> Unit)?> { null }

/** Chain after navigating to [page] (null = closed to the tab underneath). */
fun <T> stackAfterNavigate(stack: List<T>, page: T?): List<T> = when {
    page == null -> emptyList()
    stack.lastOrNull() == page -> stack
    // Navigating to the page below the top is a back step (header arrow):
    // pop the chain instead of pushing a duplicate.
    stack.size >= 2 && stack[stack.size - 2] == page -> stack.dropLast(1)
    else -> stack + page
}

/** Where one Back press at a tool root lands: previous page, or null = the tab. */
fun <T> backTarget(stack: List<T>): T? = stack.getOrNull(stack.size - 2)

sealed interface CloseDecision<out T> {
    /** Let the close stand; the chain is cleared. */
    data object Allow : CloseDecision<Nothing>

    /** Turn the close into a one-level pop back to [page]. */
    data class Restore<T>(val page: T) : CloseDecision<T>
}

/**
 * A screen set the page to null while the chain was [stack]. Restore the
 * previous page (one level) unless the null arrived with a tab switch or a
 * newly opened overlay/web view, which is forward navigation.
 */
fun <T> interceptClose(stack: List<T>, tabChanged: Boolean, forwardOpened: Boolean): CloseDecision<T> =
    if (stack.size > 1 && !tabChanged && !forwardOpened) CloseDecision.Restore(stack[stack.size - 2])
    else CloseDecision.Allow

/** Inner (in-tool) page stack: Back drops the top page, never below the root. */
fun <T> innerStackAfterBack(stack: List<T>): List<T> =
    if (stack.size > 1) stack.dropLast(1) else stack

/** Push an inner page unless it is already on top. */
fun <T> innerStackAfterOpen(stack: List<T>, page: T): List<T> =
    if (stack.lastOrNull() == page) stack else stack + page

enum class ShellBackAction {
    CLOSE_OVERLAY, POP_PAGE, CLEAR_SELECTION,
    COLLECTIONS_UP, VAULT_CLEAR_SEARCH, VAULT_UP,
    FILES_CLEAR_KINDS, FILES_UP, GO_HOME, EXIT
}

/**
 * The shell's one-level decision, in priority order. Dialogs/sheets and the
 * visible tool's inner pages are handled before this ever runs (their own
 * windows / InnerBackHandlers), so this only sees overlay → page → tab-local
 * state → Home → exit. [ShellBackAction.EXIT] means the shell handler must
 * be disabled so the system exits the app.
 */
fun shellBackAction(
    overlayOpen: Boolean,
    pageOpen: Boolean,
    selectionActive: Boolean,
    tabIsHome: Boolean,
    collectionsFolderOpen: Boolean,
    vaultSearchActive: Boolean,
    vaultFolderOpen: Boolean,
    filesKindsActive: Boolean,
    filesFolderOpen: Boolean
): ShellBackAction = when {
    overlayOpen -> ShellBackAction.CLOSE_OVERLAY
    pageOpen -> ShellBackAction.POP_PAGE
    selectionActive -> ShellBackAction.CLEAR_SELECTION
    collectionsFolderOpen -> ShellBackAction.COLLECTIONS_UP
    vaultSearchActive -> ShellBackAction.VAULT_CLEAR_SEARCH
    vaultFolderOpen -> ShellBackAction.VAULT_UP
    filesKindsActive -> ShellBackAction.FILES_CLEAR_KINDS
    filesFolderOpen -> ShellBackAction.FILES_UP
    !tabIsHome -> ShellBackAction.GO_HOME
    else -> ShellBackAction.EXIT
}

enum class ExplorerBackAction { CLEAR_SELECTION, CLOSE_SEARCH, CLEAR_KIND, CLEAR_FILTER, UP_FOLDER, TO_BASIC_HOME, DELEGATE }

/**
 * File explorer: selection → search → category → filter → up one folder →
 * basic-mode home → delegate to the shell (tool root: previous page / tab).
 * [path] is the active pane's folder, null at the basic-mode home.
 */
fun explorerBackAction(
    selectionActive: Boolean,
    searchOpen: Boolean,
    kindOpen: Boolean,
    filterActive: Boolean,
    path: String?,
    root: String,
    basicMode: Boolean,
    dualPane: Boolean
): ExplorerBackAction = when {
    selectionActive -> ExplorerBackAction.CLEAR_SELECTION
    searchOpen -> ExplorerBackAction.CLOSE_SEARCH
    kindOpen -> ExplorerBackAction.CLEAR_KIND
    filterActive -> ExplorerBackAction.CLEAR_FILTER
    path != null && path != root -> ExplorerBackAction.UP_FOLDER
    path == root && basicMode && !dualPane -> ExplorerBackAction.TO_BASIC_HOME
    else -> ExplorerBackAction.DELEGATE
}

enum class PasswordsBackAction { CLEAR_SELECTION, CLEAR_SEARCH, CLOSE_FOLDER, TO_FIRST_TAB, DELEGATE }

/** Passwords vault: selection → search → open folder/group → first tab → shell. */
fun passwordsBackAction(
    selectionActive: Boolean,
    searchActive: Boolean,
    folderOpen: Boolean,
    onFirstTab: Boolean
): PasswordsBackAction = when {
    selectionActive -> PasswordsBackAction.CLEAR_SELECTION
    searchActive -> PasswordsBackAction.CLEAR_SEARCH
    folderOpen -> PasswordsBackAction.CLOSE_FOLDER
    !onFirstTab -> PasswordsBackAction.TO_FIRST_TAB
    else -> PasswordsBackAction.DELEGATE
}

enum class WebBackAction { EXIT_FULLSCREEN, CLOSE_FIND, CANCEL_EDITING, CLOSE_START, HISTORY_BACK, SHOW_TABS, CLOSE }

/**
 * Browser: fullscreen video → find bar → address editing → start page →
 * web history → tabs overview (once, when history is exhausted and more
 * than one tab is open) → close the browser. The tabs overview itself
 * handles Back while it is showing (back to the page).
 */
fun webBackAction(
    fullscreen: Boolean,
    finding: Boolean,
    editing: Boolean,
    startShown: Boolean,
    canGoBack: Boolean,
    multipleTabs: Boolean,
    tabsAlreadyShownForThisRoot: Boolean
): WebBackAction = when {
    fullscreen -> WebBackAction.EXIT_FULLSCREEN
    finding -> WebBackAction.CLOSE_FIND
    editing -> WebBackAction.CANCEL_EDITING
    startShown -> WebBackAction.CLOSE_START
    canGoBack -> WebBackAction.HISTORY_BACK
    multipleTabs && !tabsAlreadyShownForThisRoot -> WebBackAction.SHOW_TABS
    else -> WebBackAction.CLOSE
}
