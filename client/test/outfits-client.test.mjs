import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { ApiError } from '../src/api/http.ts';
import { checkOutfit, fitOutfit, getAround, getSuggestions, getToday } from '../src/api/outfits.ts';
import { CHECK_TEMPLATE, CHECK_TITLE, OCCASION_LABEL, checkText, emptyText, rejectionText } from '../src/checks.ts';

/**
 * The `enum: [...]` (possibly over several lines) of one schema of `components.schemas`, read as text: only the block
 * from the line `    <name>:` to the next line indented four spaces or less.
 */
function schemaEnum(yaml, name) {
  const lines = yaml.split('\n');
  const start = lines.indexOf(`    ${name}:`, lines.indexOf('  schemas:'));
  assert.notEqual(start, -1, `the contract has a schema \`${name}\``);
  let end = lines.length;
  for (let i = start + 1; i < lines.length; i++) {
    if (lines[i].trim() !== '' && /^ */.exec(lines[i])[0].length <= 4) { end = i; break; }
  }
  const m = /enum:\s*\[([^\]]*)\]/.exec(lines.slice(start + 1, end).join('\n'));
  assert.ok(m, `\`${name}\` has an enum written as [A, B, …]`);
  return m[1].split(',').map((v) => v.trim().replace(/^['"]|['"]$/g, '')).filter(Boolean);
}

const contract = readFileSync(new URL('../../api/openapi.yaml', import.meta.url), 'utf8');
const RUSSIAN = /[а-яё]/i;

test('every CheckCode of api/openapi.yaml has a Russian template', () => {
  const codes = schemaEnum(contract, 'CheckCode');
  assert.ok(codes.length > 20);
  for (const code of codes) {
    assert.equal(typeof CHECK_TEMPLATE[code], 'function', `no template for ${code}`);
    for (const names of ['', 'Пальто']) {
      assert.match(CHECK_TEMPLATE[code](names), RUSSIAN, `the template for ${code} is not Russian`);
    }
  }
  assert.deepEqual(Object.keys(CHECK_TEMPLATE).sort(), [...codes].sort(), 'no template for a code the contract lacks');
});

test('every CheckName of api/openapi.yaml has a Russian title', () => {
  const names = schemaEnum(contract, 'CheckName');
  for (const name of names) assert.match(CHECK_TITLE[name] ?? '', RUSSIAN, `no title for ${name}`);
  assert.deepEqual(Object.keys(CHECK_TITLE).sort(), [...names].sort());
});

test('every Occasion of api/openapi.yaml has a Russian label', () => {
  const occasions = schemaEnum(contract, 'Occasion');
  assert.deepEqual(occasions, ['OFFICE', 'WEEKEND', 'EVENING', 'SPORT']);
  for (const o of occasions) assert.match(OCCASION_LABEL[o] ?? '', RUSSIAN, `no label for ${o}`);
});

// ---- the calls, with a fake fetch -------------------------------------------------------------------------------

const item = (id, name, over = {}) => ({
  id, name, type: 'TOP', colour: 'BLACK', pattern: 'PLAIN', fabric: 'COTTON', seasons: ['WINTER'],
  formality: 'CASUAL', status: 'CLEAN', next: ['IN_WASH'], ...over,
});
const why = (rule, code = 'NEUTRAL', goes = true) => ({ rule, goes, code, items: ['top', 'jeans'], reason: 'r' });
const WHY5 = ['FORMALITY', 'COLOUR', 'PATTERN', 'SEASON', 'CLEAN'].map((r) => why(r));

const suggestResult = {
  suggestions: [{
    items: [item('top', 'Свитер'), item('jeans', 'Джинсы', { type: 'BOTTOM' }), item('boots', 'Ботинки', { type: 'SHOES' })],
    score: 3,
    scoreLines: [{ criterion: 'SAME_FORMALITY', earned: true, points: 3, reason: 'same' }],
    checks: [{ check: 'COMPLETE', goes: true, code: 'COMPLETE', items: [], reason: 'complete' }],
    why: WHY5,
  }],
  candidatesTried: 4,
  rejections: [{ check: 'OUTERWEAR', code: 'OUTERWEAR_MISSING', count: 3 }],
  missing: [],
};

function fakeFetch(status, body) {
  const calls = [];
  const fn = async (url, init = {}) => {
    calls.push({ url, method: init.method, body: init.body === undefined ? undefined : JSON.parse(init.body) });
    return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });
  };
  return { fn, calls };
}

