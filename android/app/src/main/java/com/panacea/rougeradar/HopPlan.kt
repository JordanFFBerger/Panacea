package com.panacea.rougeradar

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDateTime

/** Pure planning logic. Inputs are estimates; never live routing or ticket quotes. */
data class HopPlanStop(
    val id: String,
    val title: String,
    val eventStart: LocalDateTime?,
    val timeType: String,
    val stayMinutes: Int,
    val ticketPriceUsd: Double?,
    val eat: Boolean = false,
    val mealMinutes: Int = 0,
    val mealBudgetUsd: Double? = null,
    val travelMinutes: Int = 0,
    val travelCostUsd: Double? = null,
)

data class HopScheduledStop(
    val id: String,
    val title: String,
    val arrival: LocalDateTime,
    val departure: LocalDateTime,
)

data class HopPlanResult(
    val stops: List<HopScheduledStop>,
    val knownSubtotalUsd: Double,
    val totalEstimateUsd: Double?,
    val missingCosts: List<String>,
    val warnings: List<String>,
)

object HopPlanCalculator {
    private fun cents(value: Double): Long {
        require(value.isFinite() && value >= 0.0) { "Costs must be nonnegative finite numbers" }
        return BigDecimal.valueOf(value).movePointRight(2)
            .setScale(0, RoundingMode.HALF_UP).longValueExact()
    }

    fun calculate(startAt: LocalDateTime, selected: List<HopPlanStop>): HopPlanResult {
        require(selected.size in 1..12) { "Choose between 1 and 12 stops" }
        require(selected.map { it.id }.distinct().size == selected.size) { "A stop cannot be added twice" }
        val scheduled = mutableListOf<HopScheduledStop>()
        val missing = mutableListOf<String>()
        val warnings = mutableListOf<String>()
        var subtotalCents = 0L
        var cursor = startAt

        selected.forEachIndexed { index, stop ->
            require(stop.stayMinutes in 1..1440) { "${stop.title}: stay must be 1–1440 minutes" }
            require(stop.travelMinutes in 0..1440) { "${stop.title}: invalid travel duration" }
            require(!stop.eat || stop.mealMinutes in 0..1440) { "${stop.title}: invalid meal duration" }

            if (index != 0) cursor = cursor.plusMinutes(stop.travelMinutes.toLong())
            val published = stop.eventStart
            if (published != null) {
                if (stop.timeType in setOf("performance", "event")) {
                    if (cursor.isBefore(published)) cursor = published
                    else if (cursor.isAfter(published)) warnings += "${stop.title}: arriving after published start"
                } else if (stop.timeType in setOf("doors", "listed_time")) {
                    if (cursor.isBefore(published)) cursor = published
                    warnings += "${stop.title}: published time is not a confirmed show start"
                }
            }
            val arrival = cursor
            cursor = cursor.plusMinutes(stop.stayMinutes.toLong() + (if (stop.eat) stop.mealMinutes.toLong() else 0L))
            scheduled += HopScheduledStop(stop.id, stop.title, arrival, cursor)

            fun addCost(component: String, amount: Double?) {
                if (amount == null) missing += "${stop.title}: $component"
                else subtotalCents = Math.addExact(subtotalCents, cents(amount))
            }
            addCost("ticket price", stop.ticketPriceUsd)
            if (index > 0) addCost("travel cost", stop.travelCostUsd)
            if (stop.eat) addCost("meal budget", stop.mealBudgetUsd)
        }
        val known = subtotalCents / 100.0
        return HopPlanResult(scheduled, known, if (missing.isEmpty()) known else null, missing, warnings)
    }
}
