package com.uaybalam.gaia.core.tour

import org.junit.Assert.assertEquals
import org.junit.Test

class CalloutPlacementTest {
    private val gap = 16.0
    private val margin = 16.0

    /** PlannerWindow's 1280 × 800 dp with a 440 × 360 card. */
    private fun window(target: Rect2?, prefer: List<CalloutSide>) =
        CalloutPlacement.place(440.0, 360.0, 1280.0, 800.0, target, prefer, gap, margin)

    @Test
    fun noTargetIsTheMiddle() {
        val place = window(null, emptyList())
        assertEquals(CalloutPlace(420.0, 220.0, CalloutSide.CENTER), place)
    }

    @Test
    fun aHeaderButtonGetsItsCardBelowCenteredOnIt() {
        val addItems = Rect2(900.0, 32.0, 956.0, 88.0)
        val place = window(addItems, CalloutPlacement.preferred(TourTarget.ADD_ITEMS))
        assertEquals(CalloutSide.BELOW, place.side)
        assertEquals(88.0 + gap, place.y, 1e-9)
        assertEquals(928.0 - 220.0, place.x, 1e-9)
    }

    @Test
    fun theCardStaysInsideTheOverlayNearAnEdge() {
        val goToGarden = Rect2(1066.0, 32.0, 1256.0, 88.0)
        val place = window(goToGarden, CalloutPlacement.preferred(TourTarget.GO_TO_GARDEN))
        assertEquals(1280.0 - margin - 440.0, place.x, 1e-9)
    }

    @Test
    fun theFooterGetsItsCardAbove() {
        val footer = Rect2(24.0, 712.0, 1256.0, 776.0)
        val place = window(footer, CalloutPlacement.preferred(TourTarget.FOOTER))
        assertEquals(CalloutSide.ABOVE, place.side)
        assertEquals(712.0 - gap - 360.0, place.y, 1e-9)
    }

    @Test
    fun theInspectorGetsItsCardToItsLeftOverTheMainArea() {
        val inspector = Rect2(776.0, 112.0, 1256.0, 696.0)
        val place = window(inspector, CalloutPlacement.preferred(TourTarget.INSPECTOR))
        assertEquals(CalloutSide.LEFT, place.side)
        assertEquals(776.0 - gap - 440.0, place.x, 1e-9)
        assertEquals(404.0 - 180.0, place.y, 1e-9)
    }

    @Test
    fun withNoRoomOnThePreferredSideItTriesTheOthers() {
        // The main area prefers the right; a narrow overlay has room only below.
        val main = Rect2(16.0, 16.0, 500.0, 200.0)
        val place = CalloutPlacement.place(440.0, 360.0, 600.0, 800.0, main, listOf(CalloutSide.RIGHT), gap, margin)
        assertEquals(CalloutSide.BELOW, place.side)
    }

    @Test
    fun withNoRoomAnywhereItIsTheMiddle() {
        val everything = Rect2(0.0, 0.0, 1280.0, 800.0)
        assertEquals(CalloutSide.CENTER, window(everything, listOf(CalloutSide.BELOW)).side)
    }

    @Test
    fun aRailToolInTheDockGetsItsCardToItsRight() {
        // The dock's 1024 × 640 dp, a 320 dp card 12 dp from its target.
        val add = Rect2(16.0, 100.0, 88.0, 164.0)
        val place = CalloutPlacement.place(320.0, 420.0, 1024.0, 640.0, add, CalloutPlacement.preferred(TourTarget.RAIL_ADD), DOCK_GAP, margin)
        assertEquals(CalloutSide.RIGHT, place.side)
        assertEquals(88.0 + DOCK_GAP, place.x, 1e-9)
        assertEquals(margin, place.y, 1e-9)
    }

    @Test
    fun theDocksContentGetsItsCardOverTheMiniMap() {
        // The content column ends at 16 + 96 + 544 = 656 dp; the mini-map's 352 dp column holds the card.
        val content = Rect2(112.0, 100.0, 656.0, 624.0)
        val place = CalloutPlacement.place(320.0, 420.0, 1024.0, 640.0, content, CalloutPlacement.preferred(TourTarget.DOCK_CONTENT), DOCK_GAP, margin)
        assertEquals(CalloutSide.RIGHT, place.side)
        assertEquals(668.0, place.x, 1e-9)
    }

    @Test
    fun theMiniMapGetsItsCardOverTheContent() {
        val map = Rect2(672.0, 100.0, 992.0, 420.0)
        val place = CalloutPlacement.place(320.0, 420.0, 1024.0, 640.0, map, CalloutPlacement.preferred(TourTarget.DOCK_MAP), DOCK_GAP, margin)
        assertEquals(CalloutSide.LEFT, place.side)
        assertEquals(672.0 - DOCK_GAP - 320.0, place.x, 1e-9)
    }

    private companion object {
        const val DOCK_GAP = 12.0
    }

    @Test
    fun inflateGrowsEverySide() {
        assertEquals(Rect2(-2.0, 8.0, 14.0, 24.0), Rect2(0.0, 10.0, 12.0, 22.0).inflate(2.0))
    }
}
