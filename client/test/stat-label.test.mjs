import { test } from 'node:test';
import assert from 'node:assert/strict';
import { statLabel } from '../src/ui/statTile.ts';

const F = ['вещь не надевалась', 'вещи не надевались', 'вещей не надевались'];

test('three forms agree with the count', () => {
  assert.equal(statLabel(1, F), 'вещь не надевалась');
  assert.equal(statLabel(21, F), 'вещь не надевалась');
  assert.equal(statLabel(3, F), 'вещи не надевались');
  assert.equal(statLabel(1234, F), 'вещи не надевались');
  assert.equal(statLabel(11, F), 'вещей не надевались');
  assert.equal(statLabel(14, F), 'вещей не надевались');
  assert.equal(statLabel(0, F), 'вещей не надевались');
});

test('a plain string label is returned as is, whatever the count', () => {
  for (const n of [0, 1, 3, 11, 1234]) assert.equal(statLabel(n, 'любимая ткань'), 'любимая ткань');
});

test('a count that is negative or not whole throws with forms', () => {
  for (const bad of [-1, 1.5, Number.NaN]) assert.throws(() => statLabel(bad, F), RangeError);
});
