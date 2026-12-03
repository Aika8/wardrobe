import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { MAX_MM, cmTextToMm, diffText, mmToCmText } from '../src/units.ts';

test('millimetres as centimetre text', () => {
  assert.equal(mmToCmText(1650), '165');
  assert.equal(mmToCmText(1655), '165,5');
  assert.equal(mmToCmText(5), '0,5');
  assert.equal(mmToCmText(0), '0');
  assert.equal(mmToCmText(10), '1');
  assert.equal(mmToCmText(3000), '300');
  assert.equal(mmToCmText(-20), '−2');
  assert.equal(mmToCmText(-5), '−0,5');
  assert.equal(mmToCmText(-1655), '−165,5');
});

test('a non-integer millimetre value throws', () => {
  for (const bad of [1.5, 0.1, -2.5, Number.NaN, Number.POSITIVE_INFINITY, Number.NEGATIVE_INFINITY]) {
    assert.throws(() => mmToCmText(bad), RangeError, `mmToCmText(${bad})`);
    assert.throws(() => diffText(bad), RangeError, `diffText(${bad})`);
  }
});

test('accepted centimetre texts', () => {
  const cases = [
    ['165', 1650], ['165,5', 1655], ['165.5', 1655], ['  165  ', 1650], ['165 см', 1650], ['165см', 1650],
    ['165,5 см', 1655], ['165 cm', 1650], ['165.5cm', 1655], ['165 СМ', 1650], ['165 CM', 1650], ['0', 0],
    ['0,5', 5], ['300', 3000], ['300,0', 3000], ['0300', 3000], ['\t42,1 см\n', 421],
  ];
  for (const [text, mm] of cases) assert.equal(cmTextToMm(text), mm, JSON.stringify(text));
});

test('refused centimetre texts', () => {
  const refused = [
    '', '   ', 'см', 'abc', '165abc', 'сто', '16a5', '165 мм', '165 inches',
    '165,5,5', '165.5.5', '165,.5', '1,65,5',
    '165,55', '165.55', '0,05',
    '-2', '−2', '-0,5', '+2',
    '300,1', '301', '3001', '99999999999999999999',
    '165,', ',5', '.5', '165 ,5', '1 65', 'см 165',
  ];
  for (const text of refused) assert.equal(cmTextToMm(text), null, JSON.stringify(text));
});

test('every millimetre from 0 to 3000 survives the round trip', () => {
  for (let mm = 0; mm <= MAX_MM; mm += 1) {
    assert.equal(cmTextToMm(mmToCmText(mm)), mm, `mm=${mm}`);
  }
});

test('differences for fit notes use the absolute value', () => {
  assert.equal(diffText(20), 'на 2 см');
  assert.equal(diffText(-20), 'на 2 см');
  assert.equal(diffText(5), 'на 0,5 см');
  assert.equal(diffText(-5), 'на 0,5 см');
  assert.equal(diffText(0), 'на 0 см');
});

test('units.ts does no floating-point rounding', () => {
  const source = readFileSync(new URL('../src/units.ts', import.meta.url), 'utf8');
  for (const banned of ['parseFloat', 'toFixed', 'Math.round']) {
    assert.ok(!source.includes(banned), `units.ts must not use ${banned}`);
  }
});
