import { test } from 'node:test';
import assert from 'node:assert/strict';
import { tabCells } from '../src/ui/categoryTabs.ts';

const BUILDER = [
  { key: 'all', title: 'Все' },
  { key: 'top', title: 'Верх' },
  { key: 'bottom', title: 'Низ' },
  { key: 'outer', title: 'Верхняя' },
  { key: 'shoes', title: 'Обувь' },
  { key: 'accessories', title: 'Аксессуары' },
];

test('cells keep the input order and mark the selected tab', () => {
  const cells = tabCells(BUILDER, 'top');
  assert.deepEqual(cells.map((c) => c.key), BUILDER.map((t) => t.key));
  assert.deepEqual(cells.map((c) => c.title), BUILDER.map((t) => t.title));
  assert.deepEqual(cells.filter((c) => c.selected).map((c) => c.key), ['top']);
});

test('a selected key that is not among the tabs selects the first', () => {
  const cells = tabCells(BUILDER, 'dresses');
  assert.deepEqual(cells.filter((c) => c.selected).map((c) => c.key), ['all']);
  assert.equal(tabCells(BUILDER, '')[0].selected, true);
});

test('exactly one tab is selected', () => {
  for (const t of BUILDER) {
    assert.equal(tabCells(BUILDER, t.key).filter((c) => c.selected).length, 1);
  }
});

test('an empty list gives no cells', () => {
  assert.deepEqual(tabCells([], 'top'), []);
});

test('the count is not part of a cell', () => {
  const [cell] = tabCells([{ key: 'top', title: 'Верх', count: 12 }], 'top');
  assert.deepEqual(cell, { key: 'top', title: 'Верх', selected: true });
});

test('duplicate keys throw', () => {
  assert.throws(() => tabCells([{ key: 'top', title: 'Верх' }, { key: 'top', title: 'Низ' }], 'top'), /top/);
  assert.throws(() => tabCells([...BUILDER, { key: 'all', title: 'Ещё' }], 'zzz'));
});
