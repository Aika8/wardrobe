// The pure parts of scripts/look.mjs (ADR-0004). Shooting needs a browser and the server, which CI has not; it is
// run by hand (npm run look -- shoot <label>).
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { apiPort, diffRgba, parseLookArgs, reportLines, SCREENS, SHEET_ENTRY_PREFIX } from '../scripts/look.mjs';
import { readFileSync } from 'node:fs';

test('shoot takes one label, diff two different ones', () => {
  assert.deepEqual(parseLookArgs(['shoot', 'before']), { cmd: 'shoot', label: 'before' });
  assert.deepEqual(parseLookArgs(['diff', 'before', 'after-2']), { cmd: 'diff', from: 'before', to: 'after-2' });
  assert.deepEqual(parseLookArgs(['serve']), { cmd: 'serve' });
  assert.throws(() => parseLookArgs(['serve', 'x']), /usage/);
  assert.throws(() => parseLookArgs([]), /usage/);
  assert.throws(() => parseLookArgs(['shoot']), /usage/);
  assert.throws(() => parseLookArgs(['diff', 'a', 'a']), /two different labels/);
  assert.throws(() => parseLookArgs(['run', 'a']), /usage/);
});

test('a label is a plain folder name, so a set never lands outside client/.look', () => {
  for (const bad of ['../x', 'a/b', 'Before', '', '-x', 'a'.repeat(41)]) {
    assert.throws(() => parseLookArgs(['shoot', bad]), /not a label/, bad);
  }
});

test('diffRgba counts pixels that moved past the tolerance and paints them red', () => {
  const a = new Uint8Array([10, 10, 10, 255, 100, 100, 100, 255, 0, 0, 0, 255]);
  const b = new Uint8Array([20, 10, 10, 255, 100, 200, 100, 255, 0, 0, 0, 0]);
  const out = new Uint8Array(a.length);
  assert.equal(diffRgba(a, b, 16, out), 2);
  assert.deepEqual([...out.slice(4, 8)], [220, 30, 30, 255]);
  assert.notDeepEqual([...out.slice(0, 4)], [220, 30, 30, 255]);
  assert.equal(diffRgba(a, a), 0);
  // A small token change (a few units per channel) is a change: the default tolerance is 0.
  assert.equal(diffRgba(new Uint8Array([122, 110, 100, 255]), new Uint8Array([133, 122, 112, 255])), 1);
  assert.throws(() => diffRgba(a, a.slice(4)), /different sizes/);
});

test('diffRgba runs alone: it is shipped into the browser as source text', () => {
  const again = new Function(`return (${diffRgba.toString()})`)();
  assert.equal(again(new Uint8Array([0, 0, 0, 0]), new Uint8Array([255, 0, 0, 0])), 1);
});

test('the report lists changes first and says when nothing changed', () => {
  const lines = reportLines('a', 'b', [
    { name: 'screen-list', verdict: 'same' },
    { name: 'component-chip', verdict: 'changed', changed: 50, total: 1000 },
    { name: 'component-tape', verdict: 'new' },
  ]);
  assert.match(lines[4], /component-chip \| changed \| 50 of 1000 \(5.00 %\)/);
  assert.match(lines.at(-1), /2 of 3 shots changed/);
  assert.equal(reportLines('a', 'b', [{ name: 'x', verdict: 'same' }]).at(-1), 'Nothing changed.');
});

test('every screen shot names a route the app registers, and the sheet entries carry the prefix the script reads', () => {
  const routes = readFileSync(new URL('../src/screens/routes.tsx', import.meta.url), 'utf8');
  for (const s of SCREENS) {
    const name = /^\/#\/([a-z]+)/.exec(s.route)?.[1];
    assert.ok(name && new RegExp(`\\b${name}: `).test(routes), s.route);
  }
  const sheet = readFileSync(new URL('../src/screens/Sheet.tsx', import.meta.url), 'utf8');
  assert.ok(sheet.includes(`testID={\`${SHEET_ENTRY_PREFIX}\${entrySlug(entry.name)}\`}`));
});

test('the API port comes from LOOK_API_PORT, else 8091; anything else is refused', () => {
  assert.equal(apiPort({}), 8091);
  assert.equal(apiPort({ LOOK_API_PORT: '8093' }), 8093);
  for (const bad of ['80', 'abc', '8093;x', '70000']) assert.throws(() => apiPort({ LOOK_API_PORT: bad }), /not a port/, bad);
});
