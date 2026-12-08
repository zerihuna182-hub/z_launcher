package com.example

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppIconCache
import com.example.data.WallpaperCatalog
import com.example.system.SystemControlHelper
import com.example.ui.LauncherDestination
import com.example.ui.LauncherViewModel
import com.example.ui.components.WallpaperLayer
import com.example.ui.screens.AppDrawerScreen
import com.example.ui.screens.AppLockSettingsScreen
import com.example.ui.screens.AuthChallengeOverlay
import com.example.ui.screens.GestureSettingsScreen
import com.example.ui.screens.HiddenAppsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.IconCustomizerScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.QuickControlsScreen
import com.example.ui.screens.SettingsDashboardScreen
import com.example.ui.screens.SetupSecurityCredentialDialog
import com.example.ui.screens.ThemeStudioScreen
import com.example.ui.screens.WallpaperGalleryScreen
import com.example.ui.screens.WidgetManagerScreen
import com.example.ui.theme.ZLauncherTheme
import kotlinx.coroutines.delay

class MainActivity : FragmentActivity() {

    private val viewModel: LauncherViewModel by viewModels()
    private var appWidgetHost: AppWidgetHost? = null
    private var appWidgetManager: AppWidgetManager? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        runCatching {
            appWidgetManager = AppWidgetManager.getInstance(this)
            appWidgetHost = AppWidgetHost(this, 1024)
        }

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val destination by viewModel.destination.collectAsStateWithLifecycle()
            val authChallenge by viewModel.authChallenge.collectAsStateWithLifecycle()
            val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
            val showLockPermGuide by viewModel.showPermissionGuideForLock.collectAsStateWithLifecycle()
            val setupAuthTarget by viewModel.showSetupAuthPrompt.collectAsStateWithLifecycle()
            val iconTargetPkg by viewModel.selectedIconTargetPkg.collectAsStateWithLifecycle()
            val openFolderId by viewModel.openFolderId.collectAsStateWithLifecycle()

            LaunchedEffect(statusMessage) {
                if (statusMessage != null) {
                    delay(2600L)
                    viewModel.clearMessage()
                }
            }

            ZLauncherTheme(
                themeMode = state.settings.themeMode,
                accentTheme = state.settings.accentTheme,
                customAccentHex = state.settings.customAccentHex,
                customBackgroundHex = state.settings.customBackgroundHex,
                customSurfaceHex = state.settings.customSurfaceHex
            ) {
                if (!state.settings.onboardingCompleted) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        OnboardingScreen(state = state, viewModel = viewModel)
                    }
                } else {
                    val activeWallpaper = (state.customWallpapers + WallpaperCatalog.builtInWallpapers)
                        .firstOrNull { it.id == state.settings.activeWallpaperId }
                        ?: WallpaperCatalog.builtInWallpapers.firstOrNull()

                    Box(modifier = Modifier.fillMaxSize()) {
                        WallpaperLayer(
                            wallpaper = activeWallpaper,
                            useSystemLiveWallpaper = state.settings.useSystemLiveWallpaper,
                            dimAlpha = state.settings.wallpaperDimAlpha
                        )

                        AnimatedContent(
                            targetState = destination,
                            transitionSpec = {
                                if (state.settings.batterySaverMode) {
                                    fadeIn() togetherWith fadeOut()
                                } else {
                                    fadeIn() togetherWith fadeOut()
                                }
                            },
                            label = "launcher_nav"
                        ) { dest ->
                            when (dest) {
                                LauncherDestination.Home -> HomeScreen(
                                    state = state,
                                    viewModel = viewModel,
                                    openFolderId = openFolderId,
                                    appWidgetHost = appWidgetHost,
                                    appWidgetManager = appWidgetManager
                                )
                                LauncherDestination.AppDrawer -> AppDrawerScreen(
                                    state = state,
                                    viewModel = viewModel
                                )
                                LauncherDestination.SettingsDashboard -> SettingsDashboardScreen(
                                    state = state,
                                    viewModel = viewModel
                                )
                                LauncherDestination.HiddenApps -> HiddenAppsScreen(
                                    state = state,
                                    viewModel = viewModel
                                )
                                LauncherDestination.AppLockSettings -> AppLockSettingsScreen(
                                    state = state,
                                    viewModel = viewModel
                                )
                                LauncherDestination.WallpaperGallery -> WallpaperGalleryScreen(
                                    state = state,
                                    viewModel = viewModel
                                )
                                LauncherDestination.IconCustomizer -> IconCustomizerScreen(
                                    state = state,
                                    viewModel = viewModel,
                                    initialPackageName = iconTargetPkg
                                )
                                LauncherDestination.WidgetManager -> WidgetManagerScreen(
                                    state = state,
                                    viewModel = viewModel,
                                    appWidgetHost = appWidgetHost,
                                    appWidgetManager = appWidgetManager
                                )
                                LauncherDestination.GestureSettings -> GestureSettingsScreen(
                                    state = state,
                                    viewModel = viewModel
                                )
                                LauncherDestination.QuickControls -> QuickControlsScreen(
                                    state = state,
                                    viewModel = viewModel
                                )
                                LauncherDestination.ThemeStudio -> ThemeStudioScreen(
                                    state = state,
                                    viewModel = viewModel
                                )
                            }
                        }

                        if (authChallenge != null) {
                            AuthChallengeOverlay(
                                challenge = authChallenge!!,
                                state = state,
                                viewModel = viewModel
                            )
                        }

                        if (statusMessage != null) {
                            Snackbar(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .navigationBarsPadding()
                                    .padding(16.dp)
                            ) {
                                Text(statusMessage!!)
                            }
                        }
                    }

                    if (setupAuthTarget != null) {
                        SetupSecurityCredentialDialog(
                            onDismiss = { viewModel.dismissSetupAuthPrompt() },
                            onConfigured = { type, sec, q, ans, bio ->
                                viewModel.configureSecurityCredential(type, sec, q, ans, bio)
                            }
                        )
                    }

                    if (showLockPermGuide) {
                        AlertDialog(
                            onDismissRequest = { viewModel.dismissLockPermissionGuide() },
                            title = { Text("Enable Screen Lock Permission") },
                            text = {
                                Column {
                                    Text(
                                        "To lock the screen with a double-tap gesture, enable either:\n" +
                                            "• Accessibility Service (Android 9+, preserves fingerprint unlock), or\n" +
                                            "• Device Admin Force-Lock (Android 8.1+)."
                                    )
                                }
                            },
                            confirmButton = {
                                Button(onClick = {
                                    viewModel.dismissLockPermissionGuide()
                                    runCatching {
                                        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                                    }
                                }) { Text("Accessibility") }
                            },
                            dismissButton = {
                                TextButton(onClick = {
                                    viewModel.dismissLockPermissionGuide()
                                    runCatching {
                                        startActivity(SystemControlHelper.buildDeviceAdminPromptIntent(this@MainActivity))
                                    }
                                }) { Text("Device Admin") }
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        runCatching { appWidgetHost?.startListening() }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onLauncherResumed()
    }

    override fun onStop() {
        super.onStop()
        runCatching { appWidgetHost?.stopListening() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (Intent.ACTION_MAIN == intent.action &&
            intent.hasCategory(Intent.CATEGORY_HOME)
        ) {
            viewModel.navigateBackHome()
            viewModel.setCurrentPage(0)
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_RUNNING_MODERATE) {
            AppIconCache.trimMemory()
        }
    }
}
