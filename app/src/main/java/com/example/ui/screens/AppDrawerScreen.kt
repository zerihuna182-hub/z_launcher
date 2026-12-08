package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddToHomeScreen
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Dock
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppCategory
import com.example.model.CustomCategory
import com.example.model.DrawerSortMode
import com.example.model.DrawerThemeMode
import com.example.model.InstalledApp
import com.example.system.SystemControlHelper
import com.example.ui.LauncherDestination
import com.example.ui.LauncherUiState
import com.example.ui.LauncherViewModel
import com.example.ui.components.AppTile
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun AppDrawerScreen(
    state: LauncherUiState,
    viewModel: LauncherViewModel
) {
    BackHandler { viewModel.navigateBackHome() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()
    var searchQuery by remember { mutableStateOf("") }
    // Category key can be null (All), AppCategory.name, or CustomCategory.id
    var selectedCategoryKey by remember { mutableStateOf<String?>(null) }
    var selectedAppSheet by remember { mutableStateOf<InstalledApp?>(null) }
    var appToCategorize by remember { mutableStateOf<InstalledApp?>(null) }
    var showNewCategoryDialog by remember { mutableStateOf(false) }
    var editingCustomCategory by remember { mutableStateOf<CustomCategory?>(null) }

    // Drag-and-drop state for category assignment
    var draggingApp by remember { mutableStateOf<InstalledApp?>(null) }
    var dragRootPosition by remember { mutableStateOf(Offset.Zero) }
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    val categoryChipBounds = remember { mutableStateMapOf<String, Rect>() }
    val hoveredCategoryKey = remember(draggingApp, dragRootPosition, categoryChipBounds.size) {
        if (draggingApp == null) null
        else categoryChipBounds.entries.firstOrNull { (_, rect) -> rect.contains(dragRootPosition) }?.key
    }

    val contactsPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.updateSettings { it.copy(contactSearchEnabled = granted) }
        if (granted && searchQuery.isNotBlank()) {
            viewModel.searchContacts(searchQuery)
        }
    }

    LaunchedEffect(searchQuery, state.settings.contactSearchEnabled) {
        viewModel.searchContacts(searchQuery)
    }

    val drawerColors = when (state.settings.drawerThemeMode) {
        DrawerThemeMode.DARK -> Color(0xFF0B1120) to Color(0xFFEAF2FF)
        DrawerThemeMode.AMOLED -> Color.Black to Color.White
        DrawerThemeMode.LIGHT -> Color(0xFFF5F7FB) to Color(0xFF0E1726)
        DrawerThemeMode.TRANSPARENT -> Color(0xCC070D19) to Color.White
        DrawerThemeMode.MATCH_THEME -> MaterialTheme.colorScheme.background to MaterialTheme.colorScheme.onBackground
    }
    val bgColor = drawerColors.first
    val fgColor = drawerColors.second

    val sortedApps = remember(
        state.installedApps,
        state.security.hiddenPackages,
        state.settings.drawerSortMode,
        state.settings.appCategoryOverrides,
        state.customIcons,
        state.launchCounts,
        state.usageForegroundMillis,
        state.customDrawerOrder,
        searchQuery,
        selectedCategoryKey
    ) {
        val base = viewModel.sortedDrawerApps(searchQuery)
        if (state.settings.drawerSortMode == DrawerSortMode.CATEGORIES && selectedCategoryKey != null) {
            base.filter { app ->
                val effectiveKey = state.settings.appCategoryOverrides[app.packageName] ?: app.category.name
                effectiveKey == selectedCategoryKey
            }
        } else {
            base
        }
    }

    val letters = remember(sortedApps) {
        sortedApps.mapNotNull { it.label.firstOrNull()?.uppercaseChar() }
            .filter { it in 'A'..'Z' }
            .distinct()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { rootOrigin = it.positionInRoot() }
    ) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("app_drawer_screen")
    ) {
        // Top Search + Back + Settings
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { viewModel.navigateBackHome() },
                modifier = Modifier.testTag("drawer_back_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Home", tint = fgColor)
            }
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search apps & contacts...") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                },
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = fgColor,
                    unfocusedTextColor = fgColor,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = fgColor.copy(alpha = 0.25f)
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("drawer_search_input")
            )
            IconButton(onClick = {
                val hasPerm = context.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
                if (!hasPerm) {
                    contactsPermLauncher.launch(Manifest.permission.READ_CONTACTS)
                } else {
                    viewModel.updateSettings { it.copy(contactSearchEnabled = !it.contactSearchEnabled) }
                }
            }) {
                Icon(
                    Icons.Default.PersonSearch,
                    contentDescription = "Toggle Contact Search",
                    tint = if (state.settings.contactSearchEnabled) MaterialTheme.colorScheme.primary else fgColor.copy(alpha = 0.55f)
                )
            }
            IconButton(onClick = { viewModel.navigateTo(LauncherDestination.SettingsDashboard) }) {
                Icon(Icons.Default.Settings, contentDescription = "Settings", tint = fgColor)
            }
        }

        // Sort Mode Filter Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(DrawerSortMode.entries) { mode ->
                FilterChip(
                    selected = state.settings.drawerSortMode == mode,
                    onClick = {
                        viewModel.updateSettings { it.copy(drawerSortMode = mode) }
                    },
                    label = { Text(mode.label) }
                )
            }
        }

        // Category Sub-Chips (Smart Categories + User Custom Categories, Drag-and-Drop Drop Targets)
        if (state.settings.drawerSortMode == DrawerSortMode.CATEGORIES) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedCategoryKey == null,
                        onClick = { selectedCategoryKey = null },
                        label = { Text("All") }
                    )
                }
                items(state.settings.customCategories, key = { it.id }) { customCat ->
                    val isDropHover = hoveredCategoryKey == customCat.id
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = when {
                            isDropHover -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                            selectedCategoryKey == customCat.id -> MaterialTheme.colorScheme.primaryContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                        },
                        modifier = Modifier
                            .onGloballyPositioned { categoryChipBounds[customCat.id] = it.boundsInRoot() }
                            .border(
                                width = if (isDropHover) 2.dp else 0.dp,
                                color = if (isDropHover) MaterialTheme.colorScheme.primary else Color.Transparent,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .combinedClickable(
                                onClick = { selectedCategoryKey = customCat.id },
                                onLongClick = { editingCustomCategory = customCat }
                            )
                            .testTag("custom_cat_chip_${customCat.id}")
                    ) {
                        Text(
                            text = customCat.name,
                            style = MaterialTheme.typography.labelLarge,
                            color = fgColor,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
                items(AppCategory.entries, key = { it.name }) { cat ->
                    val isDropHover = hoveredCategoryKey == cat.name
                    FilterChip(
                        selected = selectedCategoryKey == cat.name || isDropHover,
                        onClick = { selectedCategoryKey = cat.name },
                        label = { Text(cat.label) },
                        modifier = Modifier
                            .onGloballyPositioned { categoryChipBounds[cat.name] = it.boundsInRoot() }
                            .testTag("cat_chip_${cat.name}")
                    )
                }
                item {
                    FilterChip(
                        selected = false,
                        onClick = { showNewCategoryDialog = true },
                        leadingIcon = { Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("New Category") },
                        modifier = Modifier.testTag("new_category_chip")
                    )
                }
            }
            if (draggingApp != null) {
                Text(
                    text = "Drop '${draggingApp!!.label}' onto any category above",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                )
            }
        }

        // Contact Results (when enabled & search non-blank)
        if (state.settings.contactSearchEnabled && state.contactResults.isNotEmpty()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
            ) {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    Text(
                        "Contacts",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                    )
                    state.contactResults.forEach { contact ->
                        ListItem(
                            leadingContent = { Icon(Icons.Default.Call, contentDescription = null) },
                            headlineContent = { Text(contact.name) },
                            supportingContent = { Text(contact.phone) },
                            modifier = Modifier.clickable {
                                val dial = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${contact.phone}")).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                runCatching { context.startActivity(dial) }
                            }
                        )
                    }
                }
            }
        }

        // Main App Grid + Optional A-Z Quick Index Rail
        Box(modifier = Modifier.weight(1f)) {
            val cols = state.settings.drawerColumns.coerceIn(3, 6)
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(cols),
                contentPadding = PaddingValues(
                    start = 14.dp,
                    end = if (state.settings.drawerSortMode == DrawerSortMode.ALPHABETICAL) 28.dp else 14.dp,
                    top = 8.dp,
                    bottom = 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(sortedApps, key = { "${it.packageName}/${it.activityName}" }) { app ->
                    var tileOrigin by remember { mutableStateOf(Offset.Zero) }
                    val dragMod = if (state.settings.drawerSortMode == DrawerSortMode.CATEGORIES) {
                        Modifier
                            .onGloballyPositioned { tileOrigin = it.positionInRoot() }
                            .pointerInput(app.packageName) {
                                var totalDrag = Offset.Zero
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { startOffset ->
                                        totalDrag = Offset.Zero
                                        draggingApp = app
                                        dragRootPosition = tileOrigin + startOffset
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        totalDrag += dragAmount
                                        dragRootPosition += dragAmount
                                    },
                                    onDragEnd = {
                                        val droppedTarget = hoveredCategoryKey
                                        val movedDist = totalDrag.getDistance()
                                        val dragged = draggingApp
                                        draggingApp = null
                                        if (droppedTarget != null && dragged != null && movedDist > 12f) {
                                            viewModel.assignAppCategory(dragged.packageName, droppedTarget)
                                            val targetName = state.settings.customCategories.firstOrNull { it.id == droppedTarget }?.name
                                                ?: runCatching { AppCategory.valueOf(droppedTarget).label }.getOrDefault(droppedTarget)
                                            viewModel.postMessage("Moved ${dragged.label} to $targetName")
                                        } else if (movedDist <= 12f) {
                                            selectedAppSheet = app
                                        }
                                    },
                                    onDragCancel = {
                                        draggingApp = null
                                    }
                                )
                            }
                    } else {
                        Modifier
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = dragMod
                    ) {
                        AppTile(
                            packageName = app.packageName,
                            defaultLabel = app.label,
                            customConfig = state.customIcons[app.packageName],
                            iconSizeDp = state.settings.iconSizeDp,
                            textSizeSp = state.settings.textSizeSp,
                            hideAllLabels = state.settings.hideAllLabels,
                            iconShape = state.settings.iconShape,
                            iconPack = state.settings.iconPack,
                            badgeCount = if (state.settings.showNotificationsBadges) {
                                state.notificationBadges[app.packageName] ?: 0
                            } else 0,
                            isLocked = state.security.lockedPackages.contains(app.packageName),
                            labelColor = fgColor,
                            activityName = app.activityName,
                            externalIconPackPackage = state.settings.externalIconPackPackage,
                            onClick = { viewModel.launchApp(app) },
                            onLongClick = { selectedAppSheet = app }
                        )
                        if (state.settings.drawerSortMode == DrawerSortMode.CUSTOM) {
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                IconButton(
                                    onClick = { viewModel.moveCustomDrawerApp(app.packageName, -1) },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(Icons.Default.ArrowUpward, contentDescription = "Move up", tint = fgColor, modifier = Modifier.size(14.dp))
                                }
                                IconButton(
                                    onClick = { viewModel.moveCustomDrawerApp(app.packageName, 1) },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(Icons.Default.ArrowDownward, contentDescription = "Move down", tint = fgColor, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                }

                if (searchQuery.isNotBlank()) {
                    item(span = { GridItemSpan(cols) }) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val url = "https://www.google.com/search?q=${Uri.encode(searchQuery)}"
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    runCatching { context.startActivity(intent) }
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Public, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(10.dp))
                                Text("Search web for \"$searchQuery\"", color = fgColor)
                            }
                        }
                    }
                }
            }

            // A-Z Fast Jump Index Rail
            if (state.settings.drawerSortMode == DrawerSortMode.ALPHABETICAL && letters.isNotEmpty() && searchQuery.isBlank()) {
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(fgColor.copy(alpha = 0.08f))
                        .padding(vertical = 4.dp, horizontal = 3.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    letters.take(22).forEach { ch ->
                        Text(
                            text = ch.toString(),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clickable {
                                    val targetIdx = sortedApps.indexOfFirst {
                                        it.label.firstOrNull()?.uppercaseChar() == ch
                                    }
                                    if (targetIdx >= 0) {
                                        scope.launch { gridState.scrollToItem(targetIdx) }
                                    }
                                }
                                .padding(vertical = 1.dp, horizontal = 4.dp)
                        )
                    }
                }
            }
        }
    }

    // Floating Drag Pill when Dragging App to a Category
    if (draggingApp != null) {
        val rel = dragRootPosition - rootOrigin
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            shadowElevation = 8.dp,
            modifier = Modifier.offset {
                IntOffset((rel.x - 60f).roundToInt(), (rel.y - 40f).roundToInt())
            }
        ) {
            Text(
                text = draggingApp!!.label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }
    }
    } // end outer Box

    // Drawer App Context Sheet
    if (selectedAppSheet != null) {
        val app = selectedAppSheet!!
        val isLocked = state.security.lockedPackages.contains(app.packageName)
        ModalBottomSheet(onDismissRequest = { selectedAppSheet = null }) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
                HorizontalDivider()
                DrawerSheetAction(Icons.Default.AddToHomeScreen, "Add to Home Screen") {
                    selectedAppSheet = null
                    viewModel.addAppToHomePage(app)
                }
                DrawerSheetAction(Icons.Default.Dock, "Pin to Dock") {
                    selectedAppSheet = null
                    viewModel.moveAppToDock(app)
                }
                DrawerSheetAction(Icons.Default.Category, "Move to Category...") {
                    selectedAppSheet = null
                    appToCategorize = app
                }
                DrawerSheetAction(Icons.Default.Palette, "Customize Icon & Label") {
                    selectedAppSheet = null
                    viewModel.openIconCustomizerFor(app.packageName)
                }
                DrawerSheetAction(Icons.Default.Lock, if (isLocked) "Remove App Lock" else "Protect with App Lock") {
                    selectedAppSheet = null
                    viewModel.toggleLockedApp(app.packageName)
                }
                DrawerSheetAction(Icons.Default.VisibilityOff, "Hide App from Drawer & Search") {
                    selectedAppSheet = null
                    viewModel.toggleHiddenApp(app.packageName)
                }
                DrawerSheetAction(Icons.Default.Info, "App Info") {
                    selectedAppSheet = null
                    SystemControlHelper.openAppInfo(context, app.packageName)
                }
                DrawerSheetAction(Icons.Default.DeleteForever, "Uninstall App") {
                    selectedAppSheet = null
                    SystemControlHelper.requestUninstallApp(context, app.packageName)
                }
            }
        }
    }

    // Create Custom Category Dialog
    if (showNewCategoryDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewCategoryDialog = false },
            title = { Text("New Custom Category") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Category Name (e.g., Study, Travel)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("new_category_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.createCustomCategory(name)
                        showNewCategoryDialog = false
                    },
                    enabled = name.isNotBlank()
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewCategoryDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Edit/Delete Custom Category Dialog
    if (editingCustomCategory != null) {
        val cat = editingCustomCategory!!
        var draft by remember(cat.id) { mutableStateOf(cat.name) }
        AlertDialog(
            onDismissRequest = { editingCustomCategory = null },
            title = { Text("Manage Category") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = { Text("Category Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.renameCustomCategory(cat.id, draft)
                    editingCustomCategory = null
                }) { Text("Save") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        if (selectedCategoryKey == cat.id) selectedCategoryKey = null
                        viewModel.deleteCustomCategory(cat.id)
                        editingCustomCategory = null
                    }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                    TextButton(onClick = { editingCustomCategory = null }) { Text("Cancel") }
                }
            }
        )
    }

    // Move App to Category Picker Dialog
    if (appToCategorize != null) {
        val app = appToCategorize!!
        AlertDialog(
            onDismissRequest = { appToCategorize = null },
            title = { Text("Category for ${app.label}") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ListItem(
                        headlineContent = { Text("Auto-Detect (${app.category.label})") },
                        modifier = Modifier.clickable {
                            viewModel.assignAppCategory(app.packageName, null)
                            appToCategorize = null
                        }
                    )
                    state.settings.customCategories.forEach { cc ->
                        ListItem(
                            headlineContent = { Text("Custom: ${cc.name}") },
                            modifier = Modifier.clickable {
                                viewModel.assignAppCategory(app.packageName, cc.id)
                                appToCategorize = null
                            }
                        )
                    }
                    AppCategory.entries.forEach { cat ->
                        ListItem(
                            headlineContent = { Text(cat.label) },
                            modifier = Modifier.clickable {
                                viewModel.assignAppCategory(app.packageName, cat.name)
                                appToCategorize = null
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { appToCategorize = null }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun DrawerSheetAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    onClick: () -> Unit
) {
    ListItem(
        leadingContent = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        headlineContent = { Text(title) },
        modifier = Modifier.clickable(onClick = onClick)
    )
}
