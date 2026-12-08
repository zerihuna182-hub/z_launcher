package com.example.ui.screens

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.GestureType
import com.example.model.HomeItem
import com.example.model.InstalledApp
import com.example.model.WidgetPlacement
import com.example.system.SystemControlHelper
import com.example.ui.LauncherDestination
import com.example.ui.LauncherUiState
import com.example.ui.LauncherViewModel
import com.example.ui.components.AppTile
import com.example.ui.components.FolderTile
import com.example.ui.components.LauncherWidgetCard
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private data class HomeContextMenuTarget(
    val pageIndex: Int,
    val item: HomeItem,
    val isDock: Boolean = false
)

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: LauncherUiState,
    viewModel: LauncherViewModel,
    openFolderId: String?,
    appWidgetHost: AppWidgetHost?,
    appWidgetManager: AppWidgetManager?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appsByPkg = remember(state.installedApps) {
        state.installedApps.associateBy { it.packageName }
    }

    val pageCount = state.pages.size.coerceAtLeast(1)
    val pagerState = rememberPagerState(initialPage = state.currentPageIndex.coerceIn(0, pageCount - 1)) {
        pageCount
    }

    LaunchedEffect(pagerState.currentPage) {
        viewModel.setCurrentPage(pagerState.currentPage)
    }
    LaunchedEffect(state.currentPageIndex) {
        if (state.currentPageIndex in 0 until pageCount && pagerState.currentPage != state.currentPageIndex) {
            if (state.settings.batterySaverMode) pagerState.scrollToPage(state.currentPageIndex)
            else pagerState.animateScrollToPage(state.currentPageIndex)
        }
    }

    var contextTarget by remember { mutableStateOf<HomeContextMenuTarget?>(null) }
    var widgetContextTarget by remember { mutableStateOf<WidgetPlacement?>(null) }
    var showHomeMenuSheet by remember { mutableStateOf(false) }
    var showAddAppToFolderDialog by remember { mutableStateOf<Pair<Int, String>?>(null) }
    var lastTapTime by remember { mutableLongStateOf(0L) }

    val labelColor = Color.White

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .pointerInput(state.settings.accidentalGestureGuard, state.settings.gestureMappings) {
                val threshold = if (state.settings.accidentalGestureGuard) 95f else 48f
                awaitEachGesture {
                    val firstDown = awaitFirstDown(requireUnconsumed = false)
                    val startY = firstDown.position.y
                    val startX = firstDown.position.x
                    var maxPointers = 1
                    var totalDy = 0f
                    var totalDx = 0f
                    var pinchDetected = false
                    var moved = false

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.size > maxPointers) maxPointers = pressed.size

                        if (pressed.size >= 2) {
                            val zoom = event.calculateZoom()
                            if (zoom < 0.82f && !pinchDetected) {
                                pinchDetected = true
                                viewModel.triggerGesture(GestureType.SECRET_PINCH)
                            }
                        }

                        val primary = event.changes.firstOrNull { it.id == firstDown.id } ?: event.changes.firstOrNull()
                        if (primary != null) {
                            totalDy = primary.position.y - startY
                            totalDx = primary.position.x - startX
                            if (abs(totalDy) > 16f || abs(totalDx) > 16f) moved = true
                        }

                        if (pressed.isEmpty()) break
                    }

                    if (!pinchDetected) {
                        if (maxPointers >= 3 && (abs(totalDy) > threshold || !moved)) {
                            viewModel.triggerGesture(GestureType.THREE_FINGER_SWIPE)
                        } else if (maxPointers == 2 && abs(totalDy) > threshold) {
                            viewModel.triggerGesture(GestureType.TWO_FINGER_SWIPE)
                        } else if (maxPointers == 1 && abs(totalDy) > threshold && abs(totalDy) > abs(totalDx) * 1.3f) {
                            if (totalDy < 0) viewModel.triggerGesture(GestureType.SWIPE_UP)
                            else viewModel.triggerGesture(GestureType.SWIPE_DOWN)
                        } else if (!moved && maxPointers == 1) {
                            val now = System.currentTimeMillis()
                            if (now - lastTapTime < 280L) {
                                lastTapTime = 0L
                                viewModel.triggerGesture(GestureType.DOUBLE_TAP)
                            } else {
                                lastTapTime = now
                            }
                        }
                    }
                }
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            // Top Clock + Weather + Quick Controls Header
            if (state.settings.showClockHeader || state.settings.showWeatherHeader) {
                HomeTopHeader(
                    state = state,
                    onWeatherClick = { viewModel.refreshWeatherManually() },
                    onQuickControlsClick = { viewModel.navigateTo(LauncherDestination.QuickControls) },
                    onHomeMenuClick = { showHomeMenuSheet = true }
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    IconButton(onClick = { showHomeMenuSheet = true }) {
                        Icon(Icons.Default.Tune, contentDescription = "Home options", tint = Color.White)
                    }
                }
            }

            // Optional Search Bar
            if (state.settings.showSearchBar) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .clickable { viewModel.navigateTo(LauncherDestination.AppDrawer) }
                        .testTag("home_search_bar"),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                    tonalElevation = 4.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Search,
                                contentDescription = "Search",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = if (state.settings.contactSearchEnabled) "Search apps & contacts..." else "Search installed apps...",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { viewModel.navigateTo(LauncherDestination.SettingsDashboard) },
                            modifier = Modifier.testTag("home_settings_shortcut")
                        ) {
                            Icon(
                                Icons.Default.Settings,
                                contentDescription = "Launcher Settings",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Multi-Page Workspace
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("home_pager")
            ) { pageIndex ->
                val page = state.pages.getOrNull(pageIndex)
                val pageWidgets = state.widgets.filter { it.pageIndex == pageIndex }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Page Widgets
                    pageWidgets.forEach { widget ->
                        LauncherWidgetCard(
                            widget = widget,
                            deviceStats = state.deviceStats,
                            weather = state.weather,
                            weatherCityFallback = state.settings.weatherCity,
                            calendarEvents = state.calendarEvents,
                            appWidgetHost = appWidgetHost,
                            appWidgetManager = appWidgetManager,
                            use24HourClock = state.settings.use24HourClock,
                            onSearchClick = { viewModel.navigateTo(LauncherDestination.AppDrawer) },
                            onRefreshWeather = { viewModel.refreshWeatherManually() },
                            onUpdateNote = { text -> viewModel.updateWidgetNote(widget.id, text) },
                            onLongPressWidget = { widgetContextTarget = widget }
                        )
                    }

                    // Page App Grid & Folders
                    val items = page?.items.orEmpty()
                    val cols = state.settings.gridColumns.coerceIn(3, 6)
                    if (items.isEmpty() && pageWidgets.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            OutlinedButton(onClick = { viewModel.navigateTo(LauncherDestination.AppDrawer) }) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Add Apps from Drawer", color = Color.White)
                            }
                        }
                    } else {
                        val rows = items.chunked(cols)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            rows.forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    for (colIdx in 0 until cols) {
                                        val item = rowItems.getOrNull(colIdx)
                                        if (item == null) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        } else {
                                            when (item) {
                                                is HomeItem.AppShortcut -> {
                                                    val app = appsByPkg[item.packageName]
                                                    AppTile(
                                                        packageName = item.packageName,
                                                        defaultLabel = app?.label ?: item.packageName.substringAfterLast('.'),
                                                        customConfig = state.customIcons[item.packageName],
                                                        iconSizeDp = state.settings.iconSizeDp,
                                                        textSizeSp = state.settings.textSizeSp,
                                                        hideAllLabels = state.settings.hideAllLabels,
                                                        iconShape = state.settings.iconShape,
                                                        iconPack = state.settings.iconPack,
                                                        badgeCount = if (state.settings.showNotificationsBadges) {
                                                            state.notificationBadges[item.packageName] ?: 0
                                                        } else 0,
                                                        isLocked = state.security.lockedPackages.contains(item.packageName),
                                                        labelColor = labelColor,
                                                        modifier = Modifier.weight(1f),
                                                        activityName = item.activityName,
                                                        externalIconPackPackage = state.settings.externalIconPackPackage,
                                                        onClick = { viewModel.launchPackageByName(item.packageName) },
                                                        onLongClick = {
                                                            contextTarget = HomeContextMenuTarget(pageIndex, item, isDock = false)
                                                        }
                                                    )
                                                }
                                                is HomeItem.FolderItem -> {
                                                    FolderTile(
                                                        folder = item,
                                                        appsByPkg = appsByPkg,
                                                        iconSizeDp = state.settings.iconSizeDp,
                                                        textSizeSp = state.settings.textSizeSp,
                                                        hideAllLabels = state.settings.hideAllLabels,
                                                        iconShape = state.settings.iconShape,
                                                        labelColor = labelColor,
                                                        modifier = Modifier.weight(1f),
                                                        onClick = { viewModel.openFolder(item.id) },
                                                        onLongClick = {
                                                            contextTarget = HomeContextMenuTarget(pageIndex, item, isDock = false)
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }

            // Page Dots + App Drawer Pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { showHomeMenuSheet = true },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        Icons.Default.Tune,
                        contentDescription = "Customize Home",
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                repeat(pageCount) { idx ->
                    val selected = pagerState.currentPage == idx
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .size(if (selected) 10.dp else 7.dp)
                            .clip(CircleShape)
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary
                                else Color.White.copy(alpha = 0.4f)
                            )
                            .clickable {
                                scope.launch { pagerState.animateScrollToPage(idx) }
                            }
                    )
                }
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = { viewModel.navigateTo(LauncherDestination.AppDrawer) },
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .testTag("open_drawer_button")
                ) {
                    Icon(
                        Icons.Default.KeyboardArrowUp,
                        contentDescription = "Open App Drawer",
                        tint = Color.White
                    )
                }
            }

            // Customizable Dock
            if (state.settings.showDock && state.dock.isNotEmpty()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(26.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(26.dp))
                        .testTag("home_dock"),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        state.dock.take(state.settings.dockMaxCount).forEach { shortcut ->
                            val app = appsByPkg[shortcut.packageName]
                            AppTile(
                                packageName = shortcut.packageName,
                                defaultLabel = app?.label ?: shortcut.packageName.substringAfterLast('.'),
                                customConfig = state.customIcons[shortcut.packageName],
                                iconSizeDp = (state.settings.iconSizeDp - 4).coerceAtLeast(40),
                                textSizeSp = state.settings.textSizeSp,
                                hideAllLabels = true,
                                iconShape = state.settings.iconShape,
                                iconPack = state.settings.iconPack,
                                badgeCount = if (state.settings.showNotificationsBadges) {
                                    state.notificationBadges[shortcut.packageName] ?: 0
                                } else 0,
                                isLocked = state.security.lockedPackages.contains(shortcut.packageName),
                                labelColor = labelColor,
                                modifier = Modifier.weight(1f),
                                activityName = shortcut.activityName,
                                externalIconPackPackage = state.settings.externalIconPackPackage,
                                onClick = { viewModel.launchPackageByName(shortcut.packageName) },
                                onLongClick = {
                                    contextTarget = HomeContextMenuTarget(0, shortcut, isDock = true)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // Folder Modal Overlay
    if (openFolderId != null) {
        val folderPair = state.pages.withIndex().firstNotNullOfOrNull { (idx, p) ->
            val f = p.items.filterIsInstance<HomeItem.FolderItem>().firstOrNull { it.id == openFolderId }
            if (f != null) idx to f else null
        }
        if (folderPair != null) {
            FolderOverlayDialog(
                pageIndex = folderPair.first,
                folder = folderPair.second,
                state = state,
                appsByPkg = appsByPkg,
                onDismiss = { viewModel.openFolder(null) },
                onLaunch = { pkg ->
                    viewModel.openFolder(null)
                    viewModel.launchPackageByName(pkg)
                },
                onRename = { name -> viewModel.renameFolder(folderPair.second.id, name) },
                onRemoveFromFolder = { shortcutId ->
                    viewModel.removeAppFromFolder(folderPair.second.id, shortcutId)
                },
                onRequestAddApp = {
                    showAddAppToFolderDialog = folderPair.first to folderPair.second.id
                }
            )
        }
    }

    // Add App to Folder Picker
    if (showAddAppToFolderDialog != null) {
        val (pIdx, fId) = showAddAppToFolderDialog!!
        val visibleApps = state.installedApps.filterNot { state.security.hiddenPackages.contains(it.packageName) }
        AlertDialog(
            onDismissRequest = { showAddAppToFolderDialog = null },
            title = { Text("Add App to Folder") },
            text = {
                LazyColumn(modifier = Modifier.height(340.dp)) {
                    items(visibleApps, key = { it.packageName }) { app ->
                        ListItem(
                            headlineContent = { Text(app.label) },
                            modifier = Modifier.clickable {
                                viewModel.addAppToFolder(pIdx, fId, app)
                                showAddAppToFolderDialog = null
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddAppToFolderDialog = null }) { Text("Done") }
            }
        )
    }

    // Long-press Home App / Folder Menu Sheet
    if (contextTarget != null) {
        val target = contextTarget!!
        ModalBottomSheet(onDismissRequest = { contextTarget = null }) {
            when (val item = target.item) {
                is HomeItem.AppShortcut -> {
                    val app = appsByPkg[item.packageName]
                    val label = state.customIcons[item.packageName]?.customLabel ?: app?.label ?: item.packageName
                    val isLocked = state.security.lockedPackages.contains(item.packageName)
                    Column(modifier = Modifier.padding(bottom = 24.dp)) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                        )
                        HorizontalDivider()
                        SheetActionItem(Icons.Default.Palette, "Customize Icon & Label") {
                            contextTarget = null
                            viewModel.openIconCustomizerFor(item.packageName)
                        }
                        if (!target.isDock) {
                            SheetActionItem(Icons.Default.CreateNewFolder, "Convert to Folder") {
                                contextTarget = null
                                viewModel.createFolderFromShortcut(target.pageIndex, item, "Folder")
                            }
                            if (app != null) {
                                SheetActionItem(Icons.Default.Apps, "Pin to Dock") {
                                    contextTarget = null
                                    viewModel.moveAppToDock(app)
                                }
                            }
                            SheetActionItem(Icons.Default.Edit, "Move Earlier / Later") {
                                contextTarget = null
                                viewModel.moveHomeItemWithinPage(target.pageIndex, item.id, -1)
                            }
                            if (state.pages.size > 1) {
                                val nextPage = (target.pageIndex + 1) % state.pages.size
                                SheetActionItem(Icons.Default.Edit, "Move to Page ${nextPage + 1}") {
                                    contextTarget = null
                                    viewModel.moveHomeItemToPage(target.pageIndex, nextPage, item.id)
                                }
                            }
                        } else {
                            SheetActionItem(Icons.Default.Edit, "Move Left in Dock") {
                                contextTarget = null
                                viewModel.moveDockItem(item.id, -1)
                            }
                        }
                        SheetActionItem(
                            Icons.Default.Lock,
                            if (isLocked) "Remove App Lock" else "Lock with App Lock"
                        ) {
                            contextTarget = null
                            viewModel.toggleLockedApp(item.packageName)
                        }
                        SheetActionItem(Icons.Default.VisibilityOff, "Hide App") {
                            contextTarget = null
                            viewModel.toggleHiddenApp(item.packageName)
                        }
                        SheetActionItem(Icons.Default.Info, "App Info") {
                            contextTarget = null
                            SystemControlHelper.openAppInfo(context, item.packageName)
                        }
                        SheetActionItem(Icons.Default.Delete, if (target.isDock) "Remove from Dock" else "Remove from Home") {
                            contextTarget = null
                            if (target.isDock) viewModel.removeFromDock(item.id)
                            else viewModel.removeHomeItem(target.pageIndex, item.id)
                        }
                        SheetActionItem(Icons.Default.DeleteForever, "Uninstall App") {
                            contextTarget = null
                            SystemControlHelper.requestUninstallApp(context, item.packageName)
                        }
                    }
                }
                is HomeItem.FolderItem -> {
                    Column(modifier = Modifier.padding(bottom = 24.dp)) {
                        Text(
                            text = "Folder: ${item.name}",
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                        )
                        HorizontalDivider()
                        SheetActionItem(Icons.Default.Add, "Add App to Folder") {
                            contextTarget = null
                            showAddAppToFolderDialog = target.pageIndex to item.id
                        }
                        SheetActionItem(Icons.Default.Delete, "Remove Folder") {
                            contextTarget = null
                            viewModel.removeHomeItem(target.pageIndex, item.id)
                        }
                    }
                }
            }
        }
    }

    // Long-press Widget Resize / Move / Remove Sheet
    if (widgetContextTarget != null) {
        val w = widgetContextTarget!!
        ModalBottomSheet(onDismissRequest = { widgetContextTarget = null }) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Customize ${w.type.label}", style = MaterialTheme.typography.titleLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        viewModel.resizeWidget(w.id, 4, w.rowSpan)
                        widgetContextTarget = w.copy(colSpan = 4)
                    }) { Text("Full Width") }
                    OutlinedButton(onClick = {
                        viewModel.resizeWidget(w.id, 2, w.rowSpan)
                        widgetContextTarget = w.copy(colSpan = 2)
                    }) { Text("Half Width") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        val nextH = (w.rowSpan - 1).coerceAtLeast(1)
                        viewModel.resizeWidget(w.id, w.colSpan, nextH)
                        widgetContextTarget = w.copy(rowSpan = nextH)
                    }) { Text("Shorter") }
                    OutlinedButton(onClick = {
                        val nextH = (w.rowSpan + 1).coerceAtMost(4)
                        viewModel.resizeWidget(w.id, w.colSpan, nextH)
                        widgetContextTarget = w.copy(rowSpan = nextH)
                    }) { Text("Taller") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        viewModel.moveWidgetWithinPage(w.id, -1)
                    }) { Text("Move Up") }
                    OutlinedButton(onClick = {
                        viewModel.moveWidgetWithinPage(w.id, 1)
                    }) { Text("Move Down") }
                    if (state.pages.size > 1) {
                        val nextPage = (w.pageIndex + 1) % state.pages.size
                        OutlinedButton(onClick = {
                            viewModel.moveWidgetToPage(w.id, nextPage)
                            widgetContextTarget = null
                        }) { Text("Page ${nextPage + 1}") }
                    }
                }
                TextButton(onClick = {
                    viewModel.removeWidget(w.id) { id -> appWidgetHost?.deleteAppWidgetId(id) }
                    widgetContextTarget = null
                }) {
                    Text("Remove Widget", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    // Quick Home Options Sheet
    if (showHomeMenuSheet) {
        ModalBottomSheet(onDismissRequest = { showHomeMenuSheet = false }) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Text(
                    "Home Screen Workspace",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
                HorizontalDivider()
                SheetActionItem(Icons.Default.Widgets, "Add or Manage Widgets") {
                    showHomeMenuSheet = false
                    viewModel.navigateTo(LauncherDestination.WidgetManager)
                }
                SheetActionItem(Icons.Default.Palette, "Theme Studio & Colors") {
                    showHomeMenuSheet = false
                    viewModel.navigateTo(LauncherDestination.ThemeStudio)
                }
                SheetActionItem(Icons.Default.Palette, "Wallpapers Gallery") {
                    showHomeMenuSheet = false
                    viewModel.navigateTo(LauncherDestination.WallpaperGallery)
                }
                SheetActionItem(Icons.Default.FlashlightOn, "Quick Controls & Shortcuts") {
                    showHomeMenuSheet = false
                    viewModel.navigateTo(LauncherDestination.QuickControls)
                }
                SheetActionItem(Icons.Default.Add, "Add New Home Page") {
                    showHomeMenuSheet = false
                    viewModel.addHomePage()
                }
                if (state.pages.size > 1) {
                    SheetActionItem(Icons.Default.Delete, "Remove Current Page (${pagerState.currentPage + 1})") {
                        showHomeMenuSheet = false
                        viewModel.removeHomePage(pagerState.currentPage)
                    }
                }
                SheetActionItem(Icons.Default.VisibilityOff, "Hidden Apps Vault") {
                    showHomeMenuSheet = false
                    viewModel.requestOpenHiddenApps()
                }
                SheetActionItem(Icons.Default.Settings, "Z-Launcher Pro Settings") {
                    showHomeMenuSheet = false
                    viewModel.navigateTo(LauncherDestination.SettingsDashboard)
                }
            }
        }
    }
}

@Composable
private fun HomeTopHeader(
    state: LauncherUiState,
    onWeatherClick: () -> Unit,
    onQuickControlsClick: () -> Unit,
    onHomeMenuClick: () -> Unit
) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(30_000L)
        }
    }
    val timeFmt = remember(state.settings.use24HourClock) {
        SimpleDateFormat(if (state.settings.use24HourClock) "HH:mm" else "h:mm a", Locale.getDefault())
    }
    val dateFmt = remember { SimpleDateFormat("EEE, MMM d", Locale.getDefault()) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (state.settings.showClockHeader) {
            Column {
                Text(
                    text = timeFmt.format(Date(now)),
                    style = MaterialTheme.typography.displayMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = dateFmt.format(Date(now)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.8f)
                )
            }
        } else {
            Spacer(Modifier.width(1.dp))
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.settings.showWeatherHeader) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                    modifier = Modifier.clickable(onClick = onWeatherClick)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.WbSunny,
                            contentDescription = "Weather",
                            tint = Color(0xFFF59E0B),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = state.weather?.let { "${it.tempCelsius}°C" } ?: state.settings.weatherCity,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
            IconButton(
                onClick = onQuickControlsClick,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
                    .testTag("quick_controls_button")
            ) {
                Icon(Icons.Default.Tune, contentDescription = "Quick controls", tint = MaterialTheme.colorScheme.primary)
            }
            IconButton(
                onClick = onHomeMenuClick,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
            ) {
                Icon(Icons.Default.Settings, contentDescription = "Home menu", tint = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun FolderOverlayDialog(
    pageIndex: Int,
    folder: HomeItem.FolderItem,
    state: LauncherUiState,
    appsByPkg: Map<String, InstalledApp>,
    onDismiss: () -> Unit,
    onLaunch: (String) -> Unit,
    onRename: (String) -> Unit,
    onRemoveFromFolder: (String) -> Unit,
    onRequestAddApp: () -> Unit
) {
    var editingName by remember { mutableStateOf(false) }
    var draftName by remember(folder.name) { mutableStateOf(folder.name) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            if (editingName) {
                OutlinedTextField(
                    value = draftName,
                    onValueChange = { draftName = it },
                    singleLine = true,
                    trailingIcon = {
                        TextButton(onClick = {
                            onRename(draftName)
                            editingName = false
                        }) { Text("Save") }
                    }
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(folder.name, modifier = Modifier.clickable { editingName = true })
                    Row {
                        IconButton(onClick = onRequestAddApp) {
                            Icon(Icons.Default.Add, contentDescription = "Add app to folder")
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close folder")
                        }
                    }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val chunks = folder.apps.chunked(3)
                chunks.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        row.forEach { sc ->
                            val app = appsByPkg[sc.packageName]
                            AppTile(
                                packageName = sc.packageName,
                                defaultLabel = app?.label ?: sc.packageName.substringAfterLast('.'),
                                customConfig = state.customIcons[sc.packageName],
                                iconSizeDp = 50,
                                textSizeSp = 12,
                                hideAllLabels = false,
                                iconShape = state.settings.iconShape,
                                iconPack = state.settings.iconPack,
                                badgeCount = state.notificationBadges[sc.packageName] ?: 0,
                                isLocked = state.security.lockedPackages.contains(sc.packageName),
                                labelColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                                activityName = sc.activityName,
                                externalIconPackPackage = state.settings.externalIconPackPackage,
                                onClick = { onLaunch(sc.packageName) },
                                onLongClick = { onRemoveFromFolder(sc.id) }
                            )
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                Text(
                    "Tip: Tap title to rename. Long-press an app to remove it from this folder.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun SheetActionItem(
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
