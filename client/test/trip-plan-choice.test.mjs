// The trip screen shows and takes a plan only for the choices it was asked with (AUTO-20261213-5).
//
// Node cannot import a .tsx screen, and there is no React renderer in the tests. So the real screen source is
// transpiled with TypeScript to CommonJS and run with a tiny fake React (hooks only), a fake JSX runtime that builds
// a plain tree, and stubbed imports. The fake React and transpile helpers are copied from screens.test.mjs.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import ts from 'typescript';
import * as plural from '../src/plural.ts';
import * as trip from '../src/trip.ts';
import { sameTripChoice } from '../src/trip.ts';

// Any property, call or `new` gives another stub: enough for tokens.* and the like.
function deepStub() {
  const f = function () {};
  return new Proxy(f, {
    get: (_t, k) => (k === Symbol.toPrimitive ? () => '' : deepStub()),
    apply: () => deepStub(),
    construct: () => deepStub(),
  });
}

// A minimal hooks runtime: state slots by call order, effects collected per render.
function fakeReact() {
  const slots = [];
  let cursor = 0;
  let effects = [];
  return {
    slots,
    react: {
      useState(init) {
        const i = cursor++;
        if (!(i in slots)) slots[i] = init;
        return [slots[i], (v) => (slots[i] = typeof v === 'function' ? v(slots[i]) : v)];
      },
      useEffect(fn) {
        effects.push(fn);
      },
      useMemo: (fn) => fn(),
    },
    render(component, props) {
      cursor = 0;
      effects = [];
      const tree = component(props);
      return { tree, effects };
    },
  };
}

function loadScreen(file, exportName, modules) {
  const source = readFileSync(new URL(`../src/screens/${file}`, import.meta.url), 'utf8');
  const { outputText } = ts.transpileModule(source, {
    compilerOptions: {
      module: ts.ModuleKind.CommonJS,
      target: ts.ScriptTarget.ES2022,
      jsx: ts.JsxEmit.ReactJSX,
      esModuleInterop: true,
    },
  });
  const fake = fakeReact();
  const require = (spec) => (spec === 'react' ? fake.react : (modules[spec] ?? deepStub()));
  const module = { exports: {} };
  new Function('require', 'module', 'exports', outputText)(require, module, module.exports);
  return { component: module.exports[exportName], fake };
}

function deferred() {
  let resolve;
  const promise = new Promise((r) => (resolve = r));
  return { promise, resolve };
}

const settle = () => new Promise((r) => setImmediate(r));

// --- The fake renderer: JSX becomes { type, props }; components are named markers, never called. ---

const jsx = (type, props) => ({ type, props: props ?? {} });
const marker = (name) => Object.assign(function () {}, { marker: name });
const Button = marker('Button');
const Chip = marker('Chip');
const SectionTitle = marker('SectionTitle');
const ItemThumb = marker('ItemThumb');

function nodes(tree, out = []) {
  if (tree === null || tree === undefined || typeof tree !== 'object') return out;
  if (Array.isArray(tree)) {
    for (const t of tree) nodes(t, out);
    return out;
  }
  out.push(tree);
  nodes(tree.props.children, out);
  return out;
}

class ApiError extends Error {}

const item = (id, type = 'TOP') => ({ id, name: id, type, colour: 'BLACK', status: 'CLEAN' });

const SUMMER = {
  seasons: ['SUMMER'],
  slots: [{ type: 'TOP', needed: 3, items: [item('tee'), item('shirt')] }],
  shortages: [{ type: 'TOP', needed: 3, found: 2, message: 'Need 3 tops, found 2' }],
};
const WINTER = {
  seasons: ['WINTER'],
  slots: [{ type: 'OUTERWEAR', needed: 1, items: [item('coat', 'OUTERWEAR')] }],
  shortages: [],
};

