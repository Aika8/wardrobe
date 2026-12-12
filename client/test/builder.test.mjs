// WR-144: the outfit builder's pure logic — choosing, the fit request, "the newest reply wins" and the reason lines.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { ApiError } from '../src/api/http.ts';
import {
  chosenItems,
  failureText,
  fitLines,
  fitRequest,
  latest,
  NOTHING_CHOSEN,
  startChosen,
  todayIso,
  toggle,
} from '../src/builder.ts';

const item = (id, name, extra = {}) => ({
  id, name, type: 'TOP', colour: 'WHITE', pattern: 'PLAIN', fabric: 'COTTON', seasons: ['WINTER'],
  formality: 'CASUAL', status: 'CLEAN', wearable: true, ...extra,
});
const shirt = item('white-shirt', 'Белая рубашка');
const jeans = item('blue-jeans', 'Голубые джинсы', { type: 'BOTTOM', colour: 'BLUE', status: 'IN_WASH', wearable: false });
const ITEMS = [shirt, jeans];
const COLD = { celsius: 0, rain: false, snow: false };

test('toggle adds at the end and removes, keeping order', () => {
  assert.deepEqual(toggle([], 'a'), ['a']);
  assert.deepEqual(toggle(['a'], 'b'), ['a', 'b']);
  assert.deepEqual(toggle(['a', 'b', 'c'], 'b'), ['a', 'c']);
  assert.deepEqual(toggle(['a', 'c'], 'b'), ['a', 'c', 'b']);
});

test('toggle keeps an id once and never changes its input', () => {
  const input = ['a', 'b', 'a'];
  assert.deepEqual(toggle(input, 'c'), ['a', 'b', 'c']);
  assert.deepEqual(toggle(input, 'a'), ['b']);
  assert.deepEqual(input, ['a', 'b', 'a']);
});

test('toggle never refuses an item: a dirty one is chosen like any other', () => {
  assert.deepEqual(toggle(['white-shirt'], 'blue-jeans'), ['white-shirt', 'blue-jeans']);
});

test('startChosen takes the route item when the wardrobe has it, else nothing', () => {
  assert.deepEqual(startChosen('blue-jeans', ITEMS), ['blue-jeans']);
  assert.deepEqual(startChosen('no-such-item', ITEMS), []);
  assert.deepEqual(startChosen(undefined, ITEMS), []);
});

test('fitRequest is null when nothing is chosen', () => {
  assert.equal(fitRequest([], COLD), null);
});

test('fitRequest sends the chosen ids in order and the weather', () => {
  const chosen = ['blue-jeans', 'white-shirt'];
  const weather = { celsius: -10, rain: true, snow: true };
  const body = fitRequest(chosen, weather);
  assert.deepEqual(body, { items: ['blue-jeans', 'white-shirt'], weather: { celsius: -10, rain: true, snow: true } });
  assert.notEqual(body.items, chosen);
  assert.equal('occasion' in body, false);
});

test('latest: only the newest request counts, an older reply that arrives late is ignored', () => {
  const seq = { n: 0 };
  const first = latest(seq);
  assert.equal(first(), true);
  const second = latest(seq);
  assert.equal(first(), false);
  assert.equal(second(), true);
  const other = { n: 0 };
  const elsewhere = latest(other);
  assert.equal(second(), true, 'another counter does not touch this one');
  assert.equal(elsewhere(), true);
});

test('chosenItems keeps the chosen order and leaves out an unknown id', () => {
  assert.deepEqual(chosenItems(['blue-jeans', 'gone', 'white-shirt'], ITEMS).map((i) => i.id), ['blue-jeans', 'white-shirt']);
  assert.deepEqual(chosenItems([], ITEMS), []);
});

test('fitLines: why lines first, worded by whyText; then only the ✗ checks, worded by checkText', () => {
  const answer = {
    ok: false,
    why: [
      { rule: 'FORMALITY', goes: true, code: 'CLOSE_ENOUGH', items: ['white-shirt', 'blue-jeans'], reason: 'x' },
      { rule: 'CLEAN', goes: false, code: 'NOT_CLEAN', items: ['blue-jeans'], reason: 'x' },
    ],
    checks: [
      { check: 'COMPLETE', goes: false, code: 'MISSING_SHOES', items: [], reason: 'x' },
      { check: 'SEASON', goes: true, code: 'SEASON_FITS', items: [], reason: 'x' },
      { check: 'PREFILTER', goes: false, code: 'NOT_CLEAN', items: ['blue-jeans'], reason: 'x' },
    ],
  };
  const { why, failed } = fitLines(answer, ITEMS);
  assert.deepEqual(why, [
    { rule: 'Строгость', fits: true, reason: 'Белая рубашка и Голубые джинсы близки по строгости' },
    { rule: 'Чистота', fits: false, reason: 'Не готово: Голубые джинсы — в стирке' },
  ]);
  assert.deepEqual(failed, [
    { rule: 'Комплект', fits: false, reason: 'не хватает обуви' },
    { rule: 'Отбор', fits: false, reason: 'сейчас не чистое: Голубые джинсы' },
  ]);
});

test('fitLines: an answer with every check passed has no ✗ lines', () => {
  const answer = { ok: true, why: [], checks: [{ check: 'COMPLETE', goes: true, code: 'COMPLETE', items: [], reason: 'x' }] };
  assert.deepEqual(fitLines(answer, ITEMS), { why: [], failed: [] });
});

test('the line shown while nothing is chosen', () => {
  assert.equal(NOTHING_CHOSEN, 'Выберите вещи снизу');
});

test('todayIso is the device day', () => {
  assert.equal(todayIso(new Date(2026, 11, 12, 23, 59)), '2026-12-12');
  assert.equal(todayIso(new Date(2027, 0, 1, 0, 0)), '2027-01-01');
});

test('failureText: the title by code and the server message; any other error, its message', () => {
  assert.equal(failureText(new ApiError(400, 'BAD_REQUEST', 'items must not be empty')), 'Сервер не понял запрос: items must not be empty');
  assert.equal(failureText(new Error('boom')), 'boom');
  assert.equal(failureText('plain'), 'plain');
});
