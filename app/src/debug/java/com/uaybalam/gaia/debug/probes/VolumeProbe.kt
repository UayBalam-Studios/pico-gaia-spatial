package com.uaybalam.gaia.debug.probes

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import com.pico.spatial.ui.platform.LocalVolumeViewPointManager
import com.uaybalam.gaia.core.config.VolumeConfig
import com.uaybalam.gaia.core.mesh.BoxMeshBuilder
import com.uaybalam.gaia.ecs.MaterialSet
import com.uaybalam.gaia.ecs.MeshFactory
import com.uaybalam.gaia.ecs.setPosition
import com.uaybalam.gaia.log.GaiaLog
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/**
 * The Garden volume's probe: what a Volumetric WindowContainer gives the 3D preview. It logs where the view's corners sit in
 * content meters (`probe_volume_space`), its dp per meter, size and host Activity (`probe_volume_view`) and each viewpoint
 * (`probe_volume_viewpoint`). It shows a 0.10 m gray cube at the content origin, a green plate on the volume's floor, a red
 * cube across its right bound and a blue one past it (does the volume clip?), a yellow cube across its front bound and an
 * attachment label. Taps and drags on any of them log `probe_volume_tap` and `probe_volume_drag`, raw.
 */
@Composable
fun VolumeProbeView(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val converter = LocalPhysicalLengthConverter.current
    val viewpoints = LocalVolumeViewPointManager.current
    val viewpoint by viewpoints.viewpoint
    val scene = remember { VolumeProbeScene() }
    val dpPerMeter = converter.lengthToDp(1f, LengthUnit.Meters).value
    val sizePx =
        Vector3(
            (VolumeConfig.WIDTH_M * dpPerMeter * density).toFloat(),
            (VolumeConfig.HEIGHT_M * dpPerMeter * density).toFloat(),
            (VolumeConfig.DEPTH_M * dpPerMeter * density).toFloat(),
        )
    LaunchedEffect(viewpoint) {
        GaiaLog.evt("probe_volume_viewpoint", "viewpoint" to viewpoint.name.lowercase(), "value" to viewpoint.value)
    }
    LaunchedEffect(Unit) {
        val activity = context.activity()
        GaiaLog.evt(
            "probe_volume_view",
            "dp_per_m" to dpPerMeter,
            "density" to density,
            "w_px" to sizePx.x,
            "h_px" to sizePx.y,
            "d_px" to sizePx.z,
            "activity" to activity?.javaClass?.simpleName,
            "task" to activity?.taskId,
            "instance" to activity?.let { System.identityHashCode(it) },
        )
    }
    DisposableEffect(scene) { onDispose(scene::dispose) }
    val targets = remember { TargetEntity.any() }
    SpatialView(
        modifier =
            modifier
                .onSizeChanged { GaiaLog.evt("probe_volume_size", "w_px" to it.width, "h_px" to it.height) }
                .pointerInput(Unit) {
                    detectSpatialTapGesture(context, targets) {
                        scene.onTap(it.targetEntity, Vector3(it.position.x, it.position.y, it.position.z))
                    }
                }
                .pointerInput(Unit) {
                    detectSpatialDragGesture(context, targets) {
                        scene.onDrag(it.targetEntity, Vector3(it.dragAmount.x, it.dragAmount.y, it.dragAmount.z))
                    }
                },
        attachments = {
            AttachmentPanel(LABEL_ID) {
                Text(text = LABEL_TEXT, color = PicoTheme.colorScheme.labelPrimary, style = PicoTheme.typography.bodySmall)
            }
        },
        initial = { content, attachments -> scene.build(content, attachments, sizePx) },
    )
}

private fun Context.activity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

private class VolumeProbeScene {
    private val root = Entity()
    private val resources = mutableListOf<Resource>()
    private val names = mutableMapOf<Entity, String>()

