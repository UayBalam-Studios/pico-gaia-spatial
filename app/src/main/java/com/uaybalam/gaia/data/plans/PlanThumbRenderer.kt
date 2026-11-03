package com.uaybalam.gaia.data.plans

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.createBitmap
import androidx.core.graphics.toColorInt
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.config.ExportConfig
import com.uaybalam.gaia.core.config.PreviewConfig
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.map.MapScene
import com.uaybalam.gaia.core.map.MapShape
import com.uaybalam.gaia.core.preview.ThumbDrawing
import com.uaybalam.gaia.core.preview.ThumbFill
import com.uaybalam.gaia.core.preview.ThumbPolygon
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

/**
 * Paints a plan thumbnail (DATA-04) as PNG bytes: [preview] draws FR-43's default view from `ThumbLayout`, [map] the 2D map's
 * shapes top-down for MAP_2D builds, without flags or labels at this size. Blocking, so it runs on Dispatchers.Default.
 */
object PlanThumbRenderer {
    fun preview(drawing: ThumbDrawing): ByteArray =
        png(drawing.sizePx, VisualConfig.LAWN_3D) { canvas ->
            drawing.soil?.let { polygon(canvas, it) }
            drawing.boxes.forEach { box -> box.faces.forEach { polygon(canvas, it) } }
        }

    fun map(scene: MapScene, sizePx: Int): ByteArray =
        png(sizePx, VisualConfig.previewBase.toArgb()) { canvas ->
            for (shape in scene.shapes) {
                when (shape) {
                    is MapShape.Polygon -> {
                        if (shape.points.size < 2) continue
                        val path = path(shape.points)
                        shape.fill?.let { canvas.drawPath(path, fill(VisualConfig.mapColor(it).toArgb())) }
                        shape.stroke?.let { canvas.drawPath(path, stroke(VisualConfig.mapColor(it).toArgb(), shape.strokeWidth)) }
                    }
                    is MapShape.Line ->
                        canvas.drawLine(shape.a.x.toFloat(), shape.a.z.toFloat(), shape.b.x.toFloat(), shape.b.z.toFloat(), stroke(VisualConfig.mapColor(shape.paint).toArgb(), shape.width))
                    is MapShape.Dot -> canvas.drawCircle(shape.at.x.toFloat(), shape.at.z.toFloat(), (shape.diameter / 2).toFloat(), fill(VisualConfig.mapColor(shape.paint).toArgb()))
                    is MapShape.Flag, is MapShape.Label -> Unit
                }
            }
        }

    private fun png(sizePx: Int, background: Int, draw: (Canvas) -> Unit): ByteArray {
        val bitmap = createBitmap(sizePx, sizePx)
        try {
            val canvas = Canvas(bitmap)
            canvas.drawColor(background)
            draw(canvas)
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.PNG, ExportConfig.PNG_QUALITY, out)
            return out.toByteArray()
        } finally {
            bitmap.recycle()
        }
    }

    private fun polygon(canvas: Canvas, polygon: ThumbPolygon) {
        if (polygon.points.size < 2) return
        val path = path(polygon.points)
        canvas.drawPath(path, fill(color(polygon.fill)))
        polygon.stroke?.let { canvas.drawPath(path, stroke(color(it), polygon.strokePx)) }
    }

    private fun color(fill: ThumbFill): Int =
        when (fill) {
            ThumbFill.Soil -> VisualConfig.SOIL_3D
            ThumbFill.Edging -> VisualConfig.EDGING_3D
            is ThumbFill.Swatch -> {
                val argb = fill.hex.toColorInt()
                if (fill.shaded) shade(argb, PreviewConfig.THUMB_SIDE_SHADE) else argb
            }
        }

    /** The color's red, green and blue times [factor], for an item's sides. */
    private fun shade(argb: Int, factor: Double): Int {
        fun channel(shift: Int) = (((argb shr shift) and CHANNEL) * factor).roundToInt().coerceIn(0, CHANNEL) shl shift
        return (argb and ALPHA_MASK) or channel(RED) or channel(GREEN) or channel(BLUE)
    }

    private fun path(points: List<Vec2>): Path =
        Path().apply {
            moveTo(points[0].x.toFloat(), points[0].z.toFloat())
            for (p in points.drop(1)) lineTo(p.x.toFloat(), p.z.toFloat())
            close()
        }

    private fun fill(color: Int) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            this.color = color
        }

    private fun stroke(color: Int, width: Double) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = width.toFloat()
            strokeJoin = Paint.Join.ROUND
            this.color = color
        }

    private const val CHANNEL = 0xFF
    private const val ALPHA_MASK = 0xFF shl 24
    private const val RED = 16
    private const val GREEN = 8
    private const val BLUE = 0
}
