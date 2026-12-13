import { test } from 'node:test';
import assert from 'node:assert/strict';
import { ApiError } from '../src/api/http.ts';
import { createCollection } from '../src/api/collections.ts';
import { ERROR_TITLES } from '../src/errors.ts';
import { AFTER_CREATE, leaveAfterCreate, nameError, trimmedName, whileAlive } from '../src/newCollection.ts';
import { back, current, reset } from '../src/nav.ts';

/** A fake `fetch` that records each call and answers with `respond()`. */
function fakeFetch(respond) {
  const calls = [];
  const fn = async (url, init = {}) => {
    calls.push({ url, method: init.method, body: init.body });
    return respond();
  };
  return { fn, calls };
}

const json = (status, body) => () =>
  new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });

// --- trimming ---

test('outer spaces go, inner runs of spaces become one', () => {
  assert.equal(trimmedName('  Офис  '), 'Офис');
  assert.equal(trimmedName('Мой   летний    офис'), 'Мой летний офис');
  assert.equal(trimmedName('   На  море '), 'На море');
});

test('a name with nothing to tidy is unchanged, case and letters included', () => {
  assert.equal(trimmedName('Офис'), 'Офис');
  assert.equal(trimmedName('ДаЧа 2'), 'ДаЧа 2');
});

test('only spaces, or nothing, become the empty name (the server refuses it, not the client)', () => {
  assert.equal(trimmedName(''), '');
  assert.equal(trimmedName('     '), '');
});

test('other whitespace is not touched: the server judges it', () => {
  assert.equal(trimmedName(' Офис '), ' Офис ');
  assert.equal(trimmedName('a\tb'), 'a\tb');
});

// --- the error under the field ---

test('a taken name (409 DUPLICATE_NAME) goes under the field with its sentence and the server reason', () => {
  const e = new ApiError(409, 'DUPLICATE_NAME', 'collection name "Офис" is taken', ['name']);
  const text = nameError(e);
  assert.ok(text !== null);
  assert.ok(text.startsWith(ERROR_TITLES.DUPLICATE_NAME));
  assert.ok(text.includes('collection name "Офис" is taken'));
});

test('a refused name (400 BAD_REQUEST) goes under the field', () => {
  const text = nameError(new ApiError(400, 'BAD_REQUEST', 'a collection name has 1–40 characters', ['name']));
  assert.ok(text !== null);
  assert.ok(text.startsWith(ERROR_TITLES.BAD_REQUEST));
  assert.ok(text.includes('a collection name has 1–40 characters'));
});

test('a network error, a server error or a non-API error is not the field\'s', () => {
  assert.equal(nameError(new ApiError(0, 'NETWORK', 'The server could not be reached')), null);
  assert.equal(nameError(new ApiError(500, 'HTTP_500', 'The server answered HTTP 500')), null);
  assert.equal(nameError(new Error('boom')), null);
  assert.equal(nameError('boom'), null);
});

test('DUPLICATE_NAME has its own Russian title', () => {
  assert.equal(typeof ERROR_TITLES.DUPLICATE_NAME, 'string');
});

// --- the create call ---

test('creating sends POST /collections with {name}, the trimmed name', async () => {
  const { fn, calls } = fakeFetch(json(201, { id: 'my-office', name: 'Мой офис', items: [] }));
  const created = await createCollection('http://test', trimmedName('  Мой   офис '), fn);
  assert.equal(calls.length, 1);
  assert.equal(calls[0].method, 'POST');
  assert.equal(calls[0].url, 'http://test/collections');
  assert.deepEqual(JSON.parse(calls[0].body), { name: 'Мой офис' });
  assert.equal(created.name, 'Мой офис');
});

test('a 409 from the server lands under the field; an unreachable server does not', async () => {
  const taken = fakeFetch(json(409, { code: 'DUPLICATE_NAME', message: 'taken', fields: ['name'] }));
  const e409 = await createCollection('http://test', 'Офис', taken.fn).catch((e) => e);
  assert.ok(nameError(e409)?.startsWith(ERROR_TITLES.DUPLICATE_NAME));

  const down = async () => {
    throw new TypeError('fetch failed');
  };
  const eNet = await createCollection('http://test', 'Офис', down).catch((e) => e);
  assert.ok(eNet instanceof ApiError);
  assert.equal(nameError(eNet), null);
});

// --- a reply that lands after the screen is gone ---

test('whileAlive acts while the screen is alive, with the reply passed through', () => {
  const seen = [];
  const act = whileAlive(() => true, (v) => seen.push(v));
  act('reply');
  assert.deepEqual(seen, ['reply']);
});

test('whileAlive drops a reply that lands after the screen is gone (no stale back())', async () => {
  let alive = true;
  let backs = 0;
  let release;
  const slow = () => new Promise((resolve) => (release = resolve));
  const { fn } = fakeFetch(() => slow().then(json(201, { id: 'office', name: 'Офис', items: [] })));
  const pending = createCollection('http://test', 'Офис', fn).then(whileAlive(() => alive, () => backs++));
  alive = false; // «‹ Назад» tapped before the reply
  await new Promise((r) => setTimeout(r, 0));
  release();
  await pending;
  assert.equal(backs, 0);
});

test('whileAlive checks alive at the moment of the call, not when it was made', () => {
  let alive = false;
  let calls = 0;
  const act = whileAlive(() => alive, () => calls++);
  act();
  alive = true;
  act();
  assert.equal(calls, 1);
});

// --- leaving after a successful create ---

/** A history held like App.tsx holds it, with the screen's `reset` and `back` acting on it. */
function navOn(start) {
  let h = start;
  return { reset: (r) => (h = reset(h, r)), back: () => (h = back(h)), history: () => h };
}

test('after a create the wardrobe is shown even when collection-new is the whole history (reload, link)', () => {
  const nav = navOn([{ name: 'collection-new' }]);
  leaveAfterCreate(nav);
  assert.deepEqual(nav.history(), [{ name: 'wardrobe' }]);
});

test('reached from the wardrobe, leaving after a create ends where back() would', () => {
  const start = [{ name: 'wardrobe' }, { name: 'collection-new' }];
  const viaBack = navOn(start);
  viaBack.back();
  const viaLeave = navOn(start);
  leaveAfterCreate(viaLeave);
  assert.deepEqual(viaLeave.history(), viaBack.history());
  assert.equal(current(viaLeave.history()).name, AFTER_CREATE.name);
});
