package com.blacklabs.linkbin.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.security.MessageDigest

class Prefs(context: Context) {
    companion object { const val HOME_DEFAULT = "pinned,chips,tiles,quick,services,tools,recent" }

    /** For style rotation that must reach the launcher icon / LinkKeys prefs. */
    val appContext: Context = context.applicationContext

    private val sp = context.getSharedPreferences(com.blacklabs.linkbin.backup.FullBackup.preferencesName(context), Context.MODE_PRIVATE)

    var themeMode by mutableStateOf(sp.getString("theme", "system") ?: "system")
        private set
    var defaultOpen by mutableStateOf(sp.getString("open", "external") ?: "external")
        private set
    var autoFetch by mutableStateOf(sp.getBoolean("autofetch", true))
        private set
    var offlineDefault by mutableStateOf(sp.getBoolean("offline_default", false))
        private set
    var batchCap by mutableStateOf(sp.getInt("batch_cap", 10))
        private set
    var clipboardDetect by mutableStateOf(sp.getBoolean("clip_detect", true))
        private set
    var quickNotification by mutableStateOf(sp.getBoolean("quick_notif", false))
        private set
    var lockEnabled by mutableStateOf(sp.getBoolean("lock", false))
        private set
    var biometric by mutableStateOf(sp.getBoolean("biometric", false))
        private set
    var pinHash by mutableStateOf(sp.getString("pin", "") ?: "")
        private set

    var accent by mutableStateOf(sp.getString("accent", "theme") ?: "theme")
        private set
    var customAccent by mutableStateOf(sp.getLong("accent_custom", 0xFF0B7A75))
        private set
    var corners by mutableStateOf(sp.getString("corners", "round") ?: "round")
        private set
    var navStyle by mutableStateOf(sp.getString("nav_style", "split") ?: "split")
        private set
    var onboarded by mutableStateOf(sp.getBoolean("onboarded", false))
        private set
    var autoBackup by mutableStateOf(sp.getBoolean("auto_backup", true))
        private set
    var lastAutoBackup by mutableStateOf(sp.getLong("last_auto_backup", 0L))
        private set
    var lastDriveBackup by mutableStateOf(sp.getLong("last_drive_backup", 0L))
        private set

    var wallpaper by mutableStateOf(sp.getString("wallpaper", "theme") ?: "theme")
        private set
    var wallpaperColor by mutableStateOf(sp.getLong("wallpaper_color", 0xFFEEF8F6))
        private set
    var wallpaperLum by mutableStateOf(sp.getFloat("wallpaper_lum", 0.8f))
        private set
    var wallpaperDim by mutableStateOf(sp.getFloat("wallpaper_dim", 0.25f))
        private set
    var wallpaperVersion by mutableStateOf(sp.getInt("wallpaper_ver", 0))
        private set

    var linkView by mutableStateOf(sp.getString("link_view", "cards") ?: "cards")
        private set
    var folderView by mutableStateOf(sp.getString("folder_view", "tree") ?: "tree")
        private set
    var showThumbs by mutableStateOf(sp.getBoolean("show_thumbs", true))
        private set
    var showDesc by mutableStateOf(sp.getBoolean("show_desc", true))
        private set
    var showTags by mutableStateOf(sp.getBoolean("show_tags", true))
        private set
    var lastSaveFolder by mutableStateOf(sp.getLong("last_save_folder", -1L))
        private set

    var notifAsked by mutableStateOf(sp.getBoolean("notif_asked", false))
        private set
    var headerStyle by mutableStateOf(sp.getString("header_style", "logo") ?: "logo")
        private set
    fun saveNotifAsked(v: Boolean) { notifAsked = v; sp.edit().putBoolean("notif_asked", v).apply() }
    fun saveHeaderStyle(v: String) { headerStyle = v; sp.edit().putString("header_style", v).apply() }

