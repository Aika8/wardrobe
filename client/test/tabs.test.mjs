import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { TABS, itemsInTab, tabCounts, tabOf } from '../src/tabs.ts';
import { FIXTURE_ITEMS } from '../src/fixtures/items.ts';

/** The `type` enum of the contract's `Item` schema, read as text (from `    Item:` to the next 4-space line). */
function contractItemTypes() {
  const lines = readFileSync(new URL('../../api/openapi.yaml', import.meta.url), 'utf8').split('\n');
  const start = lines.indexOf('    Item:');
  assert.notEqual(start, -1, 'Item schema not found in api/openapi.yaml');
  const rest = lines.slice(start + 1);
  const end = rest.findIndex((l) => /^ {4}\S/.test(l));
  const block = rest.slice(0, end === -1 ? undefined : end);
  const line = block.find((l) => /^\s+type:\s*\{.*enum:/.test(l));
  assert.ok(line, 'type enum not found in the Item schema');
  return line.match(/enum:\s*\[([^\]]*)\]/)[1].split(',').map((s) => s.trim()).filter(Boolean);
}

test('TABS are the mockup tabs, in order', () => {
  assert.deepEqual(TABS.map((t) => [t.key, t.title]), [
    ['ALL', 'Все'], ['TOP', 'Верх'], ['BOTTOM', 'Низ'], ['OUTER', 'Верхняя'], ['SHOES', 'Обувь'],
    ['ACCESSORIES', 'Аксессуары'],
  ]);
});

test('every ItemType of the contract has exactly one tab besides ALL', () => {
  const types = contractItemTypes();
  assert.deepEqual(types, ['TOP', 'BOTTOM', 'DRESS', 'OUTERWEAR', 'SHOES', 'ACCESSORY']);
  const keys = TABS.map((t) => t.key).filter((k) => k !== 'ALL');
  for (const type of types) {
    const tab = tabOf(type);
    assert.ok(keys.includes(tab), `${type} has no tab`);
    const item = { ...FIXTURE_ITEMS[0], id: 'x', type };
    assert.deepEqual(keys.filter((k) => itemsInTab([item], k).length === 1), [tab], `${type} is in more than one tab`);
  }
});

test('the type → tab map', () => {
  assert.equal(tabOf('TOP'), 'TOP');
  assert.equal(tabOf('BOTTOM'), 'BOTTOM');
  assert.equal(tabOf('OUTERWEAR'), 'OUTER');
  assert.equal(tabOf('SHOES'), 'SHOES');
  assert.equal(tabOf('ACCESSORY'), 'ACCESSORIES');
});

test('DRESS lands in TOP', () => {
  assert.equal(tabOf('DRESS'), 'TOP');
  const dresses = FIXTURE_ITEMS.filter((i) => i.type === 'DRESS');
  assert.ok(dresses.length > 0);
  const top = itemsInTab(FIXTURE_ITEMS, 'TOP');
  for (const d of dresses) assert.ok(top.includes(d));
});

test('an unknown type is only under ALL', () => {
  assert.equal(tabOf('CAPE'), null);
  assert.equal(tabOf('toString'), null);
  const odd = { ...FIXTURE_ITEMS[0], id: 'odd', type: 'CAPE' };
  const items = [...FIXTURE_ITEMS, odd];
  assert.ok(itemsInTab(items, 'ALL').includes(odd));
  for (const t of TABS.filter((t) => t.key !== 'ALL')) assert.ok(!itemsInTab(items, t.key).includes(odd));
  const counts = tabCounts(items);
  assert.equal(counts.ALL, items.length);
  const sum = TABS.filter((t) => t.key !== 'ALL').reduce((s, t) => s + counts[t.key], 0);
  assert.equal(sum, items.length - 1);
});

test('tabCounts of an empty list has every tab at zero', () => {
  assert.deepEqual(tabCounts([]), { ALL: 0, TOP: 0, BOTTOM: 0, OUTER: 0, SHOES: 0, ACCESSORIES: 0 });
});

test('tabCounts of the fixtures: each tab counts its items, the sum is the total', () => {
  const counts = tabCounts(FIXTURE_ITEMS);
  assert.deepEqual(Object.keys(counts).sort(), TABS.map((t) => t.key).sort());
  for (const t of TABS) assert.equal(counts[t.key], itemsInTab(FIXTURE_ITEMS, t.key).length);
  const sum = TABS.filter((t) => t.key !== 'ALL').reduce((s, t) => s + counts[t.key], 0);
  assert.equal(sum, FIXTURE_ITEMS.length);
});

test('itemsInTab keeps the input order and does not change the input', () => {
  const reversed = [...FIXTURE_ITEMS].reverse();
  const before = reversed.map((i) => i.id);
  const all = itemsInTab(reversed, 'ALL');
  assert.deepEqual(all.map((i) => i.id), before);
  assert.notEqual(all, reversed);
  for (const t of TABS.filter((t) => t.key !== 'ALL')) {
    assert.deepEqual(itemsInTab(reversed, t.key).map((i) => i.id),
      before.filter((id) => tabOf(reversed.find((i) => i.id === id).type) === t.key));
  }
  assert.deepEqual(reversed.map((i) => i.id), before);
});
