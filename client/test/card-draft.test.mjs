import { test } from 'node:test';
import assert from 'node:assert/strict';
import { parseCard, parseParsedCard } from '../src/api/cards.ts';
import { CARD_KEY_TITLE, DOUBT_TEXT, draftRows, unknownKeys } from '../src/cardDraft.ts';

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

const KEYS = ['name', 'type', 'colour', 'pattern', 'fabric', 'seasons', 'formality'];

// The server's answers (`ParsedCard`) to three pasted model answers.
const CLEAN = {
  draft: {
    name: 'Wool coat', type: 'OUTERWEAR', colour: 'NAVY', pattern: 'PLAIN', fabric: 'WOOL',
    seasons: ['WINTER', 'AUTUMN'], formality: 'SMART_CASUAL',
  },
  doubts: [],
};
const GARBLED = {
  draft: {
    name: 'Scarf', type: null, colour: 'UNKNOWN', pattern: 'STRIPED', fabric: 'UNKNOWN',
    seasons: ['WINTER'], formality: 'CASUAL',
  },
  doubts: [
    { key: 'type', raw: 'jumpsuit', why: 'UNREADABLE' },
    { key: 'colour', raw: 'blueish ?', why: 'UNREADABLE' },
    { key: 'fabric', raw: 'wool | silk', why: 'CONFLICTING' },
  ],
};
const EMPTY = {
  draft: {
    name: null, type: null, colour: 'UNKNOWN', pattern: 'UNKNOWN', fabric: 'UNKNOWN', seasons: [], formality: null,
  },
  doubts: KEYS.map((key) => ({ key, raw: '', why: 'MISSING' })),
};

test('parseCard sends POST /cards/parse with the answer and reads the draft', async () => {
  const { fn, calls } = fakeFetch(200, CLEAN);
  const result = await parseCard('http://srv/', 'type: coat\n', fn);
  assert.equal(calls.length, 1);
  assert.equal(calls[0].url, 'http://srv/cards/parse');
  assert.equal(calls[0].init.method, 'POST');
  assert.deepEqual(JSON.parse(calls[0].init.body), { answer: 'type: coat\n' });
  assert.deepEqual(result, CLEAN);
});

test('parseCard passes the server error on as an ApiError', async () => {
  const { fn } = fakeFetch(400, { code: 'BAD_REQUEST', message: 'answer is missing' });
  await assert.rejects(parseCard('http://srv', '', fn), (e) => e.status === 400 && e.code === 'BAD_REQUEST');
});

test('parseCard refuses a body the contract does not allow', async () => {
  const broken = [
    [{ ...CLEAN, draft: { ...CLEAN.draft, colour: null } }, /'colour'/],
    [{ ...CLEAN, draft: { ...CLEAN.draft, name: 5 } }, /'name'/],
    [{ ...CLEAN, draft: { ...CLEAN.draft, seasons: null } }, /'seasons'/],
    [{ ...CLEAN, draft: { ...CLEAN.draft, formality: undefined } }, /'formality'/],
    [{ draft: CLEAN.draft }, /doubts/],
    [{ doubts: [] }, /draft/],
    [{ ...CLEAN, doubts: [{ key: 'size', raw: 'M', why: 'MISSING' }] }, /unknown key 'size'/],
    [{ ...CLEAN, doubts: [{ key: 'name', raw: '', why: 'GUESSED' }] }, /unknown why 'GUESSED'/],
    [{ ...CLEAN, doubts: [{ key: 'name', raw: 1, why: 'MISSING' }] }, /'raw'/],
    [[], /expected an object/],
  ];
  for (const [body, message] of broken) {
    const { fn } = fakeFetch(200, body);
    await assert.rejects(parseCard('http://srv', 'x', fn), message);
  }
});

test('a doubt with raw null is allowed by the contract', () => {
  const result = parseParsedCard({ ...EMPTY, doubts: [{ key: 'name', raw: null, why: 'MISSING' }] });
  assert.equal(result.doubts[0].raw, null);
});

test('a clean draft: one row per key in the order of docs/cards.md, every value in Russian, no doubts', () => {
  assert.deepEqual(draftRows(CLEAN), [
    { key: 'name', title: 'Название', value: 'Wool coat', doubt: null },
    { key: 'type', title: 'Вид', value: 'верхняя одежда', doubt: null },
    { key: 'colour', title: 'Цвет', value: 'тёмно-синий', doubt: null },
    { key: 'pattern', title: 'Узор', value: 'однотонный', doubt: null },
    { key: 'fabric', title: 'Ткань', value: 'шерсть', doubt: null },
    { key: 'seasons', title: 'Сезоны', value: 'зима, осень', doubt: null },
    { key: 'formality', title: 'Строгость', value: 'смарт-кэжуал', doubt: null },
  ]);
  assert.deepEqual(unknownKeys(CLEAN), []);
});

test('a garbled draft: unknown values are null and each doubt is worded with what the answer gave', () => {
  const rows = draftRows(GARBLED);
  assert.deepEqual(rows.map((r) => r.key), KEYS);
  const byKey = Object.fromEntries(rows.map((r) => [r.key, r]));
  assert.deepEqual(byKey.type, { key: 'type', title: 'Вид', value: null, doubt: 'не разобрать: „jumpsuit“' });
  assert.deepEqual(byKey.colour, { key: 'colour', title: 'Цвет', value: null, doubt: 'не разобрать: „blueish ?“' });
  assert.deepEqual(byKey.fabric, {
    key: 'fabric', title: 'Ткань', value: null, doubt: 'несколько значений: „wool | silk“',
  });
  assert.equal(byKey.pattern.value, 'в полоску');
  assert.equal(byKey.seasons.value, 'зима');
  assert.equal(byKey.formality.value, 'повседневный');
  assert.deepEqual(unknownKeys(GARBLED), ['type', 'colour', 'fabric']);
});

test('the empty answer: every row unknown, every doubt asks to fill it in', () => {
  const rows = draftRows(EMPTY);
  assert.deepEqual(rows.map((r) => r.key), KEYS);
  for (const r of rows) {
    assert.equal(r.value, null, r.key);
    assert.equal(r.doubt, 'нет в ответе — заполните', r.key);
  }
  assert.deepEqual(unknownKeys(EMPTY), KEYS);
});

test('every key has a title and every doubt kind a sentence', () => {
  assert.deepEqual(Object.keys(CARD_KEY_TITLE), KEYS);
  for (const k of KEYS) assert.match(CARD_KEY_TITLE[k], /^[А-ЯЁ][а-яё]+$/);
  assert.deepEqual(Object.keys(DOUBT_TEXT).sort(), ['CONFLICTING', 'MISSING', 'UNREADABLE']);
  assert.equal(DOUBT_TEXT.UNREADABLE(''), 'не разобрать: „“');
});

test('the client words the server answer and decides nothing: a key with no doubt keeps its value as sent', () => {
  // A doubt the server sends for a key it still gave a value is shown as sent; the client does not drop either.
  const odd = { draft: CLEAN.draft, doubts: [{ key: 'colour', raw: 'navy | blue', why: 'CONFLICTING' }] };
  const colour = draftRows(odd).find((r) => r.key === 'colour');
  assert.equal(colour.value, 'тёмно-синий');
  assert.equal(colour.doubt, 'несколько значений: „navy | blue“');
  assert.deepEqual(unknownKeys(odd), []);
});
