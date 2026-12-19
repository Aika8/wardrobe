// ADR-0004 (b): no colour literal and no number for a font size, padding, margin, gap, radius or border width in
// src/screens/, src/ui/, src/avatar/. ui-raw-values.test.mjs reads only the .tsx files; this one reads the .ts files
// (stripe colours in garments.ts, status.ts, fit.ts, loadItems.ts …) with the same two regexes.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readdirSync, readFileSync } from 'node:fs';

const SKIP = new Set([
  'src/ui/tokens.ts', // the one place of the values
  'src/ui/garments.data.ts', // generated drawing data (canvas positions and sizes), not a screen's style
]);

const FILES = ['src/screens', 'src/ui', 'src/avatar']
  .flatMap((d) =>
    readdirSync(new URL(`../${d}/`, import.meta.url))
      .filter((f) => f.endsWith('.ts') && !f.endsWith('.d.ts'))
      .map((f) => `${d}/${f}`),
  )
  .filter((f) => !SKIP.has(f));

// The same two regexes as in ui-raw-values.test.mjs.
const COLOUR = /#[0-9a-fA-F]{3,8}\b|\brgba?\(/;
const TOKEN_PROP = /\b(fontSize|lineHeight|padding\w*|margin\w*|gap|rowGap|columnGap|borderRadius|border\w*Width)\s*:\s*-?[1-9]\d*(\.\d+)?\b/;

// .ts files carry long /** … */ doc comments that name colours and sizes in prose: a line inside a block comment
// (it starts with /*, * or */ after spaces) is not code.
const BLOCK_COMMENT_LINE = /^\s*(\/\*|\*)/;
// `rgba(${r},${g},${b},${a})` builds a colour from token values at run time; it is computed, not a literal.
const COMPUTED_RGBA = /\brgba?\(\$\{/g;

function offences(text) {
  const found = [];
  text.split('\n').forEach((line, i) => {
    if (BLOCK_COMMENT_LINE.test(line)) return;
    const code = line.replace(/\/\/.*$/, '').replace(COMPUTED_RGBA, '');
    if (COLOUR.test(code) || TOKEN_PROP.test(code)) found.push(`${i + 1}: ${line.trim()}`);
  });
  return found;
}

test('the check sees what it is meant to see in .ts text', () => {
  assert.equal(offences("export const ERROR = '#b00020';").length, 1);
  assert.equal(offences('  title: { fontSize: 12 },').length, 1);
  assert.equal(offences("  s: { boxShadow: 'rgba(0,0,0,.1)' },").length, 1);
  assert.equal(offences('  const c = `rgba(${r},${g},${b},${a})`;').length, 0);
  assert.equal(offences(' * the stripe is #b00020 with fontSize: 12').length, 0);
  assert.equal(offences('/** fontSize: 12 and #fff */').length, 0);
  assert.equal(offences('  */').length, 0);
  assert.equal(offences('  // a comment may say #fff or fontSize: 12').length, 0);
});

test('.ts files of screens and components take colours and spacing from tokens only', () => {
  assert.ok(FILES.length > 0, 'no .ts files found');
  const all = FILES.flatMap((f) =>
    offences(readFileSync(new URL(`../${f}`, import.meta.url), 'utf8')).map((o) => `${f}:${o}`),
  );
  assert.deepEqual(all, [], 'use tokens (src/ui/tokens.ts) instead of these literals');
});
