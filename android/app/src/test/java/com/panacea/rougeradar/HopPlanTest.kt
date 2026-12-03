package com.panacea.rougeradar

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDateTime

class HopPlanTest {
    private val start = LocalDateTime.parse("2026-12-05T17:00:00")

    @Test fun calculatesSequenceIncludingMealsAndTravel() {
        val plan = HopPlanCalculator.calculate(start, listOf(
            HopPlanStop("dinner", "Dinner", null, "date_only", 60, 0.0, true, 60, 25.0),
            HopPlanStop("show", "Show", null, "performance", 90, 20.0, false, travelMinutes = 20, travelCostUsd = 8.0),
        ))
        assertEquals(53.0, plan.totalEstimateUsd!!, 0.001)
        assertEquals("2026-12-05T19:20", plan.stops[1].arrival.toString())
    }

    @Test fun missingPriceNeverReportsFullTotal() {
        val plan = HopPlanCalculator.calculate(start, listOf(
            HopPlanStop("a", "Unknown", null, "event", 60, null),
        ))
        assertNull(plan.totalEstimateUsd)
        assertEquals(0.0, plan.knownSubtotalUsd, 0.001)
        assertEquals(1, plan.missingCosts.size)
    }

    @Test fun waitsForScheduledPerformanceAndWarnsWhenLate() {
        val show = HopPlanStop("a", "Show", start.plusHours(2), "performance", 60, 10.0)
        val early = HopPlanCalculator.calculate(start, listOf(show))
        assertEquals(start.plusHours(2), early.stops[0].arrival)
        val late = HopPlanCalculator.calculate(start.plusHours(3), listOf(show))
        assertTrue(late.warnings.any { it.contains("after published start") })
    }

    @Test fun doorsTimeIsNotCalledConfirmedPerformance() {
        val result = HopPlanCalculator.calculate(start, listOf(
            HopPlanStop("doors", "Concert", start.plusHours(1), "doors", 90, 0.0)
        ))
        assertTrue(result.warnings.any { it.contains("not a confirmed show start") })
    }

    @Test fun duplicateAndInvalidStopsAreRejected() {
        val stop = HopPlanStop("a", "Dinner", null, "date_only", 60, 0.0)
        assertThrows(IllegalArgumentException::class.java) {
            HopPlanCalculator.calculate(start, listOf(stop, stop))
        }
        assertThrows(IllegalArgumentException::class.java) {
            HopPlanCalculator.calculate(start, listOf(stop.copy(stayMinutes = -2)))
        }
    }

    @Test fun freeEventHasZeroKnownTotal() {
        val plan = HopPlanCalculator.calculate(start, listOf(
            HopPlanStop("free", "Free gathering", null, "date_only", 30, 0.0)
        ))
        assertEquals(0.0, plan.totalEstimateUsd!!, 0.001)
    }
}
