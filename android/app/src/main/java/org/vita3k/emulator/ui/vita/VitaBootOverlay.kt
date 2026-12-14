package org.vita3k.emulator.ui.vita

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.vita3k.emulator.data.AppInfo
import java.io.File
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun VitaStartupBootOverlay(
    onFinished: () -> Unit
) {
    val alpha = remember { Animatable(0f) }
    val scale = remember { Animatable(0.86f) }
    val glowAlpha = remember { Animatable(0f) }

    val infiniteTransition = rememberInfiniteTransition(label = "boot_wave")
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    LaunchedEffect(Unit) {
        VitaSoundEffects.playBootChime()
        launch { alpha.animateTo(1f, tween(500, easing = FastOutSlowInEasing)) }
        launch { scale.animateTo(1f, tween(650, easing = FastOutSlowInEasing)) }
        launch { glowAlpha.animateTo(0.85f, tween(700)) }
        delay(1450L)
        alpha.animateTo(0f, tween(350))
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF020B1F),
                        Color(0xFF06255B),
                        Color(0xFF041434)
                    )
                )
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onFinished
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().alpha(glowAlpha.value * 0.45f)) {
            val w = size.width
            val h = size.height
            val path = Path().apply {
                moveTo(0f, h * 0.62f)
                var x = 0f
                while (x <= w) {
                    val y = h * 0.62f + sin(x / w * 2.5 * PI + wavePhase).toFloat() * (h * 0.06f)
                    lineTo(x, y)
                    x += 24f
                }
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(
                path = path,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF38BDF8), Color(0xFF0284C7), Color.Transparent)
                )
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .alpha(alpha.value)
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                }
        ) {
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color(0xFF60A5FA), Color(0xFF1D4ED8), Color(0xFF0F172A))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "V+",
                    color = Color.White,
                    fontSize = 36.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = "VITA3K+",
                color = Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 6.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "PlayStation Vita System",
                color = Color(0xFF93C5FD),
                style = MaterialTheme.typography.bodyMedium,
                letterSpacing = 2.sp
            )
        }
    }
}

@Composable
fun VitaGameLaunchOverlay(
    app: AppInfo,
    onLaunchReady: () -> Unit
) {
    val spin = remember { Animatable(0f) }
    val scale = remember { Animatable(1f) }
    val bgAlpha = remember { Animatable(0f) }
    val density = LocalDensity.current.density

    LaunchedEffect(app.titleId) {
        VitaSoundEffects.playLaunch()
        launch { bgAlpha.animateTo(1f, tween(280)) }
        launch {
            spin.animateTo(
                targetValue = 360f,
                animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing)
            )
        }
        launch {
            scale.animateTo(
                targetValue = 1.38f,
                animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing)
            )
        }
        delay(760L)
        onLaunchReady()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(bgAlpha.value)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF0B3B8C),
                        Color(0xFF04173D),
                        Color(0xFF020918)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(136.dp)
                    .graphicsLayer {
                        rotationY = spin.value
                        scaleX = scale.value
                        scaleY = scale.value
                        cameraDistance = 14f * density
                    }
                    .clip(CircleShape)
                    .background(Color(0xFF0F2952)),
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
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.45f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.25f)
                            ),
                            start = Offset.Zero,
                            end = Offset(size.width, size.height)
                        )
                    )
                }
            }
            Spacer(modifier = Modifier.height(28.dp))
            Text(
                text = app.title,
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Starting...",
                color = Color(0xFF93C5FD),
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}
