package com.uaybalam.gaia.core.tour

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class TourReducerTest {
    private val window = setOf(TourCondition.MAIN_AREA)
    private val volume = setOf(TourCondition.VOLUME)
    private val aligning = setOf(TourCondition.NOT_ALIGNED)
    private val aligned = emptySet<TourCondition>()

    @Test
    fun startBeginsAtTheWelcomeAndLogsIt() {
        val result = TourReducer.start(TourId.WINDOW, window, auto = true)
        assertEquals("w_welcome", result.state!!.step.id)
        assertEquals("w_welcome", result.entered!!.id)
        assertEquals("EVT tour_started tour=window auto=true", result.events[0].toString())
        assertEquals("EVT tour_step tour=window step=w_welcome n=1 of=18 how=start", result.events[1].toString())
    }

    @Test
    fun nextWalksEveryWindowStepWithTheMainArea() {
        val ids = walk(TourId.WINDOW, window)
        assertEquals(
            listOf(
                "w_welcome", "w_controls", "w_pinch", "w_drag", "w_plan", "w_plot", "w_undo", "w_add", "w_preview", "w_toolbar",
                "w_summary", "w_item", "w_shopping", "w_plans", "w_settings", "w_footer", "w_garden", "w_done",
            ),
            ids,
        )
    }

    @Test
    fun theVolumeSwapsTheMainAreaStepsForItsOwn() {
        val ids = walk(TourId.WINDOW, volume)
        assertTrue("w_volume" in ids)
        assertTrue("w_preview" !in ids && "w_toolbar" !in ids)
        assertEquals(17, ids.size)
    }

    @Test
    fun theGardenTourIncludesSettingUpOnlyWhileNotAligned() {
        assertTrue("g_align" in walk(TourId.GARDEN, aligning))
        assertTrue("g_align" !in walk(TourId.GARDEN, aligned))
        // 18 since the Controller buttons card (2026-11-21).
        assertEquals(18, walk(TourId.GARDEN, aligning).size)
    }

    @Test
    fun nextOnTheLastStepFinishes() {
        val last = TourState(TourId.WINDOW, Tours.WINDOW.lastIndex)
        val result = TourReducer.next(last, window)
        assertNull(result.state)
        assertEquals(TourEnd.FINISHED, result.ended)
        assertEquals("EVT tour_ended tour=window how=finished step=w_done", result.events.single().toString())
    }

    @Test
    fun backSkipsStepsThatDontApplyAndStopsAtTheFirst() {
        val summary = TourState(TourId.WINDOW, Tours.WINDOW.indexOfFirst { it.id == "w_summary" })
        assertEquals("w_volume", TourReducer.back(summary, volume).state!!.step.id)
        assertEquals("w_toolbar", TourReducer.back(summary, window).state!!.step.id)
        val first = TourState(TourId.WINDOW, 0)
        val stay = TourReducer.back(first, window)
        assertSame(first, stay.state)
        assertTrue(stay.events.isEmpty())
    }

    @Test
    fun aStepsOwnSignalMovesOnAndOthersAreIgnored() {
        val add = TourState(TourId.WINDOW, Tours.WINDOW.indexOfFirst { it.id == "w_add" })
        val ignored = TourReducer.signal(add, TourSignal.PLANS_OPENED, window)
        assertSame(add, ignored.state)
        val done = TourReducer.signal(add, TourSignal.ADD_OPENED, window)
        assertEquals("w_preview", done.state!!.step.id)
        assertEquals("EVT tour_step tour=window step=w_preview n=9 of=18 how=done", done.events.single().toString())
    }

    @Test
    fun thePracticeCardsMoveOnOnlyOnceTheUserHasDoneThem() {
        val pinch = TourState(TourId.WINDOW, Tours.WINDOW.indexOfFirst { it.id == "w_pinch" })
        assertSame(pinch, TourReducer.signal(pinch, TourSignal.PRACTICE_DRAG, window).state)
        val tapped = TourReducer.signal(pinch, TourSignal.PRACTICE_TAP, window)
        assertEquals("w_drag", tapped.state!!.step.id)
        assertSame(tapped.state, TourReducer.signal(tapped.state!!, TourSignal.PRACTICE_TAP, window).state)
        assertEquals("w_plan", TourReducer.signal(tapped.state!!, TourSignal.PRACTICE_DRAG, window).state!!.step.id)
    }

    @Test
    fun aligningFinishesTheSetUpStep() {
        val align = TourState(TourId.GARDEN, Tours.GARDEN.indexOfFirst { it.id == "g_align" })
        val result = TourReducer.signal(align, TourSignal.ALIGNED, aligned)
        assertEquals("g_add", result.state!!.step.id)
    }

    @Test
    fun recheckMovesOnWhenTheStepNoLongerApplies() {
        val align = TourState(TourId.GARDEN, Tours.GARDEN.indexOfFirst { it.id == "g_align" })
        assertSame(align, TourReducer.recheck(align, aligning).state)
        assertEquals("g_add", TourReducer.recheck(align, aligned).state!!.step.id)
    }

    @Test
    fun skipAndReplaceEndWithTheirOwnWords() {
        val plot = TourState(TourId.WINDOW, Tours.WINDOW.indexOfFirst { it.id == "w_plot" })
        assertEquals("EVT tour_ended tour=window how=skipped step=w_plot", TourReducer.skip(plot).events.single().toString())
        assertEquals(TourEnd.REPLACED, TourReducer.replace(plot).ended)
    }

    @Test
    fun theSummaryStepAsksForTheSummaryPane() {
        assertEquals(TourEffect.SHOW_SUMMARY, Tours.WINDOW.first { it.id == "w_summary" }.effect)
    }

    @Test
    fun positionCountsOnlyTheStepsThatApply() {
        val summary = TourState(TourId.WINDOW, Tours.WINDOW.indexOfFirst { it.id == "w_summary" })
        // Two more since the practice cards (2026-11-24).
        assertEquals(11 to 18, summary.position(window))
        assertEquals(10 to 17, summary.position(volume))
    }

    @Test
    fun everyStepIdIsUniqueAndPrefixedByItsTour() {
        Tours.WINDOW.forEach { assertTrue(it.id.startsWith("w_")) }
        Tours.GARDEN.forEach { assertTrue(it.id.startsWith("g_")) }
        val all = Tours.WINDOW + Tours.GARDEN
        assertEquals(all.size, all.map { it.id }.toSet().size)
    }

    @Test
    fun targetlessStepsAreCenteredAndTheControlsStepsShowTheGuide() {
        (Tours.WINDOW + Tours.GARDEN).filter { it.target == null }.forEach { assertTrue(it.layout != TourLayout.CALLOUT) }
        assertEquals(TourLayout.CONTROLS, Tours.WINDOW[1].layout)
        assertEquals(TourLayout.CONTROLS, Tours.GARDEN[1].layout)
    }

    private fun walk(tour: TourId, context: Set<TourCondition>): List<String> {
        var state = TourReducer.start(tour, context, auto = false).state
        val ids = mutableListOf<String>()
        while (state != null) {
            ids += state.step.id
            state = TourReducer.next(state, context).state
        }
        return ids
    }
}
