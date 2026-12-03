package com.panacea.rougeradar

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DateIdeasTest {
    private val event = SampleEvents.all.first()

    @Test fun suggestsPerformancesAndDiningFromSparseListings() {
        for (category in listOf("Food", "Arts", "Film", "Comedy", "Music")) {
            assertTrue(category, event.copy(category = category, title = "Friday at the Square").isDateIdea())
        }
    }

    @Test fun recognizesExplicitOutingsInOtherCategories() {
        val other = event.copy(category = "Community")
        assertTrue(other.copy(title = "DATE-NIGHT on the river").isDateIdea())
        assertTrue(other.copy(title = "Couples’ workshop").isDateIdea())
        assertFalse(other.copy(title = "Planning meeting: updated dates").isDateIdea())
    }

    @Test fun omitsYouthProgramsEvenInSuggestedCategories() {
        assertFalse(event.copy(category = "Arts", title = "Kids’ pottery workshop").isDateIdea())
        assertFalse(event.copy(category = "Music", title = "Musical story time").isDateIdea())
    }
}
