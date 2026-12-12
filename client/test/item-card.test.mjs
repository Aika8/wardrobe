import { test } from 'node:test';
import assert from 'node:assert/strict';
import { ApiError } from '../src/api/http.ts';
import { getHistory, getMatches, loadCardExtras } from '../src/api/itemCard.ts';
import { getItem } from '../src/api/items.ts';
import { attributeChips, badgeText, nextHint, pickWhyLine, sinceText } from '../src/itemCard.ts';

const STATUSES = ['CLEAN', 'IN_WASH', 'IN_REPAIR', 'ON_TRIP'];

const item = (id, name, over = {}) => ({
  id, name, type: 'BOTTOM', colour: 'LIGHT_BLUE', pattern: 'PLAIN', fabric: 'DENIM', seasons: ['SPRING', 'AUTUMN'],
  formality: 'CASUAL', status: 'IN_WASH', next: ['CLEAN', 'IN_REPAIR'], cut: 'UNKNOWN', wearable: false, ...over,
});

const json = (status, body) => new Response(body === undefined ? '' : JSON.stringify(body), { status });

/** A fake fetch answering by `METHOD path`, recording every call. */
function fakeFetch(routes) {
  const calls = [];
  const fn = async (url, init = {}) => {
    const path = new URL(url).pathname;
    const key = `${init.method ?? 'GET'} ${path}`;
    calls.push({ key, body: init.body === undefined ? undefined : JSON.parse(init.body) });
    const answer = routes[key];
    if (answer === undefined) return json(404, { code: 'UNKNOWN_ITEM', message: `no ${key}` });
    return typeof answer === 'function' ? answer(init) : json(200, answer);
  };
  return { fn, calls };
}

const why = (over) => ['FORMALITY', 'COLOUR', 'PATTERN', 'SEASON', 'CLEAN'].map((rule) => ({
  rule, goes: true, code: 'UNCODED', items: [], reason: `${rule} reason`, ...(over[rule] ?? {}),
}));

// ---- badgeText ---------------------------------------------------------------------------------------------------

test('badgeText: the status word and since when, for every status', () => {
  const words = { CLEAN: 'чистое', IN_WASH: 'в стирке', IN_REPAIR: 'в ремонте', ON_TRIP: 'в поездке' };
  for (const s of STATUSES) {
    assert.equal(badgeText(s, '2026-12-01'), `${words[s]} с 1 декабря`);
    assert.equal(badgeText(s, null), words[s], 'since unknown → only the word, nothing guessed');
  }
  assert.equal(sinceText('2026-03-08'), 'с 8 марта');
  assert.equal(sinceText(null), null);
});

// ---- attributeChips ----------------------------------------------------------------------------------------------

test('attributeChips: type, fabric, formality and the seasons joined', () => {
  assert.deepEqual(attributeChips(item('j', 'Джинсы')), ['Низ', 'Джинса', 'Повседневный', 'Весна, осень']);
});

test('attributeChips: all four seasons are «Круглый год», in any order', () => {
  const chips = attributeChips(item('j', 'Джинсы', { seasons: ['SUMMER', 'WINTER', 'AUTUMN', 'SPRING'] }));
  assert.equal(chips.at(-1), 'Круглый год');
  assert.equal(chips.length, 4);
});

test('attributeChips: no seasons → no season chip; an unknown value is shown as it came', () => {
  assert.deepEqual(attributeChips(item('x', 'X', { seasons: [], type: 'CAPE', fabric: 'UNKNOWN' })),
    ['CAPE', 'Ткань не указана', 'Повседневный']);
});

// ---- nextHint ----------------------------------------------------------------------------------------------------

test('nextHint: built from next only, in the server order', () => {
  assert.equal(nextHint(['CLEAN', 'IN_REPAIR']), 'Отсюда можно: в шкаф, в ремонт.');
  assert.equal(nextHint(['IN_REPAIR', 'CLEAN']), 'Отсюда можно: в ремонт, в шкаф.');
  assert.equal(nextHint(['IN_WASH', 'IN_REPAIR', 'ON_TRIP']), 'Отсюда можно: в стирку, в ремонт, в поездку.');
  assert.equal(nextHint([]), 'Сейчас статус не меняется.');
  for (const s of STATUSES) assert.match(nextHint([s]), /^Отсюда можно: в \S+\.$/);
});

// ---- pickWhyLine -------------------------------------------------------------------------------------------------

test('pickWhyLine: the COLOUR line for a partner that goes, the first failing line for one that does not', () => {
  const v = why({ PATTERN: { goes: false }, SEASON: { goes: false } });
  assert.equal(pickWhyLine(v, true).rule, 'COLOUR');
  assert.equal(pickWhyLine(v, false).rule, 'PATTERN');
  assert.equal(pickWhyLine(why({}), false), null);
});

// ---- the calls ---------------------------------------------------------------------------------------------------

