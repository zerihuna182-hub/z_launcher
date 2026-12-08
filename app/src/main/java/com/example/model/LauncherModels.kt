package com.example.model

import androidx.compose.runtime.Immutable

enum class ThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    AMOLED("AMOLED Black"),
    SYSTEM("System"),
    CUSTOM("Custom Studio")
}

enum class AccentTheme(val label: String) {
    CYAN("Obsidian Cyan"),
    EMERALD("Volt Emerald"),
    AMBER("Sunset Amber"),
    VIOLET("Royal Violet"),
    CRIMSON("Stealth Crimson"),
    DYNAMIC("Material You")
}

enum class IconShape(val label: String) {
    CIRCLE("Circle"),
    ROUNDED_SQUARE("Rounded Square"),
    SQUIRCLE("Squircle"),
    SQUARE("Square"),
    TEARDROP("Teardrop")
}

enum class IconPack(val label: String) {
    SYSTEM("System Default"),
    NEON_CYBER("Neon Cyber"),
    MONOCHROME("Monochrome"),
    GLASS_DARK("Frosted Glass"),
    RETRO_GRID("Retro Matrix")
}

enum class DrawerSortMode(val label: String) {
    ALPHABETICAL("A–Z"),
    RECENTLY_INSTALLED("Recent"),
    FREQUENTLY_USED("Frequent"),
    CATEGORIES("Categories"),
    CUSTOM("Custom")
}

enum class DrawerThemeMode(val label: String) {
    MATCH_THEME("Match Theme"),
    DARK("Dark"),
    AMOLED("AMOLED Black"),
    LIGHT("Light"),
    TRANSPARENT("Translucent")
}

enum class GestureType(val label: String, val description: String) {
    SWIPE_DOWN("Swipe Down", "Slide down on empty home screen"),
    SWIPE_UP("Swipe Up", "Slide up on home screen"),
    DOUBLE_TAP("Double Tap", "Double tap empty workspace"),
    TWO_FINGER_SWIPE("Two-Finger Swipe", "Swipe with two fingers"),
    THREE_FINGER_SWIPE("Three-Finger Gesture", "Swipe or touch with three fingers"),
    SECRET_PINCH("Secret Pinch / Edge Gesture", "Pinch-in or secret gesture for Hidden Vault")
}

enum class GestureAction(val label: String) {
    NONE("Do Nothing"),
    NOTIFICATIONS("Open Notifications"),
    APP_DRAWER("Open App Drawer"),
    SEARCH("Open Universal Search"),
    QUICK_SETTINGS("Open Quick Controls"),
    LOCK_SCREEN("Lock Screen"),
    SETTINGS("Open Launcher Settings"),
    HIDDEN_APPS("Open Hidden Apps (Auth)"),
    FLASHLIGHT("Toggle Flashlight")
}

enum class AuthType(val label: String) {
    NONE("Not Set"),
    PIN("PIN"),
    PASSWORD("Password")
}

enum class RelockTimeout(val label: String, val millis: Long) {
    IMMEDIATE("Immediately", 0L),
    SECONDS_15("15 Seconds", 15_000L),
    SECONDS_30("30 Seconds", 30_000L),
    MINUTES_1("1 Minute", 60_000L),
    MINUTES_5("5 Minutes", 300_000L),
    SCREEN_OFF("Until Screen Off", Long.MAX_VALUE)
}

enum class AppCategory(val label: String) {
    SOCIAL("Social"),
    GAMES("Games"),
    EDUCATION("Education"),
    TOOLS("Tools"),
    ENTERTAINMENT("Entertainment"),
    COMMUNICATION("Communication"),
    MEDIA("Media & Audio"),
    PRODUCTIVITY("Productivity"),
    SYSTEM("System")
}

@Immutable
data class CustomCategory(
    val id: String,
    val name: String
)

@Immutable
data class ExternalIconPackInfo(
    val packageName: String,
    val label: String
)

@Immutable
data class BackupValidationResult(
    val isValid: Boolean,
    val schemaVersion: Int = 0,
    val exportedAtMillis: Long = 0L,
    val pageCount: Int = 0,
    val dockCount: Int = 0,
    val widgetCount: Int = 0,
    val customIconCount: Int = 0,
    val customCategoryCount: Int = 0,
    val hiddenAppsCount: Int = 0,
    val lockedAppsCount: Int = 0,
    val themeModeLabel: String = "",
    val warnings: List<String> = emptyList(),
    val errorMessage: String? = null
)

enum class BuiltInWidgetType(val label: String, val defaultCols: Int, val defaultRows: Int) {
    CLOCK("Clock & Date", 4, 2),
    WEATHER("Weather", 4, 1),
    CALENDAR("Calendar", 4, 2),
    BATTERY("Battery Health", 2, 1),
    MUSIC("Music Controls", 4, 1),
    SEARCH("Quick Search", 4, 1),
    NOTES("Quick Notes", 4, 2),
    SYSTEM_INFO("RAM & Storage", 4, 2),
    ANDROID_APP_WIDGET("System / 3rd-Party Widget", 4, 2)
}

enum class WallpaperCategory(val label: String) {
    NATURE("Nature"),
    CARS("Cars & Supercars"),
    TECHNOLOGY("Technology"),
    ABSTRACT("Abstract"),
    AMOLED("AMOLED Dark"),
    MINIMALIST("Minimalist"),
    GRADIENT("Gradient"),
    CUSTOM("My Imports")
}

enum class WallpaperTarget(val label: String) {
    HOME("Home Screen"),
    LOCK("Lock Screen"),
    BOTH("Home & Lock")
}

