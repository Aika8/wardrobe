// WR-158: `getSimilar` calls `GET /items/{id}/similar` through `request`, and `similarText` only words the server's
// number (plural of WR-103); `known: false` and 0 give no sentence.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { ApiError } from '../src/api/http.ts';
import { getSimilar, parseOwnedLike, similarText } from '../src/api/similar.ts';

const item = {
  id: 'white shirt', name: 'Белая рубашка', type: 'TOP', colour: 'WHITE', pattern: 'PLAIN', fabric: 'COTTON',
  seasons: ['SUMMER'], formality: 'CASUAL', status: 'CLEAN', next: ['IN_WASH'], cut: 'UNKNOWN', wearable: true,
};

function fakeFetch(status, body) {
  const calls = [];
  const fn = async (url, init) => {
    calls.push({ url, init });
    return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });
  };
  return { fn, calls };
}

test('getSimilar sends GET /items/{id}/similar with the id encoded and reads the items', async () => {
  const { fn, calls } = fakeFetch(200, { known: true, count: 1, items: [item] });
  const answer = await getSimilar('http://srv', 'a b/c', fn);
  assert.equal(calls.length, 1);
  assert.equal(calls[0].url, 'http://srv/items/a%20b%2Fc/similar');
  assert.equal(calls[0].init.method, 'GET');
  assert.equal(calls[0].init.body, undefined);
  assert.equal(answer.known, true);
  assert.equal(answer.count, 1);
  assert.equal(answer.items[0].id, 'white shirt');
});

test('getSimilar passes a 404 on as ApiError', async () => {
  const { fn } = fakeFetch(404, { code: 'UNKNOWN_ITEM', message: 'No item x' });
  await assert.rejects(getSimilar('http://srv', 'x', fn), (e) => e instanceof ApiError && e.code === 'UNKNOWN_ITEM');
});

test('parseOwnedLike refuses a shape the contract does not allow', () => {
  assert.throws(() => parseOwnedLike(null));
  assert.throws(() => parseOwnedLike({ known: 'yes', count: 0, items: [] }));
  assert.throws(() => parseOwnedLike({ known: true, count: -1, items: [] }));
  assert.throws(() => parseOwnedLike({ known: true, count: 1.5, items: [] }));
  assert.throws(() => parseOwnedLike({ known: true, count: 0, items: [], extra: 1 }));
});

test('similarText words the count with the Russian plural', () => {
  assert.equal(similarText({ known: true, count: 1 }), 'У тебя уже есть 1 похожая вещь');
  assert.equal(similarText({ known: true, count: 2 }), 'У тебя уже есть 2 похожие вещи');
  assert.equal(similarText({ known: true, count: 5 }), 'У тебя уже есть 5 похожих вещей');
  assert.equal(similarText({ known: true, count: 11 }), 'У тебя уже есть 11 похожих вещей');
  assert.equal(similarText({ known: true, count: 21 }), 'У тебя уже есть 21 похожая вещь');
});

test('similarText says nothing for 0 or when the server cannot vouch', () => {
  assert.equal(similarText({ known: true, count: 0 }), null);
  assert.equal(similarText({ known: false, count: 0 }), null);
});
