import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { FIXTURE_ITEMS, fixtureById } from '../src/fixtures/items.ts';
import { parseItems } from '../src/items.ts';

/** The `Item` schema of the contract, as text: from `    Item:` to the next line with four spaces of indentation. */
function itemSchemaText() {
  const lines = readFileSync(new URL('../../api/openapi.yaml', import.meta.url), 'utf8').split('\n');
  const start = lines.indexOf('    Item:');
  assert.ok(start >= 0, 'no `    Item:` in api/openapi.yaml');
  const rest = lines.slice(start + 1);
  const end = rest.findIndex((l) => /^ {4}\S/.test(l));
  return (end < 0 ? rest : rest.slice(0, end)).join('\n');
}

/** The `enum` list of one property of `Item` (the first `enum:` after the property's name). */
function contractEnum(text, property) {
  const at = text.search(new RegExp(`^ {8}${property}:`, 'm'));
  assert.ok(at >= 0, `no property '${property}' in Item`);
  const m = /enum: \[([^\]]*)\]/.exec(text.slice(at));
  assert.ok(m, `no enum for '${property}'`);
  return m[1].split(',').map((s) => s.trim());
}

// Today's values, fixed here on purpose: a value added to the contract later must not turn this red.
const TODAY = {
  type: ['TOP', 'BOTTOM', 'DRESS', 'OUTERWEAR', 'SHOES', 'ACCESSORY'],
  colour: ['BLACK', 'WHITE', 'GREY', 'NAVY', 'BEIGE', 'BROWN', 'RED', 'PINK', 'ORANGE', 'YELLOW', 'GREEN', 'BLUE',
    'PURPLE', 'UNKNOWN'],
  pattern: ['PLAIN', 'STRIPED', 'CHECKED', 'FLORAL', 'DOTTED', 'PRINTED', 'UNKNOWN'],
  fabric: ['COTTON', 'LINEN', 'WOOL', 'SILK', 'DENIM', 'LEATHER', 'KNIT', 'SYNTHETIC', 'UNKNOWN'],
  seasons: ['WINTER', 'SPRING', 'SUMMER', 'AUTUMN'],
  formality: ['SPORT', 'CASUAL', 'SMART_CASUAL', 'BUSINESS', 'FORMAL'],
  status: ['CLEAN', 'IN_WASH', 'IN_REPAIR', 'ON_TRIP'],
};
const values = (item, field) => (Array.isArray(item[field]) ? item[field] : [item[field]]);

test('every fixture is read by parseItems, unchanged in number', () => {
  const parsed = parseItems(FIXTURE_ITEMS);
  assert.equal(parsed.length, FIXTURE_ITEMS.length);
  assert.ok(FIXTURE_ITEMS.length >= 24 && FIXTURE_ITEMS.length <= 30, `${FIXTURE_ITEMS.length} items`);
});

test('ids are unique and readable, and fixtureById finds each one', () => {
  const ids = FIXTURE_ITEMS.map((i) => i.id);
  assert.equal(new Set(ids).size, ids.length);
  for (const id of ids) {
    assert.match(id, /^[a-z]+(-[a-z]+)*$/);
    assert.equal(fixtureById(id).id, id);
  }
  assert.throws(() => fixtureById('no-such-item'));
});

test('every value is one of the contract enums of Item', () => {
  const text = itemSchemaText();
  const allowed = Object.fromEntries(Object.keys(TODAY).map((f) => [f, contractEnum(text, f)]));
  for (const item of FIXTURE_ITEMS) {
    for (const field of Object.keys(TODAY)) {
      for (const v of values(item, field)) assert.ok(allowed[field].includes(v), `${item.id}: ${field} '${v}'`);
    }
    for (const v of item.next) assert.ok(allowed.status.includes(v), `${item.id}: next '${v}'`);
  }
});

test("every one of today's values appears at least once", () => {
  for (const [field, list] of Object.entries(TODAY)) {
    const seen = new Set(FIXTURE_ITEMS.flatMap((i) => values(i, field)));
    for (const v of list) assert.ok(seen.has(v), `${field} '${v}' is never used`);
  }
});

test('the spread the task asks for: not-clean items, dresses, accessories, one season and all four', () => {
  assert.ok(FIXTURE_ITEMS.filter((i) => i.status !== 'CLEAN').length >= 3);
  assert.ok(FIXTURE_ITEMS.filter((i) => i.type === 'DRESS').length >= 2);
  assert.ok(FIXTURE_ITEMS.filter((i) => i.type === 'ACCESSORY').length >= 2);
  assert.ok(FIXTURE_ITEMS.some((i) => i.seasons.length === 1));
  assert.ok(FIXTURE_ITEMS.some((i) => i.seasons.length === 4));
});

test('seasons are unique and in calendar order, as the server sends them', () => {
  for (const item of FIXTURE_ITEMS) {
    const idx = item.seasons.map((s) => TODAY.seasons.indexOf(s));
    assert.ok(idx.length > 0, item.id);
    assert.ok(idx.every((n, k) => k === 0 || n > idx[k - 1]), `${item.id}: ${item.seasons.join(',')}`);
  }
});

test('names are Russian words with a capital letter', () => {
  for (const item of FIXTURE_ITEMS) assert.match(item.name, /^[А-ЯЁ][а-яё -]+$/, item.id);
});
