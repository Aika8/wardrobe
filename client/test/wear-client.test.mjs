import { test } from 'node:test';
import assert from 'node:assert/strict';
import { ApiError } from '../src/api/http.ts';
import { costPerWear, forgotten, listWear, logWear, mostWorn, wearStats } from '../src/api/wear.ts';
import { perWearText, sinceText, tengeText, timesText } from '../src/wearText.ts';

const G = ' '; // group separator of numberText
const NB = ' '; // before ₸

function fakeFetch(status, body) {
  const calls = [];
  const fn = async (url, init = {}) => {
    calls.push({ url, method: init.method, body: init.body === undefined ? undefined : JSON.parse(init.body) });
    return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });
  };
  return { fn, calls };
}

const item = (id, name, over = {}) => ({
  id, name, type: 'TOP', colour: 'BLACK', pattern: 'PLAIN', fabric: 'COTTON', seasons: ['WINTER'],
  formality: 'CASUAL', status: 'CLEAN', next: ['IN_WASH'], ...over,
});
const worn = { item: item('top', 'Свитер'), timesWorn: 3, lastWorn: '2026-12-10', daysSinceLastWorn: 2 };
const never = { item: item('scarf', 'Шарф', { type: 'ACCESSORY' }), timesWorn: 0, lastWorn: null, daysSinceLastWorn: null };

const badRequest = { code: 'BAD_REQUEST', message: 'from is after to' };

async function rejectsBadRequest(call) {
  await assert.rejects(call(fakeFetch(400, badRequest).fn), (e) => {
    assert.ok(e instanceof ApiError);
    assert.equal(e.status, 400);
    assert.equal(e.code, 'BAD_REQUEST');
    return true;
  });
}

// ---- POST /wear -------------------------------------------------------------------------------------------------

test('logWear: POST /wear with the items, and `on` only when given', async () => {
  const a = fakeFetch(201, { on: '2026-12-12', items: ['top', 'jeans'] });
  const r = await logWear('http://srv/', ['top', 'jeans'], undefined, a.fn);
  assert.equal(a.calls[0].method, 'POST');
  assert.equal(a.calls[0].url, 'http://srv/wear');
  assert.deepEqual(a.calls[0].body, { items: ['top', 'jeans'] });
  assert.deepEqual(r, { on: '2026-12-12', items: ['top', 'jeans'] });

  const b = fakeFetch(201, { on: '2026-12-01', items: ['top'] });
  await logWear('http://srv', ['top'], '2026-12-01', b.fn);
  assert.deepEqual(b.calls[0].body, { on: '2026-12-01', items: ['top'] });
});

test('logWear: a 400 BAD_REQUEST arrives as ApiError', async () => {
  await rejectsBadRequest((fn) => logWear('http://srv', [], undefined, fn));
});

test('logWear: an event the contract does not allow throws', async () => {
  for (const body of [{ on: '2026-12-12', items: [] }, { on: '12.12.2026', items: ['top'] }, { on: '2026-12-12', items: ['a', 'a'] }, { items: ['a'] }]) {
    await assert.rejects(logWear('http://srv', ['a'], undefined, fakeFetch(201, body).fn), Error, JSON.stringify(body));
  }
});

// ---- GET /wear --------------------------------------------------------------------------------------------------

test('listWear: GET /wear, no query without dates, dates passed unchanged', async () => {
  const log = [{ on: '2026-12-01', items: ['top'] }, { on: '2026-12-02', items: ['top', 'jeans'] }];
  const a = fakeFetch(200, log);
  assert.deepEqual(await listWear('http://srv', undefined, a.fn), log);
  assert.equal(a.calls[0].method, 'GET');
  assert.equal(a.calls[0].url, 'http://srv/wear');
  assert.equal(a.calls[0].body, undefined);

  const b = fakeFetch(200, []);
  await listWear('http://srv', { from: '2026-12-01', to: '2026-12-31' }, b.fn);
  assert.equal(b.calls[0].url, 'http://srv/wear?from=2026-12-01&to=2026-12-31');

  const c = fakeFetch(200, []);
  await listWear('http://srv', { to: '2026-12-31' }, c.fn);
  assert.equal(c.calls[0].url, 'http://srv/wear?to=2026-12-31');
});

test('listWear: a 400 BAD_REQUEST arrives as ApiError; a body that is not a list throws', async () => {
  await rejectsBadRequest((fn) => listWear('http://srv', { from: '2026-12-31', to: '2026-12-01' }, fn));
  await assert.rejects(listWear('http://srv', {}, fakeFetch(200, { on: '2026-12-01', items: ['a'] }).fn));
});

