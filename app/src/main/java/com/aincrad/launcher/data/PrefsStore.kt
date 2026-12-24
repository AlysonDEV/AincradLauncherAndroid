package com.aincrad.launcher.data

import android.content.Context
import android.graphics.Typeface
import com.aincrad.launcher.ui.clock.ClockStyle
import org.json.JSONArray
import org.json.JSONObject

class PrefsStore(context: Context) {

    enum class ThemeMode(val id: String, val title: String) {
        AINCRAD_SLATE("aincrad_slate", "Aincrad Slate"),
        NIAGARA_MIDNIGHT("niagara_midnight", "Niagara Midnight"),
        OBSIDIAN_MONO("obsidian_mono", "Obsidian Mono"),
        SAKURA_DUSK("sakura_dusk", "Sakura Dusk"),
        MONOCHROME_DUNES("monochrome_dunes", "Monochrome Dunes"),
        LIGHT("light", "Claro (IPS)"),
        MATERIAL_YOU("material_you", "Material You");

        companion object {
            fun fromId(id: String?): ThemeMode {
                if (id == "dark") return AINCRAD_SLATE
                return entries.firstOrNull { it.id == id } ?: AINCRAD_SLATE
            }
        }
    }

    enum class StackWidgetType(val title: String) {
        MEDIA("Mídia HUD — Música tocando"),
        SUMMARY("Resumo & Agenda"),
        NOTES("Notas Rápidas"),
        QUICK_TOOLS("Ferramentas Rápidas — Câmera, Alarme, Config");
    }

    data class PopupFolder(
        val id: String,
        val name: String,
        val appKeys: List<String>
    )

    enum class DoubleTapAction(val id: String) {
        SEARCH("search"),
        ALL_APPS("all_apps");

        companion object {
            fun fromId(id: String?): DoubleTapAction =
                entries.firstOrNull { it.id == id } ?: SEARCH
        }
    }

    enum class WallpaperSource(val id: String) {
        PRESET("preset"),
        GALLERY("gallery"),
        SYSTEM("system");

        companion object {
            fun fromId(id: String?): WallpaperSource =
                entries.firstOrNull { it.id == id } ?: PRESET
        }
    }

    enum class FontStyle(val id: String, val label: String) {
        SANS_SERIF("sans_serif", "Sans-Serif"),
        SANS_LIGHT("sans_light", "Sans Light"),
        MONOSPACE("monospace", "Monospace"),
        SERIF("serif", "Serif");

        fun toTypeface(): Typeface = when (this) {
            SANS_SERIF -> Typeface.SANS_SERIF
            SANS_LIGHT -> Typeface.create("sans-serif-light", Typeface.NORMAL)
            MONOSPACE -> Typeface.MONOSPACE
            SERIF -> Typeface.SERIF
        }

        companion object {
            fun fromId(id: String?): FontStyle =
                entries.firstOrNull { it.id == id } ?: SANS_SERIF
        }
    }

    enum class IconStyle(val id: String, val label: String) {
        UNIFORM_SQUIRCLE("uniform_squircle", "Squircle Uniforme"),
        UNIFORM_CIRCLE("uniform_circle", "Círculo Uniforme"),
        MONOCHROME_HUD("monochrome_hud", "Monocromático HUD"),
        MINIMAL_DOTS("minimal_dots", "Minimal Dots");

        companion object {
            fun fromId(id: String?): IconStyle =
                entries.firstOrNull { it.id == id } ?: UNIFORM_SQUIRCLE
        }
    }

    private val prefs = context.getSharedPreferences("aincrad_prefs", Context.MODE_PRIVATE)

    var scrimOpacity: Int
        get() = prefs.getInt(KEY_SCRIM_OPACITY, 55).coerceIn(0, 90)
        set(value) = prefs.edit().putInt(KEY_SCRIM_OPACITY, value.coerceIn(0, 90)).apply()

