// WR-138: what CollectionCard is given comes from WR-124's `collectionCard`, never a second count or «+N».
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { collectionCard, parseCollectionSummary } from '../src/collections.ts';

const item = (id, type = 'TOP', colour = 'WHITE') => ({
  id, name: id, type, colour, pattern: 'PLAIN', fabric: 'COTTON',
  seasons: ['SUMMER'], formality: 'CASUAL', status: 'CLEAN', next: ['IN_WASH'],
});
const collection = (id, name, count, preview) => collectionCard(parseCollectionSummary({ id, name, count, preview }));

// The three collections of the mockup «Шкаф» (invented items).
const MOCKUP = [
  collection('office', 'Офис', 17, [item('shirt'), item('trousers', 'BOTTOM', 'NAVY'), item('coat', 'OUTERWEAR', 'BEIGE'), item('boots', 'SHOES', 'BROWN')]),
  collection('weekend', 'Выходные', 23, [item('knit', 'TOP', 'GREEN'), item('jeans', 'BOTTOM', 'BLUE'), item('sneakers', 'SHOES'), item('tee', 'TOP', 'GREY')]),
  collection('summer', 'Лето', 8, [item('dress', 'DRESS', 'PURPLE'), item('bag', 'ACCESSORY', 'YELLOW'), item('skirt', 'BOTTOM', 'RED'), item('sandals', 'SHOES', 'BEIGE')]),
];

test('the mockup collections: 3 thumbs each and «+14», «+20», «+5»', () => {
  assert.deepEqual(MOCKUP.map((c) => c.thumbs.length), [3, 3, 3]);
  assert.deepEqual(MOCKUP.map((c) => c.more), ['+14', '+20', '+5']);
  assert.deepEqual(MOCKUP.map((c) => c.countText), ['17 вещей', '23 вещи', '8 вещей']);
  assert.deepEqual(MOCKUP[0].thumbs.map((i) => i.id), ['shirt', 'trousers', 'coat']);
});

test('a collection of 2: 2 thumbs, no «+N» (the other cells stay empty)', () => {
  const two = collection('pair', 'Пара', 2, [item('a'), item('b')]);
  assert.deepEqual(two.thumbs.map((i) => i.id), ['a', 'b']);
  assert.equal(two.more, null);
  assert.equal(two.countText, '2 вещи');
});

// The collage's cell plan lives in CollectionCard.tsx (`collageCells`, between the collage-cells markers). Node
// cannot import .tsx, so the function's own source is cut out, transpiled and run: the test exercises the code the
// component renders from, not a copy.
import { readFileSync } from 'node:fs';
import ts from 'typescript';

const loadCollageCells = async () => {
  const source = readFileSync(new URL('../src/ui/CollectionCard.tsx', import.meta.url), 'utf8');
  const m = source.match(/\/\/ collage-cells:start[^\n]*\n([\s\S]*?)\/\/ collage-cells:end/);
  assert.ok(m, 'CollectionCard.tsx has the collage-cells block');
  const js = ts.transpileModule(m[1].replace(/\bItem\b/g, 'unknown'), {
    compilerOptions: { target: ts.ScriptTarget.ES2022, module: ts.ModuleKind.ESNext },
  }).outputText;
  const mod = await import(`data:text/javascript;base64,${Buffer.from(js).toString('base64')}`);
  return mod.collageCells;
};
const ids = (cells) => cells.map((c) => (c === null ? null : 'item' in c ? c.item.id : c.more));

test('the collage: 3 thumbs and «+14» → items in cells 1–3, «+14» in cell 4', async () => {
  const collageCells = await loadCollageCells();
  assert.deepEqual(ids(collageCells(MOCKUP[0])), ['shirt', 'trousers', 'coat', '+14']);
  assert.deepEqual(MOCKUP.map((c) => collageCells(c)[3]), [{ more: '+14' }, { more: '+20' }, { more: '+5' }]);
});

test('the collage: 4 thumbs and no «+N» → 4 items', async () => {
  const collageCells = await loadCollageCells();
  const four = collection('four', 'Четыре', 4, [item('a'), item('b'), item('c'), item('d')]);
  assert.deepEqual(ids(collageCells(four)), ['a', 'b', 'c', 'd']);
});

test('the collage: 2 thumbs → 2 items and 2 empty cells; 0 thumbs → 4 empty cells', async () => {
  const collageCells = await loadCollageCells();
  assert.deepEqual(ids(collageCells(collection('pair', 'Пара', 2, [item('a'), item('b')]))), ['a', 'b', null, null]);
  assert.deepEqual(collageCells(collection('none', 'Пусто', 0, [])), [null, null, null, null]);
});
