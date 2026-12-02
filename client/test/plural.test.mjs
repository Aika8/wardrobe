import { test } from 'node:test';
import assert from 'node:assert/strict';
import { ITEM_FORMS, OUTFIT_FORMS, countText, itemsCount, plural } from '../src/plural.ts';

const CASES = [
  [0, 'many'], [1, 'one'], [2, 'few'], [4, 'few'], [5, 'many'],
  [11, 'many'], [12, 'many'], [13, 'many'], [14, 'many'],
  [21, 'one'], [22, 'few'], [25, 'many'], [101, 'one'], [111, 'many'], [1_000_000, 'many'],
];
const INDEX = { one: 0, few: 1, many: 2 };

for (const [name, forms] of [['items', ITEM_FORMS], ['outfits', OUTFIT_FORMS]]) {
  test(`${name}: every expected count gets the right form`, () => {
    for (const [n, form] of CASES) {
      const word = forms[INDEX[form]];
      assert.equal(plural(n, ...forms), word, `plural(${n})`);
      assert.equal(countText(n, forms), `${n} ${word}`, `countText(${n})`);
    }
  });
}

test('the ready item and outfit texts', () => {
  assert.equal(itemsCount(1), '1 вещь');
  assert.equal(itemsCount(3), '3 вещи');
  assert.equal(itemsCount(17), '17 вещей');
  assert.equal(itemsCount(64), '64 вещи');
  assert.equal(countText(21, OUTFIT_FORMS), '21 образ');
  assert.equal(countText(111, OUTFIT_FORMS), '111 образов');
});

test('a negative or non-integer count throws', () => {
  for (const bad of [-1, -21, 1.5, 0.1, Number.NaN, Number.POSITIVE_INFINITY]) {
    assert.throws(() => plural(bad, ...ITEM_FORMS), RangeError, `plural(${bad})`);
    assert.throws(() => itemsCount(bad), RangeError, `itemsCount(${bad})`);
  }
});
