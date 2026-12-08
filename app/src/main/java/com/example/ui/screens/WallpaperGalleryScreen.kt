package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.WallpaperCatalog
import com.example.model.WallpaperCategory
import com.example.model.WallpaperItem
import com.example.model.WallpaperTarget
import com.example.ui.LauncherUiState
import com.example.ui.LauncherViewModel
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WallpaperGalleryScreen(
    state: LauncherUiState,
    viewModel: LauncherViewModel
) {
    var previewItem by remember { mutableStateOf<WallpaperItem?>(null) }

    BackHandler {
        if (previewItem != null) previewItem = null
        else viewModel.navigateBackHome()
    }

    if (previewItem != null) {
        WallpaperPreviewCropScreen(
            item = previewItem!!,
            isFavorite = state.favoriteWallpapers.contains(previewItem!!.id),
            onToggleFavorite = { viewModel.toggleFavoriteWallpaper(previewItem!!.id) },
            onBack = { previewItem = null },
            onApply = { target, scale, offX, offY ->
                viewModel.applyWallpaper(previewItem!!, target, scale, offX, offY)
                previewItem = null
            }
        )
        return
    }

    var selectedFilter by remember { mutableStateOf<String>("ALL") }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { viewModel.importWallpaperUri(it) }
    }

    val externalDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.importWallpaperUri(it) }
    }

    val allWallpapers = remember(state.customWallpapers) {
        state.customWallpapers + WallpaperCatalog.builtInWallpapers
    }

    val filtered = remember(allWallpapers, selectedFilter, state.favoriteWallpapers) {
        when (selectedFilter) {
            "ALL" -> allWallpapers
            "FAV" -> allWallpapers.filter { state.favoriteWallpapers.contains(it.id) }
            else -> {
                val cat = runCatching { WallpaperCategory.valueOf(selectedFilter) }.getOrNull()
                if (cat != null) allWallpapers.filter { it.category == cat } else allWallpapers
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Wallpapers Gallery") },
                navigationIcon = {
                    IconButton(onClick = { viewModel.navigateBackHome() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) {
                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = "Add from gallery")
                    }
                    IconButton(onClick = { externalDocLauncher.launch(arrayOf("image/*")) }) {
                        Icon(Icons.Default.FolderOpen, contentDescription = "Import external image")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("wallpaper_gallery_screen")
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Use System Wallpaper", style = MaterialTheme.typography.titleMedium)
                            Text("Show live Android system wallpaper behind home", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = state.settings.useSystemLiveWallpaper,
                            onCheckedChange = { enabled ->
                                viewModel.updateSettings { it.copy(useSystemLiveWallpaper = enabled) }
                            }
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Backdrop Dim", style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.width(10.dp))
                        Slider(
                            value = state.settings.wallpaperDimAlpha,
                            onValueChange = { a -> viewModel.updateSettings { it.copy(wallpaperDimAlpha = a) } },
                            valueRange = 0f..0.65f,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedFilter == "ALL",
                        onClick = { selectedFilter = "ALL" },
                        label = { Text("All") }
                    )
                }
                item {
                    FilterChip(
                        selected = selectedFilter == "FAV",
                        onClick = { selectedFilter = "FAV" },
                        label = { Text("Favorites") }
                    )
                }
                items(WallpaperCategory.entries) { cat ->
                    FilterChip(
                        selected = selectedFilter == cat.name,
                        onClick = { selectedFilter = cat.name },
                        label = { Text(cat.label) }
                    )
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(filtered, key = { it.id }) { item ->
                    val isSelected = state.settings.activeWallpaperId == item.id && !state.settings.useSystemLiveWallpaper
                    val isFav = state.favoriteWallpapers.contains(item.id)
                    Box(
                        modifier = Modifier
                            .aspectRatio(9f / 15f)
                            .clip(RoundedCornerShape(18.dp))
                            .border(
                                width = if (isSelected) 3.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(18.dp)
                            )
                            .clickable { previewItem = item }
                            .testTag("wallpaper_card_${item.id}")
                    ) {
                        WallpaperThumbnail(item)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            if (item.is4K) {
                                Surface(
                                    color = Color.Black.copy(alpha = 0.65f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "4K",
                                        color = Color(0xFF00E5FF),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            } else Spacer(Modifier.width(1.dp))

                            IconButton(
                                onClick = { viewModel.toggleFavoriteWallpaper(item.id) },
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.5f))
                            ) {
                                Icon(
                                    imageVector = if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    contentDescription = "Favorite wallpaper",
                                    tint = if (isFav) Color(0xFFF43F5E) else Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .background(Color.Black.copy(alpha = 0.58f))
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(item.category.label, color = Color.White.copy(alpha = 0.72f), fontSize = 10.sp)
                                }
                                if (isSelected) {
                                    Icon(Icons.Default.Check, contentDescription = "Active", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WallpaperThumbnail(item: WallpaperItem) {
    when {
        item.drawableName != null -> {
            val resId = WallpaperCatalog.drawableResFor(item.drawableName)
            if (resId != null) {
                Image(
                    painter = painterResource(id = resId),
                    contentDescription = item.title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
        }
        item.customUri != null -> {
            AsyncImage(
                model = File(item.customUri),
                contentDescription = item.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
        item.proceduralId != null -> {
            val pid = item.proceduralId
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawIntoCanvas { canvas ->
                    WallpaperCatalog.drawProceduralOnCanvas(canvas.nativeCanvas, pid, size.width, size.height)
                }
            }
        }
    }
}

@Composable
private fun WallpaperPreviewCropScreen(
    item: WallpaperItem,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onBack: () -> Unit,
    onApply: (WallpaperTarget, Float, Float, Float) -> Unit
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var showOverlayMock by remember { mutableStateOf(true) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scale = (scale * zoom).coerceIn(1f, 2.5f)
                    offsetX = (offsetX + pan.x / 600f).coerceIn(-0.6f, 0.6f)
                    offsetY = (offsetY + pan.y / 900f).coerceIn(-0.6f, 0.6f)
                }
            }
            .testTag("wallpaper_preview_screen")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offsetX * 300f,
                    translationY = offsetY * 450f
                )
        ) {
            WallpaperThumbnail(item)
        }

        if (showOverlayMock) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(top = 72.dp, start = 24.dp, end = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("09:41", color = Color.White, fontSize = 54.sp, fontWeight = FontWeight.Bold)
                Text("Preview with Home Clock", color = Color.White.copy(alpha = 0.85f))
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.55f))
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(
                    onClick = { showOverlayMock = !showOverlayMock },
                    modifier = Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.55f))
                ) {
                    Icon(Icons.Default.Visibility, contentDescription = "Toggle clock preview", tint = Color.White)
                }
                IconButton(
                    onClick = { scale = 1f; offsetX = 0f; offsetY = 0f },
                    modifier = Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.55f))
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = "Reset crop", tint = Color.White)
                }
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.55f))
                ) {
                    Icon(
                        if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = "Favorite",
                        tint = if (isFavorite) Color(0xFFF43F5E) else Color.White
                    )
                }
            }
        }

        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(16.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${item.title} · Pinch or drag to crop & position", style = MaterialTheme.typography.titleMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Zoom", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.width(8.dp))
                    Slider(value = scale, onValueChange = { scale = it }, valueRange = 1f..2.5f, modifier = Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onApply(WallpaperTarget.HOME, scale, offsetX, offsetY) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Home", maxLines = 1) }
                    OutlinedButton(
                        onClick = { onApply(WallpaperTarget.LOCK, scale, offsetX, offsetY) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Lock", maxLines = 1) }
                    Button(
                        onClick = { onApply(WallpaperTarget.BOTH, scale, offsetX, offsetY) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Both", maxLines = 1) }
                }
            }
        }
    }
}
