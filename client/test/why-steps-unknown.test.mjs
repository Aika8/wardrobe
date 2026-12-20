import { test } from 'node:test';
import assert from 'node:assert/strict';
import { whyText } from '../src/why.ts';

const item = (id, name, over = {}) => ({
  id, name, type: 'TOP', colour: 'BLACK', pattern: 'PLAIN', fabric: 'COTTON', seasons: ['WINTER'],
  formality: 'CASUAL', status: 'CLEAN', next: [], ...over,
});
const byId = (...items) => new Map(items.map((i) => [i.id, i]));
const steps = (items, ids = ['x1', 'x2']) =>
  whyText({ rule: 'FORMALITY', goes: false, code: 'STEPS_APART', items: ids, reason: 'x' }, items).text;

test('STEPS_APART with both items unknown says «строгость не известна» for each', () => {
  assert.equal(
    steps(new Map()),
    'x1 — строгость не известна, x2 — строгость не известна: слишком далеко по строгости',
  );
});

test('STEPS_APART with one item unknown words the known one as today', () => {
  const items = byId(item('x1', 'А', { formality: 'SPORT' }));
  assert.equal(steps(items), 'А — спортивный стиль, x2 — строгость не известна: слишком далеко по строгости');
  const second = byId(item('x2', 'Б', { formality: 'FORMAL' }));
  assert.equal(steps(second), 'x1 — строгость не известна, Б — торжественный: слишком далеко по строгости');
});

test('STEPS_APART with both items known is as before', () => {
  const items = byId(item('a', 'А', { formality: 'SPORT' }), item('b', 'Б', { formality: 'FORMAL' }));
  assert.equal(steps(items, ['a', 'b']), 'А — спортивный стиль, Б — торжественный: слишком далеко по строгости');
});

test('STEPS_APART never reads «не известно стиль»', () => {
  assert.doesNotMatch(steps(new Map()), /не известно/);
});