    /** Meshes are made off Main and in parallel: each creation waits for a frame (Phase 4), and the app's containers share Main. */
    suspend fun build(content: SpatialViewContent, attachments: SpatialViewAttachments, sizePx: Vector3) {
        fun toContent(x: Float, y: Float, z: Float): Vector3? =
            runCatching { content.convertPosition(Vector3(x, y, z), ViewCoordinateSpace.Local, content.localSpatialCoordinateSpace) }
                .getOrNull()
        val topLeftBack = toContent(0f, 0f, 0f)
        val bottomRightBack = toContent(sizePx.x, sizePx.y, 0f)
        val centerBack = toContent(sizePx.x / 2, sizePx.y / 2, 0f)
        val centerFront = toContent(sizePx.x / 2, sizePx.y / 2, sizePx.z)
        GaiaLog.evt(
            "probe_volume_space",
            "tl_back" to topLeftBack?.text(),
            "br_back" to bottomRightBack?.text(),
            "c_back" to centerBack?.text(),
            "c_front" to centerFront?.text(),
        )
        val right = bottomRightBack?.x?.toDouble() ?: (VolumeConfig.WIDTH_M / 2)
        val bottom = bottomRightBack?.y?.toDouble() ?: (-VolumeConfig.HEIGHT_M / 2)
        val front = centerBack?.z?.let { -it.toDouble() } ?: (VolumeConfig.DEPTH_M / 2)
        val boxes =
            listOf(
                Box("origin", CUBE_M, CUBE_M, CUBE_M, Color4(GRAY, GRAY, GRAY, 1f), 0.0, 0.0, 0.0),
                Box("floor", PLATE_M, PLATE_T_M, PLATE_M, Color4(GREEN_R, GREEN_G, GREEN_B, 1f), 0.0, bottom + PLATE_T_M, 0.0),
                Box("across_right", CUBE_M, CUBE_M, CUBE_M, Color4(1f, 0f, 0f, 1f), right, 0.0, 0.0),
                Box("past_right", CUBE_M, CUBE_M, CUBE_M, Color4(0f, 0f, 1f, 1f), right + OUTSIDE_M, 0.0, 0.0),
                Box("across_front", CUBE_M, CUBE_M, CUBE_M, Color4(1f, 1f, 0f, 1f), 0.0, 0.0, front),
            )
        val meshes =
            coroutineScope {
                boxes.map { box ->
                    async {
                        MeshFactory.offMain { ProbeShapes.mesh(BoxMeshBuilder.build(box.sx, box.sy, box.sz), "PH_probe_volume_${box.name}") }
                    }
                }.awaitAll()
            }
        content.addEntity(root)
        boxes.zip(meshes).forEach { (box, mesh) ->
            resources += mesh
            val entity = ProbeShapes.entity(mesh, MaterialSet.unlit(box.color), box.x, box.y, box.z)
            ProbeShapes.makeInteractable(entity, box.sx, box.sy, box.sz)
            root.addChild(entity)
            names[entity] = box.name
        }
        val label = attachments.entity(LABEL_ID)
        if (label != null) {
            label.setPosition(0.0, LABEL_UP_M, 0.0)
            root.addChild(label)
        }
        GaiaLog.evt("probe_volume", "built" to true, "attach" to (label != null), "right" to right, "bottom" to bottom, "front" to front)
    }

    private class Box(
        val name: String,
        val sx: Double,
        val sy: Double,
        val sz: Double,
        val color: Color4,
        val x: Double,
        val y: Double,
        val z: Double,
    )

    fun onTap(target: Entity?, position: Vector3) {
        GaiaLog.evt("probe_volume_tap", "target" to names[target], "raw" to position.text())
    }

    fun onDrag(target: Entity?, amount: Vector3) {
        GaiaLog.evt("probe_volume_drag", "target" to names[target], "raw" to amount.text())
    }

    fun dispose() {
        root.destroy()
        resources.forEach { runCatching { it.close() } }
        resources.clear()
        names.clear()
    }

    private fun Vector3.text(): String =
        "${ProbeShapes.fixed(x.toDouble(), DECIMALS)}:${ProbeShapes.fixed(y.toDouble(), DECIMALS)}:${ProbeShapes.fixed(z.toDouble(), DECIMALS)}"
}

private const val LABEL_ID = 1
private const val LABEL_TEXT = "Volume probe"
private const val LABEL_UP_M = 0.12
private const val CUBE_M = 0.10
private const val PLATE_M = 0.50
private const val PLATE_T_M = 0.02
private const val OUTSIDE_M = 0.15
private const val DECIMALS = 3
private const val GRAY = 0.7f
private const val GREEN_R = 0.549f
private const val GREEN_G = 0.757f
private const val GREEN_B = 0.329f
