package com.uaybalam.gaia.ui.stage.garden

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.pico.spatial.ui.foundation.gesture.detectSpatialTapGesture
import com.pico.spatial.ui.platform.LengthUnit
import com.pico.spatial.ui.platform.LocalPhysicalLengthConverter
import com.uaybalam.gaia.core.config.DockConfig
import com.uaybalam.gaia.ecs.DockPlacer
import com.uaybalam.gaia.ecs.GardenAssembler
import com.uaybalam.gaia.ecs.NoticePlacer
import com.uaybalam.gaia.platform.ContainerIds
import com.uaybalam.gaia.platform.LocalAppContainer
import com.uaybalam.gaia.ui.common.ContainerLifecycle
import com.uaybalam.gaia.ui.stage.garden.dock.GardenDock
import com.uaybalam.gaia.ui.stage.garden.notice.NoticePanel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * GardenStage's content (SP-02, SP-03), in the Mixed style: the entity tree, the dock and notices on AttachmentPanels, and
 * the spatial gestures. Stage space: origin on the floor under the headset, +Y up, +Z toward the user. Closing the Stage
 * stops tracking and destroys the entities; the session lives on in the app.
 */
@Composable
fun GardenStage() {
    val app = LocalAppContainer.current
    val session = app.gardenSession
    val scope = rememberCoroutineScope()
    val viewModel = remember { GardenViewModel(session, scope) }
    val assembler = remember { GardenAssembler(session, scope) }
    val dockPlacer = remember { DockPlacer(assembler.dockEntity, session.dock) }
    val noticePlacer = remember { NoticePlacer(assembler.noticeEntity, session) }

    ContainerLifecycle(
        container = ContainerIds.GARDEN,
        onShown = {
            session.onGardenShown()
            app.frameDriver.add(dockPlacer)
            app.frameDriver.add(noticePlacer)
            app.frameDriver.add(assembler)
            app.frameDriver.startSystem()
        },
        onGone = {
            app.frameDriver.stopSystem()
            app.frameDriver.remove(assembler)
            app.frameDriver.remove(noticePlacer)
            app.frameDriver.remove(dockPlacer)
            app.debugHooks.onGardenDisposed()
            app.gardenGestures.content = null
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
            PicoTheme { GardenDock(viewModel = viewModel, probes = { app.debugHooks.DockProbes(it) }) }
        }
    val notice =
        attachmentPanelComponent(
            size = panelSize(DockConfig.NOTICE_W_M.toFloat(), DockConfig.NOTICE_H_M.toFloat(), LengthUnit.Meters)
        ) {
            PicoTheme { NoticePanel(viewModel = viewModel) }
        }

    val context = LocalContext.current
    val density = LocalDensity.current
    val converter = LocalPhysicalLengthConverter.current
    app.gardenGestures.pxToMeters = { px ->
        converter.dpToLength(with(density) { px.toDp() }, LengthUnit.Meters).toDouble()
    }
    session.stageDpPerM = converter.lengthToDp(1f, LengthUnit.Meters).value
    val targets = remember { TargetEntity.any() }

    LaunchedEffect(assembler) {
        session.state.map { it.groundOffsetM }.distinctUntilChanged().collect(assembler::setGroundY)
    }
    LaunchedEffect(assembler) {
        session.state.map { it.stageOpen && !it.groundChecked }.distinctUntilChanged().collect(assembler::showGrid)
    }

    SpatialView(
        modifier =
            Modifier.fillMaxSize()
                .pointerInput(Unit) { detectSpatialTapGesture(context, targets) { app.gardenGestures.onTap(it) } }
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
                },
        initial = { content, _ ->
            assembler.attach(content, dock, notice)
            app.gardenGestures.content = content
            session.setPoseSpace(assembler.root)
            app.debugHooks.onGardenAssembled(assembler)
            assembler.showGrid(!session.state.value.groundChecked)
            assembler.whenGridReady { session.onSceneReady(assembler.triangles, items = 0) }
        },
    )
}
