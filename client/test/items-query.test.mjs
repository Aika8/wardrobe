import { test } from 'node:test';
import assert from 'node:assert/strict';
import { listItems } from '../src/api/items.ts';

const item = {
  id: 'top 1', name: 'Тёмно синий свитер', type: 'TOP', colour: 'NAVY', pattern: 'PLAIN', fabric: 'COTTON',
  seasons: ['WINTER'], formality: 'CASUAL', status: 'CLEAN',
};

/** A fake `fetch` that records its calls and answers with one prepared response. */
function fakeFetch(status, body) {
  const calls = [];
  const fn = async (url, init) => {
    calls.push({ url, init });
    const text = typeof body === 'string' ? body : JSON.stringify(body);
    return new Response(text, { status, headers: { 'Content-Type': 'application/json' } });
  };
  return { fn, calls };
}

test('listItems without a filter calls GET /items with no query', async () => {
  for (const call of [(fn) => listItems('http://srv', fn), (fn) => listItems('http://srv', fn, {})]) {
    const { fn, calls } = fakeFetch(200, []);
    await call(fn);
    assert.equal(calls.length, 1);
    assert.equal(calls[0].url, 'http://srv/items');
    assert.equal(calls[0].init.method, 'GET');
  }
});

test('listItems repeats each value as its own parameter and encodes q so it decodes back to the same text', async () => {
  const { fn, calls } = fakeFetch(200, [item]);
  const items = await listItems('http://srv', fn, { types: ['TOP', 'DRESS'], seasons: ['WINTER'], q: 'тёмно синие' });
  const url = new URL(calls[0].url);
  assert.equal(url.pathname, '/items');
  assert.deepEqual(url.searchParams.getAll('type'), ['TOP', 'DRESS']);
  assert.deepEqual(url.searchParams.getAll('season'), ['WINTER']);
  assert.deepEqual(url.searchParams.getAll('q'), ['тёмно синие']);
  assert.deepEqual(url.searchParams.getAll('status'), []);
  assert.deepEqual(url.searchParams.getAll('colour'), []);
  assert.ok(!calls[0].url.includes(','), 'values are never joined with commas');
  assert.ok(!/[ ёт]/.test(url.search), 'q is URL-encoded on the wire');
  assert.equal(items[0].name, 'Тёмно синий свитер');
});

test('listItems sends parameters in the order status, type, colour, season, q', async () => {
  const { fn, calls } = fakeFetch(200, []);
  await listItems('http://srv', fn, { q: 'a', seasons: ['SUMMER'], colours: ['RED', 'BLUE'], types: ['TOP'], status: 'CLEAN' });
  const keys = [...new URL(calls[0].url).searchParams.keys()];
  assert.deepEqual(keys, ['status', 'type', 'colour', 'colour', 'season', 'q']);
});

test('listItems sends status once when given', async () => {
  const { fn, calls } = fakeFetch(200, []);
  await listItems('http://srv', fn, { status: 'IN_WASH' });
  assert.deepEqual(new URL(calls[0].url).searchParams.getAll('status'), ['IN_WASH']);
  assert.equal(calls[0].url, 'http://srv/items?status=IN_WASH');
});

test('empty arrays and a blank q add no parameter', async () => {
  const { fn, calls } = fakeFetch(200, []);
  await listItems('http://srv', fn, { types: [], colours: [], seasons: [], q: '   ' });
  assert.equal(calls[0].url, 'http://srv/items');
});

test('q is sent as given: trimming and word splitting are the server\'s', async () => {
  const { fn, calls } = fakeFetch(200, []);
  await listItems('http://srv', fn, { q: '  синие  брюки ' });
  assert.deepEqual(new URL(calls[0].url).searchParams.getAll('q'), ['  синие  брюки ']);
});

test('the client does not check enum words: an unknown one is sent and the server 400 surfaces', async () => {
  const { fn, calls } = fakeFetch(400, { code: 'BAD_QUERY', message: 'Unknown type LOST.' });
  await assert.rejects(listItems('http://srv', fn, { types: ['LOST'] }), (e) => e.message === 'Unknown type LOST.');
  assert.deepEqual(new URL(calls[0].url).searchParams.getAll('type'), ['LOST']);
});

test('the answer is read by parseItems as before: a broken shape is refused', async () => {
  const { fn } = fakeFetch(200, [{ id: 'a' }]);
  await assert.rejects(listItems('http://srv', fn, { status: 'CLEAN' }), /'name'/);
});
