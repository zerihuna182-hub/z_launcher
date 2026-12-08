package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AccentTheme
import com.example.model.ThemeMode
import com.example.ui.LauncherUiState
import com.example.ui.LauncherViewModel
import com.example.ui.theme.buildLauncherColorScheme
import kotlinx.coroutines.launch

private data class AccentSwatch(val name: String, val hex: Long)
private data class SurfacePreset(val name: String, val bgHex: Long, val surfaceHex: Long)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeStudioScreen(
    state: LauncherUiState,
    viewModel: LauncherViewModel
) {
    BackHandler { viewModel.navigateBackHome() }
    val scope = rememberCoroutineScope()

    var draftMode by remember(state.settings.themeMode) { mutableStateOf(state.settings.themeMode) }
    var draftAccent by remember(state.settings.accentTheme) { mutableStateOf(state.settings.accentTheme) }
    var draftAccentHex by remember(state.settings.customAccentHex) { mutableLongStateOf(state.settings.customAccentHex) }
    var draftBgHex by remember(state.settings.customBackgroundHex) { mutableLongStateOf(state.settings.customBackgroundHex) }
    var draftSurfaceHex by remember(state.settings.customSurfaceHex) { mutableLongStateOf(state.settings.customSurfaceHex) }
    var draftFromWallpaper by remember(state.settings.themeUseWallpaperColors) {
        mutableStateOf(state.settings.themeUseWallpaperColors)
    }

    val previewScheme = buildLauncherColorScheme(
        themeMode = draftMode,
        accentTheme = draftAccent,
        systemDark = true,
        customAccentHex = draftAccentHex,
        customBackgroundHex = draftBgHex,
        customSurfaceHex = draftSurfaceHex
    )

    val customSwatches = remember {
        listOf(
            AccentSwatch("Cyber Cyan", 0xFF00E5FFL),
            AccentSwatch("Volt Emerald", 0xFF10B981L),
            AccentSwatch("Solar Amber", 0xFFF59E0BL),
            AccentSwatch("Royal Violet", 0xFF8B5CF6L),
            AccentSwatch("Crimson Neon", 0xFFF43F5EL),
            AccentSwatch("Electric Blue", 0xFF3B82F6L),
            AccentSwatch("Coral Peach", 0xFFFB7185L),
            AccentSwatch("Mint Teal", 0xFF2DD4BFL)
        )
    }

    val surfacePresets = remember {
        listOf(
            SurfacePreset("Obsidian Navy", 0xFF070C18L, 0xFF10192DL),
            SurfacePreset("Pure AMOLED", 0xFF000000L, 0xFF0B0E14L),
            SurfacePreset("Deep Plum", 0xFF12091CL, 0xFF1E122CL),
            SurfacePreset("Forest Slate", 0xFF061311L, 0xFF0E211EL),
            SurfacePreset("Crisp Daylight", 0xFFF4F7FBL, 0xFFFFFFFFL)
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Theme Studio") },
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
                .testTag("theme_studio_screen"),
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 84.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Live Interactive Preview Card
            item {
                Text("Live Preview", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                MaterialTheme(colorScheme = previewScheme) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = previewScheme.background,
                        tonalElevation = 6.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, previewScheme.primary.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
                            .testTag("theme_live_preview")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = if (state.settings.use24HourClock) "09:41" else "9:41 AM",
                                        fontSize = 26.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = previewScheme.onBackground
                                    )
                                    Text(
                                        text = "${draftMode.label} Preview",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = previewScheme.primary
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = previewScheme.surface
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.WbSunny,
                                            contentDescription = null,
                                            tint = previewScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("22°C", color = previewScheme.onSurface, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }

                            // Mini Search Pill
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = previewScheme.surface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Search, contentDescription = null, tint = previewScheme.primary, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Search apps...", color = previewScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                                }
                            }

                            // Mini Dock Preview
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                listOf("Phone", "Browser", "Camera", "Notes").forEachIndexed { idx, name ->
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(
                                                    if (idx % 2 == 0) previewScheme.primary.copy(alpha = 0.22f)
                                                    else previewScheme.surfaceVariant
                                                )
                                                .border(1.dp, previewScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(12.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Default.ColorLens,
                                                contentDescription = null,
                                                tint = previewScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(name, fontSize = 10.sp, color = previewScheme.onBackground)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Theme Mode Selector
            item {
                Card {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Theme Surface Mode", style = MaterialTheme.typography.titleMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ThemeMode.entries) { mode ->
                                FilterChip(
                                    selected = draftMode == mode,
                                    onClick = {
                                        draftMode = mode
                                        if (mode != ThemeMode.CUSTOM) draftFromWallpaper = false
                                    },
                                    label = { Text(mode.label) }
                                )
                            }
                        }

                        // Wallpaper Palette Extraction CTA
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val palette = viewModel.extractColorsFromCurrentWallpaper()
                                    draftMode = ThemeMode.CUSTOM
                                    draftAccentHex = palette.accentHex
                                    draftBgHex = palette.backgroundHex
                                    draftSurfaceHex = palette.surfaceHex
                                    draftFromWallpaper = true
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("extract_wallpaper_colors_button")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Extract Palette from Active Wallpaper")
                        }
                    }
                }
            }

            // Built-in Accent Palette OR Custom Studio Controls
            item {
                Card {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (draftMode != ThemeMode.CUSTOM) {
                            Text("Built-In Accent Palette", style = MaterialTheme.typography.titleMedium)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(AccentTheme.entries) { acc ->
                                    FilterChip(
                                        selected = draftAccent == acc,
                                        onClick = { draftAccent = acc },
                                        label = { Text(acc.label) }
                                    )
                                }
                            }
                        } else {
                            Text("Custom Studio Accent Color", style = MaterialTheme.typography.titleMedium)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(customSwatches) { sw ->
                                    val selected = draftAccentHex == sw.hex
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(Color(sw.hex))
                                            .border(
                                                width = if (selected) 3.dp else 1.dp,
                                                color = if (selected) Color.White else Color.White.copy(alpha = 0.25f),
                                                shape = CircleShape
                                            )
                                            .clickable {
                                                draftAccentHex = sw.hex
                                                draftFromWallpaper = false
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (selected) {
                                            Icon(Icons.Default.Check, contentDescription = sw.name, tint = Color.Black, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }

                            Text("Custom Canvas Background & Surface", style = MaterialTheme.typography.titleMedium)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(surfacePresets) { preset ->
                                    FilterChip(
                                        selected = draftBgHex == preset.bgHex && draftSurfaceHex == preset.surfaceHex,
                                        onClick = {
                                            draftBgHex = preset.bgHex
                                            draftSurfaceHex = preset.surfaceHex
                                            draftFromWallpaper = false
                                        },
                                        label = { Text(preset.name) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Apply / Cancel Buttons
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { viewModel.navigateBackHome() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            viewModel.updateSettings {
                                it.copy(
                                    themeMode = draftMode,
                                    accentTheme = draftAccent,
                                    customAccentHex = draftAccentHex,
                                    customBackgroundHex = draftBgHex,
                                    customSurfaceHex = draftSurfaceHex,
                                    themeUseWallpaperColors = draftFromWallpaper
                                )
                            }
                            viewModel.postMessage("Theme applied: ${draftMode.label}")
                            viewModel.navigateBackHome()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("apply_theme_button")
                    ) {
                        Icon(Icons.Default.Palette, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Apply Theme")
                    }
                }
            }
        }
    }
}
