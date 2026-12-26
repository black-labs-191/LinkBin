package com.blacklabs.linkbin

import com.blacklabs.linkbin.ui.nav.CloseDecision
import com.blacklabs.linkbin.ui.nav.ExplorerBackAction
import com.blacklabs.linkbin.ui.nav.PasswordsBackAction
import com.blacklabs.linkbin.ui.nav.ShellBackAction
import com.blacklabs.linkbin.ui.nav.WebBackAction
import com.blacklabs.linkbin.ui.nav.backTarget
import com.blacklabs.linkbin.ui.nav.explorerBackAction
import com.blacklabs.linkbin.ui.nav.innerStackAfterBack
import com.blacklabs.linkbin.ui.nav.innerStackAfterOpen
import com.blacklabs.linkbin.ui.nav.interceptClose
import com.blacklabs.linkbin.ui.nav.passwordsBackAction
import com.blacklabs.linkbin.ui.nav.shellBackAction
import com.blacklabs.linkbin.ui.nav.stackAfterNavigate
import com.blacklabs.linkbin.ui.nav.webBackAction
import org.junit.Assert.assertEquals
import org.junit.Test

class BackNavTest {

    // ---- page chain -------------------------------------------------------

    @Test fun chainPushesAndPopsOneLevelAtATime() {
        var stack = emptyList<String>()
        stack = stackAfterNavigate(stack, "SOLUTION")
        stack = stackAfterNavigate(stack, "PASSWORDS")
        stack = stackAfterNavigate(stack, "EXPLORER")
        assertEquals(listOf("SOLUTION", "PASSWORDS", "EXPLORER"), stack)
        // Back from the deepest tool lands on the previous page, not Home.
        assertEquals("PASSWORDS", backTarget(stack))
        stack = stackAfterNavigate(stack, backTarget(stack))
        assertEquals(listOf("SOLUTION", "PASSWORDS"), stack)
        assertEquals("SOLUTION", backTarget(stack))
        stack = stackAfterNavigate(stack, backTarget(stack))
        assertEquals(listOf("SOLUTION"), stack)
        // At the first page Back closes to the tab underneath.
        assertEquals(null, backTarget(stack))
        assertEquals(emptyList<String>(), stackAfterNavigate(stack, null))
    }

    @Test fun chainIgnoresDuplicateTopAndHeaderArrowPop() {
        val stack = listOf("CUSTOMS", "THEME")
        assertEquals(stack, stackAfterNavigate(stack, "THEME"))
        assertEquals(listOf("CUSTOMS"), stackAfterNavigate(stack, "CUSTOMS"))
    }

    @Test fun legacyCloseToNullFromDeepChainRestoresPreviousPage() {
        val stack = listOf("SOLUTION", "CLEANER")
        assertEquals(CloseDecision.Restore("SOLUTION"), interceptClose(stack, tabChanged = false, forwardOpened = false))
    }

    @Test fun closeToNullStandsAtRootOrOnForwardNavigation() {
        assertEquals(CloseDecision.Allow, interceptClose(listOf("CLEANER"), false, false))
        assertEquals(CloseDecision.Allow, interceptClose(emptyList<String>(), false, false))
        // Shortcut/notification jump: page null + tab switch in one step.
        assertEquals(CloseDecision.Allow, interceptClose(listOf("SOLUTION", "EXPLORER"), tabChanged = true, forwardOpened = false))
        // Passwords -> open website: page null + web view opens.
        assertEquals(CloseDecision.Allow, interceptClose(listOf("SOLUTION", "PASSWORDS"), tabChanged = false, forwardOpened = true))
    }

    // ---- shell order ------------------------------------------------------

    private fun shell(
        overlay: Boolean = false, page: Boolean = false, selection: Boolean = false,
        home: Boolean = true, collections: Boolean = false, vaultSearch: Boolean = false,
        vaultFolder: Boolean = false, filesKinds: Boolean = false, filesFolder: Boolean = false
    ) = shellBackAction(overlay, page, selection, home, collections, vaultSearch, vaultFolder, filesKinds, filesFolder)

    @Test fun shellUnwindsOverlayThenPageThenTabStateThenHomeThenExit() {
        assertEquals(ShellBackAction.CLOSE_OVERLAY, shell(overlay = true, page = true, home = false))
        assertEquals(ShellBackAction.POP_PAGE, shell(page = true, selection = true, home = false))
        assertEquals(ShellBackAction.CLEAR_SELECTION, shell(selection = true, collections = true, home = false))
        assertEquals(ShellBackAction.COLLECTIONS_UP, shell(collections = true, home = false))
        assertEquals(ShellBackAction.VAULT_CLEAR_SEARCH, shell(vaultSearch = true, vaultFolder = true, home = false))
        assertEquals(ShellBackAction.VAULT_UP, shell(vaultFolder = true, home = false))
        assertEquals(ShellBackAction.FILES_CLEAR_KINDS, shell(filesKinds = true, filesFolder = true, home = false))
        assertEquals(ShellBackAction.FILES_UP, shell(filesFolder = true, home = false))
        assertEquals(ShellBackAction.GO_HOME, shell(home = false))
        assertEquals(ShellBackAction.EXIT, shell(home = true))
    }

