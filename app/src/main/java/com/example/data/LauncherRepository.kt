package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import com.example.model.AccentTheme
import com.example.model.AppCategory
import com.example.model.AuthType
import com.example.model.BackupValidationResult
import com.example.model.BuiltInWidgetType
import com.example.model.CustomCategory
import com.example.model.CustomIconConfig
import com.example.model.DrawerSortMode
import com.example.model.DrawerThemeMode
import com.example.model.GestureAction
import com.example.model.GestureType
import com.example.model.HomeItem
import com.example.model.HomePage
import com.example.model.IconPack
import com.example.model.IconShape
import com.example.model.InstalledApp
import com.example.model.LauncherSettings
import com.example.model.RelockTimeout
import com.example.model.SecurityConfig
import com.example.model.ThemeMode
import com.example.model.WallpaperCategory
import com.example.model.WallpaperItem
import com.example.model.WidgetPlacement
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

private val launcherDataStoreCache = ConcurrentHashMap<String, DataStore<Preferences>>()

val Context.launcherDataStore: DataStore<Preferences>
    get() {
        val appCtx = applicationContext ?: this
        val file = appCtx.preferencesDataStoreFile("z_launcher_prefs")
        return launcherDataStoreCache.getOrPut(file.canonicalPath) {
            PreferenceDataStoreFactory.create(produceFile = { file })
        }
    }

class LauncherRepository(private val context: Context) {

    private object Keys {
        val SETTINGS_JSON = stringPreferencesKey("settings_json")
        val SECURITY_JSON = stringPreferencesKey("security_json")
        val PAGES_JSON = stringPreferencesKey("pages_json")
        val DOCK_JSON = stringPreferencesKey("dock_json")
        val WIDGETS_JSON = stringPreferencesKey("widgets_json")
        val CUSTOM_ICONS_JSON = stringPreferencesKey("custom_icons_json")
        val FAVORITE_WALLS_JSON = stringPreferencesKey("favorite_walls_json")
        val CUSTOM_WALLS_JSON = stringPreferencesKey("custom_walls_json")
        val LAUNCH_COUNTS_JSON = stringPreferencesKey("launch_counts_json")
        val CUSTOM_ORDER_JSON = stringPreferencesKey("custom_order_json")
    }

    val settingsFlow: Flow<LauncherSettings> = context.launcherDataStore.data.map { prefs ->
        decodeSettings(prefs[Keys.SETTINGS_JSON])
    }

    val securityFlow: Flow<SecurityConfig> = context.launcherDataStore.data.map { prefs ->
        decodeSecurity(prefs[Keys.SECURITY_JSON])
    }

    val pagesFlow: Flow<List<HomePage>> = context.launcherDataStore.data.map { prefs ->
        decodePages(prefs[Keys.PAGES_JSON])
    }

    val dockFlow: Flow<List<HomeItem.AppShortcut>> = context.launcherDataStore.data.map { prefs ->
        decodeShortcuts(prefs[Keys.DOCK_JSON])
    }

    val widgetsFlow: Flow<List<WidgetPlacement>> = context.launcherDataStore.data.map { prefs ->
        decodeWidgets(prefs[Keys.WIDGETS_JSON])
    }

    val customIconsFlow: Flow<Map<String, CustomIconConfig>> = context.launcherDataStore.data.map { prefs ->
        decodeCustomIcons(prefs[Keys.CUSTOM_ICONS_JSON])
    }

    val favoriteWallpapersFlow: Flow<Set<String>> = context.launcherDataStore.data.map { prefs ->
        decodeStringSet(prefs[Keys.FAVORITE_WALLS_JSON])
    }

    val customWallpapersFlow: Flow<List<WallpaperItem>> = context.launcherDataStore.data.map { prefs ->
        decodeCustomWallpapers(prefs[Keys.CUSTOM_WALLS_JSON])
    }

    val launchCountsFlow: Flow<Map<String, Int>> = context.launcherDataStore.data.map { prefs ->
        decodeLaunchCounts(prefs[Keys.LAUNCH_COUNTS_JSON])
    }

    val customDrawerOrderFlow: Flow<List<String>> = context.launcherDataStore.data.map { prefs ->
        decodeStringList(prefs[Keys.CUSTOM_ORDER_JSON])
    }

    suspend fun saveSettings(settings: LauncherSettings) {
        context.launcherDataStore.edit { it[Keys.SETTINGS_JSON] = encodeSettings(settings) }
    }