@Immutable
data class InstalledApp(
    val packageName: String,
    val activityName: String,
    val label: String,
    val category: AppCategory,
    val firstInstallTime: Long,
    val isSystemApp: Boolean
)

@Immutable
data class CustomIconConfig(
    val packageName: String,
    val customLabel: String? = null,
    val hideLabel: Boolean = false,
    val emoji: String? = null,
    val emojiBgHex: Long = 0xFF1A253DL,
    val customImagePath: String? = null
)

@Immutable
sealed class HomeItem {
    abstract val id: String

    @Immutable
    data class AppShortcut(
        override val id: String,
        val packageName: String,
        val activityName: String
    ) : HomeItem()

    @Immutable
    data class FolderItem(
        override val id: String,
        val name: String,
        val apps: List<AppShortcut>
    ) : HomeItem()
}

@Immutable
data class WidgetPlacement(
    val id: String,
    val pageIndex: Int,
    val type: BuiltInWidgetType,
    val colSpan: Int = type.defaultCols,
    val rowSpan: Int = type.defaultRows,
    val appWidgetId: Int = -1,
    val customNote: String = "Tap to jot a quick note..."
)

@Immutable
data class HomePage(
    val id: String,
    val items: List<HomeItem> = emptyList()
)

@Immutable
data class WallpaperItem(
    val id: String,
    val title: String,
    val category: WallpaperCategory,
    val drawableName: String? = null,
    val proceduralId: String? = null,
    val customUri: String? = null,
    val is4K: Boolean = true
)

@Immutable
data class WeatherInfo(
    val city: String,
    val tempCelsius: Int,
    val condition: String,
    val isDay: Boolean = true,
    val updatedAt: Long = 0L
)

@Immutable
data class DeviceStats(
    val batteryLevel: Int = 85,
    val isCharging: Boolean = false,
    val batteryTempC: Float = 31.0f,
    val ramUsedMb: Long = 950L,
    val ramTotalMb: Long = 2048L,
    val isLowRamDevice: Boolean = false,
    val storageUsedGb: Float = 18.4f,
    val storageTotalGb: Float = 32.0f
)

@Immutable
data class ContactResult(
    val id: String,
    val name: String,
    val phone: String
)

@Immutable
data class CalendarEventItem(
    val id: Long,
    val title: String,
    val startMillis: Long
)

@Immutable
data class LauncherSettings(
    val onboardingCompleted: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentTheme: AccentTheme = AccentTheme.CYAN,
    val customAccentHex: Long = 0xFF00E5FFL,
    val customBackgroundHex: Long = 0xFF070C18L,
    val customSurfaceHex: Long = 0xFF10192DL,
    val themeUseWallpaperColors: Boolean = false,
    val gridColumns: Int = 4,
    val gridRows: Int = 5,
    val iconSizeDp: Int = 54,
    val textSizeSp: Int = 12,
    val hideAllLabels: Boolean = false,
    val showDock: Boolean = true,
    val dockMaxCount: Int = 5,
    val showClockHeader: Boolean = true,
    val use24HourClock: Boolean = true,
    val showSearchBar: Boolean = true,
    val showWeatherHeader: Boolean = true,
    val weatherCity: String = "San Francisco",
    val iconShape: IconShape = IconShape.SQUIRCLE,
    val iconPack: IconPack = IconPack.SYSTEM,
    val externalIconPackPackage: String? = null,
    val drawerColumns: Int = 4,
    val drawerSortMode: DrawerSortMode = DrawerSortMode.ALPHABETICAL,
    val drawerThemeMode: DrawerThemeMode = DrawerThemeMode.MATCH_THEME,
    val showNotificationsBadges: Boolean = true,
    val contactSearchEnabled: Boolean = false,
    val batterySaverMode: Boolean = false,
    val accidentalGestureGuard: Boolean = true,
    val activeWallpaperId: String = "wall_abstract_amoled",
    val useSystemLiveWallpaper: Boolean = false,
    val wallpaperDimAlpha: Float = 0.15f,
    val customCategories: List<CustomCategory> = emptyList(),
    val appCategoryOverrides: Map<String, String> = emptyMap(),
    val gestureMappings: Map<GestureType, GestureAction> = mapOf(
        GestureType.SWIPE_DOWN to GestureAction.NOTIFICATIONS,
        GestureType.SWIPE_UP to GestureAction.APP_DRAWER,
        GestureType.DOUBLE_TAP to GestureAction.LOCK_SCREEN,
        GestureType.TWO_FINGER_SWIPE to GestureAction.SETTINGS,
        GestureType.THREE_FINGER_SWIPE to GestureAction.QUICK_SETTINGS,
        GestureType.SECRET_PINCH to GestureAction.HIDDEN_APPS
    )
)

@Immutable
data class SecurityConfig(
    val authType: AuthType = AuthType.NONE,
    val credentialHash: String = "",
    val credentialSalt: String = "",
    val hiddenPinCipher: String = "",
    val hiddenPinIv: String = "",
    val recoveryQuestion: String = "",
    val recoveryAnswerHash: String = "",
    val recoveryAnswerSalt: String = "",
    val backupCodeHash: String = "",
    val backupCodeSalt: String = "",
    val biometricEnabled: Boolean = false,
    val relockTimeout: RelockTimeout = RelockTimeout.SECONDS_30,
    val systemMonitorEnabled: Boolean = false,
    val lockedPackages: Set<String> = emptySet(),
    val hiddenPackages: Set<String> = emptySet()
)