    var themeMode: ThemeMode
        get() = ThemeMode.fromId(prefs.getString(KEY_THEME_MODE, ThemeMode.AINCRAD_SLATE.id))
        set(value) = prefs.edit().putString(KEY_THEME_MODE, value.id).apply()

    var clockStyle: ClockStyle
        get() {
            val raw = prefs.getString(KEY_CLOCK_STYLE, ClockStyle.MINIMAL_HUD.name) ?: return ClockStyle.MINIMAL_HUD
            return when (raw) {
                "minimal_hud" -> ClockStyle.MINIMAL_HUD
                "compact" -> ClockStyle.COMPACT
                "hidden" -> ClockStyle.HIDDEN
                else -> ClockStyle.entries.firstOrNull { it.name == raw } ?: ClockStyle.MINIMAL_HUD
            }
        }
        set(value) = prefs.edit().putString(KEY_CLOCK_STYLE, value.name).apply()

    var lastSeenVersionCode: Int
        get() = prefs.getInt(KEY_LAST_SEEN_VERSION_CODE, 0)
        set(value) = prefs.edit().putInt(KEY_LAST_SEEN_VERSION_CODE, value).apply()

    var quickNote: String
        get() = prefs.getString(KEY_QUICK_NOTE, "") ?: ""
        set(value) = prefs.edit().putString(KEY_QUICK_NOTE, value).apply()

    var usageBreakerEnabled: Boolean
        get() = prefs.getBoolean(KEY_USAGE_BREAKER_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_USAGE_BREAKER_ENABLED, value).apply()

    var usageBreakerMinutes: Int
        get() = prefs.getInt(KEY_USAGE_BREAKER_MINUTES, 20).coerceIn(5, 120)
        set(value) = prefs.edit().putInt(KEY_USAGE_BREAKER_MINUTES, value.coerceIn(5, 120)).apply()

    var lastOpenedBreakerPkg: String?
        get() = prefs.getString(KEY_LAST_BREAKER_PKG, null)
        set(value) = prefs.edit().putString(KEY_LAST_BREAKER_PKG, value).apply()

    var lastOpenedBreakerTimeMs: Long
        get() = prefs.getLong(KEY_LAST_BREAKER_TIME, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_BREAKER_TIME, value).apply()

    var hideStatusBarInFavorites: Boolean
        get() = prefs.getBoolean(KEY_HIDE_STATUS_BAR_FAV, true)
        set(value) = prefs.edit().putBoolean(KEY_HIDE_STATUS_BAR_FAV, value).apply()

    var drawerReleaseAnimMs: Int
        get() = prefs.getInt(KEY_DRAWER_RELEASE_ANIM_MS, 420).coerceIn(0, 1500)
        set(value) = prefs.edit().putInt(KEY_DRAWER_RELEASE_ANIM_MS, value.coerceIn(0, 1500)).apply()

    var inlineNotificationsEnabled: Boolean
        get() = prefs.getBoolean(KEY_INLINE_NOTIF_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_INLINE_NOTIF_ENABLED, value).apply()

    fun getEnabledStackWidgets(): List<StackWidgetType> {
        val raw = prefs.getString(KEY_STACK_WIDGETS, null)
            ?: return listOf(
                StackWidgetType.MEDIA,
                StackWidgetType.SUMMARY,
                StackWidgetType.NOTES,
                StackWidgetType.QUICK_TOOLS
            )
        if (raw.isEmpty()) return emptyList()
        return raw.split(',').mapNotNull { name ->
            StackWidgetType.entries.firstOrNull { it.name == name }
        }
    }

    fun setEnabledStackWidgets(list: List<StackWidgetType>) {
        val serialized = list.joinToString(",") { it.name }
        prefs.edit().putString(KEY_STACK_WIDGETS, serialized).apply()
    }

    fun getUsageBreakerApps(): Set<String> {
        val raw = prefs.getStringSet(KEY_USAGE_BREAKER_APPS, emptySet()) ?: emptySet()
        return HashSet(raw)
    }