    suspend fun saveSecurity(config: SecurityConfig) {
        context.launcherDataStore.edit { it[Keys.SECURITY_JSON] = encodeSecurity(config) }
    }

    suspend fun savePages(pages: List<HomePage>) {
        context.launcherDataStore.edit { it[Keys.PAGES_JSON] = encodePages(pages) }
    }

    suspend fun saveDock(dock: List<HomeItem.AppShortcut>) {
        context.launcherDataStore.edit { it[Keys.DOCK_JSON] = encodeShortcuts(dock) }
    }

    suspend fun saveWidgets(widgets: List<WidgetPlacement>) {
        context.launcherDataStore.edit { it[Keys.WIDGETS_JSON] = encodeWidgets(widgets) }
    }

    suspend fun saveCustomIcons(map: Map<String, CustomIconConfig>) {
        context.launcherDataStore.edit { it[Keys.CUSTOM_ICONS_JSON] = encodeCustomIcons(map) }
    }

    suspend fun saveFavoriteWallpapers(ids: Set<String>) {
        context.launcherDataStore.edit { it[Keys.FAVORITE_WALLS_JSON] = JSONArray(ids.toList()).toString() }
    }

    suspend fun saveCustomWallpapers(list: List<WallpaperItem>) {
        context.launcherDataStore.edit { it[Keys.CUSTOM_WALLS_JSON] = encodeCustomWallpapers(list) }
    }

    suspend fun incrementLaunchCount(packageName: String) {
        context.launcherDataStore.edit { prefs ->
            val current = decodeLaunchCounts(prefs[Keys.LAUNCH_COUNTS_JSON]).toMutableMap()
            current[packageName] = (current[packageName] ?: 0) + 1
            prefs[Keys.LAUNCH_COUNTS_JSON] = JSONObject(current as Map<*, *>).toString()
        }
    }

    suspend fun saveCustomDrawerOrder(order: List<String>) {
        context.launcherDataStore.edit { it[Keys.CUSTOM_ORDER_JSON] = JSONArray(order).toString() }
    }

    suspend fun resetAllSettings() {
        context.launcherDataStore.edit { prefs ->
            prefs.remove(Keys.SETTINGS_JSON)
            prefs.remove(Keys.PAGES_JSON)
            prefs.remove(Keys.DOCK_JSON)
            prefs.remove(Keys.WIDGETS_JSON)
            prefs.remove(Keys.CUSTOM_ICONS_JSON)
            prefs.remove(Keys.CUSTOM_ORDER_JSON)
        }
    }

    suspend fun exportBackupJson(): String {
        val prefs = context.launcherDataStore.data.first()
        val root = JSONObject()
        root.put("version", 1)
        root.put("exportedAt", System.currentTimeMillis())
        root.put("settings", prefs[Keys.SETTINGS_JSON] ?: "")
        root.put("pages", prefs[Keys.PAGES_JSON] ?: "")
        root.put("dock", prefs[Keys.DOCK_JSON] ?: "")
        root.put("widgets", prefs[Keys.WIDGETS_JSON] ?: "")
        root.put("customIcons", prefs[Keys.CUSTOM_ICONS_JSON] ?: "")
        root.put("favoriteWalls", prefs[Keys.FAVORITE_WALLS_JSON] ?: "")
        root.put("customOrder", prefs[Keys.CUSTOM_ORDER_JSON] ?: "")
        // Include hidden & locked package lists (without secret credential hashes)
        val sec = decodeSecurity(prefs[Keys.SECURITY_JSON])
        root.put("hiddenPackages", JSONArray(sec.hiddenPackages.toList()))
        root.put("lockedPackages", JSONArray(sec.lockedPackages.toList()))
        return root.toString(2)
    }

