package com.uaybalam.gaia.core.editor

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.plan.MoveHow
import com.uaybalam.gaia.core.plan.PlaceSource
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.PlanAction
import com.uaybalam.gaia.core.plan.PlanReducer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UndoStackTest {
    private val ctx = TestFixtures.context()

    private fun apply(plan: Plan, stack: UndoStack, action: PlanAction): Pair<Plan, UndoStack> {
        val result = PlanReducer.reduce(plan, action, ctx)
        return result.plan to stack.record(plan.content, action)
    }

    @Test
    fun `three undos and three redos walk the whole history`() {
        val empty = TestFixtures.plan()
        var (plan, stack) = apply(empty, UndoStack(), PlanAction.PlaceItem("bed", 0.0, 0.0, 0.0, PlaceSource.PINCH))
        val uid = plan.items.single().uid
        apply(plan, stack, PlanAction.MoveItem(uid, 1.0, 1.0, MoveHow.TAP)).also { plan = it.first; stack = it.second }
        apply(plan, stack, PlanAction.RotateItem(uid, 90.0)).also { plan = it.first; stack = it.second }
        val end = plan.content

        val names = ArrayList<String>()
        repeat(3) {
            val (next, entry) = stack.undone(plan.content)!!
            names += entry.action
            stack = next
            plan = plan.withContent(entry.content)
        }
        assertEquals(listOf("rotate_item", "move_item", "place_item"), names)
        assertEquals(empty.content, plan.content)
        assertFalse(stack.canUndo)
        assertNull(stack.undone(plan.content))

        names.clear()
        repeat(3) {
            val (next, entry) = stack.redone(plan.content)!!
            names += entry.action
            stack = next
            plan = plan.withContent(entry.content)
        }
        assertEquals(listOf("place_item", "move_item", "rotate_item"), names)
        assertEquals(end, plan.content)
        assertFalse(stack.canRedo)
    }

    @Test
    fun `it keeps the newest 100 steps`() {
        var plan = TestFixtures.plan()
        var stack = UndoStack()
        repeat(101) { i ->
            apply(plan, stack, PlanAction.PlaceItem("tomato", i.toDouble(), 0.0, 0.0, PlaceSource.PINCH)).also {
                plan = it.first
                stack = it.second
            }
        }
        assertEquals(100, stack.undo.size)
        assertEquals(1, stack.undo.first().content.items.size)
    }

    @Test
    fun `a new action after an undo clears redo`() {
        val empty = TestFixtures.plan()
        var (plan, stack) = apply(empty, UndoStack(), PlanAction.PlaceItem("bed", 0.0, 0.0, 0.0, PlaceSource.PINCH))
        val (undone, entry) = stack.undone(plan.content)!!
        stack = undone
        plan = plan.withContent(entry.content)
        assertTrue(stack.canRedo)
        stack = apply(plan, stack, PlanAction.PlaceItem("tomato", 0.0, 0.0, 0.0, PlaceSource.PINCH)).second
        assertFalse(stack.canRedo)
    }

    @Test
    fun `setting markers isn't recorded`() {
        val plan = TestFixtures.plan()
        val stack = UndoStack().record(plan.content, PlanAction.SetMarkers(Vec2.ZERO, "Gate", Vec2(6.0, 0.0), "Tree"))
        assertFalse(stack.canUndo)
    }
}
