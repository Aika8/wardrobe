import { test } from 'node:test';
import assert from 'node:assert/strict';
import { ApiError } from '../src/api/http.ts';
import { createCollection, getCollection, listCollections } from '../src/api/collections.ts';
import { collectionCard, parseCollection, parseCollectionSummaries } from '../src/collections.ts';

const item = (id) => ({
  id, name: `Item ${id}`, type: 'TOP', colour: 'WHITE', pattern: 'PLAIN', fabric: 'COTTON',
  seasons: ['SUMMER'], formality: 'CASUAL', status: 'CLEAN', next: ['IN_WASH'],
});
const items = (n) => Array.from({ length: n }, (_, i) => item(`i${i + 1}`));
const summary = (count, id = 'office', name = 'Офис') => ({ id, name, count, preview: items(Math.min(count, 4)) });

/** A fake `fetch` that records method, URL, headers and body, and answers with `respond()`. */
function fakeFetch(respond) {
  const calls = [];
  const fn = async (url, init = {}) => {
    calls.push({ url, method: init.method, headers: init.headers, body: init.body });
    return respond();
  };
  return { fn, calls };
}

const json = (status, body) => () =>
  new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });

const card = (count) => collectionCard(parseCollectionSummaries([summary(count)])[0]);

// --- the card ---

test('an empty collection: no thumbs, no «+N», «0 вещей»', () => {
  assert.deepEqual(card(0), { id: 'office', name: 'Офис', countText: '0 вещей', thumbs: [], more: null });
});

test('1 and 4 items: every preview item is a thumb, no «+N»', () => {
  const one = card(1);
  assert.deepEqual(one.thumbs.map((i) => i.id), ['i1']);
  assert.equal(one.more, null);
  assert.equal(one.countText, '1 вещь');
  const four = card(4);
  assert.deepEqual(four.thumbs.map((i) => i.id), ['i1', 'i2', 'i3', 'i4']);
  assert.equal(four.more, null);
  assert.equal(four.countText, '4 вещи');
});

test('5 and 23 items: the first 3 are thumbs and the fourth cell says +(count − 3)', () => {
  const five = card(5);
  assert.deepEqual(five.thumbs.map((i) => i.id), ['i1', 'i2', 'i3']);
  assert.equal(five.more, '+2');
  assert.equal(five.countText, '5 вещей');
  const many = card(23);
  assert.deepEqual(many.thumbs.map((i) => i.id), ['i1', 'i2', 'i3']);
  assert.equal(many.more, '+20');
  assert.equal(many.countText, '23 вещи');
});

test('«+N» matches the mockup «Шкаф»: 17 → +14, 23 → +20, 8 → +5', () => {
  assert.equal(card(17).more, '+14');
  assert.equal(card(17).countText, '17 вещей');
  assert.equal(card(23).more, '+20');
  assert.equal(card(8).more, '+5');
});

test('the count is the server\'s, never the length of preview', () => {
  const c = parseCollectionSummaries([{ id: 'a', name: 'A', count: 17, preview: items(4) }])[0];
  assert.equal(collectionCard(c).countText, '17 вещей');
  assert.equal(collectionCard(c).more, '+14');
  // a server that sent fewer previews than count (say, 2 of 3): the count still says 3, no «+N»
  const short = parseCollectionSummaries([{ id: 'b', name: 'B', count: 3, preview: items(2) }])[0];
  assert.equal(collectionCard(short).countText, '3 вещи');
  assert.equal(collectionCard(short).thumbs.length, 2);
  assert.equal(collectionCard(short).more, null);
});

test('collectionCard leaves the summary untouched', () => {
  const c = parseCollectionSummaries([summary(4)])[0];
  collectionCard(c).thumbs.pop();
  assert.equal(c.preview.length, 4);
});

// --- parsing ---

