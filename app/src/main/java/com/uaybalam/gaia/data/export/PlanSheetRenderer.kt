package com.uaybalam.gaia.data.export

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import androidx.core.graphics.createBitmap
import androidx.core.graphics.toColorInt
import androidx.core.graphics.withRotation
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.config.ExportConfig
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.sheet.PlanSheet
import com.uaybalam.gaia.core.sheet.SheetAlign
import com.uaybalam.gaia.core.sheet.SheetPaint
import com.uaybalam.gaia.core.sheet.SheetShape
import java.io.ByteArrayOutputStream
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Paints FR-36's PNG sheet: [PlanSheet]'s primitives on an Android Canvas, as PNG bytes. Blocking and allocation-heavy, so it runs
 * on Dispatchers.Default. Pin dots get a thin ink ring so white ones show on the white paper.
 */
object PlanSheetRenderer {
    fun render(sheet: PlanSheet): ByteArray {
        val bitmap = createBitmap(sheet.sizePx, sheet.sizePx)
        try {
            val canvas = Canvas(bitmap)
            canvas.drawColor(VisualConfig.SHEET_PAPER)
            sheet.shapes.forEach { draw(canvas, it) }
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.PNG, ExportConfig.PNG_QUALITY, out)
            return out.toByteArray()
        } finally {
            bitmap.recycle()
        }
    }

    private fun draw(canvas: Canvas, shape: SheetShape) {
        when (shape) {
            is SheetShape.Text -> text(canvas, shape)
            is SheetShape.Polygon -> polygon(canvas, shape)
            is SheetShape.Dot -> {
                val r = (shape.diameter / 2).toFloat()
                canvas.drawCircle(shape.at.x.toFloat(), shape.at.z.toFloat(), r, fill(shape.paint))
                canvas.drawCircle(shape.at.x.toFloat(), shape.at.z.toFloat(), r, stroke(SheetPaint.Ink, ExportConfig.DOT_RING_PX))
            }
            is SheetShape.Flag -> flag(canvas, shape)
            is SheetShape.NorthArrow -> northArrow(canvas, shape)
            is SheetShape.Line ->
                canvas.drawLine(shape.a.x.toFloat(), shape.a.z.toFloat(), shape.b.x.toFloat(), shape.b.z.toFloat(), stroke(shape.paint, shape.width))
        }
    }

    private fun text(canvas: Canvas, shape: SheetShape.Text) {
        val paint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = color(shape.paint)
                textSize = shape.size.toFloat()
                typeface = if (shape.bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                textAlign =
                    when (shape.align) {
                        SheetAlign.START -> Paint.Align.LEFT
                        SheetAlign.CENTER -> Paint.Align.CENTER
                        SheetAlign.END -> Paint.Align.RIGHT
                    }
            }
        // A top-aligned text's baseline is one ascent below its top.
        val baseline = if (shape.baseline) shape.y.toFloat() else shape.y.toFloat() - paint.fontMetrics.ascent
        canvas.drawText(shape.text, shape.x.toFloat(), baseline, paint)
    }

    private fun polygon(canvas: Canvas, shape: SheetShape.Polygon) {
        if (shape.points.size < 2) return
        val path = path(shape.points)
        shape.fill?.let { canvas.drawPath(path, fill(it)) }
        shape.stroke?.let { canvas.drawPath(path, stroke(it, shape.strokeWidth)) }
    }

    /** A cyan pennant on a pole whose foot is [SheetShape.Flag.at], its letter in the pennant (SP-05's flags, flat). */
    private fun flag(canvas: Canvas, shape: SheetShape.Flag) {
        val s = shape.size
        val foot = shape.at
        val top = Vec2(foot.x, foot.z - s * ExportConfig.FLAG_POLE_FACTOR)
        canvas.drawLine(foot.x.toFloat(), foot.z.toFloat(), top.x.toFloat(), top.z.toFloat(), stroke(SheetPaint.Ink, ExportConfig.FLAG_POLE_PX))
        val pennant = listOf(top, Vec2(top.x + s, top.z + s * ExportConfig.FLAG_TIP), Vec2(top.x, top.z + s * ExportConfig.FLAG_DEPTH))
        canvas.drawPath(path(pennant), fill(SheetPaint.Marker))
        val letter =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = VisualConfig.ON_FLAG_3D
                textSize = (s * ExportConfig.FLAG_LETTER).toFloat()
                typeface = Typeface.DEFAULT_BOLD
                textAlign = Paint.Align.CENTER
            }
        val baseline = (top.z + s * ExportConfig.FLAG_TIP).toFloat() - (letter.fontMetrics.ascent + letter.fontMetrics.descent) / 2
        canvas.drawText(shape.letter, (top.x + s * ExportConfig.FLAG_LETTER_X).toFloat(), baseline, letter)
    }

    /** An arrow turned [SheetShape.NorthArrow.angleDeg] clockwise from up, with "N" just past its tip. */
    private fun northArrow(canvas: Canvas, shape: SheetShape.NorthArrow) {
        val s = shape.size
        val c = shape.at
        canvas.withRotation(shape.angleDeg.toFloat(), c.x.toFloat(), c.z.toFloat()) {
            val arrow = listOf(Vec2(c.x, c.z - s / 2), Vec2(c.x + s * ExportConfig.ARROW_HALF_W, c.z + s * ExportConfig.ARROW_BACK), Vec2(c.x, c.z + s * ExportConfig.ARROW_NOTCH), Vec2(c.x - s * ExportConfig.ARROW_HALF_W, c.z + s * ExportConfig.ARROW_BACK))
            drawPath(path(arrow), fill(SheetPaint.Ink))
        }
        val n =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = VisualConfig.SHEET_INK
                textSize = ExportConfig.EDGE_LABEL_PX.toFloat()
                typeface = Typeface.DEFAULT_BOLD
                textAlign = Paint.Align.CENTER
            }
        val angle = Math.toRadians(shape.angleDeg)
        val reach = s / 2 + ExportConfig.LABEL_GAP_PX + ExportConfig.EDGE_LABEL_PX / 2
        val at = Vec2(c.x + sin(angle) * reach, c.z - cos(angle) * reach)
        canvas.drawText(N, at.x.toFloat(), at.z.toFloat() - (n.fontMetrics.ascent + n.fontMetrics.descent) / 2, n)
    }

    private fun path(points: List<Vec2>): Path =
        Path().apply {
            moveTo(points[0].x.toFloat(), points[0].z.toFloat())
            for (p in points.drop(1)) lineTo(p.x.toFloat(), p.z.toFloat())
            close()
        }

    private fun fill(paint: SheetPaint) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = color(paint)
        }

    private fun stroke(paint: SheetPaint, width: Double) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = width.toFloat()
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            color = color(paint)
        }

    private fun color(paint: SheetPaint): Int =
        when (paint) {
            SheetPaint.Ink -> VisualConfig.SHEET_INK
            SheetPaint.Muted -> VisualConfig.SHEET_MUTED
            SheetPaint.Boundary -> VisualConfig.SHEET_BOUNDARY
            SheetPaint.Marker -> VisualConfig.MARKER_3D
            is SheetPaint.Pin -> VisualConfig.pin3d(paint.kind)
            is SheetPaint.Swatch -> {
                val rgb = paint.hex.toColorInt() and RGB_MASK
                ((paint.alpha * ALPHA_MAX).roundToInt() shl ALPHA_SHIFT) or rgb
            }
        }

    private const val RGB_MASK = 0x00FFFFFF
    private const val ALPHA_MAX = 255.0
    private const val ALPHA_SHIFT = 24
    private const val N = "N"
}
