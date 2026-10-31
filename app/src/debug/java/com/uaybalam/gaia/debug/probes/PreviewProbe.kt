package com.uaybalam.gaia.debug.probes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.pico.spatial.core.container.SpatialViewContent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ViewCoordinateSpace
import com.pico.spatial.core.ecs.resource.Resource
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.content.SpatialViewAttachments
import com.pico.spatial.ui.foundation.gesture.TargetEntity
import com.pico.spatial.ui.foundation.gesture.detectSpatialDragGesture
import com.pico.spatial.ui.foundation.gesture.detectSpatialTapGesture
import com.pico.spatial.ui.platform.LengthUnit
import com.pico.spatial.ui.platform.LocalPhysicalLengthConverter
import com.uaybalam.gaia.config.PlatformConfig
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.geom.Quat
import com.uaybalam.gaia.ecs.MaterialSet
import com.uaybalam.gaia.ecs.setPosition
import com.uaybalam.gaia.ecs.toSdk
import com.uaybalam.gaia.ecs.transform
import com.uaybalam.gaia.log.GaiaLog

/**
 * Phase 1's preview probe (task 13; FR-41, FR-43): can a `SpatialView` inside PlannerWindow's main area carry Phase 6's 3D
 * preview? A 0.10 m cube at the view's center, a tilted plate below it, a 0.10 m reference bar under the plate beside a
 * Compose bar of 0.10 × `WINDOW_DP_PER_M` dp, and one attachment label. It logs
 * `probe_preview rendered attach tap drag bg dp_per_m` whenever one of those answers changes.
 */
@Composable
fun PreviewProbeView(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val converter = LocalPhysicalLengthConverter.current
    val scene = remember { PreviewProbeScene() }
    scene.dpPerMeter = converter.lengthToDp(1f, LengthUnit.Meters).value.toDouble()
    val centerPx = with(density) { Vector3(UiConfig.MAIN_WIDTH.toPx() / 2, UiConfig.BODY_HEIGHT.toPx() / 2, 0f) }
    DisposableEffect(scene) { onDispose(scene::dispose) }

    Box(
        modifier =
            modifier
                .clip(RoundedCornerShape(UiConfig.MAIN_CORNER))
                .background(Brush.verticalGradient(VisualConfig.previewBackdrop)),
    ) {
        val targets = remember { TargetEntity.any() }
        SpatialView(
            modifier =
                Modifier.fillMaxSize()
                    .pointerInput(Unit) { detectSpatialTapGesture(context, targets) { scene.onTap(it.targetEntity, it.position.x, it.position.y) } }
                    .pointerInput(Unit) {
                        detectSpatialDragGesture(context, targets) { scene.onDrag(it.targetEntity, it.dragAmount.x, it.dragAmount.y) }
                    },
            attachments = {
                AttachmentPanel(LABEL_ID) {
                    Text(text = LABEL_TEXT, color = PicoTheme.colorScheme.labelPrimary, style = PicoTheme.typography.bodySmall)
                }
            },
            initial = { content, attachments -> scene.build(content, attachments, centerPx) },
        )
        Box(
            modifier =
                Modifier.align(Alignment.BottomStart)
                    .padding(UiConfig.SECTION_GAP)
                    .width((BAR_M * PlatformConfig.WINDOW_DP_PER_M).dp)
                    .height(BAR_HEIGHT.dp)
                    .background(VisualConfig.white),
        )
    }
}

private class PreviewProbeScene {
    private val root = Entity()
    private val resources = mutableListOf<Resource>()
    private var cube: Entity? = null
    private var plate: Entity? = null
    private var rendered = false
    private var attached = false
    private var tapped = false
    private var dragged = false

    var dpPerMeter = 0.0

    fun build(content: SpatialViewContent, attachments: SpatialViewAttachments, centerPx: Vector3) {
        val center =
            runCatching {
                content.convertPosition(centerPx, ViewCoordinateSpace.Local, content.localSpatialCoordinateSpace)
            }.getOrNull() ?: Vector3(0f, 0f, 0f)
        root.setPosition(center.x.toDouble(), center.y.toDouble(), center.z.toDouble())
        content.addEntity(root)
        val gray = MaterialSet.unlit(Color4(GRAY, GRAY, GRAY, 1f))
        val cubeEntity = ProbeShapes.box(CUBE_M, CUBE_M, CUBE_M, gray, 0.0, 0.0, 0.0, "PH_probe_preview_cube", resources)
        ProbeShapes.makeInteractable(cubeEntity, CUBE_M, CUBE_M, CUBE_M)
        root.addChild(cubeEntity)
        cube = cubeEntity

        val green = MaterialSet.unlit(Color4(GREEN_R, GREEN_G, GREEN_B, 1f))
        val plateEntity = ProbeShapes.box(PLATE_M, PLATE_T_M, PLATE_M, green, 0.0, PLATE_Y_M, 0.0, "PH_probe_preview_plate", resources)
        plateEntity.transform.setQuaternion(Quat.aboutX(Math.toRadians(PLATE_TILT_DEG)).toSdk())
        ProbeShapes.makeInteractable(plateEntity, PLATE_M, PLATE_T_M, PLATE_M)
        root.addChild(plateEntity)
        plate = plateEntity

        val white = MaterialSet.unlit(Color4(1f, 1f, 1f, 1f))
        root.addChild(ProbeShapes.box(BAR_M, BAR_T_M, BAR_T_M, white, 0.0, BAR_Y_M, 0.0, "PH_probe_preview_bar", resources))

        val label = attachments.entity(LABEL_ID)
        if (label != null) {
            label.setPosition(0.0, LABEL_UP_M, 0.0)
            root.addChild(label)
            attached = true
        }
        rendered = true
        report()
    }

    fun onTap(target: Entity?, x: Float, y: Float) {
        if (target != cube) return
        GaiaLog.evt("probe_preview_tap", "raw_x" to x, "raw_y" to y)
        if (!tapped) {
            tapped = true
            report()
        }
    }

    fun onDrag(target: Entity?, dx: Float, dy: Float) {
        if (target != plate) return
        GaiaLog.evt("probe_preview_drag", "raw_dx" to dx, "raw_dy" to dy)
        if (!dragged) {
            dragged = true
            report()
        }
    }

    fun dispose() {
        root.destroy()
        resources.forEach { runCatching { it.close() } }
        resources.clear()
    }

    private fun report() {
        GaiaLog.evt(
            "probe_preview",
            "rendered" to rendered,
            "attach" to attached,
            "tap" to tapped,
            "drag" to dragged,
            "bg" to PlatformConfig.PREVIEW_BG,
            "dp_per_m" to dpPerMeter,
        )
    }
}

private const val LABEL_ID = 1
private const val LABEL_TEXT = "10.00 m"
private const val LABEL_UP_M = 0.06
private const val CUBE_M = 0.10
private const val PLATE_M = 0.30
private const val PLATE_T_M = 0.02
private const val PLATE_Y_M = -0.08
private const val PLATE_TILT_DEG = 33.0
private const val BAR_M = 0.10
private const val BAR_T_M = 0.005
private const val BAR_Y_M = -0.16
private const val BAR_HEIGHT = 6
private const val GRAY = 0.7f
private const val GREEN_R = 0.549f
private const val GREEN_G = 0.757f
private const val GREEN_B = 0.329f
