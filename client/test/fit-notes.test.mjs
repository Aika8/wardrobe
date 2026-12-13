// WR-150: the measurements and fit notes beside the doll (built by WR-027 in `src/avatar/outfit.ts`) are pinned
// against the contract: every fit-note kind of `api/openapi.yaml` has Russian words of its own, and every
// measurement of the request is shown in centimetres made by `mmToCmText` only.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { mmToCmText } from '../src/units.ts';
import { INVENTED_FIGURE, fitRows, measureRows, noteText } from '../src/avatar/outfit.ts';

const contract = readFileSync(new URL('../../api/openapi.yaml', import.meta.url), 'utf8');
const RUSSIAN = /[а-яё]/i;

/** The lines of one schema of `components.schemas`, read as text. */
function schemaLines(yaml, schema) {
  const lines = yaml.split('\n');
  const start = lines.indexOf(`    ${schema}:`, lines.indexOf('  schemas:'));
  assert.notEqual(start, -1, `the contract has a schema \`${schema}\``);
  let end = lines.length;
  for (let i = start + 1; i < lines.length; i++) {
    if (lines[i].trim() !== '' && /^ */.exec(lines[i])[0].length <= 4) { end = i; break; }
  }
  return lines.slice(start + 1, end);
}

/** The `enum: [...]` of one property of one schema. */
function propertyEnum(yaml, schema, property) {
  const line = schemaLines(yaml, schema).find((l) => l.trimStart().startsWith(`${property}:`));
  assert.ok(line, `\`${schema}.${property}\` is in the contract`);
  const m = /enum:\s*\[([^\]]*)\]/.exec(line);
  assert.ok(m, `\`${schema}.${property}\` has an enum written as [A, B, …]`);
  return m[1].split(',').map((v) => v.trim()).filter(Boolean);
}

/** The `required: [...]` of one schema. */
function required(yaml, schema) {
  const line = schemaLines(yaml, schema).find((l) => l.trimStart().startsWith('required:'));
  assert.ok(line, `\`${schema}\` lists its required fields`);
  return /\[([^\]]*)\]/.exec(line)[1].split(',').map((v) => v.trim()).filter(Boolean);
}

// The pairs the server emits (domain/avatar/Fit.java): a girth kind with a girth part, a length kind with its own.
const PARTS_OF = {
  TOO_TIGHT: ['CHEST', 'WAIST', 'HIPS'],
  TOO_LOOSE: ['CHEST', 'WAIST', 'HIPS'],
  SLEEVE_SHORT: ['SLEEVE'],
  SLEEVE_LONG: ['SLEEVE'],
  LEG_SHORT: ['INSEAM'],
  LEG_LONG: ['INSEAM'],
};

test('every fit-note kind of the contract has Russian words, never the raw fallback', () => {
  const kinds = propertyEnum(contract, 'FitNote', 'kind');
  const parts = propertyEnum(contract, 'FitNote', 'part');
  assert.deepEqual([...kinds].sort(), Object.keys(PARTS_OF).sort(), 'every kind of the contract is checked');
  assert.deepEqual([...new Set(Object.values(PARTS_OF).flat())].sort(), [...parts].sort(), 'every part is checked');
  for (const kind of kinds) {
    for (const part of PARTS_OF[kind]) {
      const text = noteText({ kind, part });
      assert.match(text, RUSSIAN, `${kind} ${part}`);
      assert.doesNotMatch(text, /[A-Z]{3,}/, `${kind} ${part} shows a contract code: «${text}»`);
    }
  }
});

test('a girth note names the girth it is about', () => {
  assert.equal(noteText({ kind: 'TOO_LOOSE', part: 'CHEST' }), 'в груди свободно');
  assert.equal(noteText({ kind: 'TOO_TIGHT', part: 'WAIST' }), 'в талии тесно');
  assert.equal(noteText({ kind: 'TOO_TIGHT', part: 'HIPS' }), 'в бёдрах тесно');
});

test('a garment line: none, one and three notes', () => {
  const items = [{ id: 'a', name: 'Рубашка' }];
  const row = (fit) => fitRows([{ itemId: 'a', type: 'TOP', fit }], items)[0];

  const none = row([]);
  assert.equal(none.ok, true);
  assert.equal(none.n, 1);
  assert.equal(none.name, 'Рубашка');

  const one = row([{ kind: 'SLEEVE_SHORT', part: 'SLEEVE' }]);
  assert.equal(one.ok, false);
  assert.equal(one.text, 'рукав короче');

  const three = row([
    { kind: 'TOO_TIGHT', part: 'CHEST' },
    { kind: 'TOO_LOOSE', part: 'WAIST' },
    { kind: 'SLEEVE_LONG', part: 'SLEEVE' },
  ]);
  assert.equal(three.ok, false);
  assert.equal(three.text, 'в груди тесно, в талии свободно, рукав длиннее');
});

test('the measurement rows cover every measurement field of the request, in centimetres from mmToCmText', () => {
  const fields = required(contract, 'Measurements');
  const LABEL = { height: 'Рост', shoulders: 'Плечи', chest: 'Грудь', waist: 'Талия', hips: 'Бёдра', arm: 'Рука', inseam: 'Шаг' };
  assert.deepEqual([...fields].sort(), Object.keys(LABEL).sort(), 'every request field has a row name');

  // Distinct odd millimetres per field, so a swapped or rounded row cannot pass.
  const figure = { height: 1655, shoulders: 383, chest: 887, waist: 705, hips: 961, arm: 582, inseam: 779 };
  const rows = measureRows(figure);
  assert.deepEqual(rows.map((r) => r.label), Object.values(LABEL), 'the mockup\'s order');
  for (const f of fields) {
    const r = rows.find((x) => x.label === LABEL[f]);
    assert.equal(r.value, `${mmToCmText(figure[f])} см`, f);
  }
  assert.equal(measureRows(INVENTED_FIGURE)[0].value, '168 см');
});

test('outfit.ts makes no centimetres of its own', () => {
  const src = readFileSync(new URL('../src/avatar/outfit.ts', import.meta.url), 'utf8');
  assert.doesNotMatch(src, /\/\s*10\b|\*\s*0?\.1\b|toFixed/, 'centimetres come only from mmToCmText');
});