const WINTER = { celsius: -5, rain: false, snow: true };

test('getToday: GET /outfits/today with occasion and the weather', async () => {
  const { fn, calls } = fakeFetch(200, suggestResult);
  const r = await getToday('http://srv/', { occasion: 'OFFICE', weather: WINTER }, fn);
  assert.equal(calls[0].method, 'GET');
  assert.equal(calls[0].url, 'http://srv/outfits/today?occasion=OFFICE&celsius=-5&rain=false&snow=true');
  assert.equal(calls[0].body, undefined);
  assert.equal(r.suggestions[0].items[1].name, 'Джинсы');
  assert.equal(r.suggestions[0].items[0].cut, 'UNKNOWN', 'items are read by parseItems');
  assert.deepEqual(r.rejections, suggestResult.rejections);
});

test('getSuggestions: no query without filters; limit and occasion only when given; rain and snow only with celsius', async () => {
  const a = fakeFetch(200, suggestResult);
  await getSuggestions('http://srv', undefined, a.fn);
  assert.equal(a.calls[0].url, 'http://srv/outfits/suggestions');
  assert.equal(a.calls[0].method, 'GET');

  const b = fakeFetch(200, suggestResult);
  await getSuggestions('http://srv', { limit: 5, occasion: 'EVENING' }, b.fn);
  assert.equal(b.calls[0].url, 'http://srv/outfits/suggestions?limit=5&occasion=EVENING');
  assert.doesNotMatch(b.calls[0].url, /rain|snow|celsius/);

  const c = fakeFetch(200, suggestResult);
  await getSuggestions('http://srv', { weather: { celsius: 18, rain: true, snow: false } }, c.fn);
  assert.equal(c.calls[0].url, 'http://srv/outfits/suggestions?celsius=18&rain=true&snow=false');
});

test('getAround: GET /items/{id}/outfits with the id URL-encoded', async () => {
  const { fn, calls } = fakeFetch(200, { ...suggestResult, suggestions: [] });
  await getAround('http://srv', 'a b/с', { limit: 2 }, fn);
  assert.equal(calls[0].method, 'GET');
  assert.equal(calls[0].url, `http://srv/items/${encodeURIComponent('a b/с')}/outfits?limit=2`);
});

test('getAround: a 409 ITEM_NOT_CLEAN arrives as ApiError', async () => {
  const { fn } = fakeFetch(409, { code: 'ITEM_NOT_CLEAN', message: 'item "top" is IN_WASH' });
  await assert.rejects(getAround('http://srv', 'top', {}, fn), (e) => {
    assert.ok(e instanceof ApiError);
    assert.equal(e.status, 409);
    assert.equal(e.code, 'ITEM_NOT_CLEAN');
    return true;
  });
});

test('fitOutfit: POST /outfits/fit with items, and occasion and weather only when given', async () => {
  const answer = { ok: false, checks: [{ check: 'SHOES', goes: false, code: 'SHOES_NOT_FOR_SNOW', items: ['boots'], reason: 'x' }], why: WHY5 };
  const a = fakeFetch(200, answer);
  const r = await fitOutfit('http://srv', { items: ['top', 'jeans'], occasion: 'WEEKEND', weather: WINTER }, a.fn);
  assert.equal(a.calls[0].method, 'POST');
  assert.equal(a.calls[0].url, 'http://srv/outfits/fit');
  assert.deepEqual(a.calls[0].body, { items: ['top', 'jeans'], occasion: 'WEEKEND', weather: WINTER });
  assert.deepEqual(r, answer);

  const b = fakeFetch(200, answer);
  await fitOutfit('http://srv', { items: ['top'] }, b.fn);
  assert.deepEqual(b.calls[0].body, { items: ['top'] });
});

test('checkOutfit: POST /outfits/check with the ids', async () => {
  const verdict = { ok: false, why: WHY5, problems: [{ code: 'CLASH', message: 'm', items: ['top', 'jeans'] }] };
  const { fn, calls } = fakeFetch(200, verdict);
  assert.deepEqual(await checkOutfit('http://srv', ['top', 'jeans'], fn), verdict);
  assert.equal(calls[0].method, 'POST');
  assert.equal(calls[0].url, 'http://srv/outfits/check');
  assert.deepEqual(calls[0].body, { items: ['top', 'jeans'] });
});

