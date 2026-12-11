import { test } from 'node:test';
import assert from 'node:assert/strict';
import { MOVE_LABEL, STATUS_ICON, SWITCH_ORDER, switchCells } from '../src/ui/statusSwitch.ts';

const ALL = ['CLEAN', 'IN_WASH', 'IN_REPAIR', 'ON_TRIP'];
const CURRENT_LABEL = { CLEAN: 'Чистое', IN_WASH: 'В стирке', IN_REPAIR: 'В ремонте', ON_TRIP: 'В поездке' };
const MOVE = { CLEAN: 'Чистое', IN_WASH: 'В стирку', IN_REPAIR: 'В ремонт', ON_TRIP: 'В поездку' };
const ICON = { CLEAN: 'clean', IN_WASH: 'wash', IN_REPAIR: 'repair', ON_TRIP: 'trip' };

function subsets(list) {
  return list.reduce((acc, x) => acc.concat(acc.map((s) => [...s, x])), [[]]);
}

test('the cells are always the four statuses in the mockup order', () => {
  assert.deepEqual([...SWITCH_ORDER], ALL);
  assert.deepEqual(STATUS_ICON, ICON);
  assert.deepEqual(MOVE_LABEL, MOVE);
});

test('every status × every subset of the others as next gives the right cells', () => {
  let cases = 0;
  for (const status of ALL) {
    const others = ALL.filter((s) => s !== status);
    for (const next of subsets(others)) {
      for (const order of [next, [...next].reverse()]) {
        const cells = switchCells(status, order);
        assert.deepEqual(cells.map((c) => c.status), ALL, `${status} ${order}`);
        for (const cell of cells) {
          const where = `${status} next=[${order}] cell ${cell.status}`;
          assert.equal(cell.icon, ICON[cell.status], where);
          if (cell.status === status) {
            assert.equal(cell.state, 'current', where);
            assert.equal(cell.label, CURRENT_LABEL[cell.status], where);
          } else {
            assert.equal(cell.state, next.includes(cell.status) ? 'move' : 'off', where);
            assert.equal(cell.label, MOVE[cell.status], where);
          }
        }
      }
      cases++;
    }
  }
  assert.equal(cases, 4 * 8);
});

test('the mockup case: in the wash, may go to the wardrobe or to repair', () => {
  assert.deepEqual(
    switchCells('IN_WASH', ['CLEAN', 'IN_REPAIR']).map((c) => [c.label, c.state]),
    [['Чистое', 'move'], ['В стирке', 'current'], ['В ремонт', 'move'], ['В поездку', 'off']],
  );
});

test('a next holding the current status throws', () => {
  for (const status of ALL) assert.throws(() => switchCells(status, [status]), /current status/);
  assert.throws(() => switchCells('CLEAN', ['IN_WASH', 'CLEAN']), /current status/);
});

test('an unknown status throws', () => {
  assert.throws(() => switchCells('LOST', []), /unknown status 'LOST'/);
  assert.throws(() => switchCells('CLEAN', ['IN_WASH', 'LOST']), /unknown status 'LOST' in next/);
});
