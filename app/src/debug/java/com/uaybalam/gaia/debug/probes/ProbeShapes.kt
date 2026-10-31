package com.uaybalam.gaia.debug.probes

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.graphics.createBitmap
import com.pico.spatial.core.ecs.CollisionComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.InteractableComponent
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.Material
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.PhysicsMaterialResource
import com.pico.spatial.core.ecs.resource.Resource
import com.pico.spatial.core.ecs.resource.ShapeResource
import com.pico.spatial.core.ecs.resource.TextureResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Vector3
import com.uaybalam.gaia.core.mesh.BoxMeshBuilder
import com.uaybalam.gaia.core.mesh.MeshData
import com.uaybalam.gaia.ecs.MeshFactory
import com.uaybalam.gaia.ecs.setPosition
import java.util.Locale
import kotlin.math.roundToInt

/** Shared pieces for the Phase 1 probes' `PH_` content (§6.2). Main thread. */
internal object ProbeShapes {
    /** Formats an EVT number with more decimals than the default 2 (§5.7's probe lines). */
    fun fixed(value: Double, decimals: Int): String = String.format(Locale.US, "%.${decimals}f", value)

    fun mesh(data: MeshData, name: String): MeshResource = MeshFactory.resource(MeshFactory.model(data), name)

    /** An entity showing [mesh] at Stage (or parent-local) ([x], [y], [z]). */
    fun entity(mesh: MeshResource, material: Material, x: Double, y: Double, z: Double): Entity =
        Entity().apply {
            setPosition(x, y, z)
            components.set(ModelComponent(mesh, material))
        }

    /** A box entity centered on ([x], [y], [z]); [resources] collects what it created. */
    fun box(
        sizeX: Double,
        sizeY: Double,
        sizeZ: Double,
        material: Material,
        x: Double,
        y: Double,
        z: Double,
        name: String,
        resources: MutableList<Resource>,
    ): Entity {
        val resource = mesh(BoxMeshBuilder.build(sizeX, sizeY, sizeZ), name).also { resources += it }
        return entity(resource, material, x, y, z)
    }

    /** Makes the entity pinchable with a box collider. */
    fun makeInteractable(entity: Entity, sizeX: Double, sizeY: Double, sizeZ: Double) {
        val shape = ShapeResource.createBox(Vector3(sizeX.toFloat(), sizeY.toFloat(), sizeZ.toFloat()))
        entity.components.set(CollisionComponent(listOf(shape), PhysicsMaterialResource()))
        entity.components.set(InteractableComponent())
    }

    /** A quad facing up: [sizeX] × [sizeZ], centered on its origin, the texture's top toward −Z. */
    fun groundQuad(sizeX: Double, sizeZ: Double): MeshData {
        val x = (sizeX / 2).toFloat()
        val z = (sizeZ / 2).toFloat()
        return MeshData(
            positions = floatArrayOf(-x, 0f, -z, -x, 0f, z, x, 0f, z, x, 0f, -z),
            normals = floatArrayOf(0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f),
            uvs = floatArrayOf(0f, 0f, 0f, 1f, 1f, 1f, 1f, 0f),
            indices = intArrayOf(0, 1, 2, 0, 2, 3),
        )
    }

    /** An upright quad facing +Z: [width] × [height], centered on its origin, the texture's top up. */
    fun uprightQuad(width: Double, height: Double): MeshData {
        val x = (width / 2).toFloat()
        val y = (height / 2).toFloat()
        return MeshData(
            positions = floatArrayOf(-x, y, 0f, -x, -y, 0f, x, -y, 0f, x, y, 0f),
            normals = floatArrayOf(0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f),
            uvs = floatArrayOf(0f, 0f, 0f, 1f, 1f, 1f, 1f, 0f),
            indices = intArrayOf(0, 1, 2, 0, 2, 3),
        )
    }

    /** A transparent material showing [text] in white on a black plate at [plateAlpha]. */
    fun textMaterial(
        text: String,
        widthPx: Int,
        heightPx: Int,
        plateAlpha: Float,
        resources: MutableList<Resource>,
    ): Material {
        val bitmap = textBitmap(text, widthPx, heightPx, plateAlpha)
        val texture = TextureResource.create(bitmap).also { resources += it }
        return UnlitMaterial.create(BlendingMode.TRANSPARENT).apply { setBaseColorTexture(texture) }
    }

    private fun textBitmap(text: String, widthPx: Int, heightPx: Int, plateAlpha: Float): Bitmap {
        val bitmap = createBitmap(widthPx, heightPx)
        val canvas = Canvas(bitmap)
        val plate =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                alpha = (plateAlpha * OPAQUE).roundToInt()
            }
        val radius = heightPx * PLATE_RADIUS
        canvas.drawRoundRect(RectF(0f, 0f, widthPx.toFloat(), heightPx.toFloat()), radius, radius, plate)
        val paint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = heightPx * TEXT_HEIGHT
                typeface = Typeface.DEFAULT_BOLD
                textAlign = Paint.Align.CENTER
            }
        val baseline = heightPx / 2f - (paint.descent() + paint.ascent()) / 2f
        canvas.drawText(text, widthPx / 2f, baseline, paint)
        return bitmap
    }

    private const val OPAQUE = 255
    private const val PLATE_RADIUS = 0.25f
    private const val TEXT_HEIGHT = 0.6f
}
