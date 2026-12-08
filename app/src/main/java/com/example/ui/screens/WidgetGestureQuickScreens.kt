package com.example.ui.screens

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.Intent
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DisplaySettings
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.BuiltInWidgetType
import com.example.model.GestureAction
import com.example.model.GestureType
import com.example.system.SystemControlHelper
import com.example.ui.LauncherUiState
import com.example.ui.LauncherViewModel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WidgetManagerScreen(
    state: LauncherUiState,
    viewModel: LauncherViewModel,
    appWidgetHost: AppWidgetHost?,
    appWidgetManager: AppWidgetManager?
) {
    BackHandler { viewModel.navigateBackHome() }
    val context = LocalContext.current
    var targetPage by remember { mutableIntStateOf(state.currentPageIndex.coerceIn(0, (state.pages.lastIndex).coerceAtLeast(0))) }
    var pendingWidgetId by remember { mutableIntStateOf(-1) }

    val configureWidgetLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK && pendingWidgetId > 0) {
            viewModel.addWidget(BuiltInWidgetType.ANDROID_APP_WIDGET, targetPage, pendingWidgetId)
        } else if (pendingWidgetId > 0) {
            appWidgetHost?.deleteAppWidgetId(pendingWidgetId)
        }
        pendingWidgetId = -1
    }

    val bindWidgetLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        val id = res.data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendingWidgetId) ?: pendingWidgetId
        if (res.resultCode == Activity.RESULT_OK && id > 0) {
            val info = appWidgetManager?.getAppWidgetInfo(id)
            if (info?.configure != null) {
                val cfgIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
                    component = info.configure
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                }
                pendingWidgetId = id
                runCatching { configureWidgetLauncher.launch(cfgIntent) }.onFailure {
                    viewModel.addWidget(BuiltInWidgetType.ANDROID_APP_WIDGET, targetPage, id)
                }
            } else {
                viewModel.addWidget(BuiltInWidgetType.ANDROID_APP_WIDGET, targetPage, id)
                pendingWidgetId = -1
            }
        } else if (id > 0) {
            appWidgetHost?.deleteAppWidgetId(id)
            pendingWidgetId = -1
        }
    }

    val pickWidgetLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        val id = res.data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1) ?: -1
        if (res.resultCode == Activity.RESULT_OK && id > 0) {
            val info = appWidgetManager?.getAppWidgetInfo(id)
            if (info?.configure != null) {
                val cfgIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
                    component = info.configure
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                }
                pendingWidgetId = id
                runCatching { configureWidgetLauncher.launch(cfgIntent) }.onFailure {
                    viewModel.addWidget(BuiltInWidgetType.ANDROID_APP_WIDGET, targetPage, id)
                }
            } else {
                viewModel.addWidget(BuiltInWidgetType.ANDROID_APP_WIDGET, targetPage, id)
            }
        } else if (id > 0) {
            appWidgetHost?.deleteAppWidgetId(id)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Widgets") },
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
                .testTag("widget_manager_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Target Home Page: Page ${targetPage + 1}", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.pages.indices.forEach { idx ->
                                OutlinedButton(onClick = { targetPage = idx }) {
                                    Text("Page ${idx + 1}")
                                }
                            }
                        }
                        if (appWidgetHost != null && appWidgetManager != null) {
                            Button(
                                onClick = {
                                    val newId = appWidgetHost.allocateAppWidgetId()
                                    pendingWidgetId = newId
                                    val pickIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_PICK).apply {
                                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, newId)
                                    }
                                    runCatching { pickWidgetLauncher.launch(pickIntent) }.onFailure {
                                        appWidgetHost.deleteAppWidgetId(newId)
                                        viewModel.postMessage("System widget picker unavailable on this device")
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Add Third-Party Android Widget")
                            }
                        }
                    }
                }
            }

            item { Text("Built-In Lightweight Widgets", style = MaterialTheme.typography.titleMedium) }
            items(BuiltInWidgetType.entries.filter { it != BuiltInWidgetType.ANDROID_APP_WIDGET }) { type ->
                Card {
                    ListItem(
                        headlineContent = { Text(type.label) },
                        supportingContent = { Text("Default size: ${type.defaultCols}×${type.defaultRows}") },
                        trailingContent = {
                            Button(onClick = { viewModel.addWidget(type, targetPage) }) {
                                Text("Add")
                            }
                        }
                    )
                }
            }

            item {
                Card {
                    ListItem(
                        headlineContent = { Text("24-Hour Clock Format") },
                        supportingContent = { Text(if (state.settings.use24HourClock) "Showing 24-hour time (14:30)" else "Showing 12-hour time (2:30 PM)") },
                        trailingContent = {
                            Switch(
                                checked = state.settings.use24HourClock,
                                onCheckedChange = { use24 -> viewModel.updateSettings { it.copy(use24HourClock = use24) } }
                            )
                        }
                    )
                }
            }

            if (state.widgets.isNotEmpty()) {
                item { Text("Active Widgets (${state.widgets.size})", style = MaterialTheme.typography.titleMedium) }
                items(state.widgets, key = { it.id }) { w ->
                    Card {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("${w.type.label} · Page ${w.pageIndex + 1} (${w.colSpan}×${w.rowSpan})", style = MaterialTheme.typography.titleMedium)
                                Row {
                                    IconButton(onClick = { viewModel.moveWidgetWithinPage(w.id, -1) }) {
                                        Icon(Icons.Default.ArrowUpward, contentDescription = "Move widget up")
                                    }
                                    IconButton(onClick = { viewModel.moveWidgetWithinPage(w.id, 1) }) {
                                        Icon(Icons.Default.ArrowDownward, contentDescription = "Move widget down")
                                    }
                                    IconButton(onClick = {
                                        viewModel.removeWidget(w.id) { id -> appWidgetHost?.deleteAppWidgetId(id) }
                                    }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Remove widget", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = {
                                    viewModel.resizeWidget(w.id, if (w.colSpan == 4) 2 else 4, w.rowSpan)
                                }) { Text("Toggle Width") }
                                OutlinedButton(onClick = {
                                    viewModel.resizeWidget(w.id, w.colSpan, (w.rowSpan % 4) + 1)
                                }) { Text("Cycle Height") }
                                if (state.pages.size > 1) {
                                    val nextPage = (w.pageIndex + 1) % state.pages.size
                                    OutlinedButton(onClick = {
                                        viewModel.moveWidgetToPage(w.id, nextPage)
                                    }) { Text("Page ${nextPage + 1}") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GestureSettingsScreen(
    state: LauncherUiState,
    viewModel: LauncherViewModel
) {
    BackHandler { viewModel.navigateBackHome() }
    val context = LocalContext.current
    val adminActive = remember(state) { SystemControlHelper.isDeviceAdminActive(context) }
    val accActive = remember(state) { SystemControlHelper.isAccessibilityLockEnabled() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Gestures & Secret Access") },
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
                .testTag("gesture_settings_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card {
                    ListItem(
                        headlineContent = { Text("Accidental Gesture Guard") },
                        supportingContent = { Text("Requires deliberate swipe distance & angle to avoid false triggers") },
                        trailingContent = {
                            Switch(
                                checked = state.settings.accidentalGestureGuard,
                                onCheckedChange = { g -> viewModel.updateSettings { it.copy(accidentalGestureGuard = g) } }
                            )
                        }
                    )
                }
            }

            items(GestureType.entries) { gesture ->
                val currentAction = state.settings.gestureMappings[gesture] ?: GestureAction.NONE
                var expanded by remember { mutableStateOf(false) }

                Card(modifier = Modifier.clickable { expanded = true }) {
                    ListItem(
                        headlineContent = { Text(gesture.label) },
                        supportingContent = { Text("${gesture.description}\nAction: ${currentAction.label}") },
                        trailingContent = {
                            TextButton(onClick = { expanded = true }) { Text("Change") }
                            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                GestureAction.entries.forEach { act ->
                                    DropdownMenuItem(
                                        text = { Text(act.label) },
                                        onClick = {
                                            expanded = false
                                            viewModel.updateSettings {
                                                val next = it.gestureMappings.toMutableMap()
                                                next[gesture] = act
                                                it.copy(gestureMappings = next)
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    )
                }
            }

            item {
                Card {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Screen Lock Permission (Double Tap)", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Enable Accessibility Lock (Android 9+, keeps biometric unlock working) or Device Admin Force-Lock (Android 8.1+).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {
                                runCatching {
                                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                }
                            }) {
                                Text(if (accActive) "Accessibility Active" else "Accessibility Settings")
                            }
                            OutlinedButton(onClick = {
                                runCatching {
                                    context.startActivity(SystemControlHelper.buildDeviceAdminPromptIntent(context).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                }
                            }) {
                                Text(if (adminActive) "Device Admin Active" else "Enable Device Admin")
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickControlsScreen(
    state: LauncherUiState,
    viewModel: LauncherViewModel
) {
    BackHandler { viewModel.navigateBackHome() }
    val context = LocalContext.current
    var brightness by remember { mutableIntStateOf(SystemControlHelper.getScreenBrightness(context)) }
    val canWriteSettings = remember(state) { Settings.System.canWrite(context) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Quick Controls & System") },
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
                .testTag("quick_controls_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { viewModel.toggleFlashlight() },
                        modifier = Modifier.weight(1f).height(56.dp)
                    ) {
                        Icon(if (state.isTorchOn) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (state.isTorchOn) "Flashlight ON" else "Flashlight OFF")
                    }
                    OutlinedButton(
                        onClick = { viewModel.executeGestureAction(com.example.model.GestureAction.LOCK_SCREEN) },
                        modifier = Modifier.weight(1f).height(56.dp)
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Lock Screen")
                    }
                }
            }

            item {
                Card {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Brightness6, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Screen Brightness (${(brightness * 100 / 255)}%)", style = MaterialTheme.typography.titleMedium)
                        }
                        Slider(
                            value = brightness.toFloat(),
                            onValueChange = { v ->
                                brightness = v.toInt()
                                if (!SystemControlHelper.setScreenBrightness(context, brightness)) {
                                    viewModel.postMessage("Grant Modify System Settings permission for direct brightness")
                                }
                            },
                            valueRange = 10f..255f
                        )
                        if (!canWriteSettings) {
                            OutlinedButton(onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                                            data = android.net.Uri.parse("package:${context.packageName}")
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                    )
                                }
                            }) { Text("Grant Brightness Control Permission") }
                        }
                    }
                }
            }

            item {
                val stats = state.deviceStats
                Card {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Device Diagnostics", style = MaterialTheme.typography.titleMedium)
                        Text("Battery: ${stats.batteryLevel}% (${if (stats.isCharging) "Charging" else "Discharging"}, ${stats.batteryTempC}°C)")
                        Text("RAM: ${stats.ramUsedMb} MB / ${stats.ramTotalMb} MB" + if (stats.isLowRamDevice) " (Low-RAM 2GB Optimization Active)" else "")
                        LinearProgressIndicator(progress = { (stats.ramUsedMb.toFloat() / stats.ramTotalMb).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                        Text(String.format(Locale.US, "Storage: %.1f GB / %.1f GB", stats.storageUsedGb, stats.storageTotalGb))
                        LinearProgressIndicator(progress = { (stats.storageUsedGb / stats.storageTotalGb).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                    }
                }
            }

            item {
                Card {
                    Column {
                        Text("Phone & System Shortcuts", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(14.dp))
                        HorizontalDivider()
                        ShortcutRow(Icons.Default.Wifi, "Wi-Fi Settings") {
                            runCatching { context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        }
                        ShortcutRow(Icons.Default.Bluetooth, "Bluetooth Settings") {
                            runCatching { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        }
                        ShortcutRow(Icons.Default.DisplaySettings, "Display Settings") {
                            runCatching { context.startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        }
                        ShortcutRow(Icons.Default.Notifications, "App Notifications & Badges") {
                            runCatching { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        }
                        ShortcutRow(Icons.Default.Home, "Default Home App") {
                            runCatching { context.startActivity(SystemControlHelper.requestDefaultLauncher(context).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        }
                        ShortcutRow(Icons.Default.Settings, "Android System Settings") {
                            runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShortcutRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, onClick: () -> Unit) {
    ListItem(
        leadingContent = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        headlineContent = { Text(title) },
        modifier = Modifier.clickable(onClick = onClick)
    )
}
