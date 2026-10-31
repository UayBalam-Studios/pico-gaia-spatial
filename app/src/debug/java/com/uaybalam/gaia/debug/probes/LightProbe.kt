package com.uaybalam.gaia.debug.probes

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Looper
import android.os.SystemClock
import androidx.core.graphics.createBitmap
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.HoverEffectComponent
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.OpacityControllerComponent
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.PhysicallyBasedMaterial
import com.pico.spatial.core.ecs.resource.Resource
import com.pico.spatial.core.ecs.resource.TextureResource
import com.uaybalam.gaia.config.PlatformConfig
import com.uaybalam.gaia.core.mesh.BoxMeshBuilder
import com.uaybalam.gaia.domain.GardenSession
import com.uaybalam.gaia.ecs.GardenAssembler
import com.uaybalam.gaia.ecs.MeshFactory
import com.uaybalam.gaia.ecs.setPosition
import com.uaybalam.gaia.log.GaiaLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Phase 1's light and opacity probe (task 10): a 0.30 m cube on a 0.60 × 0.01 × 0.60 m plate at Stage (−1.0, groundY,
 * −2.0), PBR-textured with a runtime 256² palette, under the garden's SunLight. The four swatches sit in opposite rows, so
 * a flipped V shows on the faces. It also measures which SDK mesh and texture calls run off Main (`probe_mesh_thread`).
 * Main thread.
 */
class LightProbe(private val session: GardenSession, private val scope: CoroutineScope) {
    private var scene: GardenAssembler? = null
    private var cube: Entity? = null
    private var plate: Entity? = null
    private val resources = mutableListOf<Resource>()
    private var palette: Bitmap? = null
    private var opacityOn = false

    val cubeEntity: Entity? get() = cube

    fun attach(scene: GardenAssembler) {
        this.scene = scene
    }

    fun detach() {
        remove()
        scene = null
    }

    /** DBG `probe_light`: shows the cube and turns the light on, or removes them. */
    fun toggle() {
        val garden = scene
        if (garden == null) {
            GaiaLog.evt("probe_light", "mode" to "headless", "ok" to false)
            return
        }
        if (cube != null) {
            remove()
            GaiaLog.evt("probe_light", "mode" to "off")
            return
        }
        scope.launch { build(garden) }
    }

    /** DBG `probe_opacity`: the cube at 50%, or back to full. */
    fun toggleOpacity() {
        val entity = cube
        if (entity == null) {
            GaiaLog.evt("probe_opacity", "ok" to false, "reason" to "no_cube")
            return
        }
        opacityOn = !opacityOn
        val ok =
            runCatching {
                entity.components.set(OpacityControllerComponent(if (opacityOn) HALF else 1f))
            }.isSuccess
        GaiaLog.evt("probe_opacity", "ok" to ok, "opacity" to if (opacityOn) HALF else 1f)
    }

    /** DBG `probe_hover on|off`. */
    fun setHover(on: Boolean) {
        val entity = cube
        if (entity == null) {
            GaiaLog.evt("probe_hover", "on" to on, "ok" to false, "reason" to "no_cube")
            return
        }
        if (on) entity.components.set(HoverEffectComponent()) else entity.components.remove(HoverEffectComponent::class.java)
        GaiaLog.evt("probe_hover", "on" to on, "ok" to true)
    }

