package com.example.ui

import android.app.Application
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppIconCache
import com.example.data.ExtractedThemePalette
import com.example.data.IconPackHelper
import com.example.data.LauncherRepository
import com.example.data.WallpaperCatalog
import com.example.data.WallpaperThemeExtractor
import com.example.model.AuthType
import com.example.model.BackupValidationResult
import com.example.model.BuiltInWidgetType
import com.example.model.CalendarEventItem
import com.example.model.ContactResult
import com.example.model.CustomCategory
import com.example.model.CustomIconConfig
import com.example.model.DeviceStats
import com.example.model.DrawerSortMode
import com.example.model.ExternalIconPackInfo
import com.example.model.GestureAction
import com.example.model.GestureType
import com.example.model.HomeItem
import com.example.model.HomePage
import com.example.model.InstalledApp
import com.example.model.LauncherSettings
import com.example.model.RelockTimeout
import com.example.model.SecurityConfig
import com.example.model.WallpaperItem
import com.example.model.WallpaperTarget
import com.example.model.WeatherInfo
import com.example.model.WidgetPlacement
import com.example.security.SecurityManager
import com.example.system.LockScreenResult
import com.example.system.SystemControlHelper
import com.example.system.ZNotificationListenerService
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

sealed class LauncherDestination {
    data object Home : LauncherDestination()
    data object AppDrawer : LauncherDestination()
    data object SettingsDashboard : LauncherDestination()
    data object HiddenApps : LauncherDestination()
    data object AppLockSettings : LauncherDestination()
    data object WallpaperGallery : LauncherDestination()
    data object IconCustomizer : LauncherDestination()
    data object WidgetManager : LauncherDestination()
    data object GestureSettings : LauncherDestination()
    data object QuickControls : LauncherDestination()
    data object ThemeStudio : LauncherDestination()
}

sealed class AuthTarget {
    data class LaunchApp(val app: InstalledApp) : AuthTarget()
    data object OpenHiddenApps : AuthTarget()
    data object OpenAppLockSettings : AuthTarget()
    data class ForegroundLock(val packageName: String) : AuthTarget()
}

@Immutable
data class AuthChallenge(
    val target: AuthTarget,
    val title: String,
    val subtitle: String,
    val showRecoveryOption: Boolean = true
)

