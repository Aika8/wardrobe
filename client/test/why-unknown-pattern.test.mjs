import { test } from 'node:test';
import assert from 'node:assert/strict';
import { whyText } from '../src/why.ts';

const item = (id, name, over = {}) => ({
  id, name, type: 'TOP', colour: 'BLACK', pattern: 'PLAIN', fabric: 'COTTON', seasons: ['WINTER'],
  formality: 'CASUAL', status: 'CLEAN', next: [], ...over,
});
const byId = (...items) => new Map(items.map((i) => [i.id, i]));
const line = (goes = false) => ({ rule: 'PATTERN', goes, code: 'TWO_PATTERNS', items: ['dress', 'scarf'], reason: 'r' });

test('TWO_PATTERNS with one item of unknown pattern names that item', () => {
  const items = byId(item('dress', 'Синее платье', { pattern: 'UNKNOWN' }), item('scarf', 'Шарф', { pattern: 'PRINTED' }));
  const w = whyText(line(), items);
  assert.equal(w.text, 'Синее платье и Шарф: у вещи «Синее платье» не указан узор, поручиться нельзя');
  assert.equal(w.mark, '✗');
  assert.equal(w.title, 'Узор');
});

test('TWO_PATTERNS with both patterns unknown says so for both', () => {
  const items = byId(item('dress', 'Синее платье', { pattern: 'UNKNOWN' }), item('scarf', 'Шарф', { pattern: 'UNKNOWN' }));
  assert.equal(whyText(line(), items).text, 'Синее платье и Шарф: у обеих вещей не указан узор, поручиться нельзя');
});

test('TWO_PATTERNS with known patterns keeps today\'s text', () => {
  const items = byId(item('dress', 'Синее платье', { pattern: 'STRIPED' }), item('scarf', 'Шарф', { pattern: 'PRINTED' }));
  const text = whyText(line(), items).text;
  assert.match(text, /^Синее платье \(.+\) и Шарф \(.+\) — два узора спорят$/);
  assert.doesNotMatch(text, /не указан/);
});

test('TWO_PATTERNS with items the client does not know keeps today\'s text', () => {
  const text = whyText(line(), new Map()).text;
  assert.equal(text, 'dress (не известно) и scarf (не известно) — два узора спорят');
});

test('the mark stays the server\'s goes', () => {
  const items = byId(item('dress', 'Синее платье', { pattern: 'UNKNOWN' }), item('scarf', 'Шарф', { pattern: 'PRINTED' }));
  assert.equal(whyText(line(true), items).mark, '✓');
});
