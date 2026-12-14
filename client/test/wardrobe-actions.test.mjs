import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { ROUND_ACTIONS } from '../src/wardrobe.ts';

// routes.tsx imports React components, which Node cannot load: its keys are read from the text.
const routes = readFileSync(new URL('../src/screens/routes.tsx', import.meta.url), 'utf8');
const table = routes.slice(routes.indexOf('export const ROUTES'), routes.indexOf('};', routes.indexOf('export const ROUTES')));
const keys = [...table.matchAll(/^\s*'?([\w-]+)'?\s*:/gm)].map((m) => m[1]);

test('the wardrobe has four round actions in mockup order', () => {
  assert.deepEqual(ROUND_ACTIONS.map((a) => a.label), ['Носка', 'Хочу', 'Поездка', 'Нужно ли?']);
});

test('every round action opens a route; «Хочу» opens «Нужно ли?»', () => {
  assert.deepEqual(ROUND_ACTIONS.map((a) => a.route), ['wear', 'buy', 'trip', 'buy']);
  for (const a of ROUND_ACTIONS) assert.ok(a.route.length > 0, a.label);
});

test('every round action route is registered in routes.tsx', () => {
  assert.ok(keys.includes('wardrobe'), 'the route table was read');
  for (const a of ROUND_ACTIONS) assert.ok(keys.includes(a.route), `${a.label} → ${a.route}`);
});
