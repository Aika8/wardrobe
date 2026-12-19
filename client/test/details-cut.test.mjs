import { test } from 'node:test';
import assert from 'node:assert/strict';
import { describeItem } from '../src/details.ts';
import { CUT_LABEL } from '../src/labels.ts';

const item = (over = {}) => ({
  id: 'tee-1', name: 'Полосатая футболка', type: 'TOP', colour: 'NAVY', pattern: 'STRIPED', fabric: 'COTTON',
  seasons: ['SUMMER'], formality: 'CASUAL', status: 'CLEAN', cut: 'TEE', ...over,
});

const labels = (rows) => rows.map((r) => r.label);

test('a known cut gives a «Крой» row right after «Тип»', () => {
  const rows = describeItem(item());
  assert.deepEqual(labels(rows), ['Тип', 'Крой', 'Цвет', 'Узор', 'Ткань', 'Сезоны', 'Стиль']);
  assert.deepEqual(rows[1], { label: 'Крой', value: 'футболка' });
});

test('every known cut gets its word from CUT_LABEL', () => {
  assert.equal(describeItem(item({ cut: 'SHIRT' }))[1].value, 'рубашка');
  assert.equal(describeItem(item({ cut: 'KNIT' }))[1].value, 'вязаный верх');
  for (const [k, v] of Object.entries(CUT_LABEL)) {
    if (k === 'UNKNOWN') continue;
    assert.deepEqual(describeItem(item({ cut: k }))[1], { label: 'Крой', value: v });
  }
});

test('an unknown, empty or absent cut gives no «Крой» row: the six rows as before', () => {
  const six = ['Тип', 'Цвет', 'Узор', 'Ткань', 'Сезоны', 'Стиль'];
  assert.deepEqual(labels(describeItem(item({ cut: 'UNKNOWN' }))), six);
  assert.deepEqual(labels(describeItem(item({ cut: '' }))), six);
  const { cut, ...noCut } = item();
  assert.deepEqual(labels(describeItem(noCut)), six);
});

test('a cut the table lacks is shown as it came, never guessed', () => {
  assert.deepEqual(describeItem(item({ cut: 'POLO' }))[1], { label: 'Крой', value: 'POLO' });
});
