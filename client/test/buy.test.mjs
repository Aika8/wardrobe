// WR-149: «Нужно ли?» — every answer and reason code of the contract has Russian words, the words come from the
// answer's own data, and `checkBuy` calls `POST /buy/check` through `request`.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { ApiError } from '../src/api/http.ts';
import { checkBuy, parseBuyCheck } from '../src/api/buy.ts';
import { ANSWER_TITLE, BUY_OPTIONS, EMPTY_DRAFT, candidateComplete, latestOnly, reasonLines, reasonText, toggleSeason } from '../src/buy.ts';

const contract = readFileSync(new URL('../../api/openapi.yaml', import.meta.url), 'utf8');
const RUSSIAN = /[а-яё]/i;

/** The `enum: [...]` of one property inside one schema of `components.schemas`, read as text. */
function propertyEnum(yaml, schema, property) {
  const lines = yaml.split('\n');
  const start = lines.indexOf(`    ${schema}:`, lines.indexOf('  schemas:'));
  assert.notEqual(start, -1, `the contract has a schema \`${schema}\``);
  let end = lines.length;
  for (let i = start + 1; i < lines.length; i++) {
    if (lines[i].trim() !== '' && /^ */.exec(lines[i])[0].length <= 4) { end = i; break; }
  }
  const line = lines.slice(start + 1, end).find((l) => l.trimStart().startsWith(`${property}:`));
  assert.ok(line, `\`${schema}.${property}\` is in the contract`);
  const m = /enum:\s*\[([^\]]*)\]/.exec(line);
  assert.ok(m, `\`${schema}.${property}\` has an enum written as [A, B, …]`);
  return m[1].split(',').map((v) => v.trim()).filter(Boolean);
}

const item = (id, name, extra = {}) => ({
  id, name, type: 'TOP', colour: 'WHITE', pattern: 'PLAIN', fabric: 'COTTON', seasons: ['SUMMER'],
  formality: 'CASUAL', status: 'CLEAN', ...extra,
});

const gap = (slot, formality) => ({ slot, formality, example: item(`ex-${slot}`, 'Пример', { type: slot }), message: 'A gap' });

function check(reasons, extra = {}) {
  return parseBuyCheck({
    answer: 'THINK', reasons, similar: [], pairs: [], outfits: null, outfitExamples: [], fills: [], ...extra,
  });
}

test('every answer of BuyCheck in api/openapi.yaml has a Russian title', () => {
  const answers = propertyEnum(contract, 'BuyCheck', 'answer');
  assert.deepEqual([...answers].sort(), Object.keys(ANSWER_TITLE).sort());
  for (const a of answers) assert.match(ANSWER_TITLE[a], RUSSIAN, a);
  assert.deepEqual(ANSWER_TITLE, { BUY: 'Брать', THINK: 'Подумать', SKIP: 'Не брать' });
});

test('every reason code of BuyReason in api/openapi.yaml has Russian text', () => {
  const codes = propertyEnum(contract, 'BuyReason', 'code');
  assert.equal(codes.length, 6);
  const answer = check(codes.map((code) => ({ code, text: 'English' })), {
    similar: [item('s', 'Белая рубашка')], pairs: [{ item: item('p', 'Джинсы', { type: 'BOTTOM' }), reason: 'ok' }],
    fills: [gap('TOP', 'BUSINESS')],
  });
  answer.reasons.forEach((r, i) => {
    const text = reasonText(r, answer, i);
    assert.match(text, RUSSIAN, r.code);
    assert.notEqual(text, 'English', `${r.code} falls back to the server's English`);
  });
});

test('reasons are worded from the answer\'s own data', () => {
  const answer = check(
    [
      { code: 'ALREADY_HAVE_SIMILAR', text: 'x' },
      { code: 'OPENS_PAIRS', text: 'x' },
      { code: 'FILLS_GAP', text: 'x' },
      { code: 'FILLS_GAP', text: 'x' },
    ],
    {
      similar: [item('a', 'Белая рубашка'), item('b', 'Белая футболка')],
      pairs: [1, 2, 3].map((n) => ({ item: item(`p${n}`, `Брюки ${n}`, { type: 'BOTTOM' }), reason: 'ok' })),
      fills: [gap('TOP', 'BUSINESS'), gap('SHOES', 'SMART_CASUAL')],
    },
  );
  assert.deepEqual(reasonLines(answer), [
    'Похожее уже есть: Белая рубашка, Белая футболка',
    'Есть с чем носить: 3 вещи',
    'Закроет пробел: верх для «деловой»',
    'Закроет пробел: обувь для «смарт-кэжуал»',
  ]);
  const plain = check([
    { code: 'NO_SIMILAR', text: 'x' },
    { code: 'OPENS_NO_PAIRS', text: 'x' },
    { code: 'FILLS_NO_GAP', text: 'x' },
  ]);
  assert.deepEqual(reasonLines(plain), ['Похожего у тебя нет', 'Из чистого не с чем носить', 'Пробелов не закрывает']);
  const one = check([{ code: 'OPENS_PAIRS', text: 'x' }], { pairs: [{ item: item('p', 'Юбка'), reason: 'ok' }] });
  assert.deepEqual(reasonLines(one), ['Есть с чем носить: 1 вещь']);
});

