import { test } from 'node:test';
import assert from 'node:assert/strict';
import { addItem, archiveItem, editCard, getItem, listArchive, restoreItem } from '../src/api/items.ts';
import { ApiError } from '../src/api/http.ts';

const item = {
  id: 'white shirt', name: 'Белая рубашка', type: 'TOP', colour: 'WHITE', pattern: 'PLAIN', fabric: 'COTTON',
  seasons: ['SUMMER'], formality: 'CASUAL', status: 'CLEAN', next: ['IN_WASH'], cut: 'UNKNOWN', wearable: true,
};

const card = {
  name: 'Белая рубашка', type: 'TOP', colour: 'WHITE', pattern: 'PLAIN', fabric: 'COTTON',
  seasons: ['SUMMER'], formality: 'CASUAL',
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

const ID = 'a b/c';
const ENC = 'a%20b%2Fc';

const cases = [
  { name: 'getItem', call: (fn) => getItem('http://srv', ID, fn), method: 'GET', url: `http://srv/items/${ENC}`, body: undefined, answer: item },
  { name: 'addItem', call: (fn) => addItem('http://srv', { name: 'Белая рубашка', colour: null }, fn), method: 'POST', url: 'http://srv/items', body: { name: 'Белая рубашка', colour: null }, answer: item },
  { name: 'editCard', call: (fn) => editCard('http://srv', ID, card, fn), method: 'PUT', url: `http://srv/items/${ENC}/card`, body: card, answer: item },
  { name: 'archiveItem', call: (fn) => archiveItem('http://srv', ID, fn), method: 'POST', url: `http://srv/items/${ENC}/archive`, body: undefined, answer: item },
  { name: 'listArchive', call: (fn) => listArchive('http://srv', fn), method: 'GET', url: 'http://srv/archive', body: undefined, answer: [item] },
  { name: 'restoreItem', call: (fn) => restoreItem('http://srv', ID, fn), method: 'POST', url: `http://srv/archive/${ENC}/restore`, body: undefined, answer: item },
];

for (const c of cases) {
  test(`${c.name} calls ${c.method} ${new URL(c.url).pathname} with its body and reads the answer`, async () => {
    const { fn, calls } = fakeFetch(c.name === 'addItem' ? 201 : 200, c.answer);
    const result = await c.call(fn);
    assert.equal(calls.length, 1);
    assert.equal(calls[0].url, c.url);
    assert.equal(calls[0].init.method, c.method);
    if (c.body === undefined) {
      assert.equal(calls[0].init.body, undefined);
    } else {
      assert.deepEqual(JSON.parse(calls[0].init.body), c.body);
      assert.equal(calls[0].init.headers['content-type'], 'application/json');
    }
    if (Array.isArray(c.answer)) {
      assert.deepEqual(result.map((i) => i.id), ['white shirt']);
    } else {
      assert.equal(result.id, 'white shirt');
      assert.equal(result.status, 'CLEAN');
    }
  });
}

test('an id with a space and a slash is encoded so it decodes back to the same id in one path segment', async () => {
  for (const c of cases.filter((c) => c.url.includes(ENC))) {
    const { fn, calls } = fakeFetch(200, c.answer);
    await c.call(fn);
    const segments = new URL(calls[0].url).pathname.split('/');
    assert.ok(segments.map(decodeURIComponent).includes(ID), `${c.name}: ${calls[0].url}`);
  }
});

test('a 404 UNKNOWN_ITEM arrives as ApiError with its code, for every call by id', async () => {
  for (const c of cases.filter((c) => c.url.includes(ENC))) {
    const { fn } = fakeFetch(404, { code: 'UNKNOWN_ITEM', message: 'No item a b/c' });
    await assert.rejects(c.call(fn), (e) => e instanceof ApiError && e.status === 404 && e.code === 'UNKNOWN_ITEM', c.name);
  }
});

test('a 400 INCOMPLETE_CARD keeps the fields the server named, for adding and for editing', async () => {
  for (const c of cases.filter((c) => c.name === 'addItem' || c.name === 'editCard')) {
    const { fn, calls } = fakeFetch(400, { code: 'INCOMPLETE_CARD', message: 'Incomplete', fields: ['colour', 'seasons'] });
    await assert.rejects(
      c.call(fn),
      (e) => e instanceof ApiError && e.status === 400 && e.code === 'INCOMPLETE_CARD' && e.fields.join() === 'colour,seasons',
      c.name,
    );
    assert.equal(calls.length, 1, `${c.name}: sent once, no retry`);
  }
});

test('adding an empty card is sent as it is: the client does not pre-check completeness', async () => {
  const { fn, calls } = fakeFetch(400, { code: 'INCOMPLETE_CARD', message: 'Incomplete', fields: ['name'] });
  await assert.rejects(addItem('http://srv', {}, fn), ApiError);
  assert.deepEqual(JSON.parse(calls[0].init.body), {});
});

test('a malformed item in the answer throws, for every call', async () => {
  const bad = { ...item, status: 'LOST' };
  for (const c of cases) {
    const { fn } = fakeFetch(200, Array.isArray(c.answer) ? [bad] : bad);
    await assert.rejects(c.call(fn), (e) => !(e instanceof ApiError) && /status/.test(e.message), c.name);
  }
  const { fn } = fakeFetch(200, { not: 'a list' });
  await assert.rejects(listArchive('http://srv', fn), /expected an array/);
});
