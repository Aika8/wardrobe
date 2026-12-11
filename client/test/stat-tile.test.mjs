import { test } from 'node:test';
import assert from 'node:assert/strict';
import { GROUP_SEPARATOR, numberText } from '../src/ui/statTile.ts';

const S = GROUP_SEPARATOR;

test('the separator is the narrow no-break space', () => {
  assert.equal(S, ' ');
});

test('small counts are written as they are', () => {
  assert.equal(numberText(0), '0');
  assert.equal(numberText(7), '7');
  assert.equal(numberText(14), '14');
  assert.equal(numberText(999), '999');
});

test('larger counts are split into groups of three', () => {
  assert.equal(numberText(1000), `1${S}000`);
  assert.equal(numberText(1234), `1${S}234`);
  assert.equal(numberText(100000), `100${S}000`);
  assert.equal(numberText(1_234_567), `1${S}234${S}567`);
});

test('a count that is negative or not whole throws', () => {
  for (const bad of [-1, -1000, 1.5, 0.1, Number.NaN, Number.POSITIVE_INFINITY]) {
    assert.throws(() => numberText(bad), RangeError, `numberText(${bad})`);
  }
});
