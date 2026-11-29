package com.uaybalam.gaia.ui.volume

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pico.spatial.core.container.SpatialViewContent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ViewCoordinateSpace
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.gesture.TargetEntity
import com.pico.spatial.ui.foundation.gesture.detectSpatialDragGesture
import com.pico.spatial.ui.foundation.gesture.detectSpatialTapGesture
import com.pico.spatial.ui.platform.LengthUnit
import com.pico.spatial.ui.platform.LocalPhysicalLengthConverter
import com.pico.spatial.ui.platform.LocalVolumeViewPointManager
import com.uaybalam.gaia.config.PlatformConfig
import com.uaybalam.gaia.core.catalog.CatalogState
import com.uaybalam.gaia.core.config.PreviewConfig
import com.uaybalam.gaia.core.config.VolumeConfig
import com.uaybalam.gaia.core.garden.DragSlop
import com.uaybalam.gaia.core.garden.PressInput
import com.uaybalam.gaia.core.geom.Angles
import com.uaybalam.gaia.core.geom.Vec3
import com.uaybalam.gaia.core.preview.VolumeLayout
import com.uaybalam.gaia.ecs.LabelFacing
import com.uaybalam.gaia.ecs.PreviewAssembler
import com.uaybalam.gaia.ecs.previewInput
import com.uaybalam.gaia.ecs.setPosition
import com.uaybalam.gaia.ecs.setYaw
import com.uaybalam.gaia.platform.ContainerIds
import com.uaybalam.gaia.platform.LocalAppContainer
import com.uaybalam.gaia.ui.common.ConsumeBack
import com.uaybalam.gaia.ui.common.ContainerLifecycle
import com.uaybalam.gaia.ui.common.findActivity
import kotlin.math.PI
import kotlin.math.cos

/** The Garden volume's content: the 3D preview in its own Volumetric WindowContainer, beside a narrow PlannerWindow. */
@Composable
fun GardenVolume(modifier: Modifier = Modifier) {
    val app = LocalAppContainer.current
    val activity = LocalContext.current.findActivity()
    // B and Y arrive as Back on PICO OS 6; the volume closes with its own button only.
    ConsumeBack(ContainerIds.GARDEN_VOLUME)
    ContainerLifecycle(
        container = ContainerIds.GARDEN_VOLUME,
        onShown = app.gardenVolume::onVolumeShown,
        // Another language relaunches its Activity, which isn't the volume closing.
        onGone = { if (activity?.isChangingConfigurations != true) app.gardenVolume.onVolumeGone() },
    )
    Box(modifier = modifier) {
        if (app.debugHooks.volumeProbeShowing()) {
            app.debugHooks.VolumeProbe(Modifier.fillMaxSize())
        } else {
            VolumeContent(Modifier.fillMaxSize())
        }
    }
}

/**
 * The plan as a diorama on a slab, level with the floor, through the same [PreviewAssembler] as the window's preview but with no
 * portal: the volume itself clips. A turn animates over `ANIM_MS` (ease in-out), and jumps with Reduce motion or while a drag
 * turns it. The toolbar and the labels face the side the platform says the viewer stands on. A pinch on an item selects it, a
 * pinch on the ground places or deselects, a drag on the selected item moves it, and any other drag turns the plan.
 */
