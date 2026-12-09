package io.github.scooper4711.tabletopkit.skins.compose

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import io.github.scooper4711.tabletopkit.skins.HexColor
import io.github.scooper4711.tabletopkit.skins.PixelRect
import io.github.scooper4711.tabletopkit.skins.SkinFace
import io.github.scooper4711.tabletopkit.skins.SkinLayer
import io.github.scooper4711.tabletopkit.skins.SkinOutline
import io.github.scooper4711.tabletopkit.skins.SkinPatches
import io.github.scooper4711.tabletopkit.skins.SkinPixels
import io.github.scooper4711.tabletopkit.skins.SkinRect
import io.github.scooper4711.tabletopkit.skins.SkinShape
import io.github.scooper4711.tabletopkit.skins.SkinSize
import io.github.scooper4711.tabletopkit.skins.SkinTint

/** The color as Compose draws it. */
val HexColor.color: Color get() = Color(0xFF000000 or value.toLong())

/** One thing to draw, worked out for a size. */
private typealias Drawing = DrawScope.() -> Unit

/**
 * Paints a face around what comes after the modifier: the kit's `SkinPaint`, without the ink, which is
 * [SkinInked]'s. Its layers go behind, its front layers over, and the content is cut to its shape. What is drawn is
 * worked out once for each size. Decoration only: nothing taps it and TalkBack doesn't see it.
 */
fun Modifier.skinFace(face: SkinFace, pictures: SkinPictures?, tint: SkinTint = SkinTint.Standard): Modifier {
    val painted = drawWithCache {
        val back = drawings(face.layers, pictures, tint)
        val front = drawings(face.front, pictures, tint)
        onDrawWithContent {
            back.forEach { it() }
            drawContent()
            front.forEach { it() }
        }
    }
    return if (face.shape == SkinShape.RECTANGLE) painted else painted.clip(SkinContentShape(face.shape))
}

/** [layers], the first at the back, each cut to its shape in the view's rectangle, not in the area it reaches. */
private fun CacheDrawScope.drawings(layers: List<SkinLayer>, pictures: SkinPictures?, tint: SkinTint): List<Drawing> {
    val view = SkinSize(size.width / density.toDouble(), size.height / density.toDouble())
    return layers.map { layer ->
        val drawing = drawing(layer, view, pictures, tint)
        if (layer.cut == SkinShape.RECTANGLE) {
            drawing
        } else {
            val cut = outlinePath(layer.cut, SkinRect(0.0, 0.0, view.width, view.height), density)
            ({ clipPath(cut) { drawing() } })
        }
    }
}

private fun CacheDrawScope.drawing(layer: SkinLayer, view: SkinSize, pictures: SkinPictures?, tint: SkinTint): Drawing {
    val area = SkinPatches.area(view, layer)
    return when (val paint = layer.paint) {
        is SkinLayer.Paint.Color -> fill(area, paint.color.color.copy(alpha = paint.opacity.toFloat()))
        is SkinLayer.Paint.Line -> fill(bottom(area, paint.thickness), paint.color.color)
        is SkinLayer.Paint.Outline -> outline(layer.cut, area, paint.color, paint.thickness)
        is SkinLayer.Paint.TintedOutline ->
            outline(layer.cut, area, tinted(paint.standard, layer, tint), paint.thickness)
        is SkinLayer.Paint.Piece -> piece(pictures?.piece(paint.name), layer, area)
        is SkinLayer.Paint.Shaded -> piece(pictures?.tinted(paint.name, paint.color), layer, area)
        is SkinLayer.Paint.Tinted ->
            piece(pictures?.tinted(paint.name, tinted(paint.standard, layer, tint)), layer, area)
    }
}

/** The strip along the area's bottom a line of this thickness fills. */
private fun bottom(area: SkinRect, thickness: Double) =
    SkinRect(area.x, area.y + area.height - thickness, area.width, thickness)

/** The color a tinted layer draws in: the one the view asks for, or its own, shaded. */
private fun tinted(standard: HexColor, layer: SkinLayer, tint: SkinTint): HexColor =
    ((tint as? SkinTint.Color)?.color ?: standard).scaled(layer.shade)

private fun CacheDrawScope.fill(area: SkinRect, color: Color): Drawing {
    val corner = Offset((area.x * density).toFloat(), (area.y * density).toFloat())
    val size = Size((area.width * density).toFloat(), (area.height * density).toFloat())
    return { drawRect(color, corner, size) }
}

/** A line inside the shape's edge, as SwiftUI's `strokeBorder`. */
private fun CacheDrawScope.outline(shape: SkinShape, area: SkinRect, color: HexColor, thickness: Double): Drawing {
    val path = outlinePath(shape, SkinOutline.inset(area, thickness / 2), density)
    val stroke = Stroke((thickness * density).toFloat())
    return { drawPath(path, color.color, style = stroke) }
}

private fun CacheDrawScope.piece(image: ImageBitmap?, layer: SkinLayer, area: SkinRect): Drawing {
    image ?: return {}
    val piece = SkinSize(image.width.toDouble(), image.height.toDouble())
    val patches = SkinPixels.of(SkinPatches.of(piece, area, layer), density.toDouble())
    return {
        patches.forEach { patch ->
            drawImage(
                image,
                srcOffset = patch.source.offset, srcSize = patch.source.size,
                dstOffset = patch.destination.offset, dstSize = patch.destination.size,
                filterQuality = FilterQuality.High,
            )
        }
    }
}

private val PixelRect.offset: IntOffset get() = IntOffset(x, y)
private val PixelRect.size: IntSize get() = IntSize(width, height)

/** A shape's outline in [rect], in points, as a path in pixels at [density] pixels per point. */
private fun outlinePath(shape: SkinShape, rect: SkinRect, density: Float): Path = Path().apply {
    val corners = SkinOutline.corners(shape, rect)
    if (corners.isEmpty()) {
        val (left, top) = (rect.x * density).toFloat() to (rect.y * density).toFloat()
        addOval(Rect(left, top, left + (rect.width * density).toFloat(), top + (rect.height * density).toFloat()))
    } else {
        corners.forEachIndexed { index, corner ->
            val x = (corner.x * density).toFloat()
            val y = (corner.y * density).toFloat()
            if (index == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
}

/** A face's shape, to cut its content to: the kit's `SkinContentShape`. */
class SkinContentShape(private val shape: SkinShape) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val rect = SkinRect(0.0, 0.0, size.width.toDouble(), size.height.toDouble())
        return Outline.Generic(outlinePath(shape, rect, 1f))
    }
}
