// ADR-0004: the component catalogue (`#/sheet`, src/screens/Sheet.tsx) shows every component of the UI kit, so an
// agent sees what exists and reuses it, and scripts/look.mjs shoots each one. A new component without a catalogue
// entry fails here. Node cannot import .tsx, so the sources are read as text.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readdirSync, readFileSync } from 'node:fs';

const src = (p) => readFileSync(new URL(`../src/${p}`, import.meta.url), 'utf8');

/** Components that cannot stand alone in the catalogue, and why. */
const NOT_IN_CATALOGUE = {
  Screen: 'the frame every screen already sits in',
  FittedDoll: 'needs the server answer of POST /avatar/dress; PaperDoll is its catalogue entry',
};

function components() {
  const found = [];
  for (const dir of ['ui', 'avatar']) {
    for (const f of readdirSync(new URL(`../src/${dir}/`, import.meta.url)).filter((f) => f.endsWith('.tsx'))) {
      for (const m of src(`${dir}/${f}`).matchAll(/^export function ([A-Z]\w*)/gm)) found.push(m[1]);
    }
  }
  return found;
}

function entryNames() {
  return [...src('screens/Sheet.tsx').matchAll(/\{ name: '([^']+)'|\n\s+name: '([^']+)'/g)].map((m) => m[1] ?? m[2]);
}

test('every component of the UI kit has an entry in the catalogue (or a reason why not)', () => {
  const names = entryNames();
  // 'PaperCard + Tape' shows both PaperCard and Tape.
  const shown = new Set(names.flatMap((n) => n.split(' + ').map((p) => p.split(' ')[0])));
  const missing = components().filter((c) => !shown.has(c) && !(c in NOT_IN_CATALOGUE));
  assert.deepEqual(missing, [], `add an entry to SHEET in src/screens/Sheet.tsx for: ${missing.join(', ')}`);
});

test('catalogue entry names are unique, so each one gets its own screenshot', () => {
  const names = entryNames();
  assert.ok(names.length >= 10, `found only ${names.length} entries; did the SHEET format change?`);
  assert.equal(new Set(names).size, names.length);
});

test('the reasons list names only components that exist', () => {
  const all = new Set(components());
  for (const c of Object.keys(NOT_IN_CATALOGUE)) assert.ok(all.has(c), c);
});
