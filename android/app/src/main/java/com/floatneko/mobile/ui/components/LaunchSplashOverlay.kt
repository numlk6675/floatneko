package com.floatneko.mobile.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.floatneko.mobile.ui.theme.LocalAppPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val TubeSweepEasing = CubicBezierEasing(0.26f, 0.92f, 0.28f, 1.0f)
private val SilkOutEasing = CubicBezierEasing(0.16f, 1.0f, 0.30f, 1.0f)
private val SilkExitEasing = CubicBezierEasing(0.40f, 0.0f, 0.20f, 1.0f)

@Immutable
data class SplashHandoff(
    val started: Boolean = true,
    val anchorCxPx: Float? = null,
    val anchorCyPx: Float? = null,
    val anchorDiameterPx: Float? = null,
)

private data class StarParticleSpec(
    val targetAngleDeg: Float,
    val targetRadiusDp: Float,
    val startExtraRadiusDp: Float,
    val spiralSwirlDeg: Float,
    val sizeDp: Float,
    val phaseOffset: Float,
    val isFourPointStar: Boolean,
)

// Six signature four-point stars + six stardust motes spiraling gracefully inward from far outside to exact resting positions
private val ConvergingParticles = listOf(
    StarParticleSpec(-50f, 88f, 165f, -34f, 6.8f, 0.0f, true),
    StarParticleSpec(26f, 108f, 185f, 30f, 5.4f, 1.2f, true),
    StarParticleSpec(142f, 96f, 175f, -32f, 7.2f, 2.4f, true),
    StarParticleSpec(-138f, 114f, 195f, 36f, 5.0f, 3.6f, true),
    StarParticleSpec(82f, 124f, 180f, -28f, 4.6f, 4.8f, true),
    StarParticleSpec(-14f, 132f, 200f, 32f, 4.4f, 0.8f, true),
    // Delicate outer stardust motes
    StarParticleSpec(-95f, 76f, 145f, 26f, 2.8f, 0.5f, false),
    StarParticleSpec(58f, 86f, 160f, -28f, 2.5f, 1.9f, false),
    StarParticleSpec(174f, 104f, 172f, 24f, 2.7f, 3.1f, false),
    StarParticleSpec(-168f, 82f, 152f, -22f, 2.3f, 4.2f, false),
    StarParticleSpec(114f, 112f, 188f, 30f, 2.6f, 5.4f, false),
    StarParticleSpec(-28f, 94f, 166f, -26f, 2.4f, 2.7f, false),
)

