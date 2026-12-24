package com.aincrad.launcher.data

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build

data class LauncherThemeSpec(
    val id: String,
    val title: String,
    val bgPrimary: Int,
    val bgElevated: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val accent: Int,
    val dividerColor: Int,
    val waveBaseText: Int,
    val scrimBaseRgb: Int,
    val typeface: Typeface,
    val isLight: Boolean = false
)

object LauncherThemes {

    fun resolve(context: Context, mode: PrefsStore.ThemeMode): LauncherThemeSpec {
        return when (mode) {
            PrefsStore.ThemeMode.AINCRAD_SLATE -> LauncherThemeSpec(
                id = mode.id,
                title = mode.title,
                bgPrimary = 0xFF14181F.toInt(),
                bgElevated = 0xFF1E242E.toInt(),
                textPrimary = 0xFFECEFF4.toInt(),
                textSecondary = 0xFFA3B1C2.toInt(),
                accent = 0xFF5CE1E6.toInt(),
                dividerColor = 0x1AECEFF4,
                waveBaseText = Color.argb(145, 236, 239, 244),
                scrimBaseRgb = Color.rgb(14, 18, 24),
                typeface = Typeface.SANS_SERIF
            )
            PrefsStore.ThemeMode.NIAGARA_MIDNIGHT -> LauncherThemeSpec(
                id = mode.id,
                title = mode.title,
                bgPrimary = 0xFF0F141E.toInt(),
                bgElevated = 0xFF192130.toInt(),
                textPrimary = 0xFFE3E8F2.toInt(),
                textSecondary = 0xFF9AA8BE.toInt(),
                accent = 0xFFA8C7FA.toInt(),
                dividerColor = 0x1AE3E8F2,
                waveBaseText = Color.argb(145, 227, 232, 242),
                scrimBaseRgb = Color.rgb(15, 20, 30),
                typeface = Typeface.SANS_SERIF
            )
            PrefsStore.ThemeMode.OBSIDIAN_MONO -> LauncherThemeSpec(
                id = mode.id,
                title = mode.title,
                bgPrimary = 0xFF0D0F12.toInt(),
                bgElevated = 0xFF161A20.toInt(),
                textPrimary = 0xFFECEFF4.toInt(),
                textSecondary = 0xFF9BA3B0.toInt(),
                accent = 0xFFD8DEE9.toInt(),
                dividerColor = 0x1AECEFF4,
                waveBaseText = Color.argb(145, 236, 239, 244),
                scrimBaseRgb = Color.rgb(13, 15, 18),
                typeface = Typeface.MONOSPACE
            )
            PrefsStore.ThemeMode.SAKURA_DUSK -> LauncherThemeSpec(
                id = mode.id,
                title = mode.title,
                bgPrimary = 0xFF1A1419.toInt(),
                bgElevated = 0xFF261D24.toInt(),
                textPrimary = 0xFFF5EAEF.toInt(),
                textSecondary = 0xFFC2ABB6.toInt(),
                accent = 0xFFF4B8C4.toInt(),
                dividerColor = 0x1AF5EAEF,
                waveBaseText = Color.argb(145, 245, 234, 239),
                scrimBaseRgb = Color.rgb(26, 20, 25),
                typeface = Typeface.SERIF
            )
            PrefsStore.ThemeMode.MONOCHROME_DUNES -> LauncherThemeSpec(
                id = mode.id,
                title = mode.title,
                bgPrimary = 0xFF14171C.toInt(),
                bgElevated = 0xFF1D2229.toInt(),
                textPrimary = 0xFFF2F4F8.toInt(),
                textSecondary = 0xFFB0B8C4.toInt(),
                accent = 0xFFE6EBF2.toInt(),
                dividerColor = 0x1AF2F4F8,
                waveBaseText = Color.argb(150, 242, 244, 248),
                scrimBaseRgb = Color.rgb(18, 22, 28),
                typeface = Typeface.SANS_SERIF
            )
            PrefsStore.ThemeMode.LIGHT -> LauncherThemeSpec(
                id = mode.id,
                title = mode.title,
                bgPrimary = 0xFFF2F4F8.toInt(),
                bgElevated = 0xFFFFFFFF.toInt(),
                textPrimary = 0xFF14181F.toInt(),
                textSecondary = 0xFF4A5568.toInt(),
                accent = 0xFF008B99.toInt(),
                dividerColor = 0x2614181F,
                waveBaseText = Color.argb(175, 20, 24, 31),
                scrimBaseRgb = Color.rgb(242, 244, 248),
                typeface = Typeface.SANS_SERIF,
                isLight = true
            )
            PrefsStore.ThemeMode.MATERIAL_YOU -> {
                val accent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    context.getColor(android.R.color.system_accent1_200)
                } else {
                    0xFF5CE1E6.toInt()
                }
                val bgPrimary = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    context.getColor(android.R.color.system_neutral1_900)
                } else {
                    0xFF14181F.toInt()
                }
                val bgElevated = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    context.getColor(android.R.color.system_neutral1_800)
                } else {
                    0xFF1E242E.toInt()
                }
                LauncherThemeSpec(
                    id = mode.id,
                    title = mode.title,
                    bgPrimary = bgPrimary,
                    bgElevated = bgElevated,
                    textPrimary = 0xFFECEFF4.toInt(),
                    textSecondary = 0xFFA3B1C2.toInt(),
                    accent = accent,
                    dividerColor = 0x1AECEFF4,
                    waveBaseText = Color.argb(145, 236, 239, 244),
                    scrimBaseRgb = Color.rgb(Color.red(bgPrimary), Color.green(bgPrimary), Color.blue(bgPrimary)),
                    typeface = Typeface.SANS_SERIF
                )
            }
        }
    }
}
