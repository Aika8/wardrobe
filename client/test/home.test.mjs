import { test } from 'node:test';
import assert from 'node:assert/strict';
import { defaultOccasion, greeting, nextIndex, recentItems } from '../src/home.ts';

test('greeting changes at 5, 12, 18 and 23 o’clock', () => {
  const at = (h) => greeting(h);
  assert.equal(at(0), 'Доброй ночи');
  assert.equal(at(4), 'Доброй ночи');
  assert.equal(at(5), 'Доброе утро');
  assert.equal(at(11), 'Доброе утро');
  assert.equal(at(12), 'Добрый день');
  assert.equal(at(17), 'Добрый день');
  assert.equal(at(18), 'Добрый вечер');
  assert.equal(at(22), 'Добрый вечер');
  assert.equal(at(23), 'Доброй ночи');
});

test('greeting refuses what is not an hour', () => {
  for (const bad of [-1, 24, 7.5, NaN]) assert.throws(() => greeting(bad), RangeError, String(bad));
});

test('defaultOccasion: OFFICE Monday to Friday, WEEKEND Saturday and Sunday', () => {
  // 2026-12-07 is a Monday.
  const week = ['07', '08', '09', '10', '11', '12', '13'].map((d) => defaultOccasion(`2026-12-${d}`));
  assert.deepEqual(week, ['OFFICE', 'OFFICE', 'OFFICE', 'OFFICE', 'OFFICE', 'WEEKEND', 'WEEKEND']);
  assert.equal(defaultOccasion('2027-01-01'), 'OFFICE'); // a Friday
  assert.throws(() => defaultOccasion('2026-02-30'), RangeError);
});

test('recentItems: the last ones of GET /items, newest first, at most n', () => {
  const items = ['a', 'b', 'c', 'd', 'e', 'f', 'g'];
  assert.deepEqual(recentItems(items, 5), ['g', 'f', 'e', 'd', 'c']);
  assert.deepEqual(recentItems(['a', 'b'], 5), ['b', 'a']);
  assert.deepEqual(recentItems(items.slice(0, 5), 5), ['e', 'd', 'c', 'b', 'a']);
  assert.deepEqual(recentItems([], 5), []);
  assert.deepEqual(recentItems(items, 0), []);
  assert.deepEqual(items, ['a', 'b', 'c', 'd', 'e', 'f', 'g'], 'the input is not changed');
  assert.throws(() => recentItems(items, -1), RangeError);
});

test('nextIndex goes round and is 0 with none', () => {
  assert.equal(nextIndex(0, 3), 1);
  assert.equal(nextIndex(1, 3), 2);
  assert.equal(nextIndex(2, 3), 0);
  assert.equal(nextIndex(0, 1), 0);
  assert.equal(nextIndex(0, 0), 0);
  assert.equal(nextIndex(5, 0), 0);
});
