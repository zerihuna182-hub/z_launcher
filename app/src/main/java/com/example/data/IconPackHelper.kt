package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.Xml
import com.example.model.ExternalIconPackInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap

object IconPackHelper {

    private val ICON_PACK_ACTIONS = listOf(
        "org.adw.launcher.THEMES",
        "com.novalauncher.THEME",
        "com.anddoes.launcher.THEME",
        "com.teslacoilsw.launcher.THEME"
    )

    // packPkg -> (componentOrPackage -> drawableName)
    private val packMappingsCache = ConcurrentHashMap<String, Map<String, String>>()

    fun clearCache() {
        packMappingsCache.clear()
    }

    suspend fun discoverInstalledIconPacks(context: Context): List<ExternalIconPackInfo> =
        withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val found = linkedMapOf<String, ExternalIconPackInfo>()
            for (action in ICON_PACK_ACTIONS) {
                val intent = Intent(action)
                val resolved = try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
                    } else {
                        @Suppress("DEPRECATION")
                        pm.queryIntentActivities(intent, 0)
                    }
                } catch (_: Throwable) {
                    emptyList()
                }
                for (ri in resolved) {
                    val pkg = ri.activityInfo?.packageName ?: continue
                    if (pkg == context.packageName || found.containsKey(pkg)) continue
                    val label = ri.loadLabel(pm)?.toString()?.trim().orEmpty().ifEmpty { pkg }
                    found[pkg] = ExternalIconPackInfo(packageName = pkg, label = label)
                }
            }
            found.values.sortedBy { it.label.lowercase() }
        }

    fun loadThemedDrawable(
        context: Context,
        packPackageName: String,
        targetPackage: String,
        targetActivity: String = ""
    ): Drawable? {
        return try {
            val pm = context.packageManager
            val packRes = pm.getResourcesForApplication(packPackageName)
            val mapping = packMappingsCache.getOrPut(packPackageName) {
                loadPackMappings(packRes, packPackageName)
            }
            val normalizedFull = "ComponentInfo{$targetPackage/$targetActivity}".lowercase()
            val normalizedPkg = targetPackage.lowercase()
            val drawableName = mapping[normalizedFull]
                ?: mapping.entries.firstOrNull { it.key.startsWith("componentinfo{$normalizedPkg/") }?.value
                ?: mapping[normalizedPkg]
                ?: return null

            @Suppress("DiscouragedApi")
            val resId = packRes.getIdentifier(drawableName, "drawable", packPackageName)
            if (resId == 0) return null
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                packRes.getDrawable(resId, null)
            } else {
                @Suppress("DEPRECATION")
                packRes.getDrawable(resId)
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun loadPackMappings(packRes: Resources, packPackageName: String): Map<String, String> {
        // 1. Try res/xml/appfilter.xml
        @Suppress("DiscouragedApi")
        val xmlResId = packRes.getIdentifier("appfilter", "xml", packPackageName)
        if (xmlResId != 0) {
            try {
                val parser = packRes.getXml(xmlResId)
                return parseAppFilterXmlPull(parser)
            } catch (_: Throwable) {
            }
        }
        // 2. Fallback: assets/appfilter.xml
        return try {
            packRes.assets.open("appfilter.xml").use { stream ->
                parseAppFilterXmlStream(stream)
            }
        } catch (_: Throwable) {
            emptyMap()
        }
    }

    fun parseAppFilterXmlStream(input: InputStream): Map<String, String> {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(input, "UTF-8")
        return parseAppFilterXmlPull(parser)
    }

    private fun parseAppFilterXmlPull(parser: XmlPullParser): Map<String, String> {
        val result = HashMap<String, String>(256)
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name == "item") {
                val component = parser.getAttributeValue(null, "component")?.trim()
                val drawable = parser.getAttributeValue(null, "drawable")?.trim()
                if (!component.isNullOrBlank() && !drawable.isNullOrBlank()) {
                    result[component.lowercase()] = drawable
                    // Also index bare package name as fallback
                    if (component.startsWith("ComponentInfo{", ignoreCase = true)) {
                        val inner = component.substringAfter('{').substringBefore('}')
                        val pkg = inner.substringBefore('/')
                        if (pkg.isNotBlank() && !result.containsKey(pkg.lowercase())) {
                            result[pkg.lowercase()] = drawable
                        }
                    }
                }
            }
            event = parser.next()
        }
        return result
    }
}
