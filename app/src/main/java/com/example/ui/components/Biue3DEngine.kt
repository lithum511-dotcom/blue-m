package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BiueCobalt
import com.example.ui.theme.BiueCyan
import com.example.ui.theme.BiueElectric
import com.example.ui.theme.BiueSky
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private data class Vec3(val x: Float, val y: Float, val z: Float)

private fun rotateVec3(v: Vec3, rx: Float, ry: Float, rz: Float): Vec3 {
    // Rotate X
    val cy = cos(rx)
    val sy = sin(rx)
    val y1 = v.y * cy - v.z * sy
    val z1 = v.y * sy + v.z * cy

    // Rotate Y
    val cx = cos(ry)
    val sx = sin(ry)
    val x2 = v.x * cx + z1 * sx
    val z2 = -v.x * sx + z1 * cx

    // Rotate Z
    val cz = cos(rz)
    val sz = sin(rz)
    val x3 = x2 * cz - y1 * sz
    val y3 = x2 * sz + y1 * cz
    return Vec3(x3, y3, z2)
}

private val ICOSA_PHI = ((1f + sqrt(5f)) / 2f)

private val ICOSA_VERTICES = listOf(
    Vec3(-1f, ICOSA_PHI, 0f), Vec3(1f, ICOSA_PHI, 0f), Vec3(-1f, -ICOSA_PHI, 0f), Vec3(1f, -ICOSA_PHI, 0f),
    Vec3(0f, -1f, ICOSA_PHI), Vec3(0f, 1f, ICOSA_PHI), Vec3(0f, -1f, -ICOSA_PHI), Vec3(0f, 1f, -ICOSA_PHI),
    Vec3(ICOSA_PHI, 0f, -1f), Vec3(ICOSA_PHI, 0f, 1f), Vec3(-ICOSA_PHI, 0f, -1f), Vec3(-ICOSA_PHI, 0f, 1f)
).map { v ->
    val len = sqrt(v.x * v.x + v.y * v.y + v.z * v.z)
    Vec3(v.x / len, v.y / len, v.z / len)
}

private val ICOSA_EDGES = listOf(
    0 to 1, 0 to 5, 0 to 7, 0 to 10, 0 to 11,
    1 to 5, 1 to 7, 1 to 8, 1 to 9,
    2 to 3, 2 to 4, 2 to 6, 2 to 10, 2 to 11,
    3 to 4, 3 to 6, 3 to 8, 3 to 9,
    4 to 5, 4 to 9, 4 to 11,
    5 to 9, 5 to 11,
    6 to 7, 6 to 8, 6 to 10,
    7 to 8, 7 to 10,
    8 to 9, 10 to 11
)

/**
 * Real-time 3D perspective-projected wireframe icosahedron + orbiting particle sphere.
 * Automatically scales down to clean low-power 2D emblem when highQuality3D = false.
 */
