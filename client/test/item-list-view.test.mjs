import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { FIXTURE_ITEMS } from '../src/fixtures/items.ts';
import { sortForList } from '../src/items.ts';
import { countLine, filterOf, itemRows, LIST_TITLE } from '../src/screens/itemListView.ts';

const items = sortForList(FIXTURE_ITEMS);

test('the title is «Мой шкаф» and the count line counts every item, whatever the chip', () => {
  assert.equal(LIST_TITLE, 'Мой шкаф');
  assert.equal(countLine([]), '0 вещей · без ограничений');
  assert.equal(countLine(items.slice(0, 1)), '1 вещь · без ограничений');
  assert.match(countLine(items), new RegExp(`^${items.length} \\S+ · без ограничений$`));
});

test('the route param becomes a filter: a known status, else «Все»', () => {
  assert.equal(filterOf(undefined), 'ALL');
  assert.equal(filterOf('IN_WASH'), 'IN_WASH');
  assert.equal(filterOf('NONSENSE'), 'ALL');
});

test('rows under «Все» are every item in list order, with name, status and a spoken label', () => {
  const rows = itemRows(items, 'ALL');
  assert.deepEqual(rows.map((r) => r.id), items.map((i) => i.id));
  for (const [k, r] of rows.entries()) {
    assert.equal(r.item, items[k]);
    assert.equal(r.name, items[k].name);
    assert.equal(r.status, items[k].status);
  }
  const wash = rows.find((r) => r.status === 'IN_WASH');
  assert.ok(wash, 'the fixtures have an item in the wash');
  assert.equal(wash.label, `${wash.name}, в стирке`);
});

test('rows under a status chip are only the items with that status', () => {
  for (const s of ['CLEAN', 'IN_WASH', 'IN_REPAIR', 'ON_TRIP']) {
    const rows = itemRows(items, s);
    assert.deepEqual(rows.map((r) => r.id), items.filter((i) => i.status === s).map((i) => i.id));
  }
});

// The screen file itself: no hex colour and no bare pixel number in a style (everything from tokens.ts).
// `flex: 1` is a layout ratio, not a pixel size, so the `flex` key is allowed.
const SOURCE = readFileSync(new URL('../src/screens/ItemList.tsx', import.meta.url), 'utf8');

test('ItemList.tsx has no hex colour', () => {
  assert.deepEqual(SOURCE.match(/#[0-9a-fA-F]{3,8}/g) ?? [], []);
});

test('ItemList.tsx has no bare pixel number in a style', () => {
  const bare = [...SOURCE.matchAll(/(\w+)\s*:\s*\d+\s*[,}]/g)].filter((m) => m[1] !== 'flex').map((m) => m[0]);
  assert.deepEqual(bare, []);
});