    private suspend fun build(garden: GardenAssembler) {
        val y = session.state.value.groundOffsetM
        val cubeData = BoxMeshBuilder.build(CUBE_M, CUBE_M, CUBE_M) { face -> faceUv(face) }
        val plateData = BoxMeshBuilder.build(PLATE_M, PLATE_T_M, PLATE_M) { swatchUv(WHITE_COL, WHITE_ROW) }
        val bitmap = paletteBitmap().also { palette = it }

        var meshThread = "?"
        var textureThread = "?"
        val started = SystemClock.elapsedRealtime()
        val cubeModel = MeshFactory.model(cubeData)
        val cubeMesh = MeshFactory.offMain {
            meshThread = threadName()
            MeshFactory.resource(cubeModel, "PH_probe_light_cube")
        }
        val plateMesh = MeshFactory.offMain { MeshFactory.resource(MeshFactory.model(plateData), "PH_probe_light_plate") }
        val meshMs = SystemClock.elapsedRealtime() - started
        val textureStarted = SystemClock.elapsedRealtime()
        val texture = MeshFactory.offMain {
            textureThread = threadName()
            TextureResource.create(bitmap)
        }
        val textureMs = SystemClock.elapsedRealtime() - textureStarted
        resources += cubeMesh
        resources += plateMesh
        resources += texture

        val mainStarted = SystemClock.elapsedRealtime()
        val material = PhysicallyBasedMaterial.create(BlendingMode.OPAQUE).apply { setBaseColorTexture(texture) }
        val plateEntity =
            Entity().apply {
                setPosition(CENTER_X_M, y + PLATE_T_M / 2, CENTER_Z_M)
                components.set(ModelComponent(plateMesh, material))
            }
        val cubeEntity =
            Entity().apply {
                setPosition(CENTER_X_M, y + PLATE_T_M + CUBE_M / 2, CENTER_Z_M)
                components.set(ModelComponent(cubeMesh, material))
            }
        ProbeShapes.makeInteractable(cubeEntity, CUBE_M, CUBE_M, CUBE_M)
        garden.guideRoot.addChild(plateEntity)
        garden.guideRoot.addChild(cubeEntity)
        garden.sunLight.enabled = true
        plate = plateEntity
        cube = cubeEntity
        opacityOn = false
        GaiaLog.evt(
            "probe_mesh_thread",
            "mesh_ms" to meshMs,
            "mesh_thread" to meshThread,
            "texture_ms" to textureMs,
            "texture_thread" to textureThread,
            "main_ms" to SystemClock.elapsedRealtime() - mainStarted,
        )
        GaiaLog.evt("probe_light", "mode" to PlatformConfig.LIGHT_MODE, "faces" to FACES)
    }

    private fun remove() {
        // The garden's items may need the light, so it goes back to how the garden had it.
        scene?.let { it.sunLight.enabled = it.lightOn }
        cube?.destroy()
        cube = null
        plate?.destroy()
        plate = null
        resources.forEach { runCatching { it.close() } }
        resources.clear()
        palette?.recycle()
        palette = null
    }

    private fun threadName() = if (Looper.myLooper() == Looper.getMainLooper()) "main" else "off_main"

    private fun faceUv(face: BoxMeshBuilder.Face): Pair<Double, Double> =
        when (face) {
            BoxMeshBuilder.Face.FRONT, BoxMeshBuilder.Face.BACK -> swatchUv(RED_COL, RED_ROW)
            BoxMeshBuilder.Face.RIGHT, BoxMeshBuilder.Face.BOTTOM -> swatchUv(GREEN_COL, GREEN_ROW)
            BoxMeshBuilder.Face.TOP -> swatchUv(BLUE_COL, BLUE_ROW)
            BoxMeshBuilder.Face.LEFT -> swatchUv(WHITE_COL, WHITE_ROW)
        }

    private fun swatchUv(col: Int, row: Int) = (col + SWATCH_CENTER) / SWATCHES to (row + SWATCH_CENTER) / SWATCHES

    private fun paletteBitmap(): Bitmap {
        val bitmap = createBitmap(PALETTE_PX, PALETTE_PX)
        val canvas = Canvas(bitmap)
        val paint = Paint()
        fun swatch(col: Int, row: Int, color: Int) {
            paint.color = color
            val size = PALETTE_PX / SWATCHES
            canvas.drawRect(
                (col * size).toFloat(),
                (row * size).toFloat(),
                ((col + 1) * size).toFloat(),
                ((row + 1) * size).toFloat(),
                paint,
            )
        }
        swatch(RED_COL, RED_ROW, Color.RED)
        swatch(GREEN_COL, GREEN_ROW, Color.GREEN)
        swatch(BLUE_COL, BLUE_ROW, Color.BLUE)
        swatch(WHITE_COL, WHITE_ROW, Color.WHITE)
        return bitmap
    }

    private companion object {
        const val CUBE_M = 0.30
        const val PLATE_M = 0.60
        const val PLATE_T_M = 0.01
        const val CENTER_X_M = -1.0
        const val CENTER_Z_M = -2.0
        const val HALF = 0.5f
        const val PALETTE_PX = 256
        const val SWATCHES = 16
        const val SWATCH_CENTER = 0.5
        const val RED_COL = 0
        const val RED_ROW = 0
        const val GREEN_COL = 1
        const val GREEN_ROW = 0
        const val BLUE_COL = 0
        const val BLUE_ROW = 15
        const val WHITE_COL = 1
        const val WHITE_ROW = 15
        const val FACES = "front_back=red,right_bottom=green,top=blue,left=white"
    }
}
