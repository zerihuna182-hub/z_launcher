package com.example.ui.components

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.view.KeyEvent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.model.BuiltInWidgetType
import com.example.model.CalendarEventItem
import com.example.model.DeviceStats
import com.example.model.WeatherInfo
import com.example.model.WidgetPlacement
import com.example.system.SystemControlHelper
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LauncherWidgetCard(
    widget: WidgetPlacement,
    deviceStats: DeviceStats,
    weather: WeatherInfo?,
    weatherCityFallback: String,
    calendarEvents: List<CalendarEventItem>,
    appWidgetHost: AppWidgetHost?,
    appWidgetManager: AppWidgetManager?,
    onSearchClick: () -> Unit,
    onRefreshWeather: () -> Unit,
    onUpdateNote: (String) -> Unit,
    onLongPressWidget: () -> Unit,
    modifier: Modifier = Modifier,
    use24HourClock: Boolean = true
) {
    val heightDp = (widget.rowSpan * 74).coerceIn(68, 280).dp
    val widthFraction = (widget.colSpan / 4f).coerceIn(0.5f, 1f)
    val surfaceColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
    val borderColor = Color.White.copy(alpha = 0.14f)

    Box(
        modifier = modifier
            .fillMaxWidth(widthFraction)
            .height(heightDp)
            .clip(RoundedCornerShape(22.dp))
            .background(surfaceColor)
            .border(1.dp, borderColor, RoundedCornerShape(22.dp))
            .combinedClickable(
                onClick = {
                    when (widget.type) {
                        BuiltInWidgetType.SEARCH -> onSearchClick()
                        BuiltInWidgetType.WEATHER -> onRefreshWeather()
                        else -> Unit
                    }
                },
                onLongClick = onLongPressWidget
            )
            .padding(14.dp)
            .testTag("widget_card_${widget.id}")
    ) {
        when (widget.type) {
            BuiltInWidgetType.CLOCK -> ClockWidgetContent(use24HourClock = use24HourClock)
            BuiltInWidgetType.WEATHER -> WeatherWidgetContent(weather, weatherCityFallback, onRefreshWeather)
            BuiltInWidgetType.CALENDAR -> CalendarWidgetContent(calendarEvents)
            BuiltInWidgetType.BATTERY -> BatteryWidgetContent(deviceStats)
            BuiltInWidgetType.MUSIC -> MusicWidgetContent()
            BuiltInWidgetType.SEARCH -> SearchWidgetContent(onSearchClick)
            BuiltInWidgetType.NOTES -> NotesWidgetContent(widget.customNote, onUpdateNote)
            BuiltInWidgetType.SYSTEM_INFO -> SystemInfoWidgetContent(deviceStats)
            BuiltInWidgetType.ANDROID_APP_WIDGET -> AndroidAppWidgetContent(
                appWidgetId = widget.appWidgetId,
                appWidgetHost = appWidgetHost,
                appWidgetManager = appWidgetManager
            )
        }
    }
}

