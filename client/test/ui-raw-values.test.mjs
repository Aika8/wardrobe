// DESIGN.md: «Every size, gap, radius and colour in a screen is a token. Positions and sizes of drawings on a canvas
// are not.» ADR-0004 makes that a check: no colour literal and no number for a font size, padding, margin, gap,
// radius or border width in screens and components; tokens.ts (src/ui/tokens.ts) is the one place of the values.
// Drawing sizes (width, height, top, left …) stay free.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readdirSync, readFileSync } from 'node:fs';

const FILES = [
  'App.tsx',
  ...['src/screens', 'src/ui', 'src/avatar'].flatMap((d) =>
    readdirSync(new URL(`../${d}/`, import.meta.url))
      .filter((f) => f.endsWith('.tsx'))
      .map((f) => `${d}/${f}`),
  ),
];

const COLOUR = /#[0-9a-fA-F]{3,8}\b|\brgba?\(/;
const TOKEN_PROP = /\b(fontSize|lineHeight|padding\w*|margin\w*|gap|rowGap|columnGap|borderRadius|border\w*Width)\s*:\s*-?[1-9]\d*(\.\d+)?\b/;

function offences(text) {
  const found = [];
  text.split('\n').forEach((line, i) => {
    const code = line.replace(/\/\/.*$/, '');
    if (COLOUR.test(code) || TOKEN_PROP.test(code)) found.push(`${i + 1}: ${line.trim()}`);
  });
  return found;
}

test('the check sees what it is meant to see', () => {
  assert.equal(offences("  error: { color: '#b00020' },").length, 1);
  assert.equal(offences('  title: { fontSize: 24 },').length, 1);
  assert.equal(offences('  x: { paddingVertical: 10, marginBottom: -4 },').length, 1);
  assert.equal(offences("  s: { boxShadow: 'rgba(0,0,0,.1)' },").length, 1);
  assert.equal(offences('  ok: { margin: 0, width: 18, top: -9, fontSize: tokens.font.size.md },').length, 0);
  assert.equal(offences('  // a comment may say #fff or fontSize: 12').length, 0);
});

test('screens and components take colours and spacing from tokens only', () => {
  const all = FILES.flatMap((f) => offences(readFileSync(new URL(`../${f}`, import.meta.url), 'utf8')).map((o) => `${f}:${o}`));
  assert.deepEqual(all, [], 'use tokens (src/ui/tokens.ts) instead of these literals');
});
