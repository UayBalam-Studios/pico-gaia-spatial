package com.uaybalam.gaia.ecs

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.graphics.createBitmap
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.config.LabelConfig
import com.uaybalam.gaia.core.mesh.AtlasCell
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * The 1024² label atlas (SP-05): each unique string in white, or amber for one in [amber], on a rounded black plate at 55%,
 * packed in rows. Strings that don't fit are left out of [Drawn.cells]. One atlas per caller; it runs on Dispatchers.Default.
 */
class LabelAtlas(private val amber: Set<String> = emptySet()) {
    private val text =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.DEFAULT_BOLD
            textSize = LabelConfig.TEXT_PX.toFloat()
            color = Color.WHITE
        }
    private val plate =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            alpha = (LabelConfig.PLATE_ALPHA * OPAQUE).roundToInt()
        }

    /** A cell's aspect ratio (width over height) comes from [cells]'s pixel sizes. */
    class Drawn(val bitmap: Bitmap, val cells: Map<String, AtlasCell>)

    fun draw(strings: Collection<String>): Drawn {
        val size = LabelConfig.ATLAS_PX
        val rowHeight = LabelConfig.CELL_HEIGHT_PX
        val bitmap = createBitmap(size, size)
        val canvas = Canvas(bitmap)
        val baseline = rowHeight / 2f - (text.descent() + text.ascent()) / 2f
        val cells = LinkedHashMap<String, AtlasCell>()
        var x = 0
        var y = 0
        for (string in strings) {
            val width = ceil(text.measureText(string)).toInt() + 2 * LabelConfig.CELL_PAD_PX
            if (x + width > size) {
                x = 0
                y += rowHeight
            }
            if (y + rowHeight > size || width > size) continue
            val radius = rowHeight * PLATE_RADIUS
            canvas.drawRoundRect(RectF(x.toFloat(), y.toFloat(), (x + width).toFloat(), (y + rowHeight).toFloat()), radius, radius, plate)
            text.color = if (string in amber) VisualConfig.WARNING_3D else Color.WHITE
            canvas.drawText(string, (x + LabelConfig.CELL_PAD_PX).toFloat(), y + baseline, text)
            cells[string] = AtlasCell(x / size.toFloat(), y / size.toFloat(), (x + width) / size.toFloat(), (y + rowHeight) / size.toFloat())
            x += width
        }
        return Drawn(bitmap, cells)
    }

    private companion object {
        const val OPAQUE = 255
        const val PLATE_RADIUS = 0.25f
    }
}
