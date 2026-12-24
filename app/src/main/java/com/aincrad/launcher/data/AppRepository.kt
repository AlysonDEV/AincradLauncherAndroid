package com.aincrad.launcher.data

import android.content.Context
import android.content.pm.LauncherApps
import android.os.UserHandle
import android.os.UserManager
import com.aincrad.launcher.model.AppEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Collator
import java.text.Normalizer
import java.util.Locale

class AppRepository(private val context: Context) {

    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)
    private val collator = Collator.getInstance(Locale("pt", "BR")).apply {
        strength = Collator.PRIMARY
    }

    suspend fun loadAllApps(): List<AppEntry> = withContext(Dispatchers.IO) {
        val myPackage = context.packageName
        val profiles = userManager?.userProfiles ?: listOf(android.os.Process.myUserHandle())
        val result = ArrayList<AppEntry>(96)

        for (user in profiles) {
            val activities = try {
                launcherApps.getActivityList(null, user)
            } catch (_: Throwable) {
                emptyList()
            }
            for (info in activities) {
                val pkg = info.applicationInfo.packageName
                if (pkg == myPackage) continue
                val label = info.label?.toString()?.trim().orEmpty().ifEmpty { pkg }
                result.add(
                    AppEntry(
                        label = label,
                        packageName = pkg,
                        componentName = info.componentName,
                        userHandle = user,
                        firstLetter = normalizeFirstLetter(label),
                        activityInfo = info
                    )
                )
            }
        }

        result.sortWith { a, b -> collator.compare(a.label, b.label) }
        result
    }

    fun registerCallback(callback: LauncherApps.Callback) {
        launcherApps.registerCallback(callback)
    }

    fun unregisterCallback(callback: LauncherApps.Callback) {
        launcherApps.unregisterCallback(callback)
    }

    fun launch(entry: AppEntry) {
        try {
            launcherApps.startMainActivity(entry.componentName, entry.userHandle, null, null)
        } catch (_: Throwable) {
            val fallback = context.packageManager.getLaunchIntentForPackage(entry.packageName)
            if (fallback != null) {
                context.startActivity(fallback)
            }
        }
    }

    fun openAppInfo(entry: AppEntry) {
        try {
            launcherApps.startAppDetailsActivity(entry.componentName, entry.userHandle, null, null)
        } catch (_: Throwable) {
        }
    }

    suspend fun getAppShortcuts(entry: AppEntry): List<android.content.pm.ShortcutInfo> =
        withContext(Dispatchers.IO) {
            try {
                val query = LauncherApps.ShortcutQuery().apply {
                    setPackage(entry.packageName)
                    setQueryFlags(
                        LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                            LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST
                    )
                }
                launcherApps.getShortcuts(query, entry.userHandle)?.take(4) ?: emptyList()
            } catch (_: SecurityException) {
                emptyList()
            } catch (_: Throwable) {
                emptyList()
            }
        }

    fun startShortcut(shortcut: android.content.pm.ShortcutInfo) {
        try {
            launcherApps.startShortcut(shortcut, null, null)
        } catch (_: Throwable) {
        }
    }

    private fun normalizeFirstLetter(label: String): Char {
        if (label.isEmpty()) return '#'
        val normalized = Normalizer.normalize(label.substring(0, 1), Normalizer.Form.NFD)
        for (ch in normalized) {
            val upper = ch.uppercaseChar()
            if (upper in 'A'..'Z') return upper
        }
        return '#'
    }
}
