import { test } from 'node:test';
import assert from 'node:assert/strict';
import { monthGrid, weekday } from '../src/dates.ts';
import { cellModels, WEEK } from '../src/ui/calendarMonth.ts';

const kinds = (rows) => rows.map((row) => row.map((c) => c.kind));
const D = 'day';
const O = 'out';
const T = 'today';

test('a month starting on Monday: no leading neighbour days, today marked', () => {
  assert.equal(weekday('2026-06-01'), 0);
  const rows = cellModels(monthGrid(2026, 6), {}, '2026-06-10');
  assert.deepEqual(kinds(rows), [
    [D, D, D, D, D, D, D],
    [D, D, T, D, D, D, D],
    [D, D, D, D, D, D, D],
    [D, D, D, D, D, D, D],
    [D, D, O, O, O, O, O],
  ]);
  assert.deepEqual(rows[0].map((c) => c.day), [1, 2, 3, 4, 5, 6, 7]);
  assert.deepEqual(rows[4].map((c) => c.day), [29, 30, 1, 2, 3, 4, 5]);
  assert.ok(rows.flat().every((c) => c.item === null));
});

test('a month starting on Sunday: six leading neighbour days', () => {
  assert.equal(weekday('2026-11-01'), 6);
  const rows = cellModels(monthGrid(2026, 11), {}, '2026-11-01');
  assert.deepEqual(kinds(rows)[0], [O, O, O, O, O, O, T]);
  assert.deepEqual(rows[0].map((c) => c.day), [26, 27, 28, 29, 30, 31, 1]);
  assert.deepEqual(kinds(rows).at(-1), [D, O, O, O, O, O, O]);
  assert.equal(rows.length, 6);
  assert.equal(rows.flat().filter((c) => c.kind !== O).length, 30);
});

test('a thumb lands on its day inside the month and is dropped on a day outside it', () => {
  const shirt = { name: 'Рубашка', type: 'TOP', colour: 'WHITE' };
  const coat = { name: 'Пальто', type: 'OUTERWEAR', colour: 'BEIGE' };
  const rows = cellModels(monthGrid(2026, 12), { '2026-12-03': shirt, '2026-11-30': coat }, '2026-12-11');
  const cells = rows.flat();
  const byIso = new Map(cells.map((c) => [c.iso, c]));
  assert.equal(byIso.get('2026-12-03').item, shirt);
  assert.equal(byIso.get('2026-12-03').kind, D);
  assert.equal(byIso.get('2026-11-30').kind, O);
  assert.equal(byIso.get('2026-11-30').item, null);
  assert.equal(byIso.get('2026-12-11').kind, T);
  assert.equal(byIso.get('2026-12-11').item, null);
  assert.equal(cells.filter((c) => c.item !== null).length, 1);
});

test('today outside the month marks nothing as today', () => {
  for (const today of ['2026-11-30', '2027-01-03', '2025-12-11']) {
    const rows = cellModels(monthGrid(2026, 12), {}, today);
    assert.ok(rows.flat().every((c) => c.kind !== T), today);
  }
});

test('a week that is not seven days wide throws', () => {
  const grid = monthGrid(2026, 12);
  assert.equal(WEEK, 7);
  assert.throws(() => cellModels([grid[0].slice(0, 6)], {}, '2026-12-11'), RangeError);
  assert.throws(() => cellModels([...grid, [...grid[0], grid[1][0]]], {}, '2026-12-11'), RangeError);
  assert.throws(() => cellModels([[]], {}, '2026-12-11'), RangeError);
  assert.deepEqual(cellModels([], {}, '2026-12-11'), []);
});