@Composable
fun Icosahedron3DCanvas(
    modifier: Modifier = Modifier,
    highQuality3D: Boolean = true,
    accentIntensity: Float = 1f
) {
    val phase = if (highQuality3D) {
        val transition = rememberInfiniteTransition(label = "icosa3d")
        val anim by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 12000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "angle"
        )
        anim
    } else {
        0.55f
    }

    val particles = remember {
        (0 until 28).map { i ->
            val theta = (i * 2.39996f)
            val phi = kotlin.math.acos(1f - 2f * ((i + 0.5f) / 28f))
            Vec3(
                sin(phi) * cos(theta) * 1.55f,
                sin(phi) * sin(theta) * 1.55f,
                cos(phi) * 1.55f
            )
        }
    }

    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val baseRadius = size.minDimension * 0.27f

        // Atmospheric glow core
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    BiueCyan.copy(alpha = 0.28f * accentIntensity),
                    BiueCobalt.copy(alpha = 0.14f * accentIntensity),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = size.minDimension * 0.48f
            ),
            radius = size.minDimension * 0.48f,
            center = Offset(cx, cy)
        )

        val rx = phase * 0.7f
        val ry = phase
        val rz = phase * 0.35f
        val camDist = 3.6f

        if (highQuality3D) {
            particles.forEachIndexed { idx, p ->
                val rot = rotateVec3(p, -rx * 0.6f, ry * 1.25f, rz * 0.4f)
                val perspective = camDist / (camDist + rot.z)
                val sx = cx + rot.x * baseRadius * perspective
                val sy = cy + rot.y * baseRadius * perspective
                val alpha = ((1f - (rot.z / 2f)) * 0.65f).coerceIn(0.15f, 0.85f)
                val r = (2.5f + perspective * 2.2f).coerceIn(2f, 6f)
                drawCircle(
                    color = if (idx % 3 == 0) BiueCyan.copy(alpha = alpha) else BiueSky.copy(alpha = alpha),
                    radius = r,
                    center = Offset(sx, sy)
                )
            }
        }

        val projected = ICOSA_VERTICES.map { v ->
            val rot = rotateVec3(v, rx, ry, rz)
            val perspective = camDist / (camDist + rot.z)
            Triple(
                cx + rot.x * baseRadius * perspective,
                cy + rot.y * baseRadius * perspective,
                rot.z
            )
        }

        val sortedEdges = ICOSA_EDGES.sortedByDescending { (a, b) ->
            (projected[a].third + projected[b].third) / 2f
        }

        sortedEdges.forEach { (a, b) ->
            val p1 = projected[a]
            val p2 = projected[b]
            val avgDepth = (p1.third + p2.third) / 2f
            val depthAlpha = (0.85f - avgDepth * 0.35f).coerceIn(0.22f, 0.95f)
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(
                        BiueCyan.copy(alpha = depthAlpha),
                        BiueCobalt.copy(alpha = depthAlpha)
                    ),
                    start = Offset(p1.first, p1.second),
                    end = Offset(p2.first, p2.second)
                ),
                start = Offset(p1.first, p1.second),
                end = Offset(p2.first, p2.second),
                strokeWidth = if (avgDepth < 0f) 4.2f else 2.2f,
                cap = StrokeCap.Round
            )
        }

        projected.forEach { (px, py, pz) ->
            val alpha = (0.95f - pz * 0.35f).coerceIn(0.3f, 1f)
            drawCircle(
                color = BiueCyan.copy(alpha = alpha),
                radius = if (pz < 0f) 5.5f else 3.2f,
                center = Offset(px, py)
            )
        }
    }
}

/**
 * Spatial 3D orbital rings synced to voice activity amplitude (0f..1f).
 */
@Composable
fun SpatialVoiceRings3D(
    modifier: Modifier = Modifier,
    voiceActivity: Float,
    highQuality3D: Boolean = true
) {
    val phase = if (highQuality3D) {
        val transition = rememberInfiniteTransition(label = "voiceRings")
        val anim by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(5500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "ringAngle"
        )
        anim
    } else {
        0f
    }

    val smoothLevel by animateFloatAsState(
        targetValue = voiceActivity.coerceIn(0.05f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "voiceAmp"
    )

    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val baseR = size.minDimension * (0.32f + smoothLevel * 0.08f)

        val ringConfigs = if (highQuality3D) {
            listOf(
                Triple(0.85f, 0.35f, BiueCyan),
                Triple(-0.65f, 0.72f, BiueElectric),
                Triple(0.25f, -0.85f, BiueSky)
            )
        } else {
            listOf(Triple(0f, 0f, BiueElectric))
        }

        ringConfigs.forEachIndexed { ringIndex, (rxBase, ryBase, color) ->
            val ringRadius = baseR * (1f + ringIndex * 0.14f)
            val segments = 48
            var prev: Offset? = null
            for (i in 0..segments) {
                val angle = (i.toFloat() / segments) * (2f * PI).toFloat()
                val wave = if (highQuality3D) {
                    1f + sin(angle * 4f + phase * 2f) * 0.05f * smoothLevel
                } else 1f
                val v = Vec3(cos(angle) * wave, sin(angle) * wave, 0f)
                val rot = rotateVec3(v, rxBase + phase * 0.4f, ryBase + phase * 0.5f, phase * 0.2f)
                val p = 3.2f / (3.2f + rot.z)
                val curr = Offset(cx + rot.x * ringRadius * p, cy + rot.y * ringRadius * p)
                if (prev != null) {
                    drawLine(
                        color = color.copy(alpha = (0.45f + smoothLevel * 0.45f).coerceIn(0.2f, 0.9f)),
                        start = prev,
                        end = curr,
                        strokeWidth = 3f + smoothLevel * 2.5f,
                        cap = StrokeCap.Round
                    )
                }
                prev = curr
            }
        }

        if (!highQuality3D) {
            drawCircle(
                color = BiueCobalt.copy(alpha = 0.4f),
                radius = baseR,
                center = Offset(cx, cy),
                style = Stroke(width = 4f)
            )
        }
    }
}

