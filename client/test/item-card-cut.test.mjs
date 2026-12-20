import { test } from 'node:test';
import assert from 'node:assert/strict';
import { attributeChips } from '../src/itemCard.ts';
import { CUT_LABEL } from '../src/labels.ts';

const top = (over = {}) => ({
  type: 'TOP', fabric: 'COTTON', formality: 'CASUAL', seasons: ['SPRING', 'AUTUMN'], ...over,
});

const cap = (s) => s[0].toUpperCase() + s.slice(1);

test('attributeChips: a known cut is a capitalised chip right after the type', () => {
  const plain = attributeChips(top());
  const chips = attributeChips(top({ cut: 'TEE' }));
  assert.equal(chips[1], cap(CUT_LABEL.TEE));
  assert.deepEqual(chips, [plain[0], cap(CUT_LABEL.TEE), ...plain.slice(1)]);
});

test('attributeChips: every known cut of the table is shown by its word', () => {
  for (const [cut, word] of Object.entries(CUT_LABEL).filter(([c]) => c !== 'UNKNOWN')) {
    assert.equal(attributeChips(top({ cut }))[1], cap(word));
  }
});

test('attributeChips: an unknown, empty or absent cut leaves the chips as they were', () => {
  const plain = attributeChips(top());
  assert.equal(plain.length, 4);
  assert.deepEqual(attributeChips(top({ cut: 'UNKNOWN' })), plain);
  assert.deepEqual(attributeChips(top({ cut: '' })), plain);
  assert.deepEqual(attributeChips(top({ cut: undefined })), plain);
});

test('attributeChips: a cut the table lacks is shown as it came, capitalised like the other chips', () => {
  const chips = attributeChips(top({ cut: 'POLO' }));
  assert.equal(chips[1], 'POLO');
  assert.equal(chips.length, 5);
});
