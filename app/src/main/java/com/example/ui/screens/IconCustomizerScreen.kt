package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CustomIconConfig
import com.example.model.IconPack
import com.example.model.IconShape
import com.example.model.InstalledApp
import com.example.ui.LauncherUiState
import com.example.ui.LauncherViewModel
import com.example.ui.components.AppTile

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IconCustomizerScreen(
    state: LauncherUiState,
    viewModel: LauncherViewModel,
    initialPackageName: String?
) {
    BackHandler {
        viewModel.clearSelectedIconTarget()
        viewModel.navigateBackHome()
    }

    var editingApp by remember(initialPackageName, state.installedApps) {
        mutableStateOf(
            initialPackageName?.let { pkg -> state.installedApps.firstOrNull { it.packageName == pkg } }
        )
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val target = editingApp
        if (uri != null && target != null) {
            viewModel.importCustomIconImage(target.packageName, uri)
        }
    }

    var appSearch by remember { mutableStateOf("") }
    val filteredApps = remember(state.installedApps, appSearch) {
        if (appSearch.isBlank()) state.installedApps
        else state.installedApps.filter { it.label.contains(appSearch, ignoreCase = true) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Icons & Labels") },
                navigationIcon = {
                    IconButton(onClick = {
                        viewModel.clearSelectedIconTarget()
                        viewModel.navigateBackHome()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(onClick = { viewModel.restoreAllOriginalIcons() }) {
                        Text("Reset All")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("icon_customizer_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Installed External Icon Packs", style = MaterialTheme.typography.titleMedium)
                            IconButton(onClick = { viewModel.refreshInstalledApps() }) {
                                Icon(Icons.Default.Refresh, contentDescription = "Scan for icon packs")
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = state.settings.externalIconPackPackage == null && state.settings.iconPack == IconPack.SYSTEM,
                                    onClick = {
                                        viewModel.updateSettings { it.copy(iconPack = IconPack.SYSTEM) }
                                        viewModel.selectExternalIconPack(null)
                                    },
                                    label = { Text("Original App Icons") },
                                    modifier = Modifier.testTag("preserve_original_icons_chip")
                                )
                            }
                            items(state.externalIconPacks, key = { it.packageName }) { pack ->
                                FilterChip(
                                    selected = state.settings.externalIconPackPackage == pack.packageName,
                                    onClick = { viewModel.selectExternalIconPack(pack.packageName) },
                                    label = { Text(pack.label) }
                                )
                            }
                        }
                        if (state.externalIconPacks.isEmpty()) {
                            Text(
                                text = "Supports ADW / Nova / Apex launcher icon pack APKs installed on your device.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        HorizontalDivider()
                        Text("Built-in Icon Packs", style = MaterialTheme.typography.titleMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(IconPack.entries) { pack ->
                                FilterChip(
                                    selected = state.settings.externalIconPackPackage == null && state.settings.iconPack == pack,
                                    onClick = {
                                        viewModel.updateSettings { it.copy(iconPack = pack, externalIconPackPackage = null) }
                                    },
                                    label = { Text(pack.label) }
                                )
                            }
                        }

                        HorizontalDivider()
                        Text("Icon Shape", style = MaterialTheme.typography.titleMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(IconShape.entries) { shape ->
                                FilterChip(
                                    selected = state.settings.iconShape == shape,
                                    onClick = { viewModel.updateSettings { it.copy(iconShape = shape) } },
                                    label = { Text(shape.label) }
                                )
                            }
                        }

                        HorizontalDivider()
                        Text("Icon Size: ${state.settings.iconSizeDp}dp", style = MaterialTheme.typography.labelLarge)
                        Slider(
                            value = state.settings.iconSizeDp.toFloat(),
                            onValueChange = { v -> viewModel.updateSettings { it.copy(iconSizeDp = v.toInt()) } },
                            valueRange = 40f..70f
                        )

                        Text("Label Size: ${state.settings.textSizeSp}sp", style = MaterialTheme.typography.labelLarge)
                        Slider(
                            value = state.settings.textSizeSp.toFloat(),
                            onValueChange = { v -> viewModel.updateSettings { it.copy(textSizeSp = v.toInt()) } },
                            valueRange = 9f..16f
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Hide All App Labels")
                            Switch(
                                checked = state.settings.hideAllLabels,
                                onCheckedChange = { hide -> viewModel.updateSettings { it.copy(hideAllLabels = hide) } }
                            )
                        }
                    }
                }
            }

            item {
                Text("Tap an app to customize its icon, emoji, image, or label", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = appSearch,
                    onValueChange = { appSearch = it },
                    label = { Text("Search apps") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            items(filteredApps, key = { it.packageName }) { app ->
                val cfg = state.customIcons[app.packageName]
                Card(modifier = Modifier.clickable { editingApp = app }) {
                    ListItem(
                        leadingContent = {
                            AppTile(
                                packageName = app.packageName,
                                defaultLabel = app.label,
                                customConfig = cfg,
                                iconSizeDp = 44,
                                textSizeSp = 10,
                                hideAllLabels = true,
                                iconShape = state.settings.iconShape,
                                iconPack = state.settings.iconPack,
                                badgeCount = 0,
                                isLocked = false,
                                labelColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.width(54.dp),
                                activityName = app.activityName,
                                externalIconPackPackage = state.settings.externalIconPackPackage,
                                onClick = { editingApp = app },
                                onLongClick = { editingApp = app }
                            )
                        },
                        headlineContent = { Text(cfg?.customLabel ?: app.label) },
                        supportingContent = {
                            Text(
                                when {
                                    cfg?.emoji != null -> "Emoji icon (${cfg.emoji})"
                                    cfg?.customImagePath != null -> "Custom gallery image"
                                    cfg?.customLabel != null -> "Custom label"
                                    else -> "Original icon"
                                }
                            )
                        },
                        trailingContent = {
                            if (cfg != null) {
                                IconButton(onClick = { viewModel.restoreOriginalIcon(app.packageName) }) {
                                    Icon(Icons.Default.Restore, contentDescription = "Restore original")
                                }
                            }
                        }
                    )
                }
            }
        }
    }

    if (editingApp != null) {
        val app = editingApp!!
        val existing = state.customIcons[app.packageName] ?: CustomIconConfig(app.packageName)
        AppIconEditDialog(
            app = app,
            existing = existing,
            onDismiss = { editingApp = null },
            onPickGalleryImage = {
                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onSave = { updated ->
                viewModel.updateCustomIcon(updated)
                editingApp = null
            },
            onRestore = {
                viewModel.restoreOriginalIcon(app.packageName)
                editingApp = null
            }
        )
    }
}

@Composable
private fun AppIconEditDialog(
    app: InstalledApp,
    existing: CustomIconConfig,
    onDismiss: () -> Unit,
    onPickGalleryImage: () -> Unit,
    onSave: (CustomIconConfig) -> Unit,
    onRestore: () -> Unit
) {
    var label by remember(existing) { mutableStateOf(existing.customLabel ?: app.label) }
    var hideLabel by remember(existing) { mutableStateOf(existing.hideLabel) }
    var selectedEmoji by remember(existing) { mutableStateOf(existing.emoji) }
    var emojiBg by remember(existing) { mutableLongStateOf(existing.emojiBgHex) }

    val emojiChoices = listOf("🚀", "⚡", "🔥", "💎", "🎧", "📷", "💬", "🎮", "🧭", "🛡️", "📝", "🌐")
    val bgColors = listOf(0xFF0F172AL, 0xFF004F58L, 0xFF064E3BL, 0xFF78350FL, 0xFF4C1D95L, 0xFF881337L)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Customize ${app.label}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Custom Label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Hide Label for this App")
                    Switch(checked = hideLabel, onCheckedChange = { hideLabel = it })
                }

                Text("Emoji Style Icon", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedEmoji == null,
                            onClick = { selectedEmoji = null },
                            label = { Text("None") }
                        )
                    }
                    items(emojiChoices) { em ->
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selectedEmoji == em) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .clickable { selectedEmoji = em },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(em, fontSize = 20.sp)
                        }
                    }
                }

                if (selectedEmoji != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        bgColors.forEach { hex ->
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .border(
                                        width = if (emojiBg == hex) 2.5.dp else 1.dp,
                                        color = if (emojiBg == hex) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.3f),
                                        shape = CircleShape
                                    )
                                    .clickable { emojiBg = hex }
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = onPickGalleryImage,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Image, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Pick Custom Icon from Gallery")
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    existing.copy(
                        customLabel = label.takeIf { it.isNotBlank() && it != app.label },
                        hideLabel = hideLabel,
                        emoji = selectedEmoji,
                        emojiBgHex = emojiBg,
                        customImagePath = if (selectedEmoji != null) null else existing.customImagePath
                    )
                )
            }) { Text("Apply") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onRestore) { Text("Restore") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}
