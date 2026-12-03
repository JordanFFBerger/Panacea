package com.panacea.rougeradar

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class HopDraft(
    val key: String,
    val stay: String = "60",
    val eat: Boolean = false,
    val mealMinutes: String = "45",
    val mealBudget: String = "",
    val travelMinutes: String = "",
    val travelCost: String = "",
)

private val clockFormat = DateTimeFormatter.ofPattern("h:mm a", Locale.US)

/** Simple, local-only planner: no real route quotes, coupons, purchases or reservations. */
@Composable
fun HopPlannerScreen(events: List<Event>) {
    var drafts by remember { mutableStateOf<List<HopDraft>>(emptyList()) }
    var dateText by remember { mutableStateOf(LocalDate.now().toString()) }
    var startText by remember { mutableStateOf("17:00") }
    var addExpanded by remember { mutableStateOf(false) }
    val available = events.filterNot { event -> drafts.any { it.key == event.key } }

    fun update(key: String, change: (HopDraft) -> HopDraft) {
        drafts = drafts.map { if (it.key == key) change(it) else it }
    }

    val plan = remember(drafts, events, dateText, startText) {
        runCatching {
            val date = LocalDate.parse(dateText)
            val start = LocalTime.parse(startText)
            val known = events.associateBy { it.key }
            val selections = drafts.mapIndexed { index, draft ->
                val event = requireNotNull(known[draft.key]) { "An event is no longer in the catalog" }
                val duration = draft.stay.toIntOrNull()
                require(duration != null && duration in 1..1440) { "${event.title}: enter a valid stay (1–1440 minutes)" }
                val travel = if (index == 0) 0 else draft.travelMinutes.toIntOrNull()
                require(travel != null && travel in 0..1440) { "${event.title}: enter estimated travel minutes" }
                fun dollars(value: String): Double? {
                    if (value.isBlank()) return null
                    val number = value.toDoubleOrNull()
                    require(number != null && number.isFinite() && number >= 0) { "${event.title}: enter a valid nonnegative dollar amount" }
                    return number
                }
                val mealDuration = if (draft.eat) draft.mealMinutes.toIntOrNull() else 0
                require(mealDuration != null && mealDuration in 0..1440) { "${event.title}: enter valid meal minutes" }
                val published = event.listing?.takeIf { it.timeType != "date_only" }?.let {
                    OffsetDateTime.parse(it.startLocal).toLocalDateTime()
                }
                HopPlanStop(
                    id = event.key,
                    title = event.title,
                    eventStart = published,
                    timeType = event.listing?.timeType ?: "date_only",
                    stayMinutes = duration,
                    ticketPriceUsd = event.amount,
                    eat = draft.eat,
                    mealMinutes = mealDuration,
                    mealBudgetUsd = if (draft.eat) dollars(draft.mealBudget) else null,
                    travelMinutes = travel,
                    travelCostUsd = if (index == 0) null else dollars(draft.travelCost),
                )
            }
            HopPlanCalculator.calculate(LocalDateTime.of(date, start), selections)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("hop-screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("🐇 Hop", style = MaterialTheme.typography.headlineMedium)
            Text("Build your day or night out", style = MaterialTheme.typography.titleMedium)
            Text("Plan up to 12 stops. Prices and travel are estimates, not live quotes.",
                style = MaterialTheme.typography.bodySmall)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = dateText, onValueChange = { dateText = it },
                    label = { Text("Date YYYY-MM-DD") }, singleLine = true,
                    modifier = Modifier.weight(1.35f), shape = RectangleShape)
                OutlinedTextField(value = startText, onValueChange = { startText = it },
                    label = { Text("Start HH:mm") }, singleLine = true,
                    modifier = Modifier.weight(1f), shape = RectangleShape)
            }
        }
        item {
            Box {
                Button(onClick = { addExpanded = true }, enabled = available.isNotEmpty() && drafts.size < 12,
                    shape = RectangleShape, modifier = Modifier.testTag("hop-add")) {
                    Text("+ Add event")
                }
                DropdownMenu(expanded = addExpanded, onDismissRequest = { addExpanded = false }) {
                    available.take(50).forEach { event ->
                        DropdownMenuItem(text = { Text("${event.title} · ${event.dateLabel}") }, onClick = {
                            if (drafts.isEmpty()) dateText = event.date.toString()
                            drafts = drafts + HopDraft(event.key)
                            addExpanded = false
                        })
                    }
                }
            }
            if (events.isEmpty()) Text("No events loaded. Start your API and refresh Discover.",
                style = MaterialTheme.typography.bodyMedium)
        }
        items(drafts, key = { it.key }) { draft ->
            val event = events.firstOrNull { it.key == draft.key }
            if (event != null) {
                OutlinedCard(shape = RectangleShape, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.weight(1f)) {
                                Text(event.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("${event.dateLabel} · ${event.time} · ${event.venue}",
                                    style = MaterialTheme.typography.bodySmall)
                                Text(event.priceLabel, style = MaterialTheme.typography.labelMedium)
                            }
                            TextButton(onClick = { drafts = drafts.filterNot { it.key == draft.key } }) {
                                Text("Remove")
                            }
                        }
                        OutlinedTextField(value = draft.stay, onValueChange = { update(draft.key) { old -> old.copy(stay = it) } },
                            label = { Text("Stay (minutes)") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RectangleShape, modifier = Modifier.fillMaxWidth())
                        if (draft.key != drafts.firstOrNull()?.key) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = draft.travelMinutes, onValueChange = { update(draft.key) { old -> old.copy(travelMinutes = it) } },
                                    label = { Text("Travel min") }, singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = RectangleShape, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = draft.travelCost, onValueChange = { update(draft.key) { old -> old.copy(travelCost = it) } },
                                    label = { Text("Travel cost $ (optional)") }, singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    shape = RectangleShape, modifier = Modifier.weight(1.4f))
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Include eating at this stop", modifier = Modifier.weight(1f))
                            Switch(checked = draft.eat, onCheckedChange = { checked -> update(draft.key) { old -> old.copy(eat = checked) } })
                        }
                        if (draft.eat) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = draft.mealMinutes, onValueChange = { update(draft.key) { old -> old.copy(mealMinutes = it) } },
                                    label = { Text("Meal min") }, singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = RectangleShape, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = draft.mealBudget, onValueChange = { update(draft.key) { old -> old.copy(mealBudget = it) } },
                                    label = { Text("Meal budget $ (optional)") }, singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    shape = RectangleShape, modifier = Modifier.weight(1.4f))
                            }
                        }
                    }
                }
            }
        }
        if (drafts.isNotEmpty()) item {
            HorizontalDivider()
            if (plan.isSuccess) {
                val result = plan.getOrThrow()
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("hop-summary")) {
                    Text("Your schedule", style = MaterialTheme.typography.titleLarge)
                    result.stops.forEach { stop ->
                        Text("${stop.arrival.format(clockFormat)} – ${stop.departure.format(clockFormat)}  ${stop.title}")
                    }
                    Text("Known subtotal: $${"%.2f".format(Locale.US, result.knownSubtotalUsd)}",
                        style = MaterialTheme.typography.titleMedium)
                    Text(if (result.totalEstimateUsd == null) "Full total unavailable: some costs are missing" else
                        "Estimated total: $${"%.2f".format(Locale.US, result.totalEstimateUsd)}",
                        style = MaterialTheme.typography.titleMedium)
                    result.missingCosts.forEach { Text("Unknown: $it", style = MaterialTheme.typography.bodySmall) }
                    result.warnings.forEach { Text("Check timing: $it", style = MaterialTheme.typography.bodySmall) }
                    Text("Verify ticket availability, service fees, opening times, transit and meal prices before going.",
                        style = MaterialTheme.typography.bodySmall)
                }
            } else {
                Text("Check your plan: ${plan.exceptionOrNull()?.message}", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
