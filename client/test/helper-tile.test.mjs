import { test } from 'node:test';
import assert from 'node:assert/strict';
import { counterText, splitLabel } from '../src/ui/helperTile.ts';

test('the four mockup labels break as in the mockup', () => {
  assert.deepEqual(splitLabel('Собрать образ'), ['Собрать', 'образ']);
  assert.deepEqual(splitLabel('Что с чем носить'), ['Что с чем', 'носить']);
  assert.deepEqual(splitLabel('Сборы в поездку'), ['Сборы', 'в поездку']);
  assert.deepEqual(splitLabel('Сейчас в стирке'), ['Сейчас', 'в стирке']);
});

test('an explicit line break wins over the middle', () => {
  assert.deepEqual(splitLabel('Что\nс чем носить'), ['Что', 'с чем носить']);
  assert.deepEqual(splitLabel('Сборы в\nпоездку'), ['Сборы в', 'поездку']);
  assert.deepEqual(splitLabel('Один\nдва\nтри'), ['Один', 'два три']);
  assert.deepEqual(splitLabel('Носка\n'), ['Носка']);
});

test('one word is one line', () => {
  assert.deepEqual(splitLabel('Носка'), ['Носка']);
  assert.deepEqual(splitLabel('  Носка  '), ['Носка']);
});

test('the break goes at the space nearest the middle', () => {
  assert.deepEqual(splitLabel('аа ббб вввввввв'), ['аа ббб', 'вввввввв']);
  assert.deepEqual(splitLabel('ааааааааа бб ввв'), ['ааааааааа', 'бб ввв']);
  assert.deepEqual(splitLabel('аа  бб'), ['аа', 'бб']);
});

test('only one-letter words: the middle still decides', () => {
  assert.deepEqual(splitLabel('а б в'), ['а', 'б в']);
});

test('an empty label throws', () => {
  assert.throws(() => splitLabel(''), RangeError);
  assert.throws(() => splitLabel('   '), RangeError);
  assert.throws(() => splitLabel('\n'), RangeError);
});

test('no pill for no count and for zero', () => {
  assert.equal(counterText(undefined), null);
  assert.equal(counterText(0), null);
});

test('the counter is the number, and 99+ above 99', () => {
  assert.equal(counterText(1), '1');
  assert.equal(counterText(3), '3');
  assert.equal(counterText(99), '99');
  assert.equal(counterText(100), '99+');
  assert.equal(counterText(12345), '99+');
});

test('a negative or fractional counter throws', () => {
  assert.throws(() => counterText(-1), RangeError);
  assert.throws(() => counterText(2.5), RangeError);
  assert.throws(() => counterText(Number.NaN), RangeError);
  assert.throws(() => counterText(Number.POSITIVE_INFINITY), RangeError);
});