    fun saveLinkView(v: String) { linkView = v; sp.edit().putString("link_view", v).apply() }
    fun saveFolderView(v: String) { folderView = v; sp.edit().putString("folder_view", v).apply() }
    fun saveShowThumbs(v: Boolean) { showThumbs = v; sp.edit().putBoolean("show_thumbs", v).apply() }
    fun saveShowDesc(v: Boolean) { showDesc = v; sp.edit().putBoolean("show_desc", v).apply() }
    fun saveShowTags(v: Boolean) { showTags = v; sp.edit().putBoolean("show_tags", v).apply() }
    fun saveLastSaveFolder(v: Long?) { lastSaveFolder = v ?: -1L; sp.edit().putLong("last_save_folder", v ?: -1L).apply() }

    fun saveWallpaperPreset(key: String) { wallpaper = key; sp.edit().putString("wallpaper", key).apply() }
    fun saveWallpaperColor(argb: Long, lum: Float) {
        wallpaper = "color"; wallpaperColor = argb; wallpaperLum = lum
        sp.edit().putString("wallpaper", "color").putLong("wallpaper_color", argb).putFloat("wallpaper_lum", lum).apply()
    }
    fun saveWallpaperPhoto(lum: Float) {
        wallpaper = "photo"; wallpaperLum = lum; wallpaperVersion += 1
        sp.edit().putString("wallpaper", "photo").putFloat("wallpaper_lum", lum).putInt("wallpaper_ver", wallpaperVersion).apply()
    }
    fun saveWallpaperDim(v: Float) { wallpaperDim = v; sp.edit().putFloat("wallpaper_dim", v).apply() }

    fun saveAccent(v: String) { accent = v; sp.edit().putString("accent", v).apply() }
    fun saveCustomAccent(v: Long) { customAccent = v; accent = "custom"; sp.edit().putLong("accent_custom", v).putString("accent", "custom").apply() }
    fun saveCorners(v: String) { corners = v; sp.edit().putString("corners", v).apply() }
    fun saveNavStyle(v: String) { navStyle = v; sp.edit().putString("nav_style", v).apply() }
    fun saveOnboarded(v: Boolean) { onboarded = v; sp.edit().putBoolean("onboarded", v).apply() }
    fun saveAutoBackup(v: Boolean) { autoBackup = v; sp.edit().putBoolean("auto_backup", v).apply() }
    fun saveLastAutoBackup(v: Long) { lastAutoBackup = v; sp.edit().putLong("last_auto_backup", v).apply() }
    fun saveLastDriveBackup(v: Long) { lastDriveBackup = v; sp.edit().putLong("last_drive_backup", v).apply() }

    fun saveThemeMode(v: String) { themeMode = v; sp.edit().putString("theme", v).apply() }
    fun saveDefaultOpen(v: String) { defaultOpen = v; sp.edit().putString("open", v).apply() }
    fun saveAutoFetch(v: Boolean) { autoFetch = v; sp.edit().putBoolean("autofetch", v).apply() }
    fun saveOfflineDefault(v: Boolean) { offlineDefault = v; sp.edit().putBoolean("offline_default", v).apply() }
    fun saveBatchCap(v: Int) { batchCap = v; sp.edit().putInt("batch_cap", v).apply() }
    fun saveClipboardDetect(v: Boolean) { clipboardDetect = v; sp.edit().putBoolean("clip_detect", v).apply() }
    fun saveQuickNotification(v: Boolean) { quickNotification = v; sp.edit().putBoolean("quick_notif", v).apply() }
    fun saveLockEnabled(v: Boolean) { lockEnabled = v; sp.edit().putBoolean("lock", v).apply() }
    fun saveBiometric(v: Boolean) { biometric = v; sp.edit().putBoolean("biometric", v).apply() }

