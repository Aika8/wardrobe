import { test } from 'node:test';
import assert from 'node:assert/strict';
import { execFileSync } from 'node:child_process';
import { readFileSync } from 'node:fs';
import { join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

/**
 * No photo and no model key anywhere in the repository; fixtures are text (CLAUDE.md, "Don'ts"). Where
 * `no-secrets.test.mjs` walks `client/` alone, this test reads every tracked file (`git ls-files`) from the
 * repository root and fails on:
 * - a photo extension anywhere;
 * - a `.png` outside the places that hold rendered client screenshots (DECISIONS.md, AUTO-20261204-8);
 * - a binary file (a NUL byte) among the server test fixtures;
 * - a key-like string in a text file, outside the task texts that quote the patterns.
 */

const ROOT = resolve(fileURLToPath(new URL('../..', import.meta.url)));
const SELF = 'client/test/repo-no-photos.test.mjs';

const PHOTO_EXT = ['.jpg', '.jpeg', '.heic', '.heif', '.webp', '.gif', '.bmp', '.tif', '.tiff', '.dng'];
const PNG_ALLOWED = ['docs/backlog/reports/screens/', 'docs/design/proposals/', 'client/'];
const TEXT_FIXTURES = ['domain/src/test/resources/', 'app/src/test/resources/'];
const KEY_CHECK_SKIPPED = [
  SELF,
  'client/test/no-secrets.test.mjs',
  'docs/backlog/QUEUE.md',
  'docs/backlog/intake-log.md',
  'docs/backlog/proposals/',
  'docs/backlog/tech-debt/',
];

// The patterns of no-secrets.test.mjs, built from parts so this source never matches them: that test walks
// `client/` and would otherwise catch this file.
const KEY_PATTERNS = [
  'sk' + '-ant-',
  'sk' + '-[A-Za-z0-9]{20,}',
  'AI' + 'za[0-9A-Za-z_-]{30,}',
  'api' + '[_-]?key\\s*[:=]',
  'Author' + 'ization:\\s*Bearer\\s+[A-Za-z0-9]',
].map((source) => new RegExp(source, 'i'));

/** True when `path` is the entry itself, or lies under it when the entry ends with a slash. */
function within(path, entries) {
  return entries.some((e) => (e.endsWith('/') ? path.startsWith(e) : path === e));
}

/** The problems of one tracked file, from its repository-relative path and its bytes. Empty means clean. */
function problems(path, bytes) {
  const lower = path.toLowerCase();
  if (PHOTO_EXT.some((ext) => lower.endsWith(ext))) return [`photo file: ${path}`];
  if (lower.endsWith('.png')) return within(path, PNG_ALLOWED) ? [] : [`png outside the screenshot places: ${path}`];
  const binary = bytes.includes(0);
  if (binary) return within(path, TEXT_FIXTURES) ? [`binary file among the text fixtures: ${path}`] : [];
  if (within(path, KEY_CHECK_SKIPPED)) return [];
  const text = bytes.toString('utf8');
  return KEY_PATTERNS.filter((p) => p.test(text)).map((p) => `key-like string ${p} in ${path}`);
}

function trackedFiles() {
  let out;
  try {
    out = execFileSync('git', ['ls-files', '-z'], { cwd: ROOT, maxBuffer: 64 * 1024 * 1024 });
  } catch (e) {
    assert.fail(`cannot list the tracked files with git in ${ROOT}: ${e.message}`);
  }
  return out.toString('utf8').split('\0').filter(Boolean);
}

function readTracked(path) {
  try {
    return readFileSync(join(ROOT, path));
  } catch {
    return Buffer.alloc(0); // deleted in the working tree but not yet from the index: nothing to read
  }
}

test('no tracked file is a photo, a stray png, a binary fixture or holds a key-like string', () => {
  const files = trackedFiles();
  assert.ok(files.includes('CLAUDE.md'), 'the listing starts at the repository root');
  assert.ok(files.includes('client/test/no-secrets.test.mjs'), 'the listing reaches the client tests');
  assert.deepEqual(files.flatMap((path) => problems(path, readTracked(path))), []);
});

test('a photo extension is reported anywhere, whatever its case', () => {
  for (const path of ['x/Photo.JPG', 'a.jpeg', 'docs/backlog/reports/screens/b.HEIC', 'client/c.webp', 'd.Tiff', 'e.dng']) {
    assert.deepEqual(problems(path, Buffer.from('not really a photo')), [`photo file: ${path}`]);
  }
});

test('a png is allowed only among the screenshots and in the client', () => {
  const png = Buffer.from([0x89, 0x50, 0x4e, 0x47, 0, 1, 2]);
  assert.deepEqual(problems('docs/backlog/reports/screens/2026-12-01/list.png', png), []);
  assert.deepEqual(problems('docs/design/proposals/x/after.png', png), []);
  assert.deepEqual(problems('client/assets/icon.png', png), []);
  assert.deepEqual(problems('docs/me.PNG', png), ['png outside the screenshot places: docs/me.PNG']);
  assert.deepEqual(problems('domain/src/test/resources/item.png', png), [
    'png outside the screenshot places: domain/src/test/resources/item.png',
  ]);
});

test('a server test fixture with a NUL byte is reported, elsewhere a binary file is left alone', () => {
  const bin = Buffer.from([0x41, 0, 0x42]);
  assert.deepEqual(problems('domain/src/test/resources/card-kinds/01.txt', bin), [
    'binary file among the text fixtures: domain/src/test/resources/card-kinds/01.txt',
  ]);
  assert.deepEqual(problems('app/src/test/resources/x.bin', bin), ['binary file among the text fixtures: app/src/test/resources/x.bin']);
  assert.deepEqual(problems('domain/src/test/resources/card-kinds/01.txt', Buffer.from('name: skirt')), []);
  assert.deepEqual(problems('gradle/wrapper/gradle-wrapper.jar', bin), []);
});

test('a key-like line is reported in any text file outside the task texts', () => {
  // Built from parts so this source never holds a whole key-like string (it is skipped anyway).
  const planted = [
    `const k = "${'sk-' + 'ant-'}abc";`,
    `k=${'sk-' + 'A1b2C3d4E5f6G7h8I9j0K'}`,
    `"${'AI' + 'za' + 'A'.repeat(30)}"`,
    `${'api' + '_key'} = x`,
    `${'Author' + 'ization'}: ${'Bear' + 'er'} abc`,
  ];
  for (const line of planted) {
    const text = Buffer.from(`hello\n${line}\n`);
    assert.equal(problems('app/src/main/resources/application.yml', text).length, 1, line);
    assert.equal(problems('domain/src/test/resources/card.txt', text).length, 1, line);
    assert.deepEqual(problems('docs/backlog/QUEUE.md', text), [], `${line} in a task text`);
    assert.deepEqual(problems('docs/backlog/proposals/2026-12-04-analyst.md', text), [], `${line} in a proposal`);
    assert.deepEqual(problems('docs/backlog/tech-debt/a.md', text), [], `${line} in a tech-debt note`);
  }
  assert.deepEqual(problems('README.md', Buffer.from('const apiUrl = process.env.EXPO_PUBLIC_API_URL;')), []);
});
