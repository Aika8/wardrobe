// WR-139: ItemStrip fades the items the server says cannot be worn (`wearable`), never by reading `status`.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { parseItems } from '../src/items.ts';
import { stripEntries } from '../src/ui/itemStrip.ts';
import { FIXTURE_ITEMS } from '../src/fixtures/items.ts';

const base = (over) => ({
  id: 'x', name: 'Рубашка', type: 'TOP', colour: 'WHITE', pattern: 'PLAIN', fabric: 'COTTON',
  seasons: ['SUMMER'], formality: 'CASUAL', status: 'CLEAN', ...over,
});

test('parseItems reads wearable true and false', () => {
  const [a, b] = parseItems([base({ id: 'a', wearable: true }), base({ id: 'b', status: 'IN_WASH', wearable: false })]);
  assert.equal(a.wearable, true);
  assert.equal(b.wearable, false);
});

test('parseItems leaves wearable unknown (null) when an older server does not send it', () => {
  assert.equal(parseItems([base({})])[0].wearable, null);
  assert.equal(parseItems([base({ status: 'IN_REPAIR' })])[0].wearable, null);
});

test('parseItems refuses a garbled wearable', () => {
  for (const wearable of ['true', 1, null, [], {}]) {
    assert.throws(() => parseItems([base({ wearable })]), /items\[0\]: 'wearable' is not a boolean/);
  }
});

test('fixtures carry wearable as the server sends it: true exactly for clean items', () => {
  for (const item of FIXTURE_ITEMS) assert.equal(item.wearable, item.status === 'CLEAN', item.id);
});

test('stripEntries fades only what the server says cannot be worn, with its status word', () => {
  const items = parseItems([
    base({ id: 'shirt', name: 'Рубашка', wearable: true }),
    base({ id: 'trousers', name: 'Брюки', status: 'IN_WASH', wearable: false }),
    base({ id: 'skirt', name: 'Юбка', status: 'IN_REPAIR', wearable: false }),
    base({ id: 'dress', name: 'Платье', status: 'ON_TRIP', wearable: false }),
  ]);
  assert.deepEqual(
    stripEntries(items).map(({ id, caption, faded }) => ({ id, caption, faded })),
    [
      { id: 'shirt', caption: 'Рубашка', faded: false },
      { id: 'trousers', caption: 'в стирке', faded: true },
      { id: 'skirt', caption: 'в ремонте', faded: true },
      { id: 'dress', caption: 'в поездке', faded: true },
    ],
  );
  assert.equal(stripEntries(items)[1].item, items[1]);
});

test('stripEntries follows the server, not the status', () => {
  // A server whose rule differs from "clean only" is obeyed both ways.
  const [washed, clean] = parseItems([
    base({ id: 'w', name: 'В стирке, но можно', status: 'IN_WASH', wearable: true }),
    base({ id: 'c', name: 'Чистая, но нельзя', status: 'CLEAN', wearable: false }),
  ]);
  const [a, b] = stripEntries([washed, clean]);
  assert.deepEqual([a.faded, a.caption], [false, 'В стирке, но можно']);
  assert.deepEqual([b.faded, b.caption], [true, 'чистое']);
});

test('stripEntries fades nothing when wearable is unknown', () => {
  const items = parseItems([base({ id: 'a', status: 'IN_WASH' }), base({ id: 'b', status: 'ON_TRIP', name: 'Платье' })]);
  assert.deepEqual(stripEntries(items).map((e) => [e.faded, e.caption]), [[false, 'Рубашка'], [false, 'Платье']]);
});

test('stripEntries keeps the input order and does not change the input', () => {
  const items = [...FIXTURE_ITEMS].reverse();
  const before = items.map((i) => i.id);
  assert.deepEqual(stripEntries(items).map((e) => e.id), before);
  assert.deepEqual(items.map((i) => i.id), before);
  assert.deepEqual(stripEntries([]), []);
});

test('the strip code never reads status to decide fading', () => {
  for (const f of ['src/ui/itemStrip.ts', 'src/ui/ItemStrip.tsx']) {
    const code = readFileSync(new URL(`../${f}`, import.meta.url), 'utf8');
    assert.doesNotMatch(code, /status\s*[!=]==/, f);
    assert.doesNotMatch(code, /'CLEAN'/, f);
  }
});
