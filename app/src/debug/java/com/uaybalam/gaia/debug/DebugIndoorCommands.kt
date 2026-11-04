package com.uaybalam.gaia.debug

import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.Vec3
import com.uaybalam.gaia.data.export.ExportKind
import com.uaybalam.gaia.domain.InspectorPane
import com.uaybalam.gaia.platform.AppContainer

/**
 * §5.7's Phase 6 rows: PlannerWindow's main area, placing indoors, snapshots, export and the imports. Each goes through what its
 * button or gesture would call: `view_tap` through the shown main area's hit path, `view_drag` as one whole drag on empty
 * ground. After Phase 8, the Garden volume's: `volume_tap "x z"` through the volume's hit path, `volume_drag "dx dz"` one whole
 * drag on empty ground and `volume_move "dx dz"` one on the selected item (volume meters across the floor, +Z its front),
 * `volume_turn left|right`, `volume_reset`, `volume_north`, and `volume_viewpoint front|right|back|left`, which stands in for
 * walking around the volume, which the emulator can't. Main thread.
 */
class DebugIndoorCommands(private val app: AppContainer) {
    private val indoor get() = app.indoorView
    private val volume get() = app.volumeView

    /** False when [cmd] isn't one of these. */
    fun handle(cmd: String, arg: String?): Boolean {
        when (cmd) {
            "view_tap" -> numbers(arg)?.let { (x, z) -> indoor.tapAt(Vec2(x, z)) }
            "view_drag" -> numbers(arg)?.let { (dx, dy) -> drag(dx, dy) }
            "view_zoom" -> zoom(arg)
            "view_turn" -> indoor.turn(if (arg == "left") -1 else 1)
            "view_reset" -> indoor.reset()
            "view_north" -> indoor.north()
            "arm_view" -> arg?.let(::armView)
            "place_center" -> arg?.let(indoor::placeCenter)
            "shopping" -> app.inspectorPanes.show(InspectorPane.SHOPPING)
            "export" -> export(arg)
            "import_apply" -> app.boundaryImport.apply()
            "import_cancel" -> app.boundaryImport.cancel()
            "snap_save" -> app.snapshots.save(arg)
            "snap_restore" -> arg?.toIntOrNull()?.let { n -> app.snapshots.list.value.getOrNull(n - 1)?.let { app.snapshots.restore(it.id) } }
            "snap_delete" -> arg?.toIntOrNull()?.let { n -> app.snapshots.list.value.getOrNull(n - 1)?.let { app.snapshots.delete(it.id) } }
            "volume_tap" -> numbers(arg)?.let { (x, z) -> volume.tapAt(Vec2(x, z)) }
            "volume_drag" -> numbers(arg)?.let { (dx, dz) -> volumeDrag(null, dx, dz) }
            "volume_move" -> numbers(arg)?.let { (dx, dz) -> app.planSession.state.value.editor.selectedUid?.let { volumeDrag(it, dx, dz) } }
            "volume_turn" -> volume.turn(if (arg == "left") -1 else 1)
            "volume_reset" -> volume.reset()
            "volume_north" -> volume.north()
            "volume_viewpoint" -> VIEWPOINTS.indexOf(arg).takeIf { it >= 0 }?.let(volume::onViewpoint)
            else -> return false
        }
        return true
    }

    /** The Add pane's card: opens the pane if it isn't up, then pinches the card (a second pinch disarms). */
    private fun armView(typeId: String) {
        if (app.inspectorPanes.pane.value != InspectorPane.ADD) app.inspectorPanes.show(InspectorPane.ADD)
        indoor.arm(typeId)
    }

    /** §5.7's `export "png|json|both on|off"`: Export with "Include location" on or off. */
    private fun export(arg: String?) {
        val parts = arg?.trim()?.split(WHITESPACE).orEmpty()
        val kinds =
            when (parts.getOrNull(0)) {
                "png" -> listOf(ExportKind.PNG)
                "json" -> listOf(ExportKind.JSON)
                else -> ExportKind.entries
            }
        app.planExport.export(kinds, includeLocation = parts.getOrNull(1) == "on")
    }

    /** One complete pinch-drag on empty ground, in dp with y down. */
    private fun drag(dx: Double, dy: Double) {
        indoor.dragStart(onItem = null)
        indoor.dragBy(dx, dy)
        indoor.dragEnd()
    }

    /** One complete pinch-drag in the Garden volume, starting on [onItem] or on empty ground, in volume meters. */
    private fun volumeDrag(onItem: String?, dx: Double, dz: Double) {
        volume.dragStart(onItem)
        volume.dragBy(Vec3(dx, 0.0, dz))
        volume.dragEnd()
    }

    private fun zoom(arg: String?) {
        when (arg) {
            "in" -> indoor.zoom(1)
            "out" -> indoor.zoom(-1)
            else -> arg?.toIntOrNull()?.let(indoor::zoomTo)
        }
    }

    private fun numbers(arg: String?): List<Double>? =
        arg?.trim()?.split(WHITESPACE)?.mapNotNull(String::toDoubleOrNull)?.takeIf { it.size == PAIR }

    private companion object {
        val WHITESPACE = Regex("\\s+")
        const val PAIR = 2
        val VIEWPOINTS = listOf("front", "right", "back", "left")
    }
}
