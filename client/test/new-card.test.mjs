import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';

const source = readFileSync(new URL('../src/ui/NewCard.tsx', import.meta.url), 'utf8');
const code = source.split('\n').filter((line) => !line.trim().startsWith('//')).join('\n');

test('NewCard takes its colours from the tokens', () => {
  assert.match(code, /from '\.\/tokens\.ts'/);
});

test('NewCard has no colour literal', () => {
  assert.doesNotMatch(code, /#[0-9a-fA-F]{3,8}\b/);
  assert.doesNotMatch(code, /rgba?\(/);
});
