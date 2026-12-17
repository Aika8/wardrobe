import { test } from 'node:test';
import assert from 'node:assert/strict';
import { ApiError, request } from '../src/api/http.ts';

test('a 2xx answer whose body fails mid-read becomes ApiError status 0, code NETWORK', async () => {
  const fn = async () =>
    new Response(new ReadableStream({ start(c) { c.error(new Error('drop')); } }), { status: 200 });
  await assert.rejects(request('http://srv', 'GET', '/items', undefined, fn), (e) => {
    assert.ok(e instanceof ApiError);
    assert.equal(e.status, 0);
    assert.equal(e.code, 'NETWORK');
    assert.match(e.message, /drop/);
    return true;
  });
});

test('a 2xx body that was read but is not JSON stays BAD_JSON', async () => {
  const fn = async () => new Response('not json', { status: 200 });
  await assert.rejects(request('http://srv', 'GET', '/items', undefined, fn), (e) => e instanceof ApiError && e.code === 'BAD_JSON');
});
