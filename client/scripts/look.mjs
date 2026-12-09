#!/usr/bin/env node
// Look check (ADR-0004): screenshots of every screen and every component of the catalogue (`#/sheet`), taken from
// the Expo web build in a headless Chrome, and a pixel diff between two sets. An agent that changes the client
// shoots before and after its change on the same machine and reads the diff: what changed, and where.
//
//   npm run look -- shoot <label>        → client/.look/<label>/<name>.png (+ shots.json)
//   npm run look -- diff <from> <to>     → client/.look/_diff/<from>..<to>/<name>.png + report.md; exit 1 if anything differs
//   npm run look -- serve                → builds the web export, serves it and the API; prints the URL to drive
//                                          (agent-device --platform web, a browser); Ctrl-C stops both
//
// A set is never compared across machines (fonts and anti-aliasing differ), and a set is not an approval: approved
// looks are Aika's and live in docs/design/approved/ (CLAUDE.md, «Look is Aika's»). client/.look/ is git-ignored.
// The server is started on port $LOOK_API_PORT (default 8091) when nothing answers there, and stopped at the end
// (screenshot.mjs helpers). Another session's server may hold 8091: then pick a free port, e.g. LOOK_API_PORT=8093.
import { existsSync, mkdirSync, mkdtempSync, readdirSync, readFileSync, renameSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';
import {
  DEFAULT_API_PORT,
  exportWeb,
  findChrome,
  serveStatic,
  startServerIfNeeded,
  stopServer,
} from './screenshot.mjs';

export const LOOK_DIR = '.look';

/** The API port: $LOOK_API_PORT when it is a port number, else 8091. */
export function apiPort(env) {
  const v = env.LOOK_API_PORT;
  if (v === undefined || v === '') return DEFAULT_API_PORT;
  if (!/^[1-9][0-9]{3,4}$/.test(v) || Number(v) > 65535) throw new Error(`LOOK_API_PORT='${v}' is not a port number`);
  return Number(v);
}
const USAGE = 'usage: npm run look -- shoot <label> | diff <from> <to> | serve   (label: a-z, 0-9, dashes)';
const LABEL = /^[a-z0-9][a-z0-9-]{0,39}$/;

/** Screens shot in full (390 × 844). `{first}` is the id of the first item the server lists. */
export const SCREENS = [
  { name: 'screen-list', route: '/#/list' },
  { name: 'screen-list-in-wash', route: '/#/list/IN_WASH' },
  { name: 'screen-item', route: '/#/item/{first}' },
  { name: 'screen-me', route: '/#/me' },
  { name: 'screen-sheet', route: '/#/sheet' },
];

/** Prefix of the testID every catalogue entry carries (`sheet-<slug>`); each entry is shot as its own PNG. */
export const SHEET_ENTRY_PREFIX = 'sheet-';

/**
 * Pure: reads the command line.
 * @returns {{ cmd: 'shoot', label: string } | { cmd: 'diff', from: string, to: string } | { cmd: 'serve' }}
 */
export function parseLookArgs(argv) {
  const [cmd, ...rest] = argv;
  const label = (l) => {
    if (l === undefined || !LABEL.test(l)) throw new Error(`'${l ?? ''}' is not a label\n${USAGE}`);
    return l;
  };
  if (cmd === 'serve' && rest.length === 0) return { cmd };
  if (cmd === 'shoot' && rest.length === 1) return { cmd, label: label(rest[0]) };
  if (cmd === 'diff' && rest.length === 2) {
    const [from, to] = [label(rest[0]), label(rest[1])];
    if (from === to) throw new Error(`diff needs two different labels\n${USAGE}`);
    return { cmd, from, to };
  }
  throw new Error(USAGE);
}

/**
 * Pure: compares two RGBA pixel arrays of the same size. A pixel differs when any channel moves by more than
 * `tolerance`. The default 0 counts every change: both sets come from the same Chrome on the same machine, and a
 * small token change (a colour moved by a few units) must not read as "same". `out` (optional, same length) gets a diff picture: changed
 * pixels red, the rest the old picture faded.
 * @returns {number} the number of changed pixels
 */
export function diffRgba(a, b, tolerance = 0, out = null) {
  if (a.length !== b.length || a.length % 4 !== 0) throw new Error('pictures of different sizes');
  let changed = 0;
  for (let i = 0; i < a.length; i += 4) {
    const moved =
      Math.abs(a[i] - b[i]) > tolerance ||
      Math.abs(a[i + 1] - b[i + 1]) > tolerance ||
      Math.abs(a[i + 2] - b[i + 2]) > tolerance ||
      Math.abs(a[i + 3] - b[i + 3]) > tolerance;
    if (moved) changed++;
    if (out) {
      if (moved) {
        out[i] = 220;
        out[i + 1] = 30;
        out[i + 2] = 30;
        out[i + 3] = 255;
      } else {
        const grey = (a[i] + a[i + 1] + a[i + 2]) / 3;
        out[i] = out[i + 1] = out[i + 2] = Math.round(255 - (255 - grey) * 0.25);
        out[i + 3] = 255;
      }
    }
  }
  return changed;
}

/**
 * Pure: the report of a diff, as Markdown lines. `rows`: { name, verdict: 'same'|'changed'|'new'|'gone'|'resized', changed?, total? }.
 */
export function reportLines(from, to, rows) {
  const order = { changed: 0, resized: 1, new: 2, gone: 3, same: 4 };
  const sorted = [...rows].sort((x, y) => order[x.verdict] - order[y.verdict] || x.name.localeCompare(y.name));
  const lines = [`# Look diff: ${from} → ${to}`, '', '| shot | verdict | changed pixels |', '|---|---|---|'];
  for (const r of sorted) {
    const px = r.verdict === 'changed' ? `${r.changed} of ${r.total} (${((100 * r.changed) / r.total).toFixed(2)} %)` : '';
    lines.push(`| ${r.name} | ${r.verdict} | ${px} |`);
  }
  const moved = rows.filter((r) => r.verdict !== 'same').length;
  lines.push('', moved === 0 ? 'Nothing changed.' : `${moved} of ${rows.length} shots changed: look at each one (вид проверяет Aika).`);
  return lines;
}

/**
 * Chrome flags for repeatable pictures: software rasterisation and one colour profile. Without them two launches drew
 * blurred shadows a little differently, and an unchanged screen read as "changed" (seen on 9 December).
 */
const DETERMINISTIC_CHROME = [
  '--no-sandbox',
  '--disable-gpu',
  '--disable-gpu-rasterization',
  '--disable-partial-raster',
  '--force-color-profile=srgb',
  '--font-render-hinting=none',
];

async function newBrowser() {
  const chrome = findChrome();
  if (!chrome) throw new Error('Chrome not found: set CHROME_PATH to a Chrome or Chromium binary');
  const { chromium } = await import('playwright-core');
  return chromium.launch({ executablePath: chrome, headless: true, args: DETERMINISTIC_CHROME });
}

async function waitForScreen(page) {
  const outcome = await page.waitForFunction(
    () => {
      if (document.body.innerText.includes('Не удалось')) return 'error';
      return document.querySelector('[data-testid="screen"]') ? 'screen' : false;
    },
    null,
    { timeout: 30_000 },
  );
  if ((await outcome.jsonValue()) === 'error') throw new Error(`the page shows an error: ${await page.innerText('body')}`);
}

/**
 * A screenshot taken once the picture stopped changing: two shots in a row, 250 ms apart, byte for byte the same
 * (shadows and drawings can still be settling when the screen first appears). Gives up after 20 tries.
 */
async function stableShot(target, path) {
  let last = await target.screenshot();
  for (let i = 0; i < 20; i++) {
    await new Promise((r) => setTimeout(r, 250));
    const next = await target.screenshot();
    if (next.equals(last)) {
      writeFileSync(path, next);
      return;
    }
    last = next;
  }
  throw new Error(`${path}: the picture kept changing for 5 seconds`);
}

async function shoot(clientDir, repoRoot, label, port) {
  // Shots go to a work folder first: a failed shoot keeps the earlier set of this label.
  const finalDir = join(clientDir, LOOK_DIR, label);
  const outDir = `${finalDir}.part`;
  rmSync(outDir, { recursive: true, force: true });
  mkdirSync(outDir, { recursive: true });
  const work = mkdtempSync(join(tmpdir(), 'wardrobe-look-'));
  const build = join(work, 'web');
  let api = null;
  let server = null;
  let browser = null;
  const shots = [];
  try {
    exportWeb(clientDir, build, port);
    api = await startServerIfNeeded(repoRoot, port, join(work, 'server.log'));
    const items = await (await fetch(`http://localhost:${port}/items`)).json();
    const first = items[0]?.id;
    if (!first) throw new Error('the server lists no items');
    server = await serveStatic(build);
    const base = `http://127.0.0.1:${server.address().port}`;
    browser = await newBrowser();
    const page = await browser.newPage({ viewport: { width: 390, height: 844 }, deviceScaleFactor: 2 });

    for (const s of SCREENS) {
      await page.goto(`${base}${s.route.replace('{first}', encodeURIComponent(first))}`);
      await page.reload(); // a hash change alone keeps the old screen's state
      await waitForScreen(page);
      await stableShot(page, join(outDir, `${s.name}.png`));
      shots.push(s.name);
    }

    await page.goto(`${base}/#/sheet`);
    await page.reload();
    await waitForScreen(page);
    const ids = await page.$$eval(`[data-testid^="${SHEET_ENTRY_PREFIX}"]`, (els) => els.map((e) => e.getAttribute('data-testid')));
    for (const id of ids) {
      const name = `component-${id.slice(SHEET_ENTRY_PREFIX.length)}`;
      const el = page.locator(`[data-testid="${id}"]`);
      await el.scrollIntoViewIfNeeded();
      await stableShot(el, join(outDir, `${name}.png`));
      shots.push(name);
    }
    writeFileSync(join(outDir, 'shots.json'), JSON.stringify({ label, first, shots }, null, 2) + '\n');
    rmSync(finalDir, { recursive: true, force: true });
    renameSync(outDir, finalDir);
    console.log(`saved ${shots.length} shots in ${finalDir}`);
  } finally {
    // The server first: a browser that fails to close must not leave it running.
    stopServer(repoRoot, port, api);
    server?.close();
    try {
      await browser?.close();
    } catch {
      // already gone
    }
    rmSync(outDir, { recursive: true, force: true });
    rmSync(work, { recursive: true, force: true });
  }
}

async function diff(clientDir, from, to) {
  const dirOf = (l) => join(clientDir, LOOK_DIR, l);
  for (const l of [from, to]) if (!existsSync(dirOf(l))) throw new Error(`no set '${l}': run npm run look -- shoot ${l}`);
  const pngs = (l) => new Set(readdirSync(dirOf(l)).filter((f) => f.endsWith('.png')));
  const a = pngs(from);
  const b = pngs(to);
  // '_' and '.' are not allowed in labels, so a diff folder never meets a set or another diff.
  const outDir = join(clientDir, LOOK_DIR, '_diff', `${from}..${to}`);
  rmSync(outDir, { recursive: true, force: true });
  mkdirSync(outDir, { recursive: true });

  const browser = await newBrowser();
  const rows = [];
  try {
    const page = await browser.newPage();
    for (const file of [...new Set([...a, ...b])].sort()) {
      const name = file.replace(/\.png$/, '');
      if (!b.has(file)) { rows.push({ name, verdict: 'gone' }); continue; }
      if (!a.has(file)) { rows.push({ name, verdict: 'new' }); continue; }
      const result = await page.evaluate(
        async ({ src, x, y }) => {
          const diffRgba = new Function(`return (${src})`)();
          const decode = async (b64) => {
            const bytes = Uint8Array.from(atob(b64), (c) => c.charCodeAt(0));
            const bmp = await createImageBitmap(new Blob([bytes], { type: 'image/png' }));
            const c = new OffscreenCanvas(bmp.width, bmp.height);
            const ctx = c.getContext('2d');
            ctx.drawImage(bmp, 0, 0);
            return ctx.getImageData(0, 0, bmp.width, bmp.height);
          };
          const [p, q] = [await decode(x), await decode(y)];
          if (p.width !== q.width || p.height !== q.height) return { resized: true };
          const out = new ImageData(p.width, p.height);
          const changed = diffRgba(p.data, q.data, 0, out.data);
          if (changed === 0) return { changed, total: p.width * p.height };
          const c = new OffscreenCanvas(p.width, p.height);
          c.getContext('2d').putImageData(out, 0, 0);
          const blob = await c.convertToBlob({ type: 'image/png' });
          const buf = new Uint8Array(await blob.arrayBuffer());
          let s = '';
          for (let i = 0; i < buf.length; i += 0x8000) s += String.fromCharCode(...buf.subarray(i, i + 0x8000));
          return { changed, total: p.width * p.height, png: btoa(s) };
        },
        {
          src: diffRgba.toString(),
          x: readFileSync(join(dirOf(from), file)).toString('base64'),
          y: readFileSync(join(dirOf(to), file)).toString('base64'),
        },
      );
      if (result.resized) { rows.push({ name, verdict: 'resized' }); continue; }
      rows.push({ name, verdict: result.changed === 0 ? 'same' : 'changed', changed: result.changed, total: result.total });
      if (result.png) writeFileSync(join(outDir, file), Buffer.from(result.png, 'base64'));
    }
  } finally {
    await browser.close();
  }
  const report = reportLines(from, to, rows).join('\n') + '\n';
  writeFileSync(join(outDir, 'report.md'), report);
  console.log(report);
  console.log(`diff pictures and report: ${outDir}`);
  return rows.every((r) => r.verdict === 'same');
}

async function serve(clientDir, repoRoot, port) {
  const work = mkdtempSync(join(tmpdir(), 'wardrobe-serve-'));
  const build = join(work, 'web');
  let api = null;
  let server;
  try {
    exportWeb(clientDir, build, port);
    api = await startServerIfNeeded(repoRoot, port, join(work, 'server.log'));
    server = await serveStatic(build);
  } catch (e) {
    stopServer(repoRoot, port, api);
    rmSync(work, { recursive: true, force: true });
    throw e;
  }
  const stop = () => {
    server.close();
    stopServer(repoRoot, port, api);
    rmSync(work, { recursive: true, force: true });
    process.exit(0);
  };
  process.on('SIGINT', stop);
  process.on('SIGTERM', stop);
  process.on('SIGHUP', stop);
  console.log(`app: http://127.0.0.1:${server.address().port}/#/list   catalogue: …/#/sheet   API: http://localhost:${port}`);
  console.log('Ctrl-C stops the app and the server it started.');
}

async function main() {
  const clientDir = resolve(dirname(fileURLToPath(import.meta.url)), '..');
  const repoRoot = resolve(clientDir, '..');
  const args = parseLookArgs(process.argv.slice(2));
  if (args.cmd === 'shoot') await shoot(clientDir, repoRoot, args.label, apiPort(process.env));
  else if (args.cmd === 'serve') await serve(clientDir, repoRoot, apiPort(process.env));
  else if (!(await diff(clientDir, args.from, args.to))) process.exitCode = 1;
}

if (process.argv[1] && import.meta.url === pathToFileURL(resolve(process.argv[1])).href) {
  main().catch((e) => {
    console.error(`look: ${e.message}`);
    process.exit(1);
  });
}