/**
 * Interactive 3D perspective tilt card for Statuses and Token Wallet cards.
 */
@Composable
fun Tiltable3DCard(
    modifier: Modifier = Modifier,
    highQuality3D: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    var targetRotX by remember { mutableFloatStateOf(0f) }
    var targetRotY by remember { mutableFloatStateOf(0f) }

    val rotX by animateFloatAsState(
        targetValue = if (highQuality3D) targetRotX else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "rotX"
    )
    val rotY by animateFloatAsState(
        targetValue = if (highQuality3D) targetRotY else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "rotY"
    )

    val density = LocalDensity.current.density

    Box(
        modifier = modifier
            .then(
                if (highQuality3D) {
                    Modifier.pointerInput(Unit) {
                        detectDragGestures(
                            onDragEnd = {
                                targetRotX = 0f
                                targetRotY = 0f
                            },
                            onDragCancel = {
                                targetRotX = 0f
                                targetRotY = 0f
                            }
                        ) { change, dragAmount ->
                            change.consume()
                            targetRotY = (targetRotY + dragAmount.x * 0.14f).coerceIn(-14f, 14f)
                            targetRotX = (targetRotX - dragAmount.y * 0.14f).coerceIn(-14f, 14f)
                        }
                    }
                } else Modifier
            )
            .graphicsLayer {
                rotationX = rotX
                rotationY = rotY
                cameraDistance = 14f * density
            },
        content = content
    )
}

/**
 * Concentric 3D perspective shockwave rings for incoming call ringing and splash halo.
 * Falls back to a clean static ring in Battery Saver 2D mode.
 */
@Composable
fun IncomingCallRingWave3D(
    modifier: Modifier = Modifier,
    highQuality3D: Boolean = true,
    isRinging: Boolean = true
) {
    val progress = if (highQuality3D && isRinging) {
        val transition = rememberInfiniteTransition(label = "ringWave3d")
        val anim by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "wave"
        )
        anim
    } else {
        0.35f
    }

    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val maxR = size.minDimension * 0.48f

        if (!highQuality3D) {
            drawCircle(
                color = BiueCyan.copy(alpha = 0.28f),
                radius = maxR * 0.8f,
                center = Offset(cx, cy),
                style = Stroke(width = 3f)
            )
            return@Canvas
        }

        val ringCount = 3
        for (idx in 0 until ringCount) {
            val localP = (progress + idx / ringCount.toFloat()) % 1f
            val alpha = (1f - localP).coerceIn(0f, 1f) * 0.65f
            val radius = maxR * (0.42f + localP * 0.58f)
            val perspectiveTilt = 0.78f + 0.16f * sin(localP * PI.toFloat())
            drawOval(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        BiueCyan.copy(alpha = alpha),
                        BiueCobalt.copy(alpha = alpha * 0.7f),
                        BiueElectric.copy(alpha = alpha),
                        BiueCyan.copy(alpha = alpha)
                    ),
                    center = Offset(cx, cy)
                ),
                topLeft = Offset(cx - radius, cy - radius * perspectiveTilt),
                size = androidx.compose.ui.geometry.Size(radius * 2f, radius * 2f * perspectiveTilt),
                style = Stroke(width = (4.5f - localP * 2.5f).coerceAtLeast(1.5f))
            )
        }
    }
}

