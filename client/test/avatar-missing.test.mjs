import { test } from 'node:test';
import assert from 'node:assert/strict';
import { missingIds, outfitRequest, INVENTED_FIGURE } from '../src/avatar/outfit.ts';

const items = [{ id: 'white-shirt', type: 'TOP', status: 'CLEAN', name: 'Белая рубашка' }];

test('missing ids: in the link order, each once, empty parts skipped', () => {
  assert.deepEqual(missingIds(items, 'white-shirt,nope,nope,,x'), ['nope', 'x']);
  assert.deepEqual(missingIds(items, 'nope'), ['nope']);
  assert.deepEqual(missingIds(items, 'white-shirt'), []);
});

test('missing ids: no link, an empty link or only commas name nothing missing', () => {
  assert.deepEqual(missingIds(items, undefined), []);
  assert.deepEqual(missingIds(items, ''), []);
  assert.deepEqual(missingIds(items, ',,'), []);
  assert.deepEqual(missingIds([], 'a,b'), ['a', 'b']);
});

test('the request is unchanged: only measurements and the found items', () => {
  const request = outfitRequest(items, 'white-shirt,nope,nope,,x');
  assert.deepEqual(Object.keys(request).sort(), ['items', 'measurements']);
  assert.deepEqual(request.items, [{ id: 'white-shirt' }]);
  assert.equal(request.measurements, INVENTED_FIGURE);
});