    fun setUsageBreakerApps(packages: Set<String>) {
        prefs.edit().putStringSet(KEY_USAGE_BREAKER_APPS, HashSet(packages)).apply()
    }

    fun getFolders(): List<PopupFolder> {
        val raw = prefs.getString(KEY_POPUP_FOLDERS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val result = ArrayList<PopupFolder>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                val name = obj.optString("name").takeIf { it.isNotBlank() } ?: continue
                val keysArr = obj.optJSONArray("apps") ?: JSONArray()
                val keys = ArrayList<String>(keysArr.length())
                for (j in 0 until keysArr.length()) {
                    val k = keysArr.optString(j)
                    if (k.isNotBlank()) keys.add(k)
                }
                result.add(PopupFolder(id, name, keys))
            }
            result
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun saveFolders(folders: List<PopupFolder>) {
        val arr = JSONArray()
        for (folder in folders) {
            val obj = JSONObject()
            obj.put("id", folder.id)
            obj.put("name", folder.name)
            val appsArr = JSONArray()
            for (k in folder.appKeys) appsArr.put(k)
            obj.put("apps", appsArr)
            arr.put(obj)
        }
        prefs.edit().putString(KEY_POPUP_FOLDERS, arr.toString()).apply()
    }

    fun addAppToFolder(folderName: String, appKey: String) {
        val cleanName = folderName.trim().ifEmpty { "Pasta" }
        val current = getFolders().toMutableList()
        // Remove app from any existing folder first
        for (i in current.indices) {
            val f = current[i]
            if (f.appKeys.contains(appKey)) {
                current[i] = f.copy(appKeys = f.appKeys.filter { it != appKey })
            }
        }
        val existingIdx = current.indexOfFirst { it.name.equals(cleanName, ignoreCase = true) }
        if (existingIdx >= 0) {
            val f = current[existingIdx]
            current[existingIdx] = f.copy(appKeys = f.appKeys + appKey)
        } else {
            val id = "folder_${System.currentTimeMillis()}"
            current.add(PopupFolder(id, cleanName, listOf(appKey)))
        }
        saveFolders(current.filter { it.appKeys.isNotEmpty() })
    }

    fun removeAppFromFolder(folderId: String, appKey: String) {
        val current = getFolders().mapNotNull { f ->
            if (f.id == folderId) {
                val remaining = f.appKeys.filter { it != appKey }
                if (remaining.isEmpty()) null else f.copy(appKeys = remaining)
            } else {
                f
            }
        }
        saveFolders(current)
    }

    fun getFolderedAppKeys(): Set<String> {
        val set = HashSet<String>()
        for (f in getFolders()) {
            set.addAll(f.appKeys)
        }
        return set
    }

    var iconPackPackage: String?
        get() = prefs.getString(KEY_ICON_PACK, null)?.takeIf { it.isNotBlank() }
        set(value) = prefs.edit().putString(KEY_ICON_PACK, value).apply()

    var doubleTapAction: DoubleTapAction
        get() = DoubleTapAction.fromId(prefs.getString(KEY_DOUBLE_TAP, DoubleTapAction.SEARCH.id))
        set(value) = prefs.edit().putString(KEY_DOUBLE_TAP, value.id).apply()

    var wallpaperSource: WallpaperSource
        get() = WallpaperSource.fromId(prefs.getString(KEY_WALLPAPER_SOURCE, WallpaperSource.PRESET.id))
        set(value) = prefs.edit().putString(KEY_WALLPAPER_SOURCE, value.id).apply()

    var wallpaperPreset: String
        get() = prefs.getString(KEY_WALLPAPER_PRESET, WallpaperPresets.Preset.AINCRAD_GRID.name)
            ?: WallpaperPresets.Preset.AINCRAD_GRID.name
        set(value) = prefs.edit().putString(KEY_WALLPAPER_PRESET, value).apply()

    var wallpaperVersion: Long
        get() = prefs.getLong(KEY_WALLPAPER_VERSION, 0L)
        set(value) = prefs.edit().putLong(KEY_WALLPAPER_VERSION, value).apply()

    fun bumpWallpaperVersion() {
        wallpaperVersion = wallpaperVersion + 1L
    }

    var iconStyle: IconStyle
        get() = IconStyle.fromId(prefs.getString(KEY_ICON_STYLE, IconStyle.UNIFORM_SQUIRCLE.id))
        set(value) = prefs.edit().putString(KEY_ICON_STYLE, value.id).apply()

    var fontStyle: FontStyle
        get() = FontStyle.fromId(prefs.getString(KEY_FONT_STYLE, FontStyle.SANS_SERIF.id))
        set(value) = prefs.edit().putString(KEY_FONT_STYLE, value.id).apply()

    var mediaWidgetEnabled: Boolean
        get() = prefs.getBoolean(KEY_MEDIA_WIDGET_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_MEDIA_WIDGET_ENABLED, value).apply()

    var mediaPermissionDismissed: Boolean
        get() = prefs.getBoolean(KEY_MEDIA_PERMISSION_DISMISSED, false)
        set(value) = prefs.edit().putBoolean(KEY_MEDIA_PERMISSION_DISMISSED, value).apply()

    fun getHiddenApps(): Set<String> {
        val raw = prefs.getStringSet(KEY_HIDDEN_APPS, emptySet()) ?: emptySet()
        return HashSet(raw)
    }

    fun hideApp(key: String) {
        val next = HashSet(getHiddenApps())
        if (next.add(key)) {
            prefs.edit().putStringSet(KEY_HIDDEN_APPS, next).apply()
        }
    }

    fun unhideApp(key: String) {
        val next = HashSet(getHiddenApps())
        if (next.remove(key)) {
            prefs.edit().putStringSet(KEY_HIDDEN_APPS, next).apply()
        }
    }

    private companion object {
        const val KEY_SCRIM_OPACITY = "scrim_opacity"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_CLOCK_STYLE = "clock_style"
        const val KEY_ICON_PACK = "icon_pack_package"
        const val KEY_DOUBLE_TAP = "double_tap_action"
        const val KEY_HIDDEN_APPS = "hidden_apps"
        const val KEY_WALLPAPER_SOURCE = "wallpaper_source"
        const val KEY_WALLPAPER_PRESET = "wallpaper_preset"
        const val KEY_WALLPAPER_VERSION = "wallpaper_version"
        const val KEY_ICON_STYLE = "icon_style"
        const val KEY_FONT_STYLE = "font_style"
        const val KEY_MEDIA_WIDGET_ENABLED = "media_widget_enabled"
        const val KEY_MEDIA_PERMISSION_DISMISSED = "media_permission_dismissed"
        const val KEY_LAST_SEEN_VERSION_CODE = "last_seen_version_code"
        const val KEY_QUICK_NOTE = "quick_note"
        const val KEY_POPUP_FOLDERS = "popup_folders"
        const val KEY_USAGE_BREAKER_ENABLED = "usage_breaker_enabled"
        const val KEY_USAGE_BREAKER_MINUTES = "usage_breaker_minutes"
        const val KEY_USAGE_BREAKER_APPS = "usage_breaker_apps"
        const val KEY_LAST_BREAKER_PKG = "last_breaker_pkg"
        const val KEY_LAST_BREAKER_TIME = "last_breaker_time"
        const val KEY_HIDE_STATUS_BAR_FAV = "hide_status_bar_in_favorites"
        const val KEY_DRAWER_RELEASE_ANIM_MS = "drawer_release_anim_ms"
        const val KEY_INLINE_NOTIF_ENABLED = "inline_notifications_enabled"
        const val KEY_STACK_WIDGETS = "enabled_stack_widgets"
    }
}
