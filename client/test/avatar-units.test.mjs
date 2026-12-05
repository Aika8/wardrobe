import { test } from 'node:test';
import assert from 'node:assert/strict';
import { INVENTED_FIGURE, measureRows } from '../src/avatar/outfit.ts';

const value = (rows, label) => rows.find((r) => r.label === label)?.value;

test('a half centimetre a person typed is shown, not rounded away', () => {
  const rows = measureRows({ ...INVENTED_FIGURE, height: 1655, waist: 705 });
  assert.equal(value(rows, 'Рост'), '165,5 см');
  assert.equal(value(rows, 'Талия'), '70,5 см');
});

test('whole centimetres are shown without a trailing «,0»', () => {
  const rows = measureRows({ ...INVENTED_FIGURE, height: 1650 });
  assert.equal(value(rows, 'Рост'), '165 см');
  assert.equal(value(rows, 'Грудь'), '88 см');
});

test('every row of the invented figure is shown in centimetres', () => {
  assert.deepEqual(
    measureRows(INVENTED_FIGURE).map((r) => r.value),
    ['168 см', '38 см', '88 см', '70 см', '96 см', '58 см', '78 см'],
  );
});
