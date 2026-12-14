package org.vita3k.emulator.ui.vita

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import org.vita3k.emulator.data.AppInfo
import org.vita3k.emulator.data.FirmwareInstallState
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun VitaLiveAreaScreen(
    apps: List<AppInfo>,
    firmwareInstallState: FirmwareInstallState,
    autoFirmwareBusy: Boolean,
    autoFirmwareStatus: String?,
    onAppLaunch: (AppInfo) -> Unit,
    onShowAppInfo: (AppInfo) -> Unit,
    onOpenCustomConfig: (AppInfo) -> Unit,
    onDeleteApp: (AppInfo) -> Unit,
    onInstallClick: () -> Unit,
    onAutoInstallFirmware: () -> Unit,
    onOpenPkgj: () -> Unit,
    onOpenSettings: () -> Unit,
    onSwitchToClassicList: () -> Unit,
    onRefresh: () -> Unit
) {
    var selectedIndex by remember { mutableIntStateOf(0) }
    var soundEnabled by remember { mutableStateOf(VitaSoundEffects.enabled) }
    var currentTime by remember { mutableStateOf("") }
    val gridState = rememberLazyGridState()
    val columns = 4

    LaunchedEffect(Unit) {
        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        while (true) {
            currentTime = fmt.format(Date())
            delay(15_000L)
        }
    }

    LaunchedEffect(apps.size) {
        if (apps.isEmpty()) {
            selectedIndex = 0
        } else if (selectedIndex >= apps.size) {
            selectedIndex = apps.lastIndex
        }
    }

    LaunchedEffect(selectedIndex, apps.size) {
        if (apps.isNotEmpty() && selectedIndex in apps.indices) {
            gridState.animateScrollToItem(selectedIndex)
        }
    }

    SideEffect {
        VitaControllerBus.onAction = { action ->
            when (action) {
                VitaNavAction.Left -> if (apps.isNotEmpty()) {
                    selectedIndex = (selectedIndex - 1).coerceAtLeast(0)
                    VitaSoundEffects.playNavigate()
                }
                VitaNavAction.Right -> if (apps.isNotEmpty()) {
                    selectedIndex = (selectedIndex + 1).coerceAtMost(apps.lastIndex)
                    VitaSoundEffects.playNavigate()
                }
                VitaNavAction.Up -> if (apps.isNotEmpty()) {
                    selectedIndex = (selectedIndex - columns).coerceAtLeast(0)
                    VitaSoundEffects.playNavigate()
                }
                VitaNavAction.Down -> if (apps.isNotEmpty()) {
                    selectedIndex = (selectedIndex + columns).coerceAtMost(apps.lastIndex)
                    VitaSoundEffects.playNavigate()
                }
                VitaNavAction.Confirm -> {
                    apps.getOrNull(selectedIndex)?.let {
                        VitaSoundEffects.playSelect()
                        onAppLaunch(it)
                    }
                }
                VitaNavAction.Install -> {
                    VitaSoundEffects.playSelect()
                    onInstallClick()
                }
                VitaNavAction.Menu -> {
                    VitaSoundEffects.playSelect()
                    onOpenPkgj()
                }
                VitaNavAction.Settings -> {
                    VitaSoundEffects.playSelect()
                    onOpenSettings()
                }
                VitaNavAction.Back -> {
                    VitaSoundEffects.playBack()
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            VitaControllerBus.onAction = null
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "livearea_wave")
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(7500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    val focusedApp = apps.getOrNull(selectedIndex)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF041B4D),
                        Color(0xFF093B8E),
                        Color(0xFF0B58B8),
                        Color(0xFF041D4F)
                    )
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            for (layer in 0..2) {
                val base = h * (0.48f + layer * 0.14f)
                val amp = h * (0.045f + layer * 0.015f)
                val speed = wavePhase + layer * 1.3f
                val path = Path().apply {
                    moveTo(0f, base)
                    var x = 0f
                    while (x <= w) {
                        val y = base + sin((x / w) * 2.2 * PI + speed).toFloat() * amp
                        lineTo(x, y)
                        x += 28f
                    }
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(
                    path = path,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF60A5FA).copy(alpha = 0.16f - layer * 0.03f),
                            Color(0xFF0284C7).copy(alpha = 0.05f)
                        )
                    )
                )
            }
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Top PS Vita Status Bar
            Surface(
                color = Color(0xAA031230),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "PS Vita",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = currentTime,
                            color = Color(0xFFBFDBFE),
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        FilledTonalButton(
                            onClick = {
                                VitaSoundEffects.playSelect()
                                onAutoInstallFirmware()
                            },
                            enabled = !autoFirmwareBusy,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = if (firmwareInstallState.isComplete) Color(0xFF0F766E) else Color(0xFF0EA5E9),
                                contentColor = Color.White
                            )
                        ) {
                            Icon(Icons.Default.SystemUpdate, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = autoFirmwareStatus
                                    ?: if (firmwareInstallState.isComplete) "FW ✓" else "Auto-Install Firmware",
                                fontSize = 12.sp,
                                maxLines = 1
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                VitaSoundEffects.playSelect()
                                onOpenPkgj()
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Color(0xFF1D4ED8),
                                contentColor = Color.White
                            )
                        ) {
                            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("PKGj", fontSize = 12.sp)
                        }
                        FilledTonalButton(
                            onClick = {
                                VitaSoundEffects.playSelect()
                                onInstallClick()
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Color(0xFF0369A1),
                                contentColor = Color.White
                            )
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Install", fontSize = 12.sp)
                        }
                        IconButton(onClick = {
                            soundEnabled = !soundEnabled
                            VitaSoundEffects.enabled = soundEnabled
                            if (soundEnabled) VitaSoundEffects.playSelect()
                        }) {
                            Icon(
                                imageVector = if (soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                                contentDescription = "Sound",
                                tint = Color.White
                            )
                        }
                        IconButton(onClick = {
                            VitaSoundEffects.playSelect()
                            onRefresh()
                        }) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = Color.White)
                        }
                        IconButton(onClick = {
                            VitaSoundEffects.playSelect()
                            onSwitchToClassicList()
                        }) {
                            Icon(Icons.Default.ViewList, contentDescription = "Classic List", tint = Color.White)
                        }
                        IconButton(onClick = {
                            VitaSoundEffects.playSelect()
                            onOpenSettings()
                        }) {
                            Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Color.White)
                        }
                    }
                }
            }

            // Main Bubble Grid or Empty LiveArea Welcome
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (apps.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "Welcome to Vita3K+ LiveArea",
                            color = Color.White,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "No games installed yet. Use PKGj to download games or Install to add .pkg / .vpk / folder.",
                            color = Color(0xFFDBEAFE),
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(onClick = {
                                VitaSoundEffects.playSelect()
                                onOpenPkgj()
                            }) {
                                Icon(Icons.Default.CloudDownload, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Open PKGj")
                            }
                            OutlinedButton(
                                onClick = {
                                    VitaSoundEffects.playSelect()
                                    onInstallClick()
                                },
                                border = BorderStroke(1.dp, Color(0xFF93C5FD)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Install Game")
                            }
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(columns),
                        contentPadding = PaddingValues(horizontal = 28.dp, vertical = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(apps, key = { _, app -> app.titleId }) { index, app ->
                            val isSelected = index == selectedIndex
                            VitaCoinBubble(
                                app = app,
                                selected = isSelected,
                                onClick = {
                                    if (selectedIndex == index) {
                                        VitaSoundEffects.playSelect()
                                        onAppLaunch(app)
                                    } else {
                                        selectedIndex = index
                                        VitaSoundEffects.playNavigate()
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // Bottom LiveArea Action & Controller Hint Bar
            Surface(
                color = Color(0xBF03112B),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (focusedApp != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${selectedIndex + 1}/${apps.size} • ${focusedApp.title}",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${focusedApp.titleId} • ${focusedApp.appVer}",
                                    color = Color(0xFF93C5FD),
                                    fontSize = 12.sp
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Button(
                                onClick = {
                                    VitaSoundEffects.playSelect()
                                    onAppLaunch(focusedApp)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB))
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Start")
                            }
                            IconButton(onClick = {
                                VitaSoundEffects.playSelect()
                                onShowAppInfo(focusedApp)
                            }) {
                                Icon(Icons.Default.Info, contentDescription = "Info", tint = Color.White)
                            }
                            IconButton(onClick = {
                                VitaSoundEffects.playSelect()
                                onOpenCustomConfig(focusedApp)
                            }) {
                                Icon(Icons.Default.Tune, contentDescription = "Config", tint = Color.White)
                            }
                            IconButton(onClick = {
                                VitaSoundEffects.playBack()
                                onDeleteApp(focusedApp)
                            }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFFCA5A5))
                            }
                        }
                    } else {
                        Text(
                            text = "D-Pad / Stick: Navigate  •  X: Install  •  Y: PKGj  •  Start: Settings",
                            color = Color(0xFFBFDBFE),
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VitaCoinBubble(
    app: AppInfo,
    selected: Boolean,
    onClick: () -> Unit
) {
    val density = LocalDensity.current.density
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.16f else 0.94f,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "bubble_scale"
    )

    // Pronounced left-right coin wobble when selected (not full 360 rotation)
    val swayTransition = rememberInfiniteTransition(label = "coin_sway")
    val swayAngle by swayTransition.animateFloat(
        initialValue = -16f,
        targetValue = 16f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sway_angle"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(116.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    rotationY = if (selected) swayAngle else 0f
                    cameraDistance = 12f * density
                }
                .shadow(
                    elevation = if (selected) 28.dp else 6.dp,
                    shape = CircleShape,
                    ambientColor = Color(0xFF38BDF8),
                    spotColor = Color(0xFF7DD3FC)
                )
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0xFF1E3A8A), Color(0xFF0F172A))
                    )
                )
                .then(
                    if (selected) {
                        Modifier.border(3.5.dp, Color(0xFF7DD3FC), CircleShape)
                    } else {
                        Modifier.border(1.5.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            val iconFile = app.iconFile
            if (iconFile != null) {
                AsyncImage(
                    model = iconFile,
                    contentDescription = app.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = app.title.take(2).uppercase(),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp
                )
            }

            // 3D glossy coin highlight + rim bevel
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.42f),
                            Color.White.copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.32f, size.height * 0.24f),
                        radius = size.minDimension * 0.52f
                    )
                )
                drawCircle(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.35f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.35f)
                        ),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height)
                    ),
                    style = Stroke(width = 4.dp.toPx())
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = app.title,
            color = if (selected) Color.White else Color(0xFFE0F2FE),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}