@Immutable
data class LauncherUiState(
    val settings: LauncherSettings = LauncherSettings(),
    val security: SecurityConfig = SecurityConfig(),
    val installedApps: List<InstalledApp> = emptyList(),
    val pages: List<HomePage> = emptyList(),
    val dock: List<HomeItem.AppShortcut> = emptyList(),
    val widgets: List<WidgetPlacement> = emptyList(),
    val customIcons: Map<String, CustomIconConfig> = emptyMap(),
    val favoriteWallpapers: Set<String> = emptySet(),
    val customWallpapers: List<WallpaperItem> = emptyList(),
    val launchCounts: Map<String, Int> = emptyMap(),
    val customDrawerOrder: List<String> = emptyList(),
    val notificationBadges: Map<String, Int> = emptyMap(),
    val usageForegroundMillis: Map<String, Long> = emptyMap(),
    val deviceStats: DeviceStats = DeviceStats(),
    val weather: WeatherInfo? = null,
    val calendarEvents: List<CalendarEventItem> = emptyList(),
    val contactResults: List<ContactResult> = emptyList(),
    val isDefaultLauncher: Boolean = false,
    val isTorchOn: Boolean = false,
    val currentPageIndex: Int = 0,
    val externalIconPacks: List<ExternalIconPackInfo> = emptyList()
)

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = LauncherRepository(application)
    private val appContext = application.applicationContext

    private val _installedApps = MutableStateFlow<List<InstalledApp>>(emptyList())
    private val _deviceStats = MutableStateFlow(SystemControlHelper.readDeviceStats(appContext))
    private val _weather = MutableStateFlow<WeatherInfo?>(null)
    private val _calendarEvents = MutableStateFlow<List<CalendarEventItem>>(emptyList())
    private val _contactResults = MutableStateFlow<List<ContactResult>>(emptyList())
    private val _usageMillis = MutableStateFlow<Map<String, Long>>(emptyMap())
    private val _isDefaultLauncher = MutableStateFlow(SystemControlHelper.isDefaultLauncher(appContext))
    private val _isTorchOn = MutableStateFlow(SystemControlHelper.isTorchOn())
    private val _currentPageIndex = MutableStateFlow(0)
    private val _externalIconPacks = MutableStateFlow<List<ExternalIconPackInfo>>(emptyList())
    private val settingsMutex = Mutex()
    private val widgetsMutex = Mutex()
    private val securityMutex = Mutex()

    private val _destination = MutableStateFlow<LauncherDestination>(LauncherDestination.Home)
    val destination: StateFlow<LauncherDestination> = _destination.asStateFlow()

    private val _authChallenge = MutableStateFlow<AuthChallenge?>(null)
    val authChallenge: StateFlow<AuthChallenge?> = _authChallenge.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _showPermissionGuideForLock = MutableStateFlow(false)
    val showPermissionGuideForLock: StateFlow<Boolean> = _showPermissionGuideForLock.asStateFlow()

    private val _showSetupAuthPrompt = MutableStateFlow<AuthTarget?>(null)
    val showSetupAuthPrompt: StateFlow<AuthTarget?> = _showSetupAuthPrompt.asStateFlow()

    private val _selectedIconTargetPkg = MutableStateFlow<String?>(null)
    val selectedIconTargetPkg: StateFlow<String?> = _selectedIconTargetPkg.asStateFlow()

    private val _openFolderId = MutableStateFlow<String?>(null)
    val openFolderId: StateFlow<String?> = _openFolderId.asStateFlow()

    private val _pendingThirdPartyWidgetId = MutableStateFlow<Int?>(null)
    val pendingThirdPartyWidgetId: StateFlow<Int?> = _pendingThirdPartyWidgetId.asStateFlow()

    val uiState: StateFlow<LauncherUiState> = combine(
        repo.settingsFlow,
        repo.securityFlow,
        _installedApps,
        repo.pagesFlow,
        repo.dockFlow,
        repo.widgetsFlow,
        repo.customIconsFlow,
        repo.favoriteWallpapersFlow,
        repo.customWallpapersFlow,
        repo.launchCountsFlow,
        repo.customDrawerOrderFlow,
        ZNotificationListenerService.badgeCounts,
        _usageMillis,
        _deviceStats,
        _weather,
        _calendarEvents,
        _contactResults,
        _isDefaultLauncher,
        _isTorchOn,
        _currentPageIndex,
        _externalIconPacks
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        LauncherUiState(
            settings = arr[0] as LauncherSettings,
            security = arr[1] as SecurityConfig,
            installedApps = arr[2] as List<InstalledApp>,
            pages = arr[3] as List<HomePage>,
            dock = arr[4] as List<HomeItem.AppShortcut>,
            widgets = arr[5] as List<WidgetPlacement>,
            customIcons = arr[6] as Map<String, CustomIconConfig>,
            favoriteWallpapers = arr[7] as Set<String>,
            customWallpapers = arr[8] as List<WallpaperItem>,
            launchCounts = arr[9] as Map<String, Int>,
            customDrawerOrder = arr[10] as List<String>,
            notificationBadges = arr[11] as Map<String, Int>,
            usageForegroundMillis = arr[12] as Map<String, Long>,
            deviceStats = arr[13] as DeviceStats,
            weather = arr[14] as WeatherInfo?,
            calendarEvents = arr[15] as List<CalendarEventItem>,
            contactResults = arr[16] as List<ContactResult>,
            isDefaultLauncher = arr[17] as Boolean,
            isTorchOn = arr[18] as Boolean,
            currentPageIndex = arr[19] as Int,
            externalIconPacks = arr[20] as List<ExternalIconPackInfo>
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, LauncherUiState())

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            refreshInstalledApps()
        }
    }

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                onScreenLockedOrOff()
            }
        }
    }

    fun onScreenLockedOrOff() {
        SecurityManager.clearAllUnlocks()
        if (_destination.value == LauncherDestination.HiddenApps) {
            _destination.value = LauncherDestination.Home
        }
        if (_authChallenge.value?.target == AuthTarget.OpenHiddenApps) {
            _authChallenge.value = null
        }
    }

    fun onLauncherResumed() {
        val km = appContext.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        if (km != null && (km.isKeyguardLocked || km.isDeviceLocked)) {
            onScreenLockedOrOff()
        } else if (_destination.value == LauncherDestination.HiddenApps &&
            !SecurityManager.isHiddenAppsSessionUnlocked()
        ) {
            _destination.value = LauncherDestination.Home
        }
        refreshSystemData()
    }

    init {
        val pkgFilter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        val screenFilter = IntentFilter(Intent.ACTION_SCREEN_OFF)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            appContext.registerReceiver(packageReceiver, pkgFilter, Context.RECEIVER_NOT_EXPORTED)
            appContext.registerReceiver(screenOffReceiver, screenFilter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            appContext.registerReceiver(packageReceiver, pkgFilter)
            appContext.registerReceiver(screenOffReceiver, screenFilter)
        }

        bootstrap()
        startLightweightForegroundMonitor()
    }

    override fun onCleared() {
        super.onCleared()
        runCatching { appContext.unregisterReceiver(packageReceiver) }
        runCatching { appContext.unregisterReceiver(screenOffReceiver) }
    }

    private fun bootstrap() {
        viewModelScope.launch {
            val apps = repo.loadInstalledApps()
            _installedApps.value = apps
            val currentPages = repo.pagesFlow.first()
            val currentDock = repo.dockFlow.first()
            val currentWidgets = repo.widgetsFlow.first()
            val currentSettings = repo.settingsFlow.first()

            // Auto-enable Battery Saver hint if 2GB RAM / low-RAM device detected on very first boot
            if (!currentSettings.onboardingCompleted && _deviceStats.value.isLowRamDevice) {
                repo.saveSettings(currentSettings.copy(batterySaverMode = true))
            }

            if (currentPages.isEmpty() && apps.isNotEmpty()) {
                val page1Apps = apps.take(8).map {
                    HomeItem.AppShortcut(UUID.randomUUID().toString(), it.packageName, it.activityName)
                }
                val page2Apps = apps.drop(8).take(4).map {
                    HomeItem.AppShortcut(UUID.randomUUID().toString(), it.packageName, it.activityName)
                }
                val seededPages = buildList {
                    add(HomePage(id = "page_0", items = page1Apps))
                    add(HomePage(id = "page_1", items = page2Apps))
                }
                repo.savePages(seededPages)
            }

            if (currentDock.isEmpty() && apps.isNotEmpty()) {
                val preferredKeywords = listOf("dialer", "phone", "messaging", "sms", "browser", "chrome", "camera", "settings")
                val chosen = mutableListOf<InstalledApp>()
                for (kw in preferredKeywords) {
                    val found = apps.firstOrNull { a ->
                        a.packageName.lowercase().contains(kw) && chosen.none { it.packageName == a.packageName }
                    }
                    if (found != null) chosen.add(found)
                    if (chosen.size >= 4) break
                }
                if (chosen.size < 4) {
                    for (a in apps) {
                        if (chosen.none { it.packageName == a.packageName }) {
                            chosen.add(a)
                            if (chosen.size >= 4) break
                        }
                    }
                }
                repo.saveDock(chosen.map {
                    HomeItem.AppShortcut(UUID.randomUUID().toString(), it.packageName, it.activityName)
                })
            }

            widgetsMutex.withLock {
                if (repo.widgetsFlow.first().isEmpty()) {
                    repo.saveWidgets(
                        listOf(
                            WidgetPlacement(
                                id = "widget_sys_0",
                                pageIndex = 1,
                                type = BuiltInWidgetType.SYSTEM_INFO,
                                colSpan = 4,
                                rowSpan = 2
                            )
                        )
                    )
                }
            }

            _externalIconPacks.value = IconPackHelper.discoverInstalledIconPacks(appContext)
            refreshSystemData()
        }
    }

    private fun startLightweightForegroundMonitor() {
        viewModelScope.launch {
            while (true) {
                delay(2000L)
                val state = uiState.value
                if (state.security.systemMonitorEnabled &&
                    state.security.authType != AuthType.NONE &&
                    state.security.lockedPackages.isNotEmpty() &&
                    !state.settings.batterySaverMode
                ) {
                    val fg = SystemControlHelper.queryRecentForegroundPackage(appContext)
                    if (fg != null &&
                        fg != appContext.packageName &&
                        state.security.lockedPackages.contains(fg) &&
                        !SecurityManager.isTemporarilyUnlocked(fg, state.security.relockTimeout) &&
                        _authChallenge.value == null
                    ) {
                        val appLabel = state.installedApps.firstOrNull { it.packageName == fg }?.label ?: fg
                        _authChallenge.value = AuthChallenge(
                            target = AuthTarget.ForegroundLock(fg),
                            title = "Unlock $appLabel",
                            subtitle = "Protected by Z-Launcher Pro App Lock"
                        )
                    }
                }
            }
        }
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            _installedApps.value = repo.loadInstalledApps()
            _externalIconPacks.value = IconPackHelper.discoverInstalledIconPacks(appContext)
            _isDefaultLauncher.value = SystemControlHelper.isDefaultLauncher(appContext)
        }
    }

    fun refreshSystemData() {
        viewModelScope.launch {
            _deviceStats.value = SystemControlHelper.readDeviceStats(appContext)
            _isDefaultLauncher.value = SystemControlHelper.isDefaultLauncher(appContext)
            _usageMillis.value = SystemControlHelper.queryFrequentPackageCounts(appContext)
            _calendarEvents.value = SystemControlHelper.queryUpcomingCalendarEvents(appContext)
            val s = uiState.value.settings
            if (s.showWeatherHeader && !s.batterySaverMode) {
                SystemControlHelper.fetchLiveWeather(appContext, s.weatherCity)?.let {
                    _weather.value = it
                }
            }
        }
    }

    fun refreshWeatherManually() {
        viewModelScope.launch {
            val s = uiState.value.settings
            val info = SystemControlHelper.fetchLiveWeather(appContext, s.weatherCity)
            if (info != null) {
                _weather.value = info
                postMessage("Weather updated for ${info.city}")
            } else {
                postMessage("Weather unavailable offline")
            }
        }
    }

    fun navigateTo(dest: LauncherDestination) {
        _statusMessage.value = null
        when (dest) {
            LauncherDestination.HiddenApps -> requestOpenHiddenApps()
            LauncherDestination.AppLockSettings -> requestOpenAppLockSettings()
            else -> _destination.value = dest
        }
    }

    fun navigateBackHome() {
        _openFolderId.value = null
        _destination.value = LauncherDestination.Home
    }

    fun setCurrentPage(index: Int) {
        _currentPageIndex.value = index
    }

    fun postMessage(msg: String) {
        _statusMessage.value = msg
    }

    fun clearMessage() {
        _statusMessage.value = null
    }

    fun dismissLockPermissionGuide() {
        _showPermissionGuideForLock.value = false
    }

    fun dismissSetupAuthPrompt() {
        _showSetupAuthPrompt.value = null
    }

    fun openIconCustomizerFor(packageName: String) {
        _selectedIconTargetPkg.value = packageName
        _destination.value = LauncherDestination.IconCustomizer
    }

    fun clearSelectedIconTarget() {
        _selectedIconTargetPkg.value = null
    }

    fun openFolder(folderId: String?) {
        _openFolderId.value = folderId
    }

    // --- App Launch & Auth ---

    fun launchApp(app: InstalledApp) {
        val sec = uiState.value.security
        val isLocked = sec.lockedPackages.contains(app.packageName) && sec.authType != AuthType.NONE
        if (isLocked && !SecurityManager.isTemporarilyUnlocked(app.packageName, sec.relockTimeout)) {
            _authChallenge.value = AuthChallenge(
                target = AuthTarget.LaunchApp(app),
                title = "Unlock ${app.label}",
                subtitle = "Enter your ${sec.authType.label} to open ${app.label}"
            )
            return
        }
        performLaunchIntent(app)
    }

    fun launchPackageByName(packageName: String) {
        val app = uiState.value.installedApps.firstOrNull { it.packageName == packageName }
        if (app != null) {
            launchApp(app)
        } else {
            val intent = appContext.packageManager.getLaunchIntentForPackage(packageName)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                appContext.startActivity(intent)
            } else {
                postMessage("App is no longer installed")
            }
        }
    }

    private fun performLaunchIntent(app: InstalledApp) {
        viewModelScope.launch { repo.incrementLaunchCount(app.packageName) }
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            component = ComponentName(app.packageName, app.activityName)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        }
        val launched = runCatching { appContext.startActivity(intent) }.isSuccess
        if (!launched) {
            appContext.packageManager.getLaunchIntentForPackage(app.packageName)?.let {
                it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { appContext.startActivity(it) }
            } ?: postMessage("Unable to open ${app.label}")
        }
    }

    fun requestOpenHiddenApps() {
        val sec = uiState.value.security
        val hasPinOrCred = sec.authType != AuthType.NONE ||
            (sec.hiddenPinCipher.isNotEmpty() && sec.hiddenPinIv.isNotEmpty())
        if (!hasPinOrCred) {
            _showSetupAuthPrompt.value = AuthTarget.OpenHiddenApps
            return
        }
        if (SecurityManager.isHiddenAppsSessionUnlocked()) {
            _destination.value = LauncherDestination.HiddenApps
            return
        }
        _authChallenge.value = AuthChallenge(
            target = AuthTarget.OpenHiddenApps,
            title = "Hidden Apps Vault",
            subtitle = "Enter your 4–6 digit PIN (once per unlocked session)"
        )
    }

    fun lockHiddenAppsNow() {
        SecurityManager.lockHiddenAppsSession()
        if (_destination.value == LauncherDestination.HiddenApps) {
            _destination.value = LauncherDestination.Home
        }
        postMessage("Hidden Apps locked")
    }

    fun requestOpenAppLockSettings() {
        val sec = uiState.value.security
        if (sec.authType == AuthType.NONE ||
            SecurityManager.isTemporarilyUnlocked("__applock_settings__", sec.relockTimeout)
        ) {
            _destination.value = LauncherDestination.AppLockSettings
            return
        }
        _authChallenge.value = AuthChallenge(
            target = AuthTarget.OpenAppLockSettings,
            title = "App Lock Settings",
            subtitle = "Verify identity to modify App Lock protection"
        )
    }

    fun onAuthSucceeded(target: AuthTarget) {
        _authChallenge.value = null
        when (target) {
            is AuthTarget.LaunchApp -> {
                SecurityManager.markUnlocked(target.app.packageName)
                performLaunchIntent(target.app)
            }
            AuthTarget.OpenHiddenApps -> {
                SecurityManager.unlockHiddenAppsSession()
                _destination.value = LauncherDestination.HiddenApps
            }
            AuthTarget.OpenAppLockSettings -> {
                SecurityManager.markUnlocked("__applock_settings__")
                _destination.value = LauncherDestination.AppLockSettings
            }
            is AuthTarget.ForegroundLock -> {
                SecurityManager.markUnlocked(target.packageName)
            }
        }
    }

    fun cancelAuthChallenge() {
        val target = _authChallenge.value?.target
        _authChallenge.value = null
        if (target is AuthTarget.ForegroundLock) {
            // Return to launcher home if user cancels foreground app lock
            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            runCatching { appContext.startActivity(homeIntent) }
        }
    }

    fun verifyCredential(input: String, target: AuthTarget? = _authChallenge.value?.target): Boolean {
        val sec = uiState.value.security
        return if (target == AuthTarget.OpenHiddenApps) {
            SecurityManager.verifyHiddenPin(
                inputPin = input,
                cipherBase64 = sec.hiddenPinCipher,
                ivBase64 = sec.hiddenPinIv,
                fallbackHashBase64 = sec.credentialHash,
                fallbackSaltBase64 = sec.credentialSalt
            )
        } else {
            SecurityManager.verifySecret(input, sec.credentialHash, sec.credentialSalt)
        }
    }

    fun verifyRecoveryAndResetPin(
        answerOrCode: String,
        newType: AuthType,
        newSecret: String
    ): Boolean {
        val sec = uiState.value.security
        val normalized = answerOrCode.trim().lowercase()
        val okAnswer = SecurityManager.verifySecret(normalized, sec.recoveryAnswerHash, sec.recoveryAnswerSalt)
        val okCode = SecurityManager.verifySecret(answerOrCode.trim().uppercase(), sec.backupCodeHash, sec.backupCodeSalt)
        if (!okAnswer && !okCode) return false

        val salt = SecurityManager.generateSalt()
        val hash = SecurityManager.hashSecret(newSecret, salt)
        val encryptedPin = if (newType == AuthType.PIN) SecurityManager.encryptHiddenPinVerifier(newSecret) else null
        viewModelScope.launch {
            repo.saveSecurity(
                sec.copy(
                    authType = newType,
                    credentialHash = hash,
                    credentialSalt = salt,
                    hiddenPinCipher = encryptedPin?.cipherBase64.orEmpty(),
                    hiddenPinIv = encryptedPin?.ivBase64.orEmpty()
                )
            )
            postMessage("Security PIN updated")
        }
        return true
    }

    fun openPinSetupForRecovery() {
        _authChallenge.value = null
        _showSetupAuthPrompt.value = AuthTarget.OpenHiddenApps
    }

    fun configureSecurityCredential(
        type: AuthType,
        secret: String,
        recoveryQuestion: String,
        recoveryAnswer: String,
        enableBiometric: Boolean
    ): String {
        val salt = SecurityManager.generateSalt()
        val hash = SecurityManager.hashSecret(secret, salt)
        val encryptedPin = if (type == AuthType.PIN) SecurityManager.encryptHiddenPinVerifier(secret) else null
        val ansSalt = SecurityManager.generateSalt()
        val ansHash = if (recoveryAnswer.isNotBlank()) {
            SecurityManager.hashSecret(recoveryAnswer.trim().lowercase(), ansSalt)
        } else ""
        val backupCode = SecurityManager.generateRecoveryBackupCode()
        val codeSalt = SecurityManager.generateSalt()
        val codeHash = SecurityManager.hashSecret(backupCode, codeSalt)

        val current = uiState.value.security
        viewModelScope.launch {
            repo.saveSecurity(
                current.copy(
                    authType = type,
                    credentialHash = hash,
                    credentialSalt = salt,
                    hiddenPinCipher = encryptedPin?.cipherBase64.orEmpty(),
                    hiddenPinIv = encryptedPin?.ivBase64.orEmpty(),
                    recoveryQuestion = recoveryQuestion.ifBlank { current.recoveryQuestion },
                    recoveryAnswerHash = ansHash.ifBlank { current.recoveryAnswerHash },
                    recoveryAnswerSalt = if (ansHash.isNotBlank()) ansSalt else current.recoveryAnswerSalt,
                    backupCodeHash = codeHash,
                    backupCodeSalt = codeSalt,
                    biometricEnabled = enableBiometric
                )
            )
            if (_showSetupAuthPrompt.value == AuthTarget.OpenHiddenApps) {
                SecurityManager.unlockHiddenAppsSession()
                _destination.value = LauncherDestination.HiddenApps
            }
        }
        return backupCode
    }

    fun updateSecurityConfig(transform: (SecurityConfig) -> SecurityConfig) {
        viewModelScope.launch {
            securityMutex.withLock {
                repo.saveSecurity(transform(repo.securityFlow.first()))
            }
        }
    }

    fun toggleHiddenApp(packageName: String) {
        viewModelScope.launch {
            val hiding = securityMutex.withLock {
                val sec = repo.securityFlow.first()
                val nextHidden = sec.hiddenPackages.toMutableSet()
                val isNowHidden = if (nextHidden.contains(packageName)) {
                    nextHidden.remove(packageName)
                    false
                } else {
                    nextHidden.add(packageName)
                    true
                }
                repo.saveSecurity(sec.copy(hiddenPackages = nextHidden))
                isNowHidden
            }
            if (hiding) {
                // Also remove from home pages and dock so hidden apps stay out of sight
                val cleanedPages = repo.pagesFlow.first().map { page ->
                    page.copy(items = page.items.mapNotNull { item ->
                        when (item) {
                            is HomeItem.AppShortcut -> if (item.packageName == packageName) null else item
                            is HomeItem.FolderItem -> item.copy(apps = item.apps.filterNot { it.packageName == packageName })
                        }
                    })
                }
                repo.savePages(cleanedPages)
                repo.saveDock(repo.dockFlow.first().filterNot { it.packageName == packageName })
                postMessage("App moved to Hidden Vault")
            } else {
                postMessage("App restored to App Drawer")
            }
        }
    }

    fun toggleLockedApp(packageName: String) {
        val secNow = uiState.value.security
        if (secNow.authType == AuthType.NONE) {
            _showSetupAuthPrompt.value = AuthTarget.OpenAppLockSettings
            return
        }
        viewModelScope.launch {
            securityMutex.withLock {
                val sec = repo.securityFlow.first()
                if (sec.authType == AuthType.NONE) {
                    _showSetupAuthPrompt.value = AuthTarget.OpenAppLockSettings
                    return@withLock
                }
                val next = sec.lockedPackages.toMutableSet()
                if (!next.add(packageName)) next.remove(packageName)
                repo.saveSecurity(sec.copy(lockedPackages = next))
            }
        }
    }

    // --- Home Screen, Pages, Dock, Folders ---

    fun updateSettings(transform: (LauncherSettings) -> LauncherSettings) {
        viewModelScope.launch {
            settingsMutex.withLock {
                val current = repo.settingsFlow.first()
                val updated = transform(current)
                repo.saveSettings(updated)
            }
        }
    }

    fun completeOnboarding() {
        updateSettings { it.copy(onboardingCompleted = true) }
    }

    fun addAppToHomePage(app: InstalledApp, pageIndex: Int = _currentPageIndex.value) {
        viewModelScope.launch {
            val pages = uiState.value.pages.toMutableList()
            if (pages.isEmpty()) pages.add(HomePage("page_0"))
            val safeIdx = pageIndex.coerceIn(0, pages.lastIndex)
            val page = pages[safeIdx]
            val shortcut = HomeItem.AppShortcut(UUID.randomUUID().toString(), app.packageName, app.activityName)
            pages[safeIdx] = page.copy(items = page.items + shortcut)
            repo.savePages(pages)
            postMessage("Added ${app.label} to Page ${safeIdx + 1}")
        }
    }

    fun removeHomeItem(pageIndex: Int, itemId: String) {
        viewModelScope.launch {
            val pages = uiState.value.pages.toMutableList()
            val page = pages.getOrNull(pageIndex) ?: return@launch
            pages[pageIndex] = page.copy(items = page.items.filterNot { it.id == itemId })
            repo.savePages(pages)
        }
    }

    fun moveHomeItemWithinPage(pageIndex: Int, itemId: String, delta: Int) {
        viewModelScope.launch {
            val pages = uiState.value.pages.toMutableList()
            val page = pages.getOrNull(pageIndex) ?: return@launch
            val items = page.items.toMutableList()
            val idx = items.indexOfFirst { it.id == itemId }
            if (idx == -1) return@launch
            val target = (idx + delta).coerceIn(0, items.lastIndex)
            if (target == idx) return@launch
            val removed = items.removeAt(idx)
            items.add(target, removed)
            pages[pageIndex] = page.copy(items = items)
            repo.savePages(pages)
        }
    }

    fun moveHomeItemToPage(fromPage: Int, toPage: Int, itemId: String) {
        viewModelScope.launch {
            val pages = uiState.value.pages.toMutableList()
            if (fromPage !in pages.indices || toPage !in pages.indices || fromPage == toPage) return@launch
            val src = pages[fromPage]
            val item = src.items.firstOrNull { it.id == itemId } ?: return@launch
            pages[fromPage] = src.copy(items = src.items.filterNot { it.id == itemId })
            pages[toPage] = pages[toPage].copy(items = pages[toPage].items + item)
            repo.savePages(pages)
            postMessage("Moved to Page ${toPage + 1}")
        }
    }

    fun addHomePage() {
        viewModelScope.launch {
            val pages = uiState.value.pages.toMutableList()
            pages.add(HomePage(id = "page_${System.currentTimeMillis()}"))
            repo.savePages(pages)
            _currentPageIndex.value = pages.lastIndex
        }
    }

    fun removeHomePage(pageIndex: Int) {
        viewModelScope.launch {
            val pages = uiState.value.pages.toMutableList()
            if (pages.size <= 1 || pageIndex !in pages.indices) return@launch
            pages.removeAt(pageIndex)
            repo.savePages(pages)
            val remainingWidgets = uiState.value.widgets
                .filterNot { it.pageIndex == pageIndex }
                .map { if (it.pageIndex > pageIndex) it.copy(pageIndex = it.pageIndex - 1) else it }
            repo.saveWidgets(remainingWidgets)
            _currentPageIndex.value = _currentPageIndex.value.coerceAtMost(pages.lastIndex)
        }
    }

    fun moveAppToDock(app: InstalledApp) {
        viewModelScope.launch {
            val maxDock = uiState.value.settings.dockMaxCount
            val dock = uiState.value.dock.toMutableList()
            if (dock.any { it.packageName == app.packageName }) {
                postMessage("${app.label} is already in Dock")
                return@launch
            }
            if (dock.size >= maxDock) {
                dock.removeAt(dock.lastIndex)
            }
            dock.add(HomeItem.AppShortcut(UUID.randomUUID().toString(), app.packageName, app.activityName))
            repo.saveDock(dock)
            postMessage("Pinned ${app.label} to Dock")
        }
    }

    fun removeFromDock(shortcutId: String) {
        viewModelScope.launch {
            repo.saveDock(uiState.value.dock.filterNot { it.id == shortcutId })
        }
    }

    fun moveDockItem(shortcutId: String, delta: Int) {
        viewModelScope.launch {
            val dock = uiState.value.dock.toMutableList()
            val idx = dock.indexOfFirst { it.id == shortcutId }
            if (idx == -1) return@launch
            val target = (idx + delta).coerceIn(0, dock.lastIndex)
            if (target == idx) return@launch
            val item = dock.removeAt(idx)
            dock.add(target, item)
            repo.saveDock(dock)
        }
    }

    fun createFolderFromShortcut(pageIndex: Int, shortcut: HomeItem.AppShortcut, folderName: String) {
        viewModelScope.launch {
            val pages = uiState.value.pages.toMutableList()
            val page = pages.getOrNull(pageIndex) ?: return@launch
            val folder = HomeItem.FolderItem(
                id = "folder_${UUID.randomUUID()}",
                name = folderName.ifBlank { "Folder" },
                apps = listOf(shortcut)
            )
            pages[pageIndex] = page.copy(
                items = page.items.map { if (it.id == shortcut.id) folder else it }
            )
            repo.savePages(pages)
            _openFolderId.value = folder.id
        }
    }

    fun addAppToFolder(pageIndex: Int, folderId: String, app: InstalledApp) {
        viewModelScope.launch {
            val pages = uiState.value.pages.toMutableList()
            val page = pages.getOrNull(pageIndex) ?: return@launch
            val updated = page.items.map { item ->
                if (item is HomeItem.FolderItem && item.id == folderId) {
                    if (item.apps.any { it.packageName == app.packageName }) item
                    else item.copy(apps = item.apps + HomeItem.AppShortcut(UUID.randomUUID().toString(), app.packageName, app.activityName))
                } else item
            }
            pages[pageIndex] = page.copy(items = updated)
            repo.savePages(pages)
        }
    }

    fun renameFolder(folderId: String, newName: String) {
        viewModelScope.launch {
            val pages = uiState.value.pages.map { page ->
                page.copy(items = page.items.map { item ->
                    if (item is HomeItem.FolderItem && item.id == folderId) {
                        item.copy(name = newName.ifBlank { "Folder" })
                    } else item
                })
            }
            repo.savePages(pages)
        }
    }

    fun removeAppFromFolder(folderId: String, shortcutId: String) {
        viewModelScope.launch {
            val pages = uiState.value.pages.map { page ->
                page.copy(items = page.items.mapNotNull { item ->
                    if (item is HomeItem.FolderItem && item.id == folderId) {
                        val remaining = item.apps.filterNot { it.id == shortcutId }
                        if (remaining.isEmpty()) null else item.copy(apps = remaining)
                    } else item
                })
            }
            repo.savePages(pages)
            if (pages.none { p -> p.items.any { it.id == folderId } }) {
                _openFolderId.value = null
            }
        }
    }

    // --- Custom Icons & Labels ---

    fun updateCustomIcon(config: CustomIconConfig) {
        viewModelScope.launch {
            val next = uiState.value.customIcons.toMutableMap()
            next[config.packageName] = config
            repo.saveCustomIcons(next)
        }
    }

    fun importCustomIconImage(packageName: String, uri: Uri) {
        viewModelScope.launch {
            val path = AppIconCache.saveCustomIconFromUri(appContext, packageName, uri)
            if (path != null) {
                val existing = uiState.value.customIcons[packageName] ?: CustomIconConfig(packageName)
                updateCustomIcon(existing.copy(customImagePath = path, emoji = null))
                postMessage("Custom icon image applied")
            } else {
                postMessage("Could not load selected image")
            }
        }
    }

    fun restoreOriginalIcon(packageName: String) {
        viewModelScope.launch {
            val next = uiState.value.customIcons.toMutableMap()
            next.remove(packageName)
            repo.saveCustomIcons(next)
            AppIconCache.invalidate("pkg:$packageName")
            postMessage("Restored original icon & label")
        }
    }

    fun restoreAllOriginalIcons() {
        viewModelScope.launch {
            repo.saveCustomIcons(emptyMap())
            AppIconCache.trimMemory()
            postMessage("All custom icons restored")
        }
    }

    // --- Widgets ---

    fun addWidget(type: BuiltInWidgetType, pageIndex: Int = _currentPageIndex.value, appWidgetId: Int = -1) {
        viewModelScope.launch {
            val safePage = widgetsMutex.withLock {
                val current = repo.widgetsFlow.first()
                val maxPage = (repo.pagesFlow.first().lastIndex).coerceAtLeast(0)
                val targetPage = pageIndex.coerceIn(0, maxPage)
                val widget = WidgetPlacement(
                    id = "widget_${UUID.randomUUID()}",
                    pageIndex = targetPage,
                    type = type,
                    colSpan = type.defaultCols,
                    rowSpan = type.defaultRows,
                    appWidgetId = appWidgetId
                )
                repo.saveWidgets(current + widget)
                targetPage
            }
            postMessage("Added ${type.label} to Page ${safePage + 1}")
        }
    }

    fun removeWidget(widgetId: String, onDeleteAppWidgetId: (Int) -> Unit = {}) {
        viewModelScope.launch {
            widgetsMutex.withLock {
                val current = repo.widgetsFlow.first()
                val target = current.firstOrNull { it.id == widgetId }
                if (target != null && target.appWidgetId > 0) {
                    onDeleteAppWidgetId(target.appWidgetId)
                }
                repo.saveWidgets(current.filterNot { it.id == widgetId })
            }
        }
    }

    fun resizeWidget(widgetId: String, colSpan: Int, rowSpan: Int) {
        viewModelScope.launch {
            widgetsMutex.withLock {
                val current = repo.widgetsFlow.first()
                val next = current.map {
                    if (it.id == widgetId) it.copy(colSpan = colSpan.coerceIn(2, 4), rowSpan = rowSpan.coerceIn(1, 4))
                    else it
                }
                repo.saveWidgets(next)
            }
        }
    }

    fun moveWidgetToPage(widgetId: String, newPageIndex: Int) {
        viewModelScope.launch {
            widgetsMutex.withLock {
                val current = repo.widgetsFlow.first()
                val maxPage = repo.pagesFlow.first().lastIndex.coerceAtLeast(0)
                val safe = newPageIndex.coerceIn(0, maxPage)
                val next = current.map {
                    if (it.id == widgetId) it.copy(pageIndex = safe) else it
                }
                repo.saveWidgets(next)
            }
        }
    }

    fun moveWidgetWithinPage(widgetId: String, delta: Int) {
        viewModelScope.launch {
            widgetsMutex.withLock {
                val all = repo.widgetsFlow.first()
                val target = all.firstOrNull { it.id == widgetId } ?: return@withLock
                val samePage = all.filter { it.pageIndex == target.pageIndex }.toMutableList()
                val idx = samePage.indexOfFirst { it.id == widgetId }
                if (idx == -1) return@withLock
                val dest = (idx + delta).coerceIn(0, samePage.lastIndex)
                if (dest == idx) return@withLock
                val item = samePage.removeAt(idx)
                samePage.add(dest, item)
                val reassembled = mutableListOf<WidgetPlacement>()
                var replaced = false
                for (w in all) {
                    if (w.pageIndex == target.pageIndex) {
                        if (!replaced) {
                            reassembled.addAll(samePage)
                            replaced = true
                        }
                    } else {
                        reassembled.add(w)
                    }
                }
                repo.saveWidgets(reassembled)
            }
        }
    }

    fun updateWidgetNote(widgetId: String, note: String) {
        viewModelScope.launch {
            widgetsMutex.withLock {
                val next = repo.widgetsFlow.first().map {
                    if (it.id == widgetId) it.copy(customNote = note) else it
                }
                repo.saveWidgets(next)
            }
        }
    }

    // --- Icon Packs, Categories & Theme Studio ---

    fun selectExternalIconPack(packPackageName: String?) {
        updateSettings { it.copy(externalIconPackPackage = packPackageName) }
        AppIconCache.trimMemory()
        postMessage(
            if (packPackageName == null) "Restored built-in / original app icons"
            else "Applied external icon pack"
        )
    }

    fun createCustomCategory(name: String) {
        val clean = name.trim()
        if (clean.isBlank()) return
        val newCat = CustomCategory(id = "cat_${UUID.randomUUID().toString().take(8)}", name = clean)
        updateSettings { it.copy(customCategories = it.customCategories + newCat) }
        postMessage("Created category '$clean'")
    }

    fun renameCustomCategory(id: String, newName: String) {
        val clean = newName.trim()
        if (clean.isBlank()) return
        updateSettings { s ->
            s.copy(customCategories = s.customCategories.map { if (it.id == id) it.copy(name = clean) else it })
        }
    }

    fun deleteCustomCategory(id: String) {
        updateSettings { s ->
            s.copy(
                customCategories = s.customCategories.filterNot { it.id == id },
                appCategoryOverrides = s.appCategoryOverrides.filterValues { it != id }
            )
        }
    }

    fun assignAppCategory(packageName: String, categoryKey: String?) {
        updateSettings { s ->
            val next = s.appCategoryOverrides.toMutableMap()
            if (categoryKey.isNullOrBlank()) next.remove(packageName) else next[packageName] = categoryKey
            s.copy(appCategoryOverrides = next)
        }
    }

    suspend fun extractColorsFromCurrentWallpaper(): ExtractedThemePalette {
        val s = uiState.value.settings
        val activeWallpaper = (uiState.value.customWallpapers + WallpaperCatalog.builtInWallpapers)
            .firstOrNull { it.id == s.activeWallpaperId }
            ?: WallpaperCatalog.builtInWallpapers.firstOrNull()
        return WallpaperThemeExtractor.extractPaletteForWallpaper(appContext, activeWallpaper)
    }

    // --- Wallpapers ---

    fun toggleFavoriteWallpaper(id: String) {
        viewModelScope.launch {
            val set = uiState.value.favoriteWallpapers.toMutableSet()
            if (!set.add(id)) set.remove(id)
            repo.saveFavoriteWallpapers(set)
        }
    }

    fun importWallpaperUri(uri: Uri) {
        viewModelScope.launch {
            val item = WallpaperCatalog.importWallpaperFromUri(appContext, uri)
            if (item != null) {
                repo.saveCustomWallpapers(listOf(item) + uiState.value.customWallpapers)
                postMessage("Wallpaper imported to My Imports")
            } else {
                postMessage("Failed to import image")
            }
        }
    }

    fun applyWallpaper(
        item: WallpaperItem,
        target: WallpaperTarget,
        cropScale: Float,
        cropOffsetX: Float,
        cropOffsetY: Float
    ) {
        viewModelScope.launch {
            val lowRam = uiState.value.settings.batterySaverMode || uiState.value.deviceStats.isLowRamDevice
            val bmp: Bitmap? = WallpaperCatalog.renderItemToBitmap(
                context = appContext,
                item = item,
                lowRamMode = lowRam,
                cropScale = cropScale,
                cropOffsetX = cropOffsetX,
                cropOffsetY = cropOffsetY
            )
            val systemOk = if (bmp != null) {
                val res = SystemControlHelper.applyWallpaperBitmap(appContext, bmp, target)
                bmp.recycle()
                res
            } else false

            if (target != WallpaperTarget.LOCK) {
                updateSettings {
                    it.copy(
                        activeWallpaperId = item.id,
                        useSystemLiveWallpaper = false
                    )
                }
            }
            postMessage(
                if (systemOk) "Applied to ${target.label}"
                else "Set in Z-Launcher Pro (system wallpaper permission restricted)"
            )
        }
    }

    // --- Drawer Sorting & Search ---

    fun sortedDrawerApps(query: String): List<InstalledApp> {
        val state = uiState.value
        val hidden = state.security.hiddenPackages
        val visible = state.installedApps.filterNot { hidden.contains(it.packageName) }
        val filtered = if (query.isBlank()) visible else {
            val q = query.trim().lowercase()
            visible.filter { app ->
                val customLabel = state.customIcons[app.packageName]?.customLabel
                app.label.lowercase().contains(q) ||
                    (customLabel?.lowercase()?.contains(q) == true) ||
                    app.packageName.lowercase().contains(q)
            }
        }

        return when (state.settings.drawerSortMode) {
            DrawerSortMode.ALPHABETICAL -> filtered.sortedBy {
                (state.customIcons[it.packageName]?.customLabel ?: it.label).lowercase()
            }
            DrawerSortMode.RECENTLY_INSTALLED -> filtered.sortedByDescending { it.firstInstallTime }
            DrawerSortMode.FREQUENTLY_USED -> filtered.sortedByDescending { app ->
                (state.launchCounts[app.packageName] ?: 0) * 100_000L +
                    ((state.usageForegroundMillis[app.packageName] ?: 0L) / 1000L)
            }
            DrawerSortMode.CATEGORIES -> filtered.sortedWith(
                compareBy<InstalledApp> { it.category.ordinal }.thenBy { it.label.lowercase() }
            )
            DrawerSortMode.CUSTOM -> {
                val orderMap = state.customDrawerOrder.withIndex().associate { it.value to it.index }
                filtered.sortedBy { orderMap[it.packageName] ?: Int.MAX_VALUE }
            }
        }
    }

    fun moveCustomDrawerApp(packageName: String, delta: Int) {
        viewModelScope.launch {
            val currentList = sortedDrawerApps("").map { it.packageName }.toMutableList()
            val idx = currentList.indexOf(packageName)
            if (idx == -1) return@launch
            val target = (idx + delta).coerceIn(0, currentList.lastIndex)
            if (target == idx) return@launch
            val removed = currentList.removeAt(idx)
            currentList.add(target, removed)
            repo.saveCustomDrawerOrder(currentList)
        }
    }

    fun searchContacts(query: String) {
        viewModelScope.launch {
            if (!uiState.value.settings.contactSearchEnabled || query.isBlank()) {
                _contactResults.value = emptyList()
                return@launch
            }
            _contactResults.value = SystemControlHelper.queryContacts(appContext, query)
        }
    }

    // --- Gestures & Quick Controls ---

    fun triggerGesture(gesture: GestureType) {
        val action = uiState.value.settings.gestureMappings[gesture] ?: GestureAction.NONE
        executeGestureAction(action)
    }

    fun executeGestureAction(action: GestureAction) {
        when (action) {
            GestureAction.NONE -> Unit
            GestureAction.NOTIFICATIONS -> {
                if (!SystemControlHelper.expandNotificationShade(appContext)) {
                    postMessage("Pull down from status bar to view notifications")
                }
            }
            GestureAction.APP_DRAWER -> _destination.value = LauncherDestination.AppDrawer
            GestureAction.SEARCH -> _destination.value = LauncherDestination.AppDrawer
            GestureAction.QUICK_SETTINGS -> _destination.value = LauncherDestination.QuickControls
            GestureAction.LOCK_SCREEN -> {
                if (SystemControlHelper.lockScreen(appContext) == LockScreenResult.NEEDS_PERMISSION) {
                    _showPermissionGuideForLock.value = true
                }
            }
            GestureAction.SETTINGS -> _destination.value = LauncherDestination.SettingsDashboard
            GestureAction.HIDDEN_APPS -> requestOpenHiddenApps()
            GestureAction.FLASHLIGHT -> toggleFlashlight()
        }
    }

    fun toggleFlashlight() {
        val ok = SystemControlHelper.toggleFlashlight(appContext)
        _isTorchOn.value = SystemControlHelper.isTorchOn()
        if (!ok) postMessage("Flashlight not available on this device")
    }

    // --- Backup & Restore ---

    suspend fun exportBackupJson(): String = repo.exportBackupJson()

    fun validateBackupJson(json: String): BackupValidationResult = repo.validateBackupJson(json)

    fun importBackupJson(json: String) {
        viewModelScope.launch {
            val ok = repo.importBackupJson(json)
            postMessage(if (ok) "Backup restored successfully" else "Invalid backup file")
        }
    }

    fun resetLauncherToDefaults() {
        viewModelScope.launch {
            repo.resetAllSettings()
            AppIconCache.trimMemory()
            bootstrap()
            postMessage("Z-Launcher Pro reset to defaults")
        }
    }
}