    fun validateBackupJson(jsonText: String): BackupValidationResult {
        if (jsonText.isBlank()) {
            return BackupValidationResult(isValid = false, errorMessage = "Backup content is empty.")
        }
        return try {
            val root = JSONObject(jsonText)
            if (!root.has("version")) {
                return BackupValidationResult(
                    isValid = false,
                    errorMessage = "Missing backup schema version."
                )
            }
            val version = root.optInt("version", -1)
            if (version < 1 || version > 5) {
                return BackupValidationResult(
                    isValid = false,
                    schemaVersion = version,
                    errorMessage = "Unsupported backup schema version ($version)."
                )
            }
            val hasCoreSection = root.has("settings") || root.has("pages") || root.has("widgets") || root.has("dock")
            if (!hasCoreSection) {
                return BackupValidationResult(
                    isValid = false,
                    schemaVersion = version,
                    errorMessage = "Backup file contains no launcher layout or settings data."
                )
            }
            val warnings = mutableListOf<String>()
            val settingsRaw = root.optString("settings", "")
            val parsedSettings = if (settingsRaw.isNotBlank()) decodeSettings(settingsRaw) else LauncherSettings()
            if (settingsRaw.isBlank()) warnings.add("No theme or grid preferences found; defaults will remain.")

            val pagesRaw = root.optString("pages", "")
            val parsedPages = decodePages(pagesRaw)
            val dockRaw = root.optString("dock", "")
            val parsedDock = decodeShortcuts(dockRaw)
            val widgetsRaw = root.optString("widgets", "")
            val parsedWidgets = decodeWidgets(widgetsRaw)
            val iconsRaw = root.optString("customIcons", "")
            val parsedIcons = decodeCustomIcons(iconsRaw)

            val hiddenCount = root.optJSONArray("hiddenPackages")?.length() ?: 0
            val lockedCount = root.optJSONArray("lockedPackages")?.length() ?: 0
            if (hiddenCount > 0 || lockedCount > 0) {
                warnings.add("PIN/password secrets are never exported; existing vault credentials stay intact.")
            }

            BackupValidationResult(
                isValid = true,
                schemaVersion = version,
                exportedAtMillis = root.optLong("exportedAt", 0L),
                pageCount = parsedPages.size,
                dockCount = parsedDock.size,
                widgetCount = parsedWidgets.size,
                customIconCount = parsedIcons.size,
                customCategoryCount = parsedSettings.customCategories.size,
                hiddenAppsCount = hiddenCount,
                lockedAppsCount = lockedCount,
                themeModeLabel = parsedSettings.themeMode.label,
                warnings = warnings
            )
        } catch (t: Throwable) {
            BackupValidationResult(
                isValid = false,
                errorMessage = "Invalid JSON backup format: ${t.localizedMessage ?: "parse error"}"
            )
        }
    }

