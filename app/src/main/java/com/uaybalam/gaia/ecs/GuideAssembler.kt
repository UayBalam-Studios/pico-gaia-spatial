package com.uaybalam.gaia.ecs

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.core.graphics.createBitmap
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.TextureResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.config.LabelConfig
import com.uaybalam.gaia.core.config.OverlayConfig
import com.uaybalam.gaia.core.garden.AlignState
import com.uaybalam.gaia.core.garden.AlignStep
import com.uaybalam.gaia.core.garden.MarkerId
import com.uaybalam.gaia.core.garden.PinchPurpose
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.Vec3
import com.uaybalam.gaia.core.mesh.BoxMeshBuilder
import com.uaybalam.gaia.core.mesh.OverlayMeshBuilder
import com.uaybalam.gaia.core.units.UnitSystem
import com.uaybalam.gaia.core.units.Units
import kotlin.math.roundToLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * The alignment guides in Stage coordinates (SP-03): each pinched point as a cyan disc, a dashed line between A and B with its
 * length once both are pinched, and for new markers the flags A and B until they're saved. Nothing runs from A to the user while
 * B is still to come: the line is only ever between the two markers (headset feedback). Finding saved markers or corners, a ring
 * around the first tap shows how far the second one was saved from it (2026-11-27), so the user knows where to look. Main thread.
 */