@Composable
private fun ClockWidgetContent(use24HourClock: Boolean) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(30_000L)
        }
    }
    val timeFmt = remember(use24HourClock) {
        SimpleDateFormat(if (use24HourClock) "HH:mm" else "h:mm a", Locale.getDefault())
    }
    val dateFmt = remember { SimpleDateFormat("EEEE, MMM d", Locale.getDefault()) }

    Column(verticalArrangement = Arrangement.Center) {
        Text(
            text = timeFmt.format(Date(now)),
            style = MaterialTheme.typography.displayMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = dateFmt.format(Date(now)),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun WeatherWidgetContent(
    weather: WeatherInfo?,
    fallbackCity: String,
    onRefresh: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.WbSunny,
                contentDescription = "Weather",
                tint = Color(0xFFF59E0B),
                modifier = Modifier.size(28.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = if (weather != null) "${weather.tempCelsius}°C · ${weather.condition}" else "Tap to sync weather",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = weather?.city ?: fallbackCity,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        IconButton(onClick = onRefresh) {
            Icon(Icons.Default.Refresh, contentDescription = "Refresh weather", tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun CalendarWidgetContent(events: List<CalendarEventItem>) {
    val dateFmt = remember { SimpleDateFormat("EEE, MMM d", Locale.getDefault()) }
    val timeFmt = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.CalendarToday, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = dateFmt.format(Date()),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        if (events.isEmpty()) {
            Text(
                text = "No upcoming calendar events (grant Calendar access in Settings to show schedule)",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2
            )
        } else {
            events.take(3).forEach { ev ->
                Text(
                    text = "• ${timeFmt.format(Date(ev.startMillis))}  ${ev.title}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun BatteryWidgetContent(stats: DeviceStats) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = if (stats.isCharging) Icons.Default.BatteryChargingFull else Icons.Default.BatteryStd,
                contentDescription = "Battery",
                tint = if (stats.batteryLevel <= 20) MaterialTheme.colorScheme.error else Color(0xFF22C55E),
                modifier = Modifier.size(26.dp)
            )
            Spacer(Modifier.width(8.dp))
            Column {
                Text(
                    text = "${stats.batteryLevel}%",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (stats.isCharging) "Charging · ${stats.batteryTempC}°C" else "${stats.batteryTempC}°C",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MusicWidgetContent() {
    val context = LocalContext.current
    var isPlaying by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text("Media Controls", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text("Tap controls for active player", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
        Row {
            IconButton(onClick = { SystemControlHelper.dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS) }) {
                Icon(Icons.Default.SkipPrevious, contentDescription = "Previous track", tint = MaterialTheme.colorScheme.onSurface)
            }
            IconButton(onClick = {
                isPlaying = !isPlaying
                SystemControlHelper.dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            }) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = "Play or Pause",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = { SystemControlHelper.dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_NEXT) }) {
                Icon(Icons.Default.SkipNext, contentDescription = "Next track", tint = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun SearchWidgetContent(onSearchClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSearchClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Search, contentDescription = "Search", tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(12.dp))
        Text(
            text = "Search apps, contacts, or web...",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun NotesWidgetContent(note: String, onUpdateNote: (String) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    var draft by remember(note) { mutableStateOf(note) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { editing = true }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Quick Notes", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Icon(Icons.Default.Edit, contentDescription = "Edit note", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = note,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis
        )
    }

    if (editing) {
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text("Edit Quick Note") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateNote(draft)
                    editing = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editing = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SystemInfoWidgetContent(stats: DeviceStats) {
    val ramProgress = (stats.ramUsedMb.toFloat() / stats.ramTotalMb.toFloat()).coerceIn(0f, 1f)
    val storageProgress = (stats.storageUsedGb / stats.storageTotalGb).coerceIn(0f, 1f)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("System Telemetry", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            }
            Text(
                text = if (stats.isLowRamDevice) "2GB RAM Mode" else "${stats.batteryLevel}% Bat",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Column {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("RAM", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "${stats.ramUsedMb} / ${stats.ramTotalMb} MB",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { ramProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
            )
        }
        Column {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Storage", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    String.format(Locale.US, "%.1f / %.1f GB", stats.storageUsedGb, stats.storageTotalGb),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { storageProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
            )
        }
    }
}

@Composable
private fun AndroidAppWidgetContent(
    appWidgetId: Int,
    appWidgetHost: AppWidgetHost?,
    appWidgetManager: AppWidgetManager?
) {
    if (appWidgetId <= 0 || appWidgetHost == null || appWidgetManager == null) {
        Text(
            "Third-party widget slot (long-press to remove or add via Widgets)",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }
    val info = remember(appWidgetId) { appWidgetManager.getAppWidgetInfo(appWidgetId) }
    if (info == null) {
        Text(
            "Widget unavailable (long-press to remove)",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }
    AndroidView(
        factory = { ctx ->
            appWidgetHost.createView(ctx, appWidgetId, info).apply {
                setAppWidget(appWidgetId, info)
            }
        },
        modifier = Modifier.fillMaxWidth()
    )
}