test('a body the contract does not allow is refused', () => {
  assert.throws(() => parseCollectionSummaries({}), /array/);
  assert.throws(() => parseCollectionSummaries([null]), /object/);
  assert.throws(() => parseCollectionSummaries([{ ...summary(1), id: '' }]), /'id'/);
  assert.throws(() => parseCollectionSummaries([{ ...summary(1), name: 3 }]), /'name'/);
  assert.throws(() => parseCollectionSummaries([{ ...summary(1), count: -1 }]), /'count'/);
  assert.throws(() => parseCollectionSummaries([{ ...summary(1), count: 1.5 }]), /'count'/);
  assert.throws(() => parseCollectionSummaries([{ ...summary(1), count: '1' }]), /'count'/);
  assert.throws(() => parseCollectionSummaries([{ ...summary(1), preview: undefined }]), /'preview'/);
  assert.throws(() => parseCollectionSummaries([{ ...summary(9), preview: items(5) }]), /more than 4/);
  assert.throws(() => parseCollectionSummaries([{ ...summary(1), preview: items(2) }]), /more items than 'count'/);
  assert.throws(() => parseCollectionSummaries([{ ...summary(1), preview: [{ ...item('x'), status: 'LOST' }] }]), /LOST/);
  assert.throws(() => parseCollection([]), /object/);
  assert.throws(() => parseCollection({ id: 'a', name: 'A' }), /'items'/);
  assert.throws(() => parseCollection({ id: 'a', name: 'A', items: [{ ...item('x'), name: 3 }] }), /'name'/);
});

// --- the API ---

test('listCollections GETs /collections and reads every summary', async () => {
  const { fn, calls } = fakeFetch(json(200, [summary(17), summary(0, 'empty', 'Пусто')]));
  const list = await listCollections('http://srv/', fn);
  assert.equal(calls[0].method, 'GET');
  assert.equal(calls[0].url, 'http://srv/collections');
  assert.deepEqual(list.map((c) => [c.id, c.count, c.preview.length]), [['office', 17, 4], ['empty', 0, 0]]);
  assert.equal(list[0].preview[0].cut, 'UNKNOWN');
});

test('listCollections throws on a body the contract does not allow', async () => {
  const { fn } = fakeFetch(json(200, { collections: [] }));
  await assert.rejects(listCollections('http://srv', fn), /array/);
});

test('getCollection GETs /collections/{id} with the id escaped and reads the items', async () => {
  const body = { id: 'a b', name: 'Офис', items: items(2) };
  const { fn, calls } = fakeFetch(json(200, body));
  const c = await getCollection('http://srv', 'a b', fn);
  assert.equal(calls[0].method, 'GET');
  assert.equal(calls[0].url, 'http://srv/collections/a%20b');
  assert.deepEqual(c.items.map((i) => i.id), ['i1', 'i2']);
  assert.equal(c.name, 'Офис');
});

test('getCollection surfaces a 404 as ApiError UNKNOWN_COLLECTION', async () => {
  const { fn } = fakeFetch(json(404, { code: 'UNKNOWN_COLLECTION', message: 'No collection "x"' }));
  await assert.rejects(getCollection('http://srv', 'x', fn), (e) => {
    assert.ok(e instanceof ApiError);
    assert.equal(e.status, 404);
    assert.equal(e.code, 'UNKNOWN_COLLECTION');
    return true;
  });
});

test('getCollection throws on a body the contract does not allow', async () => {
  const { fn } = fakeFetch(json(200, { id: 'a', name: 'A', items: 'none' }));
  await assert.rejects(getCollection('http://srv', 'a', fn), /'items'/);
});

test('createCollection POSTs {name} as JSON and reads the new collection', async () => {
  const { fn, calls } = fakeFetch(json(201, { id: 'c1', name: 'Отпуск', items: [] }));
  const c = await createCollection('http://srv', 'Отпуск', fn);
  assert.equal(calls[0].method, 'POST');
  assert.equal(calls[0].url, 'http://srv/collections');
  assert.equal(calls[0].headers['content-type'], 'application/json');
  assert.deepEqual(JSON.parse(calls[0].body), { name: 'Отпуск' });
  assert.deepEqual(c, { id: 'c1', name: 'Отпуск', items: [] });
});

test('createCollection surfaces a 409 as ApiError DUPLICATE_NAME', async () => {
  const { fn } = fakeFetch(json(409, { code: 'DUPLICATE_NAME', message: 'A collection is already called "Офис"' }));
  await assert.rejects(createCollection('http://srv', 'офис', fn), (e) => {
    assert.ok(e instanceof ApiError);
    assert.equal(e.status, 409);
    assert.equal(e.code, 'DUPLICATE_NAME');
    assert.equal(e.message, 'A collection is already called "Офис"');
    return true;
  });
});

test('createCollection throws on a body the contract does not allow', async () => {
  const { fn } = fakeFetch(json(201, { id: 'c1', items: [] }));
  await assert.rejects(createCollection('http://srv', 'X', fn), /'name'/);
});
