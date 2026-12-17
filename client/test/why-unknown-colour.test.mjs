import { test } from 'node:test';
import assert from 'node:assert/strict';
import { whyText } from '../src/why.ts';

const item = (id, name, over = {}) => ({
  id, name, type: 'TOP', colour: 'BLACK', pattern: 'PLAIN', fabric: 'COTTON', seasons: ['WINTER'],
  formality: 'CASUAL', status: 'CLEAN', next: [], ...over,
});
const byId = (...items) => new Map(items.map((i) => [i.id, i]));
const line = (goes = true, items = ['shirt', 'jeans']) =>
  ({ rule: 'COLOUR', goes, code: 'UNKNOWN_COLOUR', items, reason: 'r' });
const shirt = (colour = 'UNKNOWN') => item('shirt', 'Рубашка', { colour });
const jeans = (colour = 'BLUE') => item('jeans', 'Джинсы', { colour });
const TODAY = 'у одной из вещей не указан цвет, поручиться нельзя';

test('the one item with an unknown colour is named', () => {
  const w = whyText(line(), byId(shirt(), jeans()));
  assert.equal(w.text, 'Рубашка и Джинсы: у вещи «Рубашка» не указан цвет, поручиться нельзя');
});

test('the unknown one is named whichever position it has', () => {
  const w = whyText(line(), byId(shirt('WHITE'), jeans('UNKNOWN')));
  assert.equal(w.text, 'Рубашка и Джинсы: у вещи «Джинсы» не указан цвет, поручиться нельзя');
});

test('both unknown: both items are meant', () => {
  const w = whyText(line(), byId(shirt(), jeans('UNKNOWN')));
  assert.equal(w.text, 'Рубашка и Джинсы: у обеих вещей не указан цвет, поручиться нельзя');
});

test('the client knows neither item: today\'s text, with the ids', () => {
  const w = whyText(line(), byId());
  assert.equal(w.text, `shirt и jeans: ${TODAY}`);
});

test('neither known item is UNKNOWN: today\'s text', () => {
  const w = whyText(line(), byId(shirt('WHITE'), jeans()));
  assert.equal(w.text, `Рубашка и Джинсы: ${TODAY}`);
});

test('only the known item is named when the other is not known to the client', () => {
  const w = whyText(line(), byId(shirt()));
  assert.equal(w.text, 'Рубашка и jeans: у вещи «Рубашка» не указан цвет, поручиться нельзя');
});

test('the mark stays the server\'s goes', () => {
  assert.equal(whyText(line(true), byId(shirt(), jeans())).mark, '✓');
  assert.equal(whyText(line(false), byId(shirt(), jeans())).mark, '✗');
});
