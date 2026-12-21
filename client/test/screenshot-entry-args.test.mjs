import { test } from 'node:test';
import assert from 'node:assert/strict';
import { join } from 'node:path';
import { parseScreenshotArgs } from '../scripts/screenshot.mjs';

const ROOT = join('/', 'repo');

test('--entry names the catalogue entry to shoot, before or after the other arguments', () => {
  assert.equal(parseScreenshotArgs(['WR-140', '--route', '/#/sheet', '--entry', 'new-card'], ROOT).entry, 'new-card');
  assert.equal(parseScreenshotArgs(['--entry', 'chip2', 'WR-141'], ROOT).entry, 'chip2');
  assert.equal(parseScreenshotArgs(['--entry', 'a-1-b', 'WR-141'], ROOT).id, 'WR-141');
});

test('without --entry the result has no entry key at all', () => {
  assert.equal('entry' in parseScreenshotArgs(['WR-140', '--route', '/#/sheet'], ROOT), false);
});

test('--entry with no value, an empty value or a value that is not a slug is refused with the usage line', () => {
  for (const bad of [[], [''], ['New-Card'], ['new_card'], ['new card'], ['-new'], ['new-'], ['a--b'], ['../x'], ['--route']]) {
    assert.throws(() => parseScreenshotArgs(['WR-140', '--entry', ...bad], ROOT), /--entry needs[\s\S]*usage: npm run screenshot/);
  }
});
