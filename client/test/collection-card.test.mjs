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