// Mounts the real Trip screen with stubbed calls; `screen()` re-renders and returns helpers over the tree.
function mount() {
  const asks = [];
  const departs = [];
  const modules = {
    'react/jsx-runtime': { jsx, jsxs: jsx, Fragment: 'Fragment' },
    'react-native': {
      ActivityIndicator: 'ActivityIndicator',
      ScrollView: 'ScrollView',
      Text: 'Text',
      View: 'View',
      StyleSheet: { create: (s) => s },
    },
    '../api/http.ts': { ApiError },
    '../api/items.ts': { listItems: () => Promise.resolve([]) },
    '../api/trips.ts': {
      planTrip: (_url, request) => {
        const d = deferred();
        asks.push({ request, ...d });
        return d.promise;
      },
      depart: (_url, ids) => {
        departs.push(ids);
        return Promise.resolve(ids.map((id) => item(id)));
      },
      returnItems: () => Promise.resolve([]),
    },
    '../config.ts': { API_URL: 'http://test' },
    '../errors.ts': { errorText: () => ({ title: 't', detail: 'd' }) },
    '../plural.ts': plural,
    '../trip.ts': trip,
    '../ui/Button.tsx': { Button },
    '../ui/Chip.tsx': { Chip },
    '../ui/ItemThumb.tsx': { ItemThumb },
    '../ui/ScreenTitle.tsx': { ScreenTitle: marker('ScreenTitle') },
    '../ui/SectionTitle.tsx': { SectionTitle },
    '../ui/tokens.ts': { tokens: deepStub() },
    './loadItems.ts': { messageOf: String },
  };
  const { component, fake } = loadScreen('Trip.tsx', 'Trip', modules);
  const props = { route: { name: 'trip' }, back: () => {}, go: () => {} };
  let first = true;
  const screen = () => {
    const { tree, effects } = fake.render(component, props);
    if (first) {
      first = false;
      for (const e of effects) e();
    }
    const all = nodes(tree);
    const find = (m, label) => all.find((n) => n.type === m && n.props.label === label);
    return {
      button: (label) => find(Button, label),
      chip: (label) => find(Chip, label),
      sectionTitles: () => all.filter((n) => n.type === SectionTitle).map((n) => n.props.title),
      thumbs: () => all.filter((n) => n.type === ItemThumb).map((n) => n.props.item.id),
    };
  };
  return { screen, asks, departs };
}

const tap = (node) => {
  assert.ok(node, 'the node to tap is rendered');
  node.props.onPress();
};

test('sameTripChoice is true for equal choices and false when any one of the three differs', () => {
  const base = { days: 5, tempKey: 'warm', laundry: false };
  assert.equal(sameTripChoice(base, { days: 5, tempKey: 'warm', laundry: false }), true);
  assert.equal(sameTripChoice(base, { ...base, days: 14 }), false);
  assert.equal(sameTripChoice(base, { ...base, tempKey: 'frost' }), false);
  assert.equal(sameTripChoice(base, { ...base, laundry: true }), false);
});

test('a plan for 5 days is hidden when «14 дней» is tapped and shown again for «5 дней»', async () => {
  const { screen, asks } = mount();
  await settle();
  tap(screen().button('Собрать'));
  assert.deepEqual(asks[0].request, { days: 5, minTemp: 15, maxTemp: 25, laundry: false });
  asks[0].resolve(SUMMER);
  await settle();

  let s = screen();
  assert.ok(s.button('Взять в поездку'), 'the plan is shown for its own choice');
  assert.ok(s.sectionTitles().includes('Верх · нужно 3'));
  assert.deepEqual(s.thumbs(), ['tee', 'shirt']);

  tap(s.chip('14 дней'));
  s = screen();
  assert.equal(s.button('Взять в поездку'), undefined);
  assert.equal(s.sectionTitles().includes('Верх · нужно 3'), false);
  assert.deepEqual(s.thumbs(), []);

  tap(s.chip('5 дней'));
  s = screen();
  assert.ok(s.button('Взять в поездку'), 'the stored plan is still that choice’s plan');
  assert.deepEqual(s.thumbs(), ['tee', 'shirt']);
});

test('changing the weather or the laundry chip hides the plan too', async () => {
  const { screen, asks } = mount();
  await settle();
  tap(screen().button('Собрать'));
  asks[0].resolve(SUMMER);
  await settle();
  tap(screen().chip('мороз'));
  assert.equal(screen().button('Взять в поездку'), undefined);
  tap(screen().chip('тепло'));
  tap(screen().chip('есть стирка'));
  assert.equal(screen().button('Взять в поездку'), undefined);
  tap(screen().chip('есть стирка'));
  assert.ok(screen().button('Взять в поездку'));
});

test('an answer that arrives after the chip changed is not shown under the new chips', async () => {
  const { screen, asks } = mount();
  await settle();
  tap(screen().button('Собрать'));
  tap(screen().chip('14 дней'));
  asks[0].resolve(SUMMER);
  await settle();

  let s = screen();
  assert.equal(s.button('Взять в поездку'), undefined);
  assert.deepEqual(s.thumbs(), []);

  tap(s.chip('5 дней'));
  s = screen();
  assert.ok(s.button('Взять в поездку'), 'the late answer was kept with its own choice');
  assert.deepEqual(s.thumbs(), ['tee', 'shirt']);
});

test('depart is only called with the ids of the plan whose choice equals the chips on screen', async () => {
  const { screen, asks, departs } = mount();
  await settle();
  tap(screen().button('Собрать'));
  asks[0].resolve(SUMMER);
  await settle();

  tap(screen().chip('14 дней'));
  tap(screen().chip('мороз'));
  assert.equal(screen().button('Взять в поездку'), undefined);
  tap(screen().button('Собрать'));
  assert.deepEqual(asks[1].request, { days: 14, minTemp: -15, maxTemp: -5, laundry: false });
  asks[1].resolve(WINTER);
  await settle();

  tap(screen().button('Взять в поездку'));
  await settle();
  assert.deepEqual(departs, [['coat']]);
});
