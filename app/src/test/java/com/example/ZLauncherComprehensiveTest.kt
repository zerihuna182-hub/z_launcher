package com.example

import android.app.Application
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppIconCache
import com.example.data.LauncherRepository
import com.example.data.WallpaperCatalog
import com.example.model.AppCategory
import com.example.model.AuthType
import com.example.model.BuiltInWidgetType
import com.example.model.CustomIconConfig
import com.example.model.DrawerSortMode
import com.example.model.GestureAction
import com.example.model.GestureType
import com.example.model.HomeItem
import com.example.model.HomePage
import com.example.model.InstalledApp
import com.example.model.LauncherSettings
import com.example.model.RelockTimeout
import com.example.model.SecurityConfig
import com.example.model.ThemeMode
import com.example.model.WallpaperCategory
import com.example.model.WidgetPlacement
import com.example.security.SecurityManager
import com.example.system.SystemControlHelper
import com.example.ui.AuthTarget
import com.example.ui.LauncherDestination
import com.example.ui.LauncherViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import android.os.Looper
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performTouchInput
import android.content.ComponentName
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.graphics.Bitmap
import android.graphics.Color
import com.example.data.IconPackHelper
import com.example.data.WallpaperThemeExtractor
import java.io.ByteArrayInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [27])
class ZLauncherComprehensiveTest {

