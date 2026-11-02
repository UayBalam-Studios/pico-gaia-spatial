package com.uaybalam.gaia.ecs

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.core.graphics.createBitmap
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.config.PlotConfig
import com.uaybalam.gaia.core.mesh.AtlasCell
import com.uaybalam.gaia.core.plan.Corners

/**
 * The corner flags' letters (SP-05): a yellow and an orange cell for each of the 64 possible corners, in one bitmap, so every flag
 * shares one texture instead of one each. It's drawn once a visit, off the main thread.
 */
object FlagAtlas {
    private const val WIDTH_PX = 1024
    private const val HEIGHT_PX = 512
    private const val CELL_W_PX = 64
    private const val CELL_H_PX = 45
    private const val COLUMNS = WIDTH_PX / CELL_W_PX
    private const val TEXT_SCALE = 0.7f

    fun cell(corner: Int, selected: Boolean): AtlasCell {
        val slot = corner + if (selected) PlotConfig.MAX_VERTICES else 0
        val x = slot % COLUMNS * CELL_W_PX
        val y = slot / COLUMNS * CELL_H_PX
        return AtlasCell(
            x / WIDTH_PX.toFloat(),
            y / HEIGHT_PX.toFloat(),
            (x + CELL_W_PX) / WIDTH_PX.toFloat(),
            (y + CELL_H_PX) / HEIGHT_PX.toFloat(),
        )
    }

    fun draw(): Bitmap {
        val bitmap = createBitmap(WIDTH_PX, HEIGHT_PX)
        val canvas = Canvas(bitmap)
        val fill = Paint()
        val text =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = VisualConfig.ON_FLAG_3D
                typeface = Typeface.DEFAULT_BOLD
                textSize = CELL_H_PX * TEXT_SCALE
                textAlign = Paint.Align.CENTER
            }
        val baseline = CELL_H_PX / 2f - (text.descent() + text.ascent()) / 2f
        for (selected in listOf(false, true)) {
            fill.color = if (selected) VisualConfig.SELECTED_CORNER_3D else VisualConfig.SELECTION_3D
            for (corner in 0 until PlotConfig.MAX_VERTICES) {
                val slot = corner + if (selected) PlotConfig.MAX_VERTICES else 0
                val x = (slot % COLUMNS * CELL_W_PX).toFloat()
                val y = (slot / COLUMNS * CELL_H_PX).toFloat()
                canvas.drawRect(x, y, x + CELL_W_PX, y + CELL_H_PX, fill)
                canvas.drawText(Corners.letter(corner), x + CELL_W_PX / 2f, y + baseline, text)
            }
        }
        return bitmap
    }
}
