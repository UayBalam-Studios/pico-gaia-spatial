package com.uaybalam.gaia.ui.stage.garden.dock

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.catalog.Catalog
import com.uaybalam.gaia.core.config.DockConfig
import com.uaybalam.gaia.core.garden.MarkerId
import com.uaybalam.gaia.core.garden.UserPose
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.map.MapLayout
import com.uaybalam.gaia.core.map.MapTransform
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.units.Units
import com.uaybalam.gaia.domain.NoticeKey
import com.uaybalam.gaia.ui.stage.garden.notice.noticeString
import com.uaybalam.gaia.ui.theme.GaiaType
import kotlin.math.min

/**
 * The mini-map (UI-15, FR-32 MINI): heading-up, 15 m to the rim, with markers, footprints and the user. [user] is refreshed
 * at `MINIMAP_HZ` and read only in the draw phase, so the map redraws without recomposing. Below it, the latest notice or
 * the distance to the nearer marker. Without a head pose it centers on marker A, plan-up (FR-30).
 */
@Composable
fun MiniMap(
    plan: Plan,
    catalog: Catalog?,
    selectedUid: String?,
    notice: NoticeKey?,
    breakMinutes: Int?,
    user: State<UserPose?>,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        val letters =
            remember {
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = Typeface.DEFAULT_BOLD
                    textAlign = Paint.Align.CENTER
                    color = VisualConfig.onMarker.toArgb()
                }
            }
        Canvas(Modifier.size(UiConfig.DOCK_MAP)) {
            val pose = user.value
            val radius = min(size.width, size.height) / 2
            drawCircle(color = VisualConfig.mapDisc, radius = radius)
            val widthDp = size.width.toDouble() / density
            val heightDp = size.height.toDouble() / density
            val markerA = plan.site.marker(MarkerId.A)?.let { Vec2(it.x, it.z) } ?: Vec2.ZERO
            val map =
                if (pose != null) {
                    MapLayout.mini(pose.position, pose.headingDeg, widthDp, heightDp)
                } else {
                    MapLayout.miniPlanUp(markerA, widthDp, heightDp)
                }
            val disc = Path().apply { addOval(androidx.compose.ui.geometry.Rect(Offset.Zero, size)) }
            clipPath(disc) {
                drawRings(radius)
                drawFootprints(plan, catalog, selectedUid, map)
                drawMarkers(plan, map, letters)
            }
            drawCircle(color = VisualConfig.mapRim, radius = radius, style = Stroke(UiConfig.DOCK_MAP_RIM.toPx()))
            if (pose != null) drawUserArrow()
        }
        Spacer(Modifier.height(UiConfig.DOCK_STATUS_GAP))
        StatusLine(plan, notice, breakMinutes, user)
    }
}

private fun DrawScope.drawRings(radius: Float) {
    val perMeter = (radius - DockConfig.MINIMAP_MARGIN_DP.toFloat() * density) / DockConfig.MINIMAP_RADIUS_M.toFloat()
    var ring = RING_STEP_M
    while (ring < DockConfig.MINIMAP_RADIUS_M) {
        drawCircle(color = VisualConfig.mapRing, radius = ring.toFloat() * perMeter, style = Stroke(UiConfig.DOCK_MAP_RIM.toPx()))
        ring += RING_STEP_M
    }
}

private fun DrawScope.toPx(map: MapTransform, p: Vec2): Offset {
    val canvas = map.toCanvas(p)
    return Offset(canvas.x.toFloat() * density, canvas.z.toFloat() * density)
}

private fun DrawScope.drawFootprints(plan: Plan, catalog: Catalog?, selectedUid: String?, map: MapTransform) {
    if (catalog == null) return
    for (item in plan.items) {
        val type = catalog[item.typeId] ?: continue
        val corners = item.footprint(type).corners()
        val path =
            Path().apply {
                val first = toPx(map, corners[0])
                moveTo(first.x, first.y)
                for (i in 1 until corners.size) {
                    val next = toPx(map, corners[i])
                    lineTo(next.x, next.y)
                }
                close()
            }
        drawPath(path, color = VisualConfig.swatch(type.swatch).copy(alpha = FOOTPRINT_ALPHA))
        if (item.uid == selectedUid) {
            drawPath(path, color = VisualConfig.selection, style = Stroke(SELECTED_EDGE_DP * density))
        } else {
            drawPath(path, color = VisualConfig.mapFootprintEdge, style = Stroke(EDGE_DP * density))
        }
    }
}

private fun DrawScope.drawMarkers(plan: Plan, map: MapTransform, letters: Paint) {
    val radius = MARKER_DP / 2 * density
    letters.textSize = LETTER_DP * density
    for (marker in plan.site.markers) {
        val at = toPx(map, Vec2(marker.x, marker.z))
        drawCircle(color = VisualConfig.marker, radius = radius, center = at)
        val baseline = at.y - (letters.descent() + letters.ascent()) / 2
        drawIntoCanvas { it.nativeCanvas.drawText(marker.id.name, at.x, baseline, letters) }
    }
}

private fun DrawScope.drawUserArrow() {
    val c = Offset(size.width / 2, size.height / 2)
    val h = ARROW_HALF_DP * density
    val arrow =
        Path().apply {
            moveTo(c.x, c.y - h)
            lineTo(c.x + h * ARROW_WIDTH, c.y + h)
            lineTo(c.x, c.y + h * ARROW_NOTCH)
            lineTo(c.x - h * ARROW_WIDTH, c.y + h)
            close()
        }
    drawPath(arrow, color = VisualConfig.white)
}

@Composable
private fun StatusLine(plan: Plan, notice: NoticeKey?, breakMinutes: Int?, user: State<UserPose?>) {
    val text =
        when {
            notice != null -> noticeString(notice, breakMinutes)
            else -> nearestMarker(plan, user.value)
        } ?: return
    Row(
        horizontalArrangement = Arrangement.spacedBy(UiConfig.BUTTON_ICON_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_gaia_marker_pin),
            contentDescription = null,
            tint = VisualConfig.marker,
            modifier = Modifier.size(UiConfig.DOCK_STATUS_ICON),
        )
        Text(text = text, color = PicoTheme.colorScheme.labelSecondary, style = GaiaType.body, maxLines = 2)
    }
}

@Composable
private fun nearestMarker(plan: Plan, user: UserPose?): String? {
    if (user == null) return null
    val nearest = plan.site.markers.minByOrNull { user.position.distanceTo(Vec2(it.x, it.z)) } ?: return null
    val distance = Units.lengthShort(user.position.distanceTo(Vec2(nearest.x, nearest.z)), plan.units)
    return stringResource(R.string.you_are_from, distance, nearest.id.name)
}

private const val RING_STEP_M = 5.0
private const val ARROW_HALF_DP = 16f
private const val ARROW_WIDTH = 0.7f
private const val ARROW_NOTCH = 0.45f
private const val FOOTPRINT_ALPHA = 0.8f
private const val SELECTED_EDGE_DP = 3f
private const val EDGE_DP = 1f
private const val MARKER_DP = 18f
private const val LETTER_DP = 12f
