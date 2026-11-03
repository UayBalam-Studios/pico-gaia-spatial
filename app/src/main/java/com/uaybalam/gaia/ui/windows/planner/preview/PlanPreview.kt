package com.uaybalam.gaia.ui.windows.planner.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pico.spatial.core.container.SpatialViewContent
import com.pico.spatial.core.ecs.ViewCoordinateSpace
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.gesture.TargetEntity
import com.pico.spatial.ui.foundation.gesture.detectSpatialDragGesture
import com.pico.spatial.ui.foundation.gesture.detectSpatialTapGesture
import com.pico.spatial.ui.foundation.layout.offset
import com.uaybalam.gaia.config.FadeMode
import com.uaybalam.gaia.config.PlatformConfig
import com.uaybalam.gaia.config.PreviewBg
import com.uaybalam.gaia.config.PreviewClip
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.config.PreviewConfig
import com.uaybalam.gaia.core.editor.EditorMode
import com.uaybalam.gaia.core.garden.LodState
import com.uaybalam.gaia.core.geom.Angles
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.Vec3
import com.uaybalam.gaia.core.plan.MapView
import com.uaybalam.gaia.core.plan.North
import com.uaybalam.gaia.core.plan.SiteFrame
import com.uaybalam.gaia.core.preview.PreviewCamera
import com.uaybalam.gaia.core.preview.PreviewSceneBuilder
import com.uaybalam.gaia.core.preview.PreviewSceneInput
import com.uaybalam.gaia.ecs.ItemsInput
import com.uaybalam.gaia.ecs.PortalSpec
import com.uaybalam.gaia.ecs.PreviewAssembler
import com.uaybalam.gaia.ecs.PreviewInput
import com.uaybalam.gaia.log.GaiaLog
import com.uaybalam.gaia.platform.LocalAppContainer
import com.uaybalam.gaia.ui.windows.planner.PlannerUiState
import com.uaybalam.gaia.ui.windows.planner.PlannerViewModel
import kotlin.math.cos
import kotlin.math.PI

/**
 * The 3D preview (UI-11, FR-43): the plan as a diorama in a SpatialView over the backdrop, with the toolbar, the compass when
 * north is known, and the hint. Content changes rebuild the scene off Main; a view change animates PreviewRoot's and
 * TargetOffset's transforms over `ANIM_MS` (ease in-out), and jumps with Reduce motion or while a drag turns it. A pinch on an
 * item selects it, a pinch on the ground places or deselects, and a pinch-drag turns and tilts, or moves the selected item
 * (FR-40). [overlay] holds the import preview's card, which replaces the hint. With `PREVIEW_CLIP` PORTAL the diorama sits
 * behind the window's surface, seen through a portal the main area's size, and the buttons float just above the portal.
 */
@Composable
fun PlanPreview(
    state: PlannerUiState,
    view: MapView,
    viewModel: PlannerViewModel,
    modifier: Modifier = Modifier,
    candidate: List<Vec2>? = null,
    overlay: (@Composable BoxScope.() -> Unit)? = null,
) {
    val clip by viewModel.previewClip.collectAsStateWithLifecycle()
    // Another clip mode is another entity tree, so the view and its assembler start over.
    key(clip) { PreviewContent(state, view, viewModel, clip, modifier, candidate, overlay) }
}

