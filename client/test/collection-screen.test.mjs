import { test } from 'node:test';
import assert from 'node:assert/strict';
import { collectionSubtitle, gridRows } from '../src/collectionScreen.ts';

const ids = (n) => Array.from({ length: n }, (_, i) => `i${i + 1}`);

test('no items: no rows', () => {
  assert.deepEqual(gridRows([], 3), []);
});

test('one item: one row padded with two nulls', () => {
  assert.deepEqual(gridRows(ids(1), 3), [['i1', null, null]]);
});

test('three items: one full row', () => {
  assert.deepEqual(gridRows(ids(3), 3), [['i1', 'i2', 'i3']]);
});

test('four items: a full row, then one item and two nulls', () => {
  assert.deepEqual(gridRows(ids(4), 3), [
    ['i1', 'i2', 'i3'],
    ['i4', null, null],
  ]);
});

test('seventeen items: six rows in the server order, the last padded with one null', () => {
  const rows = gridRows(ids(17), 3);
  assert.equal(rows.length, 6);
  assert.ok(rows.every((r) => r.length === 3));
  assert.deepEqual(rows.flat().filter((x) => x !== null), ids(17));
  assert.deepEqual(rows[5], ['i16', 'i17', null]);
});

test('the input is not changed', () => {
  const items = ids(4);
  gridRows(items, 3);
  assert.deepEqual(items, ids(4));
});

test('columns below 1 or not whole throw', () => {
  assert.throws(() => gridRows(ids(3), 0));
  assert.throws(() => gridRows(ids(3), -1));
  assert.throws(() => gridRows(ids(3), 1.5));
  assert.throws(() => gridRows([], 0));
});

test('one column: one item per row', () => {
  assert.deepEqual(gridRows(ids(2), 1), [['i1'], ['i2']]);
});

test('the subtitle counts the items the server sent', () => {
  const item = (id) => ({ id });
  assert.equal(collectionSubtitle([]), '0 вещей');
  assert.equal(collectionSubtitle([item('a')]), '1 вещь');
  assert.equal(collectionSubtitle(ids(3).map(item)), '3 вещи');
  assert.equal(collectionSubtitle(ids(17).map(item)), '17 вещей');
});
