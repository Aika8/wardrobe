// AUTO-20261213-1: pins AUTO-20261212-10. WhyItFits keys its lines by position (two lines may share a title, e.g. a
// `why` «Сезон» and a check «Сезон»), and the builder shows one WhyItFits: the `why` lines, then the failed checks.
//
// The approach of screens.test.mjs: the real .tsx is transpiled with TypeScript to CommonJS and run with a tiny
// fake React and stubbed imports; JSX elements become plain objects ({ type, props, key }) so the tree can be read.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import ts from 'typescript';
import * as builder from '../src/builder.ts';

// Any property, call or `new` gives another stub: enough for StyleSheet.create, tokens.*, components.
function deepStub() {
  const f = function () {};
  return new Proxy(f, {
    get: (_t, k) => (k === Symbol.toPrimitive ? () => '' : deepStub()),
    apply: () => deepStub(),
    construct: () => deepStub(),
  });
}

// A minimal hooks runtime: state slots by call order, effects collected per render; the last render's tree is kept.
function fakeReact() {
  const slots = [];
  let cursor = 0;
  let effects = [];
  return {
    slots,
    react: {
      useState(init) {
        const i = cursor++;
        if (!(i in slots)) slots[i] = typeof init === 'function' ? init() : init;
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

// The key is the third argument of the automatic JSX runtime; it is kept as given.
const jsx = (type, props, key) => ({ type, props, key });
const jsxRuntime = { jsx, jsxs: jsx, Fragment: 'Fragment' };

function load(path, exportName, modules) {
  const source = readFileSync(new URL(`../src/${path}`, import.meta.url), 'utf8');
  const { outputText } = ts.transpileModule(source, {
    compilerOptions: {
      module: ts.ModuleKind.CommonJS,
      target: ts.ScriptTarget.ES2022,
      jsx: ts.JsxEmit.ReactJSX,
      esModuleInterop: true,
    },
  });
  const fake = fakeReact();
  const require = (spec) => {
    if (spec === 'react') return fake.react;
    if (spec === 'react/jsx-runtime') return jsxRuntime;
    return modules[spec] ?? deepStub();
  };
  const module = { exports: {} };
  new Function('require', 'module', 'exports', outputText)(require, module, module.exports);
  return { component: module.exports[exportName], fake };
}

// Every element of the fake JSX tree, depth first.
function elements(node, out = []) {
  if (Array.isArray(node)) {
    for (const n of node) elements(n, out);
  } else if (node !== null && typeof node === 'object' && 'type' in node && 'props' in node) {
    out.push(node);
    elements(node.props.children, out);
  }
  return out;
}

const settle = () => new Promise((r) => setImmediate(r));

test('WhyItFits: two lines with the same title render as two lines with distinct keys', () => {
  const View = 'View';
  const { component: WhyItFits } = load('ui/WhyItFits.tsx', 'WhyItFits', {
    'react-native': { View, Text: 'Text', StyleSheet: { create: (s) => s } },
    './status.ts': { fitMark: (fits) => ({ mark: fits ? '✓' : '✗', colour: fits ? 'green' : 'red' }) },
  });
  const lines = [
    { rule: 'Сезон', fits: true, reason: 'вещи одного сезона' },
    { rule: 'Сезон', fits: false, reason: 'не по погоде' },
  ];
  const tree = WhyItFits({ lines });
  const children = tree.props.children;
  assert.ok(Array.isArray(children), 'the lines are rendered as a list');
  const rendered = children.filter((c) => c !== null && typeof c === 'object' && c.type === View);
  assert.equal(rendered.length, 2, 'both lines are rendered');
  for (const line of rendered) assert.notEqual(line.key, undefined, 'each line has a key');
  assert.notEqual(String(rendered[0].key), String(rendered[1].key), 'the two lines have distinct keys');
});

const item = (id, name, extra = {}) => ({
  id, name, type: 'TOP', colour: 'WHITE', pattern: 'PLAIN', fabric: 'COTTON', seasons: ['WINTER'],
  formality: 'CASUAL', status: 'CLEAN', wearable: true, ...extra,
});
const ITEMS = [item('white-shirt', 'Белая рубашка'), item('blue-jeans', 'Голубые джинсы', { type: 'BOTTOM', colour: 'BLUE' })];

// One `why` line and one failed check, both about the season; a passing check is not shown.
const ANSWER = {
  ok: false,
  why: [{ rule: 'SEASON', goes: true, code: 'COMMON_SEASON', items: ['white-shirt', 'blue-jeans'], reason: 'x' }],
  checks: [
    { check: 'COMPLETE', goes: true, code: 'COMPLETE', items: [], reason: 'x' },
    { check: 'SEASON', goes: false, code: 'NOT_FOR_WEATHER', items: ['white-shirt'], reason: 'x' },
  ],
};

test('builder: one WhyItFits holding the why lines, then the failed checks', async () => {
  function WhyItFits() {}
  const { component: Builder, fake } = load('screens/Builder.tsx', 'Builder', {
    '../builder.ts': builder,
    '../config.ts': { API_URL: 'http://test' },
    '../api/outfits.ts': { fitOutfit: () => Promise.resolve(ANSWER) },
    './loadItems.ts': { loadItems: () => Promise.resolve(ITEMS), messageOf: String },
    '../ui/WhyItFits.tsx': { WhyItFits },
  });
  const props = { route: { name: 'builder', param: 'white-shirt' }, back: () => {}, go: () => {}, reset: () => {} };

  // First render: load the items (choosing the start item), then the fit effect for that choice.
  for (const effect of fake.render(Builder, props).effects) effect();
  await settle();
  const [, fitEffect] = fake.render(Builder, props).effects;
  fitEffect();
  await settle();

  const shown = elements(fake.render(Builder, props).tree).filter((e) => e.type === WhyItFits);
  assert.equal(shown.length, 1, 'exactly one WhyItFits');
  const { why, failed } = builder.fitLines(ANSWER, ITEMS);
  assert.equal(why.length, 1);
  assert.equal(failed.length, 1);
  assert.deepEqual(shown[0].props.lines, [why[0], failed[0]]);
  assert.equal(shown[0].props.lines[0].fits, true);
  assert.equal(shown[0].props.lines[1].fits, false);
});
