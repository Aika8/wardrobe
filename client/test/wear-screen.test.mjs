import { test } from 'node:test';
import assert from 'node:assert/strict';
import {
  costRows,
  forgottenDays,
  PERIODS,
  periodRange,
  periodText,
  unpricedText,
  wornLabel,
} from '../src/wearScreen.ts';

test('the chips are 30 days, 90 days, all time, in this order', () => {
  assert.deepEqual(PERIODS.map((p) => p.label), ['30 дней', '90 дней', 'всё время']);
});

test('30 days ends today and includes it, across a month boundary', () => {
  assert.deepEqual(periodRange('30', '2026-12-12'), { from: '2026-11-13', to: '2026-12-12' });
});

test('30 and 90 days across a year boundary', () => {
  assert.deepEqual(periodRange('30', '2027-01-10'), { from: '2026-12-12', to: '2027-01-10' });
  assert.deepEqual(periodRange('90', '2027-01-10'), { from: '2026-10-13', to: '2027-01-10' });
});

test('90 days across February of a leap year', () => {
  assert.deepEqual(periodRange('90', '2028-03-01'), { from: '2027-12-03', to: '2028-03-01' });
});

test('all time has no from', () => {
  const r = periodRange('all', '2026-12-12');
  assert.deepEqual(r, { to: '2026-12-12' });
  assert.equal('from' in r, false);
});

test('a bad today throws instead of sending a wrong period', () => {
  assert.throws(() => periodRange('30', '2026-02-30'), RangeError);
});

test('the period subtitle', () => {
  assert.equal(periodText(periodRange('30', '2027-01-10')), '12 декабря — 10 января');
  assert.equal(periodText(periodRange('all', '2026-12-12')), 'за всё время по 12 декабря');
});

test('forgotten asks for the period length, 30 for all time', () => {
  assert.deepEqual(['30', '90', 'all'].map(forgottenDays), [30, 90, 30]);
});

test('cost rows: priced rows in the server order, unpriced only counted', () => {
  const answer = {
    to: '2026-12-12',
    items: [
      { itemId: 'coat', tenge: 40000, timesWorn: 4, perWear: 10000 },
      { itemId: 'scarf', tenge: null, timesWorn: 2, perWear: null },
      { itemId: 'dress', tenge: 12000, timesWorn: 0, perWear: null },
      { itemId: 'tee', tenge: 3000, timesWorn: 6, perWear: 500 },
      { itemId: 'boots', tenge: null, timesWorn: 0, perWear: null },
    ],
  };
  const { rows, unpriced } = costRows(answer);
  assert.deepEqual(rows.map((r) => r.itemId), ['coat', 'dress', 'tee']);
  assert.equal(unpriced, 2);
});

test('cost rows of an empty answer', () => {
  assert.deepEqual(costRows({ to: '2026-12-12', items: [] }), { rows: [], unpriced: 0 });
});

test('the unpriced line and the worn label agree with the count', () => {
  assert.equal(unpricedText(1), 'у 1 вещи не указана цена');
  assert.equal(unpricedText(3), 'у 3 вещей не указана цена');
  assert.equal(unpricedText(21), 'у 21 вещи не указана цена');
  assert.equal(wornLabel(1), 'вещь надевалась');
  assert.equal(wornLabel(2), 'вещи надевались');
  assert.equal(wornLabel(0), 'вещей надевались');
});