    @Test fun shellNeverExitsAwayFromHomeRoot() {
        assertEquals(ShellBackAction.GO_HOME, shell(home = false, vaultSearch = false))
        // Search typed on the Vault tab clears before leaving the tab.
        assertEquals(ShellBackAction.VAULT_CLEAR_SEARCH, shell(home = false, vaultSearch = true))
    }

    // ---- inner stacks (LinkKeys etc.) -------------------------------------

    @Test fun innerStackPopsOnePageAtATime() {
        var stack = listOf("HOME")
        stack = innerStackAfterOpen(stack, "APPEARANCE")
        stack = innerStackAfterOpen(stack, "THEMES")
        stack = innerStackAfterOpen(stack, "CUSTOM_THEME")
        stack = innerStackAfterOpen(stack, "CUSTOM_THEME")
        assertEquals(listOf("HOME", "APPEARANCE", "THEMES", "CUSTOM_THEME"), stack)
        stack = innerStackAfterBack(stack)
        assertEquals("THEMES", stack.last())
        stack = innerStackAfterBack(innerStackAfterBack(stack))
        assertEquals(listOf("HOME"), stack)
        // Root never pops below itself; the shell takes over from here.
        assertEquals(listOf("HOME"), innerStackAfterBack(stack))
    }

    // ---- explorer ----------------------------------------------------------

    @Test fun explorerGoesUpOneFolderBeforeDelegating() {
        val root = "/storage/emulated/0"
        fun act(
            sel: Boolean = false, search: Boolean = false, kind: Boolean = false,
            filter: Boolean = false, path: String? = "$root/Download/Sub",
            basic: Boolean = true, dual: Boolean = false
        ) = explorerBackAction(sel, search, kind, filter, path, root, basic, dual)

        assertEquals(ExplorerBackAction.CLEAR_SELECTION, act(sel = true, search = true))
        assertEquals(ExplorerBackAction.CLOSE_SEARCH, act(search = true, kind = true))
        assertEquals(ExplorerBackAction.CLEAR_KIND, act(kind = true))
        assertEquals(ExplorerBackAction.CLEAR_FILTER, act(filter = true))
        assertEquals(ExplorerBackAction.UP_FOLDER, act())
        assertEquals(ExplorerBackAction.UP_FOLDER, act(path = "$root/Download"))
        // Basic mode: storage root steps back to the explorer home first.
        assertEquals(ExplorerBackAction.TO_BASIC_HOME, act(path = root))
        // Explorer home / advanced root / dual root: tool root, shell decides.
        assertEquals(ExplorerBackAction.DELEGATE, act(path = null))
        assertEquals(ExplorerBackAction.DELEGATE, act(path = root, basic = false))
        assertEquals(ExplorerBackAction.DELEGATE, act(path = root, dual = true))
    }

    // ---- passwords ---------------------------------------------------------

    @Test fun passwordsFolderClosesBeforeToolExits() {
        fun act(sel: Boolean = false, search: Boolean = false, folder: Boolean = false, first: Boolean = true) =
            passwordsBackAction(sel, search, folder, first)

        assertEquals(PasswordsBackAction.CLEAR_SELECTION, act(sel = true, folder = true))
        // Search typed inside an open folder clears first (used to exit the tool).
        assertEquals(PasswordsBackAction.CLEAR_SEARCH, act(search = true, folder = true))
        assertEquals(PasswordsBackAction.CLOSE_FOLDER, act(folder = true))
        assertEquals(PasswordsBackAction.TO_FIRST_TAB, act(first = false))
        assertEquals(PasswordsBackAction.DELEGATE, act())
    }

    // ---- browser -----------------------------------------------------------

    @Test fun browserHistoryThenTabsThenClose() {
        fun act(
            full: Boolean = false, find: Boolean = false, editing: Boolean = false,
            start: Boolean = false, canBack: Boolean = false,
            multi: Boolean = false, tabsShown: Boolean = false
        ) = webBackAction(full, find, editing, start, canBack, multi, tabsShown)

        assertEquals(WebBackAction.EXIT_FULLSCREEN, act(full = true, canBack = true))
        assertEquals(WebBackAction.CLOSE_FIND, act(find = true, canBack = true))
        assertEquals(WebBackAction.CANCEL_EDITING, act(editing = true, canBack = true))
        assertEquals(WebBackAction.CLOSE_START, act(start = true, canBack = true))
        assertEquals(WebBackAction.HISTORY_BACK, act(canBack = true, multi = true))
        // History exhausted with several tabs: tabs overview before closing…
        assertEquals(WebBackAction.SHOW_TABS, act(multi = true))
        // …but only once, so Back cannot loop between page and tabs.
        assertEquals(WebBackAction.CLOSE, act(multi = true, tabsShown = true))
        assertEquals(WebBackAction.CLOSE, act())
    }
}
