package com.floatneko.mobile.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import com.floatneko.mobile.data.AppTheme

@Immutable
data class AppPalette(
    val isLight: Boolean,
    val canvas: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val inputBg: Color,
    val bubbleIn: Color,
    val bubbleOutStart: Color,
    val bubbleOutEnd: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textOnOut: Color,
    val accent: Color,
    val borderSubtle: Color,
    val glowA: Color,
    val glowB: Color,
    val patternColor: Color,
    val pillBg: Color,
    val codeBg: Color,
    val codeInlineBg: Color,
    val codeInlineText: Color,
)

private val DuskPalette = AppPalette(
    isLight = false,
    canvas = Color(0xFF110E1D),
    surface = Color(0xFF1B162E),
    surfaceElevated = Color(0xFF251F3D),
    inputBg = Color(0xFF120E20),
    bubbleIn = Color(0xFF211B38),
    bubbleOutStart = Color(0xFF6046C4),
    bubbleOutEnd = Color(0xFF8262E6),
    textPrimary = Color(0xFFF4F1FF),
    textSecondary = Color(0xFF9C92BC),
    textOnOut = Color.White,
    accent = Color(0xFFA68CFF),
    borderSubtle = Color(0x1AD2C2FF),
    glowA = Color(0x24A68CFF),
    glowB = Color(0x14EB86C6),
    patternColor = Color(0x0DFFFFFF),
    pillBg = Color(0xE01B162E),
    codeBg = Color(0xEB0C0916),
    codeInlineBg = Color(0x47000000),
    codeInlineText = Color(0xFFDDD4FF),
)

private val TelegramPalette = AppPalette(
    isLight = false,
    canvas = Color(0xFF0E1621),
    surface = Color(0xFF17212B),
    surfaceElevated = Color(0xFF202B36),
    inputBg = Color(0xFF0C131C),
    bubbleIn = Color(0xFF182533),
    bubbleOutStart = Color(0xFF2B5278),
    bubbleOutEnd = Color(0xFF356797),
    textPrimary = Color(0xFFF1F5F9),
    textSecondary = Color(0xFF8EA0B5),
    textOnOut = Color.White,
    accent = Color(0xFF5EB5F7),
    borderSubtle = Color(0x14FFFFFF),
    glowA = Color(0x1F5EB5F7),
    glowB = Color(0x122DD4BF),
    patternColor = Color(0x0AFFFFFF),
    pillBg = Color(0xE017212B),
    codeBg = Color(0xEB0B1118),
    codeInlineBg = Color(0x4D000000),
    codeInlineText = Color(0xFFBAE6FD),
)

private val DayPalette = AppPalette(
    isLight = true,
    canvas = Color(0xFFD8E2EE),
    surface = Color(0xFFF4F7FB),
    surfaceElevated = Color(0xFFE8EEF6),
    inputBg = Color(0xFFE6EDF5),
    bubbleIn = Color(0xFFF7F9FC),
    bubbleOutStart = Color(0xFF5D4BD1),
    bubbleOutEnd = Color(0xFF7A66EB),
    textPrimary = Color(0xFF141C26),
    textSecondary = Color(0xFF5B6B82),
    textOnOut = Color.White,
    accent = Color(0xFF6652DE),
    borderSubtle = Color(0x1C0F172A),
    glowA = Color(0x186652DE),
    glowB = Color(0x1838BDF8),
    patternColor = Color(0x14334155),
    pillBg = Color(0xDFF4F7FB),
    codeBg = Color(0xFF151C27),
    codeInlineBg = Color(0x160F172A),
    codeInlineText = Color(0xFF4C38B8),
)

val LocalAppPalette = compositionLocalOf { DuskPalette }

