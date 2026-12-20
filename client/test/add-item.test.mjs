import { test } from 'node:test';
import assert from 'node:assert/strict';
import { ApiError } from '../src/api/http.ts';
import { addBody, choices, fieldErrors, toggled } from '../src/addItem.ts';
import { ERROR_TITLES } from '../src/errors.ts';

const clean = {
  draft: {
    name: 'Белая рубашка',
    type: 'TOP',
    colour: 'WHITE',
    pattern: 'PLAIN',
    fabric: 'COTTON',
    seasons: ['SUMMER', 'SPRING'],
    formality: 'SMART_CASUAL',
  },
  doubts: [],
};

const empty = {
  draft: { name: null, type: null, colour: 'UNKNOWN', pattern: 'UNKNOWN', fabric: 'UNKNOWN', seasons: [], formality: null },
  doubts: [{ key: 'type', raw: null, why: 'MISSING' }],
};

test('a clean draft with no choices is sent as drafted', () => {
  assert.deepEqual(addBody(clean, {}), clean.draft);
});

test('a garbled draft corrected by the person: the choices win, the unknown untouched key is left out', () => {
  const garbled = {
    draft: { ...clean.draft, colour: 'UNKNOWN', type: null, fabric: 'UNKNOWN', formality: null },
    doubts: [
      { key: 'colour', raw: 'белый/серый', why: 'CONFLICTING' },
      { key: 'type', raw: '???', why: 'UNREADABLE' },
    ],
  };
  const body = addBody(garbled, { colour: 'GREY', type: 'TOP', name: 'Рубашка' });
  assert.deepEqual(body, {
    name: 'Рубашка',
    type: 'TOP',
    colour: 'GREY',
    pattern: 'PLAIN',
    seasons: ['SUMMER', 'SPRING'],
  });
  assert.ok(!('fabric' in body) && !('formality' in body));
  assert.ok(!Object.values(body).includes('UNKNOWN'));
});

test('an empty draft with only a name sends only the name', () => {
  assert.deepEqual(addBody(empty, { name: 'Шарф' }), { name: 'Шарф' });
  assert.deepEqual(addBody(empty, {}), {});
});

test('seasons keep the order they come in, from the draft or from the choice', () => {
  assert.deepEqual(addBody(clean, {}).seasons, ['SUMMER', 'SPRING']);
  assert.deepEqual(addBody(clean, { seasons: ['AUTUMN', 'WINTER'] }).seasons, ['AUTUMN', 'WINTER']);
});

test('the body does not share the draft seasons array', () => {
  const body = addBody(clean, {});
  body.seasons.push('WINTER');
  assert.deepEqual(clean.draft.seasons, ['SUMMER', 'SPRING']);
});

test('UNKNOWN is never offered as a choice', () => {
  for (const key of ['type', 'colour', 'pattern', 'fabric', 'seasons', 'formality']) {
    assert.ok(choices(key).length > 0, key);
    assert.ok(!choices(key).includes('UNKNOWN'), key);
  }
});

test('toggled adds and removes a season in the catalogue order', () => {
  const order = choices('seasons');
  assert.deepEqual(toggled(['SUMMER'], 'WINTER', order), ['WINTER', 'SUMMER']);
  assert.deepEqual(toggled(['WINTER', 'SUMMER'], 'WINTER', order), ['SUMMER']);
});

test('fieldErrors marks the two named fields with the INCOMPLETE_CARD sentence', () => {
  const e = new ApiError(400, 'INCOMPLETE_CARD', 'The card is incomplete', ['colour', 'seasons']);
  const sentence = ERROR_TITLES.INCOMPLETE_CARD;
  assert.ok(sentence);
  assert.deepEqual(fieldErrors(e), { colour: sentence, seasons: sentence });
});

test('fieldErrors marks nothing when no field is named or the error is another one', () => {
  assert.deepEqual(fieldErrors(new ApiError(400, 'INCOMPLETE_CARD', 'x')), {});
  assert.deepEqual(fieldErrors(new ApiError(400, 'BAD_REQUEST', 'x', ['colour'])), {});
  assert.deepEqual(fieldErrors(new ApiError(0, 'NETWORK', 'x')), {});
  assert.deepEqual(fieldErrors(new Error('x')), {});
});
