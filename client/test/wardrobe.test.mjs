import { test } from 'node:test';
import assert from 'node:assert/strict';
import { statusChips, subtitle } from '../src/wardrobe.ts';

test('the subtitle counts items in the right form and says there is no limit', () => {
  assert.equal(subtitle(0), '0 вещей · без ограничений');
  assert.equal(subtitle(1), '1 вещь · без ограничений');
  assert.equal(subtitle(64), '64 вещи · без ограничений');
});

test('the subtitle refuses a count that is not a whole number from 0 up', () => {
  assert.throws(() => subtitle(-1), RangeError);
  assert.throws(() => subtitle(1.5), RangeError);
});

test('status chips: «Все» with the total, then every status in order with its count', () => {
  const chips = statusChips({ CLEAN: 52, IN_WASH: 7, IN_REPAIR: 2, ON_TRIP: 3 }, 64);
  assert.deepEqual(chips, [
    { key: 'ALL', label: 'Все', count: 64 },
    { key: 'CLEAN', label: 'Чистое', count: 52 },
    { key: 'IN_WASH', label: 'В стирке', count: 7 },
    { key: 'IN_REPAIR', label: 'В ремонте', count: 2 },
    { key: 'ON_TRIP', label: 'В поездке', count: 3 },
  ]);
});

test('status chips with zero counts are present', () => {
  const chips = statusChips({ CLEAN: 0, IN_WASH: 0, IN_REPAIR: 0, ON_TRIP: 0 }, 0);
  assert.equal(chips.length, 5);
  assert.ok(chips.every((c) => c.count === 0));
  assert.deepEqual(chips.map((c) => c.key), ['ALL', 'CLEAN', 'IN_WASH', 'IN_REPAIR', 'ON_TRIP']);
});
