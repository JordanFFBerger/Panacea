import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import test from 'node:test';
import { createContext, runInContext } from 'node:vm';

// Load the same classic scripts and event fixtures as the web discovery page.
const browser = createContext({});
for (const name of ['data.js', 'date-ideas.js']) {
  const source = readFileSync(new URL('../app/' + name, import.meta.url), 'utf8');
  runInContext(source, browser, { filename: name });
}
const isDateIdea = runInContext('isDateIdea', browser);
const catalog = Array.from(runInContext('events', browser));

test('food, music, and arts suggestions are available in the web catalog', () => {
  const suggestions = catalog.filter(isDateIdea);
  assert.deepEqual(suggestions.map(event => event.title), [
    'Jazz under the stars', 'A taste of the Red Stick', 'Clay, play & a little rosé'
  ]);
});

test('an explicitly named outing can qualify in another category', () => {
  assert.ok(isDateIdea({ category: 'Community', title: 'Friday DATE-NIGHT' }));
  assert.ok(isDateIdea({ category: 'Outdoors', title: 'Couples’ workshop' }));
  assert.equal(isDateIdea({ category: 'Other', title: 'Calendar dates updated' }), false);
});

test('youth-specific listings are excluded even when their category matches', () => {
  assert.equal(isDateIdea({ category: 'Arts', title: 'Kids’ pottery' }), false);
  assert.equal(isDateIdea({ category: 'Music', title: 'Musical story time' }), false);
});