@Composable
fun AppMobileTheme(theme: AppTheme, content: @Composable () -> Unit) {
    val target = when (theme) {
        AppTheme.DUSK -> DuskPalette
        AppTheme.TELEGRAM -> TelegramPalette
        AppTheme.DAY -> DayPalette
    }
    val spec = tween<Color>(durationMillis = 220)
    val canvas by animateColorAsState(target.canvas, spec, label = "canvas")
    val surface by animateColorAsState(target.surface, spec, label = "surface")
    val surfaceElevated by animateColorAsState(target.surfaceElevated, spec, label = "elevated")
    val inputBg by animateColorAsState(target.inputBg, spec, label = "inputBg")
    val bubbleIn by animateColorAsState(target.bubbleIn, spec, label = "bubbleIn")
    val bubbleOutStart by animateColorAsState(target.bubbleOutStart, spec, label = "outA")
    val bubbleOutEnd by animateColorAsState(target.bubbleOutEnd, spec, label = "outB")
    val textPrimary by animateColorAsState(target.textPrimary, spec, label = "textP")
    val textSecondary by animateColorAsState(target.textSecondary, spec, label = "textS")
    val accent by animateColorAsState(target.accent, spec, label = "accent")

    val animated = target.copy(
        canvas = canvas,
        surface = surface,
        surfaceElevated = surfaceElevated,
        inputBg = inputBg,
        bubbleIn = bubbleIn,
        bubbleOutStart = bubbleOutStart,
        bubbleOutEnd = bubbleOutEnd,
        textPrimary = textPrimary,
        textSecondary = textSecondary,
        accent = accent,
    )

    val colorScheme = if (target.isLight) {
        lightColorScheme(
            primary = animated.accent,
            background = animated.canvas,
            surface = animated.surface,
            onBackground = animated.textPrimary,
            onSurface = animated.textPrimary,
        )
    } else {
        darkColorScheme(
            primary = animated.accent,
            background = animated.canvas,
            surface = animated.surface,
            onBackground = animated.textPrimary,
            onSurface = animated.textPrimary,
        )
    }

    CompositionLocalProvider(LocalAppPalette provides animated) {
        MaterialTheme(colorScheme = colorScheme, content = content)
    }
}

@Composable
fun TelegramWallpaper(modifier: Modifier = Modifier) {
    val p = LocalAppPalette.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val glowBrushA = Brush.radialGradient(
                    colors = listOf(p.glowA, p.glowA.copy(alpha = 0f)),
                    center = Offset(size.width * 0.2f, size.height * 0.18f),
                    radius = size.maxDimension * 0.55f,
                )
                val glowBrushB = Brush.radialGradient(
                    colors = listOf(p.glowB, p.glowB.copy(alpha = 0f)),
                    center = Offset(size.width * 0.84f, size.height * 0.78f),
                    radius = size.maxDimension * 0.55f,
                )
                val step = 128f
                val cols = (size.width / step).toInt() + 1
                val rows = (size.height / step).toInt() + 1
                val starsPath = Path()
                val dots = ArrayList<Offset>((rows + 1) * (cols + 1))
                for (row in 0..rows) {
                    for (col in 0..cols) {
                        val ox = col * step + if (row % 2 == 1) step * 0.5f else 0f
                        val oy = row * step
                        starsPath.moveTo(ox, oy - 7f)
                        starsPath.lineTo(ox + 2.2f, oy - 2.2f)
                        starsPath.lineTo(ox + 7f, oy)
                        starsPath.lineTo(ox + 2.2f, oy + 2.2f)
                        starsPath.lineTo(ox, oy + 7f)
                        starsPath.lineTo(ox - 2.2f, oy + 2.2f)
                        starsPath.lineTo(ox - 7f, oy)
                        starsPath.lineTo(ox - 2.2f, oy - 2.2f)
                        starsPath.close()
                        dots.add(Offset(ox + step * 0.42f, oy + step * 0.38f))
                    }
                }
                val stroke = Stroke(width = 1.6f)
                onDrawBehind {
                    drawRect(color = p.canvas)
                    drawRect(brush = glowBrushA)
                    drawRect(brush = glowBrushB)
                    drawPath(starsPath, color = p.patternColor, style = stroke)
                    for (i in 0 until dots.size) {
                        drawCircle(color = p.patternColor, radius = 2.4f, center = dots[i])
                    }
                }
            },
    )
}