@Composable
private fun VolumeContent(modifier: Modifier) {
    val app = LocalAppContainer.current
    val volume = app.volumeView
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val dpPerMeter = LocalPhysicalLengthConverter.current.lengthToDp(1f, LengthUnit.Meters).value
    val metersPerPx = 1.0 / (density * dpPerMeter)
    val assembler = remember { PreviewAssembler(app.planSession, app.clock, scope) }
    DisposableEffect(Unit) { onDispose { assembler.dispose() } }
    val plans by app.planSession.state.collectAsStateWithLifecycle()
    val catalogState by app.catalogRepository.state.collectAsStateWithLifecycle()
    val rules by app.planRules.state.collectAsStateWithLifecycle()
    val garden by app.gardenSession.state.collectAsStateWithLifecycle()
    val library by app.models.state.collectAsStateWithLifecycle()
    val settings by app.settings.state.collectAsStateWithLifecycle()
    val importing by app.boundaryImport.preview.collectAsStateWithLifecycle()
    val azimuth by volume.azimuthDeg.collectAsStateWithLifecycle()
    val dragging by volume.dragging.collectAsStateWithLifecycle()
    val viewerYaw by volume.viewerYawDeg.collectAsStateWithLifecycle()
    val viewpoint by LocalVolumeViewPointManager.current.viewpoint
    LaunchedEffect(viewpoint) { volume.onViewpoint(viewpoint.value) }
    var content by remember { mutableStateOf<SpatialViewContent?>(null) }
    var toolbar by remember { mutableStateOf<Entity?>(null) }
    var shownAzimuth by remember { mutableStateOf<Double?>(null) }
    val targets = remember { TargetEntity.any() }
    val plan = plans.plan
    val catalog = (catalogState as? CatalogState.Ready)?.catalog

    // Content: the scene on its slab, and the items. The slab doesn't turn with the plan, so it follows the plan alone.
    val slab = remember(plan, catalog) { VolumeLayout.view(plan, catalog, PreviewConfig.DEFAULT_AZIM_DEG).slab }
    val input =
        remember(plan, catalog, rules, plans.editor, library, garden.lightMode, garden.modelsMissing, importing, slab) {
            catalog?.let {
                previewInput(
                    plan = plan,
                    catalog = it,
                    rules = rules.result,
                    editor = plans.editor,
                    library = library,
                    missing = garden.modelsMissing,
                    lightMode = garden.lightMode,
                    candidate = importing?.result?.vertices,
                    ground = slab,
                )
            }
        }
    LaunchedEffect(input, content) {
        if (content != null && input != null) assembler.sync(input)
    }

    // The turn: animated toward [azimuth], or straight there.
    LaunchedEffect(azimuth, plan, catalog, content) {
        if (content == null) return@LaunchedEffect
        val from = shownAzimuth
        if (from == null || dragging || settings.reduceMotion || from == azimuth) {
            assembler.setTransform(VolumeLayout.view(plan, catalog, azimuth).transform, 0.0)
            shownAzimuth = azimuth
            return@LaunchedEffect
        }
        val start = withFrameNanos { it }
        val turn = Angles.shortest(from, azimuth)
        while (true) {
            val now = withFrameNanos { it }
            val f = ((now - start) / NANOS_PER_MS / PreviewConfig.ANIM_MS).coerceIn(0.0, 1.0)
            val step = Angles.normalize(from + turn * (1 - cos(PI * f)) / 2)
            assembler.setTransform(VolumeLayout.view(plan, catalog, step).transform, 0.0)
            shownAzimuth = step
            if (f >= 1.0) break
        }
        shownAzimuth = azimuth
    }

    // The viewer's side: the labels face it, and the toolbar sits on it.
    LaunchedEffect(viewerYaw, content) {
        if (content == null) return@LaunchedEffect
        assembler.faceLabels(LabelFacing(VolumeLayout.viewerDirection(viewerYaw), VolumeConfig.LABEL_TILT_DEG, VolumeConfig.LABEL_SCALE))
    }
    LaunchedEffect(viewerYaw, toolbar) {
        val entity = toolbar ?: return@LaunchedEffect
        val pose = VolumeLayout.toolbarPose(viewerYaw)
        entity.setPosition(pose.position.x, pose.position.y, pose.position.z)
        entity.setYaw(pose.yawDeg)
    }

    val compass = volume.compassDeg(shownAzimuth ?: azimuth)
    val actions =
        remember(volume) {
            VolumeActions(onTurnLeft = { volume.turn(-1) }, onTurnRight = { volume.turn(1) }, onReset = volume::reset, onNorth = volume::north)
        }
    SpatialView(
        modifier =
            modifier
                .pointerInput(Unit) {
                    detectSpatialTapGesture(context, targets) { value ->
                        val p = value.position
                        val hit =
                            content?.let { c ->
                                runCatching { c.convertPosition(Vector3(p.x, p.y, p.z), ViewCoordinateSpace.Local, c.localSpatialCoordinateSpace) }
                                    .getOrNull()
                            }
                        volume.tap(hit?.let { Vec3(it.x.toDouble(), it.y.toDouble(), it.z.toDouble()) }, assembler.uidOf(value.targetEntity), value.targetEntity != null)
                    }
                }
                .pointerInput(Unit) {
                    var started = false
                    val slop = DragSlop()
                    detectSpatialDragGesture(
                        context,
                        targets,
                        onDragStart = { _, _ ->
                            started = false
                            slop.reset()
                        },
                        onDragEnd = { volume.dragEnd(false) },
                        onDragCancel = { volume.dragEnd(true) },
                    ) { value ->
                        if (!started) {
                            volume.dragStart(assembler.uidOf(value.targetEntity))
                            started = true
                        }
                        // View-local pixels, Y down, as volume meters.
                        val a = value.dragAmount
                        val step = Vec3(a.x * metersPerPx, a.y * metersPerPx, a.z * metersPerPx)
                        // Every input drags; a hand's starts past its pinch's wobble (`DragSlop`).
                        val hand = PlatformConfig.inputOf(value.interactionKind) != PressInput.RAY
                        if (hand && !slop.add(step.x, step.y, step.z)) return@detectSpatialDragGesture
                        volume.dragBy(step)
                    }
                },
        attachments = { AttachmentPanel(TOOLBAR_ID) { VolumeToolbar(actions, compass) } },
        initial = { c, attachments ->
            assembler.attach(c, garden.lightMode)
            attachments.entity(TOOLBAR_ID)?.let {
                c.addEntity(it)
                toolbar = it
            }
            content = c
        },
    )
}

private const val TOOLBAR_ID = 1
private const val NANOS_PER_MS = 1_000_000.0
