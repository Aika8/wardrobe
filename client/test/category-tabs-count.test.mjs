import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { tabCells, tabCountText } from '../src/ui/categoryTabs.ts';
import { GROUP_SEPARATOR, numberText } from '../src/ui/statTile.ts';

test('a tab count is written like a StatTile number', () => {
  assert.equal(tabCountText(1234), `1${GROUP_SEPARATOR}234`);
  assert.equal(tabCountText(0), '0');
  for (const n of [7, 999, 1000, 1_234_567]) assert.equal(tabCountText(n), numberText(n));
});

test('a negative or fractional count throws', () => {
  for (const bad of [-1, 1.5, Number.NaN]) {
    assert.throws(() => tabCountText(bad), RangeError, `tabCountText(${bad})`);
  }
});

test('the count text is not part of a cell', () => {
  const cells = tabCells([{ key: 'all', title: 'Все', count: 1234 }], 'all');
  assert.deepEqual(cells, [{ key: 'all', title: 'Все', selected: true }]);
});

test('CategoryTabs shows the count and its label through tabCountText, never the raw number', () => {
  const source = readFileSync(new URL('../src/ui/CategoryTabs.tsx', import.meta.url), 'utf8');
  assert.match(source, /tabCountText\(count\)/);
  assert.match(source, /accessibilityLabel=\{countText === undefined \? cell\.title : `\$\{cell\.title\} \$\{countText\}`\}/);
  assert.match(source, /> \{countText\}<\/Text>/);
  assert.doesNotMatch(source, /\{count\}/);
});