test('a body the contract does not allow throws', async () => {
  const bad = [
    { ...suggestResult, missing: ['HAT'] },
    { ...suggestResult, rejections: [{ check: 'OUTERWEAR', code: 'WHATEVER', count: 1 }] },
    { ...suggestResult, rejections: [{ check: 'OUTERWEAR', code: 'OUTERWEAR_MISSING', count: 0 }] },
    { ...suggestResult, candidatesTried: -1 },
    { ...suggestResult, suggestions: [{ ...suggestResult.suggestions[0], items: [{ id: 'x' }] }] },
    { ...suggestResult, suggestions: [{ ...suggestResult.suggestions[0], checks: [{ check: 'NOPE', goes: true, code: 'COMPLETE', items: [], reason: 'r' }] }] },
    [],
  ];
  for (const body of bad) {
    await assert.rejects(getSuggestions('http://srv', {}, fakeFetch(200, body).fn), Error, JSON.stringify(body).slice(0, 80));
  }
  await assert.rejects(checkOutfit('http://srv', ['a'], fakeFetch(200, { ok: true, why: WHY5.slice(0, 4), problems: [] }).fn));
  await assert.rejects(fitOutfit('http://srv', { items: ['a'] }, fakeFetch(200, { ok: 'yes', checks: [], why: [] }).fn));
});

// ---- wording ----------------------------------------------------------------------------------------------------

test('checkText words a failing line with the item names, and a passing one with a ✓', () => {
  const items = new Map([['coat', item('coat', 'Пальто', { type: 'OUTERWEAR' })]]);
  assert.deepEqual(
    checkText({ check: 'OUTERWEAR', goes: false, code: 'OUTERWEAR_NOT_WANTED', items: ['coat'], reason: 'x' }, items),
    { mark: '✗', title: 'Верхняя одежда', text: 'верхняя одежда в такую погоду лишняя: Пальто' },
  );
  assert.deepEqual(
    checkText({ check: 'REPEAT', goes: false, code: 'REPEATS_OUTFIT', items: ['coat'], reason: 'x' }, items),
    { mark: '✗', title: 'Повтор', text: 'этот образ уже был на днях' },
  );
  assert.deepEqual(
    checkText({ check: 'COMPLETE', goes: true, code: 'COMPLETE', items: [], reason: 'x' }),
    { mark: '✓', title: 'Комплект', text: 'комплект полный' },
  );
});

test('an id the client does not know stays the id; the mark is always the server\'s goes', () => {
  const t = checkText({ check: 'SHOES', goes: true, code: 'SHOES_NOT_FOR_SNOW', items: ['x-1'], reason: 'r' });
  assert.equal(t.mark, '✓');
  assert.equal(t.text, 'обувь не для снега: x-1');
});

test('emptyText: one line per missing type, then one per rejection with its count', () => {
  assert.deepEqual(
    emptyText({
      candidatesTried: 0,
      missing: ['SHOES', 'OUTERWEAR'],
      rejections: [{ check: 'PREFILTER', code: 'NOT_CLEAN', count: 3 }, { check: 'PREFILTER', code: 'WRONG_SEASON', count: 1 }],
    }),
    ['нет чистой обуви', 'нет чистой верхней одежды', '3 вещи — в стирке, в ремонте или в поездке', '1 вещь — не по сезону'],
  );
  assert.equal(rejectionText({ check: 'OUTERWEAR', code: 'OUTERWEAR_MISSING', count: 5 }), '5 образов — на такую погоду нужна верхняя одежда');
  assert.equal(rejectionText({ check: 'PAIRS', code: 'NO_OUTFIT', count: 1 }), 'из этих вещей не собрать ни одного образа');
});

test('an empty result is never worded as an empty list', () => {
  const lines = emptyText({ candidatesTried: 7, missing: [], rejections: [] });
  assert.equal(lines.length, 1);
  assert.match(lines[0], RUSSIAN);
  assert.match(lines[0], /7 образов/);
});
