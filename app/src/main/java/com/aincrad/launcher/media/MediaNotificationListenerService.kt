package com.aincrad.launcher.media

import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class MediaNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        NotificationStore.updateFromActive(
            try { activeNotifications } catch (_: Throwable) { null },
            packageName
        )
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        NotificationStore.updateFromActive(
            try { activeNotifications } catch (_: Throwable) { null },
            packageName
        )
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        NotificationStore.updateFromActive(
            try { activeNotifications } catch (_: Throwable) { null },
            packageName
        )
    }

    companion object {
        fun componentName(context: Context): ComponentName =
            ComponentName(context.applicationContext, MediaNotificationListenerService::class.java)

        fun isEnabled(context: Context): Boolean {
            val flat = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ) ?: return false
            val target = componentName(context)
            return flat.split(':').any { ComponentName.unflattenFromString(it) == target }
        }
    }
}
