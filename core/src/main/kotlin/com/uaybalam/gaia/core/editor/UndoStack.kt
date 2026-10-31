package com.uaybalam.gaia.core.editor

import com.uaybalam.gaia.core.config.UndoConfig
import com.uaybalam.gaia.core.plan.PlanAction
import com.uaybalam.gaia.core.plan.PlanContent

/** A plan's content and the name of the action it undoes. */
data class UndoEntry(val content: PlanContent, val action: String)

/** Undo and redo over plan content (FR-12). A new action clears redo; site actions aren't recorded. Immutable. */
data class UndoStack(val undo: List<UndoEntry> = emptyList(), val redo: List<UndoEntry> = emptyList()) {
    val canUndo: Boolean get() = undo.isNotEmpty()
    val canRedo: Boolean get() = redo.isNotEmpty()

    /** Records [before] if undo covers [action]. */
    fun record(before: PlanContent, action: PlanAction): UndoStack {
        val name = action.undoName ?: return this
        return UndoStack((undo + UndoEntry(before, name)).takeLast(UndoConfig.MAX_STEPS), emptyList())
    }

    /** One step back from [current]: the stack afterward and the entry to restore, or null with nothing to undo. */
    fun undone(current: PlanContent): Pair<UndoStack, UndoEntry>? {
        val entry = undo.lastOrNull() ?: return null
        return UndoStack(undo.dropLast(1), redo + UndoEntry(current, entry.action)) to entry
    }

    /** One step forward from [current]: the stack afterward and the entry to restore, or null with nothing to redo. */
    fun redone(current: PlanContent): Pair<UndoStack, UndoEntry>? {
        val entry = redo.lastOrNull() ?: return null
        return UndoStack(undo + UndoEntry(current, entry.action), redo.dropLast(1)) to entry
    }
}