// ---- GET /stats/wear --------------------------------------------------------------------------------------------

test('wearStats: GET /stats/wear with the period; nulls stay null', async () => {
  const a = fakeFetch(200, { from: null, to: '2026-12-12', items: [worn, never] });
  const r = await wearStats('http://srv', {}, a.fn);
  assert.equal(a.calls[0].method, 'GET');
  assert.equal(a.calls[0].url, 'http://srv/stats/wear');
  assert.equal(r.from, null);
  assert.equal(r.to, '2026-12-12');
  assert.equal(r.items[0].item.name, 'Свитер');
  assert.equal(r.items[0].item.cut, 'UNKNOWN', 'items are read by parseItem');
  assert.equal(r.items[0].daysSinceLastWorn, 2);
  assert.equal(r.items[1].timesWorn, 0);
  assert.equal(r.items[1].lastWorn, null);
  assert.equal(r.items[1].daysSinceLastWorn, null);

  const b = fakeFetch(200, { from: '2026-12-01', to: '2026-12-12', items: [] });
  await wearStats('http://srv', { from: '2026-12-01', to: '2026-12-12' }, b.fn);
  assert.equal(b.calls[0].url, 'http://srv/stats/wear?from=2026-12-01&to=2026-12-12');
});

test('wearStats: a 400 arrives as ApiError; a garbled body throws', async () => {
  await rejectsBadRequest((fn) => wearStats('http://srv', { from: 'x' }, fn));
  for (const bad of [
    { from: null, items: [] },
    { from: null, to: '2026-12-12', items: [{ ...never, daysSinceLastWorn: 0.5 }] },
    { from: null, to: '2026-12-12', items: [{ ...never, timesWorn: -1 }] },
    { from: null, to: '2026-12-12', items: [{ ...never, lastWorn: undefined }] },
    { from: null, to: '2026-12-12', items: [{ ...never, item: { id: 'x' } }] },
  ]) {
    await assert.rejects(wearStats('http://srv', {}, fakeFetch(200, bad).fn), Error, JSON.stringify(bad));
  }
});

// ---- GET /stats/forgotten ---------------------------------------------------------------------------------------

test('forgotten: GET /stats/forgotten with days and to only when given', async () => {
  const a = fakeFetch(200, { to: '2026-12-12', days: 30, items: [never, worn] });
  const r = await forgotten('http://srv', undefined, a.fn);
  assert.equal(a.calls[0].method, 'GET');
  assert.equal(a.calls[0].url, 'http://srv/stats/forgotten');
  assert.equal(r.days, 30);
  assert.equal(r.items[0].lastWorn, null);
  assert.equal(r.items[1].lastWorn, '2026-12-10');

  const b = fakeFetch(200, { to: '2026-11-30', days: 0, items: [] });
  await forgotten('http://srv', { days: 0, to: '2026-11-30' }, b.fn);
  assert.equal(b.calls[0].url, 'http://srv/stats/forgotten?days=0&to=2026-11-30');
});

test('forgotten: a 400 arrives as ApiError', async () => {
  await rejectsBadRequest((fn) => forgotten('http://srv', { days: -1 }, fn));
});

// ---- GET /stats/most-worn ---------------------------------------------------------------------------------------

test('mostWorn: GET /stats/most-worn with the period; an unknown type throws', async () => {
  const a = fakeFetch(200, { to: '2026-12-12', types: [{ type: 'TOP', item: worn }] });
  const r = await mostWorn('http://srv', { from: '2026-12-01' }, a.fn);
  assert.equal(a.calls[0].method, 'GET');
  assert.equal(a.calls[0].url, 'http://srv/stats/most-worn?from=2026-12-01');
  assert.equal(r.types[0].type, 'TOP');
  assert.equal(r.types[0].item.timesWorn, 3);

  await assert.rejects(mostWorn('http://srv', {}, fakeFetch(200, { to: '2026-12-12', types: [{ type: 'HAT', item: worn }] }).fn));
  await rejectsBadRequest((fn) => mostWorn('http://srv', {}, fn));
});

// ---- GET /stats/cost-per-wear -----------------------------------------------------------------------------------

