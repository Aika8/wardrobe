import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { ICONS } from '../src/ui/icons.ts';

const source = readFileSync(new URL('../src/ui/RoundAction.tsx', import.meta.url), 'utf8');
const code = source.split('\n').filter((line) => !line.trim().startsWith('//')).join('\n');

test('RoundAction takes its colours from the tokens', () => {
  assert.match(code, /from '\.\/tokens\.ts'/);
});

test('RoundAction has no colour literal', () => {
  assert.doesNotMatch(code, /#[0-9a-fA-F]{3,8}\b/);
  assert.doesNotMatch(code, /rgba?\(/);
});

test('every RoundAction icon in the catalogue is a known icon', () => {
  const sheet = readFileSync(new URL('../src/screens/Sheet.tsx', import.meta.url), 'utf8');
  const used = [...sheet.matchAll(/<RoundAction\b[^>]*\bicon="([^"]+)"/g)].map((m) => m[1]);
  assert.ok(used.length >= 4, `found only ${used.length} RoundAction entries in SHEET`);
  const unknown = used.filter((name) => !Object.hasOwn(ICONS, name));
  assert.deepEqual(unknown, [], `unknown icons: ${unknown.join(', ')}`);
});