@Composable
private fun PreviewContent(
    state: PlannerUiState,
    view: MapView,
    viewModel: PlannerViewModel,
    clip: PreviewClip,
    modifier: Modifier,
    candidate: List<Vec2>?,
    overlay: (@Composable BoxScope.() -> Unit)?,
) {
    val app = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val assembler = remember { PreviewAssembler(app.planSession, app.clock, scope) }
    DisposableEffect(Unit) { onDispose { assembler.dispose() } }
    val garden by app.gardenSession.state.collectAsStateWithLifecycle()
    val library by app.models.state.collectAsStateWithLifecycle()
    val settings by app.settings.state.collectAsStateWithLifecycle()
    val depth by viewModel.previewDepthM.collectAsStateWithLifecycle()
    val dragging by viewModel.viewDragging.collectAsStateWithLifecycle()
    var content by remember { mutableStateOf<SpatialViewContent?>(null) }
    var surfaceZ by remember { mutableStateOf<Double?>(null) }
    var shownView by remember { mutableStateOf<MapView?>(null) }
    val targets = remember { TargetEntity.any() }
    val plan = state.plan
    val catalog = state.catalog

    // Content: the scene and the items.
    val input =
        remember(plan, catalog, state.rules, state.editor, library, garden.lightMode, garden.modelsMissing, candidate) {
            catalog?.let {
                val missing = garden.modelsMissing
                val scene =
                    PreviewSceneInput(
                        plan = plan,
                        catalog = it,
                        rules = state.rules.result,
                        selectedUid = state.editor.selectedUid,
                        candidate = candidate,
                        trianglesOf = { id -> if (id in missing) null else library?.models?.get(id)?.meta?.triangles },
                        solidLawn = PlatformConfig.FADE_MODE == FadeMode.OUTLINES,
                        maxLawnRadiusM = viewModel.maxLawnRadiusM(),
                        lawnRadiusFactor = viewModel.lawnRadiusFactor(),
                    )
                val split = PreviewSceneBuilder.itemsOf(scene).associateBy { item -> item.uid }
                val drag = state.editor.mode as? EditorMode.Dragging
                PreviewInput(
                    scene = scene,
                    items =
                        ItemsInput(
                            items = plan.items,
                            catalog = it,
                            dragUid = drag?.uid,
                            dragAt = drag?.let { d -> Vec2(d.startX + d.dx, d.startZ + d.dz) },
                            faded = emptySet(),
                            rules = state.rules.result,
                            autoDy = plan.items.associate { item -> item.uid to ((split[item.uid]?.baseY ?: 0.0) - state.rules.result.baseM(item)) },
                            lod = split.mapValues { (_, item) -> if (item.model) LodState.NEAR else LodState.PH },
                            library = library,
                            forcePh = false,
                            missing = missing,
                            lightMode = garden.lightMode,
                        ),
                    lightMode = garden.lightMode,
                )
            }
        }
    LaunchedEffect(input, content) {
        if (content != null && input != null) assembler.sync(input)
    }

    // The view: animated toward [view], or straight there.
    LaunchedEffect(view, plan, catalog, depth, content, surfaceZ) {
        if (content == null) return@LaunchedEffect
        val to = materialized(viewModel, view)
        val from = shownView
        if (from == null || dragging || settings.reduceMotion || from == to) {
            assembler.setTransform(viewModel.diorama(to, to.zoomLevel.toDouble(), surfaceZ), to.elevationDeg)
            shownView = to
            return@LaunchedEffect
        }
        val start = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val f = ((now - start) / NANOS_PER_MS / PreviewConfig.ANIM_MS).coerceIn(0.0, 1.0)
            val e = (1 - cos(PI * f)) / 2
            val step =
                to.copy(
                    azimuthDeg = Angles.normalize(from.azimuthDeg + Angles.shortest(from.azimuthDeg, to.azimuthDeg) * e),
                    elevationDeg = from.elevationDeg + (to.elevationDeg - from.elevationDeg) * e,
                    centerX = from.centerX + (to.centerX - from.centerX) * e,
                    centerZ = from.centerZ + (to.centerZ - from.centerZ) * e,
                )
            val zoom = from.zoomLevel + (to.zoomLevel - from.zoomLevel) * e
            assembler.setTransform(viewModel.diorama(step, zoom, surfaceZ), step.elevationDeg)
            if (f >= 1.0) break
        }
        shownView = to
    }

    val background =
        if (PlatformConfig.PREVIEW_BG == PreviewBg.OPAQUE) Modifier.background(VisualConfig.previewBackdrop[1]) else Modifier
    Box(
        modifier
            .clip(RoundedCornerShape(UiConfig.MAIN_CORNER))
            .background(VisualConfig.previewBase)
            .background(Brush.verticalGradient(VisualConfig.previewBackdrop)),
    ) {
        SpatialView(
            modifier =
                Modifier.fillMaxSize()
                    .then(background)
                    .pointerInput(Unit) {
                        detectSpatialTapGesture(context, targets) { value ->
                            val p = value.position
                            val local =
                                content?.let { c ->
                                    runCatching { c.convertPosition(Vector3(p.x, p.y, p.z), ViewCoordinateSpace.Local, c.localSpatialCoordinateSpace) }
                                        .getOrNull()
                                }
                            val hit = local?.let { assembler.shown?.viewToPlan(Vec3(it.x.toDouble(), it.y.toDouble(), it.z.toDouble())) }
                            viewModel.onPreviewTap(hit, assembler.uidOf(value.targetEntity), value.targetEntity != null)
                        }
                    }
                    .pointerInput(Unit) {
                        var started = false
                        detectSpatialDragGesture(
                            context,
                            targets,
                            onDragStart = { _, _ -> started = false },
                            onDragEnd = { viewModel.onViewDragEnd(false) },
                            onDragCancel = { viewModel.onViewDragEnd(true) },
                        ) { value ->
                            if (!started) {
                                viewModel.onViewDragStart(assembler.uidOf(value.targetEntity))
                                started = true
                            }
                            // View-local pixels, y down, as dp.
                            viewModel.onViewDrag(value.dragAmount.x / density.toDouble(), value.dragAmount.y / density.toDouble())
                        }
                    },
            initial = { c, _ ->
                // Where the window's surface lies: the view's center at view-local depth 0 (knowledge base 6.1: the origin
                // is half the window's depth in front of it).
                val center = Vector3(UiConfig.MAIN_WIDTH.value * density / 2, UiConfig.BODY_HEIGHT.value * density / 2, 0f)
                val surface = runCatching { c.convertPosition(center, ViewCoordinateSpace.Local, c.localSpatialCoordinateSpace) }.getOrNull()
                GaiaLog.evt("preview_surface", "x" to surface?.x, "y" to surface?.y, "z" to surface?.z, "clip" to clip.name)
                surfaceZ = surface?.z?.toDouble()
                assembler.attach(c, garden.lightMode, if (clip == PreviewClip.PORTAL) portalSpec(surfaceZ) else null)
                content = c
            },
        )
        // Above a portal plane, which would otherwise hide them; flat on the surface without one.
        val lift = if (clip == PreviewClip.PORTAL) Modifier.offset(z = UiConfig.OVERLAY_LIFT) else Modifier
        PreviewToolbar(viewModel.previewActions, Modifier.align(Alignment.TopStart).then(lift).padding(UiConfig.MAIN_INSET))
        plan.plot.northBearingDeg?.let { bearing ->
            val north = SiteFrame.toSite(North.direction(bearing), SiteFrame.psi0(plan.plot))
            val angle = PreviewCamera.compassDeg(north, PreviewCamera.basis(view.azimuthDeg, view.elevationDeg))
            PreviewCompass(angle, viewModel.previewActions.onNorth, Modifier.align(Alignment.TopEnd).then(lift).padding(UiConfig.MAIN_INSET))
        }
        if (overlay != null) {
            Box(Modifier.matchParentSize().then(lift)) { overlay() }
        } else {
            PreviewHint(Modifier.align(Alignment.BottomCenter).then(lift).padding(bottom = UiConfig.MAIN_INSET))
        }
    }
}

/** The main area as a portal: its size and corners in view meters, just in front of the window's surface. */
private fun portalSpec(surfaceZ: Double?): PortalSpec {
    val dpPerM = PlatformConfig.WINDOW_DP_PER_M
    return PortalSpec(
        widthM = UiConfig.MAIN_WIDTH.value / dpPerM,
        heightM = UiConfig.BODY_HEIGHT.value / dpPerM,
        cornerM = UiConfig.MAIN_CORNER.value / dpPerM,
        z = (surfaceZ ?: 0.0) + PreviewConfig.PORTAL_GAP_M,
    )
}

/** The view with its target spelled out, so an animation from a plan never viewed starts where the fit puts it. */
private fun materialized(viewModel: PlannerViewModel, view: MapView): MapView {
    if (!view.isUnset) return view
    val target = viewModel.viewTarget(view)
    return view.copy(centerX = target.x, centerZ = target.z)
}

private const val NANOS_PER_MS = 1_000_000.0
