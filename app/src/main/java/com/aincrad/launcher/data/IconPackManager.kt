package com.aincrad.launcher.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.drawable.Drawable
import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser

data class IconPackInfo(
    val packageName: String,
    val label: String
)

class IconPackManager(context: Context) {

    private val pm: PackageManager = context.applicationContext.packageManager

    @Volatile
    private var cachedPackPkg: String? = null

    @Volatile
    private var cachedPackRes: Resources? = null

    suspend fun getInstalledIconPacks(): List<IconPackInfo> = withContext(Dispatchers.IO) {
        val actions = arrayOf("org.adw.launcher.THEME", "com.anddoes.launcher.THEME")
        val seen = HashMap<String, IconPackInfo>()

        for (action in actions) {
            val resolved = try {
                pm.queryIntentActivities(Intent(action), PackageManager.MATCH_DEFAULT_ONLY)
            } catch (_: Throwable) {
                emptyList()
            }
            for (info in resolved) {
                val pkg = info.activityInfo?.packageName ?: continue
                if (!seen.containsKey(pkg)) {
                    val label = info.loadLabel(pm)?.toString()?.trim().orEmpty().ifEmpty { pkg }
                    seen[pkg] = IconPackInfo(pkg, label)
                }
            }
        }
        seen.values.sortedBy { it.label.lowercase() }
    }

    suspend fun loadAppFilterForInstalled(
        packPackage: String,
        installedComponents: Set<ComponentName>
    ): Map<String, String> = withContext(Dispatchers.IO) {
        if (installedComponents.isEmpty()) return@withContext emptyMap()

        // Normaliza os ComponentNames instalados em chaves "pkg/cls" para lookup O(1)
        val installedNormalized = HashSet<String>(installedComponents.size)
        for (cn in installedComponents) {
            installedNormalized.add("${cn.packageName}/${cn.className}")
        }

        val packRes = try {
            pm.getResourcesForApplication(packPackage)
        } catch (_: Throwable) {
            return@withContext emptyMap()
        }

        val result = HashMap<String, String>(installedComponents.size)

        // 1. Tenta res/xml/appfilter.xml
        val xmlResId = packRes.getIdentifier("appfilter", "xml", packPackage)
        if (xmlResId != 0) {
            try {
                packRes.getXml(xmlResId).use { parser ->
                    parseAppFilter(parser, installedNormalized, result)
                }
                if (result.isNotEmpty()) return@withContext result
            } catch (_: Throwable) {
            }
        }

        // 2. Fallback para assets/appfilter.xml
        try {
            packRes.assets.open("appfilter.xml").use { input ->
                val parser = Xml.newPullParser()
                parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
                parser.setInput(input, "UTF-8")
                parseAppFilter(parser, installedNormalized, result)
            }
        } catch (_: Throwable) {
        }

        result
    }

    fun loadDrawable(packPackage: String, drawableName: String): Drawable? {
        return try {
            val res = if (cachedPackPkg == packPackage) {
                cachedPackRes
            } else {
                null
            } ?: pm.getResourcesForApplication(packPackage).also {
                cachedPackRes = it
                cachedPackPkg = packPackage
            }
            val id = res.getIdentifier(drawableName, "drawable", packPackage)
            if (id != 0) res.getDrawable(id, null) else null
        } catch (_: Resources.NotFoundException) {
            null
        } catch (_: Throwable) {
            null
        }
    }

    private fun parseAppFilter(
        parser: XmlPullParser,
        installedNormalized: Set<String>,
        outMap: MutableMap<String, String>
    ) {
        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            if (eventType == XmlPullParser.START_TAG && parser.name == "item") {
                val componentAttr = parser.getAttributeValue(null, "component")
                val drawableAttr = parser.getAttributeValue(null, "drawable")
                if (!componentAttr.isNullOrBlank() && !drawableAttr.isNullOrBlank()) {
                    val normalized = extractNormalizedComponent(componentAttr)
                    if (normalized != null && installedNormalized.contains(normalized)) {
                        outMap[normalized] = drawableAttr
                    }
                }
            }
            eventType = parser.next()
        }
    }

    private fun extractNormalizedComponent(raw: String): String? {
        // Ex: "ComponentInfo{com.whatsapp/com.whatsapp.Main}"
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        val inner = if (start >= 0 && end > start) raw.substring(start + 1, end) else raw
        val slash = inner.indexOf('/')
        if (slash <= 0 || slash >= inner.length - 1) return null
        val pkg = inner.substring(0, slash)
        val cls = inner.substring(slash + 1)
        val fullCls = if (cls.startsWith(".")) "$pkg$cls" else cls
        return "$pkg/$fullCls"
    }
}