    // ---------- v0.1 looks, bottom bar, splash and tools ----------
    var themeId by mutableStateOf(sp.getString("theme_id", "glass_teal") ?: "glass_teal")
        private set
    var navTabs by mutableStateOf(sp.getString("nav_tabs", "home,clone,files,apps,tools,settings") ?: "home,clone,files,apps,tools,settings")
        private set
    var navLabels by mutableStateOf(sp.getBoolean("nav_labels", true))
        private set
    var basketSize by mutableStateOf(sp.getString("basket_size", "xl") ?: "xl")
        private set
    var basketPlus by mutableStateOf(sp.getString("basket_plus", "top") ?: "top")
        private set
    var splashSeconds by mutableStateOf(sp.getInt("splash_seconds_v2", 4))
        private set
    var splashTapSkip by mutableStateOf(sp.getBoolean("splash_tap_skip", true))
        private set
    /** First-run feature tour (sliding tiles after the opening screen). */
    var tourSeen by mutableStateOf(sp.getBoolean("tour_seen", false))
        private set
    /** Home page sections. The older default is moved once to the new one (pinned shortcuts, My files tile, services). */
    var homeSections by mutableStateOf(
        (sp.getString("home_sections", null) ?: HOME_DEFAULT).let { if (it == "chips,quick,tiles,tools,recent") HOME_DEFAULT else it }
    )
        private set
    var homeTileStyle by mutableStateOf(sp.getString("home_tile_style", "theme") ?: "theme")
        private set
    var linkCardStyle by mutableStateOf(sp.getString("link_card_style", "theme") ?: "theme")
        private set
    var linkCorner by mutableStateOf(sp.getInt("link_corner", 20))
        private set
    var linkDensity by mutableStateOf(sp.getString("link_density", "comfortable") ?: "comfortable")
        private set
    var faviconShape by mutableStateOf(sp.getString("favicon_shape", "rounded") ?: "rounded")
        private set
    var folderStyle by mutableStateOf(sp.getString("folder_style", "colorful") ?: "colorful")
        private set
    var folderIconSize by mutableStateOf(sp.getInt("folder_icon_size", 40))
        private set
    var apkToDownloads by mutableStateOf(sp.getBoolean("apk_to_downloads", true))
        private set
    var apkToLibrary by mutableStateOf(sp.getBoolean("apk_to_library", true))
        private set
    var apkSort by mutableStateOf(sp.getString("apk_sort", "name") ?: "name")
        private set
    var fontScale by mutableStateOf(sp.getFloat("font_scale", 1f))
        private set
    var animations by mutableStateOf(sp.getBoolean("animations", true))
        private set
    var haptics by mutableStateOf(sp.getBoolean("haptics", true))
        private set
    var openInside by mutableStateOf(sp.getBoolean("open_inside", true))
        private set
    var confirmDelete by mutableStateOf(sp.getBoolean("confirm_delete", true))
        private set
    var startTab by mutableStateOf(sp.getString("start_tab", "home") ?: "home")
        private set
    var recentCount by mutableStateOf(sp.getInt("recent_count", 5))
        private set