class GuideAssembler(
    private val root: Entity,
    private val materials: MaterialSet,
    private val context: Context,
    private val scope: CoroutineScope,
    private val onLabels: (List<LabelSpec>) -> Unit,
) {
    private class Guide(val root: Entity, val flag: Entity)

    private var disc: MeshResource? = null
    private var pole: MeshResource? = null
    private var flagMesh: MeshResource? = null
    private val flagTextures = ArrayList<TextureResource>()
    private val flagBitmaps = ArrayList<Bitmap>()
    private val guides = HashMap<MarkerId, Guide>()
    private var building = false
    private var align = AlignState()
    private var units = UnitSystem.METRIC

    private val line = Entity().also { it.enabled = false; root.addChild(it) }
    private var lineMesh: MeshResource? = null
    private var lineJob: Job? = null

    private val ring = Entity().also { it.enabled = false; root.addChild(it) }
    private var ringMesh: MeshResource? = null
    private var ringJob: Job? = null
    private var ringFor: Pair<Vec2, Double>? = null

    /**
     * Follows the alignment flow: what's pinched so far decides what shows. [ringM] is how far apart the two saved spots being found
     * are, while the second is still to come; null otherwise.
     */
    fun update(align: AlignState, units: UnitSystem, ringM: Double? = null) {
        this.align = align
        this.units = units
        updateRing(align.a?.takeIf { ringM != null && align.b == null }, ringM, align.groundY)
        if ((align.a != null || align.b != null) && disc == null && !building) {
            buildMeshes()
            return
        }
        val flags = isNewMarkers(align.step)
        showPoint(MarkerId.A, align.a, flags, align.groundY)
        showPoint(MarkerId.B, align.b, flags, align.groundY)
        updateLine()
        publishLabels()
    }

    private fun isNewMarkers(step: AlignStep): Boolean =
        when (step) {
            is AlignStep.PinchA -> step.purpose == PinchPurpose.NEW_MARKERS
            is AlignStep.PinchB -> step.purpose == PinchPurpose.NEW_MARKERS
            is AlignStep.Labels -> true
            else -> false
        }

    private fun buildMeshes() {
        building = true
        scope.launch {
            disc =
                MeshFactory.offMain {
                    val data =
                        OverlayMeshBuilder.disc(0.0, 0.0, OverlayConfig.GUIDE_DISC_M, OverlayConfig.SEGMENTS_GUIDE_DISC, OverlayConfig.GUIDE_LIFT_M)
                    MeshFactory.resource(MeshFactory.model(data), "guide_disc")
                }
            pole =
                MeshFactory.offMain {
                    val data =
                        BoxMeshBuilder.build(
                            OverlayConfig.FLAG_POLE_W_M,
                            OverlayConfig.FLAG_POLE_H_M,
                            OverlayConfig.FLAG_POLE_W_M,
                            centerY = OverlayConfig.FLAG_POLE_H_M / 2,
                        )
                    MeshFactory.resource(MeshFactory.model(data), "guide_pole")
                }
            flagMesh =
                MeshFactory.offMain {
                    val data = BoxMeshBuilder.build(OverlayConfig.FLAG_W_M, OverlayConfig.FLAG_H_M, OverlayConfig.FLAG_THICK_M)
                    MeshFactory.resource(MeshFactory.model(data), "guide_flag")
                }
            building = false
            update(align, units)
        }
    }

    private fun showPoint(id: MarkerId, at: Vec2?, flag: Boolean, groundY: Double) {
        if (at == null) {
            guides[id]?.root?.enabled = false
            return
        }
        val guide = guides[id] ?: createGuide(id) ?: return
        guide.root.setPosition(at.x, groundY, at.z)
        guide.flag.enabled = flag
        guide.root.enabled = true
    }

    private fun createGuide(id: MarkerId): Guide? {
        val discMesh = disc ?: return null
        val poleMesh = pole ?: return null
        val plate = flagMesh ?: return null
        val guideRoot = Entity().apply { components.set(ModelComponent(discMesh, materials.marker)) }
        val flag =
            Entity().apply {
                components.set(ModelComponent(poleMesh, materials.marker))
                addChild(
                    Entity().apply {
                        setPosition(
                            OverlayConfig.FLAG_W_M / 2,
                            OverlayConfig.FLAG_POLE_H_M - OverlayConfig.FLAG_H_M / 2,
                            0.0,
                        )
                        components.set(ModelComponent(plate, flagMaterial(id)))
                    },
                )
            }
        guideRoot.addChild(flag)
        root.addChild(guideRoot)
        return Guide(guideRoot, flag).also { guides[id] = it }
    }

    /** The flag's cyan plate with its letter, drawn once per marker. */
    private fun flagMaterial(id: MarkerId): UnlitMaterial {
        val bitmap = createBitmap(FLAG_PX_W, FLAG_PX_H)
        val canvas = Canvas(bitmap)
        canvas.drawColor(VisualConfig.MARKER_3D)
        val paint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = VisualConfig.ON_FLAG_3D
                typeface = Typeface.DEFAULT_BOLD
                textSize = FLAG_PX_H * FLAG_TEXT
                textAlign = Paint.Align.CENTER
            }
        canvas.drawText(id.name, FLAG_PX_W / 2f, FLAG_PX_H / 2f - (paint.descent() + paint.ascent()) / 2f, paint)
        val texture = TextureResource.create(bitmap)
        flagBitmaps += bitmap
        flagTextures += texture
        return UnlitMaterial.create(BlendingMode.OPAQUE).apply { setBaseColorTexture(texture) }
    }

    /** A thin ring of radius [radius] around [center] on the ground, rebuilt only when either changes. */
    private fun updateRing(center: Vec2?, radius: Double?, groundY: Double) {
        if (center == null || radius == null) {
            ringJob?.cancel()
            ringFor = null
            ring.enabled = false
            return
        }
        ring.setPosition(0.0, groundY, 0.0)
        val key = center to radius
        if (key == ringFor) return
        ringFor = key
        ringJob?.cancel()
        ringJob =
            scope.launch {
                val mesh =
                    MeshFactory.offMain {
                        val half = OverlayConfig.GUIDE_RING_WIDTH_M / 2
                        val data =
                            OverlayMeshBuilder.ring(
                                center.x,
                                center.z,
                                radius + half,
                                (radius - half).coerceAtLeast(0.0),
                                OverlayConfig.SEGMENTS_GUIDE_RING,
                                OverlayConfig.GUIDE_LIFT_M,
                            )
                        MeshFactory.resource(MeshFactory.model(data), "guide_ring")
                    }
                val current = ring.components[ModelComponent::class.java]
                if (current == null) ring.components.set(ModelComponent(mesh, materials.marker)) else current.mesh = mesh
                ring.enabled = true
                ringMesh?.close()
                ringMesh = mesh
            }
    }

    /** The line runs from A to B, and only once both are pinched. */
    private fun updateLine() {
        val a = align.a
        val end = align.b
        if (a == null || end == null) {
            lineJob?.cancel()
            line.enabled = false
            return
        }
        val y = align.groundY + OverlayConfig.GUIDE_LIFT_M
        lineJob?.cancel()
        lineJob =
            scope.launch {
                val mesh =
                    MeshFactory.offMain {
                        val data =
                            OverlayMeshBuilder.dashedLine(
                                a.x,
                                a.z,
                                end.x,
                                end.z,
                                OverlayConfig.GUIDE_LINE_WIDTH_M,
                                OverlayConfig.DASH_M,
                                OverlayConfig.GAP_M,
                                y,
                            )
                        if (data.triangleCount == 0) null else MeshFactory.resource(MeshFactory.model(data), "guide_line")
                    }
                if (mesh == null) {
                    line.enabled = false
                    return@launch
                }
                val current = line.components[ModelComponent::class.java]
                if (current == null) line.components.set(ModelComponent(mesh, materials.marker)) else current.mesh = mesh
                line.enabled = true
                lineMesh?.close()
                lineMesh = mesh
            }
    }

    /** "Marker A" above each flag until it's named, then its name; the A–B line's length at its midpoint (SP-05). */
    private fun publishLabels() {
        val labels = ArrayList<LabelSpec>()
        val y = align.groundY
        if (isNewMarkers(align.step)) {
            align.a?.let { labels += flagLabel(it, MarkerId.A, align.labelA, y) }
            align.b?.let { labels += flagLabel(it, MarkerId.B, align.labelB, y) }
        }
        val a = align.a
        val end = align.b
        if (a != null && end != null) {
            val rounded = (a.distanceTo(end) / OverlayConfig.LIVE_LENGTH_ROUND_M).roundToLong() * OverlayConfig.LIVE_LENGTH_ROUND_M
            val text = Units.length(rounded, units)
            val at = Vec3((a.x + end.x) / 2, y + OverlayConfig.GUIDE_LABEL_UP_M, (a.z + end.z) / 2)
            labels += LabelSpec(text, LabelConfig.TEXT_M) { at }
        }
        onLabels(labels)
    }

    private fun flagLabel(at: Vec2, id: MarkerId, label: String?, groundY: Double): LabelSpec {
        val text =
            if (label == null) {
                context.getString(R.string.marker_default, id.name)
            } else {
                context.getString(R.string.label_marker, id.name, label)
            }
        val position = Vec3(at.x, groundY + OverlayConfig.MARKER_LABEL_UP_M, at.z)
        return LabelSpec(text, LabelConfig.EDGE_TEXT_M) { position }
    }

    fun dispose() {
        lineJob?.cancel()
        lineMesh?.close()
        ringJob?.cancel()
        ringMesh?.close()
        disc?.close()
        pole?.close()
        flagMesh?.close()
        flagTextures.forEach { it.close() }
        flagBitmaps.forEach { it.recycle() }
    }

    private companion object {
        const val FLAG_PX_W = 128
        const val FLAG_PX_H = 90
        const val FLAG_TEXT = 0.7f
    }
}
