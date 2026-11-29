package com.uaybalam.gaia.ui.stage.garden

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.content.attachmentPanelComponent
import com.pico.spatial.ui.foundation.content.panelSize
import com.pico.spatial.ui.foundation.gesture.TargetEntity
import com.pico.spatial.ui.foundation.gesture.detectSpatialDragGesture
import com.pico.spatial.ui.foundation.gesture.detectSpatialPointerEvent
import com.pico.spatial.ui.foundation.gesture.detectSpatialRotateGesture
import com.pico.spatial.ui.foundation.gesture.detectSpatialTapGesture
import com.pico.spatial.ui.foundation.geometry.RotationAxis3D
import com.pico.spatial.ui.platform.LengthUnit
import com.pico.spatial.ui.platform.LocalPhysicalLengthConverter
import com.uaybalam.gaia.core.config.DockConfig
import com.uaybalam.gaia.core.config.GardenMenuConfig
import com.uaybalam.gaia.core.config.PickConfig
import com.uaybalam.gaia.core.config.QuickMenuConfig
import com.uaybalam.gaia.core.config.StepCardConfig
import com.uaybalam.gaia.ecs.DockPlacer
import com.uaybalam.gaia.ecs.GardenAssembler
import com.uaybalam.gaia.ecs.GardenMenuPlacer
import com.uaybalam.gaia.ecs.ItemPickerPlacer
import com.uaybalam.gaia.ecs.NoticePlacer
import com.uaybalam.gaia.ecs.QuickMenuPlacer
import com.uaybalam.gaia.ecs.StepCardPlacer
import com.uaybalam.gaia.ecs.TapTarget
import com.uaybalam.gaia.platform.ContainerIds
import com.uaybalam.gaia.platform.LocalAppContainer
import com.uaybalam.gaia.ui.common.ConsumeBack
import com.uaybalam.gaia.ui.common.ContainerLifecycle
import com.uaybalam.gaia.ui.stage.garden.dock.GardenDock
import com.uaybalam.gaia.ui.stage.garden.menu.GardenMenuPanel
import com.uaybalam.gaia.ui.stage.garden.notice.NoticePanel
import com.uaybalam.gaia.ui.stage.garden.picker.ItemPickerPanel
import com.uaybalam.gaia.ui.stage.garden.quickmenu.QuickMenuPanel
import com.uaybalam.gaia.ui.stage.garden.stepcard.StepCardPanel

/**
 * GardenStage's content (SP-02, SP-03), in the Mixed style: the entity tree, the dock, notices, quick menu, item picker and step card
 * on AttachmentPanels, and the spatial gestures. Stage space: origin on the floor under the headset, +Y up, +Z toward the user. Closing the Stage
 * stops tracking and destroys the entities; the session lives on in the app.
 */
