package com.aincrad.launcher.media

import android.app.Notification
import android.os.Handler
import android.os.Looper
import android.service.notification.StatusBarNotification
import java.util.concurrent.CopyOnWriteArraySet

data class AppNotifSummary(
    val count: Int,
    val preview: String
)

object NotificationStore {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val listeners = CopyOnWriteArraySet<() -> Unit>()

    @Volatile
    private var snapshot: Map<String, AppNotifSummary> = emptyMap()

    private val notifyRunnable = Runnable {
        for (listener in listeners) {
            listener()
        }
    }

    fun getSnapshot(): Map<String, AppNotifSummary> = snapshot

    fun addListener(listener: () -> Unit) {
        listeners.add(listener)
    }

    fun removeListener(listener: () -> Unit) {
        listeners.remove(listener)
        if (listeners.isEmpty()) {
            mainHandler.removeCallbacks(notifyRunnable)
        }
    }

    fun updateFromActive(notifications: Array<StatusBarNotification>?, ownPackage: String) {
        if (notifications == null) return

        val counts = HashMap<String, Int>()
        val latestTime = HashMap<String, Long>()
        val latestPreview = HashMap<String, String>()

        val ignoreFlags = Notification.FLAG_ONGOING_EVENT or
            Notification.FLAG_FOREGROUND_SERVICE or
            Notification.FLAG_GROUP_SUMMARY

        for (sbn in notifications) {
            val pkg = sbn.packageName ?: continue
            if (pkg == ownPackage) continue
            val notif = sbn.notification ?: continue
            if ((notif.flags and ignoreFlags) != 0) continue

            counts[pkg] = (counts[pkg] ?: 0) + 1

            val prevTime = latestTime[pkg] ?: Long.MIN_VALUE
            if (sbn.postTime >= prevTime) {
                val extras = notif.extras
                val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
                val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
                val combined = when {
                    title.isNotEmpty() && text.isNotEmpty() -> "$title: $text"
                    title.isNotEmpty() -> title
                    text.isNotEmpty() -> text
                    else -> ""
                }
                latestTime[pkg] = sbn.postTime
                if (combined.isNotEmpty()) {
                    latestPreview[pkg] = if (combined.length > 80) combined.substring(0, 77) + "..." else combined
                }
            }
        }

        val next = HashMap<String, AppNotifSummary>(counts.size)
        for ((pkg, cnt) in counts) {
            next[pkg] = AppNotifSummary(cnt, latestPreview[pkg].orEmpty())
        }
        snapshot = next

        mainHandler.removeCallbacks(notifyRunnable)
        if (listeners.isNotEmpty()) {
            mainHandler.postDelayed(notifyRunnable, 100L)
        }
    }
}
