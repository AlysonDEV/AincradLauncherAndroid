package com.aincrad.launcher.model

import android.content.ComponentName
import android.content.pm.LauncherActivityInfo
import android.os.UserHandle

data class AppEntry(
    val label: String,
    val packageName: String,
    val componentName: ComponentName,
    val userHandle: UserHandle,
    val firstLetter: Char,
    val activityInfo: LauncherActivityInfo? = null
) {
    val key: String = "${componentName.flattenToShortString()}#${userHandle.hashCode()}"
}