test('getItem: GET /items/{id} with the id encoded, read as an Item', async () => {
  const f = fakeFetch({ 'GET /items/a%20b%2Fc': item('a b/c', 'Джинсы') });
  const got = await getItem('http://s', 'a b/c', f.fn);
  assert.equal(got.name, 'Джинсы');
  assert.deepEqual(f.calls.map((c) => c.key), ['GET /items/a%20b%2Fc']);
  await assert.rejects(getItem('http://s', 'zzz', f.fn), (e) => e instanceof ApiError && e.code === 'UNKNOWN_ITEM');
});

test('getHistory: since and changes; since null stays null', async () => {
  const f = fakeFetch({
    'GET /items/j/history': { item: item('j', 'Джинсы'), since: '2026-12-01', changes: [{ from: 'CLEAN', to: 'IN_WASH', on: '2026-12-01' }] },
    'GET /items/s/history': { item: item('s', 'Свитер'), since: null, changes: [] },
  });
  const h = await getHistory('http://s', 'j', f.fn);
  assert.equal(h.since, '2026-12-01');
  assert.deepEqual(h.changes, [{ from: 'CLEAN', to: 'IN_WASH', on: '2026-12-01' }]);
  assert.equal((await getHistory('http://s', 's', f.fn)).since, null);
});

test('getHistory: a shape the contract does not allow throws', async () => {
  const f = fakeFetch({ 'GET /items/j/history': { item: item('j', 'Джинсы'), since: 'вчера', changes: [] } });
  await assert.rejects(getHistory('http://s', 'j', f.fn), /since/);
});

test('getMatches: both sides read, items by parseItem', async () => {
  const f = fakeFetch({
    'GET /items/j/matches': {
      item: item('j', 'Джинсы'),
      goes: [{ item: item('t', 'Джемпер', { status: 'CLEAN' }), reason: 'ok' }],
      doesNot: [],
    },
  });
  const m = await getMatches('http://s', 'j', f.fn);
  assert.equal(m.goes[0].item.name, 'Джемпер');
  assert.deepEqual(m.doesNot, []);
  const bad = fakeFetch({ 'GET /items/j/matches': { item: item('j', 'Д'), goes: [{ item: {}, reason: 'x' }], doesNot: [] } });
  await assert.rejects(getMatches('http://s', 'j', bad.fn));
});

const verdict = (lines) => ({ ok: true, why: lines, problems: [] });

test('loadCardExtras: since, the count of goes, a ✓ line from COLOUR and a ✗ line from the first failure', async () => {
  const j = item('j', 'Джинсы');
  const f = fakeFetch({
    'GET /items/j/history': { item: j, since: '2026-12-01', changes: [] },
    'GET /items/j/matches': {
      item: j,
      goes: [{ item: item('t', 'Джемпер', { status: 'CLEAN' }), reason: 'ok' }, { item: item('u', 'Футболка'), reason: 'ok' }],
      doesNot: [{ item: item('w', 'Рубашка', { status: 'CLEAN' }), reason: 'no' }],
    },
    'POST /outfits/check': (init) => {
      const [, partner] = JSON.parse(init.body).items;
      return json(200, partner === 't'
        ? verdict(why({ COLOUR: { reason: 'colours go' } }))
        : verdict(why({ FORMALITY: { goes: false, reason: 'too formal' }, SEASON: { goes: false } })));
    },
  });
  const x = await loadCardExtras('http://s', j, f.fn);
  assert.equal(x.since, '2026-12-01');
  assert.equal(x.goesCount, 2);
  assert.deepEqual(x.lines.map((l) => [l.name, l.fits]), [['Джемпер', true], ['Рубашка', false]]);
  assert.match(x.lines[0].reason, /colours go/);
  assert.match(x.lines[1].reason, /too formal/);
  const checks = f.calls.filter((c) => c.key === 'POST /outfits/check').map((c) => c.body.items);
  assert.deepEqual(checks.sort(), [['j', 't'], ['j', 'w']]);
});

test('loadCardExtras: empty sides → no lines and no check calls', async () => {
  const j = item('j', 'Джинсы', { status: 'CLEAN', next: ['IN_WASH'] });
  const f = fakeFetch({
    'GET /items/j/history': { item: j, since: null, changes: [] },
    'GET /items/j/matches': { item: j, goes: [], doesNot: [] },
  });
  const x = await loadCardExtras('http://s', j, f.fn);
  assert.deepEqual(x, { since: null, goesCount: 0, lines: [] });
  assert.ok(!f.calls.some((c) => c.key === 'POST /outfits/check'));
});

test('loadCardExtras: a failed call arrives as ApiError', async () => {
  const f = fakeFetch({ 'GET /items/j/matches': { item: item('j', 'Д'), goes: [], doesNot: [] } });
  await assert.rejects(loadCardExtras('http://s', item('j', 'Д'), f.fn), (e) => e instanceof ApiError);
});
