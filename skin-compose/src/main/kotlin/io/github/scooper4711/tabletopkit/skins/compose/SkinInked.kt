package io.github.scooper4711.tabletopkit.skins.compose

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.scooper4711.tabletopkit.skins.SkinFace

/**
 * Gives what is inside a face's ink, and the light or dark look that ink needs whichever the device is in: the
 * kit's `SkinInked`. Material's own colors follow it, so a search field, a tab or a menu reads on the face. A face
 * with shadowed text gets a thin dark shadow under it.
 */
@Composable
fun SkinInked(face: SkinFace, content: @Composable () -> Unit) {
    // Remembered: the color scheme is a static local, and a new one would recompose everything on the face.
    val colors = remember(face) { colors(face) }
    val density = LocalDensity.current
    val shadow = remember(density) { shadow(density) }
    MaterialTheme(colorScheme = colors, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
        val text = face.ink.primary.color
        val style = if (face.isTextShadowed) LocalTextStyle.current.copy(shadow = shadow) else LocalTextStyle.current
        CompositionLocalProvider(LocalContentColor provides text, LocalTextStyle provides style, content = content)
    }
}

/** The face's ground and ink as Material's colors. */
private fun colors(face: SkinFace) = face.run {
    val ground = ground.color
    val primary = ink.primary.color
    val secondary = ink.secondary.color
    val accent = ink.accent.color
    val chosen = accent.copy(alpha = CHOSEN_ALPHA).compositeOver(ground)
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    base.copy(
        primary = accent, onPrimary = ground, secondary = accent, onSecondary = ground,
        primaryContainer = chosen, onPrimaryContainer = primary, secondaryContainer = chosen,
        onSecondaryContainer = primary, background = ground, onBackground = primary, surface = ground,
        onSurface = primary, surfaceVariant = ground, onSurfaceVariant = secondary, surfaceContainer = ground,
        surfaceContainerLow = ground, surfaceContainerHigh = ground, surfaceContainerHighest = ground,
        surfaceContainerLowest = ground, outline = secondary, outlineVariant = secondary.copy(alpha = RULE_ALPHA),
    )
}

/** The kit's text shadow: black at 60%, half a point soft, a point down. A shadow is measured in pixels. */
private fun shadow(density: Density) = with(density) {
    Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, 1.dp.toPx()), blurRadius = 0.5.dp.toPx())
}

/** How strongly a chosen row or button shows the accent over the ground. */
private const val CHOSEN_ALPHA = 0.25f

/** How strongly a rule between parts shows. */
private const val RULE_ALPHA = 0.4f
