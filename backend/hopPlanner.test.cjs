'use strict';
const { test } = require('node:test');
const assert = require('node:assert/strict');
const { makeHopPlan } = require('./hopPlanner.cjs');
const startAt = '2026-12-05T17:00:00-06:00';
const dinner = { id: 'dinner', stayMinutes: 60, ticketPriceUsd: 0, eat: true, mealMinutes: 60, mealBudgetUsd: 25 };
const concert = { id: 'concert', stayMinutes: 90, ticketPriceUsd: 20, eat: false, travelFromPrevious: { minutes: 20, costUsd: 8 } };

test('makes sequential itinerary with transit, meal and cents-safe known prices', () => {
  const plan = makeHopPlan({ startAt, stops: [dinner, concert] });
  assert.equal(plan.schedule.length, 2);
  assert.equal(plan.totalEstimateUsd, 53);
  assert.equal(plan.knownSubtotalUsd, 53);
  assert.equal(plan.schedule[1].arrivalAt, '2026-12-06T01:20:00.000Z');
  assert.equal(plan.unknownCosts.length, 0);
});

test('unknown prices must not be described as a complete total', () => {
  const plan = makeHopPlan({ startAt, stops: [{ ...dinner, mealBudgetUsd: null }, { ...concert, travelFromPrevious: { minutes: 15 } }] });
  assert.equal(plan.totalEstimateUsd, null);
  assert.equal(plan.knownSubtotalUsd, 20);
  assert.deepEqual(plan.unknownCosts.map(x => x.component).sort(), ['meal', 'travel']);
});

test('supports free event and no meal', () => {
  const plan = makeHopPlan({ startAt, stops: [{ id: 'free', stayMinutes: 30, ticketPriceUsd: 0, eat: false }] });
  assert.equal(plan.totalEstimateUsd, 0);
  assert.equal(plan.schedule[0].mealMinutes, 0);
});

test('waits for a published performance time and warns when late', () => {
  const timely = makeHopPlan({ startAt, stops: [{ id: 'show', stayMinutes: 60, ticketPriceUsd: 0, eventStartLocal: '2026-12-05T19:00:00-06:00', timeType: 'performance' }] });
  assert.equal(timely.schedule[0].arrivalAt, '2026-12-06T01:00:00.000Z');
  const late = makeHopPlan({ startAt: '2026-12-05T20:00:00-06:00', stops: [{ id: 'show', stayMinutes: 60, ticketPriceUsd: 0, eventStartLocal: '2026-12-05T19:00:00-06:00', timeType: 'performance' }] });
  assert.match(late.warnings[0], /after/);
});

test('does not represent doors time as verified performance start', () => {
  const plan = makeHopPlan({ startAt, stops: [{ id: 'doors', stayMinutes: 45, ticketPriceUsd: 0, eventStartLocal: '2026-12-05T18:00:00-06:00', timeType: 'doors' }] });
  assert.match(plan.warnings[0], /not confirmed show start/);
});

test('rejects bad duration, duplicate stops, malformed time and negative costs', () => {
  assert.throws(() => makeHopPlan({ startAt, stops: [dinner, dinner] }), /duplicate/);
  assert.throws(() => makeHopPlan({ startAt, stops: [{ ...dinner, stayMinutes: -1 }] }), /stayMinutes/);
  assert.throws(() => makeHopPlan({ startAt, stops: [{ ...dinner, mealBudgetUsd: -25 }] }), /costs/);
  assert.throws(() => makeHopPlan({ startAt: 'tomorrow', stops: [dinner] }), /startAt/);
});
