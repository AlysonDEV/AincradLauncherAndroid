package com.aincrad.launcher.data

import android.content.Context
import com.aincrad.launcher.model.AppEntry

class FavoritesStore(context: Context) {

    private val prefs = context.getSharedPreferences("aincrad_favorites", Context.MODE_PRIVATE)

    fun isInitialized(): Boolean = prefs.getBoolean(KEY_INITIALIZED, false)

    fun getFavoriteKeys(): Set<String> {
        val raw = prefs.getString(KEY_FAVORITES, "") ?: ""
        if (raw.isBlank()) return emptySet()
        return raw.split('\n').filter { it.isNotBlank() }.toSet()
    }

    fun toggleFavorite(key: String): Boolean {
        val current = getFavoriteKeys().toMutableList()
        val added: Boolean
        if (current.contains(key)) {
            current.remove(key)
            added = false
        } else {
            current.add(key)
            added = true
        }
        save(current)
        return added
    }

    fun ensureDefaults(allApps: List<AppEntry>) {
        if (isInitialized() || allApps.isEmpty()) return
        val preferredPackages = listOf(
            "com.whatsapp",
            "com.android.chrome",
            "com.spotify.music",
            "com.google.android.youtube",
            "com.android.camera",
            "com.oplus.camera",
            "com.android.settings"
        )
        val picked = mutableListOf<String>()
        for (pkg in preferredPackages) {
            val match = allApps.firstOrNull { it.packageName == pkg }
            if (match != null && !picked.contains(match.key)) {
                picked.add(match.key)
            }
            if (picked.size >= 6) break
        }
        if (picked.size < 6) {
            for (app in allApps) {
                if (!picked.contains(app.key)) {
                    picked.add(app.key)
                }
                if (picked.size >= 6) break
            }
        }
        save(picked)
        prefs.edit().putBoolean(KEY_INITIALIZED, true).apply()
    }

    private fun save(keys: List<String>) {
        prefs.edit().putString(KEY_FAVORITES, keys.joinToString("\n")).apply()
    }

    private companion object {
        const val KEY_INITIALIZED = "initialized"
        const val KEY_FAVORITES = "favorite_keys"
    }
}
