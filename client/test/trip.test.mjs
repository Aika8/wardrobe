import { test } from 'node:test';
import assert from 'node:assert/strict';
import { ApiError } from '../src/api/http.ts';
import { depart, parseTripPlan, planTrip, returnItems } from '../src/api/trips.ts';
import { TYPE_LABEL } from '../src/labels.ts';
import { daysText, planIds, shortageText, slotTitle, TRIP_DAYS, TRIP_TEMPS } from '../src/trip.ts';

function fakeFetch(status, body) {
  const calls = [];
  const fn = async (url, init = {}) => {
    calls.push({ url, method: init.method, body: init.body === undefined ? undefined : JSON.parse(init.body) });
    return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });
  };
  return { fn, calls };
}

const item = (id, type = 'TOP', over = {}) => ({
  id, name: id, type, colour: 'BLACK', pattern: 'PLAIN', fabric: 'COTTON', seasons: ['SUMMER'],
  formality: 'CASUAL', status: 'CLEAN', next: [], cut: 'UNKNOWN', wearable: true, ...over,
});

const PLAN = {
  seasons: ['SUMMER'],
  slots: [
    { type: 'TOP', needed: 3, items: [item('tee'), item('shirt')] },
    { type: 'SHOES', needed: 2, items: [item('sneakers', 'SHOES')] },
  ],
  shortages: [
    { type: 'TOP', needed: 3, found: 2, message: 'Need 3 tops, found 2' },
    { type: 'SHOES', needed: 2, found: 1, message: 'Need 2 shoes, found 1' },
  ],
};

test('planTrip posts the trip to /trips/plan and reads the plan', async () => {
  const { fn, calls } = fakeFetch(200, PLAN);
  const plan = await planTrip('http://s/', { days: 5, minTemp: 15, maxTemp: 25, laundry: true }, fn);
  assert.deepEqual(calls, [
    { url: 'http://s/trips/plan', method: 'POST', body: { days: 5, minTemp: 15, maxTemp: 25, laundry: true } },
  ]);
  assert.deepEqual(plan.seasons, ['SUMMER']);
  assert.deepEqual(plan.slots.map((s) => [s.type, s.needed, s.items.map((i) => i.id)]), [
    ['TOP', 3, ['tee', 'shirt']],
    ['SHOES', 2, ['sneakers']],
  ]);
  assert.deepEqual(plan.shortages[1], { type: 'SHOES', needed: 2, found: 1, message: 'Need 2 shoes, found 1' });
});

test('a plan the contract does not allow throws', () => {
  assert.throws(() => parseTripPlan({ ...PLAN, seasons: ['MONSOON'] }), /season/);
  assert.throws(() => parseTripPlan({ ...PLAN, slots: [{ type: 'HAT', needed: 1, items: [] }] }), /type/);
  assert.throws(() => parseTripPlan({ ...PLAN, slots: [{ type: 'TOP', needed: 0, items: [] }] }), /needed/);
  assert.throws(() => parseTripPlan({ ...PLAN, shortages: [{ type: 'TOP', needed: 1, found: 0, message: '' }] }), /message/);
  assert.throws(() => parseTripPlan({ slots: [], shortages: [] }), /seasons/);
});

test('depart posts the ids to /trips/departures and reads the items', async () => {
  const { fn, calls } = fakeFetch(200, { items: [item('tee', 'TOP', { status: 'ON_TRIP' })] });
  const items = await depart('http://s', ['tee'], fn);
  assert.deepEqual(calls, [{ url: 'http://s/trips/departures', method: 'POST', body: { items: ['tee'] } }]);
  assert.deepEqual(items.map((i) => [i.id, i.status]), [['tee', 'ON_TRIP']]);
});

test('a 409 from depart is an ApiError with the server message', async () => {
  const { fn } = fakeFetch(409, { code: 'ILLEGAL_STATUS_CHANGE', message: 'jeans is IN_WASH' });
  await assert.rejects(depart('http://s', ['jeans'], fn), (e) => {
    assert.ok(e instanceof ApiError);
    assert.equal(e.status, 409);
    assert.equal(e.message, 'jeans is IN_WASH');
    return true;
  });
});

test('returnItems posts one line per item to /trips/returns', async () => {
  const { fn, calls } = fakeFetch(200, { items: [item('tee'), item('shirt', 'TOP', { status: 'IN_WASH' })] });
  const items = await returnItems('http://s', [{ id: 'tee', status: 'CLEAN' }, { id: 'shirt', status: 'IN_WASH' }], fn);
  assert.deepEqual(calls, [
    {
      url: 'http://s/trips/returns',
      method: 'POST',
      body: { items: [{ id: 'tee', status: 'CLEAN' }, { id: 'shirt', status: 'IN_WASH' }] },
    },
  ]);
  assert.deepEqual(items.map((i) => i.status), ['CLEAN', 'IN_WASH']);
});

test('planIds takes every item once, in slot order', () => {
  const both = item('scarf', 'ACCESSORY');
  const plan = {
    slots: [
      { type: 'TOP', needed: 2, items: [item('tee'), both] },
      { type: 'SHOES', needed: 1, items: [item('boots', 'SHOES')] },
      { type: 'ACCESSORY', needed: 1, items: [both] },
    ],
  };
  assert.deepEqual(planIds(plan), ['tee', 'scarf', 'boots']);
  assert.deepEqual(planIds({ slots: [] }), []);
});

test('every shortage type is worded', () => {
  assert.equal(shortageText({ type: 'SHOES', needed: 2, found: 1 }), 'Обувь: нужно 2, нашлось 1');
  const words = {
    TOP: 'Верх', BOTTOM: 'Низ', DRESS: 'Платье', OUTERWEAR: 'Верхняя одежда', SHOES: 'Обувь', ACCESSORY: 'Аксессуар',
  };
  assert.deepEqual(Object.keys(words).sort(), Object.keys(TYPE_LABEL).sort());
  for (const [type, word] of Object.entries(words)) {
    assert.equal(shortageText({ type, needed: 3, found: 0 }), `${word}: нужно 3, нашлось 0`);
  }
  assert.equal(slotTitle({ type: 'TOP', needed: 3 }), 'Верх · нужно 3');
});

test('the presets: days and temperatures', () => {
  assert.deepEqual(TRIP_DAYS, [2, 3, 5, 7, 10, 14]);
  assert.deepEqual(TRIP_TEMPS.map((t) => [t.label, t.minTemp, t.maxTemp]), [
    ['мороз', -15, -5],
    ['холодно', -5, 5],
    ['прохладно', 5, 15],
    ['тепло', 15, 25],
    ['жара', 25, 35],
  ]);
  for (const t of TRIP_TEMPS) assert.ok(Number.isInteger(t.minTemp) && t.minTemp <= t.maxTemp, t.label);
  assert.deepEqual(TRIP_DAYS.map(daysText), ['2 дня', '3 дня', '5 дней', '7 дней', '10 дней', '14 дней']);
});