/**
 * Subtle animated diagonal light sheen for 3D status cards (disabled in 2D Eco Mode).
 */
@Composable
fun StatusShimmerOverlay3D(
    modifier: Modifier = Modifier,
    highQuality3D: Boolean
) {
    if (!highQuality3D) return
    val transition = rememberInfiniteTransition(label = "statusSheen")
    val shift by transition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sheenShift"
    )

    Canvas(modifier = modifier) {
        val xStart = size.width * shift
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    BiueCyan.copy(alpha = 0.16f),
                    Color.White.copy(alpha = 0.12f),
                    Color.Transparent
                ),
                start = Offset(xStart - size.width * 0.2f, 0f),
                end = Offset(xStart + size.width * 0.2f, size.height)
            ),
            start = Offset(xStart - size.width * 0.15f, 0f),
            end = Offset(xStart + size.width * 0.15f, size.height),
            strokeWidth = size.width * 0.22f
        )
    }
}

/**
 * 3D floating emoji burst animation when reacting to chat messages.
 */
@Composable
fun Floating3DEmojiBurst(
    emoji: String?,
    highQuality3D: Boolean,
    onFinished: () -> Unit
) {
    if (emoji.isNullOrBlank()) return
    val textMeasurer = rememberTextMeasurer()
    var progress by remember(emoji) { mutableFloatStateOf(0f) }
    val animProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = if (highQuality3D) 1200 else 650),
        finishedListener = {
            if (it >= 0.99f) onFinished()
        },
        label = "emojiBurst"
    )

    LaunchedEffect(emoji) {
        progress = 0f
        progress = 1f
    }

    val particleCount = if (highQuality3D) 12 else 5
    val particles = remember(emoji, particleCount) {
        (0 until particleCount).map { i ->
            val spread = (i - (particleCount - 1) / 2f) * 0.15f
            val speed = 0.68f + (i % 4) * 0.22f
            val depthZ = if (highQuality3D) ((i % 3) - 1) * 0.3f else 0f
            Triple(spread, speed, depthZ)
        }
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val alpha = (1f - animProgress).coerceIn(0f, 1f)
        particles.forEachIndexed { idx, (spread, speed, depthZ) ->
            val arcDrift = if (highQuality3D) sin(animProgress * PI.toFloat() * 2f + idx) * 18f else 0f
            val startX = size.width * 0.5f + spread * size.width * 0.58f * animProgress + arcDrift
            val startY = size.height * 0.78f - animProgress * size.height * 0.58f * speed
            val perspective = if (highQuality3D) 1f + depthZ * (1f - animProgress) else 1f
            val scale = ((0.92f + sin(animProgress * PI.toFloat() + idx) * 0.35f) * perspective).coerceIn(0.6f, 1.6f)
            if (highQuality3D) {
                drawCircle(
                    color = BiueCyan.copy(alpha = alpha * 0.28f),
                    radius = 10f * scale,
                    center = Offset(startX, startY)
                )
            }
            val measured = textMeasurer.measure(
                text = emoji,
                style = TextStyle(fontSize = (24f * scale).sp)
            )
            drawText(
                textLayoutResult = measured,
                topLeft = Offset(startX - measured.size.width / 2f, startY - measured.size.height / 2f),
                alpha = alpha
            )
        }
    }
}
