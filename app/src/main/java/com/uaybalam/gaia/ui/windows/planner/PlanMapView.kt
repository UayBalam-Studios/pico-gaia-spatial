package com.uaybalam.gaia.ui.windows.planner

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.config.MapConfig
import com.uaybalam.gaia.core.garden.AlignMath
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.map.MapScene
import com.uaybalam.gaia.core.map.MapShape
import com.uaybalam.gaia.core.map.ScaleBar
import com.uaybalam.gaia.core.plan.North
import com.uaybalam.gaia.core.units.UnitSystem
import com.uaybalam.gaia.ui.windows.planner.preview.PreviewCompass
import kotlin.math.atan2

/** The 2D map's buttons and gestures (UI-11b, FR-40). Canvas points are dp from the map's top left. */
class MapActions(
    val onTap: (Vec2) -> Unit,
    val onDragStart: (Vec2) -> Unit,
    val onDrag: (Double, Double) -> Unit,
    val onDragEnd: (Boolean) -> Unit,
    val onZoomIn: () -> Unit,
    val onZoomOut: () -> Unit,
    val onFit: () -> Unit,
    val onNorthUp: () -> Unit,
    val onDrawn: (Long, Int) -> Unit,
)

/**
 * The 2D plan map (UI-11b, FR-32 PLAN): [scene]'s shapes on a Canvas, drawn again only when the scene changes, with the scale
 * bar at the bottom left and the north arrow at the top right when north is known; the buttons at the top left. A tap goes
 * through FR-32's hit test; a drag pans, or moves the selected item when it starts on it (FR-40). [overlay] holds the import
 * preview's card.
 */
@Composable
fun PlanMapView(
    scene: MapScene,
    units: UnitSystem,
    northBearingDeg: Double?,
    northUp: Boolean,
    actions: MapActions,
    modifier: Modifier = Modifier,
    overlay: @Composable BoxScope.() -> Unit = {},
) {
    val text = remember { textPaint() }
    Box(modifier.clip(RoundedCornerShape(UiConfig.MAIN_CORNER)).background(VisualConfig.inspectorFill)) {
        Canvas(
            Modifier.fillMaxSize()
                .pointerInput(actions) { detectTapGestures { actions.onTap(Vec2(it.x / density.toDouble(), it.y / density.toDouble())) } }
                .pointerInput(actions) {
                    detectDragGestures(
                        onDragStart = { actions.onDragStart(Vec2(it.x / density.toDouble(), it.y / density.toDouble())) },
                        onDragEnd = { actions.onDragEnd(false) },
                        onDragCancel = { actions.onDragEnd(true) },
                    ) { change, amount ->
                        change.consume()
                        actions.onDrag(amount.x / density.toDouble(), amount.y / density.toDouble())
                    }
                },
        ) {
            val started = System.nanoTime()
            drawShapes(scene, text)
            drawScaleBar(scene, units, text)
            actions.onDrawn(System.nanoTime() - started, scene.shapes.size)
        }
        northBearingDeg?.let {
            PreviewCompass(northAngle(it, scene.transform.phiDeg), onClick = null, Modifier.align(Alignment.TopEnd).padding(UiConfig.MAIN_INSET))
        }
        val buttons =
            listOfNotNull(
                ToolbarButton(R.drawable.ic_gaia_zoom_out, R.string.zoom_out, actions.onZoomOut),
                ToolbarButton(R.drawable.ic_gaia_zoom_in, R.string.zoom_in, actions.onZoomIn),
                ToolbarButton(R.drawable.ic_gaia_fit, R.string.fit_view, actions.onFit),
                northBearingDeg?.let { ToolbarButton(R.drawable.ic_gaia_compass, R.string.north_up, actions.onNorthUp, northUp) },
            )
        MainToolbar(R.string.map_toolbar, listOf(buttons), Modifier.align(Alignment.TopStart).padding(UiConfig.MAIN_INSET))
        overlay()
    }
}

private fun textPaint(): Paint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
        color = VisualConfig.white.toArgb()
    }

private fun DrawScope.px(p: Vec2): Offset = Offset(p.x.toFloat() * density, p.z.toFloat() * density)

