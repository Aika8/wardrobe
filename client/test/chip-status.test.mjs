import { test } from 'node:test';
import assert from 'node:assert/strict';
import { chipStatus } from '../src/ui/chipStatus.ts';
import { FILTER_STATUSES, filterChips } from '../src/filter.ts';
import { statusColour } from '../src/ui/status.ts';

const item = (id, status) => ({
  id, name: id, type: 'TOP', colour: 'WHITE', pattern: 'PLAIN', fabric: 'COTTON',
  seasons: ['SUMMER'], formality: 'CASUAL', status,
});

test('the «Все» chip has no status dot', () => {
  assert.equal(chipStatus('ALL'), undefined);
});

test('each status chip gets the dot of its own status', () => {
  for (const s of FILTER_STATUSES) assert.equal(chipStatus(s), s);
});

test('on the list chip row only the four status chips carry a dot, each in a distinct colour', () => {
  const chips = filterChips([item('a', 'CLEAN'), item('b', 'IN_WASH')]);
  const dotted = chips.map((c) => chipStatus(c.key));
  assert.deepEqual(dotted, [undefined, ...FILTER_STATUSES]);
  const colours = dotted.filter((s) => s !== undefined).map(statusColour);
  assert.equal(new Set(colours).size, FILTER_STATUSES.length);
  for (const c of colours) assert.match(c, /^#[0-9a-fA-F]{6}$/);
});
