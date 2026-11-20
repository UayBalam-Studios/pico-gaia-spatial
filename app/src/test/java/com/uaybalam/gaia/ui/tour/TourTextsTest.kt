package com.uaybalam.gaia.ui.tour

import com.uaybalam.gaia.core.tour.ControlKind
import com.uaybalam.gaia.core.tour.TourStep
import com.uaybalam.gaia.core.tour.Tours
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TourTextsTest {
    private val steps: List<TourStep> = Tours.WINDOW + Tours.GARDEN

    @Test
    fun everyStepHasItsWords() {
        steps.forEach { step ->
            val texts = TourTexts.of(step)
            assertTrue(step.id, texts.title != 0 && texts.body != 0)
        }
    }

    @Test
    fun stepsThatWaitSayWhatToTryAndTheOthersDont() {
        steps.forEach { step ->
            val texts = TourTexts.of(step)
            if (step.await != null) assertNotNull(step.id, texts.tryIt) else assertNull(step.id, texts.tryIt)
        }
    }

    @Test
    fun stepsWithAKeyboardLineHaveTheirShortcuts() {
        steps.filter { ControlKind.KEYS in it.controls }.forEach { assertNotNull(it.id, TourTexts.of(it).keys) }
    }

    @Test
    fun theWordsAreAllDifferent() {
        val titles = steps.map { TourTexts.of(it).body }
        assertEquals(titles.size, titles.toSet().size)
    }

    @Test
    fun everyControlHasWordsAndAnIcon() {
        ControlKind.entries.forEach { kind ->
            val (words, icon) = TourTexts.control(kind)
            assertTrue(kind.name, words != 0 && icon != 0)
        }
    }
}