@Composable
fun LaunchSplashOverlay(
    @DrawableRes logoRes: Int,
    title: String,
    subtitle: String,
    isReady: Boolean,
    handoff: SplashHandoff = SplashHandoff(started = true),
    onRevealUnderlying: () -> Unit = {},
    onFinished: () -> Unit,
) {
    val palette = LocalAppPalette.current
    val density = LocalDensity.current
    val latestReady by rememberUpdatedState(isReady)
    val latestHandoff by rememberUpdatedState(handoff)

    val containerSizeRef = remember { arrayOf(IntSize.Zero) }
    val targetAvatarDp = 96.dp
    val targetAvatarPx = remember(density) { with(density) { targetAvatarDp.toPx() } }

    // 1.39f matches real-device measured OS splash_logo_circle.png diameter (112px vs 80.7px) to <1px!
    // ZERO state reads in Composable body => ZERO recompositions across the entire 120Hz animation!
    val avatarScale = remember { Animatable(1.39f) }
    val centerMorph = remember { Animatable(0f) }
    val tubeProgress = remember { Animatable(0f) }
    val gatherProgress = remember { Animatable(0f) }
    val titlePop = remember { Animatable(0f) }
    val subtitlePop = remember { Animatable(0f) }
    val exitProgress = remember { Animatable(0f) }

    val infinite = rememberInfiniteTransition(label = "splash-idle")
    // Kept as State<Float> references (never unwrapped with `by`) so composition never subscribes per frame
    val orbitDriftState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "orbit-drift",
    )
    val breathPhaseState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "breath-phase",
    )

    LaunchedEffect(Unit) {
        // Start immediately on the first clean VSync frame (NEVER stall 420ms waiting for OEM ROM exit callback!)
        withFrameNanos { }

        val measuredScale = latestHandoff.anchorDiameterPx
            ?.takeIf { it > 0f && targetAvatarPx > 0f }
            ?.let { (it / targetAvatarPx).coerceIn(1.28f, 1.52f) }
            ?: 1.39f
        avatarScale.snapTo(measuredScale)

        // 1. Large glowing emblem immediately shrinks with unmistakable lively jelly-spring bounce
        launch {
            avatarScale.animateTo(
                targetValue = 1.0f,
                animationSpec = spring(dampingRatio = 0.52f, stiffness = 200f),
            )
        }
        launch {
            centerMorph.animateTo(1f, tween(320, easing = SilkOutEasing))
        }

        // 2. Twin vivid neon light-tubes ignite right as avatar begins contracting and race a full crisp 360+ deg lap
        launch {
            delay(45)
            tubeProgress.animateTo(
                targetValue = 1.0f,
                animationSpec = tween(durationMillis = 760, easing = TubeSweepEasing),
            )
        }

        // 3. Outer star particles & concentric tracks visibly glide inward on a bouncy elastic spring into exact resting spots
        launch {
            delay(35)
            gatherProgress.animateTo(
                targetValue = 1.0f,
                animationSpec = spring(dampingRatio = 0.58f, stiffness = 140f),
            )
        }

        // 4. Title & subtitle spring-pop upward and scale into focus with elastic overshoot
        launch {
            delay(170)
            titlePop.animateTo(
                targetValue = 1.0f,
                animationSpec = spring(dampingRatio = 0.50f, stiffness = 235f),
            )
        }
        launch {
            delay(245)
            subtitlePop.animateTo(
                targetValue = 1.0f,
                animationSpec = spring(dampingRatio = 0.56f, stiffness = 235f),
            )
        }

        // Wait until the entire choreography has finished smoothly at locked 120Hz before mounting ChatScreen underneath!
        delay(720)
        onRevealUnderlying()

        // Wait until initial chat messages are loaded (usually already cached in memory during those 720ms!)
        if (!latestReady) {
            withTimeoutOrNull(1350L) {
                snapshotFlow { latestReady }.first { it }
            }
        }
        // Let ChatScreen complete layout + first draw quietly beneath the settled splash before dissolving
        delay(80)
        withFrameNanos { }
        withFrameNanos { }

        exitProgress.animateTo(1f, tween(260, easing = SilkExitEasing))
        onFinished()
    }

    val bgColor = palette.canvas
    val accent = palette.accent
    val isLight = palette.isLight
    val tubeColorA = remember(accent, isLight) {
        if (isLight) Color(0xFF6D55F5) else Color(0xFFB69CFF)
    }
    val tubeColorB = remember(isLight) {
        if (isLight) Color(0xFF0EA5E9) else Color(0xFF38BDF8)
    }
    val ringColor = remember(accent, isLight) {
        if (isLight) accent.copy(alpha = 0.52f) else accent.copy(alpha = 0.54f)
    }
    val starColor = remember(accent, isLight) {
        if (isLight) accent.copy(alpha = 0.94f) else Color(0xFFF3EEFF)
    }
    val moteColor = remember(tubeColorB, isLight) {
        if (isLight) tubeColorB.copy(alpha = 0.88f) else tubeColorB.copy(alpha = 0.88f)
    }
    val noOpInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { containerSizeRef[0] = it }
            .graphicsLayer {
                alpha = 1f - exitProgress.value
            }
            .background(bgColor)
            .clickable(
                interactionSource = noOpInteraction,
                indication = null,
                onClick = {},
            ),
        contentAlignment = Alignment.Center,
    ) {
        // Unified full-bleed ambient glow using same-hue 0-alpha stops (zero dark fringe or circle-clip edge on light themes)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.5f
                    val maxDim = size.maxDimension
                    val glowPrimary = if (isLight) accent.copy(alpha = 0.17f) else accent.copy(alpha = 0.28f)
                    val glowSecondary = if (isLight) Color(0xFF38BDF8).copy(alpha = 0.14f) else Color(0xFF38BDF8).copy(alpha = 0.16f)
                    val brushA = Brush.radialGradient(
                        0.0f to glowPrimary,
                        0.45f to glowPrimary.copy(alpha = glowPrimary.alpha * 0.52f),
                        1.0f to glowPrimary.copy(alpha = 0f),
                        center = Offset(cx, cy),
                        radius = maxDim * 0.52f,
                    )
                    val brushB = Brush.radialGradient(
                        0.0f to glowSecondary,
                        0.45f to glowSecondary.copy(alpha = glowSecondary.alpha * 0.48f),
                        1.0f to glowSecondary.copy(alpha = 0f),
                        center = Offset(cx + size.width * 0.14f, cy - size.height * 0.10f),
                        radius = maxDim * 0.42f,
                    )
                    onDrawBehind {
                        val a = 0.34f + 0.66f * gatherProgress.value.coerceIn(0f, 1f)
                        drawRect(brush = brushA, alpha = a)
                        drawRect(brush = brushB, alpha = a)
                    }
                },
        )

        // Centered stage holding converging particles, orbital tracks, avatar, and vivid twin rim light-tubes
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val inv = 1f - centerMorph.value
                    val cSize = containerSizeRef[0]
                    val h = latestHandoff
                    val startX = if (h.anchorCxPx != null && cSize.width > 0) {
                        (h.anchorCxPx - cSize.width * 0.5f).coerceIn(-48f, 48f)
                    } else {
                        0f
                    }
                    val startY = if (h.anchorCyPx != null && cSize.height > 0) {
                        (h.anchorCyPx - cSize.height * 0.5f).coerceIn(-48f, 48f)
                    } else {
                        0f
                    }
                    translationX = startX * inv
                    translationY = startY * inv
                },
            contentAlignment = Alignment.Center,
        ) {
            // Back layer: converging particles + subtle concentric orbital rings (0 per-frame allocations)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val cx = size.width * 0.5f
                        val cy = size.height * 0.5f
                        val center = Offset(cx, cy)
                        val innerR = 72.dp.toPx()
                        val outerR = 96.dp.toPx()

                        val ringClear = ringColor.copy(alpha = 0f)
                        val innerRingBrush = Brush.sweepGradient(
                            0.0f to ringClear,
                            0.25f to ringColor.copy(alpha = ringColor.alpha * 0.85f),
                            0.55f to ringClear,
                            0.85f to ringColor.copy(alpha = ringColor.alpha * 0.48f),
                            1.0f to ringClear,
                            center = center,
                        )
                        val outerRingBrush = Brush.sweepGradient(
                            0.0f to ringClear,
                            0.35f to ringColor.copy(alpha = ringColor.alpha * 0.48f),
                            0.72f to ringClear,
                            1.0f to ringClear,
                            center = center,
                        )
                        val innerStroke = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round)
                        val outerStroke = Stroke(width = 0.85.dp.toPx(), cap = StrokeCap.Round)

                        // Cached unit 4-point star Path reused for every sparkle via GPU matrix transform
                        val unitStarPath = Path().apply {
                            moveTo(0f, -1f)
                            quadraticTo(0f, 0f, 1f, 0f)
                            quadraticTo(0f, 0f, 0f, 1f)
                            quadraticTo(0f, 0f, -1f, 0f)
                            quadraticTo(0f, 0f, 0f, -1f)
                            close()
                        }

                        val particleData = ConvergingParticles.map { p ->
                            floatArrayOf(
                                p.targetAngleDeg,
                                p.targetRadiusDp.dp.toPx(),
                                p.startExtraRadiusDp.dp.toPx(),
                                p.spiralSwirlDeg,
                                p.sizeDp.dp.toPx(),
                                p.phaseOffset,
                                if (p.isFourPointStar) 1f else 0f,
                            )
                        }

                        onDrawBehind {
                            val g = gatherProgress.value
                            val gClamped = g.coerceIn(0f, 1f)
                            if (gClamped <= 0.004f) return@onDrawBehind

                            val drift = orbitDriftState.value
                            val breath = breathPhaseState.value
                            val invG = 1f - g

                            // 1. Concentric orbital tracks contract smoothly from outside into place
                            val ringScale = 1f + invG * 0.34f
                            val ringAlpha = (gClamped * 1.15f).coerceIn(0f, 1f)
                            rotate(degrees = drift * 0.45f, pivot = center) {
                                drawCircle(
                                    brush = innerRingBrush,
                                    radius = innerR * ringScale,
                                    center = center,
                                    alpha = ringAlpha,
                                    style = innerStroke,
                                )
                            }
                            rotate(degrees = -drift * 0.30f + 35f, pivot = center) {
                                drawCircle(
                                    brush = outerRingBrush,
                                    radius = outerR * (1f + invG * 0.42f),
                                    center = center,
                                    alpha = ringAlpha,
                                    style = outerStroke,
                                )
                            }

                            // 2. Converging star particles flying inward with spiral swirl & elastic bounce
                            for (i in particleData.indices) {
                                val d = particleData[i]
                                val angleDeg = d[0] + d[3] * invG
                                val rad = angleDeg * (PI / 180.0)
                                val dist = d[1] + d[2] * invG
                                val px = cx + (cos(rad) * dist).toFloat()
                                val py = cy + (sin(rad) * dist).toFloat()

                                val twinkle = 0.58f + 0.42f * ((sin((breath + d[5]).toDouble()).toFloat() + 1f) * 0.5f)
                                val popScale = (0.30f + 0.70f * g).coerceIn(0.25f, 1.22f)
                                val r = d[4] * popScale
                                val pAlpha = (gClamped * 1.35f).coerceIn(0f, 1f) * twinkle

                                if (d[6] > 0.5f) {
                                    withTransform({
                                        translate(left = px, top = py)
                                        rotate(degrees = invG * 55f, pivot = Offset.Zero)
                                        scale(scaleX = r, scaleY = r, pivot = Offset.Zero)
                                    }) {
                                        drawPath(path = unitStarPath, color = starColor, alpha = pAlpha)
                                    }
                                } else {
                                    drawCircle(
                                        color = moteColor,
                                        radius = r,
                                        center = Offset(px, py),
                                        alpha = pAlpha * 0.90f,
                                    )
                                }
                            }
                        }
                    },
            )

            // Centerpiece drawn full-bleed (no tight 160dp offscreen box that could show a layer seam on white backgrounds!)
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                // Avatar circular image
                Image(
                    painter = painterResource(logoRes),
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(targetAvatarDp)
                        .graphicsLayer {
                            val sc = avatarScale.value
                            scaleX = sc
                            scaleY = sc
                            val floatAmp = gatherProgress.value.coerceIn(0f, 1f) * 3.8f
                            translationY = -sin(breathPhaseState.value.toDouble()).toFloat() * floatAmp
                        }
                        .clip(CircleShape),
                )

                // Front rim overlay: full-screen canvas with same-hue 0-alpha stops (zero box boundary or gray halo on white!)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithCache {
                            val cx = size.width * 0.5f
                            val cy = size.height * 0.5f
                            val center = Offset(cx, cy)
                            val rimR = (if (isLight) 48.6.dp else 51.0.dp).toPx()

                            val settledBorderStroke = Stroke(width = (if (isLight) 1.45.dp else 1.6.dp).toPx())
                            val borderAlpha = if (isLight) 0.62f else 0.72f
                            val settledBorderBrush = Brush.sweepGradient(
                                0.0f to tubeColorA.copy(alpha = borderAlpha),
                                0.5f to tubeColorB.copy(alpha = borderAlpha),
                                1.0f to tubeColorA.copy(alpha = borderAlpha),
                                center = center,
                            )
                            val settledGlowBrush = Brush.radialGradient(
                                0.55f to accent.copy(alpha = if (isLight) 0.15f else 0.24f),
                                0.80f to accent.copy(alpha = if (isLight) 0.06f else 0.14f),
                                1.0f to accent.copy(alpha = 0f),
                                center = center,
                                radius = rimR + 22.dp.toPx(),
                            )

                            val tubeAClear = tubeColorA.copy(alpha = 0f)
                            val tubeBClear = tubeColorB.copy(alpha = 0f)
                            // Bold, unmistakable 165-deg luminous neon light-tubes with blazing white heads
                            val tubeAGlowBrush = Brush.sweepGradient(
                                0.00f to tubeAClear,
                                0.54f to tubeAClear,
                                0.74f to tubeColorA.copy(alpha = 0.42f),
                                0.92f to tubeColorA.copy(alpha = 0.84f),
                                0.992f to Color.White.copy(alpha = 0.92f),
                                1.00f to tubeAClear,
                                center = center,
                            )
                            val tubeACoreBrush = Brush.sweepGradient(
                                0.00f to tubeAClear,
                                0.58f to tubeAClear,
                                0.78f to tubeColorA.copy(alpha = 0.85f),
                                0.945f to Color.White.copy(alpha = 0.96f),
                                0.993f to Color.White,
                                1.00f to tubeAClear,
                                center = center,
                            )

                            val tubeBGlowBrush = Brush.sweepGradient(
                                0.00f to tubeBClear,
                                0.54f to tubeBClear,
                                0.74f to tubeColorB.copy(alpha = 0.42f),
                                0.92f to tubeColorB.copy(alpha = 0.84f),
                                0.992f to Color.White.copy(alpha = 0.92f),
                                1.00f to tubeBClear,
                                center = center,
                            )
                            val tubeBCoreBrush = Brush.sweepGradient(
                                0.00f to tubeBClear,
                                0.58f to tubeBClear,
                                0.78f to tubeColorB.copy(alpha = 0.85f),
                                0.945f to Color.White.copy(alpha = 0.96f),
                                0.993f to Color.White,
                                1.00f to tubeBClear,
                                center = center,
                            )

                            val glowStroke = Stroke(width = 11.0.dp.toPx(), cap = StrokeCap.Round)
                            val coreStroke = Stroke(width = 3.8.dp.toPx(), cap = StrokeCap.Round)
                            val headHaloR = 8.8.dp.toPx()
                            val headCoreR = 3.4.dp.toPx()

                            onDrawBehind {
                                val tp = tubeProgress.value
                                val sc = avatarScale.value
                                val floatAmp = gatherProgress.value.coerceIn(0f, 1f) * 3.8f
                                val floatY = -sin(breathPhaseState.value.toDouble()).toFloat() * floatAmp

                                withTransform({
                                    translate(left = 0f, top = floatY)
                                    scale(scaleX = sc, scaleY = sc, pivot = center)
                                }) {
                                    // 1. Continuous glow + dual-tone rim (in Day mode fades in cleanly from 0 to match halo-free Frame-0 icon)
                                    val rimIntensity = if (isLight) {
                                        (tp / 0.35f).coerceIn(0f, 1f)
                                    } else {
                                        0.76f + 0.24f * (tp / 0.45f).coerceIn(0f, 1f)
                                    }
                                    if (rimIntensity > 0.002f) {
                                        drawCircle(
                                            brush = settledGlowBrush,
                                            radius = rimR + 22.dp.toPx(),
                                            center = center,
                                            alpha = rimIntensity,
                                        )
                                        drawCircle(
                                            brush = settledBorderBrush,
                                            radius = rimR,
                                            center = center,
                                            alpha = rimIntensity,
                                            style = settledBorderStroke,
                                        )
                                    }

                                    // 2. Twin vivid neon light-tubes zipping a full crisp 385-deg lap tightly around the avatar rim
                                    if (tp > 0.002f && tp < 0.998f) {
                                        val fadeIn = (tp / 0.10f).coerceIn(0f, 1f)
                                        val fadeOut = ((1f - tp) / 0.20f).coerceIn(0f, 1f)
                                        val tubeAlpha = fadeIn * fadeOut

                                        val angleA = -90f + tp * 385f
                                        val angleB = angleA + 180f

                                        // Tube A (Starlight Violet)
                                        rotate(degrees = angleA, pivot = center) {
                                            drawCircle(
                                                brush = tubeAGlowBrush,
                                                radius = rimR,
                                                center = center,
                                                alpha = tubeAlpha,
                                                style = glowStroke,
                                            )
                                            drawCircle(
                                                brush = tubeACoreBrush,
                                                radius = rimR,
                                                center = center,
                                                alpha = tubeAlpha,
                                                style = coreStroke,
                                            )
                                            val headPos = Offset(cx + rimR, cy)
                                            drawCircle(
                                                color = tubeColorA.copy(alpha = 0.52f * tubeAlpha),
                                                radius = headHaloR,
                                                center = headPos,
                                            )
                                            drawCircle(
                                                color = Color.White.copy(alpha = 0.98f * tubeAlpha),
                                                radius = headCoreR,
                                                center = headPos,
                                            )
                                        }

                                        // Tube B (Sky Cyan — 180 deg opposite)
                                        rotate(degrees = angleB, pivot = center) {
                                            drawCircle(
                                                brush = tubeBGlowBrush,
                                                radius = rimR,
                                                center = center,
                                                alpha = tubeAlpha,
                                                style = glowStroke,
                                            )
                                            drawCircle(
                                                brush = tubeBCoreBrush,
                                                radius = rimR,
                                                center = center,
                                                alpha = tubeAlpha,
                                                style = coreStroke,
                                            )
                                            val headPos = Offset(cx + rimR, cy)
                                            drawCircle(
                                                color = tubeColorB.copy(alpha = 0.52f * tubeAlpha),
                                                radius = headHaloR,
                                                center = headPos,
                                            )
                                            drawCircle(
                                                color = Color.White.copy(alpha = 0.98f * tubeAlpha),
                                                radius = headCoreR,
                                                center = headPos,
                                            )
                                        }
                                    }
                                }
                            }
                        },
                )
            }
        }

        // Bouncy spring scale-up typography anchored cleanly below the orbital centerpiece
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.offset(y = 148.dp),
        ) {
            Text(
                text = title,
                fontSize = 23.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 2.0.sp,
                color = palette.textPrimary,
                modifier = Modifier.graphicsLayer {
                    val p = titlePop.value
                    val s = 0.58f + 0.42f * p
                    scaleX = s
                    scaleY = s
                    alpha = p.coerceIn(0f, 1f)
                    translationY = 16f * (1f - p)
                },
            )

            Spacer(Modifier.height(6.dp))

            Text(
                text = subtitle,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 2.6.sp,
                color = palette.textSecondary.copy(alpha = 0.86f),
                modifier = Modifier.graphicsLayer {
                    val p = subtitlePop.value
                    val s = 0.70f + 0.30f * p
                    scaleX = s
                    scaleY = s
                    alpha = p.coerceIn(0f, 1f)
                    translationY = 12f * (1f - p)
                },
            )
        }
    }
}