    fun saveThemeId(v: String) { themeId = v; sp.edit().putString("theme_id", v).apply() }
    fun saveNavTabs(v: String) { navTabs = v; sp.edit().putString("nav_tabs", v).apply() }
    fun saveNavLabels(v: Boolean) { navLabels = v; sp.edit().putBoolean("nav_labels", v).apply() }
    fun saveBasketSize(v: String) { basketSize = v; sp.edit().putString("basket_size", v).apply() }
    fun saveBasketPlus(v: String) { basketPlus = v; sp.edit().putString("basket_plus", v).apply() }
    fun saveSplashSeconds(v: Int) { splashSeconds = v; sp.edit().putInt("splash_seconds_v2", v).apply() }
    fun saveSplashTapSkip(v: Boolean) { splashTapSkip = v; sp.edit().putBoolean("splash_tap_skip", v).apply() }
    fun saveTourSeen(v: Boolean) { tourSeen = v; sp.edit().putBoolean("tour_seen", v).apply() }
    fun saveHomeSections(v: String) { homeSections = v; sp.edit().putString("home_sections", v).apply() }
    fun saveHomeTileStyle(v: String) { homeTileStyle = v; sp.edit().putString("home_tile_style", v).apply() }
    fun saveLinkCardStyle(v: String) { linkCardStyle = v; sp.edit().putString("link_card_style", v).apply() }
    fun saveLinkCorner(v: Int) { linkCorner = v; sp.edit().putInt("link_corner", v).apply() }
    fun saveLinkDensity(v: String) { linkDensity = v; sp.edit().putString("link_density", v).apply() }
    fun saveFaviconShape(v: String) { faviconShape = v; sp.edit().putString("favicon_shape", v).apply() }
    fun saveFolderStyle(v: String) { folderStyle = v; sp.edit().putString("folder_style", v).apply() }
    fun saveFolderIconSize(v: Int) { folderIconSize = v; sp.edit().putInt("folder_icon_size", v).apply() }
    fun saveApkToDownloads(v: Boolean) { apkToDownloads = v; sp.edit().putBoolean("apk_to_downloads", v).apply() }
    fun saveApkToLibrary(v: Boolean) { apkToLibrary = v; sp.edit().putBoolean("apk_to_library", v).apply() }
    fun saveApkSort(v: String) { apkSort = v; sp.edit().putString("apk_sort", v).apply() }
    fun saveFontScale(v: Float) { fontScale = v; sp.edit().putFloat("font_scale", v).apply() }
    fun saveAnimations(v: Boolean) { animations = v; sp.edit().putBoolean("animations", v).apply() }
    fun saveHaptics(v: Boolean) { haptics = v; sp.edit().putBoolean("haptics", v).apply() }
    fun saveOpenInside(v: Boolean) { openInside = v; sp.edit().putBoolean("open_inside", v).apply() }
    fun saveConfirmDelete(v: Boolean) { confirmDelete = v; sp.edit().putBoolean("confirm_delete", v).apply() }
    fun saveStartTab(v: String) { startTab = v; sp.edit().putString("start_tab", v).apply() }
    fun saveRecentCount(v: Int) { recentCount = v; sp.edit().putInt("recent_count", v).apply() }

    // ---------- Customizations: bottom bar studio, app icon, per-tab looks ----------
    /** Free-form customization values (keys like "bar.shape", "tab.files.header", "app.icon"). */
    private val customMap = androidx.compose.runtime.mutableStateMapOf<String, String>().also { m ->
        sp.all.forEach { (k, v) -> if (k.startsWith("c.") && v is String) m[k] = v }
    }
    fun hasStyleSchedules(): Boolean =
        customMap.any { (key, value) -> key.startsWith("c.rotate.") && key.endsWith(".interval") && value != "0" } ||
            sp.all.any { (key, value) -> key.startsWith("c.rotate.") && key.endsWith(".interval") && value is String && value != "0" }
    fun custom(key: String, def: String): String {
        // Read through to storage so a second Prefs instance (LinkKeys settings,
        // style rotation) never serves a stale schedule; own writes still
        // recompose through customMap.
        val inMap = customMap["c.$key"]
        return try { sp.getString("c.$key", null) } catch (_: ClassCastException) { null } ?: inMap ?: def
    }
    fun saveCustom(key: String, v: String) { customMap["c.$key"] = v; sp.edit().putString("c.$key", v).apply() }
    fun clearCustom(prefix: String) {
        val keys = customMap.keys.filter { it.startsWith("c.$prefix") }
        keys.forEach { customMap.remove(it) }
        val e = sp.edit(); keys.forEach { e.remove(it) }; e.apply()
    }

    fun setPin(pin: String) {
        pinHash = hash(pin)
        sp.edit().putString("pin", pinHash).apply()
    }

    fun clearPin() {
        pinHash = ""
        sp.edit().remove("pin").apply()
    }

    fun checkPin(pin: String): Boolean = pinHash.isNotEmpty() && hash(pin) == pinHash

    private fun hash(pin: String): String {
        val d = MessageDigest.getInstance("SHA-256").digest("datashelf:$pin".toByteArray())
        return d.joinToString("") { "%02x".format(it) }
    }
}