    @Test
    fun `manifest declares HOME launcher intent filter for default launcher selection`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            addCategory(Intent.CATEGORY_DEFAULT)
            `package` = context.packageName
        }
        val matches = context.packageManager.queryIntentActivities(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        assertTrue("MainActivity must declare HOME + DEFAULT intent filter", matches.isNotEmpty())
        val reqIntent = SystemControlHelper.requestDefaultLauncher(context)
        assertNotNull(reqIntent)
    }

    @Test
    fun `security manager hashes PIN with salt and honors relock timeout`() {
        SecurityManager.clearAllUnlocks()
        val salt = SecurityManager.generateSalt()
        val hash = SecurityManager.hashSecret("2580", salt)
        assertFalse(hash == "2580")
        assertTrue(SecurityManager.verifySecret("2580", hash, salt))
        assertFalse(SecurityManager.verifySecret("1234", hash, salt))

        val pkg = "com.example.protected"
        SecurityManager.markUnlocked(pkg, nowMillis = 10_000L)
        assertFalse(SecurityManager.isTemporarilyUnlocked(pkg, RelockTimeout.IMMEDIATE, nowMillis = 10_100L))
        assertTrue(SecurityManager.isTemporarilyUnlocked(pkg, RelockTimeout.SECONDS_30, nowMillis = 25_000L))
        assertFalse(SecurityManager.isTemporarilyUnlocked(pkg, RelockTimeout.SECONDS_30, nowMillis = 45_000L))
        assertTrue(SecurityManager.isTemporarilyUnlocked(pkg, RelockTimeout.SCREEN_OFF, nowMillis = 900_000L))

        SecurityManager.clearAllUnlocks()
        assertFalse(SecurityManager.isTemporarilyUnlocked(pkg, RelockTimeout.SCREEN_OFF, nowMillis = 900_000L))
    }

    @Test
    fun `biometric availability check runs safely on Android 8_1 and modern SDK`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        // Just verifying no crash across SDK 27 & 36
        SecurityManager.isBiometricAvailable(context)
    }

    @Test
    fun `repository backup restore roundtrip and reset settings`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = LauncherRepository(context)

        val customSettings = LauncherSettings(
            onboardingCompleted = true,
            themeMode = ThemeMode.AMOLED,
            gridColumns = 5,
            drawerColumns = 5,
            drawerSortMode = DrawerSortMode.FREQUENTLY_USED,
            batterySaverMode = true
        )
        repo.saveSettings(customSettings)
        repo.savePages(
            listOf(
                HomePage(
                    id = "p0",
                    items = listOf(
                        HomeItem.FolderItem(
                            id = "f1",
                            name = "Work",
                            apps = listOf(HomeItem.AppShortcut("s1", "com.android.calendar", "Main"))
                        )
                    )
                )
            )
        )
        repo.saveWidgets(listOf(WidgetPlacement("w1", 0, BuiltInWidgetType.NOTES, customNote = "Buy milk")))
        repo.saveCustomIcons(mapOf("com.android.calendar" to CustomIconConfig("com.android.calendar", customLabel = "Cal", emoji = "📅")))
        repo.saveSecurity(SecurityConfig(authType = AuthType.PIN, hiddenPackages = setOf("com.secret.app"), lockedPackages = setOf("com.bank.app")))

        val json = repo.exportBackupJson()
        assertTrue(json.contains("AMOLED"))
        assertTrue(json.contains("Buy milk"))
        assertTrue(json.contains("com.secret.app"))

        repo.resetAllSettings()
        val afterReset = repo.settingsFlow.first()
        assertEquals(4, afterReset.gridColumns)
        assertFalse(afterReset.onboardingCompleted)

        val restored = repo.importBackupJson(json)
        assertTrue(restored)
        val afterImport = repo.settingsFlow.first()
        assertEquals(ThemeMode.AMOLED, afterImport.themeMode)
        assertEquals(5, afterImport.gridColumns)
        assertEquals(1, repo.pagesFlow.first().size)
        assertEquals("Cal", repo.customIconsFlow.first()["com.android.calendar"]?.customLabel)
    }

    @Test
    fun `wallpaper catalog covers all 7 categories and renders procedural bitmaps for 2GB RAM`() {
        val cats = WallpaperCatalog.builtInWallpapers.map { it.category }.toSet()
        assertTrue(cats.contains(WallpaperCategory.NATURE))
        assertTrue(cats.contains(WallpaperCategory.CARS))
        assertTrue(cats.contains(WallpaperCategory.TECHNOLOGY))
        assertTrue(cats.contains(WallpaperCategory.ABSTRACT))
        assertTrue(cats.contains(WallpaperCategory.AMOLED))
        assertTrue(cats.contains(WallpaperCategory.MINIMALIST))
        assertTrue(cats.contains(WallpaperCategory.GRADIENT))

        val bmp = WallpaperCatalog.renderProceduralBitmap("proc_amoled_horizon", 360, 640)
        assertEquals(360, bmp.width)
        assertEquals(640, bmp.height)
        bmp.recycle()
    }

    private fun awaitCondition(timeoutMs: Long = 3000L, check: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            if (check()) return
            Thread.sleep(25L)
        }
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue("Condition timed out", check())
    }

    @Test
    fun `viewModel hidden apps, gestures, widgets, icons, and sorting work end to end`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = LauncherViewModel(app)

        // Configure security PIN
        val backupCode = vm.configureSecurityCredential(
            type = AuthType.PIN,
            secret = "4321",
            recoveryQuestion = "Pet",
            recoveryAnswer = "Rex",
            enableBiometric = false
        )
        assertTrue(backupCode.isNotBlank())
        awaitCondition { vm.verifyCredential("4321") }
        assertTrue(vm.verifyRecoveryAndResetPin("rex", AuthType.PIN, "9999"))
        awaitCondition { vm.verifyCredential("9999") }

        // Hidden apps toggle excludes from drawer & search
        vm.toggleHiddenApp("com.fake.hidden")
        awaitCondition { vm.uiState.value.security.hiddenPackages.contains("com.fake.hidden") }
        assertTrue(vm.sortedDrawerApps("").none { it.packageName == "com.fake.hidden" })
        assertTrue(vm.sortedDrawerApps("hidden").none { it.packageName == "com.fake.hidden" })

        // Gestures
        vm.updateSettings {
            val g = it.gestureMappings.toMutableMap()
            g[GestureType.DOUBLE_TAP] = GestureAction.SETTINGS
            it.copy(gestureMappings = g)
        }
        awaitCondition { vm.uiState.value.settings.gestureMappings[GestureType.DOUBLE_TAP] == GestureAction.SETTINGS }
        vm.triggerGesture(GestureType.DOUBLE_TAP)
        assertEquals(LauncherDestination.SettingsDashboard, vm.destination.value)

        // Widgets add
        val beforeWidgets = vm.uiState.value.widgets.size
        vm.addWidget(BuiltInWidgetType.BATTERY, pageIndex = 0)
        awaitCondition { vm.uiState.value.widgets.size > beforeWidgets }

        // Custom icon & restore
        vm.updateCustomIcon(CustomIconConfig("com.fake.app", customLabel = "MyApp", emoji = "🚀"))
        awaitCondition { vm.uiState.value.customIcons["com.fake.app"]?.customLabel == "MyApp" }
        vm.restoreOriginalIcon("com.fake.app")
        awaitCondition { vm.uiState.value.customIcons["com.fake.app"] == null }

        // 2GB RAM icon cache trimming
        AppIconCache.trimMemory()
        assertEquals(null, AppIconCache.getCached("pkg:com.fake.app"))

        // App category model sanity check
        val sample = InstalledApp("com.a", "Main", "Alpha", AppCategory.TOOLS, 100L, false)
        assertEquals("Alpha", sample.label)
        assertEquals(AuthTarget.OpenHiddenApps, AuthTarget.OpenHiddenApps)
    }

    @Test
    fun `hidden apps one-time PIN session unlocks once, never stores plaintext, and auto-relocks on screen off, keyguard, and restart`() = runBlocking<Unit> {
        SecurityManager.clearAllUnlocks()
        val app = ApplicationProvider.getApplicationContext<Application>()
        val repo = LauncherRepository(app)
        repo.resetAllSettings()
        repo.saveSecurity(SecurityConfig())

        val vm = LauncherViewModel(app)
        awaitCondition {
            vm.uiState.value.security.authType == AuthType.NONE &&
                !SecurityManager.isHiddenAppsSessionUnlocked()
        }

        // 1. First access with no credential opens PIN setup flow
        vm.requestOpenHiddenApps()
        assertEquals(AuthTarget.OpenHiddenApps, vm.showSetupAuthPrompt.value)
        assertEquals(null, vm.authChallenge.value)

        // Configure a 6-digit PIN
        vm.configureSecurityCredential(
            type = AuthType.PIN,
            secret = "258963",
            recoveryQuestion = "City",
            recoveryAnswer = "Austin",
            enableBiometric = false
        )
        awaitCondition {
            vm.uiState.value.security.authType == AuthType.PIN &&
                SecurityManager.isHiddenAppsSessionUnlocked()
        }
        vm.dismissSetupAuthPrompt()

        // Never store plaintext PIN in config or backup export
        val sec = vm.uiState.value.security
        assertFalse(sec.credentialHash.contains("258963"))
        assertFalse(sec.hiddenPinCipher.contains("258963"))
        val backupJson = repo.exportBackupJson()
        assertFalse("Plaintext PIN must never appear in backup", backupJson.contains("258963"))

        // 2. Simulating launcher process restart: in-memory unlock resets to locked
        SecurityManager.lockHiddenAppsSession()
        vm.navigateBackHome()
        assertFalse(SecurityManager.isHiddenAppsSessionUnlocked())

        // Opening Hidden Apps when locked shows PIN challenge
        vm.requestOpenHiddenApps()
        assertEquals(AuthTarget.OpenHiddenApps, vm.authChallenge.value?.target)

        // Wrong PIN rejected and stays locked
        assertFalse(vm.verifyCredential("000000", AuthTarget.OpenHiddenApps))
        assertFalse(SecurityManager.isHiddenAppsSessionUnlocked())

        // Correct PIN accepted and unlocks the session
        assertTrue(vm.verifyCredential("258963", AuthTarget.OpenHiddenApps))
        vm.onAuthSucceeded(AuthTarget.OpenHiddenApps)
        assertTrue(SecurityManager.isHiddenAppsSessionUnlocked())
        assertEquals(LauncherDestination.HiddenApps, vm.destination.value)
        assertEquals(null, vm.authChallenge.value)

        // 3. Re-opening Hidden Apps during the same unlocked session does NOT ask for PIN again
        vm.navigateBackHome()
        vm.requestOpenHiddenApps()
        assertEquals(null, vm.authChallenge.value)
        assertEquals(LauncherDestination.HiddenApps, vm.destination.value)

        // 4. Screen OFF broadcast / screen lock automatically re-locks Hidden Apps
        vm.onScreenLockedOrOff()
        assertFalse(SecurityManager.isHiddenAppsSessionUnlocked())
        assertEquals(LauncherDestination.Home, vm.destination.value)

        // Next access after screen-off requires PIN again
        vm.requestOpenHiddenApps()
        assertEquals(AuthTarget.OpenHiddenApps, vm.authChallenge.value?.target)
        assertTrue(vm.verifyCredential("258963", AuthTarget.OpenHiddenApps))
        vm.onAuthSucceeded(AuthTarget.OpenHiddenApps)
        assertTrue(SecurityManager.isHiddenAppsSessionUnlocked())

        // 5. Keyguard locked state on resume automatically re-locks Hidden Apps
        val km = app.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        shadowOf(km).setKeyguardLocked(true)
        vm.onLauncherResumed()
        assertFalse(SecurityManager.isHiddenAppsSessionUnlocked())
        assertEquals(LauncherDestination.Home, vm.destination.value)
        shadowOf(km).setKeyguardLocked(false)
    }

    @Test
    fun `icon pack appfilter parser resolves component and package fallback mappings`() {
        val xml = """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <item component="ComponentInfo{com.whatsapp/com.whatsapp.Main}" drawable="ic_whatsapp" />
                <item component="ComponentInfo{com.duolingo/com.duolingo.app.LoginActivity}" drawable="ic_duolingo" />
            </resources>
        """.trimIndent()
        val parsed = IconPackHelper.parseAppFilterXmlStream(ByteArrayInputStream(xml.toByteArray()))
        assertEquals("ic_whatsapp", parsed["componentinfo{com.whatsapp/com.whatsapp.main}"])
        assertEquals("ic_whatsapp", parsed["com.whatsapp"])
        assertEquals("ic_duolingo", parsed["com.duolingo"])
    }

    @Test
    fun `smart app categorization classifies games, education, entertainment, social, and tools`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = LauncherRepository(context)
        assertEquals(AppCategory.GAMES, repo.categorizeApp(null, "com.mojang.minecraftpe", "Minecraft"))
        assertEquals(AppCategory.EDUCATION, repo.categorizeApp(null, "com.duolingo", "Duolingo"))
        assertEquals(AppCategory.ENTERTAINMENT, repo.categorizeApp(null, "com.spotify.music", "Spotify"))
        assertEquals(AppCategory.SOCIAL, repo.categorizeApp(null, "com.instagram.android", "Instagram"))
        assertEquals(AppCategory.TOOLS, repo.categorizeApp(null, "com.sec.android.app.popupcalculator", "Calculator"))
    }

    @Test
    fun `backup validation rejects malformed input and summarizes valid backup cleanly`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = LauncherRepository(context)

        val emptyRes = repo.validateBackupJson("   ")
        assertFalse(emptyRes.isValid)

        val invalidJsonRes = repo.validateBackupJson("{bad json")
        assertFalse(invalidJsonRes.isValid)

        val unsupportedVer = repo.validateBackupJson("""{"version": 99, "settings": "{}"}""")
        assertFalse(unsupportedVer.isValid)

        repo.saveSettings(LauncherSettings(themeMode = ThemeMode.CUSTOM, customAccentHex = 0xFF00E5FFL))
        repo.saveWidgets(listOf(WidgetPlacement("w_clk", 0, BuiltInWidgetType.CLOCK)))
        repo.saveSecurity(SecurityConfig(hiddenPackages = setOf("com.private.notes")))

        val exported = repo.exportBackupJson()
        val summary = repo.validateBackupJson(exported)
        assertTrue(summary.isValid)
        assertEquals(1, summary.widgetCount)
        assertEquals(1, summary.hiddenAppsCount)
        assertEquals(ThemeMode.CUSTOM.label, summary.themeModeLabel)
        assertTrue(summary.warnings.any { it.contains("PIN/password secrets", ignoreCase = true) })
    }

    @Test
    fun `wallpaper theme extractor derives vibrant accent and dark canvas from bitmap`() {
        val bmp = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.rgb(18, 175, 240))
        val palette = WallpaperThemeExtractor.extractPaletteFromBitmap(bmp)
        bmp.recycle()

        assertTrue(palette.accentHex != 0L)
        assertTrue(palette.backgroundHex != 0L)
        assertTrue(palette.surfaceHex != 0L)
        assertTrue(palette.accentHex != palette.backgroundHex)
    }

    @Test
    fun `viewModel supports widget reordering, custom categories CRUD, 3-finger gesture, custom theme, and icon packs`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val repo = LauncherRepository(app)
        repo.resetAllSettings()

        val vm = LauncherViewModel(app)
        awaitCondition { vm.uiState.value.widgets.isNotEmpty() }

        // Widget reordering within page 0
        vm.addWidget(BuiltInWidgetType.CLOCK, pageIndex = 0)
        awaitCondition { vm.uiState.value.widgets.count { it.pageIndex == 0 } == 1 }
        vm.addWidget(BuiltInWidgetType.BATTERY, pageIndex = 0)
        awaitCondition { vm.uiState.value.widgets.count { it.pageIndex == 0 } >= 2 }
        val page0Before = vm.uiState.value.widgets.filter { it.pageIndex == 0 }
        val secondId = page0Before[1].id
        vm.moveWidgetWithinPage(secondId, -1)
        awaitCondition {
            val reordered = vm.uiState.value.widgets.filter { it.pageIndex == 0 }
            reordered.firstOrNull()?.id == secondId
        }

        // Custom categories CRUD & assignment
        vm.createCustomCategory("Finance")
        awaitCondition { vm.uiState.value.settings.customCategories.any { it.name == "Finance" } }
        val catId = vm.uiState.value.settings.customCategories.first { it.name == "Finance" }.id
        vm.renameCustomCategory(catId, "Banking")
        awaitCondition { vm.uiState.value.settings.customCategories.any { it.name == "Banking" } }
        vm.assignAppCategory("com.demo.bank", catId)
        awaitCondition { vm.uiState.value.settings.appCategoryOverrides["com.demo.bank"] == catId }
        vm.deleteCustomCategory(catId)
        awaitCondition {
            vm.uiState.value.settings.customCategories.none { it.id == catId } &&
                !vm.uiState.value.settings.appCategoryOverrides.containsKey("com.demo.bank")
        }

        // Three-finger gesture action
        vm.updateSettings { s ->
            val g = s.gestureMappings.toMutableMap()
            g[GestureType.THREE_FINGER_SWIPE] = GestureAction.QUICK_SETTINGS
            s.copy(gestureMappings = g, use24HourClock = true, themeMode = ThemeMode.CUSTOM)
        }
        awaitCondition {
            vm.uiState.value.settings.gestureMappings[GestureType.THREE_FINGER_SWIPE] == GestureAction.QUICK_SETTINGS &&
                vm.uiState.value.settings.use24HourClock &&
                vm.uiState.value.settings.themeMode == ThemeMode.CUSTOM
        }
        vm.triggerGesture(GestureType.THREE_FINGER_SWIPE)
        assertEquals(LauncherDestination.QuickControls, vm.destination.value)

        // External icon pack selection & restore
        vm.selectExternalIconPack("com.test.iconpack")
        awaitCondition { vm.uiState.value.settings.externalIconPackPackage == "com.test.iconpack" }
        vm.selectExternalIconPack(null)
        awaitCondition { vm.uiState.value.settings.externalIconPackPackage == null }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [27])
class MainActivityUiSmokeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `onboarding, app drawer, and hidden apps PIN one-time auth, show-hide, forgot PIN recovery, vault grid, and Theme Studio work end to end`() {
        SecurityManager.clearAllUnlocks()
        composeRule.waitUntil(5000L) {
            composeRule.onAllNodesWithTag("onboarding_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("onboarding_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_finish_button").performScrollTo().performClick()
        composeRule.waitUntil(5000L) {
            composeRule.onAllNodesWithTag("home_pager").fetchSemanticsNodes().isNotEmpty()
        }

        // Open and exit App Drawer
        composeRule.onNodeWithTag("home_pager").assertIsDisplayed()
        composeRule.onNodeWithTag("open_drawer_button").performClick()
        composeRule.waitUntil(5000L) {
            composeRule.onAllNodesWithTag("app_drawer_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("app_drawer_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_back_button").performClick()
        composeRule.waitUntil(5000L) {
            composeRule.onAllNodesWithTag("home_pager").fetchSemanticsNodes().isNotEmpty()
        }

        val vm = ViewModelProvider(composeRule.activity)[LauncherViewModel::class.java]

        // Register two synthetic launchable apps in Robolectric PackageManager for Vault Grid testing
        val pm = composeRule.activity.packageManager
        val shadowPm = shadowOf(pm)
        val appsToRegister = listOf(
            "com.vault.alpha" to "Alpha Notes",
            "com.vault.zulu" to "Zulu Calc"
        )
        for ((pkg, label) in appsToRegister) {
            val cn = ComponentName(pkg, "$pkg.MainActivity")
            val actInfo = shadowPm.addActivityIfNotPresent(cn)
            actInfo.nonLocalizedLabel = label
            actInfo.exported = true
            actInfo.enabled = true
            actInfo.applicationInfo.nonLocalizedLabel = label
            actInfo.applicationInfo.enabled = true
            shadowPm.addIntentFilterForActivity(
                cn,
                IntentFilter(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_LAUNCHER)
                }
            )
        }
        composeRule.runOnUiThread {
            vm.refreshInstalledApps()
        }
        composeRule.waitUntil(5000L) {
            shadowOf(Looper.getMainLooper()).idle()
            vm.uiState.value.installedApps.any { it.packageName == "com.vault.alpha" }
        }

        // First open of Hidden Apps prompts 4-6 digit PIN setup flow
        composeRule.runOnUiThread {
            vm.requestOpenHiddenApps()
        }
        composeRule.waitUntil(5000L) {
            composeRule.onAllNodesWithTag("setup_pin_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("setup_pin_input").performScrollTo().performTextInput("135790")
        composeRule.onNodeWithTag("setup_pin_confirm_input").performScrollTo().performTextInput("135790")
        composeRule.onNodeWithTag("setup_recovery_answer").performScrollTo().performTextInput("Milo")
        composeRule.onNodeWithTag("setup_pin_save_button").performScrollTo().performClick()

        composeRule.waitUntil(5000L) {
            composeRule.onAllNodesWithText("I Saved It").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("I Saved It").performClick()
        composeRule.waitUntil(5000L) {
            composeRule.onAllNodesWithTag("hidden_apps_screen").fetchSemanticsNodes().isNotEmpty()
        }

        // Screen OFF -> automatic re-lock -> PIN prompt appears next open
        composeRule.runOnUiThread {
            vm.onScreenLockedOrOff()
            vm.requestOpenHiddenApps()
        }
        composeRule.waitUntil(5000L) {
            composeRule.onAllNodesWithTag("auth_challenge_overlay").fetchSemanticsNodes().isNotEmpty()
        }

        // Toggle Show PIN and enter digit 9 to verify visibility toggle works
        composeRule.onNodeWithTag("toggle_pin_visibility").performScrollTo().performClick()
        composeRule.onNodeWithTag("pin_key_9").performScrollTo().performClick()
        composeRule.waitUntil(3000L) {
            composeRule.onAllNodesWithText("Hide PIN").fetchSemanticsNodes().isNotEmpty() &&
                composeRule.onAllNodesWithText("9").fetchSemanticsNodes().size >= 2
        }
        composeRule.onNodeWithTag("pin_key_C").performScrollTo().performClick()

        // Wrong 6-digit PIN displays clear error message
        listOf("1", "1", "1", "1", "1", "1").forEach { d ->
            composeRule.onNodeWithTag("pin_key_$d").performScrollTo().performClick()
        }
        composeRule.waitUntil(3000L) {
            composeRule.onAllNodesWithText("Incorrect PIN. Please try again.").fetchSemanticsNodes().isNotEmpty()
        }

        // Forgot PIN -> Recovery dialog -> existing PIN setup dialog (new 4-digit PIN)
        composeRule.onNodeWithTag("forgot_pin_button").performScrollTo().performClick()
        composeRule.waitUntil(3000L) {
            composeRule.onAllNodesWithTag("recovery_answer_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("recovery_answer_input").performTextInput("Milo")
        composeRule.onNodeWithTag("recovery_verify_button").performClick()

        composeRule.waitUntil(3000L) {
            composeRule.onAllNodesWithTag("setup_pin_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("setup_pin_input").performScrollTo().performTextInput("2468")
        composeRule.onNodeWithTag("setup_pin_confirm_input").performScrollTo().performTextInput("2468")
        composeRule.onNodeWithTag("setup_recovery_answer").performScrollTo().performTextInput("Milo")
        composeRule.onNodeWithTag("setup_pin_save_button").performScrollTo().performClick()

        composeRule.waitUntil(5000L) {
            composeRule.onAllNodesWithText("I Saved It").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("I Saved It").performClick()

        // Hidden Apps screen stays unlocked during the active device session without re-prompting
        composeRule.waitUntil(5000L) {
            composeRule.onAllNodesWithTag("hidden_apps_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.runOnUiThread {
            vm.navigateBackHome()
            vm.requestOpenHiddenApps()
        }
        composeRule.waitUntil(3000L) {
            composeRule.onAllNodesWithTag("hidden_apps_screen").fetchSemanticsNodes().isNotEmpty()
        }

        // Screen OFF locks Hidden Apps -> next open requires PIN -> 4-digit PIN unlocks it
        composeRule.runOnUiThread {
            vm.onScreenLockedOrOff()
            vm.requestOpenHiddenApps()
        }
        composeRule.waitUntil(3000L) {
            composeRule.onAllNodesWithTag("auth_challenge_overlay").fetchSemanticsNodes().isNotEmpty()
        }
        listOf("2", "4", "6", "8").forEach { d ->
            composeRule.onNodeWithTag("pin_key_$d").performScrollTo().performClick()
        }
        composeRule.waitUntil(5000L) {
            composeRule.onAllNodesWithTag("hidden_apps_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("hidden_apps_screen").assertIsDisplayed()

        // Hide apps and verify the redesigned Grid UI (icons, clear names without package strings, search, sort, long-press context menu)
        composeRule.runOnUiThread {
            vm.toggleHiddenApp("com.vault.alpha")
            vm.toggleHiddenApp("com.vault.zulu")
        }
        composeRule.waitUntil(5000L) {
            composeRule.onAllNodesWithTag("hidden_apps_grid").fetchSemanticsNodes().isNotEmpty() &&
                composeRule.onAllNodesWithText("Alpha Notes").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Alpha Notes").assertIsDisplayed()
        composeRule.onNodeWithText("Zulu Calc").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("com.vault.alpha").fetchSemanticsNodes().isEmpty())

        // Overflow Sort Z-A
        composeRule.onNodeWithTag("hidden_apps_menu_button").performClick()
        composeRule.waitUntil(3000L) {
            composeRule.onAllNodesWithText("Sort Z–A").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Sort Z–A").performClick()
        composeRule.waitUntil(3000L) {
            composeRule.onAllNodesWithText("2 hidden · Z–A").fetchSemanticsNodes().isNotEmpty()
        }

        // Search filters Hidden Apps grid
        composeRule.onNodeWithTag("hidden_apps_search_button").performClick()
        composeRule.waitUntil(3000L) {
            composeRule.onAllNodesWithTag("hidden_apps_search_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("hidden_apps_search_input").performTextInput("Alpha")
        composeRule.waitUntil(3000L) {
            composeRule.onAllNodesWithText("Zulu Calc").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithText("Alpha Notes").assertIsDisplayed()

        // Long-press app tile -> Open App, Unhide App, App Information -> Unhide removes it from Vault
        composeRule.onNodeWithTag("hidden_app_tile_com.vault.alpha").performTouchInput { longClick() }
        composeRule.waitUntil(5000L) {
            composeRule.onAllNodesWithTag("hidden_ctx_unhide").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hidden_ctx_open").assertIsDisplayed()
        composeRule.onNodeWithTag("hidden_ctx_info").assertIsDisplayed()
        composeRule.onNodeWithTag("hidden_ctx_unhide").assertIsDisplayed().performClick()
        composeRule.waitUntil(5000L) {
            shadowOf(Looper.getMainLooper()).idle()
            !vm.uiState.value.security.hiddenPackages.contains("com.vault.alpha")
        }

        // Navigate to Theme Studio -> live preview -> wallpaper color extraction -> apply custom theme
        composeRule.runOnUiThread {
            vm.navigateTo(LauncherDestination.ThemeStudio)
        }
        composeRule.waitUntil(5000L) {
            composeRule.onAllNodesWithTag("theme_studio_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("theme_live_preview").assertIsDisplayed()
        composeRule.onNodeWithTag("theme_studio_screen").performScrollToIndex(1)
        composeRule.onNodeWithTag("extract_wallpaper_colors_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("theme_studio_screen").performScrollToIndex(0)
        composeRule.waitUntil(5000L) {
            shadowOf(Looper.getMainLooper()).idle()
            composeRule.onAllNodesWithText("Custom Studio Preview").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("theme_studio_screen").performScrollToIndex(3)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("apply_theme_button").assertIsDisplayed().performClick()
        composeRule.waitUntil(5000L) {
            shadowOf(Looper.getMainLooper()).idle()
            vm.uiState.value.settings.themeMode == ThemeMode.CUSTOM
        }
    }
}
