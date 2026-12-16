import { test } from 'node:test';
import assert from 'node:assert/strict';
import { dress } from '../src/avatar/api.ts';
import { ApiError } from '../src/api/http.ts';

const FIGURE = {
  landmarks: { head: 0, neck: 230, shoulders: 300, chest: 420, waist: 560, hips: 700, crotch: 830, knee: 1150, ankle: 1600, floor: 1680 },
  halfWidths: { shoulders: 190, chest: 140, waist: 112, hips: 153 },
};
const req = { measurements: {}, items: [{ id: 'a' }, { id: 'b' }] };
const answering = (status, body) => async () => new Response(JSON.stringify(body), { status });

async function refusal(fetchFn) {
  try {
    await dress('http://x', req, fetchFn);
  } catch (e) {
    return e;
  }
  assert.fail('dress did not reject');
}

test('a 409 refusal is an ApiError with the server’s status, code and message', async () => {
  const e = await refusal(answering(409, { code: 'IMPOSSIBLE_OUTFIT', message: 'two tops' }));
  assert.ok(e instanceof ApiError);
  assert.equal(e.status, 409);
  assert.equal(e.code, 'IMPOSSIBLE_OUTFIT');
  assert.equal(e.message, 'two tops');
});

test('a 404 refusal keeps its own code', async () => {
  const e = await refusal(answering(404, { code: 'UNKNOWN_ITEM', message: 'no item b' }));
  assert.ok(e instanceof ApiError);
  assert.equal(e.status, 404);
  assert.equal(e.code, 'UNKNOWN_ITEM');
  assert.equal(e.message, 'no item b');
});

test('an unreachable server is an ApiError with code NETWORK', async () => {
  const e = await refusal(async () => {
    throw new TypeError('fetch failed');
  });
  assert.ok(e instanceof ApiError);
  assert.equal(e.status, 0);
  assert.equal(e.code, 'NETWORK');
});

test('a 2xx answer is still read and checked by parseDressed', async () => {
  const body = { figure: FIGURE, layers: [] };
  assert.deepEqual(await dress('http://x', req, answering(200, body)), body);
  await assert.rejects(dress('http://x', req, answering(200, { figure: FIGURE })), /layers/);
});