test('a candidate is complete only with every field and a season; UNKNOWN is never offered', () => {
  for (const values of Object.values(BUY_OPTIONS)) assert.ok(!values.includes('UNKNOWN'));
  assert.deepEqual(BUY_OPTIONS.seasons, ['WINTER', 'SPRING', 'SUMMER', 'AUTUMN']);
  const full = { type: 'TOP', colour: 'RED', pattern: 'PLAIN', fabric: 'SILK', formality: 'CASUAL', seasons: ['SUMMER'] };
  assert.equal(candidateComplete(EMPTY_DRAFT), false);
  assert.equal(candidateComplete(full), true);
  assert.equal(candidateComplete({ ...full, seasons: [] }), false);
  for (const k of ['type', 'colour', 'pattern', 'fabric', 'formality']) {
    assert.equal(candidateComplete({ ...full, [k]: undefined }), false, k);
  }
  const d = toggleSeason(toggleSeason(EMPTY_DRAFT, 'AUTUMN'), 'WINTER');
  assert.deepEqual(d.seasons, ['WINTER', 'AUTUMN']);
  assert.deepEqual(toggleSeason(d, 'WINTER').seasons, ['AUTUMN']);
  assert.deepEqual(EMPTY_DRAFT.seasons, []);
});

const candidate = { type: 'BOTTOM', colour: 'NAVY', pattern: 'PLAIN', fabric: 'DENIM', seasons: ['SPRING', 'AUTUMN'], formality: 'CASUAL' };

const okBody = {
  answer: 'BUY',
  reasons: [{ code: 'NO_SIMILAR', text: 'Nothing like it' }, { code: 'OPENS_PAIRS', text: 'Pairs' }, { code: 'FILLS_NO_GAP', text: 'No gap' }],
  similar: [],
  pairs: [{ item: item('white-shirt', 'Белая рубашка'), reason: 'Neutral colour' }],
  outfits: 2,
  outfitExamples: [['white-shirt', 'candidate:new']],
  fills: [],
};

test('checkBuy posts the candidate to /buy/check and reads the verdict', async () => {
  const calls = [];
  const fake = async (url, init) => {
    calls.push({ url, init });
    return new Response(JSON.stringify(okBody), { status: 200, headers: { 'content-type': 'application/json' } });
  };
  const answer = await checkBuy('http://srv/', candidate, fake);
  assert.equal(calls.length, 1);
  assert.equal(calls[0].url, 'http://srv/buy/check');
  assert.equal(calls[0].init.method, 'POST');
  assert.deepEqual(JSON.parse(calls[0].init.body), candidate);
  assert.equal(answer.answer, 'BUY');
  assert.equal(answer.pairs[0].item.name, 'Белая рубашка');
  assert.equal(answer.pairs[0].item.next.length, 0);
  assert.equal(answer.outfits, 2);
  assert.deepEqual(reasonLines(answer), ['Похожего у тебя нет', 'Есть с чем носить: 1 вещь', 'Пробелов не закрывает']);
});

test('a 400 arrives as ApiError with the server\'s message', async () => {
  const fake = async () => new Response(JSON.stringify({ code: 'BAD_REQUEST', message: 'seasons is empty' }), { status: 400 });
  await assert.rejects(checkBuy('http://srv', candidate, fake), (e) => e instanceof ApiError && e.status === 400 && e.message === 'seasons is empty');
});

test('a body the contract does not allow throws', () => {
  const bad = [
    null,
    { ...okBody, answer: 'MAYBE' },
    { ...okBody, reasons: [] },
    { ...okBody, reasons: [{ code: 'WHATEVER', text: 'x' }] },
    { ...okBody, similar: [{ id: 'x' }] },
    { ...okBody, pairs: [{ item: item('a', 'A') }] },
    { ...okBody, outfits: -1 },
    { ...okBody, outfits: 1.5 },
    { ...okBody, outfitExamples: [['only-one']] },
    { ...okBody, outfitExamples: [['a', 'b'], ['a', 'b'], ['a', 'b'], ['a', 'b']] },
    { ...okBody, fills: [{ slot: 'HAT', formality: 'CASUAL', example: item('e', 'E'), message: 'm' }] },
    { ...okBody, extra: 1 },
    (({ fills: _f, ...rest }) => rest)(okBody),
  ];
  for (const body of bad) assert.throws(() => parseBuyCheck(body), undefined, JSON.stringify(body));
  assert.equal(parseBuyCheck({ ...okBody, outfits: null }).outfits, null);
});

test('an answer for a check started before the draft changed is stale; only the latest check may show', () => {
  const latest = latestOnly();
  const first = latest.next();
  assert.equal(latest.isCurrent(first), true);
  latest.drop(); // a chip changed while the first check was in flight
  assert.equal(latest.isCurrent(first), false);
  const second = latest.next();
  const third = latest.next(); // pressed again
  assert.equal(latest.isCurrent(second), false);
  assert.equal(latest.isCurrent(third), true);
});
