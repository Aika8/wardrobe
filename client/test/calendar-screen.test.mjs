import { test } from 'node:test';
import assert from 'node:assert/strict';
import {
  dayThumbs,
  idleUnwearable,
  monthPeriod,
  monthTotals,
  notWornLabel,
  outfitsLabel,
  parseYearMonth,
  shiftMonth,
} from '../src/calendarScreen.ts';

const item = (id, type, extra = {}) => ({
  id,
  name: id,
  type,
  colour: 'BLACK',
  pattern: 'PLAIN',
  fabric: 'COTTON',
  seasons: [],
  formality: 'CASUAL',
  status: 'CLEAN',
  next: [],
  cut: 'UNKNOWN',
  wearable: true,
  ...extra,
});

const catalogue = [
  item('jeans', 'BOTTOM'),
  item('shirt', 'TOP'),
  item('tee', 'TOP'),
  item('dress', 'DRESS'),
  item('boots', 'SHOES'),
];
const byId = new Map(catalogue.map((i) => [i.id, i]));
const wear = (it, timesWorn) => ({ item: it, timesWorn, lastWorn: null, daysSinceLastWorn: null });

test('two events on a day: the last one logged is shown', () => {
  const thumbs = dayThumbs(
    [
      { on: '2026-12-03', items: ['dress', 'boots'] },
      { on: '2026-12-03', items: ['jeans', 'shirt'] },
    ],
    byId,
  );
  assert.equal(thumbs['2026-12-03'].id, 'shirt');
});

test('a dress wins over a top, a top over the rest, whatever their order in the event', () => {
  const thumbs = dayThumbs(
    [
      { on: '2026-12-01', items: ['jeans', 'tee', 'dress'] },
      { on: '2026-12-02', items: ['boots', 'jeans', 'tee', 'shirt'] },
    ],
    byId,
  );
  assert.equal(thumbs['2026-12-01'].id, 'dress');
  assert.equal(thumbs['2026-12-02'].id, 'tee');
});

test('a day with only shoes shows the shoes; ids the catalogue lacks are skipped', () => {
  const thumbs = dayThumbs(
    [
      { on: '2026-12-05', items: ['boots'] },
      { on: '2026-12-06', items: ['gone', 'jeans'] },
      { on: '2026-12-07', items: ['gone'] },
    ],
    byId,
  );
  assert.equal(thumbs['2026-12-05'].id, 'boots');
  assert.equal(thumbs['2026-12-06'].id, 'jeans');
  assert.equal(Object.hasOwn(thumbs, '2026-12-07'), false);
  assert.deepEqual(Object.keys(thumbs).sort(), ['2026-12-05', '2026-12-06']);
});

test('month totals: events counted, the most worn item, items never worn', () => {
  const events = [
    { on: '2026-12-01', items: ['jeans', 'shirt'] },
    { on: '2026-12-02', items: ['jeans'] },
    { on: '2026-12-02', items: ['dress'] },
  ];
  const stats = [wear(catalogue[0], 2), wear(catalogue[1], 1), wear(catalogue[2], 0), wear(catalogue[3], 1), wear(catalogue[4], 0)];
  assert.deepEqual(monthTotals(events, stats), { outfits: 3, mostWorn: catalogue[0], notWorn: 2 });
});

test('a tie for the most worn: the first in the server order wins', () => {
  const stats = [wear(catalogue[2], 1), wear(catalogue[1], 3), wear(catalogue[3], 3)];
  assert.equal(monthTotals([], stats).mostWorn.id, 'shirt');
});

test('the empty month: no thumbs, zero outfits, nothing most worn, every item unworn', () => {
  assert.deepEqual(dayThumbs([], byId), {});
  const stats = catalogue.map((i) => wear(i, 0));
  assert.deepEqual(monthTotals([], stats), { outfits: 0, mostWorn: null, notWorn: 5 });
  assert.deepEqual(monthTotals([], []), { outfits: 0, mostWorn: null, notWorn: 0 });
});

test('the labels of the tiles agree with the number', () => {
  assert.equal(outfitsLabel(1), 'образ записан');
  assert.equal(outfitsLabel(3), 'образа записано');
  assert.equal(outfitsLabel(14), 'образов записано');
  assert.equal(outfitsLabel(0), 'образов записано');
  assert.equal(outfitsLabel(21), 'образ записан');
  assert.equal(notWornLabel(1), 'вещь не надевалась');
  assert.equal(notWornLabel(2), 'вещи не надевались');
  assert.equal(notWornLabel(6), 'вещей не надевались');
  assert.equal(notWornLabel(0), 'вещей не надевались');
});

test('the card: the first item not worn that cannot be worn now; none → null', () => {
  const trip = item('plum', 'DRESS', { status: 'ON_TRIP', wearable: false });
  const wash = item('wool', 'TOP', { status: 'IN_WASH', wearable: false });
  const unknown = item('old', 'TOP', { wearable: null });
  assert.equal(idleUnwearable([wear(unknown, 0), wear(wash, 1), wear(trip, 0), wear(catalogue[0], 0)]), trip);
  assert.equal(idleUnwearable([wear(unknown, 0), wear(wash, 2), wear(catalogue[0], 0)]), null);
  assert.equal(idleUnwearable([]), null);
});

test('shifting a month crosses year boundaries both ways', () => {
  assert.equal(shiftMonth('2026-12', 1), '2027-01');
  assert.equal(shiftMonth('2027-01', -1), '2026-12');
  assert.equal(shiftMonth('2026-06', 1), '2026-07');
  assert.equal(shiftMonth('2026-06', -1), '2026-05');
  assert.equal(shiftMonth('2026-03', -15), '2024-12');
  assert.throws(() => shiftMonth('9999-12', 1), RangeError);
  assert.throws(() => shiftMonth('0001-01', -1), RangeError);
  assert.throws(() => shiftMonth('2026-13', 1), RangeError);
});

test('the route param: only a real YYYY-MM is a month', () => {
  assert.deepEqual(parseYearMonth('2026-12'), { y: 2026, m: 12 });
  for (const bad of [undefined, '', '2026-13', '2026-00', '2026-1', '2026-12-01', '0000-05', 'дек']) {
    assert.equal(parseYearMonth(bad), null, String(bad));
  }
});

test('the month period runs from the 1st to the last day, leap years included', () => {
  assert.deepEqual(monthPeriod({ y: 2026, m: 12 }), { from: '2026-12-01', to: '2026-12-31' });
  assert.deepEqual(monthPeriod({ y: 2028, m: 2 }), { from: '2028-02-01', to: '2028-02-29' });
  assert.deepEqual(monthPeriod({ y: 2026, m: 2 }), { from: '2026-02-01', to: '2026-02-28' });
});