    suspend fun importBackupJson(jsonText: String): Boolean {
        val validation = validateBackupJson(jsonText)
        if (!validation.isValid) return false
        return try {
            val root = JSONObject(jsonText)
            context.launcherDataStore.edit { prefs ->
                root.optString("settings").takeIf { it.isNotBlank() }?.let { rawSettings ->
                    prefs[Keys.SETTINGS_JSON] = encodeSettings(decodeSettings(rawSettings))
                }
                root.optString("pages").takeIf { it.isNotBlank() }?.let { rawPages ->
                    prefs[Keys.PAGES_JSON] = encodePages(decodePages(rawPages))
                }
                root.optString("dock").takeIf { it.isNotBlank() }?.let { rawDock ->
                    prefs[Keys.DOCK_JSON] = encodeShortcuts(decodeShortcuts(rawDock))
                }
                root.optString("widgets").takeIf { it.isNotBlank() }?.let { rawWidgets ->
                    prefs[Keys.WIDGETS_JSON] = encodeWidgets(decodeWidgets(rawWidgets))
                }
                root.optString("customIcons").takeIf { it.isNotBlank() }?.let { rawIcons ->
                    prefs[Keys.CUSTOM_ICONS_JSON] = encodeCustomIcons(decodeCustomIcons(rawIcons))
                }
                root.optString("favoriteWalls").takeIf { it.isNotBlank() }?.let { rawWalls ->
                    prefs[Keys.FAVORITE_WALLS_JSON] = JSONArray(decodeStringList(rawWalls)).toString()
                }
                root.optString("customOrder").takeIf { it.isNotBlank() }?.let { rawOrder ->
                    prefs[Keys.CUSTOM_ORDER_JSON] = JSONArray(decodeStringList(rawOrder)).toString()
                }

                val hiddenArr = root.optJSONArray("hiddenPackages")
                val lockedArr = root.optJSONArray("lockedPackages")
                if (hiddenArr != null || lockedArr != null) {
                    val curSec = decodeSecurity(prefs[Keys.SECURITY_JSON])
                    val hidden = mutableSetOf<String>()
                    if (hiddenArr != null) {
                        for (i in 0 until hiddenArr.length()) {
                            hiddenArr.optString(i).takeIf { it.isNotBlank() }?.let { hidden.add(it) }
                        }
                    } else hidden.addAll(curSec.hiddenPackages)
                    val locked = mutableSetOf<String>()
                    if (lockedArr != null) {
                        for (i in 0 until lockedArr.length()) {
                            lockedArr.optString(i).takeIf { it.isNotBlank() }?.let { locked.add(it) }
                        }
                    } else locked.addAll(curSec.lockedPackages)
                    prefs[Keys.SECURITY_JSON] = encodeSecurity(
                        curSec.copy(hiddenPackages = hidden, lockedPackages = locked)
                    )
                }
            }
            true
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun loadInstalledApps(): List<InstalledApp> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }

        val apps = mutableListOf<InstalledApp>()
        val seen = HashSet<String>()
        for (ri in resolved) {
            val ai = ri.activityInfo ?: continue
            val pkg = ai.packageName
            if (pkg == context.packageName) continue
            val key = "$pkg/${ai.name}"
            if (!seen.add(key)) continue
            val label = ri.loadLabel(pm)?.toString()?.trim().orEmpty().ifEmpty { pkg }
            val appInfo = ai.applicationInfo
            val installTime = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0L)).firstInstallTime
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, 0).firstInstallTime
                }
            } catch (_: Throwable) {
                0L
            }
            val isSys = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            apps.add(
                InstalledApp(
                    packageName = pkg,
                    activityName = ai.name,
                    label = label,
                    category = categorizeApp(appInfo, pkg, label, isSys),
                    firstInstallTime = installTime,
                    isSystemApp = isSys
                )
            )
        }
        apps.sortedBy { it.label.lowercase() }
    }

    fun categorizeApp(
        info: ApplicationInfo?,
        pkg: String,
        label: String = "",
        isSystem: Boolean = false
    ): AppCategory {
        if (info != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            when (info.category) {
                ApplicationInfo.CATEGORY_GAME -> return AppCategory.GAMES
                ApplicationInfo.CATEGORY_AUDIO,
                ApplicationInfo.CATEGORY_VIDEO -> return AppCategory.ENTERTAINMENT
                ApplicationInfo.CATEGORY_IMAGE -> return AppCategory.MEDIA
                ApplicationInfo.CATEGORY_SOCIAL -> return AppCategory.SOCIAL
                ApplicationInfo.CATEGORY_PRODUCTIVITY -> return AppCategory.PRODUCTIVITY
            }
        }
        val lower = "${pkg.lowercase()} ${label.lowercase()}"
        return when {
            listOf("game", "play.games", "chess", "puzzle", "pubg", "roblox", "minecraft", "arcade").any { lower.contains(it) } -> AppCategory.GAMES
            listOf("duolingo", "khan", "udemy", "coursera", "quizlet", "anki", "study", "school", "learn", "edu", "classroom", "dictionary", "math", "wikipedia").any { lower.contains(it) } -> AppCategory.EDUCATION
            listOf("netflix", "youtube", "spotify", "twitch", "hulu", "disney", "primevideo", "tiktok", "plex", "podcast", "cinema", "tv", "music", "vlc").any { lower.contains(it) } -> AppCategory.ENTERTAINMENT
            listOf("instagram", "facebook", "twitter", "reddit", "discord", "snapchat", "threads", "social", "pinterest", "linkedin").any { lower.contains(it) } -> AppCategory.SOCIAL
            listOf("dialer", "phone", "messaging", "mms", "sms", "whatsapp", "telegram", "mail", "gmail", "contacts", "signal").any { lower.contains(it) } -> AppCategory.COMMUNICATION
            listOf("camera", "gallery", "photos").any { lower.contains(it) } -> AppCategory.MEDIA
            listOf("docs", "sheets", "notes", "calendar", "drive", "keep", "office", "notion", "todo", "slack", "zoom").any { lower.contains(it) } -> AppCategory.PRODUCTIVITY
            isSystem && listOf("settings", "vending", "android.providers", "systemui").any { lower.contains(it) } -> AppCategory.SYSTEM
            else -> AppCategory.TOOLS
        }
    }

    // --- JSON Serialization Helpers ---

    private fun encodeSettings(s: LauncherSettings): String {
        val o = JSONObject()
        o.put("onboardingCompleted", s.onboardingCompleted)
        o.put("themeMode", s.themeMode.name)
        o.put("accentTheme", s.accentTheme.name)
        o.put("customAccentHex", s.customAccentHex)
        o.put("customBackgroundHex", s.customBackgroundHex)
        o.put("customSurfaceHex", s.customSurfaceHex)
        o.put("themeUseWallpaperColors", s.themeUseWallpaperColors)
        o.put("gridColumns", s.gridColumns)
        o.put("gridRows", s.gridRows)
        o.put("iconSizeDp", s.iconSizeDp)
        o.put("textSizeSp", s.textSizeSp)
        o.put("hideAllLabels", s.hideAllLabels)
        o.put("showDock", s.showDock)
        o.put("dockMaxCount", s.dockMaxCount)
        o.put("showClockHeader", s.showClockHeader)
        o.put("use24HourClock", s.use24HourClock)
        o.put("showSearchBar", s.showSearchBar)
        o.put("showWeatherHeader", s.showWeatherHeader)
        o.put("weatherCity", s.weatherCity)
        o.put("iconShape", s.iconShape.name)
        o.put("iconPack", s.iconPack.name)
        if (s.externalIconPackPackage != null) {
            o.put("externalIconPackPackage", s.externalIconPackPackage)
        }
        o.put("drawerColumns", s.drawerColumns)
        o.put("drawerSortMode", s.drawerSortMode.name)
        o.put("drawerThemeMode", s.drawerThemeMode.name)
        o.put("showNotificationsBadges", s.showNotificationsBadges)
        o.put("contactSearchEnabled", s.contactSearchEnabled)
        o.put("batterySaverMode", s.batterySaverMode)
        o.put("accidentalGestureGuard", s.accidentalGestureGuard)
        o.put("activeWallpaperId", s.activeWallpaperId)
        o.put("useSystemLiveWallpaper", s.useSystemLiveWallpaper)
        o.put("wallpaperDimAlpha", s.wallpaperDimAlpha.toDouble())
        val catArr = JSONArray()
        for (c in s.customCategories) {
            catArr.put(JSONObject().apply { put("id", c.id); put("name", c.name) })
        }
        o.put("customCategories", catArr)
        val ovObj = JSONObject()
        s.appCategoryOverrides.forEach { (pkg, catId) -> ovObj.put(pkg, catId) }
        o.put("appCategoryOverrides", ovObj)
        val g = JSONObject()
        s.gestureMappings.forEach { (k, v) -> g.put(k.name, v.name) }
        o.put("gestures", g)
        return o.toString()
    }

    private fun decodeSettings(raw: String?): LauncherSettings {
        if (raw.isNullOrBlank()) return LauncherSettings()
        return try {
            val o = JSONObject(raw)
            val def = LauncherSettings()
            val gObj = o.optJSONObject("gestures")
            val gestures = def.gestureMappings.toMutableMap()
            if (gObj != null) {
                for (gt in GestureType.entries) {
                    val actName = gObj.optString(gt.name)
                    if (actName.isNotBlank()) {
                        runCatching { GestureAction.valueOf(actName) }.getOrNull()?.let { gestures[gt] = it }
                    }
                }
            }
            val cats = mutableListOf<CustomCategory>()
            val catArr = o.optJSONArray("customCategories")
            if (catArr != null) {
                for (i in 0 until catArr.length()) {
                    val co = catArr.optJSONObject(i) ?: continue
                    val id = co.optString("id")
                    val name = co.optString("name")
                    if (id.isNotBlank() && name.isNotBlank()) cats.add(CustomCategory(id, name))
                }
            }
            val overrides = mutableMapOf<String, String>()
            val ovObj = o.optJSONObject("appCategoryOverrides")
            if (ovObj != null) {
                val keys = ovObj.keys()
                while (keys.hasNext()) {
                    val pkg = keys.next()
                    val cat = ovObj.optString(pkg)
                    if (pkg.isNotBlank() && cat.isNotBlank()) overrides[pkg] = cat
                }
            }
            LauncherSettings(
                onboardingCompleted = o.optBoolean("onboardingCompleted", def.onboardingCompleted),
                themeMode = runCatching { ThemeMode.valueOf(o.optString("themeMode")) }.getOrDefault(def.themeMode),
                accentTheme = runCatching { AccentTheme.valueOf(o.optString("accentTheme")) }.getOrDefault(def.accentTheme),
                customAccentHex = o.optLong("customAccentHex", def.customAccentHex),
                customBackgroundHex = o.optLong("customBackgroundHex", def.customBackgroundHex),
                customSurfaceHex = o.optLong("customSurfaceHex", def.customSurfaceHex),
                themeUseWallpaperColors = o.optBoolean("themeUseWallpaperColors", def.themeUseWallpaperColors),
                gridColumns = o.optInt("gridColumns", def.gridColumns).coerceIn(3, 6),
                gridRows = o.optInt("gridRows", def.gridRows).coerceIn(4, 7),
                iconSizeDp = o.optInt("iconSizeDp", def.iconSizeDp).coerceIn(40, 72),
                textSizeSp = o.optInt("textSizeSp", def.textSizeSp).coerceIn(9, 16),
                hideAllLabels = o.optBoolean("hideAllLabels", def.hideAllLabels),
                showDock = o.optBoolean("showDock", def.showDock),
                dockMaxCount = o.optInt("dockMaxCount", def.dockMaxCount).coerceIn(3, 6),
                showClockHeader = o.optBoolean("showClockHeader", def.showClockHeader),
                use24HourClock = o.optBoolean("use24HourClock", def.use24HourClock),
                showSearchBar = o.optBoolean("showSearchBar", def.showSearchBar),
                showWeatherHeader = o.optBoolean("showWeatherHeader", def.showWeatherHeader),
                weatherCity = o.optString("weatherCity", def.weatherCity),
                iconShape = runCatching { IconShape.valueOf(o.optString("iconShape")) }.getOrDefault(def.iconShape),
                iconPack = runCatching { IconPack.valueOf(o.optString("iconPack")) }.getOrDefault(def.iconPack),
                externalIconPackPackage = o.optString("externalIconPackPackage", "").takeIf { it.isNotBlank() },
                drawerColumns = o.optInt("drawerColumns", def.drawerColumns).coerceIn(3, 6),
                drawerSortMode = runCatching { DrawerSortMode.valueOf(o.optString("drawerSortMode")) }.getOrDefault(def.drawerSortMode),
                drawerThemeMode = runCatching { DrawerThemeMode.valueOf(o.optString("drawerThemeMode")) }.getOrDefault(def.drawerThemeMode),
                showNotificationsBadges = o.optBoolean("showNotificationsBadges", def.showNotificationsBadges),
                contactSearchEnabled = o.optBoolean("contactSearchEnabled", def.contactSearchEnabled),
                batterySaverMode = o.optBoolean("batterySaverMode", def.batterySaverMode),
                accidentalGestureGuard = o.optBoolean("accidentalGestureGuard", def.accidentalGestureGuard),
                activeWallpaperId = o.optString("activeWallpaperId", def.activeWallpaperId),
                useSystemLiveWallpaper = o.optBoolean("useSystemLiveWallpaper", def.useSystemLiveWallpaper),
                wallpaperDimAlpha = o.optDouble("wallpaperDimAlpha", def.wallpaperDimAlpha.toDouble()).toFloat().coerceIn(0f, 0.7f),
                customCategories = cats,
                appCategoryOverrides = overrides,
                gestureMappings = gestures
            )
        } catch (_: Throwable) {
            LauncherSettings()
        }
    }

    private fun encodeSecurity(c: SecurityConfig): String {
        val o = JSONObject()
        o.put("authType", c.authType.name)
        o.put("credentialHash", c.credentialHash)
        o.put("credentialSalt", c.credentialSalt)
        o.put("hiddenPinCipher", c.hiddenPinCipher)
        o.put("hiddenPinIv", c.hiddenPinIv)
        o.put("recoveryQuestion", c.recoveryQuestion)
        o.put("recoveryAnswerHash", c.recoveryAnswerHash)
        o.put("recoveryAnswerSalt", c.recoveryAnswerSalt)
        o.put("backupCodeHash", c.backupCodeHash)
        o.put("backupCodeSalt", c.backupCodeSalt)
        o.put("biometricEnabled", c.biometricEnabled)
        o.put("relockTimeout", c.relockTimeout.name)
        o.put("systemMonitorEnabled", c.systemMonitorEnabled)
        o.put("lockedPackages", JSONArray(c.lockedPackages.toList()))
        o.put("hiddenPackages", JSONArray(c.hiddenPackages.toList()))
        return o.toString()
    }

    private fun decodeSecurity(raw: String?): SecurityConfig {
        if (raw.isNullOrBlank()) return SecurityConfig()
        return try {
            val o = JSONObject(raw)
            SecurityConfig(
                authType = runCatching { AuthType.valueOf(o.optString("authType")) }.getOrDefault(AuthType.NONE),
                credentialHash = o.optString("credentialHash", ""),
                credentialSalt = o.optString("credentialSalt", ""),
                hiddenPinCipher = o.optString("hiddenPinCipher", ""),
                hiddenPinIv = o.optString("hiddenPinIv", ""),
                recoveryQuestion = o.optString("recoveryQuestion", ""),
                recoveryAnswerHash = o.optString("recoveryAnswerHash", ""),
                recoveryAnswerSalt = o.optString("recoveryAnswerSalt", ""),
                backupCodeHash = o.optString("backupCodeHash", ""),
                backupCodeSalt = o.optString("backupCodeSalt", ""),
                biometricEnabled = o.optBoolean("biometricEnabled", false),
                relockTimeout = runCatching { RelockTimeout.valueOf(o.optString("relockTimeout")) }.getOrDefault(RelockTimeout.SECONDS_30),
                systemMonitorEnabled = o.optBoolean("systemMonitorEnabled", false),
                lockedPackages = jsonArrayToSet(o.optJSONArray("lockedPackages")),
                hiddenPackages = jsonArrayToSet(o.optJSONArray("hiddenPackages"))
            )
        } catch (_: Throwable) {
            SecurityConfig()
        }
    }

    private fun encodePages(pages: List<HomePage>): String {
        val arr = JSONArray()
        for (p in pages) {
            val po = JSONObject()
            po.put("id", p.id)
            val itemsArr = JSONArray()
            for (item in p.items) {
                val io = JSONObject()
                when (item) {
                    is HomeItem.AppShortcut -> {
                        io.put("kind", "app")
                        io.put("id", item.id)
                        io.put("pkg", item.packageName)
                        io.put("act", item.activityName)
                    }
                    is HomeItem.FolderItem -> {
                        io.put("kind", "folder")
                        io.put("id", item.id)
                        io.put("name", item.name)
                        val fa = JSONArray()
                        for (sub in item.apps) {
                            fa.put(
                                JSONObject().apply {
                                    put("id", sub.id)
                                    put("pkg", sub.packageName)
                                    put("act", sub.activityName)
                                }
                            )
                        }
                        io.put("apps", fa)
                    }
                }
                itemsArr.put(io)
            }
            po.put("items", itemsArr)
            arr.put(po)
        }
        return arr.toString()
    }

    private fun decodePages(raw: String?): List<HomePage> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val pages = mutableListOf<HomePage>()
            for (i in 0 until arr.length()) {
                val po = arr.getJSONObject(i)
                val itemsArr = po.optJSONArray("items") ?: JSONArray()
                val items = mutableListOf<HomeItem>()
                for (j in 0 until itemsArr.length()) {
                    val io = itemsArr.getJSONObject(j)
                    when (io.optString("kind")) {
                        "app" -> items.add(
                            HomeItem.AppShortcut(
                                id = io.getString("id"),
                                packageName = io.getString("pkg"),
                                activityName = io.optString("act", "")
                            )
                        )
                        "folder" -> {
                            val fa = io.optJSONArray("apps") ?: JSONArray()
                            val subs = mutableListOf<HomeItem.AppShortcut>()
                            for (k in 0 until fa.length()) {
                                val fo = fa.getJSONObject(k)
                                subs.add(
                                    HomeItem.AppShortcut(
                                        id = fo.getString("id"),
                                        packageName = fo.getString("pkg"),
                                        activityName = fo.optString("act", "")
                                    )
                                )
                            }
                            items.add(
                                HomeItem.FolderItem(
                                    id = io.getString("id"),
                                    name = io.optString("name", "Folder"),
                                    apps = subs
                                )
                            )
                        }
                    }
                }
                pages.add(HomePage(id = po.getString("id"), items = items))
            }
            pages
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun encodeShortcuts(list: List<HomeItem.AppShortcut>): String {
        val arr = JSONArray()
        for (s in list) {
            arr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("pkg", s.packageName)
                    put("act", s.activityName)
                }
            )
        }
        return arr.toString()
    }

    private fun decodeShortcuts(raw: String?): List<HomeItem.AppShortcut> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                HomeItem.AppShortcut(
                    id = o.getString("id"),
                    packageName = o.getString("pkg"),
                    activityName = o.optString("act", "")
                )
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun encodeWidgets(list: List<WidgetPlacement>): String {
        val arr = JSONArray()
        for (w in list) {
            arr.put(
                JSONObject().apply {
                    put("id", w.id)
                    put("pageIndex", w.pageIndex)
                    put("type", w.type.name)
                    put("colSpan", w.colSpan)
                    put("rowSpan", w.rowSpan)
                    put("appWidgetId", w.appWidgetId)
                    put("customNote", w.customNote)
                }
            )
        }
        return arr.toString()
    }

    private fun decodeWidgets(raw: String?): List<WidgetPlacement> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<WidgetPlacement>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val type = runCatching { BuiltInWidgetType.valueOf(o.getString("type")) }.getOrNull() ?: continue
                list.add(
                    WidgetPlacement(
                        id = o.getString("id"),
                        pageIndex = o.optInt("pageIndex", 0),
                        type = type,
                        colSpan = o.optInt("colSpan", type.defaultCols),
                        rowSpan = o.optInt("rowSpan", type.defaultRows),
                        appWidgetId = o.optInt("appWidgetId", -1),
                        customNote = o.optString("customNote", "Tap to jot a quick note...")
                    )
                )
            }
            list
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun encodeCustomIcons(map: Map<String, CustomIconConfig>): String {
        val arr = JSONArray()
        for (c in map.values) {
            arr.put(
                JSONObject().apply {
                    put("pkg", c.packageName)
                    if (c.customLabel != null) put("label", c.customLabel)
                    put("hideLabel", c.hideLabel)
                    if (c.emoji != null) put("emoji", c.emoji)
                    put("emojiBg", c.emojiBgHex)
                    if (c.customImagePath != null) put("img", c.customImagePath)
                }
            )
        }
        return arr.toString()
    }

    private fun decodeCustomIcons(raw: String?): Map<String, CustomIconConfig> {
        if (raw.isNullOrBlank()) return emptyMap()
        return try {
            val arr = JSONArray(raw)
            val map = HashMap<String, CustomIconConfig>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val pkg = o.getString("pkg")
                map[pkg] = CustomIconConfig(
                    packageName = pkg,
                    customLabel = o.optString("label").takeIf { it.isNotEmpty() },
                    hideLabel = o.optBoolean("hideLabel", false),
                    emoji = o.optString("emoji").takeIf { it.isNotEmpty() },
                    emojiBgHex = o.optLong("emojiBg", 0xFF1A253DL),
                    customImagePath = o.optString("img").takeIf { it.isNotEmpty() }
                )
            }
            map
        } catch (_: Throwable) {
            emptyMap()
        }
    }

    private fun encodeCustomWallpapers(list: List<WallpaperItem>): String {
        val arr = JSONArray()
        for (w in list) {
            arr.put(
                JSONObject().apply {
                    put("id", w.id)
                    put("title", w.title)
                    put("uri", w.customUri ?: "")
                    put("is4K", w.is4K)
                }
            )
        }
        return arr.toString()
    }

    private fun decodeCustomWallpapers(raw: String?): List<WallpaperItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                WallpaperItem(
                    id = o.getString("id"),
                    title = o.optString("title", "Custom"),
                    category = WallpaperCategory.CUSTOM,
                    customUri = o.optString("uri").takeIf { it.isNotBlank() },
                    is4K = o.optBoolean("is4K", false)
                )
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun decodeLaunchCounts(raw: String?): Map<String, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        return try {
            val o = JSONObject(raw)
            val map = HashMap<String, Int>()
            val keys = o.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = o.optInt(k, 0)
            }
            map
        } catch (_: Throwable) {
            emptyMap()
        }
    }

    private fun decodeStringSet(raw: String?): Set<String> = decodeStringList(raw).toSet()

    private fun decodeStringList(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i -> arr.getString(i) }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun jsonArrayToSet(arr: JSONArray?): Set<String> {
        if (arr == null) return emptySet()
        val set = HashSet<String>()
        for (i in 0 until arr.length()) {
            set.add(arr.getString(i))
        }
        return set
    }
}
