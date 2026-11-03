package com.uaybalam.gaia.core.plan

import com.uaybalam.gaia.core.TestFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Snapshots (FR-35, DATA-04). */
class SnapshotCodecTest {
    private val plan = TestFixtures.mockupPlan
    private val snapshot = Snapshot("s_00000001", "Before move", 1_793_600_000_000L, plan.content)

    @Test
    fun `a snapshot round trips`() {
        val back = SnapshotCodec.decode(SnapshotCodec.encode(snapshot, plan))!!
        assertEquals(snapshot, back)
        assertEquals(33, back.itemCount)
    }

    @Test
    fun `unknown fields are ignored and other files refused`() {
        val text = SnapshotCodec.encode(snapshot, plan).replaceFirst("{", "{\"extra\":{\"a\":1},")
        assertEquals(snapshot, SnapshotCodec.decode(text))
        assertNull(SnapshotCodec.decode(PlanCodec.encode(plan)))
        assertNull(SnapshotCodec.decode("{\"schema\":\"gaia.snapshot\""))
    }

    @Test
    fun `restoring keeps the live plan's site`() {
        val moved = plan.copy(items = plan.items.drop(1), site = plan.site.copy(markers = plan.site.markers.map { it.copy(anchorId = "anchor-${it.id}") }))
        val restored = PlanReducer.reduce(moved, PlanAction.RestoreContent(snapshot.content), TestFixtures.context()).plan
        assertEquals(33, restored.items.size)
        assertEquals(moved.site, restored.site)
    }
}
