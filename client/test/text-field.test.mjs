import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { lengthNote } from '../src/ui/textField.ts';
import { GROUP_SEPARATOR as S } from '../src/ui/statTile.ts';

const text = (n) => 'а'.repeat(n);

test('no note while the text is short of 90 % of the limit', () => {
  assert.equal(lengthNote('', 10000), null);
  assert.equal(lengthNote(text(8900), 10000), null);
  assert.equal(lengthNote(text(8999), 10000), null);
});

test('from 90 % on, the note says how much is typed of how much fits, grouped by three', () => {
  assert.equal(lengthNote(text(9000), 10000), `9${S}000 / 10${S}000`);
  assert.equal(lengthNote(text(9500), 10000), `9${S}500 / 10${S}000`);
  assert.equal(lengthNote(text(10000), 10000), `10${S}000 / 10${S}000`);
});

test('90 % of a limit that is not a multiple of ten', () => {
  assert.equal(lengthNote(text(44), 50), null);
  assert.equal(lengthNote(text(45), 50), '45 / 50');
  assert.equal(lengthNote(text(8), 9), null);
  assert.equal(lengthNote(text(9), 9), '9 / 9');
});

test('no limit, no note', () => {
  assert.equal(lengthNote(''), null);
  assert.equal(lengthNote(text(20000)), null);
});

test('TextField takes its colours from the tokens, never from literals', () => {
  const source = readFileSync(new URL('../src/ui/TextField.tsx', import.meta.url), 'utf8');
  assert.doesNotMatch(source, /#[0-9a-fA-F]{3,8}\b/);
  assert.doesNotMatch(source, /rgba?\(/);
  assert.match(source, /from '\.\/tokens\.ts'/);
  assert.match(source, /from '\.\/textField\.ts'/);
});
