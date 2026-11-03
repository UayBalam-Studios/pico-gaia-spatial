package com.uaybalam.gaia.core.preview

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.plan.SiteFrame
import org.junit.Assert.assertEquals
import org.junit.Test

/** FR-43's fit references: the §6.8 plan in the 728 × 584 dp main area. */
class PreviewFitTest {
    private val plan = TestFixtures.mockupPlan
    private val psi0 = SiteFrame.psi0(plan.plot)
    private val box = PreviewFit.box(plan, TestFixtures.catalog, psi0)
    private val spans = PreviewFit.spans(box, PreviewCamera.basis(52.0, 33.0))

    @Test
    fun `the fit box and its spans`() {
        assertEquals(-2.25, box.minX, 0.01)
        assertEquals(13.40, box.maxX, 0.01)
        assertEquals(-0.30, box.minZ, 0.01)
        assertEquals(21.40, box.maxZ, 0.01)
        assertEquals(26.735, spans.w, 0.001)
        assertEquals(15.670, spans.h, 0.001)
        assertEquals(22.637, spans.d, 0.001)
    }

    @Test
    fun `the fit is width-bound at 25_435 dp per meter`() {
        assertEquals(25.435, PreviewFit.fitScale(spans, AREA_W, AREA_H, 0.0, DP_PER_M), 0.001)
    }

    @Test
    fun `a depth limit shrinks the fit`() {
        assertEquals(14.136, PreviewFit.fitScale(spans, AREA_W, AREA_H, 0.20, DP_PER_M), 0.001)
    }

    @Test
    fun `an empty plan fits a 10 m square on the origin`() {
        val empty = PreviewFit.box(TestFixtures.plan(), TestFixtures.catalog, 0.0)
        assertEquals(FitBox(-5.0, 5.0, -5.0, 5.0), empty)
    }

    @Test
    fun `each zoom level is 1_5 times the last`() {
        val fit = PreviewFit.fitScale(spans, AREA_W, AREA_H, 0.0, DP_PER_M)
        assertEquals(fit * 1.5, PreviewFit.scale(fit, 1), 1e-9)
        assertEquals(57.229, PreviewFit.scale(fit, 2), 0.001)
    }

    private companion object {
        const val AREA_W = 728.0
        const val AREA_H = 584.0
        const val DP_PER_M = 1600.0
    }
}
