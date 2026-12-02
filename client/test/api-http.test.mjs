import { test } from 'node:test';
import assert from 'node:assert/strict';
import { ApiError, request } from '../src/api/http.ts';
import { listItems } from '../src/api/items.ts';

const item = {
  id: 'jeans', name: 'Jeans', type: 'BOTTOM', colour: 'BLUE', pattern: 'PLAIN', fabric: 'DENIM',
  seasons: ['SPRING'], formality: 'CASUAL', status: 'CLEAN', next: ['IN_WASH'],
};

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

test('request appends the path to the base URL with exactly one slash', async () => {
  for (const base of ['http://srv', 'http://srv/']) {
    const { fn, calls } = fakeFetch(json(200, []));
    await request(base, 'GET', '/items', undefined, fn);
    assert.equal(calls[0].url, 'http://srv/items');
  }
});

test('request returns the parsed JSON of a 2xx answer and sends no body without one', async () => {
  const { fn, calls } = fakeFetch(json(200, { a: 1 }));
  assert.deepEqual(await request('http://srv', 'GET', '/x', undefined, fn), { a: 1 });
  assert.equal(calls[0].method, 'GET');
  assert.equal(calls[0].body, undefined);
  assert.equal(calls[0].headers, undefined);
});

test('request sends a given body as JSON with content-type application/json', async () => {
  const { fn, calls } = fakeFetch(json(201, { ok: true }));
  await request('http://srv', 'POST', '/items', { name: 'Jeans' }, fn);
  assert.equal(calls[0].method, 'POST');
  assert.equal(calls[0].headers['content-type'], 'application/json');
  assert.deepEqual(JSON.parse(calls[0].body), { name: 'Jeans' });
});

test('a 404 with the server Error body becomes ApiError with its code and message', async () => {
  const { fn } = fakeFetch(json(404, { code: 'UNKNOWN_ITEM', message: 'No item "x"' }));
  await assert.rejects(request('http://srv', 'GET', '/items/x', undefined, fn), (e) => {
    assert.ok(e instanceof ApiError);
    assert.ok(e instanceof Error);
    assert.equal(e.status, 404);
    assert.equal(e.code, 'UNKNOWN_ITEM');
    assert.equal(e.message, 'No item "x"');
    assert.deepEqual(e.fields, []);
    return true;
  });
});

test('fields are kept when the server sends them', async () => {
  const { fn } = fakeFetch(json(400, { code: 'BAD_REQUEST', message: 'bad', fields: ['name', 'colour'] }));
  await assert.rejects(request('http://srv', 'POST', '/items', {}, fn), (e) => {
    assert.deepEqual(e.fields, ['name', 'colour']);
    return true;
  });
});

test('a 500 with an HTML body becomes ApiError HTTP_500 naming the status', async () => {
  const { fn } = fakeFetch(() => new Response('<html>oops</html>', { status: 500, headers: { 'Content-Type': 'text/html' } }));
  await assert.rejects(request('http://srv', 'GET', '/items', undefined, fn), (e) => {
    assert.ok(e instanceof ApiError);
    assert.equal(e.status, 500);
    assert.equal(e.code, 'HTTP_500');
    assert.match(e.message, /500/);
    return true;
  });
});

test('a JSON error body without string code and message is treated as unknown', async () => {
  const { fn } = fakeFetch(json(409, { code: 7, message: 'x' }));
  await assert.rejects(request('http://srv', 'GET', '/items', undefined, fn), (e) => e.code === 'HTTP_409');
});

test('a rejected fetch becomes ApiError status 0, code NETWORK', async () => {
  const fn = async () => { throw new TypeError('fetch failed'); };
  await assert.rejects(request('http://srv', 'GET', '/items', undefined, fn), (e) => {
    assert.ok(e instanceof ApiError);
    assert.equal(e.status, 0);
    assert.equal(e.code, 'NETWORK');
    return true;
  });
});

test('204 and an empty 2xx body give undefined', async () => {
  const noContent = fakeFetch(() => new Response(null, { status: 204 }));
  assert.equal(await request('http://srv', 'DELETE', '/items/x', undefined, noContent.fn), undefined);
  const empty = fakeFetch(() => new Response('', { status: 200 }));
  assert.equal(await request('http://srv', 'POST', '/x', undefined, empty.fn), undefined);
});

test('listItems calls GET /items and returns the parsed items', async () => {
  const { fn, calls } = fakeFetch(json(200, [item]));
  const items = await listItems('http://srv', fn);
  assert.equal(calls[0].method, 'GET');
  assert.equal(calls[0].url, 'http://srv/items');
  assert.equal(items.length, 1);
  assert.equal(items[0].id, 'jeans');
});

test('listItems rejects a broken item through parseItems', async () => {
  const { fn } = fakeFetch(json(200, [{ ...item, status: 'LOST' }]));
  await assert.rejects(listItems('http://srv', fn), /items\[0\]: unknown status 'LOST'/);
});

test('listItems passes a server error through as ApiError', async () => {
  const { fn } = fakeFetch(json(500, { nope: true }));
  await assert.rejects(listItems('http://srv', fn), (e) => e instanceof ApiError && e.code === 'HTTP_500');
});
