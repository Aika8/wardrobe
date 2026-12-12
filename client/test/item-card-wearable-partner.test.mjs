// AUTO-20261212-5: the card's ✓ partner is one the server lets you wear with the item — the first of `goes` whose
// `POST /outfits/check` verdict has no TWO_OF_A_KIND or DRESS_WITH_SEPARATES problem, among the first five.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { loadCardExtras } from '../src/api/itemCard.ts';

const item = (id, name, over = {}) => ({
  id, name, type: 'TOP', colour: 'WHITE', pattern: 'PLAIN', fabric: 'COTTON', seasons: ['SPRING'],
  formality: 'CASUAL', status: 'CLEAN', next: ['IN_WASH'], cut: 'UNKNOWN', wearable: true, ...over,
});

const json = (status, body) => new Response(body === undefined ? '' : JSON.stringify(body), { status });

function fakeFetch(routes) {
  const calls = [];
  const fn = async (url, init = {}) => {
    const path = new URL(url).pathname;
    const key = `${init.method ?? 'GET'} ${path}`;
    calls.push({ key, body: init.body === undefined ? undefined : JSON.parse(init.body) });
    const answer = routes[key];
    if (answer === undefined) return json(404, { code: 'UNKNOWN_ITEM', message: `no ${key}` });
    return typeof answer === 'function' ? answer(init) : json(200, answer);
  };
  return { fn, calls };
}

const why = (over = {}) => ['FORMALITY', 'COLOUR', 'PATTERN', 'SEASON', 'CLEAN'].map((rule) => ({
  rule, goes: true, code: 'UNCODED', items: [], reason: `${rule} reason`, ...(over[rule] ?? {}),
}));

const problem = (code, items) => ({ code, message: `${code} message`, items });

/** A card for `s` whose `goes` are `partners`, whose ✗ side is `w`, with `problemsOf(partnerId)` per check. */
function card(partners, problemsOf) {
  const s = item('s', 'Рубашка');
  const f = fakeFetch({
    'GET /items/s/history': { item: s, since: '2026-12-01', changes: [] },
    'GET /items/s/matches': {
      item: s,
      goes: partners.map((p) => ({ item: p, reason: 'ok' })),
      doesNot: [{ item: item('w', 'Кеды', { type: 'SHOES' }), reason: 'no' }],
    },
    'POST /outfits/check': (init) => {
      const [, partner] = JSON.parse(init.body).items;
      if (partner === 'w') {
        return json(200, { ok: false, why: why({ FORMALITY: { goes: false, reason: 'too sporty' } }), problems: [] });
      }
      const problems = problemsOf(partner);
      return json(200, {
        ok: problems.length === 0,
        why: why({ COLOUR: { reason: `colours of ${partner} go` } }),
        problems,
      });
    },
  });
  return { s, f };
}

const goesChecks = (f) =>
  f.calls.filter((c) => c.key === 'POST /outfits/check').map((c) => c.body.items[1]).filter((p) => p !== 'w');

test('the ✓ line skips partners whose verdict is TWO_OF_A_KIND or DRESS_WITH_SEPARATES', async () => {
  const partners = [
    item('t1', 'Футболка'),
    item('d', 'Платье', { type: 'DRESS' }),
    item('j', 'Джинсы', { type: 'BOTTOM' }),
    item('k', 'Юбка', { type: 'BOTTOM' }),
  ];
  const { s, f } = card(partners, (p) =>
    p === 't1' ? [problem('TWO_OF_A_KIND', ['s', 't1'])]
      : p === 'd' ? [problem('DRESS_WITH_SEPARATES', ['d', 's'])]
        : []);
  const x = await loadCardExtras('http://s', s, f.fn);
  assert.deepEqual(x.lines.map((l) => [l.name, l.fits]), [['Джинсы', true], ['Кеды', false]]);
  assert.match(x.lines[0].reason, /colours of j go/);
  assert.match(x.lines[1].reason, /too sporty/);
  assert.equal(x.goesCount, 4, '«все N» still counts every goes');
  assert.deepEqual(goesChecks(f), ['t1', 'd', 'j'], 'stops at the first clean verdict');
});

test('another problem (CLASH, NOT_CLEAN) does not skip the partner', async () => {
  const { s, f } = card([item('j', 'Джинсы', { type: 'BOTTOM' }), item('k', 'Юбка')], () => [problem('NOT_CLEAN', ['j'])]);
  const x = await loadCardExtras('http://s', s, f.fn);
  assert.equal(x.lines[0].name, 'Джинсы');
  assert.deepEqual(goesChecks(f), ['j']);
});

test('none of the first five is wearable → no ✓ line, the ✗ line unchanged, the sixth never asked', async () => {
  const partners = ['a', 'b', 'c', 'd', 'e', 'f'].map((id) => item(id, `Верх ${id}`));
  const { s, f } = card(partners, (p) => (p === 'f' ? [] : [problem('TWO_OF_A_KIND', ['s', p])]));
  const x = await loadCardExtras('http://s', s, f.fn);
  assert.deepEqual(x.lines.map((l) => [l.name, l.fits]), [['Кеды', false]]);
  assert.match(x.lines[0].reason, /too sporty/);
  assert.equal(x.goesCount, 6);
  assert.deepEqual(goesChecks(f), ['a', 'b', 'c', 'd', 'e']);
});