test('costPerWear: GET /stats/cost-per-wear with to only when given; nulls stay null, never 0', async () => {
  const rows = [
    { itemId: 'top', tenge: 10000, timesWorn: 3, perWear: 3333 },
    { itemId: 'scarf', tenge: null, timesWorn: 2, perWear: null },
    { itemId: 'coat', tenge: 50000, timesWorn: 0, perWear: null },
  ];
  const a = fakeFetch(200, { to: '2026-12-12', items: rows });
  const r = await costPerWear('http://srv', undefined, a.fn);
  assert.equal(a.calls[0].method, 'GET');
  assert.equal(a.calls[0].url, 'http://srv/stats/cost-per-wear');
  assert.deepEqual(r.items, rows);
  assert.strictEqual(r.items[1].tenge, null);
  assert.strictEqual(r.items[2].perWear, null);

  const b = fakeFetch(200, { to: '2026-11-30', items: [] });
  await costPerWear('http://srv', { to: '2026-11-30' }, b.fn);
  assert.equal(b.calls[0].url, 'http://srv/stats/cost-per-wear?to=2026-11-30');
});

test('costPerWear: a 400 arrives as ApiError; a garbled row throws', async () => {
  await rejectsBadRequest((fn) => costPerWear('http://srv', { to: 'nope' }, fn));
  for (const row of [
    { itemId: '', tenge: 1, timesWorn: 1, perWear: 1 },
    { itemId: 'a', tenge: 1.5, timesWorn: 1, perWear: 1 },
    { itemId: 'a', tenge: '100', timesWorn: 1, perWear: 1 },
    { itemId: 'a', tenge: 100000001, timesWorn: 1, perWear: 1 },
    { itemId: 'a', tenge: 1, timesWorn: 1 },
  ]) {
    await assert.rejects(costPerWear('http://srv', {}, fakeFetch(200, { to: '2026-12-12', items: [row] }).fn), Error, JSON.stringify(row));
  }
});

// ---- texts ------------------------------------------------------------------------------------------------------

test('tengeText: whole tenge in groups of three, then ₸', () => {
  assert.equal(tengeText(0), `0${NB}₸`);
  assert.equal(tengeText(1), `1${NB}₸`);
  assert.equal(tengeText(21), `21${NB}₸`);
  assert.equal(tengeText(1000), `1${G}000${NB}₸`);
  assert.equal(tengeText(3333), `3${G}333${NB}₸`);
  assert.equal(tengeText(1234567), `1${G}234${G}567${NB}₸`);
  for (const bad of [-1, 1.5, NaN, Infinity]) assert.throws(() => tengeText(bad), RangeError, String(bad));
});

test('timesText: «раз» in the right form', () => {
  assert.equal(timesText(0), '0 раз');
  assert.equal(timesText(1), '1 раз');
  assert.equal(timesText(2), '2 раза');
  assert.equal(timesText(5), '5 раз');
  assert.equal(timesText(11), '11 раз');
  assert.equal(timesText(21), '21 раз');
  assert.equal(timesText(22), '22 раза');
  assert.equal(timesText(1000), `1${G}000 раз`);
  assert.equal(timesText(1234567), `1${G}234${G}567 раз`);
  for (const bad of [-1, 2.5]) assert.throws(() => timesText(bad), RangeError);
});

test('sinceText: today, yesterday, N days ago, never', () => {
  assert.equal(sinceText(null), 'ни разу');
  assert.equal(sinceText(0), 'сегодня');
  assert.equal(sinceText(1), 'вчера');
  assert.equal(sinceText(2), '2 дня назад');
  assert.equal(sinceText(5), '5 дней назад');
  assert.equal(sinceText(11), '11 дней назад');
  assert.equal(sinceText(12), '12 дней назад');
  assert.equal(sinceText(21), '21 день назад');
  assert.equal(sinceText(1000), `1${G}000 дней назад`);
  assert.equal(sinceText(1234567), `1${G}234${G}567 дней назад`);
  for (const bad of [-1, 0.5]) assert.throws(() => sinceText(bad), RangeError);
});

test('perWearText: the server number, or unknown price, or never worn', () => {
  assert.equal(perWearText({ tenge: 10000, timesWorn: 3, perWear: 3333 }), `3${G}333${NB}₸ за носку`);
  assert.equal(perWearText({ tenge: 0, timesWorn: 2, perWear: 0 }), `0${NB}₸ за носку`);
  assert.equal(perWearText({ tenge: 1234567, timesWorn: 1, perWear: 1234567 }), `1${G}234${G}567${NB}₸ за носку`);
  assert.equal(perWearText({ tenge: null, timesWorn: 5, perWear: null }), 'цена не указана');
  assert.equal(perWearText({ tenge: null, timesWorn: 0, perWear: null }), 'цена не указана');
  assert.equal(perWearText({ tenge: 5000, timesWorn: 0, perWear: null }), 'ещё не носили');
});
