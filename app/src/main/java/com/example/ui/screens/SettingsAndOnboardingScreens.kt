package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.AccentTheme
import com.example.model.BackupValidationResult
import com.example.model.DrawerSortMode
import com.example.model.DrawerThemeMode
import com.example.model.ThemeMode
import com.example.system.SystemControlHelper
import com.example.ui.LauncherDestination
import com.example.ui.LauncherUiState
import com.example.ui.LauncherViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsDashboardScreen(
    state: LauncherUiState,
    viewModel: LauncherViewModel
) {
    BackHandler { viewModel.navigateBackHome() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showResetDialog by remember { mutableStateOf(false) }
    var showDefaultLauncherGuide by remember { mutableStateOf(false) }
    var expandedSection by remember { mutableStateOf<String?>(null) }
    var pendingBackupValidation by remember { mutableStateOf<BackupValidationResult?>(null) }
    var pendingBackupRaw by remember { mutableStateOf<String?>(null) }

    val defaultLauncherFlow = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshInstalledApps()
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val json = viewModel.exportBackupJson()
                val ok = runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray())
                    }
                }.isSuccess
                viewModel.postMessage(if (ok) "Layout & settings backup exported" else "Export failed")
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val text = runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull()
                if (text != null) {
                    val result = viewModel.validateBackupJson(text)
                    pendingBackupValidation = result
                    pendingBackupRaw = if (result.isValid) text else null
                } else {
                    viewModel.postMessage("Could not read backup file")
                }
            }
        }
    }

    val weatherLocLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.refreshWeatherManually()
    }

    val badgesEnabled = remember(state) { SystemControlHelper.isNotificationListenerEnabled(context) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Z-Launcher Pro Settings") },
                navigationIcon = {
                    IconButton(onClick = { viewModel.navigateBackHome() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("settings_dashboard_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Default Launcher Banner
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (state.isDefaultLauncher) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                        else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                    )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (state.isDefaultLauncher) "Default Launcher Active" else "Set as Default Launcher",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (state.isDefaultLauncher) "Home button opens Z-Launcher Pro"
                                else "Tap Set Default to make Z-Launcher Pro your home screen",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        if (!state.isDefaultLauncher) {
                            Button(onClick = {
                                runCatching {
                                    defaultLauncherFlow.launch(SystemControlHelper.requestDefaultLauncher(context))
                                }.onFailure { showDefaultLauncherGuide = true }
                            }) { Text("Set Default") }
                        } else {
                            TextButton(onClick = { showDefaultLauncherGuide = true }) { Text("Guide") }
                        }
                    }
                }
            }

            // 1. Home Screen
            item {
                SettingsCategoryCard(
                    icon = Icons.Default.Home,
                    title = "Home Screen",
                    subtitle = "${state.settings.gridColumns}×${state.settings.gridRows} grid · Dock ${if (state.settings.showDock) "On" else "Off"}",
                    expanded = expandedSection == "home",
                    onToggle = { expandedSection = if (expandedSection == "home") null else "home" }
                ) {
                    Text("Grid Columns: ${state.settings.gridColumns}")
                    Slider(
                        value = state.settings.gridColumns.toFloat(),
                        onValueChange = { v -> viewModel.updateSettings { it.copy(gridColumns = v.toInt()) } },
                        valueRange = 3f..6f,
                        steps = 2
                    )
                    Text("Grid Rows: ${state.settings.gridRows}")
                    Slider(
                        value = state.settings.gridRows.toFloat(),
                        onValueChange = { v -> viewModel.updateSettings { it.copy(gridRows = v.toInt()) } },
                        valueRange = 4f..7f,
                        steps = 2
                    )
                    ToggleSettingRow("Show Dock", state.settings.showDock) { v ->
                        viewModel.updateSettings { it.copy(showDock = v) }
                    }
                    ToggleSettingRow("Show Clock & Date Header", state.settings.showClockHeader) { v ->
                        viewModel.updateSettings { it.copy(showClockHeader = v) }
                    }
                    ToggleSettingRow("24-Hour Clock Format", state.settings.use24HourClock) { v ->
                        viewModel.updateSettings { it.copy(use24HourClock = v) }
                    }
                    ToggleSettingRow("Show Search Bar", state.settings.showSearchBar) { v ->
                        viewModel.updateSettings { it.copy(showSearchBar = v) }
                    }
                    ToggleSettingRow("Show Weather Header", state.settings.showWeatherHeader) { v ->
                        viewModel.updateSettings { it.copy(showWeatherHeader = v) }
                        if (v) weatherLocLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                    }
                    OutlinedTextField(
                        value = state.settings.weatherCity,
                        onValueChange = { c -> viewModel.updateSettings { it.copy(weatherCity = c) } },
                        label = { Text("Weather Fallback City") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // 2. App Drawer
            item {
                SettingsCategoryCard(
                    icon = Icons.Default.Apps,
                    title = "App Drawer",
                    subtitle = "${state.settings.drawerColumns} cols · ${state.settings.drawerSortMode.label} · ${state.settings.drawerThemeMode.label}",
                    expanded = expandedSection == "drawer",
                    onToggle = { expandedSection = if (expandedSection == "drawer") null else "drawer" }
                ) {
                    Text("Drawer Columns: ${state.settings.drawerColumns}")
                    Slider(
                        value = state.settings.drawerColumns.toFloat(),
                        onValueChange = { v -> viewModel.updateSettings { it.copy(drawerColumns = v.toInt()) } },
                        valueRange = 3f..6f,
                        steps = 2
                    )
                    Text("Default Sorting", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(DrawerSortMode.entries) { m ->
                            FilterChip(
                                selected = state.settings.drawerSortMode == m,
                                onClick = { viewModel.updateSettings { it.copy(drawerSortMode = m) } },
                                label = { Text(m.label) }
                            )
                        }
                    }
                    Text("Drawer Theme", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(DrawerThemeMode.entries) { m ->
                            FilterChip(
                                selected = state.settings.drawerThemeMode == m,
                                onClick = { viewModel.updateSettings { it.copy(drawerThemeMode = m) } },
                                label = { Text(m.label) }
                            )
                        }
                    }
                }
            }

            // 3. Hidden Apps
            item {
                NavSettingsRow(
                    icon = Icons.Default.VisibilityOff,
                    title = "Hidden Apps",
                    subtitle = "${state.security.hiddenPackages.size} hidden (PIN / Biometric protected)",
                    onClick = { viewModel.navigateTo(LauncherDestination.HiddenApps) }
                )
            }

            // 4. App Lock
            item {
                NavSettingsRow(
                    icon = Icons.Default.Lock,
                    title = "App Lock",
                    subtitle = "${state.security.lockedPackages.size} protected · ${state.security.relockTimeout.label}",
                    onClick = { viewModel.navigateTo(LauncherDestination.AppLockSettings) }
                )
            }

            // 5. Gestures
            item {
                NavSettingsRow(
                    icon = Icons.Default.Gesture,
                    title = "Gestures",
                    subtitle = "Swipe up/down, double-tap lock, 2 & 3-finger gestures, secret pinch",
                    onClick = { viewModel.navigateTo(LauncherDestination.GestureSettings) }
                )
            }

            // 6. Wallpapers
            item {
                NavSettingsRow(
                    icon = Icons.Default.Wallpaper,
                    title = "Wallpapers",
                    subtitle = "7 categories, 4K gallery, crop & gallery import",
                    onClick = { viewModel.navigateTo(LauncherDestination.WallpaperGallery) }
                )
            }

            // 7. Icons
            item {
                NavSettingsRow(
                    icon = Icons.Default.Palette,
                    title = "Icons",
                    subtitle = "${state.settings.iconPack.label} · ${state.settings.iconShape.label}",
                    onClick = { viewModel.navigateTo(LauncherDestination.IconCustomizer) }
                )
            }

            // 8. Widgets
            item {
                NavSettingsRow(
                    icon = Icons.Default.Widgets,
                    title = "Widgets",
                    subtitle = "${state.widgets.size} active · Built-in & 3rd-party AppWidgets",
                    onClick = { viewModel.navigateTo(LauncherDestination.WidgetManager) }
                )
            }

            // 9. Theme Studio & Quick Themes
            item {
                NavSettingsRow(
                    icon = Icons.Default.ColorLens,
                    title = "Theme Studio",
                    subtitle = "${state.settings.themeMode.label} · Live preview & wallpaper color sync",
                    onClick = { viewModel.navigateTo(LauncherDestination.ThemeStudio) }
                )
            }

            item {
                SettingsCategoryCard(
                    icon = Icons.Default.ColorLens,
                    title = "Quick Theme & Accent",
                    subtitle = "${state.settings.themeMode.label} · ${state.settings.accentTheme.label}",
                    expanded = expandedSection == "themes",
                    onToggle = { expandedSection = if (expandedSection == "themes") null else "themes" }
                ) {
                    Text("Surface Mode", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ThemeMode.entries) { m ->
                            FilterChip(
                                selected = state.settings.themeMode == m,
                                onClick = { viewModel.updateSettings { it.copy(themeMode = m) } },
                                label = { Text(m.label) }
                            )
                        }
                    }
                    Text("Accent Color Palette", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AccentTheme.entries) { a ->
                            FilterChip(
                                selected = state.settings.accentTheme == a,
                                onClick = { viewModel.updateSettings { it.copy(accentTheme = a) } },
                                label = { Text(a.label) }
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { viewModel.navigateTo(LauncherDestination.ThemeStudio) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Open Full Theme Studio")
                    }
                }
            }

            // Notifications & Performance
            item {
                Card {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Notification Badges", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    if (badgesEnabled) "Notification Access active" else "Tap to grant Notification Access for unread counts",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = state.settings.showNotificationsBadges,
                                onCheckedChange = { b ->
                                    viewModel.updateSettings { it.copy(showNotificationsBadges = b) }
                                    if (b && !badgesEnabled) {
                                        runCatching {
                                            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                        }
                                    }
                                }
                            )
                        }
                        HorizontalDivider()
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.BatterySaver, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Battery Saver & 2GB RAM Mode", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Disables animations, background weather sync, and uses low-RAM assets",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = state.settings.batterySaverMode,
                                onCheckedChange = { b -> viewModel.updateSettings { it.copy(batterySaverMode = b) } }
                            )
                        }
                    }
                }
            }

            // 10. Backup and Restore
            item {
                SettingsCategoryCard(
                    icon = Icons.Default.Backup,
                    title = "Backup and Restore",
                    subtitle = "Export/import home layout & settings JSON, or reset",
                    expanded = expandedSection == "backup",
                    onToggle = { expandedSection = if (expandedSection == "backup") null else "backup" }
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { exportBackupLauncher.launch("zlauncher_backup.json") },
                            modifier = Modifier.weight(1f)
                        ) { Text("Export Backup") }
                        OutlinedButton(
                            onClick = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier.weight(1f)
                        ) { Text("Restore Backup") }
                    }
                    TextButton(onClick = { showResetDialog = true }) {
                        Icon(Icons.Default.RestartAlt, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(6.dp))
                        Text("Reset Launcher Settings", color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            // 11. About Z-Launcher Pro
            item {
                SettingsCategoryCard(
                    icon = Icons.Default.Info,
                    title = "About Z-Launcher Pro",
                    subtitle = "v1.0 · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                    expanded = expandedSection == "about",
                    onToggle = { expandedSection = if (expandedSection == "about") null else "about" }
                ) {
                    Text("Z-Launcher Pro is a lightweight, memory-conscious home screen replacement engineered for Android 8.1+ and 2GB RAM devices.")
                    Text("• Device RAM: ${state.deviceStats.ramTotalMb} MB (${if (state.deviceStats.isLowRamDevice) "Low-RAM tuned" else "Standard"})")
                    Text("• Security: PIN/Password hashes use salted PBKDF2-HMAC-SHA256. No credentials are stored in plain text.")
                    Text("• Privacy: Zero telemetry, zero unnecessary background services.")
                }
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset Launcher Settings?") },
            text = { Text("This restores home pages, dock, widgets, custom icons, and layout preferences to defaults.") },
            confirmButton = {
                Button(onClick = {
                    showResetDialog = false
                    viewModel.resetLauncherToDefaults()
                }) { Text("Reset") }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (pendingBackupValidation != null) {
        val v = pendingBackupValidation!!
        AlertDialog(
            onDismissRequest = {
                pendingBackupValidation = null
                pendingBackupRaw = null
            },
            title = {
                Text(if (v.isValid) "Validate & Restore Backup" else "Invalid Backup File")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!v.isValid) {
                        Text(
                            text = v.errorMessage ?: "The selected file could not be validated.",
                            color = MaterialTheme.colorScheme.error
                        )
                    } else {
                        val dateStr = if (v.exportedAtMillis > 0L) {
                            SimpleDateFormat("MMM d, yyyy HH:mm", Locale.getDefault()).format(Date(v.exportedAtMillis))
                        } else "Unknown date"
                        Text("Backup Schema v${v.schemaVersion} · $dateStr")
                        Text("• Theme: ${v.themeModeLabel}")
                        Text("• Home Pages: ${v.pageCount} · Dock Apps: ${v.dockCount}")
                        Text("• Widgets: ${v.widgetCount} · Custom Icons: ${v.customIconCount}")
                        Text("• Custom Categories: ${v.customCategoryCount}")
                        if (v.hiddenAppsCount > 0 || v.lockedAppsCount > 0) {
                            Text("• Vault Lists: ${v.hiddenAppsCount} hidden, ${v.lockedAppsCount} locked")
                        }
                        v.warnings.forEach { w ->
                            Text(
                                text = "Note: $w",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            },
            confirmButton = {
                if (v.isValid && pendingBackupRaw != null) {
                    Button(
                        onClick = {
                            val raw = pendingBackupRaw!!
                            pendingBackupValidation = null
                            pendingBackupRaw = null
                            viewModel.importBackupJson(raw)
                        }
                    ) { Text("Restore Backup") }
                } else {
                    TextButton(onClick = {
                        pendingBackupValidation = null
                        pendingBackupRaw = null
                    }) { Text("Close") }
                }
            },
            dismissButton = {
                if (v.isValid) {
                    TextButton(onClick = {
                        pendingBackupValidation = null
                        pendingBackupRaw = null
                    }) { Text("Cancel") }
                }
            }
        )
    }

    if (showDefaultLauncherGuide) {
        AlertDialog(
            onDismissRequest = { showDefaultLauncherGuide = false },
            title = { Text("Set Default Launcher Guide") },
            text = {
                Text("1. Tap 'Open Home Settings' below.\n2. Select 'Default Home app' (or 'Home app').\n3. Choose Z-Launcher Pro.\n\nPressing your device Home button will now bring you straight to Z-Launcher Pro.")
            },
            confirmButton = {
                Button(onClick = {
                    showDefaultLauncherGuide = false
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }) { Text("Open Home Settings") }
            },
            dismissButton = {
                TextButton(onClick = { showDefaultLauncherGuide = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun SettingsCategoryCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    Card {
        Column {
            ListItem(
                leadingContent = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                headlineContent = { Text(title, style = MaterialTheme.typography.titleMedium) },
                supportingContent = { Text(subtitle, style = MaterialTheme.typography.bodyMedium) },
                modifier = Modifier.clickable(onClick = onToggle)
            )
            if (expanded) {
                HorizontalDivider()
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun NavSettingsRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Card(modifier = Modifier.clickable(onClick = onClick)) {
        ListItem(
            leadingContent = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            headlineContent = { Text(title, style = MaterialTheme.typography.titleMedium) },
            supportingContent = { Text(subtitle, style = MaterialTheme.typography.bodyMedium) }
        )
    }
}

@Composable
private fun ToggleSettingRow(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun OnboardingScreen(
    state: LauncherUiState,
    viewModel: LauncherViewModel
) {
    val context = LocalContext.current
    val launcherRole = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshInstalledApps()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp)
            .testTag("onboarding_screen"),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        Icon(
            Icons.Default.RocketLaunch,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(48.dp)
        )
        Text("Welcome to Z-Launcher Pro", style = MaterialTheme.typography.displayMedium)
        Text(
            "A fast, refined Android home screen crafted for 2GB RAM efficiency, deep customization, and built-in privacy.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Card {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("1. Choose Your Theme", style = MaterialTheme.typography.titleMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ThemeMode.entries) { m ->
                        FilterChip(
                            selected = state.settings.themeMode == m,
                            onClick = { viewModel.updateSettings { it.copy(themeMode = m) } },
                            label = { Text(m.label) }
                        )
                    }
                }
                ToggleSettingRow("Battery Saver & 2GB RAM Mode", state.settings.batterySaverMode) { b ->
                    viewModel.updateSettings { it.copy(batterySaverMode = b) }
                }
            }
        }

        Card {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("2. Set as Default Home Screen", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Set Z-Launcher Pro as your default launcher so pressing Home always returns here. You can also do this later in Settings.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = {
                        runCatching {
                            launcherRole.launch(SystemControlHelper.requestDefaultLauncher(context))
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (state.isDefaultLauncher) "Already Default Launcher" else "Set Z-Launcher Pro as Default")
                }
            }
        }

        Card {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("3. Gestures & Privacy Ready", style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    "Swipe up for App Drawer, swipe down for Notifications, double-tap to Lock Screen, and pinch-in for your Hidden Apps Vault.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.weight(1f))
        Button(
            onClick = { viewModel.completeOnboarding() },
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("onboarding_finish_button")
        ) {
            Text("Launch Home Screen")
        }
    }
}