private fun DrawScope.drawShapes(scene: MapScene, text: Paint) {
    for (shape in scene.shapes) {
        when (shape) {
            is MapShape.Polygon -> {
                if (shape.points.size < MIN_POLYGON) continue
                val path =
                    Path().apply {
                        shape.points.forEachIndexed { i, p -> px(p).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } }
                        close()
                    }
                shape.fill?.let { drawPath(path, VisualConfig.mapColor(it)) }
                shape.stroke?.let { drawPath(path, VisualConfig.mapColor(it), style = Stroke(shape.strokeWidth.toFloat() * density)) }
            }
            is MapShape.Line -> drawLine(VisualConfig.mapColor(shape.paint), px(shape.a), px(shape.b), shape.width.toFloat() * density)
            is MapShape.Dot -> {
                val radius = shape.diameter.toFloat() * density / 2
                drawCircle(VisualConfig.mapColor(shape.paint), radius, px(shape.at))
                drawCircle(VisualConfig.white, radius, px(shape.at), style = Stroke(DOT_EDGE_DP * density))
            }
            is MapShape.Flag -> drawFlag(shape, text)
            is MapShape.Label -> drawLabel(shape.text, px(shape.at), text)
        }
    }
}

/** A marker's flag (UI-11b): a pole from the spot and a cyan flag with the letter. */
private fun DrawScope.drawFlag(flag: MapShape.Flag, text: Paint) {
    val at = px(flag.at)
    val size = flag.size.toFloat() * density
    val top = Offset(at.x, at.y - size * FLAG_POLE)
    drawLine(VisualConfig.marker, at, top, POLE_DP * density)
    drawRect(VisualConfig.marker, top, Size(size, size * FLAG_HEIGHT))
    text.color = VisualConfig.onMarker.toArgb()
    text.textSize = UiConfig.MAP_LABEL_TEXT.toPx()
    val center = Offset(top.x + size / 2, top.y + size * FLAG_HEIGHT / 2)
    drawIntoCanvas { it.nativeCanvas.drawText(flag.letter, center.x, center.y - (text.descent() + text.ascent()) / 2, text) }
    text.color = VisualConfig.white.toArgb()
}

/** White bold text on a dark plate, just above [at]. */
private fun DrawScope.drawLabel(label: String, at: Offset, text: Paint) {
    text.color = VisualConfig.white.toArgb()
    text.textSize = UiConfig.MAP_LABEL_TEXT.toPx()
    val width = text.measureText(label)
    val padH = UiConfig.LABEL_PADDING_H.toPx()
    val padV = UiConfig.LABEL_PADDING_V.toPx()
    val height = text.descent() - text.ascent()
    val baseline = at.y - UiConfig.MAP_LABEL_LIFT.toPx()
    val plateTop = baseline + text.ascent() - padV
    drawRoundRect(
        VisualConfig.labelPlate,
        Offset(at.x - width / 2 - padH, plateTop),
        Size(width + 2 * padH, height + 2 * padV),
        CornerRadius(UiConfig.LABEL_CORNER.toPx()),
    )
    drawIntoCanvas { it.nativeCanvas.drawText(label, at.x, baseline, text) }
}

/** FR-32's scale bar at the bottom left, at most `SCALE_BAR_MAX_DP` long. */
private fun DrawScope.drawScaleBar(scene: MapScene, units: UnitSystem, text: Paint) {
    val bar = ScaleBar.pick(scene.transform.scale, units, MapConfig.SCALE_BAR_MAX_DP)
    val inset = UiConfig.MAIN_INSET.toPx()
    val start = Offset(inset, size.height - inset)
    val end = Offset(start.x + bar.length.toFloat() * density, start.y)
    val tick = UiConfig.MAP_SCALE_TICK.toPx()
    val width = UiConfig.MAP_SCALE_BAR.toPx()
    drawLine(VisualConfig.white, start, end, width)
    drawLine(VisualConfig.white, start, Offset(start.x, start.y - tick), width)
    drawLine(VisualConfig.white, end, Offset(end.x, end.y - tick), width)
    drawLabel(bar.text, Offset((start.x + end.x) / 2, start.y - tick), text)
}

/** Where north points on the map, clockwise from up (UI-11b). */
private fun northAngle(northDeg: Double, phiDeg: Double): Double {
    val turned = AlignMath.rotate(phiDeg, North.direction(northDeg))
    return Math.toDegrees(atan2(turned.x, -turned.z))
}

private const val MIN_POLYGON = 3
private const val DOT_EDGE_DP = 1.5f
private const val POLE_DP = 2f
private const val FLAG_POLE = 1.4f
private const val FLAG_HEIGHT = 0.8f
