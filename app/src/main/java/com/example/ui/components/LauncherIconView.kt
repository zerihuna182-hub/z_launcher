package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.AppIconCache
import com.example.data.WallpaperCatalog
import com.example.model.CustomIconConfig
import com.example.model.HomeItem
import com.example.model.IconPack
import com.example.model.IconShape
import com.example.model.InstalledApp
import com.example.model.WallpaperItem
import java.io.File

fun iconShapeToCompose(shape: IconShape): Shape = when (shape) {
    IconShape.CIRCLE -> CircleShape
    IconShape.ROUNDED_SQUARE -> RoundedCornerShape(14.dp)
    IconShape.SQUIRCLE -> RoundedCornerShape(20.dp)
    IconShape.SQUARE -> RoundedCornerShape(4.dp)
    IconShape.TEARDROP -> GenericShape { size, _ ->
        val w = size.width
        val h = size.height
        moveTo(w * 0.5f, 0f)
        cubicTo(w * 0.9f, 0f, w, w * 0.25f, w, h * 0.55f)
        cubicTo(w, h * 0.85f, w * 0.8f, h, w * 0.5f, h)
        cubicTo(w * 0.2f, h, 0f, h * 0.8f, 0f, h * 0.5f)
        cubicTo(0f, h * 0.1f, w * 0.1f, 0f, w * 0.5f, 0f)
        close()
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppTile(
    packageName: String,
    defaultLabel: String,
    customConfig: CustomIconConfig?,
    iconSizeDp: Int,
    textSizeSp: Int,
    hideAllLabels: Boolean,
    iconShape: IconShape,
    iconPack: IconPack,
    badgeCount: Int,
    isLocked: Boolean,
    labelColor: Color,
    modifier: Modifier = Modifier,
    activityName: String = "",
    externalIconPackPackage: String? = null,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val context = LocalContext.current
    val customImgPath = customConfig?.customImagePath
    val iconBitmap by produceState<ImageBitmap?>(
        initialValue = AppIconCache.getCached(
            when {
                customImgPath != null -> "file:$customImgPath"
                externalIconPackPackage != null -> "pack:$externalIconPackPackage:$packageName"
                else -> "pkg:$packageName"
            }
        ),
        key1 = packageName,
        key2 = customImgPath,
        key3 = externalIconPackPackage
    ) {
        value = if (customImgPath != null) {
            AppIconCache.loadCustomIconFile(customImgPath) ?: AppIconCache.loadAppIcon(
                context = context,
                packageName = packageName,
                activityName = activityName,
                externalIconPackPackage = externalIconPackPackage
            )
        } else {
            AppIconCache.loadAppIcon(
                context = context,
                packageName = packageName,
                activityName = activityName,
                externalIconPackPackage = externalIconPackPackage
            )
        }
    }

    val shape = remember(iconShape) { iconShapeToCompose(iconShape) }
    val colorFilter = remember(iconPack) {
        when (iconPack) {
            IconPack.MONOCHROME -> ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
            IconPack.RETRO_GRID -> ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.4f) })
            else -> null
        }
    }

    val displayLabel = customConfig?.customLabel?.takeIf { it.isNotBlank() } ?: defaultLabel
    val showLabel = !hideAllLabels && (customConfig?.hideLabel != true)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(vertical = 4.dp, horizontal = 2.dp)
            .testTag("app_tile_$packageName"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size((iconSizeDp + 6).dp),
            contentAlignment = Alignment.Center
        ) {
            val packBorderColor = when (iconPack) {
                IconPack.NEON_CYBER -> MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                IconPack.GLASS_DARK -> Color.White.copy(alpha = 0.28f)
                IconPack.RETRO_GRID -> Color(0xFF10B981).copy(alpha = 0.7f)
                else -> Color.Transparent
            }
            val packBg = when (iconPack) {
                IconPack.GLASS_DARK -> Color.Black.copy(alpha = 0.35f)
                IconPack.NEON_CYBER -> Color(0xFF071324)
                IconPack.RETRO_GRID -> Color(0xFF0A1F18)
                else -> Color.Transparent
            }

            Box(
                modifier = Modifier
                    .size(iconSizeDp.dp)
                    .clip(shape)
                    .background(
                        if (customConfig?.emoji != null) Color(customConfig.emojiBgHex) else packBg
                    )
                    .then(
                        if (packBorderColor != Color.Transparent) {
                            Modifier.border(1.5.dp, packBorderColor, shape)
                        } else Modifier
                    ),
                contentAlignment = Alignment.Center
            ) {
                when {
                    customConfig?.emoji != null -> {
                        Text(
                            text = customConfig.emoji,
                            fontSize = (iconSizeDp * 0.52f).sp
                        )
                    }
                    iconBitmap != null -> {
                        Image(
                            bitmap = iconBitmap!!,
                            contentDescription = displayLabel,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = if (customImgPath != null) ContentScale.Crop else ContentScale.Fit,
                            colorFilter = colorFilter
                        )
                    }
                    else -> {
                        Icon(
                            imageVector = Icons.Default.Apps,
                            contentDescription = displayLabel,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size((iconSizeDp * 0.6f).dp)
                        )
                    }
                }
            }

            if (badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = (-1).dp, y = 1.dp)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.error),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (badgeCount > 9) "9+" else badgeCount.toString(),
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (isLocked) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
                        .border(1.dp, MaterialTheme.colorScheme.primary, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Protected app",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(10.dp)
                    )
                }
            }
        }

        if (showLabel) {
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = displayLabel,
                color = labelColor,
                fontSize = textSizeSp.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FolderTile(
    folder: HomeItem.FolderItem,
    appsByPkg: Map<String, InstalledApp>,
    iconSizeDp: Int,
    textSizeSp: Int,
    hideAllLabels: Boolean,
    iconShape: IconShape,
    labelColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val shape = remember(iconShape) { iconShapeToCompose(iconShape) }
    val previewApps = folder.apps.take(4)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 4.dp, horizontal = 2.dp)
            .testTag("folder_tile_${folder.id}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size((iconSizeDp + 6).dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(iconSizeDp.dp)
                    .clip(shape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .border(1.dp, Color.White.copy(alpha = 0.25f), shape)
                    .padding(6.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    for (row in 0 until 2) {
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            for (col in 0 until 2) {
                                val idx = row * 2 + col
                                val sub = previewApps.getOrNull(idx)
                                MiniFolderAppIcon(
                                    packageName = sub?.packageName,
                                    size = ((iconSizeDp - 16) / 2).dp
                                )
                            }
                        }
                    }
                }
            }
        }

        if (!hideAllLabels) {
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = folder.name,
                color = labelColor,
                fontSize = textSizeSp.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun MiniFolderAppIcon(packageName: String?, size: Dp) {
    if (packageName == null) {
        Box(modifier = Modifier.size(size))
        return
    }
    val context = LocalContext.current
    val bmp by produceState<ImageBitmap?>(
        initialValue = AppIconCache.getCached("pkg:$packageName"),
        key1 = packageName
    ) {
        value = AppIconCache.loadAppIcon(context, packageName, 72)
    }
    if (bmp != null) {
        Image(
            bitmap = bmp!!,
            contentDescription = null,
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(4.dp)),
            contentScale = ContentScale.Crop
        )
    } else {
        Box(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
        )
    }
}

@Composable
fun WallpaperLayer(
    wallpaper: WallpaperItem?,
    useSystemLiveWallpaper: Boolean,
    dimAlpha: Float,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        if (!useSystemLiveWallpaper && wallpaper != null) {
            when {
                wallpaper.drawableName != null -> {
                    val resId = WallpaperCatalog.drawableResFor(wallpaper.drawableName)
                    if (resId != null) {
                        Image(
                            painter = painterResource(id = resId),
                            contentDescription = wallpaper.title,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }
                }
                wallpaper.customUri != null -> {
                    AsyncImage(
                        model = File(wallpaper.customUri),
                        contentDescription = wallpaper.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
                wallpaper.proceduralId != null -> {
                    val procId = wallpaper.proceduralId
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawIntoCanvas { canvas ->
                            WallpaperCatalog.drawProceduralOnCanvas(
                                canvas.nativeCanvas,
                                procId,
                                size.width,
                                size.height
                            )
                        }
                    }
                }
            }
        }
        if (dimAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = dimAlpha))
            )
        }
    }
}
