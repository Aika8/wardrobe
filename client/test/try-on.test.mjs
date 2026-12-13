// WR-156: what the doll tries on — the doll's tabs, at most one item per tab, and no «сидит.» without a size.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { choose, itemsForTab, sizedFitRows, TRY_TABS, tryTabOf } from '../src/avatar/tryOn.ts';
import { fitRows, INVENTED_FIGURE } from '../src/avatar/outfit.ts';

const item = (id, type) => ({ id, name: `вещь ${id}`, type, colour: 'WHITE', status: 'CLEAN', wearable: true });

const ITEMS = [
  item('t1', 'TOP'),
  item('b1', 'BOTTOM'),
  item('t2', 'TOP'),
  item('d1', 'DRESS'),
  item('o1', 'OUTERWEAR'),
  item('s1', 'SHOES'),
  item('a1', 'ACCESSORY'),
  item('x1', 'CAPE'),
  item('b2', 'BOTTOM'),
];
const byId = (id) => ITEMS.find((i) => i.id === id);

test('the doll has the mockup tabs in order', () => {
  assert.deepEqual(TRY_TABS.map((t) => [t.key, t.title]), [
    ['TOP', 'Верх'],
    ['BOTTOM', 'Низ'],
    ['DRESS', 'Платья'],
    ['OUTERWEAR', 'Верхняя'],
  ]);
});

test('each tab holds its own items in the server order', () => {
  assert.deepEqual(itemsForTab(ITEMS, 'TOP').map((i) => i.id), ['t1', 't2']);
  assert.deepEqual(itemsForTab(ITEMS, 'BOTTOM').map((i) => i.id), ['b1', 'b2']);
  assert.deepEqual(itemsForTab(ITEMS, 'DRESS').map((i) => i.id), ['d1']);
  assert.deepEqual(itemsForTab(ITEMS, 'OUTERWEAR').map((i) => i.id), ['o1']);
});

test('shoes, accessories and an unknown type are in no tab', () => {
  for (const type of ['SHOES', 'ACCESSORY', 'CAPE', '']) assert.equal(tryTabOf(type), null);
  const tabbed = TRY_TABS.flatMap((t) => itemsForTab(ITEMS, t.key).map((i) => i.id));
  for (const id of ['s1', 'a1', 'x1']) assert.ok(!tabbed.includes(id), `${id} is in no tab`);
});

test('choosing an item adds it', () => {
  assert.deepEqual(choose([], byId('t1'), ITEMS), ['t1']);
});

test('choosing another item of the same tab replaces the chosen one', () => {
  assert.deepEqual(choose(['t1', 'b1'], byId('t2'), ITEMS), ['t2', 'b1']);
  assert.deepEqual(choose(['t1', 'b1'], byId('b2'), ITEMS), ['t1', 'b2']);
});

test('choosing the chosen item removes it', () => {
  assert.deepEqual(choose(['t1', 'b1'], byId('t1'), ITEMS), ['b1']);
  assert.deepEqual(choose(['b1'], byId('b1'), ITEMS), []);
});

test('two tabs chosen keep the tab order, whatever the tap order', () => {
  assert.deepEqual(choose(['o1'], byId('t1'), ITEMS), ['t1', 'o1']);
  assert.deepEqual(choose(['d1'], byId('b1'), ITEMS), ['b1', 'd1']);
});

test('a dress and a top may both be chosen: whether they go together is the server answer', () => {
  assert.deepEqual(choose(['t1'], byId('d1'), ITEMS), ['t1', 'd1']);
});

test('chosen ids in no tab stay after the tabbed ones; the input is not changed', () => {
  const chosen = ['s1', 't1'];
  assert.deepEqual(choose(chosen, byId('t2'), ITEMS), ['t2', 's1']);
  assert.deepEqual(chosen, ['s1', 't1']);
});

test('two items of one tab from the route become one after a tap on another tab', () => {
  assert.deepEqual(choose(['t1', 't2'], byId('b1'), ITEMS), ['t1', 'b1']);
});

const layer = (itemId, type, fit = []) => ({ itemId, type, fit });

test('a chosen item without a size reads «размер не указан» and is not ok, never «сидит.»', () => {
  const layers = [layer('t1', 'TOP'), layer('b1', 'BOTTOM')];
  const request = { measurements: INVENTED_FIGURE, items: [{ id: 't1' }, { id: 'b1' }] };
  const rows = sizedFitRows(fitRows(layers, ITEMS), layers.map((l) => l.itemId), request);
  for (const r of rows) {
    assert.equal(r.text, 'размер не указан');
    assert.equal(r.ok, false);
    assert.ok(!r.text.includes('сидит'));
  }
  assert.deepEqual(rows.map((r) => r.name), ['вещь t1', 'вещь b1']);
});

test('an item sent with a size keeps the server words; server notes are never replaced', () => {
  const layers = [layer('t1', 'TOP'), layer('b1', 'BOTTOM', [{ kind: 'TOO_TIGHT', part: 'WAIST' }])];
  const request = { measurements: INVENTED_FIGURE, items: [{ id: 't1', size: { chest: 900 } }, { id: 'b1' }] };
  const before = fitRows(layers, ITEMS);
  const rows = sizedFitRows(before, layers.map((l) => l.itemId), request);
  assert.deepEqual(rows, before);
});

test('an unsized item the doll does not draw still says it is not drawn', () => {
  const layers = [layer('s1', 'SHOES')];
  const request = { measurements: INVENTED_FIGURE, items: [{ id: 's1' }] };
  const [row] = sizedFitRows(fitRows(layers, ITEMS), ['s1'], request);
  assert.equal(row.ok, false);
  assert.match(row.text, /^размер не указан; /);
});