@Composable
fun GardenStage() {
    val app = LocalAppContainer.current
    val session = app.gardenSession
    val scope = rememberCoroutineScope()
    val viewModel =
        remember {
            GardenViewModel(
                session,
                app.planSession,
                app.catalogRepository,
                app.planRules,
                app.thumbnails,
                app.sunSession,
                app.groundSession,
                app.tours,
                scope,
            )
        }
    val context = LocalContext.current
    val assembler =
        remember {
            GardenAssembler(
                session,
                app.planSession,
                app.catalogRepository,
                app.planRules,
                app.models,
                app.sunSession,
                app.groundSession,
                app.clock,
                context,
                scope,
            )
        }
    val dockPlacer = remember { DockPlacer(assembler.dockEntity, session.dock) }
    val noticePlacer = remember { NoticePlacer(assembler.noticeEntity, session) }
    val quickMenuPlacer = remember { QuickMenuPlacer(assembler.quickMenuEntity, session) }
    val pickerPlacer = remember { ItemPickerPlacer(assembler.pickerEntity, session) }
    val stepCardPlacer = remember { StepCardPlacer(assembler.stepCardEntity, session) }
    val gardenMenuPlacer = remember { GardenMenuPlacer(assembler.gardenMenuEntity, session) }

    // B and Y arrive as Back on PICO OS 6; in the garden they're editing buttons, so Back must not close the Stage.
    ConsumeBack(ContainerIds.GARDEN)
    ContainerLifecycle(
        container = ContainerIds.GARDEN,
        onShown = {
            session.onGardenShown()
            app.frameDriver.add(dockPlacer)
            app.frameDriver.add(noticePlacer)
            app.frameDriver.add(quickMenuPlacer)
            app.frameDriver.add(pickerPlacer)
            app.frameDriver.add(stepCardPlacer)
            app.frameDriver.add(gardenMenuPlacer)
            app.frameDriver.add(app.gardenGestures)
            app.frameDriver.add(app.sunSession)
            assembler.tickers.forEach(app.frameDriver::add)
            app.frameDriver.startSystem()
        },
        onGone = {
            app.frameDriver.stopSystem()
            assembler.tickers.forEach(app.frameDriver::remove)
            app.frameDriver.remove(app.sunSession)
            app.frameDriver.remove(app.gardenGestures)
            app.frameDriver.remove(gardenMenuPlacer)
            app.frameDriver.remove(stepCardPlacer)
            app.frameDriver.remove(pickerPlacer)
            app.frameDriver.remove(quickMenuPlacer)
            app.frameDriver.remove(noticePlacer)
            app.frameDriver.remove(dockPlacer)
            app.debugHooks.onGardenDisposed()
            app.gardenGestures.content = null
            app.gardenGestures.space = null
            app.gardenGestures.resolve = { TapTarget.Ground }
            app.gardenGestures.isGround = { false }
            app.gardenGestures.reset()
            session.setPoseSpace(null)
            assembler.dispose()
            session.onGardenGone()
        },
        onForeground = session::onForeground,
        onBackground = session::onBackground,
    )

    val dock =
        attachmentPanelComponent(
            size = panelSize(DockConfig.W_M.toFloat(), DockConfig.H_M.toFloat(), LengthUnit.Meters)
        ) {
            PicoTheme {
                GardenDock(
                    viewModel = viewModel,
                    hasProbes = app.debugHooks.hasProbes,
                    probes = { app.debugHooks.DockProbes(it) },
                )
            }
        }
    val notice =
        attachmentPanelComponent(
            size = panelSize(DockConfig.NOTICE_W_M.toFloat(), DockConfig.NOTICE_H_M.toFloat(), LengthUnit.Meters)
        ) {
            PicoTheme { NoticePanel(viewModel = viewModel) }
        }
    val quickMenu =
        attachmentPanelComponent(
            size = panelSize(QuickMenuConfig.W_M.toFloat(), QuickMenuConfig.H_M.toFloat(), LengthUnit.Meters)
        ) {
            PicoTheme { QuickMenuPanel(viewModel = viewModel) }
        }
    val picker =
        attachmentPanelComponent(
            size = panelSize(PickConfig.W_M.toFloat(), PickConfig.H_M.toFloat(), LengthUnit.Meters)
        ) {
            PicoTheme { ItemPickerPanel(viewModel = viewModel) }
        }
    val stepCard =
        attachmentPanelComponent(
            size = panelSize(StepCardConfig.W_M.toFloat(), StepCardConfig.H_M.toFloat(), LengthUnit.Meters)
        ) {
            PicoTheme { StepCardPanel(viewModel = viewModel) }
        }
    val gardenMenu =
        attachmentPanelComponent(
            size = panelSize(GardenMenuConfig.W_M.toFloat(), GardenMenuConfig.H_M.toFloat(), LengthUnit.Meters)
        ) {
            PicoTheme { GardenMenuPanel(viewModel = viewModel) }
        }

    val density = LocalDensity.current
    val converter = LocalPhysicalLengthConverter.current
    app.gardenGestures.pxToMeters = { px ->
        converter.dpToLength(with(density) { px.toDp() }, LengthUnit.Meters).toDouble()
    }
    session.stageDpPerM = converter.lengthToDp(1f, LengthUnit.Meters).value
    val targets = remember { TargetEntity.any() }
    val items = remember { TargetEntity.any { app.gardenGestures.isItem(it) } }

    SpatialView(
        modifier =
            Modifier.fillMaxSize()
                .pointerInput(Unit) { detectSpatialTapGesture(context, targets) { app.gardenGestures.onTap(it) } }
                // Presses often come back as drags on the headset (a ray's wobble far away, a pinch's as it opens), so the raw
                // events judge each press too, for every input.
                .pointerInput(Unit) { detectSpatialPointerEvent(context) { app.gardenGestures.onPointer(it) } }
                .pointerInput(Unit) {
                    detectSpatialDragGesture(
                        context,
                        targets,
                        onDragStart = { _, _ -> app.gardenGestures.onDragStart() },
                        onDragEnd = { app.gardenGestures.onDragEnd(cancelled = false) },
                        onDragCancel = { app.gardenGestures.onDragEnd(cancelled = true) },
                    ) {
                        app.gardenGestures.onDrag(it)
                    }
                }
                // Two hands (or two controllers) on an item twist it (2026-11-25). Innermost, so it sees the presses first: it waits
                // for two that nobody took and takes them only once they turn, which cancels a one-hand drag.
                .pointerInput(Unit) {
                    detectSpatialRotateGesture(
                        context,
                        targetedToEntity = items,
                        constraintsRotationAxis = RotationAxis3D.Y,
                        onRotateStart = { app.gardenGestures.onRotateStart(it) },
                        onRotateEnd = { app.gardenGestures.onRotateEnd(cancelled = false) },
                        onRotateCancel = { app.gardenGestures.onRotateEnd(cancelled = true) },
                    ) {
                        app.gardenGestures.onRotate(it)
                    }
                },
        initial = { content, _ ->
            assembler.attach(content, dock, notice, quickMenu, picker, stepCard, gardenMenu)
            app.gardenGestures.content = content
            app.gardenGestures.space = assembler.root
            app.gardenGestures.resolve = assembler::resolve
            app.gardenGestures.isGround = assembler::isGround
            app.gardenGestures.groundY = { session.state.value.groundOffsetM }
            session.setPoseSpace(assembler.root)
            app.debugHooks.onGardenAssembled(assembler)
            assembler.observe()
            assembler.whenGridReady {
                session.onSceneReady(assembler.triangles, items = app.planSession.state.value.plan.items.size)
            }
        },
    )
}
