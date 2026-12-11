import { test } from 'node:test';
import assert from 'node:assert/strict';
import { MAIN_ROUTES } from '../src/nav.ts';
import { PLACES, placeOf, routeOfPlace, showsBar } from '../src/ui/bottomNav.ts';
import { ICONS } from '../src/ui/icons.ts';

test('five places in order, the middle one without a word', () => {
  assert.deepEqual(PLACES.map((p) => p.key), ['home', 'wardrobe', 'add', 'calendar', 'me']);
  assert.deepEqual(PLACES.map((p) => p.title), ['Главная', 'Шкаф', null, 'Календарь', 'Я']);
  assert.deepEqual(PLACES.map((p) => p.icon), ['home', 'wardrobe', 'plus', 'calendar', 'me']);
  for (const p of PLACES) assert.ok(Object.hasOwn(ICONS, p.icon), p.icon);
});

test('each main route lights up its own place', () => {
  for (const name of MAIN_ROUTES) assert.equal(placeOf({ name }), name);
  assert.equal(placeOf({ name: 'wardrobe', param: 'x' }), 'wardrobe');
});

test('other routes light up no place and show no bar', () => {
  for (const name of ['item', 'sheet', 'list', 'builder', 'add', '']) {
    assert.equal(placeOf({ name, param: 'white-shirt' }), null, name);
    assert.equal(showsBar({ name }), false, name);
  }
});

test('the bar shows on every main route', () => {
  for (const name of MAIN_ROUTES) assert.equal(showsBar({ name }), true, name);
});

test('a place opens its route; «+» opens a new outfit', () => {
  assert.deepEqual(routeOfPlace('add'), { name: 'builder' });
  for (const key of ['home', 'wardrobe', 'calendar', 'me']) assert.deepEqual(routeOfPlace(key), { name: key });
});

test('a main place leads back to itself', () => {
  for (const p of PLACES.filter((p) => p.key !== 'add')) assert.equal(placeOf(routeOfPlace(p.key)), p.key);
});
