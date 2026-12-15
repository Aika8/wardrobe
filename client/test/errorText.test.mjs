// AUTO-20261201-7: a refused or failed call reads in Russian on the item screen. `messageOf` (screens/loadItems.ts)
// words an `ApiError` with the existing titles of `errors.ts`; `changeStatus` and `loadItems` throw that `ApiError`.
//
// loadItems.ts imports config.ts (react-native), so its source is transpiled to CommonJS and run with the real
// client modules and a stub config, the way screens-move.test.mjs loads a screen.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import ts from 'typescript';
import * as api from '../src/api.ts';
import * as http from '../src/api/http.ts';
import * as errors from '../src/errors.ts';
import * as items from '../src/items.ts';

const { ApiError } = http;
const { changeStatus } = api;

function loadItemsModule() {
  const source = readFileSync(new URL('../src/screens/loadItems.ts', import.meta.url), 'utf8');
  const { outputText } = ts.transpileModule(source, {
    compilerOptions: { module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2022, esModuleInterop: true },
  });
  const modules = {
    '../api.ts': api,
    '../api/http.ts': http,
    '../config.ts': { API_URL: 'http://srv' },
    '../errors.ts': errors,
    '../items.ts': items,
  };
  const require = (name) => {
    if (!(name in modules)) throw new Error(`unexpected import ${name}`);
    return modules[name];
  };
  const module = { exports: {} };
  new Function('require', 'module', 'exports', outputText)(require, module, module.exports);
  return module.exports;
}

const { loadItems, messageOf } = loadItemsModule();

const json = (status, body) =>
  new Response(typeof body === 'string' ? body : JSON.stringify(body), {
    status,
    headers: { 'Content-Type': 'application/json' },
  });

/** Runs `fn` with `globalThis.fetch` replaced by `fake`. */
async function withFetch(fake, fn) {
  const real = globalThis.fetch;
  globalThis.fetch = fake;
  try {
    return await fn();
  } finally {
    globalThis.fetch = real;
  }
}

const refusal = { code: 'ILLEGAL_STATUS_CHANGE', message: 'item white-shirt cannot go from IN_WASH to ON_TRIP' };

test('a refused status change reads as a Russian sentence, without enum names or the item id', async () => {
  const e = await changeStatus('http://srv', 'white-shirt', 'ON_TRIP', async () => json(409, refusal)).catch((x) => x);
  assert.ok(e instanceof ApiError);
  assert.equal(e.code, 'ILLEGAL_STATUS_CHANGE');
  assert.equal(e.message, refusal.message, 'the error keeps the server message (api.test.mjs)');
  const text = messageOf(e);
  assert.equal(text, 'Так статус поменять нельзя');
  assert.match(text, /[а-яё]/i);
  assert.doesNotMatch(text, /IN_WASH|ON_TRIP|white-shirt/);
});

test('an unknown item reads as another Russian sentence', async () => {
  const body = { code: 'UNKNOWN_ITEM', message: 'no item gone-shirt' };
  const e = await changeStatus('http://srv', 'gone-shirt', 'CLEAN', async () => json(404, body)).catch((x) => x);
  assert.equal(messageOf(e), 'Такой вещи нет');
  assert.notEqual(messageOf(e), messageOf(new ApiError(409, refusal.code, refusal.message)));
});

test('no network (fetch rejects with a TypeError) reads «Нет связи с сервером»', async () => {
  const offline = async () => {
    throw new TypeError('Failed to fetch');
  };
  const moved = await changeStatus('http://srv', 'a', 'CLEAN', offline).catch((x) => x);
  assert.equal(messageOf(moved), 'Нет связи с сервером');
  const loaded = await withFetch(offline, () => loadItems().catch((x) => x));
  assert.ok(loaded instanceof ApiError);
  assert.equal(messageOf(loaded), 'Нет связи с сервером');
});

test('a code the table lacks shows the server message as is', () => {
  const e = new ApiError(409, 'SOMETHING_NEW', 'The server says something new.');
  assert.equal(messageOf(e), 'The server says something new.');
});

test('a plain Error and a non-Error keep their text', () => {
  assert.equal(messageOf(new Error('HTTP 502')), 'HTTP 502');
  assert.equal(messageOf('boom'), 'boom');
});

test('loadItems without an Error body still says HTTP <n>, as before', async () => {
  const e = await withFetch(async () => json(502, 'Bad gateway'), () => loadItems().catch((x) => x));
  assert.ok(e instanceof ApiError);
  assert.equal(e.code, 'HTTP_502');
  assert.equal(messageOf(e), 'HTTP 502');
});

test('loadItems asks GET /items and returns the items sorted for the list', async () => {
  const calls = [];
  const item = (id, name) => ({
    id, name, type: 'TOP', colour: 'WHITE', pattern: 'PLAIN', fabric: 'COTTON',
    seasons: ['SUMMER'], formality: 'CASUAL', status: 'CLEAN',
  });
  const body = [item('b', 'B'), item('a', 'A')];
  const got = await withFetch(
    async (url, init) => {
      calls.push({ url, method: init?.method });
      return json(200, body);
    },
    () => loadItems(),
  );
  assert.deepEqual(calls, [{ url: 'http://srv/items', method: 'GET' }]);
  assert.deepEqual(got, items.sortForList(items.parseItems(body)));
});
