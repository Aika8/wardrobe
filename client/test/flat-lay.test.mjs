import { test } from 'node:test';
import assert from 'node:assert/strict';
import { flatLay } from '../src/ui/flatLay.ts';

/** The home mockup's outfit: coat, shirt, trousers, shoes, scarf. */
const HOME = [
  { id: 'coat', type: 'OUTERWEAR' },
  { id: 'shirt', type: 'TOP' },
  { id: 'trousers', type: 'BOTTOM' },
  { id: 'shoes', type: 'SHOES' },
  { id: 'scarf', type: 'ACCESSORY' },
];

const W = 340;
const H = 182;

function inside(box, w, h) {
  return box.x >= 0 && box.y >= 0 && box.size > 0 && box.x + box.size <= w && box.y + box.size <= h;
}

function integers(box) {
  return [box.x, box.y, box.size, box.z].every(Number.isInteger);
}

test("the home mockup's five items lie inside the canvas, in whole pixels, each in its own box", () => {
  const laid = flatLay(HOME, W, H);
  assert.equal(laid.length, 5);
  assert.deepEqual(new Set(laid.map((b) => b.id)), new Set(HOME.map((i) => i.id)));
  for (const box of laid) {
    assert.ok(inside(box, W, H), `${box.id} inside: ${JSON.stringify(box)}`);
    assert.ok(integers(box), `${box.id} in whole pixels: ${JSON.stringify(box)}`);
  }
  const boxes = laid.map((b) => `${b.x},${b.y},${b.size}`);
  assert.equal(new Set(boxes).size, boxes.length, 'no two items share a box');
});

test('zones: the coat at the left, shoes at the bottom right, the top above the bottom', () => {
  const at = Object.fromEntries(flatLay(HOME, W, H).map((b) => [b.id, b]));
  const cx = (b) => b.x + b.size / 2;
  const cy = (b) => b.y + b.size / 2;
  assert.ok(cx(at.coat) < W / 3);
  assert.ok(cx(at.shoes) > (W * 2) / 3 && cy(at.shoes) > H / 2);
  assert.ok(cx(at.scarf) > (W * 2) / 3);
  assert.ok(cy(at.shirt) < cy(at.trousers));
  assert.ok(at.coat.size > at.shoes.size, 'the coat is large');
});

test('z order: outerwear first (at the back), z runs 0..n-1 in drawing order', () => {
  const laid = flatLay([...HOME].reverse(), W, H);
  assert.equal(laid[0].id, 'coat');
  assert.equal(laid[0].z, 0);
  assert.deepEqual(laid.map((b) => b.z), [0, 1, 2, 3, 4]);
});

test('two tops step aside: they do not overlap fully, and input order is kept', () => {
  const laid = flatLay([{ id: 'a', type: 'TOP' }, { id: 'b', type: 'TOP' }], W, H);
  const [a, b] = laid;
  assert.deepEqual([a.id, b.id], ['a', 'b']);
  assert.ok(a.z < b.z);
  assert.notDeepEqual([a.x, a.y], [b.x, b.y]);
  for (const box of laid) assert.ok(inside(box, W, H));
});

test('many items of one type, a dress and an unknown type still lie inside', () => {
  const items = [
    ...Array.from({ length: 5 }, (_, i) => ({ id: `s${i}`, type: 'SHOES' })),
    { id: 'd', type: 'DRESS' },
    { id: 'hat', type: 'HAT' },
  ];
  for (const [w, h] of [[W, H], [320, 250], [120, 300], [57.6, 40.2]]) {
    const laid = flatLay(items, w, h);
    assert.equal(laid.length, items.length);
    for (const box of laid) {
      assert.ok(inside(box, Math.floor(w), Math.floor(h)), `${w}×${h} ${JSON.stringify(box)}`);
      assert.ok(integers(box));
    }
  }
});

test('an unknown type goes to the right column, after the known ones', () => {
  const laid = flatLay([{ id: 'hat', type: 'HAT' }, ...HOME], W, H);
  const hat = laid.find((b) => b.id === 'hat');
  assert.ok(hat.x + hat.size / 2 > (W * 2) / 3);
  assert.equal(hat.z, laid.length - 1);
});

test('the same input gives the same output', () => {
  assert.deepEqual(flatLay(HOME, W, H), flatLay(HOME, W, H));
  assert.deepEqual(flatLay(HOME, W, H), flatLay(HOME.map((i) => ({ ...i })), W, H));
});

test('an empty list, or a canvas not yet measured, holds nothing', () => {
  assert.deepEqual(flatLay([], W, H), []);
  assert.deepEqual(flatLay(HOME, 0, H), []);
  assert.deepEqual(flatLay(HOME, W, 0), []);
  assert.deepEqual(flatLay(HOME, Number.NaN, H), []);
});
