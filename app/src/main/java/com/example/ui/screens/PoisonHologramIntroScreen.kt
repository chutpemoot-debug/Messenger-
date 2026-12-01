package com.example.ui.screens

import android.media.MediaPlayer
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

@Composable
fun PoisonHologramIntroScreen(
    onFinished: () -> Unit
) {
    val context = LocalContext.current
    val windowInfo = LocalWindowInfo.current
    var startAnim by remember { mutableStateOf(false) }

    val progress by animateFloatAsState(
        targetValue = if (startAnim) 1f else 0f,
        animationSpec = tween(durationMillis = 3000, easing = LinearEasing),
        label = "hologram_progress"
    )
    val scaleAnim by animateFloatAsState(
        targetValue = if (startAnim) 1f else 0.84f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "hologram_scale"
    )
    val alphaAnim by animateFloatAsState(
        targetValue = if (startAnim) 1f else 0.72f,
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "hologram_alpha"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "holo_loop")
    val ringRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring_rotation"
    )
    val scanPosition by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scan_line"
    )
    val hoverOffset by infiniteTransition.animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(
            animation = tween(1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "hover_float"
    )
    val flickerAlpha by infiniteTransition.animateFloat(
        initialValue = 0.84f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(220, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "holo_flicker"
    )

    DisposableEffect(startAnim) {
        val player = if (startAnim) {
            runCatching {
                MediaPlayer.create(context, R.raw.poison_hologram_intro)?.apply {
                    isLooping = false
                    setVolume(1.0f, 1.0f)
                    start()
                }
            }.getOrNull()
        } else {
            null
        }

        onDispose {
            runCatching {
                if (player?.isPlaying == true) {
                    player.stop()
                }
            }
            runCatching { player?.release() }
        }
    }

    LaunchedEffect(Unit) {
        withTimeoutOrNull(1200L) {
            snapshotFlow { windowInfo.isWindowFocused }.first { it }
        }
        withFrameNanos { }
        startAnim = true
        delay(3000L)
        onFinished()
    }

    val cyanHolo = Color(0xFF00E5FF)
    val violetHolo = Color(0xFFA033FF)
    val pinkHolo = Color(0xFFFF4DA6)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF040712),
                        Color(0xFF091229),
                        Color(0xFF050816)
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("poison_hologram_intro")
    ) {
        // Holographic projection beam & subtle scan grid
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val centerY = size.height * 0.43f
            val emitterY = size.height * 0.84f

            val beamPath = Path().apply {
                moveTo(cx - size.width * 0.12f, emitterY)
                lineTo(cx - size.width * 0.42f, centerY - 120f)
                lineTo(cx + size.width * 0.42f, centerY - 120f)
                lineTo(cx + size.width * 0.12f, emitterY)
                close()
            }
            drawPath(
                path = beamPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        cyanHolo.copy(alpha = 0.02f),
                        cyanHolo.copy(alpha = 0.10f * flickerAlpha),
                        violetHolo.copy(alpha = 0.18f * flickerAlpha)
                    ),
                    startY = centerY - 120f,
                    endY = emitterY
                )
            )

            // Emitter base ellipses
            drawOval(
                color = cyanHolo.copy(alpha = 0.35f * flickerAlpha),
                topLeft = Offset(cx - 110f, emitterY - 14f),
                size = Size(220f, 28f),
                style = Stroke(width = 3f)
            )
            drawOval(
                color = violetHolo.copy(alpha = 0.45f * flickerAlpha),
                topLeft = Offset(cx - 66f, emitterY - 8f),
                size = Size(132f, 16f),
                style = Stroke(width = 2.5f)
            )

            // Subtle horizontal hologram scan lines
            var y = 0f
            while (y < size.height) {
                drawLine(
                    color = cyanHolo.copy(alpha = 0.035f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1f
                )
                y += 14f
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp)
                .graphicsLayer {
                    scaleX = scaleAnim
                    scaleY = scaleAnim
                    alpha = alphaAnim
                }
        ) {
            // Hologram circular avatar emblem with rotating HUD rings
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(226.dp)
                    .graphicsLayer { translationY = hoverOffset }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val outerRadius = size.minDimension / 2f - 6f
                    val innerRadius = outerRadius - 14f
                    val topLeftOuter = Offset(
                        (size.width - outerRadius * 2) / 2f,
                        (size.height - outerRadius * 2) / 2f
                    )
                    val topLeftInner = Offset(
                        (size.width - innerRadius * 2) / 2f,
                        (size.height - innerRadius * 2) / 2f
                    )

                    rotate(ringRotation) {
                        drawArc(
                            brush = Brush.sweepGradient(listOf(cyanHolo, violetHolo, pinkHolo, cyanHolo)),
                            startAngle = 0f,
                            sweepAngle = 110f,
                            useCenter = false,
                            topLeft = topLeftOuter,
                            size = Size(outerRadius * 2, outerRadius * 2),
                            style = Stroke(width = 4.5f, cap = StrokeCap.Round)
                        )
                        drawArc(
                            brush = Brush.sweepGradient(listOf(violetHolo, cyanHolo, violetHolo)),
                            startAngle = 180f,
                            sweepAngle = 110f,
                            useCenter = false,
                            topLeft = topLeftOuter,
                            size = Size(outerRadius * 2, outerRadius * 2),
                            style = Stroke(width = 4.5f, cap = StrokeCap.Round)
                        )
                    }

                    rotate(-ringRotation * 1.3f) {
                        drawArc(
                            color = cyanHolo.copy(alpha = 0.65f * flickerAlpha),
                            startAngle = 35f,
                            sweepAngle = 80f,
                            useCenter = false,
                            topLeft = topLeftInner,
                            size = Size(innerRadius * 2, innerRadius * 2),
                            style = Stroke(width = 2.5f, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = pinkHolo.copy(alpha = 0.55f * flickerAlpha),
                            startAngle = 215f,
                            sweepAngle = 80f,
                            useCenter = false,
                            topLeft = topLeftInner,
                            size = Size(innerRadius * 2, innerRadius * 2),
                            style = Stroke(width = 2.5f, cap = StrokeCap.Round)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(172.dp)
                        .clip(CircleShape)
                        .border(
                            width = 2.dp,
                            brush = Brush.linearGradient(listOf(cyanHolo, violetHolo)),
                            shape = CircleShape
                        )
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_poison_girl_logo),
                        contentDescription = "Poison.inc Hologram Avatar Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = 0.92f * flickerAlpha }
                    )
                    // Sweeping cyan hologram scan bar across the avatar
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val scanY = size.height * scanPosition
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    cyanHolo.copy(alpha = 0.34f),
                                    Color.Transparent
                                ),
                                startY = scanY - 22f,
                                endY = scanY + 22f
                            ),
                            topLeft = Offset(0f, (scanY - 22f).coerceAtLeast(0f)),
                            size = Size(size.width, 44f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(26.dp))

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = cyanHolo.copy(alpha = 0.08f),
                modifier = Modifier.border(
                    width = 1.dp,
                    color = cyanHolo.copy(alpha = 0.35f * flickerAlpha),
                    shape = RoundedCornerShape(24.dp)
                )
            ) {
                Text(
                    text = "HOLOGRAPHIC IDENTITY",
                    style = MaterialTheme.typography.labelSmall,
                    color = cyanHolo,
                    letterSpacing = 2.6.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Poison.inc",
                style = TextStyle(
                    brush = Brush.linearGradient(
                        listOf(cyanHolo, Color.White, violetHolo, pinkHolo)
                    ),
                    fontSize = 38.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 3.sp
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .graphicsLayer { alpha = flickerAlpha }
                    .testTag("poison_hologram_company_name")
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Next-Gen Encrypted Messaging",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.72f),
                letterSpacing = 0.8.sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(28.dp))

            LinearProgressIndicator(
                progress = { progress },
                color = cyanHolo,
                trackColor = Color.White.copy(alpha = 0.14f),
                modifier = Modifier
                    .width(170.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(4.dp))
            )
        }
    }
}
