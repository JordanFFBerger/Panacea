'use strict';

// Pure itinerary estimation. All supplied prices are estimates, never live quotes.
const dollars = value => Math.round((value + Number.EPSILON) * 100);
const validMoney = value => value === null || (typeof value === 'number' && Number.isFinite(value) && value >= 0);
const validMinutes = value => Number.isInteger(value) && value >= 0 && value <= 1440;

function makeHopPlan({ startAt, stops } = {}) {
  const start = Date.parse(startAt);
  if (typeof startAt !== 'string' || !Number.isFinite(start) || !/(?:Z|[+-]\d{2}:\d{2})$/.test(startAt)) {
    throw new TypeError('startAt must be an ISO-8601 datetime with an offset');
  }
  if (!Array.isArray(stops) || stops.length < 1 || stops.length > 12) {
    throw new TypeError('stops must contain 1–12 stops');
  }

  const seen = new Set();
  let cursor = start;
  let knownCents = 0;
  const unknownCosts = [];
  const warnings = [];

  const schedule = stops.map((stop, index) => {
    if (!stop || typeof stop.id !== 'string' || !stop.id.trim()) {
      throw new TypeError(`stop ${index + 1}: missing event id`);
    }
    if (seen.has(stop.id)) throw new TypeError(`duplicate stop id: ${stop.id}`);
    seen.add(stop.id);
    if (!validMinutes(stop.stayMinutes) || stop.stayMinutes === 0) {
      throw new TypeError(`stop ${index + 1}: stayMinutes must be 1–1440`);
    }
    const travel = index === 0 ? { minutes: 0, costUsd: 0 } : (stop.travelFromPrevious ?? {});
    if (!validMinutes(travel.minutes)) {
      throw new TypeError(`stop ${index + 1}: travel minutes must be 0–1440`);
    }
    const ticket = stop.ticketPriceUsd ?? null;
    const travelCost = travel.costUsd === undefined ? null : travel.costUsd;
    const mealCost = stop.eat ? (stop.mealBudgetUsd ?? null) : 0;
    if (![ticket, travelCost, mealCost].every(validMoney)) {
      throw new TypeError(`stop ${index + 1}: costs must be nonnegative or null`);
    }
    if (stop.eat && !validMinutes(stop.mealMinutes)) {
      throw new TypeError(`stop ${index + 1}: mealMinutes must be 0–1440`);
    }

    cursor += travel.minutes * 60_000;
    let earliest = null;
    if (stop.eventStartLocal !== undefined && stop.eventStartLocal !== null) {
      earliest = Date.parse(stop.eventStartLocal);
      if (!Number.isFinite(earliest) || typeof stop.eventStartLocal !== 'string' ||
          !/(?:Z|[+-]\d{2}:\d{2})$/.test(stop.eventStartLocal)) {
        throw new TypeError(`stop ${index + 1}: eventStartLocal must be an ISO-8601 datetime with an offset`);
      }
    }
    // Doors/listed times are not confirmed performance times. Never enforce them as fixed show starts.
    if (earliest !== null && ['event', 'performance'].includes(stop.timeType)) {
      if (cursor > earliest) warnings.push(`Stop ${index + 1}: arrival is after the published event start`);
      else cursor = earliest;
    } else if (earliest !== null && cursor < earliest) {
      // Can suggest waiting for listed opening, but this is not a performance-time guarantee.
      cursor = earliest;
      if (stop.timeType === 'doors' || stop.timeType === 'listed_time')
        warnings.push(`Stop ${index + 1}: published time is ${stop.timeType}, not confirmed show start`);
    }
    const arrival = new Date(cursor).toISOString();
    cursor += (stop.stayMinutes + (stop.eat ? stop.mealMinutes : 0)) * 60_000;

    for (const [label, cost] of [['ticket', ticket], ['travel', travelCost], ['meal', mealCost]]) {
      if (cost === null) unknownCosts.push({ stopId: stop.id, component: label });
      else knownCents += dollars(cost);
    }
    return {
      id: stop.id,
      arrivalAt: arrival,
      leaveAt: new Date(cursor).toISOString(),
      stayMinutes: stop.stayMinutes,
      mealMinutes: stop.eat ? stop.mealMinutes : 0,
      costs: { ticketPriceUsd: ticket, travelCostUsd: travelCost, mealBudgetUsd: mealCost }
    };
  });

  const knownSubtotalUsd = knownCents / 100;
  return {
    schedule,
    knownSubtotalUsd,
    totalEstimateUsd: unknownCosts.length ? null : knownSubtotalUsd,
    unknownCosts,
    warnings,
    endsAt: new Date(cursor).toISOString(),
    disclaimer: 'Estimates only. Verify event times, ticket availability, fees, meal prices, and commute quotes.'
  };
}

module.exports = { makeHopPlan };
