# Backlog queue

The work of the cloud agents, one task per run, in file order (`scripts/backlog/backlog.py next` picks the first
ready one). How the run works: `docs/backlog/README.md`. Only Aika edits this file by hand; the intake script
appends to the end.

Format of a task (the script parses it; `backlog.py lint` checks it):

- `### ID — title`, then fields, a blank line, the description (at most ~1500 tokens).
- `status`: `todo` | `waiting` (needs Aika; `waits` says what) | `done` | `dropped`. A task is *done* when the
  PR from its branch `claude/<id in lower case>` is merged; nobody edits the status for that.
- `depends`: ids that must be done first. `needs`: `docker` when the cloud image may lack it.
- `paths`: the only files the PR may change (plus `DECISIONS.md`). Globs: `*` within a folder, `**` across folders.
- `verify`: the command that proves the task; `expect`: what it prints or what must be true.
- A title ending in «вид проверяет Aika» builds a draft of something people look at: its logic is tested, its look
  is Aika's to check after the week. The PR says «draft — вид проверяет Aika» and describes the look in words.
  Screens are built only from the components and tokens of `docs/design/DESIGN.md` (theme «уютный блокнот»,
  mockups in `docs/design/mockups/`). Aika approved the look on 25 November 2026; the screen
  tasks follow the mockups. Logic tasks never wait for the look.

Rules for every task (the executor prompt repeats them): existing tests are never changed or deleted, new tests are
new files; `domain/` stays plain Java (no Spring, Jackson, I/O, clock); sizes are integer millimetres; a field a
model answer lacks stays unknown; contract changes go to `api/openapi.yaml` first; a wardrobe rule lives on the
server, the client shows it; no model key, no photos, no real brands; `make test` stays green.

Read first, every task: `intent/01-wardrobe.md` (invariants), `docs/adr/0002-stack-and-hexagon.md`, the classes
named in the task. Test items are invented (`domain/src/test/java/wardrobe/domain/TestItems.java`; add your own
helper in a new file when you need other fields — never edit an existing test file).

## Bugs (taken first)

### WR-159 — The item list's screen padding is lost in the web build
- status: todo
- depends: WR-035
- size: S
- paths: `client/App.tsx`, `client/src/screens/ItemList.tsx`, `client/src/ui/Screen.tsx`, `docs/backlog/reports/screens/WR-159.png`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test && npm run screenshot -- WR-159`
- expect: green; in `docs/backlog/reports/screens/WR-159.png` the title, chips and rows keep a 16 px gap from the left and right edges of the 390 px page

Tech debt `docs/backlog/tech-debt/2026-11-26-WR-035-1.md`: the list screen sets `padding: 16` on a `SafeAreaView`,
and on the web export the content touches the page edges (see `docs/backlog/reports/screens/WR-035.png`). Fix it
the way that works on every platform: keep `SafeAreaView` for the safe area only and put the padding on an inner
`View` — as one small component `client/src/ui/Screen.tsx` (`SafeAreaView` + inner `View` with
`padding: tokens.space.lg`, `flex: 1`, background `paper`), used by the list screen. If the router (WR-126) has
already moved the list to `client/src/screens/ItemList.tsx`, fix it there; otherwise in `client/App.tsx`. Change
nothing else on the screen (its look moves to the components in WR-161). Take the screenshot and look at it before
pushing; name it in the PR («draft — вид проверяет Aika» stays true for the screen).

## Combination rules (intent 01, invariants 3 and 4)

### WR-001 — A colour knows whether it is neutral
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/Colour.java`, `domain/src/test/java/wardrobe/domain/ColourTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.ColourTest'`
- expect: green; every colour of the enum is covered by the test

Add `public boolean neutral()` to `Colour`: BLACK, WHITE, GREY, NAVY, BEIGE, BROWN are neutral; every other colour
is not; UNKNOWN is **not** neutral (we cannot vouch for a colour we do not know — intent 01, invariant 5). Keep it
a field of the enum constants (constructor argument), not a switch somewhere else, so a new colour cannot be added
without deciding. `ColourTest` lists the expected value for **every** constant and fails if a constant is missing
from its table (iterate `Colour.values()`).

### WR-002 — Colour rule: neutrals go with anything, two colours only when they are friends
- status: todo
- depends: WR-001
- size: S
- paths: `domain/src/main/java/wardrobe/domain/match/ColourRule.java`, `domain/src/test/java/wardrobe/domain/match/ColourRuleTest.java`, `domain/src/test/java/wardrobe/domain/match/ColourItems.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.match.ColourRuleTest'`
- expect: green; symmetry and "an item goes with itself" are checked over every pair of colours

`ColourRule implements CombinationRule` (see `FormalityRule` for the shape). Verdict, in this order:
- the same item (same `ItemId`) → yes: an item always goes with itself (intent 01, invariant 3);
- either item's colour is UNKNOWN → no, reason says which item's colour is unknown;
- either colour is neutral → yes;
- same colour → yes;
- the unordered pair is in one constant `FRIENDS` → yes. Starting table (Aika revises it later; write this choice
  in `DECISIONS.md`): BLUE–YELLOW, BLUE–ORANGE, BLUE–PINK, GREEN–PINK, PURPLE–YELLOW, RED–PINK;
- otherwise no, reason names both colours.

Tests in `ColourRuleTest` (helper `ColourItems.item(id, Colour)` in its own new file): the cases above; over all
pairs of `Colour.values()` on two **different** items: `judge(a,b).goes() == judge(b,a).goes()`; two different items
of the same known colour go together, two different items of colour UNKNOWN do not; every item, UNKNOWN colour
included, goes with itself (same `ItemId`).

### WR-003 — Pattern rule: at most one patterned item in a pair
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/match/PatternRule.java`, `domain/src/test/java/wardrobe/domain/match/PatternRuleTest.java`, `domain/src/test/java/wardrobe/domain/match/PatternItems.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.match.PatternRuleTest'`
- expect: green; symmetric over every pair of patterns

`PatternRule implements CombinationRule`: PLAIN goes with anything; two non-plain patterns do not go together,
except an item with itself (the same `ItemId`: an item always goes with itself, invariant 3). UNKNOWN pattern counts
as non-plain. Reasons in plain words ("two patterns: STRIPED and FLORAL"). Tests: the cases, symmetry over all
pairs, self.

### WR-004 — Season rule: two items share at least one season
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/match/SeasonRule.java`, `domain/src/test/java/wardrobe/domain/match/SeasonRuleTest.java`, `domain/src/test/java/wardrobe/domain/match/SeasonItems.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.match.SeasonRuleTest'`
- expect: green; symmetric over all 15×15 non-empty season sets

`SeasonRule implements CombinationRule`: yes when the season sets intersect (reason names a shared season, the
first in enum order), no otherwise (reason names both sets in enum order). Test over every pair of non-empty
subsets of `Season` (15 × 15): symmetric, and goes ⇔ intersection non-empty.

### WR-005 — All rules together: a pair goes only when every rule says yes
- status: todo
- depends: WR-002, WR-003, WR-004
- size: S
- paths: `domain/src/main/java/wardrobe/domain/match/Combination.java`, `domain/src/test/java/wardrobe/domain/match/CombinationTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.match.CombinationTest'`
- expect: green; the verdict lists every failing rule's reason, in a fixed rule order

`Combination implements CombinationRule` holding a `List<CombinationRule>`; `Combination.standard()` = formality,
colour, pattern, season (in that order). `judge`: yes when all say yes (reason "goes: formality, colour, pattern,
season"); otherwise no, reason = the failing rules' reasons joined with "; " in rule order. Start the class doc with
`Pattern: Composite — …. See docs/adr/0002-stack-and-hexagon.md`. Tests: one pair failing two rules shows both
reasons in order; symmetry of `standard()` over a set of at least 20 invented items with varied fields.

### WR-006 — An outfit: one item per body slot, every pair goes, all clean
- status: todo
- depends: WR-005
- size: S
- paths: `domain/src/main/java/wardrobe/domain/outfit/**`, `domain/src/test/java/wardrobe/domain/outfit/**`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.outfit.*'`
- expect: green; each kind of problem has its own test

Package `wardrobe.domain.outfit`: `Outfit` (record, `List<Item>`) and `OutfitCheck.check(Outfit, CombinationRule)`
→ `List<OutfitProblem>` (empty = fine). Problems (a sealed interface of records, each with a plain-words
`message()`): `NotClean(item)` (invariant 1), `TwoOfAKind(type, a, b)` — at most one TOP, BOTTOM, DRESS, OUTERWEAR,
SHOES; ACCESSORY any number; `DressWithSeparates(dress, other)` — a DRESS excludes TOP and BOTTOM; `Clash(a, b,
reason)` for every pair whose verdict is no; `Empty`. An outfit with no BOTTOM and no DRESS is **not** a problem in
version 1 (write in `DECISIONS.md`). Order of the list: as above, pairs in input order.

## Foundations for the screens (taken early so screen work never runs dry)

### WR-035 — Screenshot of the Expo web build in a headless browser
- status: todo
- size: S
- paths: `client/package.json`, `client/package-lock.json`, `client/scripts/screenshot.mjs`, `client/test/screenshot-args.test.mjs`, `docs/backlog/reports/screens/WR-035.png`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; `npm run screenshot -- WR-035` writes `docs/backlog/reports/screens/WR-035.png` showing the item list; the PNG shows the list, not the load error

So screen tasks can look at what they built (the trial of learning-exchange showed that Chrome for Testing is at
`$CHROME_PATH` in the cloud, npm installs `playwright-core`, and `npx expo export --platform web` builds). Add
`playwright-core` as a **dev** dependency (no browser download: it uses `$CHROME_PATH`; locally, the Chrome the
person has). `client/scripts/screenshot.mjs <id> [--route /path]`: builds the web export into a temp folder
(exported with `EXPO_PUBLIC_API_URL=http://localhost:<port in use>`, default 8091, so the page calls the server the
script started), serves
it on a free local port with Node's `http` module (no new server package), starts the server of this repo on port
8091 if nothing answers `GET /items` there (`make dev PORT=8091`) and stops it at the end, opens the page at
390 × 844 (phone width, device scale 2), waits for the list, saves `docs/backlog/reports/screens/<id>.png`, and
exits non-zero with a clear message when Chrome is missing. `npm run screenshot` in `package.json`. The argument
parsing and the output path are a pure function, tested in `screenshot-args.test.mjs`. CI does not run the
screenshot (no server there); say so in the script's header. Never commit anything but the PNG it names.

### WR-028 — Tokens and components of «уютный блокнот» as code (вид проверяет Aika)
- status: todo
- size: S
- paths: `client/src/ui/**`, `client/test/ui-tokens.test.mjs`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; the test fails when `client/src/ui/tokens.ts` differs from the JSON block of `docs/design/DESIGN.md`

`client/src/ui/tokens.ts`: the JSON block of `docs/design/DESIGN.md` as a typed constant (same names, same values).
`ui-tokens.test.mjs` reads `../docs/design/DESIGN.md`, takes the first ```json block, and compares it deep-equal with
the exported tokens — so a token changes in DESIGN.md first. Then the simple components of the DESIGN.md table as
React Native components in `client/src/ui/` (one file each, names as in the table): `ScreenTitle`, `SectionTitle`,
`PaperCard` (+ `Tape`), `Chip`, `StatusBadge`, `StatusDot`, `Button`, `WhyItFits` (not `ItemThumb`: it shows a
real-looking item and comes with WR-033). Only `View`, `Text`
and `StyleSheet`; no new dependency. Handwritten headings need fonts (`expo-font`): not in this task — use the
system font and write in `DECISIONS.md` that the font waits for an ADR. Pure logic (e.g. status → colour token) in
`client/src/ui/status.ts`, tested.


### WR-126 — A tiny router, a component sheet and a screenshot of any screen
- status: todo
- depends: WR-023, WR-024, WR-025, WR-028, WR-035
- size: S
- paths: `client/App.tsx`, `client/src/nav.ts`, `client/src/screens/**`, `client/scripts/screenshot.mjs`, `client/test/nav.test.mjs`, `docs/backlog/reports/screens/WR-126.png`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; `nav.test.mjs` covers parse/format round trips, unknown routes, push/back/reset; `npm run screenshot -- WR-126 --route '/#/sheet'` waits for the sheet, not for the list

The client will have about ten screens; no navigation library (no new dependency, ADR-0002). Build the smallest
router that lets every later screen task add **one line**.

1. `client/src/nav.ts` (pure, no React/RN imports; Node runs it by stripping types — erasable syntax only, imports
   with the `.ts` extension): `type Route = { name: string; param?: string }`; `parseHash(hash)` — `'#/item/white-shirt'`
   → `{name:'item', param:'white-shirt'}`, `decodeURIComponent` on the param, `''`/`'#'`/`'#/'` → `null`;
   `toHash(route)` (param encoded with `encodeURIComponent`, so `parseHash(toHash(r))` equals `r`); a history as an
   immutable array: `push(h, r)`, `back(h)` (never empties: at the root it returns `h` unchanged), `reset(h, r)` (a
   tab switch: `[r]`), `current(h)`. `type ScreenProps = { route: Route; go(r: Route): void; back(): void;
   reset(r: Route): void }`. `MAIN_ROUTES = ['home', 'wardrobe', 'calendar', 'me']` (the four places of `BottomNav`).
2. `client/src/screens/routes.tsx`: `ROUTES: Record<string, (p: ScreenProps) => React.JSX.Element>` and `DEFAULT_ROUTE`.
   Register `list` (the item list) and `sheet`; set `DEFAULT_ROUTE = { name: 'list' }` (the home task changes it).
   An unknown name renders the default route.
3. Move the item list out of `App.tsx` into `client/src/screens/ItemList.tsx` **without changing its look or
   logic**. Register the `item` (ItemDetails of WR-024/WR-025, param = item id) and `list` (with the status filter
   param of WR-023's chips: `'#/list/IN_WASH'`) routes, replacing their state in `App.tsx`. If the avatar of WR-027
   already exists, register it as `me` the same way. Never edit their tests.
4. `App.tsx`: holds the history in `useState`, renders `ROUTES[current.name]` on the `paper` background. On the
   web (guard `typeof window !== 'undefined' && window.location`) the first route comes from `location.hash`, every
   move writes the hash, and a `hashchange` listener resets to the parsed route (browser back works).
5. `client/src/screens/Sheet.tsx` (route `sheet`): a scrollable page titled «Компоненты» that renders
   `SHEET: { name: string; render: () => React.JSX.Element }[]`, each under its name in small `ink-soft` text. Start it
   with the components of WR-028 (one sample each, invented texts). Later component tasks append one entry. It is a
   developer page; no link leads to it.
6. Every screen's root `View` gets `testID="screen"` once its data has loaded (`ItemList` and `Sheet` too). Change
   `client/scripts/screenshot.mjs` (WR-035) to wait for `[data-testid="screen"]` (react-native-web renders `testID`
   so) instead of the list; keep its argument parsing — `client/test/screenshot-args.test.mjs` stays green untouched.

Convention (write it in `DECISIONS.md`): the «‹» back mark of the mockups is a `Pressable` with a `Text` in
`ink-soft`, size `section`, calling `back()` — part of a screen header as drawn, not a new component.
`nav.test.mjs` (new): round trips with spaces, «/» and Cyrillic in the param; null cases; push/back/reset; `back`
at the root. Run `cd client && npm run screenshot -- WR-126 --route '/#/sheet'` once to see that the wait works, and
describe what it shows in the PR; commit it as the first look at the WR-028 components (the component sheet
`#/sheet`).

### WR-127 — The drawn icons of the mockups as data
- status: todo
- size: S
- paths: `client/src/ui/icons.ts`, `client/test/icons.test.mjs`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; the test fails when an icon in `icons.ts` differs from the same icon in `docs/design/mockups/mockups.html`

`HelperTile`, `RoundAction`, `BottomNav` and `StatusSwitch` show small drawn line icons (24 × 24, stroke only). They
are in the approved mockups as `<svg class="ic" viewBox="0 0 24 24"><path d="…"/></svg>` with the style
`fill:none; stroke:currentColor; stroke-width:1.8; stroke-linecap:round; stroke-linejoin:round`. Copy them, do not
redraw them.

`client/src/ui/icons.ts` (pure; erasable TypeScript only): `ICONS` — a readonly record name → path data `d`, for:
`outfit` (Собрать образ), `pairs` (Что с чем носить), `suitcase` (Сборы в поездку), `wash` (Сейчас в стирке /
В стирке), `home`, `wardrobe`, `plus`, `calendar`, `me` (the bottom bar), `wear` (Носка), `want` (Хочу), `trip`
(Поездка / В поездку), `shouldBuy` (Нужно ли?), `clean` (Чистое), `repair` (В ремонт). Also
`iconXml(name, colour)` → the complete SVG markup string (viewBox 0 0 24 24, the stroke style above as attributes,
`stroke` = the given colour) for `SvgXml` of `react-native-svg`; an unknown name throws.

`icons.test.mjs` (new) reads `../docs/design/mockups/mockups.html` as text, finds each icon by the label that
follows its `<svg class="ic"…>…</svg>` (the text up to the next tag, e.g. «Носка», «Главная»; the «+» of the bottom
bar is the svg inside `class="add"`) and checks its `d` equals `ICONS[name]`; it also checks `iconXml` contains the
path and the colour, and escapes nothing it should not. Never edit the mockups (Aika's).

## Statuses and the catalogue (intent 01, invariants 1 and 2)

### WR-007 — Change an item's status through the catalogue
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/ItemCatalog.java`, `domain/src/main/java/wardrobe/domain/ChangeStatus.java`, `domain/src/main/java/wardrobe/domain/UnknownItem.java`, `domain/src/test/java/wardrobe/domain/ChangeStatusTest.java`, `domain/src/test/java/wardrobe/domain/FakeCatalog.java`, `app/src/main/java/wardrobe/app/catalog/InMemoryItemCatalog.java`, `app/src/test/java/wardrobe/app/catalog/**`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.ChangeStatusTest' && ./gradlew :app:test --tests 'wardrobe.app.catalog.*'`
- expect: green; an illegal change leaves the catalogue unchanged; concurrent changes of different items lose none

Extend the port `ItemCatalog` with `Optional<Item> find(ItemId)` and `void replace(Item)` (replace an existing item
by id; unknown id → `UnknownItem`). Use case `ChangeStatus` (domain, plain Java): `Item change(ItemId, ItemStatus)`
— find or throw `UnknownItem`, `withStatus` (throws `IllegalStatusChange`), replace, return the new item.
`InMemoryItemCatalog`: keep the seed items and their order; make it safe for concurrent requests (e.g. a
`LinkedHashMap` guarded by one lock, or `ConcurrentHashMap` plus an id list) — `all()` returns a snapshot. Tests:
`ChangeStatusTest` with a `FakeCatalog` (new test file); in `app/src/test/java/wardrobe/app/catalog/` a test that
8 threads × 100 alternating CLEAN↔IN_WASH changes on 8 different items end in a consistent state.

### WR-008 — REST: change a status, with clear errors
- status: todo
- depends: WR-007
- size: S
- paths: `api/openapi.yaml`, `app/src/main/java/wardrobe/app/web/**`, `app/src/test/java/wardrobe/app/StatusApiTest.java`, `app/src/test/java/wardrobe/app/StatusCorsTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.StatusApiTest'`
- expect: green; 200 / 404 / 409 / 400 each checked against the contract

Contract first: `PUT /items/{id}/status` with body `{"status": "IN_WASH"}` → 200 and the `Item`; unknown id → 404;
a change `ItemStatus` does not allow → 409; a status that is not one of the four → 400. Errors share one schema
`Error {code, message}` (`code`: `UNKNOWN_ITEM`, `ILLEGAL_STATUS_CHANGE`, `BAD_REQUEST`; `message` in plain English
naming the item and both statuses). Add `next` to the `Item` schema and to `ItemView`: the statuses this item may
change to (`ItemStatus.next()`, enum order) — so the client never re-implements the table. Implement with a
`@RestControllerAdvice` mapping `UnknownItem` and `IllegalStatusChange`. `StatusApiTest` (real HTTP like
`ItemsApiTest`) validates every response body against the contract schema and checks that a 409 leaves the item as
it was (`GET /items`). Extend `CorsConfig` to allow PUT (same local origins) and test the preflight (`OPTIONS` with
`Origin: http://localhost:8081` and `Access-Control-Request-Method: PUT` → allowed). Note: the seed catalogue is shared by tests in one Spring context — use items no other test
asserts on, or `@DirtiesContext`.

### WR-009 — REST: filter the list by status
- status: todo
- depends: WR-008
- size: S
- paths: `api/openapi.yaml`, `app/src/main/java/wardrobe/app/web/**`, `app/src/test/java/wardrobe/app/FilterApiTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.FilterApiTest'`
- expect: green; `?status=CLEAN` returns only clean items, an unknown status gives 400 with `Error`

`GET /items?status=CLEAN` (one optional query parameter, contract first). Without it, everything as before. Test
over real HTTP, bodies validated against the contract.

### WR-010 — REST: what goes with this item
- status: todo
- depends: WR-005, WR-008
- size: S
- paths: `api/openapi.yaml`, `app/src/main/java/wardrobe/app/web/**`, `app/src/main/java/wardrobe/app/MatchConfig.java`, `app/src/test/java/wardrobe/app/MatchesApiTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.MatchesApiTest'`
- expect: green; only clean items other than the item itself are listed, each with the rule's reason

`GET /items/{id}/matches` → `{ "item": Item, "goes": [ {item: Item, reason} ], "doesNot": [ {item, reason} ] }`,
both lists over the **clean** items except the item itself, in catalogue order; verdicts from
`Combination.standard()` (one rule in one place: the controller calls the domain, it does not decide). Unknown id →
404 `Error`. The item itself may be in any status (you may ask what goes with a shirt that is in the wash). Contract
first; test over real HTTP with schema validation; one assertion that a pair two rules reject shows both reasons.

## Item cards from saved model answers (intent 01, invariant 5)

### WR-011 — Saved model answers as text fixtures
- status: todo
- size: S
- paths: `domain/src/test/resources/cards/**`, `docs/cards.md`
- verify: `cd domain/src/test/resources/cards && n=0; for f in *.txt; do test -f "${f%.txt}.expected" || { echo "missing ${f%.txt}.expected"; exit 1; }; grep -q "$f" ../../../../../docs/cards.md || { echo "$f not in docs/cards.md"; exit 1; }; n=$((n+1)); done; echo "$n fixtures"`
- expect: prints `N fixtures` with N ≥ 10; every `.txt` has its `.expected` and is listed in `docs/cards.md`

There are no model calls in version 1. Write what a vision model **would** answer for an item photo, as saved text.
First `docs/cards.md`: the format we will ask the model for — one `key: value` per line, keys `type, colour, pattern,
fabric, seasons, formality, name`, `seasons` comma-separated, values in English enum words (case-insensitive) — and
what real answers look like around it. Then at least 10 fixtures `NN-short-name.txt`, invented items, no brands,
no people: 3 clean answers; one wrapped in a Markdown code fence with a sentence before and after; one with Russian
values («хлопок», «зима, весна», «синий»); one with a missing `fabric`; one with a garbled value (`colour: blueish
?`); one with two values for one key; one with extra keys (`brand: …` — must be ignored, and the value must be an
invented word, not a real brand); one empty answer. Each fixture has a sibling `NN-short-name.expected` with the
card a correct parser should produce, one `key: value` per key in the order of `docs/cards.md`: enum keys use the
enum word or `UNKNOWN`; for `name`, `type`, `formality` and `seasons` an unknown value is written `?` (a name may be
the word "Unknown"); `seasons` comma-separated in enum order. These files are append-only once merged and the next
tasks test against them: check each one twice against `docs/cards.md` before pushing.

### WR-012 — Parse a clean model answer into a card draft
- status: todo
- depends: WR-011
- size: S
- paths: `domain/src/main/java/wardrobe/domain/card/**`, `domain/src/test/java/wardrobe/domain/card/CardParserCleanTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.card.CardParserCleanTest'`
- expect: green on the three clean fixtures; plain Java, no JSON library

Package `wardrobe.domain.card`: `CardDraft` (record: name, type, colour, pattern, fabric, seasons, formality —
each may be unknown: use the enums' UNKNOWN where they have one, and `Optional` for `type`, `formality`, `name`,
an empty set for unknown seasons) and `CardParser.parse(String answer)` → `CardDraft`. Version 1: lines
`key: value`, keys and values case-insensitive, whitespace trimmed, enum words in English. The domain has no I/O:
the test reads fixtures with `getResourceAsStream` and compares with the `.expected` files.

### WR-013 — Tolerant parsing: code fences, prose around, Russian words
- status: todo
- depends: WR-012
- size: S
- paths: `domain/src/main/java/wardrobe/domain/card/**`, `domain/src/test/java/wardrobe/domain/card/CardParserTolerantTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.card.CardParserTolerantTest' && ./gradlew :domain:test --tests 'wardrobe.domain.card.*'`
- expect: green on the fenced and the Russian fixtures, and the clean ones still pass

Skip lines that are not `key: value` with a known key (prose, fences, `brand:`). Map Russian words to enum values
through **one** table in `wardrobe.domain.card` (`хлопок`→COTTON, `синий`→BLUE, `зима`→WINTER, …; cover the words
in the fixtures and the obvious neighbours; write the table's scope in `DECISIONS.md`). A word in neither language
stays UNKNOWN — never the closest match.

### WR-014 — Garbled, missing and doubled fields stay unknown, with a list of doubts
- status: todo
- depends: WR-013
- size: S
- paths: `domain/src/main/java/wardrobe/domain/card/**`, `domain/src/test/java/wardrobe/domain/card/CardParserDoubtsTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.card.CardParserDoubtsTest' && ./gradlew :domain:test --tests 'wardrobe.domain.card.*'`
- expect: green on every fixture; each doubt names the key and the raw value; the earlier card tests pass unchanged

Add `CardParser.read(String answer)` → `ParsedCard(CardDraft draft, List<Doubt> doubts)`; `parse` keeps its
signature and returns `read(answer).draft()` (the tests of WR-012/013 must stay green untouched). `Doubt`: record
key, raw value, why: MISSING, UNREADABLE, CONFLICTING. Two different values for one key → UNKNOWN and CONFLICTING (never "the first one wins"). Missing →
MISSING. Empty answer → every field unknown, one doubt per key. Test against every fixture's `.expected` plus the
exact doubts for the garbled, missing, doubled and empty ones.

### WR-015 — Confirm a draft into an item
- status: todo
- depends: WR-014
- size: S
- paths: `domain/src/main/java/wardrobe/domain/card/**`, `domain/src/test/java/wardrobe/domain/card/ConfirmCardTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.card.ConfirmCardTest'`
- expect: green; a draft with an unknown field cannot become an item unless the person supplied that field

`ConfirmCard.confirm(ItemId id, CardDraft draft, Corrections corrections)` → `Item` in status CLEAN. `Corrections`
holds the fields the person set by hand; they win over the draft. If any field is still unknown after corrections
(type, formality, name missing; seasons empty; colour/pattern/fabric UNKNOWN) → `IncompleteCard` listing the keys.
Decide in `DECISIONS.md` whether UNKNOWN colour/pattern/fabric may be confirmed as such — recommendation: not in
version 1 (the rules cannot judge an unknown colour).

## Avatar draft (fit logic under tests; look checked by Aika)

### WR-016 — Measurements of a figure, in millimetres
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/avatar/**`, `domain/src/test/java/wardrobe/domain/avatar/MeasurementsTest.java`, `domain/src/test/java/wardrobe/domain/avatar/TestFigures.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.avatar.MeasurementsTest'`
- expect: green; out-of-range values are rejected with the field's name

Package `wardrobe.domain.avatar`: `Measurements` record, all `int` millimetres: height, shoulders (width), chest,
waist, hips (girths), arm (shoulder to wrist), inseam. Validation ranges (adult, generous): height 1300–2200;
shoulders 300–600; chest 600–1600; waist 450–1500; hips 650–1700; arm 450–800; inseam 600–1000. Also inseam <
height and arm < height. Three invented figures as constants in the test helper `TestFigures` (new file; the later
avatar tasks reuse it) — never Aika's real
measurements (invariant 7). No floating point anywhere (invariant 6).

### WR-017 — A flat figure from proportions: where the lines of the body are
- status: todo
- depends: WR-016
- size: S
- paths: `domain/src/main/java/wardrobe/domain/avatar/**`, `domain/src/test/java/wardrobe/domain/avatar/FigureTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.avatar.FigureTest'`
- expect: green; for every test figure the landmarks are ordered top to bottom and widths follow the girths

`Figure.of(Measurements)` — a front view, origin at the top of the head, y down, millimetres, integer arithmetic
only: landmarks y (head 0, neck, shoulders, chest, waist, hips, crotch = height − inseam, knee, ankle, floor =
height) and half-widths at shoulders, chest, waist, hips (a girth → front width: `girth * 100 / 314 `, rounded down;
write the approximation and its source of error in `DECISIONS.md`). Start the class doc «draft — вид проверяет
Aika». Tests: order of landmarks for the three figures; a wider waist gives a wider waist half-width; the same
input gives the same figure.

### WR-018 — Garment sizes and the fit check
- status: todo
- depends: WR-016
- size: S
- paths: `domain/src/main/java/wardrobe/domain/avatar/**`, `domain/src/test/java/wardrobe/domain/avatar/FitTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.avatar.FitTest'`
- expect: green; each fit note has a boundary test (exactly at the limit and one millimetre past it)

`GarmentSize` (record, `int` mm; each field optional as a size chart may lack it): chest, waist, hips, length,
sleeve, inseam. `Fit.check(Measurements, ItemType, GarmentSize)` → `List<FitNote>` (empty = fits). Notes:
TOO_TIGHT (garment girth < body girth + minimum ease), TOO_LOOSE (> body + maximum ease), SLEEVE_SHORT/LONG,
LEG_SHORT/LONG — per relevant field for the item type. Eases in one table of constants (starting values: minimum
ease chest 40, waist 20, hips 30; maximum ease 200; sleeve and inseam tolerance ±30; write them in `DECISIONS.md`
as Aika's to tune). An absent field gives no note. Integer only.

### WR-019 — Layers: the order clothes are drawn on the avatar
- status: todo
- depends: WR-006
- size: S
- paths: `domain/src/main/java/wardrobe/domain/avatar/**`, `domain/src/test/java/wardrobe/domain/avatar/LayersTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.avatar.LayersTest'`
- expect: green; the order is total and stable, and an outfit with problems is refused

`Layers.order(Outfit)` → the items in drawing order, bottom layer first: SHOES, BOTTOM, TOP or DRESS, OUTERWEAR,
ACCESSORY; within one type, input order. Refuse (`IllegalArgumentException` listing the problems) an outfit for
which `OutfitCheck.check` reports `TwoOfAKind` or `DressWithSeparates` — the avatar does not draw an impossible
outfit; clashes and dirty items are drawn (the person may want to see them). Doc comment «draft — вид проверяет
Aika».

### WR-020 — Where a garment's edges fall on the figure
- status: todo
- depends: WR-017, WR-018
- size: S
- paths: `domain/src/main/java/wardrobe/domain/avatar/**`, `domain/src/test/java/wardrobe/domain/avatar/PlacementTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.avatar.PlacementTest'`
- expect: green; a longer garment ends lower, never above where it starts, never below the floor

`Placement.of(Figure, ItemType, GarmentSize)` → a `Shape` record: top y, bottom y, half-width at top and bottom,
sleeve end y (tops, dresses, outerwear) — all mm. TOP and OUTERWEAR start at the shoulders, DRESS too, BOTTOM at the
waist, SHOES at the ankle; length from the size (absent → a default per type in one table: TOP to the hips, BOTTOM
to the ankle, DRESS to the knee, OUTERWEAR to mid-thigh). Clamp to the floor and say so in a `clamped` flag. Width
from the garment girth if given, else from the figure plus the minimum ease of WR-018. Doc comment «draft — вид
проверяет Aika».

### WR-021 — REST: dress the avatar
- status: todo
- depends: WR-008, WR-019, WR-020
- size: S
- paths: `api/openapi.yaml`, `app/src/main/java/wardrobe/app/web/**`, `app/src/test/java/wardrobe/app/AvatarApiTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.AvatarApiTest'`
- expect: green; the answer lists the figure's landmarks and one shape per item in drawing order, valid against the contract

`POST /avatar/dress` with `{ measurements: {...}, items: [ {id, size: {...}} ] }` → `{ figure: {landmarks…,
widths…}, layers: [ {itemId, type, shape: {...}, fit: [notes]} ] }`, all integers in mm. Unknown item → 404;
invalid measurements → 400 naming the field; an impossible outfit → 409 with the problems; errors use the `Error`
schema of WR-008. Extend `CorsConfig` to allow POST with a JSON body from the local origins and test the preflight
(`Access-Control-Request-Method: POST`, `Access-Control-Request-Headers: content-type`). Contract first; the
controller only calls the domain (`Layers`, `Placement`, `Fit`). Test over real HTTP with schema validation using
the invented figures. Sizes travel in the request in version 1 (no storage of sizes yet; write in `DECISIONS.md`).

## Client (Expo)

### WR-022 — Plain Russian labels for every value the API sends
- status: todo
- size: S
- paths: `client/src/labels.ts`, `client/test/labels.test.mjs`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; the test fails if `api/openapi.yaml` has an enum value without a label

`client/src/labels.ts`: one table per enum (type, colour, pattern, fabric, season, formality, status) → plain
Russian («умеренно-официальный» is not plain: prefer «повседневный», «смарт-кэжуал» with a hint, etc.; write the
choices that are debatable in `DECISIONS.md`). Move nothing out of `items.ts` (its `STATUS_LABEL` stays; reuse it in
`labels.ts` for statuses — one table per thing). `labels.test.mjs` reads `../api/openapi.yaml` as text, extracts
the `enum: [...]` lists **inside `Item.properties` only** (from the line `    Item:` to the next line with the same
four-space indentation or the end of `components.schemas`; later tasks add other schemas with enums, such as
`Error.code`, that are not shown to people) with a regular expression, and checks every value has a non-empty
label. A test fixture with a second schema after `Item` shows those enums are ignored.

### WR-023 — The list screen: filter by status (вид проверяет Aika)
- status: todo
- depends: WR-022, WR-028, WR-035
- size: S
- paths: `client/App.tsx`, `client/src/filter.ts`, `client/test/filter.test.mjs`, `docs/backlog/reports/screens/WR-023.png`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; the filter logic is tested; the PR says «draft — вид проверяет Aika»

Pure logic in `client/src/filter.ts`: `filterByStatus(items, status | 'ALL')` and `countsByStatus(items)` (every
status present, zero included). On the screen: a row of chips «Все · Чистое (n) · В стирке (n) · …» above the
list. Filtering is local (the list is small); the server's `?status=` is for later. No new dependency. The look is a
draft: describe it in words in the PR.

Screenshot (after WR-035): `cd client && npm run screenshot -- WR-023` writes `docs/backlog/reports/screens/WR-023.png`; read it, compare with the mockup of this screen in `docs/design/mockups/mockups.html`, commit the PNG and name it in the PR. The look is still Aika's to approve.

### WR-024 — Item details screen (вид проверяет Aika)
- status: todo
- depends: WR-022, WR-028, WR-035
- size: S
- paths: `client/App.tsx`, `client/src/details.ts`, `client/src/screens/**`, `client/test/details.test.mjs`, `docs/backlog/reports/screens/WR-024.png`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; `describeItem` is tested for every field; the PR says «draft — вид проверяет Aika»

`client/src/details.ts`: `describeItem(item)` → ordered `{label, value}` rows in Russian (from `labels.ts`),
seasons in calendar order. Tapping a row of the list opens a details view (`client/src/screens/ItemDetails.tsx`;
simple state in `App.tsx`, no navigation library — no new dependency). Shows the rows and the status.

Screenshot (after WR-035): `cd client && npm run screenshot -- WR-024` writes `docs/backlog/reports/screens/WR-024.png`; read it, compare with the mockup of this screen in `docs/design/mockups/mockups.html`, commit the PNG and name it in the PR. The look is still Aika's to approve.

### WR-025 — Change the status from the details screen (вид проверяет Aika)
- status: todo
- depends: WR-008, WR-024, WR-028, WR-035
- size: S
- paths: `client/src/api.ts`, `client/src/items.ts`, `client/src/screens/**`, `client/App.tsx`, `client/test/api.test.mjs`, `docs/backlog/reports/screens/WR-025.png`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; buttons come only from the server's `next`; an error's `message` is shown as is

`client/src/api.ts`: `changeStatus(baseUrl, id, status, fetchFn = fetch)` → the updated item, or throws with the
server's `Error.message`. Extend `parseItems` to read `next` (keep it tolerant of its absence for older servers:
then no buttons). Details screen: one button per status in `next` («В стирку», «В ремонт», «В поездку», «Чистое»).
The client does **not** know the transition table (one rule in one place). Test `api.ts` with a fake `fetch`.

Screenshot (after WR-035): `cd client && npm run screenshot -- WR-025` writes `docs/backlog/reports/screens/WR-025.png`; read it, compare with the mockup of this screen in `docs/design/mockups/mockups.html`, commit the PNG and name it in the PR. The look is still Aika's to approve.

### WR-026 — No key and no photo ever lands in the client
- status: todo
- size: S
- paths: `client/test/no-secrets.test.mjs`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green now; the test fails when a file under `client/` (outside node_modules) contains a key-like string or an image of a person

`no-secrets.test.mjs` walks `client/` (skipping `node_modules`, `.expo`, `dist`) and fails on: strings matching
`sk-ant-`, `sk-[A-Za-z0-9]{20,}`, `AIza[0-9A-Za-z_-]{30,}`, `api[_-]?key\s*[:=]`, `Authorization:\s*Bearer\s+[A-Za-z0-9]`
(case-insensitive), and on any `.jpg`, `.jpeg`, `.heic` file (version 1 has no photos; icons are `.png`). The test
must ignore its own file. Put a planted temporary file in `os.tmpdir()` to show the matcher catches each pattern
(test the matcher function, not the real tree, for the positive cases).

### WR-027 — The avatar screen: the dressed doll (вид проверяет Aika)
- status: todo
- depends: WR-021, WR-024, WR-028, WR-033, WR-035
- size: S
- paths: `client/src/avatar/**`, `client/src/screens/**`, `client/App.tsx`, `client/test/avatar.test.mjs`, `docs/backlog/reports/screens/WR-027.png`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; the scaling logic is tested; the PR says «draft — вид проверяет Aika»

The avatar is the drawn doll (Aika, 25 November 2026; a photo try-on is for after the holiday). The doll must look real, not boxy (`docs/design/DESIGN.md`, «Clothes and the doll»). Its template comes from
`python3 docs/design/mockups/garments.py --json`: `doll_bare` (the body), `doll_landmarks` (y of head, shoulders,
chest, waist, hips, crotch, knee, ankle, floor and the centre x) — already in `client/src/ui/garments.data.ts` after
WR-033; never type the landmarks a second time. `client/src/avatar/fit.ts`: `bands(answer, heightPx)` maps the
server's `POST /avatar/dress` landmarks (mm) to pixel bands, and `place(point, bands)` moves a template point
piecewise-linearly between the template's landmarks and the figure's — so a wider waist widens the drawn waist.
Version 1 draws on the doll only what the template has clothes for: a TOP as the shirt and a BOTTOM as the trousers
of the template `doll` (other kinds are listed beside the doll with their fit notes, not drawn on it — write this
in `DECISIONS.md`). FitNote markers sit at the end of the garment edge the note is about (sleeve end, hem), from
the server's shapes. Integer pixels, the drawing order of the answer kept; no fit geometry here — the server
computed it (one rule in one place). Screen `client/src/screens/Avatar.tsx`; one invented figure. If
`client/src/screens/routes.tsx` exists, register the avatar as route `me` there instead of state in `App.tsx`. Tests: a template
landmark maps exactly onto the figure's landmark; points between landmarks stay between; order is kept. Describe the
look in words in the PR.

Screenshot (after WR-035): `cd client && npm run screenshot -- WR-027` writes `docs/backlog/reports/screens/WR-027.png`; read it, compare with the mockup of this screen in `docs/design/mockups/mockups.html`, commit the PNG and name it in the PR. The look is still Aika's to approve.

## UI kit

### WR-033 — Real-looking clothes on the phone: ClothingDrawing (вид проверяет Aika)
- status: todo
- depends: WR-028, WR-035
- size: S
- paths: `client/package.json`, `client/package-lock.json`, `client/src/ui/garments.data.ts`, `client/src/ui/garments.ts`, `client/src/ui/ClothingDrawing.tsx`, `client/src/ui/PaperDoll.tsx`, `client/src/ui/ItemThumb.tsx`, `client/test/garments.test.mjs`, `docs/backlog/reports/screens/WR-033.png`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; the test fails when `garments.data.ts` differs from what `docs/design/mockups/garments.py` draws

Implement ADR-0003 (Accepted). `cd client && npx expo install react-native-svg`.
Generate `client/src/ui/garments.data.ts` from `python3 docs/design/mockups/garments.py --json` (SVG markup per
garment kind with a `{colour}` placeholder, and the doll with `{shirt}` / `{trousers}`; do not change the script —
it is Aika's). `ClothingDrawing({kind, colour, size})` fills the placeholder and renders the markup with
`SvgXml` of `react-native-svg`; `PaperDoll` does the same for the doll (`doll_bare`, `doll`, `doll_landmarks`).
`ItemThumb` (DESIGN.md) shows an item: its cut-out photo when it has one (none in version 1), else
`ClothingDrawing` — never a box. The drawings are the app's fallback; the mockups show the «cut-out photo» look that
real photos will have once background removal is decided (WR-034). Garment kinds
by `ItemType` + a default per type (TOP → shirt, BOTTOM → trousers, DRESS → dress, OUTERWEAR → coat, SHOES → shoes,
ACCESSORY → bag); the mapping is in one place in `client/src/ui/garments.ts` and tested. `garments.test.mjs` runs
`python3 ../docs/design/mockups/garments.py --json` and checks `garments.data.ts` holds exactly that data.

Screenshot (after WR-035): `cd client && npm run screenshot -- WR-033` writes `docs/backlog/reports/screens/WR-033.png`; read it, compare with the mockup of this screen in `docs/design/mockups/mockups.html`, commit the PNG and name it in the PR. The look is still Aika's to approve.

## Our difference: say why, keep statuses, no limits (intent 01, invariants 8 and 9)

### WR-029 — Explain an outfit rule by rule
- status: todo
- depends: WR-005, WR-006
- size: S
- paths: `domain/src/main/java/wardrobe/domain/match/**`, `domain/src/main/java/wardrobe/domain/outfit/**`, `domain/src/test/java/wardrobe/domain/outfit/ExplainTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.outfit.ExplainTest'`
- expect: green; every rule gives exactly one line for an outfit, ✓ or ✗, never an empty reason

The answer to the main complaint about wardrobe apps ("the outfits look random"): `Explain.outfit(Outfit)` →
`List<WhyLine>`, one per rule of `Combination.standard()` plus one for cleanliness, in that fixed order. `WhyLine`
(record): `rule` (FORMALITY, COLOUR, PATTERN, SEASON, CLEAN), `goes`, `code` (an enum per reason, e.g.
`CLOSE_ENOUGH`, `STEPS_APART`, `NEUTRAL`, `FRIENDS`, `SAME_COLOUR`, `NOT_FRIENDS`, `UNKNOWN_COLOUR`, `ONE_PATTERN`,
`TWO_PATTERNS`, `SHARED_SEASON`, `NO_SHARED_SEASON`, `ALL_CLEAN`, `NOT_CLEAN`), `items` (the ids the line is about)
and the English `reason`. A rule's line is ✓ when every pair passes it, else ✗ naming the first failing pair in
input order. The CLEAN line comes from `OutfitCheck`'s `NotClean` problems (✓ when there are none) — never a
second cleanliness check. The codes let the client say it in Russian without re-deciding anything (one rule in one
place). If a rule class has to expose its code, add it there — do not compute it a second time.
The reason codes live in `wardrobe.domain.match` (an enum there); `outfit` uses them — never the other way round
(no package cycle, WR-100).

### WR-030 — REST: check an outfit and say why
- status: todo
- depends: WR-008, WR-029
- size: S
- paths: `api/openapi.yaml`, `app/src/main/java/wardrobe/app/web/**`, `app/src/test/java/wardrobe/app/OutfitCheckApiTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.OutfitCheckApiTest'`
- expect: green; the answer has one `why` line per rule and the problems of `OutfitCheck`, valid against the contract

`POST /outfits/check` with `{ "items": ["id", …] }` → `{ "ok": bool, "why": [WhyLine], "problems": [{code, message,
items}] }`. Unknown id → 404 `Error`; empty list → 400. Contract first (`WhyLine.rule` and `code` as enums). CORS:
POST from the local origins (if WR-021 has not added it yet, add it here with its preflight test). The controller only
calls `Explain` and `OutfitCheck`.

### WR-031 — The client says why in plain Russian
- status: todo
- depends: WR-022, WR-030
- size: S
- paths: `client/src/why.ts`, `client/test/why.test.mjs`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; the test fails when a `WhyLine.code` of `api/openapi.yaml` has no Russian sentence

`client/src/why.ts`: `whyText(line, itemsById)` → `{ mark: '✓' | '✗', title, text }` in Russian from one template
per `code` (e.g. STEPS_APART → «{a} — деловая, {b} на {n} шага проще»), item names and Russian labels from
`labels.ts`. It never decides whether things go together — it only words the server's answer. The test reads the
`code` enum of `WhyLine` from `../api/openapi.yaml` (only that schema) and checks every code has a template; plus
three worded examples.

### WR-032 — No limit on items
- status: todo
- depends: WR-009
- size: S
- paths: `app/src/test/java/wardrobe/app/NoLimitApiTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.NoLimitApiTest'`
- expect: green; a catalogue of 2 000 items comes back whole from `GET /items` and from `GET /items?status=CLEAN`

A test only (intent 01, invariant 9): a `@TestConfiguration` with a `@Primary` `ItemCatalog` of 2 000 invented items
(generated in the test), `GET /items` returns all 2 000 and the clean filter returns exactly the clean ones. If the
code has a cap anywhere, the test fails and the task parks with where the cap is — do not remove a cap without Aika.

## Research (no code; Aika decides)

### WR-034 — How to cut out the background of an item photo for free
- status: todo
- size: S
- paths: `docs/backlog/reports/background-removal.md`
- verify: `f=docs/backlog/reports/background-removal.md; test -f $f && test $(grep -c '^|' $f) -ge 7 && grep -qi 'licen' $f && grep -q 'Решение — за Aika' $f && echo ok`
- expect: prints `ok`; a table of at least 5 options (at least 7 lines starting with `|`), every row with its licence; a recommendation; «Решение — за Aika»

Items will be shown like product photos: the item cut out of its background on a light backing (DESIGN.md). Write a
report — no code, no dependency, nothing installed in the project — on how to cut out the background **for free**:
on the phone or on our own server, with no paid API and no key. Compare at least: Apple Vision subject lifting on
iOS (`VNGenerateForegroundInstanceMaskRequest`), Google ML Kit Subject Segmentation on Android, `rembg` with its
open models (U²-Net, IS-Net, BiRefNet …) on our Java server's machine (as a separate process), background removal
in the browser/JS (e.g. transformers.js models, `@imgly/background-removal`), and one more you find. Columns: where
it runs (device / our server), what it needs (OS version, CPU/GPU, model size), licence of the code **and of the
model weights** (commercial use allowed? AGPL? non-commercial only?), quality on clothes (folds, white on white),
speed, how it fits Expo (works in Expo Go, needs a dev build, a native module), cost (must be 0). Say where each
fact comes from (link) and mark what you could not check from this environment. Remember intent 01: photos are
personal data — prefer options where the photo never leaves the phone or our own server. End with a recommendation
and 2–3 options, and the line «Решение — за Aika». Use only what you can read from here; if a page cannot be
reached, say so in the report.

## Outfits: more rules, suggestions, occasions, weather

### WR-036 — Property tests: every pair rule over random invented items
- status: todo
- size: S
- paths: `domain/src/test/java/wardrobe/domain/RandomItems.java`, `domain/src/test/java/wardrobe/domain/match/PairRulePropertiesTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.match.PairRulePropertiesTest'`
- expect: green; every property runs over all pairs of 200 random items for 3 fixed seeds; a failure names the seed and both items

A test-only task (intent 01, invariants 3, 4 and 8). Read `domain/src/main/java/wardrobe/domain/match/*.java` and
`domain/src/test/java/wardrobe/domain/TestItems.java` first.

`RandomItems` (new public test helper in package `wardrobe.domain`; later tasks reuse it):
- `static Item random(java.util.Random rnd, String id)`: every enum field picked uniformly from all its values
  (`UNKNOWN` included for colour, pattern and fabric), 1–4 distinct seasons, status CLEAN with probability 7/10,
  else one of the other three; name `"random " + id`.
- `static List<Item> catalogue(long seed, int n)`: ids `r0 … r{n-1}`, one `new Random(seed)`. Never an unseeded
  `Random`, never the clock: the same seed gives the same items.

`PairRulePropertiesTest` (package `wardrobe.domain.match`): for each of `FormalityRule`, `ColourRule`,
`PatternRule`, `SeasonRule`, over all ordered pairs of `RandomItems.catalogue(seed, 200)` for seeds 1, 2, 3:
- symmetry: `judge(a, b).goes() == judge(b, a).goes()`;
- self: `judge(a, a).goes()` for every item, `UNKNOWN` fields included;
- determinism: two calls give equal `Verdict`s (record equality, the reason included);
- a reason is never blank, for yes and for no (invariant 8);
- oracles: formality goes ⇔ `stepsTo ≤ 1`; season goes ⇔ the season sets intersect; pattern goes ⇔ same id or at
  least one `PLAIN`; colour, two different items: any `UNKNOWN` → no, otherwise either neutral → yes.

Collect the first 5 failures (rule, property, seed, both items' fields) and fail once with all of them — not tens
of thousands of separate assertions. `Combination` is not part of this task (WR-005 has its own symmetry test).

If a property fails on `main`, a rule has a bug: main code is not in this task's paths, so do not fix it — park the
task with the seed and the failing pair.

### WR-037 — Every fabric says whether it is light, medium or heavy
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/Fabric.java`, `domain/src/main/java/wardrobe/domain/FabricWeight.java`, `domain/src/test/java/wardrobe/domain/FabricWeightTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.FabricWeightTest'`
- expect: green; every constant of `Fabric` is covered and the test fails if one is missing from its table

The weather check (WR-041) needs to know how warm a fabric is. New enum `FabricWeight { LIGHT, MEDIUM, HEAVY,
UNKNOWN }` with `boolean known()` (false only for `UNKNOWN`). `Fabric` gets a constructor argument and
`public FabricWeight weight()` — the same shape as `Colour.neutral()` (read `Colour.java`), so a new fabric cannot be
added without deciding its weight. Starting table:
- LIGHT: COTTON, LINEN, SILK
- MEDIUM: DENIM, KNIT, SYNTHETIC
- HEAVY: WOOL, LEATHER
- UNKNOWN: UNKNOWN (intent 01, invariant 5: never guessed)

Keep the names and the order of the `Fabric` constants (the JSON uses the names; `ItemsApiTest` reads them).
`FabricWeightTest` holds the expected weight of **every** constant in its own table, iterates `Fabric.values()` and
fails when a constant is missing from the table. Write the table in `DECISIONS.md` as Aika's to tune, and the known
coarseness: one weight per fabric, not per item (a thick cotton sweatshirt counts as LIGHT).

### WR-038 — A bigger invented sample wardrobe: 60 items
- status: todo
- size: S
- paths: `app/src/main/java/wardrobe/app/catalog/SampleWardrobe.java`, `app/src/test/java/wardrobe/app/catalog/SampleWardrobeTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.catalog.SampleWardrobeTest'`
- expect: green; exactly 60 items, every count the description lists is pinned

The 7 seed items of `InMemoryItemCatalog` cannot show suggestions, occasions or weather. Add `final class
SampleWardrobe` with `public static List<Item> items()`: 60 invented items, an immutable list in a stable order
(grouped by `ItemType` order). It is plain data: no Spring annotation, not wired anywhere (WR-048 puts it behind a
profile). Do not touch `InMemoryItemCatalog`.

Rules for the data: invented descriptive English names ("Sage linen shirt"), no brands, no shop or person names;
ids kebab-case `[a-z0-9-]+`, unique. Build it from four capsules so that later suggestions find outfits:
- office (SMART_CASUAL / BUSINESS, mostly neutral and plain): ≥ 4 tops (cotton or silk shirts, a wool knit),
  ≥ 3 bottoms (wool trousers, a skirt), ≥ 2 dresses, ≥ 2 leather shoes (one pair with WINTER), ≥ 2 outerwear (a wool
  coat AUTUMN+WINTER, a cotton trench SPRING+AUTUMN);
- weekend (CASUAL / SMART_CASUAL): ≥ 4 tops (one striped, one floral), ≥ 3 bottoms (jeans, chinos), ≥ 2 dresses (one
  summer linen), ≥ 2 shoes (sneakers; boots with WINTER), ≥ 2 outerwear (a synthetic puffer WINTER, a denim jacket
  SPRING+SUMMER+AUTUMN);
- sport (SPORT / CASUAL): ≥ 2 tops, ≥ 2 bottoms, ≥ 2 shoes (one with WINTER), ≥ 1 synthetic jacket AUTUMN+WINTER;
- evening (BUSINESS / FORMAL): ≥ 2 dresses (silk SUMMER, wool WINTER), ≥ 2 shoes, ≥ 1 wool coat, ≥ 2 accessories.
Every capsule has things for SUMMER and for WINTER; neutral colours dominate, each capsule has a few accents that
are friends by `ColourRule.FRIENDS` (read it).

`SampleWardrobeTest` (plain JUnit, no Spring context) pins: exactly 60; ids unique and kebab-case; per type at least
TOP 14, BOTTOM 10, DRESS 6, OUTERWEAR 7, SHOES 9, ACCESSORY 8; at least 44 CLEAN and at least 3 of each other status;
every `Colour`, `Pattern` and `Fabric` except `UNKNOWN` appears; every `Formality` at least 3 times; every `Season`
on at least 15 items; exactly one item with colour `UNKNOWN`, one with pattern `UNKNOWN`, one with fabric `UNKNOWN`
(three different items, none of them CLEAN — they show "never vouched for" without blocking suggestions).

### WR-039 — Whole-outfit rules: accent colours, a complete outfit, accessories
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/outfit/rule/**`, `domain/src/test/java/wardrobe/domain/outfit/rule/WholeRulesTest.java`, `domain/src/test/java/wardrobe/domain/outfit/rule/WholeItems.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.outfit.rule.*'`
- expect: green; each limit has a boundary test (exactly at it and one past it), every code has a test

Pair rules judge two items; these judge an outfit as a whole. New package `wardrobe.domain.outfit.rule`. The rules
take the outfit's items as `List<Item>` (so this task does not wait for WR-006's `Outfit`; callers pass its list).

- `WholeRule` (interface): `WholeVerdict judge(List<Item> items)`. Class doc starts `Pattern: Strategy — one rule
  per way of judging a whole outfit. See docs/adr/0002-stack-and-hexagon.md`.
- `WholeVerdict` (record): `Check check, boolean goes, Code code, List<ItemId> items, String reason`; reason never
  blank (invariant 8); `items` copied. `Check`: ACCENTS, COMPLETE, ACCESSORIES. `Code`: FEW_ACCENTS,
  TOO_MANY_ACCENTS, UNKNOWN_COLOUR, COMPLETE, MISSING_BODY, MISSING_TOP, MISSING_BOTTOM, MISSING_SHOES,
  FEW_ACCESSORIES, TOO_MANY_ACCESSORIES. These names go into `api/openapi.yaml` (WR-049): do not rename them.
- `AccentRule`, `MAX_ACCENTS = 2`: accents are the distinct non-neutral colours (`Colour.neutral()`); one colour on
  two items counts once. Any item with colour `UNKNOWN` → no, UNKNOWN_COLOUR, items = those ids (invariant 5).
  At most 2 → FEW_ACCENTS (reason names the colours, or says all are neutral); more → TOO_MANY_ACCENTS, items = the
  first item of each accent colour in input order, reason names the colours and the limit.
  Public static `List<Colour> AccentRule.accents(List<Item>)` — distinct non-neutral colours in input order
  (UNKNOWN excluded).
- `CompleteRule`: an outfit needs a body (a TOP and a BOTTOM, or a DRESS) and SHOES. Missing ones are checked in
  the order MISSING_BODY (no TOP, BOTTOM or DRESS), MISSING_TOP (a BOTTOM, no TOP, no DRESS), MISSING_BOTTOM (a TOP,
  no BOTTOM, no DRESS), MISSING_SHOES; the code is the first that applies, the reason names everything missing
  ("no bottom and no shoes"), items empty. Otherwise COMPLETE, items = the body and the shoes. This does not change
  `OutfitCheck` (WR-006 decided a missing bottom is not a problem there): this rule is for suggestions and for a
  check the person asks for — write that in `DECISIONS.md`.
- `AccessoryRule`, `MAX_ACCESSORIES = 3`: at most 3 ACCESSORY items → FEW_ACCESSORIES, more →
  TOO_MANY_ACCESSORIES with all accessories as items.
- `WholeRules.standard()` → the three rules in the order accent, complete, accessory; `WholeRules.judgeAll(items)` →
  one verdict per rule in that order.

Status is not judged here (`OutfitCheck` does it: one rule in one place). An empty list: FEW_ACCENTS,
MISSING_BODY, FEW_ACCESSORIES. Tests (helper `WholeItems.item(id, type, colour)` in its own new file): every code;
boundaries 2/3 accents and 3/4 accessories; the order of `judgeAll`; `goes` and `code` do not change over 20
shuffles of the same list (fixed seed). The two limits go in `DECISIONS.md` as Aika's to tune.

### WR-040 — Occasions: office, weekend, evening, sport and the formality each allows
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/occasion/**`, `domain/src/test/java/wardrobe/domain/occasion/OccasionTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.occasion.*'`
- expect: green; the full table occasion × formality (4 × 5) is pinned, and every code has a test

The formality of the outfit as a whole, against what the day asks for. New package `wardrobe.domain.occasion`.
- `Occasion` enum with constructor arguments `min`, `max` (`Formality`, inclusive) and `allows(Formality)`:
  OFFICE SMART_CASUAL–BUSINESS, WEEKEND CASUAL–SMART_CASUAL, EVENING SMART_CASUAL–FORMAL, SPORT SPORT–CASUAL.
  `allows` is the only place this table is read; later tasks (suggestions prefilter, REST) call it.
- `OccasionCheck.judge(List<Item> items, Occasion occasion)` → `OccasionVerdict` (record: `boolean goes, Code code,
  List<ItemId> items, String reason`). `Code`: FITS_OCCASION, TOO_CASUAL, TOO_FORMAL (names go into
  `api/openapi.yaml`, WR-049 — do not rename). Every item counts, shoes and accessories included. Any item below
  `min` → TOO_CASUAL; else any above `max` → TOO_FORMAL; items = every item outside the range (both sides) in input
  order; the reason names each with its formality and the occasion's range. Otherwise FITS_OCCASION, items empty,
  reason "everything is between SMART_CASUAL and BUSINESS, as OFFICE asks". An empty list → FITS_OCCASION with the
  reason "nothing to judge".

It takes `List<Item>`, not `Outfit`, so it does not wait for WR-006. Tests: the 20 cells of the table, each written
out; each code; one item too casual and one too formal → TOO_CASUAL listing both; reasons never blank. Write the
table in `DECISIONS.md` as Aika's to tune.

### WR-041 — Weather as plain arguments: what the day needs, and a check of an outfit
- status: todo
- depends: WR-037
- size: S
- paths: `domain/src/main/java/wardrobe/domain/weather/**`, `domain/src/test/java/wardrobe/domain/weather/WeatherNeedsTest.java`, `domain/src/test/java/wardrobe/domain/weather/WeatherCheckTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.weather.WeatherNeedsTest' && ./gradlew :domain:test --tests 'wardrobe.domain.weather.WeatherCheckTest'`
- expect: green; every band boundary is tested on both sides and every code has a test

No weather service, no API, no clock: the caller passes the weather in. New package `wardrobe.domain.weather`.
- `Weather(int celsius, boolean rain, boolean snow)`: celsius in −60…60 inclusive, else `IllegalArgumentException`
  naming the value.
- `Outerwear` enum: REQUIRED, OPTIONAL, NOT_WANTED. `WeatherBand` enum with constructor arguments (seasons,
  outerwear) and `static of(int celsius)`: FREEZING ≤ 0 {WINTER} REQUIRED; COLD 1…10 {AUTUMN, WINTER, SPRING}
  REQUIRED; MILD 11…18 {SPRING, AUTUMN} OPTIONAL; WARM 19…25 {SPRING, SUMMER} OPTIONAL; HOT ≥ 26 {SUMMER} NOT_WANTED.
- `WeatherNeeds.of(Weather)` → record (`int celsius, WeatherBand band, Set<Season> seasons, Outerwear outerwear,
  boolean snowShoes`): rain or snow make outerwear REQUIRED in every band (a raincoat in the heat too);
  `snowShoes = snow`. `boolean allowsSeason(Item)` = the item's seasons meet `seasons`.
- `WeatherCheck.judge(List<Item> items, Weather)` → exactly four `WeatherVerdict`s in the order SEASON, OUTERWEAR,
  FABRIC, SHOES. `WeatherVerdict` (record): `Check check, boolean goes, Code code, List<ItemId> items, String
  reason`. `Code`: SEASON_FITS, WRONG_SEASON, OUTERWEAR_OK, OUTERWEAR_MISSING, OUTERWEAR_NOT_WANTED, FABRIC_OK,
  TOO_HEAVY_FOR_HEAT, TOO_LIGHT_FOR_COLD, UNKNOWN_FABRIC, SHOES_OK, SHOES_NOT_FOR_SNOW (names go into
  `api/openapi.yaml`, WR-049 — do not rename).
  - SEASON: every item (accessories too) passes `allowsSeason`, else WRONG_SEASON with the items that do not.
  - OUTERWEAR: REQUIRED and no OUTERWEAR → OUTERWEAR_MISSING (the reason says why: the temperature, or rain/snow);
    NOT_WANTED and some OUTERWEAR → OUTERWEAR_NOT_WANTED with those items; else OUTERWEAR_OK.
  - FABRIC (uses `Fabric.weight()` of WR-037 — the one table): in HOT, TOP/BOTTOM/DRESS/OUTERWEAR that are HEAVY →
    TOO_HEAVY_FOR_HEAT; in FREEZING, OUTERWEAR that is LIGHT → TOO_LIGHT_FOR_COLD; failing that, a judged item whose
    weight is UNKNOWN → UNKNOWN_FABRIC (never vouched for); else FABRIC_OK. In other bands → FABRIC_OK, reason
    "fabric weight is not judged at 15 °C". Shoes and accessories are never judged by fabric.
  - SHOES: snow and a SHOES item without WINTER → SHOES_NOT_FOR_SNOW; else SHOES_OK (the reason says which case:
    no snow, winter shoes, or no shoes in the list).

Every reason names the temperature. Tests: boundaries 0/1, 10/11, 18/19, 25/26, and −60/60 accepted, −61/61
rejected; rain makes outerwear REQUIRED in WARM and HOT; each code. Takes `List<Item>`, not `Outfit`. Write the
tables in `DECISIONS.md` as Aika's to tune.

### WR-042 — Varied suggestions: at most two with the same main piece
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/suggest/Diversify.java`, `domain/src/test/java/wardrobe/domain/suggest/DiversifyTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.suggest.DiversifyTest'`
- expect: green; diversity reorders but never returns fewer than `limit` when there are enough candidates

Generated outfits come in a fixed order, so the first ten can all share one shirt. New class in a new package
`wardrobe.domain.suggest`: `static <T> List<T> Diversify.pick(List<T> ordered, Function<T, List<Item>> itemsOf,
int limit, int maxPerMain)`. Generic over `T` so it works for outfits and for ranked outfits (it does not need
WR-006).

- The main piece of a candidate: its first DRESS, else its first TOP, else none.
- Walk `ordered`; take a candidate while its main piece (by `ItemId`) has been taken fewer than `maxPerMain` times;
  candidates without a main piece are never limited; stop at `limit`.
- If fewer than `limit` were taken, append skipped candidates in their original order until `limit`: diversity
  changes the order, it never shrinks the answer.
- `limit < 0` or `maxPerMain < 1` → `IllegalArgumentException`. The input is not changed. Same input → same output.

Tests with `T = List<Item>` (`itemsOf` = identity; invented items in the test): 5 candidates with the same top and
limit 3, maxPerMain 2 → two of them, then the fill; a dress counts as main before a top; candidates with no main
piece; limit 0; limit larger than the input.

### WR-043 — Do not repeat an outfit worn in the last days
- status: todo
- depends: WR-006, WR-066
- size: S
- paths: `domain/src/main/java/wardrobe/domain/suggest/RepeatCheck.java`, `domain/src/main/java/wardrobe/domain/suggest/RepeatVerdict.java`, `domain/src/main/java/wardrobe/domain/suggest/RepeatContext.java`, `domain/src/test/java/wardrobe/domain/suggest/RepeatCheckTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.suggest.RepeatCheckTest'`
- expect: green; the window boundary (a wear exactly `windowDays − 1` days back counts, `windowDays` back does not) is tested

Read `Outfit` (WR-006), `Day`, `WearEvent` and `WearLog` (WR-066) first. A worn outfit is the item ids of one
`WearEvent` on its `Day`; this task only reads such events, it does not log anything (that is WR-071/WR-082).
Package `wardrobe.domain.suggest`; the domain has no clock, so "today" is an argument.

- `RepeatContext` (record): `List<Item> catalogue, List<WearEvent> wears, Day today, int windowDays` (≥ 0, else
  `IllegalArgumentException`; lists copied).
- `RepeatCheck.judge(Outfit candidate, RepeatContext ctx)` → `RepeatVerdict` (record: `boolean goes, Code code,
  List<ItemId> items, String reason`; `Code`: FRESH, REPEATS_OUTFIT — names go into `api/openapi.yaml`, WR-049, do
  not rename).
- A wear counts when `0 ≤ wear.on().daysUntil(today) < windowDays` (today included, future days ignored).
- Compare the sets of non-ACCESSORY item ids: the candidate's from its items; the wear's by looking its ids up in
  `catalogue` (ids not in the catalogue are ignored; accessories are dropped). The same scarf with another outfit
  is not a repeat; the order of items does not matter.
- A match → REPEATS_OUTFIT, items = the repeated ids in the candidate's order, reason "worn together on 2026-11-24,
  2 days ago" (the newest matching wear by day). No match, `windowDays == 0`, no wears, or a candidate with no
  non-accessory item → FRESH with a reason that says which.

Item status is not judged here. Tests: each case above, the window boundary, a future wear, the same items in
another order, an extra accessory, an id missing from the catalogue.

### WR-046 — Outfit generator: clean items into complete outfits, in a fixed order
- status: todo
- depends: WR-005, WR-006
- size: S
- paths: `domain/src/main/java/wardrobe/domain/suggest/OutfitGenerator.java`, `domain/src/main/java/wardrobe/domain/suggest/GenerateRequest.java`, `domain/src/main/java/wardrobe/domain/suggest/ItemNotClean.java`, `domain/src/test/java/wardrobe/domain/suggest/OutfitGeneratorTest.java`, `domain/src/test/java/wardrobe/domain/suggest/GeneratorItems.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.suggest.OutfitGeneratorTest'`
- expect: green; same input gives the same outfits in the same order; every outfit passes `OutfitCheck`; the limit is kept

Read `Combination` (WR-005), `Outfit` and `OutfitCheck` (WR-006) first. Package `wardrobe.domain.suggest`.

`OutfitGenerator(CombinationRule pairs)`; `List<Outfit> generate(List<Item> items, GenerateRequest request)`.
`GenerateRequest` (record): `int limit` (1…1000, else `IllegalArgumentException`), `Optional<ItemId> anchor`,
`boolean outerwearRequired`.

Shape of an outfit: a body (one TOP + one BOTTOM, or one DRESS), one SHOES, then at most one OUTERWEAR and at most
one ACCESSORY. Only items with `availableForOutfit()` (invariant 1). Items inside an outfit are in `ItemType` order
(TOP, BOTTOM, DRESS, OUTERWEAR, SHOES, ACCESSORY).

Order (depth-first, the answer must be reproducible): body choices walk the list in catalogue order — at a TOP,
each BOTTOM in catalogue order; at a DRESS, the dress alone; then SHOES in catalogue order; then OUTERWEAR: "none"
first (unless `outerwearRequired`), then catalogue order; then ACCESSORY: "none" first, then catalogue order.
Prune: when an item is added, `pairs.judge` it with every item already chosen; any no → skip that branch. A full
candidate is kept only when `OutfitCheck.check(outfit, pairs)` is empty — the generator never re-implements a check.
Stop as soon as `limit` outfits are found.

Anchor ("build around this item"): the anchor must be in `items` (else `IllegalArgumentException`) and clean (else
`ItemNotClean`, a `RuntimeException` naming the item and its status — the REST layer maps it to 409). The anchor's
slot is fixed to it: a TOP anchor → bodies are that top with each bottom (no dresses); BOTTOM → each top with it;
DRESS → only it; SHOES → only it; OUTERWEAR → always it ("none" is gone); ACCESSORY → always it.

No item from outside `items` is added; the input list is not changed; an empty answer is a normal answer. Tests
(helper `GeneratorItems` in its own new file, rule `Combination.standard()` and a test rule that says yes to
everything): the exact list of outfits for a 7-item catalogue; determinism; the limit; dirty items never appear;
`outerwearRequired`; each anchor type; an unclean anchor; nothing goes → empty.

### WR-047 — Rank outfits, with a reason for every point
- status: todo
- depends: WR-006, WR-039
- size: S
- paths: `domain/src/main/java/wardrobe/domain/suggest/Ranking.java`, `domain/src/main/java/wardrobe/domain/suggest/RankCriterion.java`, `domain/src/main/java/wardrobe/domain/suggest/Ranked.java`, `domain/src/main/java/wardrobe/domain/suggest/ScoreLine.java`, `domain/src/test/java/wardrobe/domain/suggest/RankingTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.suggest.RankingTest'`
- expect: green; every criterion is tested earned and not earned; ties keep the input order

Ranking only orders outfits that already go (the rules decide goes / does not go); it never rejects one.
- `RankCriterion` enum with a constructor argument `points`: SAME_FORMALITY(2) — all non-ACCESSORY items have the
  same formality; AT_MOST_ONE_ACCENT(1) — at most one distinct non-neutral colour over all items, and no `UNKNOWN`
  colour (uses `AccentRule.accents` and AccentRule's UNKNOWN check of WR-039; no second count); COMMON_SEASON(1) — one season shared by every item; ONE_STATEMENT_PATTERN(1) — exactly one item has a
  pattern other than PLAIN, and no item's pattern is `UNKNOWN`. Names go into `api/openapi.yaml` (WR-049): do not
  rename.
- `ScoreLine` (record): `RankCriterion criterion, boolean earned, int points, String reason` (points =
  `criterion.points()` when earned, else 0; reason never blank: "all are BUSINESS" / "formality ranges from CASUAL
  to SMART_CASUAL").
- `Ranked` (record): `Outfit outfit, int score, List<ScoreLine> lines` — one line per criterion in enum order;
  score = the sum.
- `Ranking.rank(List<Outfit>)` → `List<Ranked>`, score descending, ties in input order (a stable sort).

Use `Colour.neutral()` and `Formality` as they are — no second table of neutrals. Tests: each criterion both
ways, the total, the stable order of ties, an empty list. Write the points in `DECISIONS.md` as Aika's to tune.

### WR-048 — Pick the seed catalogue by profile: the sample wardrobe behind `sample`
- status: todo
- depends: WR-007, WR-038
- size: S
- paths: `app/src/main/java/wardrobe/app/catalog/InMemoryItemCatalog.java`, `app/src/main/java/wardrobe/app/catalog/CatalogConfig.java`, `app/src/test/java/wardrobe/app/SampleProfileApiTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.SampleProfileApiTest' && ./gradlew :app:test --tests 'wardrobe.app.ItemsApiTest' --tests 'wardrobe.app.catalog.*'`
- expect: green; with profile `sample` `GET /items` returns the 60 sample items; without it nothing changes

Read `InMemoryItemCatalog` as WR-007 left it, and `SampleWardrobe` (WR-038).
- `InMemoryItemCatalog` gets a public constructor `InMemoryItemCatalog(List<Item> seed)` (copies the list; two
  items with one id → `IllegalArgumentException`). The no-arg constructor stays and seeds the current 7 items
  (existing tests construct it). Remove `@Component` from the class.
- New `CatalogConfig` (`@Configuration`): `@Bean @Profile("!sample") ItemCatalog` → `new InMemoryItemCatalog()`;
  `@Bean @Profile("sample") ItemCatalog` → `new InMemoryItemCatalog(SampleWardrobe.items())`.
- Later API tests build their own small catalogue with `new InMemoryItemCatalog(list)` as a `@Primary` bean in a
  `@TestConfiguration`; make sure that works next to `CatalogConfig` (WR-032's test does the same).

`SampleProfileApiTest`: `@ActiveProfiles("sample")`, real HTTP like `ItemsApiTest`: 60 items, each valid against
the `Item` schema, ids in the order of `SampleWardrobe.items()`. Check by hand that `SPRING_PROFILES_ACTIVE=sample
make dev PORT=8091` serves the sample (stop it after); write how to run it in `DECISIONS.md` (the Makefile is not
yours to change).

### WR-049 — Contract first: suggestions, occasions, weather
- status: todo
- depends: WR-030
- size: S
- paths: `api/openapi.yaml`, `app/src/test/java/wardrobe/app/SuggestionContractTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.SuggestionContractTest'`
- expect: green; good example bodies validate against each new schema, and the bad ones (unknown code, extra property, celsius 61) do not

Only the contract and a test of it; the endpoints come in WR-052…WR-055 and WR-057 (logging wears is
`/wear`, WR-082). Read `api/openapi.yaml` (`Item`, `Error` of WR-008, `WhyLine` of WR-030). Every new object: `additionalProperties: false`, all properties required.

Schemas: `Occasion` enum [OFFICE, WEEKEND, EVENING, SPORT]; `OccasionRange {occasion, min, max}` (formality enum);
`Weather {celsius: integer −60…60, rain, snow}`; `WeatherNeeds {celsius, band: [FREEZING, COLD, MILD, WARM, HOT],
seasons: [season] uniqueItems, outerwear: [REQUIRED, OPTIONAL, NOT_WANTED], snowShoes}`; `CheckName` enum
[PREFILTER, ACCENTS, COMPLETE, ACCESSORIES, OCCASION, SEASON, OUTERWEAR, FABRIC, SHOES, REPEAT, PAIRS]; `CheckCode` enum
[FEW_ACCENTS, TOO_MANY_ACCENTS, UNKNOWN_COLOUR, COMPLETE, MISSING_BODY, MISSING_TOP, MISSING_BOTTOM, MISSING_SHOES,
FEW_ACCESSORIES, TOO_MANY_ACCESSORIES, FITS_OCCASION, TOO_CASUAL, TOO_FORMAL, SEASON_FITS, WRONG_SEASON,
OUTERWEAR_OK, OUTERWEAR_MISSING, OUTERWEAR_NOT_WANTED, FABRIC_OK, TOO_HEAVY_FOR_HEAT, TOO_LIGHT_FOR_COLD,
UNKNOWN_FABRIC, SHOES_OK, SHOES_NOT_FOR_SNOW, FRESH, REPEATS_OUTFIT, NOT_CLEAN, WRONG_FORMALITY, NO_OUTFIT]; `CheckLine {check,
goes, code, items: [string], reason: minLength 1}`; `ScoreLine {criterion: [SAME_FORMALITY, AT_MOST_ONE_ACCENT,
COMMON_SEASON, ONE_STATEMENT_PATTERN], earned, points ≥ 0, reason}`; `Suggestion {items: [Item] minItems 1, score
≥ 0, scoreLines, checks: [CheckLine], why: [WhyLine]}`; `Rejection {check, code, count ≥ 1}`; `SuggestResult
{suggestions, candidatesTried ≥ 0, rejections, missing: [item type enum]}`;
`FitAnswer {ok, checks: [CheckLine], why: [WhyLine]}`. Add `ITEM_NOT_CLEAN` to `Error.code`.

Paths (errors use `Error`): `GET /occasions` → [OccasionRange]. `GET /weather/needs?celsius&rain&snow` (celsius
required) → WeatherNeeds; 400. `GET /outfits/suggestions?limit&occasion&celsius&rain&snow` (limit 1…20, default
10; all optional; rain/snow default false and need celsius) → SuggestResult; 400. `GET /items/{id}/outfits` with
the same query → SuggestResult; 400, 404, 409 (`ITEM_NOT_CLEAN`). `GET /outfits/today?occasion&celsius&rain&snow`
(occasion and celsius required; the day is the server's today) → SuggestResult with at most 3 suggestions,
none repeating a wear of the last 7 days; 400. `POST /outfits/fit` with `{items:
[id] minItems 1, occasion?, weather?: Weather}` → FitAnswer; 400, 404. Describe in words what each answer means (e.g. `missing`: the item types the wardrobe lacks after the
filters, so nothing could be built).

`SuggestionContractTest` (schemas from `classpath:openapi.yaml`, as `ItemsApiTest` does): hand-written JSON
examples — a full SuggestResult with one Suggestion (valid `Item`s and a valid `WhyLine`), an empty one with
rejections and `missing`, each other new schema once — validate; negative examples (code `MAYBE`, an extra property
on Suggestion, celsius 61, Error with an unknown code) fail.

### WR-050 — Suggest outfits: generator, rules, occasion, weather, repeats, ranking in one place
- status: todo
- depends: WR-039, WR-040, WR-041, WR-042, WR-043, WR-046, WR-047, WR-049
- size: S
- paths: `domain/src/main/java/wardrobe/domain/suggest/Suggest.java`, `domain/src/main/java/wardrobe/domain/suggest/SuggestRequest.java`, `domain/src/main/java/wardrobe/domain/suggest/SuggestResult.java`, `domain/src/main/java/wardrobe/domain/suggest/Suggestion.java`, `domain/src/main/java/wardrobe/domain/suggest/CheckLine.java`, `domain/src/main/java/wardrobe/domain/suggest/Rejection.java`, `domain/src/test/java/wardrobe/domain/suggest/SuggestTest.java`, `domain/src/test/java/wardrobe/domain/suggest/SuggestItems.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.suggest.SuggestTest'`
- expect: green; every suggestion's check lines all say yes; an empty answer says why (rejections or missing types)

The one place that composes the pieces; REST tasks only call it. Read the classes of the depends first.

`Suggest(CombinationRule pairs)`, `Suggest.standard()` = `new Suggest(Combination.standard())`. Constants:
`CANDIDATES = 500`, `MAX_PER_MAIN = 2`, `DEFAULT_REPEAT_DAYS = 7`, `TODAY_LIMIT = 3` (Aika's to tune;
`DECISIONS.md`). `SuggestRequest` (record): `int limit` (1…20), `Optional<ItemId> anchor`, `Optional<Occasion>
occasion`, `Optional<Weather> weather`, `Optional<RepeatContext> repeat` (WR-043: catalogue, wears from the
`WearLog` port (WR-066), today, window in days; empty → no repeat check).

`List<CheckLine> checks(Outfit, Optional<Occasion>, Optional<Weather>, Optional<RepeatContext>)`: in this order —
`WholeRules.judgeAll`, then `OccasionCheck` (if an occasion), then `WeatherCheck` (if weather), then `RepeatCheck`
(if a repeat context). `CheckLine` (record): `String check, boolean goes, String code, List<ItemId> items, String reason`
— check and code are the enum names of the source verdicts (names as in `api/openapi.yaml`, WR-049); check =
`OCCASION` for the occasion check, `REPEAT` for the repeat check.

`SuggestResult suggest(List<Item> catalogue, SuggestRequest r)`:
1. Anchor: find it in the catalogue (absent → `IllegalArgumentException`); not clean → `ItemNotClean` (WR-046).
2. Prefilter the pool, first reason wins: not clean → NOT_CLEAN; occasion given and `!occasion.allows(formality)`
   → WRONG_FORMALITY; weather given and `!needs.allowsSeason(item)` → WRONG_SEASON; outerwear NOT_WANTED and the
   item is OUTERWEAR → OUTERWEAR_NOT_WANTED. Count each as a `Rejection("PREFILTER", code, n)`. If the anchor is
   filtered out → no suggestions, that one rejection, nothing else.
3. `missing`: item types needed but absent from the pool, in `ItemType` order — SHOES if none; OUTERWEAR if
   required and none; when there is no body: TOP and/or BOTTOM (whichever is absent) and DRESS.
4. `OutfitGenerator` with `CANDIDATES`, the anchor, `outerwearRequired` from the weather needs. Without an anchor,
   run the generator once per clean TOP/DRESS of the pool as anchor (mains = their number), limit
   `max(MAX_PER_MAIN, CANDIDATES / mains)`, the candidates concatenated in catalogue order. If the generator returns
   no candidate and `missing` is empty → `Rejection("PAIRS", "NO_OUTFIT", 1)`.
5. Keep candidates whose `checks(...)` all say yes; for each rejected one count its first failing line
   (check, code).
6. `Ranking.rank`, then `Diversify.pick(…, r.limit(), MAX_PER_MAIN)`.

`SuggestResult` (record): `List<Suggestion> suggestions, int candidatesTried, List<Rejection> rejections,
List<ItemType> missing`; rejections by count descending, then check order, then code. `Suggestion` (record):
`Outfit outfit, int score, List<ScoreLine> scoreLines, List<CheckLine> checks`. Tests (helper `SuggestItems` in its
own new file): a small catalogue with an expected best outfit; an occasion and a weather that filter; a repeat
skipped; anchor cases; each `missing` case; rejection counts; no candidate with nothing missing →
PAIRS/NO_OUTFIT; 3 tops that each complete an outfit, limit 3 → 3 different main pieces; determinism.

### WR-051 — Items that go into no outfit, and why
- status: todo
- depends: WR-046
- size: S
- paths: `domain/src/main/java/wardrobe/domain/suggest/Orphans.java`, `domain/src/main/java/wardrobe/domain/suggest/Orphan.java`, `domain/src/test/java/wardrobe/domain/suggest/OrphansTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.suggest.OrphansTest'`
- expect: green; an item with a partner for every slot but no whole outfit is reported with that reason

"Things bought that go with nothing" (intent 01, problem). `Orphans(CombinationRule pairs)`;
`List<Orphan> find(List<Item> catalogue)`: every CLEAN item for which `new OutfitGenerator(pairs)` with that item
as anchor and limit 1 finds nothing — in catalogue order. `Orphan` (record): `Item item, List<ItemType> missing,
String reason`. `missing`: of TOP, BOTTOM, DRESS, SHOES (other than the item's own type), those for which no clean
item of that type goes with it by `pairs`, in `ItemType` order; a TOP or BOTTOM never lists DRESS, and a DRESS
never lists TOP or BOTTOM. Reason names them ("no clean shoes go with it"); when `missing` is empty, "each part goes
with it, but no whole outfit does". Use the generator; do not write a second outfit search. Tests: a lonely
FORMAL item among SPORT things; a top whose only bottom is in the wash; the empty-missing case; a complete
catalogue → no orphans.

### WR-052 — REST: the occasions and their formality ranges
- status: todo
- depends: WR-040, WR-049
- size: S
- paths: `api/openapi.yaml`, `app/src/main/java/wardrobe/app/web/OccasionsController.java`, `app/src/test/java/wardrobe/app/OccasionsApiTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.OccasionsApiTest'`
- expect: green; one entry per `Occasion`, in enum order, valid against the contract

`GET /occasions` (contract of WR-049) → one `OccasionRange` per `Occasion` constant in enum order, from
`Occasion.min()` / `max()` — so the client never keeps a copy of the table (one rule in one place). A new
controller class; it only reads the domain. `OccasionsApiTest` over real HTTP like `ItemsApiTest`: every body valid
against the schema; the answer has exactly as many entries as `Occasion.values()` and matches them. Fix the
contract only if it is wrong, and say so in the PR.

### WR-053 — REST: what the weather asks for
- status: todo
- depends: WR-041, WR-049
- size: S
- paths: `api/openapi.yaml`, `app/src/main/java/wardrobe/app/web/WeatherController.java`, `app/src/main/java/wardrobe/app/web/WeatherErrors.java`, `app/src/test/java/wardrobe/app/WeatherApiTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.WeatherApiTest'`
- expect: green; −5 with snow, 15, 30 with rain each answer as the domain says; bad input gives 400 `Error`

`GET /weather/needs?celsius=-5&rain=false&snow=true` → `WeatherNeeds` (contract of WR-049) from
`WeatherNeeds.of(new Weather(...))`; seasons in enum order. Missing celsius, a non-number, a value outside
−60…60 → 400 with the `Error` schema, code `BAD_REQUEST`, a message naming the parameter. If the existing advice
(WR-008) does not already turn these into that `Error`, add `WeatherErrors` as `@RestControllerAdvice(assignableTypes
= WeatherController.class)`. Over real HTTP, bodies validated against the contract; one test per band.

### WR-054 — REST: suggested outfits, and outfits built around one item
- status: todo
- depends: WR-048, WR-049, WR-050
- size: S
- paths: `api/openapi.yaml`, `app/src/main/java/wardrobe/app/web/SuggestionsController.java`, `app/src/main/java/wardrobe/app/web/SuggestionViews.java`, `app/src/main/java/wardrobe/app/web/SuggestionErrors.java`, `app/src/test/java/wardrobe/app/SuggestionsApiTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.SuggestionsApiTest'`
- expect: green; both endpoints answer as the contract says, 400/404/409 included, and every domain code is in the contract

`GET /outfits/suggestions` and `GET /items/{id}/outfits` (contract of WR-049). Both call
`Suggest.standard().suggest(catalog.all(), request)` with no repeat context; the around-endpoint
passes the id as anchor. The around-endpoint first calls `catalog.find(id)` and throws `UnknownItem` (WR-007) when
absent; only then calls `Suggest`. `SuggestionViews` maps `SuggestResult` to the contract; a suggestion's `why` comes from
`Explain.outfit(outfit)` (WR-029) through the view WR-030 made for `WhyLine` — reuse it. The controller decides
nothing itself (one rule in one place).

Errors with the `Error` schema: limit outside 1…20, an unknown occasion, celsius bad or outside −60…60, rain or snow
without celsius → 400 `BAD_REQUEST`; unknown id → 404 `UNKNOWN_ITEM`; `ItemNotClean` → 409 `ITEM_NOT_CLEAN`. Add
the handlers the existing advice lacks in `SuggestionErrors` (`@RestControllerAdvice(assignableTypes =
SuggestionsController.class)`).

`SuggestionsApiTest`: a `@TestConfiguration` with a `@Primary ItemCatalog` = `new InMemoryItemCatalog(items)`
(WR-048) holding about 12 invented items built in the test, so the expected best outfit is known. Over real HTTP,
every body validated against the contract: plain suggestions; with an occasion; with weather; around a top; around
an item in the wash (409); unknown id (404); each 400. Plus one test that every constant of the domain's code enums
(`WholeVerdict.Code`, `OccasionVerdict.Code`, `WeatherVerdict.Code`, `RepeatVerdict.Code`, `RankCriterion`) is
accepted by the contract: validate a `CheckLine` / `ScoreLine` built with each name against its schema.

### WR-055 — REST: check an outfit for an occasion and the weather
- status: todo
- depends: WR-048, WR-049, WR-050
- size: S
- paths: `api/openapi.yaml`, `app/src/main/java/wardrobe/app/web/FitController.java`, `app/src/main/java/wardrobe/app/web/FitErrors.java`, `app/src/test/java/wardrobe/app/FitApiTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.FitApiTest'`
- expect: green; the answer lists every check line and the pair-rule `why`; `ok` is true only when all of them say yes

The builder screen of the mockups: the person puts items together and asks "does this do for today?".
`POST /outfits/fit` with `{items, occasion?, weather?}` (contract of WR-049) → `FitAnswer`: `checks` from
`Suggest.standard().checks(outfit, occasion, weather, Optional.empty())` (WR-050), `why` from `Explain.outfit`
(WR-029, reuse WR-030's `WhyLine` view), `ok` = every check line and every why line says yes, and `OutfitCheck`
reports no problems. The controller only calls the domain. CORS for POST exists since WR-030.

Errors with `Error`: an empty list, a malformed body, a bad occasion or weather → 400; an unknown id → 404. Add the
handlers the existing advice lacks in `FitErrors` (`@RestControllerAdvice(assignableTypes = FitController.class)`).
`FitApiTest` over real HTTP with bodies validated against the contract. The test builds its catalogue as a
`@TestConfiguration` with a `@Primary new InMemoryItemCatalog(items)` (WR-048) holding a complete outfit (top,
bottom, shoes, coat) of invented items: the complete outfit without occasion or weather → `ok:true`; top, bottom
and shoes with OFFICE and −5 °C, where outerwear is missing (✗ line); an item in the wash (`ok` false); each error.
Note that a seed shirt + trousers pair gives `ok:false` with MISSING_SHOES (the COMPLETE check), so a pair alone
never proves `ok:true`.

### WR-057 — REST: the outfit of the day
- status: todo
- depends: WR-054, WR-072, WR-077
- size: S
- paths: `api/openapi.yaml`, `app/src/main/java/wardrobe/app/web/TodayController.java`, `app/src/main/java/wardrobe/app/web/TodayErrors.java`, `app/src/test/java/wardrobe/app/TodayApiTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.TodayApiTest'`
- expect: green; at most 3 suggestions; an outfit logged as worn in the last 7 days is not suggested again

The home screen of the mockups: «Образ на сегодня» with the weather. `GET /outfits/today?occasion=OFFICE&celsius=-4
&snow=true` (contract of WR-049) → `SuggestResult` from `Suggest.standard().suggest(...)` with `limit =
Suggest.TODAY_LIMIT` and a `RepeatContext` (WR-043) of `catalog.all()`, `wearLog.all()` (the `WearLog` bean,
WR-072), today = `new Day(LocalDate.now(clock).toEpochDay())` with the `Clock` bean of WR-077, and
`Suggest.DEFAULT_REPEAT_DAYS`. Map with `SuggestionViews` (WR-054). The 400s (occasion and celsius required) come from
`TodayErrors`: a `@RestControllerAdvice` limited to `TodayController` mapping a missing or invalid parameter to 400
`Error`. The controller decides nothing.

`TodayApiTest`: a `@TestConfiguration` with a `@Primary ItemCatalog` (`new InMemoryItemCatalog(items)`, WR-048) of
invented items where at least two outfits fit OFFICE at −4 °C with snow, and a `@Primary Clock` fixed on one day.
Over real HTTP with schema validation: the first suggestion; then add a `WearEvent` of its item ids on yesterday's
`Day` through the `WearLog` bean and ask again — it is not suggested; the same wear 8 days back — it may be
suggested again; missing occasion → 400; a day nothing fits (HOT and only wool) → empty suggestions with
rejections. One scenario per test method, `@DirtiesContext(classMode = AFTER_EACH_TEST_METHOD)`.

### WR-059 — REST: items that go into no outfit
- status: todo
- depends: WR-048, WR-051
- size: S
- paths: `api/openapi.yaml`, `app/src/main/java/wardrobe/app/web/OrphansController.java`, `app/src/test/java/wardrobe/app/OrphansApiTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.OrphansApiTest'`
- expect: green; the orphans of a known test catalogue are listed with their missing types and reasons

Contract first: `GET /items/orphans` → `[Orphan {item: Item, missing: [item type enum], reason: minLength 1}]`
(new schema, `additionalProperties: false`). Mind the path order: `/items/orphans` must not be taken for
`/items/{id}`-style routes added by other tasks — test that it is not. The controller calls
`new Orphans(Combination.standard()).find(catalog.all())` (WR-051) and maps it; it decides nothing.
`OrphansApiTest`: a `@TestConfiguration` with a `@Primary ItemCatalog` (`new InMemoryItemCatalog(items)`, WR-048)
of invented items with one lonely FORMAL item and one top whose only bottom is in the wash; over real HTTP with
schema validation.

### WR-060 — Property tests: suggestions over random wardrobes, 2 000 items included
- status: todo
- depends: WR-036, WR-050
- size: S
- paths: `domain/src/test/java/wardrobe/domain/suggest/SuggestPropertiesTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.suggest.SuggestPropertiesTest'`
- expect: green; the properties hold for 20 random wardrobes; 2 000 items are answered within 10 seconds

Test only. Wardrobes from `RandomItems.catalogue(seed, n)` (WR-036), seeds 1…20, n = 80, every `Occasion` and
the weathers −10 with snow, 5 with rain, 15, 30:
- every suggested item is clean and from the catalogue; `OutfitCheck.check(outfit, Combination.standard())` is
  empty; every check line says yes; no more than `limit` suggestions;
- the same request twice → equal results (determinism);
- with an anchor, every suggestion contains it;
- an empty answer always has a rejection or a `missing` type (it says why — invariant 8);
- scores are non-increasing within the first run of suggestions before `Diversify` fills (check against
  `Ranking.rank` of the same outfits).
No limit on items (invariant 9): one wardrobe of 2 000 random items answers `suggest` with limit 20 inside
`assertTimeoutPreemptively(Duration.ofSeconds(10), …)`. If a property or the time fails, do not change main code
(not in paths): park with the seed and the case.

### WR-061 — The sample wardrobe has an outfit for every occasion and weather
- status: todo
- depends: WR-038, WR-050
- size: S
- paths: `app/src/main/java/wardrobe/app/catalog/SampleWardrobe.java`, `app/src/test/java/wardrobe/app/catalog/SampleSuggestionsTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.catalog.SampleSuggestionsTest' && ./gradlew :app:test --tests 'wardrobe.app.catalog.SampleWardrobeTest'`
- expect: green; each of the 4 occasions × 5 weathers gets at least one suggestion from the sample wardrobe

So a demo of the app with the `sample` profile never shows an empty "outfit of the day". `SampleSuggestionsTest`
(plain JUnit): for every `Occasion` × weather in {−10 snow, 5 rain, 15, 22, 30}, `Suggest.standard().suggest(
SampleWardrobe.items(), …)` with limit 3 returns at least one suggestion; on failure the message prints the
rejections and `missing` of that case. If a case fails, change the **fields** of existing items in `SampleWardrobe`
(seasons, colour, formality, fabric) — never the rules, and keep everything `SampleWardrobeTest` pins (exactly 60
items, the counts). List the items you changed and why in the PR.


## Wear log, trips and «стоит ли покупать»

### WR-066 — Days and logs in the domain: Day, wear event, status change
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/Day.java`, `domain/src/main/java/wardrobe/domain/wear/WearEvent.java`, `domain/src/main/java/wardrobe/domain/wear/WearLog.java`, `domain/src/main/java/wardrobe/domain/history/StatusChange.java`, `domain/src/main/java/wardrobe/domain/history/StatusHistory.java`, `domain/src/test/java/wardrobe/domain/DayTest.java`, `domain/src/test/java/wardrobe/domain/LogRecordsTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.DayTest' && ./gradlew :domain:test --tests 'wardrobe.domain.LogRecordsTest'`
- expect: green; `Day` agrees with `java.time.LocalDate` on every day from 1900-01-01 to 2100-12-31; `./gradlew :app:test --tests 'wardrobe.app.ArchitectureTest'` stays green

The wear log, the status history and trips need calendar days. **The domain may not use `java.time`**: the ArchUnit
rule `domainIsPlainJava` in `app/src/test/java/wardrobe/app/ArchitectureTest.java` allows only `java.lang..` and
`java.util..` (and no clock). So the domain gets its own value type; adapters convert with `LocalDate.toEpochDay()`.

1. `wardrobe.domain.Day` — `record Day(long epochDay)` (days since 1970-01-01, like `LocalDate.toEpochDay`),
   `Comparable<Day>`. `static Day of(int year, int month, int dayOfMonth)` (years 1–9999, month 1–12, day valid for
   the month, Gregorian leap years; otherwise `IllegalArgumentException` naming the bad part) using integer
   arithmetic only (e.g. the days-from-civil algorithm); `year()`, `month()`, `dayOfMonth()`; `plusDays(long)`;
   `long daysUntil(Day later)` (= later.epochDay − epochDay, may be negative); `static Day parse(String)` — strict
   `YYYY-MM-DD` (exactly 4-2-2 digits: `2026-2-1`, `2026-02-30`, `2026-02-01T00:00`, blank → IAE); `toString()` is
   the same ISO form, so `parse(d.toString()).equals(d)`.
2. `wardrobe.domain.wear.WearEvent` — record `(Day on, List<ItemId> items)`: not null, items non-empty, no id
   twice (IAE naming the id), list copied (immutable). One event = "these items were worn together on this day".
3. `wardrobe.domain.wear.WearLog` — port (ADR-0002): `void add(WearEvent)`, `List<WearEvent> all()` (in the order
   added, a snapshot).
4. `wardrobe.domain.history.StatusChange` — record `(ItemId item, ItemStatus from, ItemStatus to, Day on)`: not
   null, `from != to` (IAE). Whether the change is allowed is **not** checked here — that is `ItemStatus`'s table,
   one rule in one place.
5. `wardrobe.domain.history.StatusHistory` — port: `void record(StatusChange)`, `List<StatusChange> all()` (in
   the order recorded, a snapshot), and `default List<StatusChange> of(ItemId id)` filtering `all()`.

Tests: `DayTest` — for every day 1900-01-01..2100-12-31, `Day.of(y,m,d).epochDay() == LocalDate.of(y,m,d)
.toEpochDay()` and `toString()` equals `LocalDate.toString()` (tests may use `java.time`; ArchUnit ignores tests);
2024-02-29 valid, 2100-02-29 and 2026-04-31 refused; parse refusals above; `daysUntil` both directions; ordering.
`LogRecordsTest` — `WearEvent` and `StatusChange` validation, immutability of the copied list. No adapters here.

### WR-067 — Price of an item and cost per wear
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/wear/Price.java`, `domain/src/main/java/wardrobe/domain/wear/PriceBook.java`, `domain/src/main/java/wardrobe/domain/wear/CostPerWear.java`, `domain/src/test/java/wardrobe/domain/wear/CostPerWearTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.wear.CostPerWearTest'`
- expect: green; rounding and "never worn" each have their own test; no floating point anywhere

Money is `long` in whole tenge (₸; minor units = whole tenge in version 1, no tiyn — write this in `DECISIONS.md`).
The price is **not** a field of `Item` (adding a component to the record would break every existing `new Item(…)`
in tests); it lives beside it.

- `Price` — record `(long tenge)`, 0 ≤ tenge ≤ 100 000 000 (IAE otherwise). 0 is allowed (a gift).
- `PriceBook` — port: `Optional<Price> of(ItemId)`, `void set(ItemId, Price)`. An item without a price has an
  unknown price — never 0 (intent 01, invariant 5 in spirit: unknown stays unknown).
- `CostPerWear.of(Price price, int timesWorn)` → `Optional<Price>`: empty when `timesWorn == 0` (never worn: the cost
  per wear is not "the full price", it is not defined yet); otherwise `price / timesWorn` rounded half up in
  integer arithmetic (`(tenge + times / 2) / times`); `timesWorn < 0` → IAE.

Tests: 10 000 ₸ worn 3 times → 3 333; 10 000 worn 6 → 1 667 (half up); 5 worn 2 → 3; 0 worn 4 → 0; never worn →
empty; negative times → IAE; Price bounds (−1, 0, 100 000 000, 100 000 001). Times worn is an argument here: who
counts wears is `WearStats` (another task) — do not count wears in this class.

### WR-068 — Candidate item: what I already own that is like it
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/buy/Candidate.java`, `domain/src/main/java/wardrobe/domain/buy/ColourFamily.java`, `domain/src/main/java/wardrobe/domain/buy/Similar.java`, `domain/src/test/java/wardrobe/domain/buy/SimilarTest.java`, `domain/src/test/java/wardrobe/domain/buy/BuyItems.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.buy.SimilarTest'`
- expect: green; every `Colour` has a family (the test iterates `Colour.values()`); similar items come in catalogue order

Package `wardrobe.domain.buy` («стоит ли покупать»). Scope note: intent 01 puts "what to buy" (suggesting purchases)
out of version 1. This feature suggests nothing: it only answers about an item **the person describes herself**
(no shop, no catalogue of products, no model call).

- `Candidate` — record of a card: optional `name` (`Optional<String>`), `type`, `colour`, `pattern`, `fabric`,
  `seasons` (non-empty), `formality`. The person knows what she is looking at: `UNKNOWN` colour, pattern or fabric
  is refused (IAE naming the field). `Item asItem()` → an `Item` with id `ItemId("candidate:new")`, the name or
  "Candidate", status CLEAN — so the existing rules (which take `Item`s) judge it without a second copy of any rule.
- `ColourFamily` — enum DARK_NEUTRAL (BLACK, NAVY, GREY, BROWN), LIGHT_NEUTRAL (WHITE, BEIGE), WARM (RED, PINK,
  ORANGE, YELLOW), COOL (GREEN, BLUE, PURPLE), UNKNOWN (UNKNOWN). `static ColourFamily of(Colour)` is an exhaustive
  `switch` expression **without** `default`, so a new colour does not compile until someone decides its family.
  Write the table in `DECISIONS.md` as Aika's to tune.
- `Similar.to(Candidate, List<Item> owned)` → the owned items with the **same type**, the **same colour family**
  and the **same formality**, in catalogue order. All owned items count, whatever their status (an item in the
  wash is still owned). An owned item of family UNKNOWN is never similar (we cannot vouch for its colour).

Tests (`BuyItems` — a new helper with invented items; do not edit `TestItems`): same type+family+formality →
similar; each of the three differing alone → not similar; an IN_WASH item is similar; NAVY and BLACK are similar,
NAVY and BLUE are not; every `Colour` maps to a family; Candidate refuses UNKNOWN fields; `asItem()` keeps the card.

### WR-069 — Wardrobe gaps: no shoes for BUSINESS
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/buy/Gap.java`, `domain/src/main/java/wardrobe/domain/buy/Gaps.java`, `domain/src/test/java/wardrobe/domain/buy/GapsTest.java`, `domain/src/test/java/wardrobe/domain/buy/GapItems.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.buy.GapsTest'`
- expect: green; the seed-like example yields exactly "no SHOES for SMART_CASUAL" and "no SHOES for BUSINESS"

A gap is a kind of item the wardrobe lacks to complete an outfit at some formality. `Gaps.find(List<Item> owned)`
→ `List<Gap>`; `Gap` record `(ItemType slot, Formality formality, Item example)` with `message()` like
"no SHOES that go with BUSINESS (e.g. White shirt)".

Rule: for each owned item `x` whose type is TOP, BOTTOM or DRESS, the slots it needs are TOP → {BOTTOM, SHOES},
BOTTOM → {TOP, SHOES}, DRESS → {SHOES} (one table, a constant). A need is met when some owned item `y` of that slot
passes the existing formality rule: `new FormalityRule().judge(x, y).goes()` — do **not** compare formality steps
yourself (one rule in one place; `FormalityRule.MAX_STEPS` is package-private on purpose). An unmet need is a gap
`(slot, x.formality(), x)`. One gap per `(slot, formality)` — the first example in catalogue order. Order: by
formality (enum order), then slot (enum order). All owned items count, whatever their status (a gap is about owning,
not about today's laundry — write in `DECISIONS.md`). OUTERWEAR and ACCESSORY neither need nor cause gaps in
version 1.

Tests (`GapItems` helper, new file): a copy of the seed catalogue's cards (`InMemoryItemCatalog`: White shirt TOP
BUSINESS, Navy trousers BOTTOM BUSINESS, Blue jeans BOTTOM CASUAL, Striped T-shirt TOP CASUAL, Beige coat
OUTERWEAR, Green dress DRESS SMART_CASUAL, White sneakers SHOES SPORT) gives exactly [SHOES/SMART_CASUAL (Green
dress), SHOES/BUSINESS (White shirt)]; adding BUSINESS shoes removes both; an empty wardrobe has no gaps; a single
TOP gives a BOTTOM gap and a SHOES gap; dedupe keeps the first example.

### WR-070 — Trip needs: how many of each kind to pack
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/trip/Trip.java`, `domain/src/main/java/wardrobe/domain/trip/TripNeeds.java`, `domain/src/test/java/wardrobe/domain/trip/TripNeedsTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.trip.TripNeedsTest'`
- expect: green; every count rule and every temperature band boundary has a test (exactly at it and one degree past)

Package `wardrobe.domain.trip`. `Trip` — record `(int days, int minTemp, int maxTemp, boolean laundry)`:
temperatures are whole degrees Celsius (expected lows and highs of the whole trip), days 1–60, −50 ≤ minTemp ≤
maxTemp ≤ 50 (IAE naming the field). `TripNeeds.of(Trip)` → record `(Set<Season> seasons, Set<Season> coldestSeasons,
Map<ItemType, Integer> counts)` (EnumSet / EnumMap, enum order).

Seasons from temperatures (one table of bands): t ≤ 0 → WINTER; 1 ≤ t ≤ 15 → SPRING and AUTUMN; t ≥ 16 → SUMMER.
The trip's seasons are the union over every whole degree from minTemp to maxTemp. `coldestSeasons` = the seasons of
minTemp's band alone. Outerwear must suit the coldest day. These trip bands are deliberately a separate table from
WR-041's `WeatherBand` (decision of 26 November: trip counts and temperature bands are their own starting table). Do
not reuse or change `WeatherBand`.

Counts (starting table, write it in `DECISIONS.md` as Aika's to tune; constants in one place):
- TOP: `days` without laundry; `min(days, 4)` with laundry.
- BOTTOM: `ceil(days / 3)` without laundry; `min(ceil(days / 3), 2)` with laundry. Integer arithmetic.
- SHOES: 1.
- OUTERWEAR: 1 when minTemp ≤ 15, else 0.
- DRESS and ACCESSORY: not planned in version 1 (not in the map). Write that in `DECISIONS.md`.

Tests: 1, 3, 4, 7 days with and without laundry; bands at −1/0/1, 15/16; a trip from −5 to 20 has all four
seasons; minTemp 15 vs 16 for outerwear; validation of every field. No items here — choosing items is another task.

### WR-071 — Log what was worn on a day
- status: todo
- depends: WR-066, WR-007
- size: S
- paths: `domain/src/main/java/wardrobe/domain/wear/LogWear.java`, `domain/src/main/java/wardrobe/domain/wear/WearRefused.java`, `domain/src/test/java/wardrobe/domain/wear/LogWearTest.java`, `domain/src/test/java/wardrobe/domain/wear/FakeWearLog.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.wear.LogWearTest'`
- expect: green; a refused log leaves the wear log unchanged

Use case `LogWear(ItemCatalog catalog, WearLog log)` with `WearEvent log(Day on, List<ItemId> items, Day today)`.
Read `WearEvent`, `WearLog`, `Day` (WR-066) and `ItemCatalog.find` / `UnknownItem` (WR-007) first and reuse them.

- `on` after `today` → `WearRefused` ("cannot log wearing on 2026-12-01, it is after today 2026-11-26"). Today is
  an argument: the domain never reads the clock.
- Empty list or an id twice → `WearRefused` (catch the `WearEvent` validation and rethrow, or check first — but
  the rule itself stays in `WearEvent`).
- Any unknown id → `UnknownItem` for the first unknown id in input order; nothing is logged.
- Otherwise append one `WearEvent` and return it.
- The item's status is **not** checked and **not** changed: a past day's status is unknown, and whether wearing
  sends an item to the wash is Aika's open question. Write this in `DECISIONS.md`.
- Logging the same item twice on one day (two events) is allowed; statistics count distinct days.

`FakeWearLog` — a new test helper (a list). Tests: each refusal, with the log still empty afterwards; logging on
today and on a past day; two events on one day both stored, in order.

### WR-072 — In-memory wear log
- status: todo
- depends: WR-066
- size: S
- paths: `app/src/main/java/wardrobe/app/wear/InMemoryWearLog.java`, `app/src/test/java/wardrobe/app/wear/InMemoryWearLogTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.wear.InMemoryWearLogTest'`
- expect: green; 8 threads × 500 adds lose none and `all()` keeps each thread's order

Adapter for the `WearLog` port (WR-066) in `app`: `@Component InMemoryWearLog implements WearLog`, starts empty
(no seed in version 1), safe for concurrent requests (a list guarded by one lock, or `CopyOnWriteArrayList`);
`all()` returns an immutable snapshot that later adds do not change. Memory only — persistence is out of scope for
version 1 (intent 01). Test: plain JUnit (no Spring context needed): concurrency as in `expect`; snapshot does not
change after a later add; order of adds kept for a single thread.

### WR-073 — Wear statistics: times worn, last worn, forgotten, most worn per type
- status: todo
- depends: WR-066
- size: S
- paths: `domain/src/main/java/wardrobe/domain/wear/WearStats.java`, `domain/src/main/java/wardrobe/domain/wear/ItemWear.java`, `domain/src/test/java/wardrobe/domain/wear/WearStatsTest.java`, `domain/src/test/java/wardrobe/domain/wear/WearItems.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.wear.WearStatsTest'`
- expect: green; events outside the period and for unknown ids are ignored; every tie-break has a test

`WearStats.of(List<Item> items, List<WearEvent> events, Optional<Day> from, Day to)` — the period is inclusive;
an empty `from` means "since the first event". `from` after `to` → IAE. Result:

- `List<ItemWear> items()` — one per item, catalogue order: `ItemWear(Item item, int timesWorn, Optional<Day>
  lastWorn, OptionalLong daysSinceLastWorn)`. `timesWorn` = number of **distinct days** in the period on which the
  item was worn (two events on one day count once — write in `DECISIONS.md`); `daysSinceLastWorn` =
  `lastWorn.daysUntil(to)`. Events for ids not in `items` are ignored. All statuses are counted.
- `List<ItemWear> forgotten(int days)` — **clean** items (only they could have been worn: intent 01, invariant 1)
  not worn in the period, or with `daysSinceLastWorn ≥ days`. Order: never worn first (catalogue order), then the
  longest unworn first, ties in catalogue order. `days < 0` → IAE.
- `Map<ItemType, ItemWear> mostWornPerType()` — EnumMap in enum order, only types that have at least one item worn
  at least once in the period: the most worn; tie → the one worn more recently; tie → catalogue order.

This class is the one place that counts wears; cost per wear and REST reuse it. `WearItems` — a new test helper.
Tests: distinct days; period edges (an event exactly on `from` and on `to` counts, one day outside does not); unknown
id ignored; forgotten with an IN_WASH item (excluded), a never-worn clean item (first), the boundary `days` exactly;
most-worn ties both ways; a type with no wear is absent.

### WR-074 — Status timeline: since when, and items stuck in a status
- status: todo
- depends: WR-066
- size: S
- paths: `domain/src/main/java/wardrobe/domain/history/StatusTimeline.java`, `domain/src/main/java/wardrobe/domain/history/Stuck.java`, `domain/src/test/java/wardrobe/domain/history/StatusTimelineTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.history.StatusTimelineTest'`
- expect: green; an item without a matching change is "since unknown", never given a guessed day

Read `StatusChange` and `StatusHistory` (WR-066). Queries over a list of changes (plain functions, no port calls):

- `StatusTimeline.since(Item item, List<StatusChange> changes)` → `Optional<Day>`: the day of the **last** change of
  this item; present only when that change's `to` equals the item's current status. No change, or the last change
  disagrees with the current status → empty (the seed items start in their status with no history: since unknown,
  not guessed — intent 01, invariant 5 in spirit).
- `StatusTimeline.longIn(List<Item> items, List<StatusChange> changes, ItemStatus status, int days, Day asOf)` →
  `Stuck(List<Entry> known, List<Item> sinceUnknown)`; `Entry(Item item, Day since, long days)`. Only items now in
  `status`. Known: `since.daysUntil(asOf) ≥ days`, longest first, ties in catalogue order. Items in `status` with an
  unknown since go to `sinceUnknown` in catalogue order (the client can say «давно, точно неизвестно»). `days < 0`
  → IAE. A change dated after `asOf` makes that item's since unknown for this question (do not count negative
  days).

Tests: since after one, two and three changes; disagreeing last change; longIn boundary (`days` exactly and one
less); ordering and ties; future-dated change; CLEAN works the same as the others.

### WR-075 — ChangeStatus records each change in the status history
- status: todo
- depends: WR-066, WR-007
- size: S
- paths: `domain/src/main/java/wardrobe/domain/ChangeStatus.java`, `domain/src/test/java/wardrobe/domain/ChangeStatusHistoryTest.java`, `domain/src/test/java/wardrobe/domain/FakeStatusHistory.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.ChangeStatusHistoryTest' && ./gradlew :domain:test --tests 'wardrobe.domain.ChangeStatusTest'`
- expect: green; WR-007's `ChangeStatusTest` passes untouched; a refused change records nothing

`ChangeStatus` (WR-007) is the one place where a status changes, so it is the one place that records history.
Add a second constructor `ChangeStatus(ItemCatalog catalog, StatusHistory history, Supplier<Day> today)`
(`java.util.function.Supplier` is allowed in the domain). Keep every constructor WR-007 gave it, with the same
behaviour; they record into a no-op history (a private constant), so `ChangeStatusTest` and the app wiring keep
compiling and passing unchanged.

On a successful change: after `replace`, record `StatusChange(id, old status, new status, today.get())` — exactly
once. Unknown item (`UnknownItem`) or a change the table refuses (`IllegalStatusChange`): nothing is recorded and
`today` is not even asked. Do not check the transition table here — `Item.withStatus` does.

`FakeStatusHistory` — new test helper (a list). Use WR-007's `FakeCatalog`. Tests: one change → one record with the
supplied day; two changes on different days in order; refused change and unknown item record nothing; the old
constructor still changes the status. Do not wire anything in `app` — another task does that.

### WR-076 — In-memory status history
- status: todo
- depends: WR-066
- size: S
- paths: `app/src/main/java/wardrobe/app/history/InMemoryStatusHistory.java`, `app/src/test/java/wardrobe/app/history/InMemoryStatusHistoryTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.history.InMemoryStatusHistoryTest'`
- expect: green; 8 threads × 500 records lose none; snapshots do not change afterwards

`@Component InMemoryStatusHistory implements StatusHistory` (port of WR-066): starts empty (seed items have no
history: their "since" is unknown), thread-safe, `all()` an immutable snapshot in record order; `of(id)` keeps that
order. Memory only. Plain JUnit test, no Spring context: concurrency, snapshot, `of` filtering.

### WR-077 — One ChangeStatus bean and the server's clock
- status: todo
- depends: WR-008
- size: S
- paths: `app/src/main/java/wardrobe/app/StatusConfig.java`, `app/src/main/java/wardrobe/app/ClockConfig.java`, `app/src/main/java/wardrobe/app/web/*.java`, `app/src/test/java/wardrobe/app/StatusWiringTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.StatusWiringTest' && ./gradlew :app:test --tests 'wardrobe.app.StatusApiTest'`
- expect: green; the context holds exactly one `ChangeStatus` bean and one `Clock` in zone Asia/Almaty; WR-008's API test unchanged and green

Wiring only, no behaviour change. Later tasks (status history, trip departures) need every status change in the app
to go through **one** `ChangeStatus` instance built in **one** place.

1. `StatusConfig` (`@Configuration`): `@Bean ChangeStatus changeStatus(ItemCatalog catalog)`. Find how WR-008 got
   its `ChangeStatus` (`grep -rn "ChangeStatus" app/src/main`): if its status controller builds one itself, change
   that controller (a `web/Status*.java` file) to take the bean by constructor injection. If WR-008 declared a bean
   elsewhere, move it into `StatusConfig`. If the code that builds it is in a file these paths do not cover, park
   with "missing: path <file>" — do not widen the task.
2. `ClockConfig`: `@Bean Clock clock()` = `Clock.system(ZoneId.of("Asia/Almaty"))`. "Today" on the server is the
   local date in Almaty (Aika's time zone; write in `DECISIONS.md`). Tests that need a fixed day declare their own
   `@TestConfiguration` with a `@Bean @Primary Clock` (`Clock.fixed(…)`); do not add a property for it.

`StatusWiringTest` (`@SpringBootTest`): exactly one bean of type `ChangeStatus`; the `Clock` bean's zone is
Asia/Almaty; a status change over `PUT /items/{id}/status` (real HTTP, an item no other test asserts on, or
`@DirtiesContext`) is visible through the `ItemCatalog` bean.

### WR-078 — Pack for a trip: choose clean items that suit it
- status: todo
- depends: WR-070
- size: S
- paths: `domain/src/main/java/wardrobe/domain/trip/PackTrip.java`, `domain/src/main/java/wardrobe/domain/trip/PackingList.java`, `domain/src/test/java/wardrobe/domain/trip/PackTripTest.java`, `domain/src/test/java/wardrobe/domain/trip/TripItems.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.trip.PackTripTest'`
- expect: green; only clean items are packed; every shortage is reported, none hidden; the same input gives the same list

`PackTrip.pack(Trip trip, List<Item> items, CombinationRule rule)` → `PackingList(TripNeeds needs, Map<ItemType,
List<Item>> chosen, List<Shortage> shortages)`; `Shortage(ItemType slot, int needed, int found)` with `message()`
("need 5 TOP for this trip, found 3 clean that suit it"). Counts and seasons come from `TripNeeds.of(trip)`
(WR-070) — do not recompute them.

- Only CLEAN items (intent 01, invariant 1: only clean items go on a trip — `ItemStatus` refuses wash → trip).
- An item suits the trip when its seasons intersect `needs.seasons()`; OUTERWEAR must have a season in
  `needs.coldestSeasons()`.
- Order of choosing: BOTTOM first (catalogue order); then TOP — first the tops that go with at least one chosen
  bottom by `rule`, catalogue order; then SHOES the same way against the chosen bottoms; then OUTERWEAR (catalogue
  order). If no bottom was chosen, tops and shoes are taken in catalogue order. A slot with fewer suitable items
  than needed gets all of them and a `Shortage`; a slot needing 0 is absent from `chosen`.
- The rule is an argument (the REST task passes `Combination.standard()`); tests pass a small stub rule. Do not
  judge colours or formality here.

`TripItems` — new helper. Tests: a 3-day trip, no laundry, enough items; an IN_WASH top never chosen; a summer-only
top not chosen for a winter trip; outerwear for a trip from 5 to 25 degrees needs SPRING or AUTUMN; tops that go
with the chosen bottom come first; shortage counts; determinism (two calls → equal lists).

### WR-079 — Go on a trip and come back: all items or none
- status: todo
- depends: WR-007
- size: S
- paths: `domain/src/main/java/wardrobe/domain/trip/TripMoves.java`, `domain/src/main/java/wardrobe/domain/trip/TripRefused.java`, `domain/src/test/java/wardrobe/domain/trip/TripMovesTest.java`, `domain/src/test/java/wardrobe/domain/trip/TripCatalog.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.trip.TripMovesTest'`
- expect: green; when one item cannot move, no item moves

`TripMoves(ItemCatalog catalog, ChangeStatus changeStatus)` (WR-007's use case and port).

- `List<Item> depart(List<ItemId> ids)`: every item goes to ON_TRIP. Empty list or an id twice → IAE. First check
  **all**: unknown id → `UnknownItem` (first in input order); an item whose status cannot become ON_TRIP
  (`ItemStatus.canBecome` — the table, not a copy of it) → collected; if any → `TripRefused(List<String> problems)`
  naming each item and its status ("Blue jeans is IN_WASH: only clean items go on a trip"), nothing changed. Then
  change each through `changeStatus.change(id, ON_TRIP)` — so the history (another task) is recorded in its one
  place.
- `List<Item> comeBack(Map<ItemId, ItemStatus> returns)` (a `LinkedHashMap`, input order kept): each target must be
  CLEAN or IN_WASH (IAE otherwise), each item must be ON_TRIP now (else collected into `TripRefused`); all checked
  first, then all changed.
- Version 1 is one person on one phone: the check-then-change is not atomic against concurrent requests; say so in
  the class doc and in `DECISIONS.md`.

`TripCatalog` — a new in-memory test catalogue (do not edit WR-007's `FakeCatalog`; you may use it if it fits).
Tests: depart three clean items; one IN_WASH among them → refused and all three unchanged; unknown id; duplicates;
come back mixed CLEAN/IN_WASH; a target of IN_REPAIR refused; an item not on a trip refused, others unchanged.

### WR-080 — Pairs and outfits a candidate would open
- status: todo
- depends: WR-068, WR-006
- size: S
- paths: `domain/src/main/java/wardrobe/domain/buy/Opens.java`, `domain/src/test/java/wardrobe/domain/buy/OpensTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.buy.OpensTest'`
- expect: green; a pair or outfit counts only when `OutfitCheck` finds no problem; counts are exact on a hand-checked example

`Opens.with(Candidate c, List<Item> owned, CombinationRule rule)` → record `(List<Pair> pairs, OptionalInt
outfits, List<List<Item>> outfitExamples)`. Only **clean** owned items take part (intent 01, invariant 1). Use the
candidate's `asItem()` (WR-068) and the existing `OutfitCheck.check(Outfit, CombinationRule)` (WR-006): this class
decides nothing itself.

- A pair: the candidate and one clean owned item such that `OutfitCheck.check(new Outfit(List.of(cand, item)),
  rule)` is empty (so two shoes, a dress with a top, or a clash are not pairs). `Pair(Item item, String reason)`
  with the rule's verdict reason. Catalogue order.
- Basic outfits: {TOP, BOTTOM, SHOES} and {DRESS, SHOES}. If the candidate's type is in a basic outfit, `outfits`
  is the number of distinct basic outfits containing the candidate plus clean owned items that `OutfitCheck` passes;
  `outfitExamples` the first three in catalogue order (nested loops in catalogue order). For OUTERWEAR and
  ACCESSORY `outfits` is empty (not part of a basic outfit in version 1 — write in `DECISIONS.md`).
- No limit on items (invariant 9): count without building all outfits in memory at once.
- Do not use `OutfitGenerator` (WR-046): it caps at 1000 outfits (invariant 9 needs an exact count) and adds
  outerwear/accessory variants. Here basic outfits are counted, not generated. Write this in `DECISIONS.md`.

Tests with a stub rule (goes unless both items are in a "clash" set) and with `Combination.standard()` (WR-005) on a
small invented wardrobe whose counts you work out by hand in a comment.

### WR-081 — Should I buy it: a verdict with reasons
- status: todo
- depends: WR-068, WR-069
- size: S
- paths: `domain/src/main/java/wardrobe/domain/buy/ShouldBuy.java`, `domain/src/main/java/wardrobe/domain/buy/BuyVerdict.java`, `domain/src/test/java/wardrobe/domain/buy/ShouldBuyTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.buy.ShouldBuyTest'`
- expect: green; every answer comes with at least three reasons (similar, pairs, gaps); each verdict rule has its own test

`ShouldBuy.judge(Candidate c, List<Item> similar, int pairs, List<Gap> gaps)` → `BuyVerdict(Answer answer,
List<Gap> fills, List<BuyReason> reasons)`. `Answer`: BUY, THINK, SKIP. `BuyReason(Code code, String text)`;
codes: NO_SIMILAR, ALREADY_HAVE_SIMILAR, OPENS_PAIRS, OPENS_NO_PAIRS, FILLS_GAP, FILLS_NO_GAP. The inputs come from
`Similar.to` (WR-068), the pair count of `Opens` (another task; here a plain `int`) and `Gaps.find` (WR-069) — this
class does not recompute them.

- Which gaps it fills: `gap.slot() == c.type()` and `new FormalityRule().judge(c.asItem(), gap.example()).goes()`.
- The answer, rules in this order (one table of thresholds; write it in `DECISIONS.md` as Aika's to tune):
  1. `pairs == 0` → SKIP ("nothing clean to wear it with");
  2. fills at least one gap → BUY;
  3. `similar.size() ≥ 2` → SKIP;
  4. otherwise THINK.
- Reasons (invariant 8: no verdict without reasons): always one about similar items (count and names, or
  NO_SIMILAR), one about pairs (the count), and one per filled gap or a single FILLS_NO_GAP — in that order.
- `pairs < 0` → IAE.

Tests: one per rule, including order (a candidate that fills a gap but opens no pairs is SKIP; one that fills a gap
with two similar owned is BUY); reasons always ≥ 3 and never blank; a SHOES candidate of BUSINESS fills the
"no SHOES for BUSINESS" gap, one of SPORT does not.

### WR-082 — REST: log a wear and read the wear log
- status: todo
- depends: WR-071, WR-072, WR-077
- size: S
- paths: `api/openapi.yaml`, `app/src/main/java/wardrobe/app/web/WearController.java`, `app/src/main/java/wardrobe/app/web/WearErrors.java`, `app/src/main/java/wardrobe/app/web/CorsConfig.java`, `app/src/test/java/wardrobe/app/WearApiTest.java`, `app/src/test/java/wardrobe/app/WearCorsTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.WearApiTest'`
- expect: green; 201 / 400 / 404 checked against the contract; a refused request logs nothing

Contract first (`api/openapi.yaml`, new schemas under `components.schemas`): `POST /wear` with `{ "on":
"2026-11-26", "items": ["white-shirt", "navy-trousers"] }` → 201 `WearEvent {on, items}`; `on` optional (default:
today from the `Clock` bean of WR-077, `LocalDate.now(clock)`); `GET /wear?from=&to=` (both optional, inclusive,
`format: date`) → `[WearEvent]` in the order logged. Errors use WR-008's `Error` schema and codes: unknown id → 404
`UNKNOWN_ITEM` (WR-008's advice already maps `UnknownItem`); `WearRefused`, a bad date, an empty list → 400
`BAD_REQUEST` with the reason in `message` — map `WearRefused` in `WearErrors`
(`@RestControllerAdvice(assignableTypes = WearController.class)`) if no existing advice does.

`WearController` builds `new LogWear(catalog, wearLog)` from the injected beans and converts dates with
`Day.parse` / `new Day(localDate.toEpochDay())` — no date rules in the controller. CORS: if `CorsConfig` does not
allow POST yet, add it for the same local origins with a preflight test in `WearCorsTest` (`OPTIONS`, `Origin:
http://localhost:8081`, `Access-Control-Request-Method: POST`, `Access-Control-Request-Headers: content-type`).

`WearApiTest` (real HTTP like `ItemsApiTest`, bodies validated against the contract): log with and without `on`
(fixed clock via a `@TestConfiguration` `@Primary Clock` in this test), a future date → 400, unknown item → 404 and
`GET /wear` unchanged, filter by `from`/`to`. The Spring context is shared: use `@DirtiesContext` or assert only on
events this test logged.

### WR-083 — REST: wear statistics per item
- status: todo
- depends: WR-072, WR-073, WR-077
- size: S
- paths: `api/openapi.yaml`, `app/src/main/java/wardrobe/app/web/WearStatsController.java`, `app/src/test/java/wardrobe/app/WearStatsApiTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.WearStatsApiTest'`
- expect: green; the body matches the contract; never-worn items have `lastWorn: null`

Contract first: `GET /stats/wear?from=&to=` (`format: date`, both optional; `to` defaults to today from the `Clock`
bean of WR-077) → `{ "from": date|null, "to": date, "items": [ ItemWear ] }`, `ItemWear = { item: Item, timesWorn:
integer ≥ 0, lastWorn: date|null, daysSinceLastWorn: integer|null }`, catalogue order. `from` after `to` or a bad
date → 400 `Error` (`BAD_REQUEST`). The controller calls `WearStats.of(catalog.all(), wearLog.all(), …)` (WR-073)
and maps; it counts nothing itself (one rule in one place). Reuse `ItemView` for `item` (if `ItemView.of` is
package-private, the controller is in the same package `wardrobe.app.web`).

`WearStatsApiTest`: autowire the `WearLog` bean and add invented events directly (no dependency on the POST
endpoint); fixed clock in a `@TestConfiguration`; check counts of distinct days, `lastWorn`, a never-worn item, the
period filter; validate bodies against the contract. Shared context: `@DirtiesContext`.

### WR-084 — REST: forgotten items and most worn per type
- status: todo
- depends: WR-072, WR-073, WR-077, WR-083
- size: S
- paths: `api/openapi.yaml`, `app/src/main/java/wardrobe/app/web/WearHighlightsController.java`, `app/src/test/java/wardrobe/app/WearHighlightsApiTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.WearHighlightsApiTest'`
- expect: green; bodies match the contract; the order is the domain's

Contract first: `GET /stats/forgotten?days=30&to=` (`days` integer ≥ 0, default 30; `to` default today from the
`Clock` of WR-077) → `{ "to": date, "days": n, "items": [ItemWear] }` — the clean items not worn for `days` days, in
`WearStats.forgotten` order (never worn first). `GET /stats/most-worn?from=&to=` → `{ "to": date, "types": [ {
"type": ItemType, "item": ItemWear } ] }` in enum order. Reuse the `ItemWear` schema if WR-083 already added it
(read `api/openapi.yaml` first); if not, add it with exactly the shape `{ item: Item, timesWorn, lastWorn,
daysSinceLastWorn }` so the two tasks agree. Bad parameters → 400 `Error`.

The controller only calls `WearStats` (WR-073). Test over real HTTP with events added to the `WearLog` bean, a fixed
clock, `@DirtiesContext`: an item worn long ago comes after never-worn ones; an IN_WASH seed item (`blue-jeans`) is
never forgotten; most-worn tie broken by the later day.

### WR-085 — REST: set and read an item's price
- status: todo
- depends: WR-067, WR-008
- size: S
- paths: `api/openapi.yaml`, `app/src/main/java/wardrobe/app/price/InMemoryPriceBook.java`, `app/src/main/java/wardrobe/app/web/PriceController.java`, `app/src/test/java/wardrobe/app/PriceApiTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.PriceApiTest'`
- expect: green; 200 / 400 / 404 against the contract; a price never set reads as null, not 0

`@Component InMemoryPriceBook implements PriceBook` (WR-067), thread-safe map, empty at start. Contract first:
`PUT /items/{id}/price` with `{ "tenge": 12000 }` → 200 `ItemPrice { itemId, tenge: integer|null }`;
`GET /items/{id}/price` → 200 `ItemPrice` (`tenge: null` when unknown). Unknown item → 404 `UNKNOWN_ITEM` (check the
id against `ItemCatalog` — use `find` from WR-007, throw `UnknownItem`); negative, too large or non-integer tenge →
400 `BAD_REQUEST`. `tenge` is whole tenge (₸), `format: int64` in the contract. PUT is already allowed by CORS after
WR-008.

Test over real HTTP, bodies validated: set then read; read unknown price → null; 404; 400 for −1 and 100 000 001;
`@DirtiesContext`.

### WR-086 — REST: cost per wear
- status: todo
- depends: WR-085, WR-073, WR-072, WR-077
- size: S
- paths: `api/openapi.yaml`, `app/src/main/java/wardrobe/app/web/CostPerWearController.java`, `app/src/test/java/wardrobe/app/CostPerWearApiTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.CostPerWearApiTest'`
- expect: green; an item without a price or never worn has `perWear: null`; numbers are integers

Contract first: `GET /stats/cost-per-wear?to=` (default today from the `Clock` bean of WR-077) → `{ "to": date, "items": [ { itemId, tenge:
integer|null, timesWorn, perWear: integer|null } ] }`, catalogue order. `timesWorn` from `WearStats.of(…,
Optional.empty(), to)` (WR-073, all wears up to `to`); `perWear` from `CostPerWear.of` (WR-067) only when the price
is known. Nothing is computed in the controller beyond calling these two.

Test: set prices through the `PriceBook` bean, add events through the `WearLog` bean, fixed clock: 10 000 ₸ worn on
3 distinct days → 3 333; worn twice on one day counts once; no price → null; never worn → null. `@DirtiesContext`.

### WR-087 — Record status history in the app and show it
- status: todo
- depends: WR-074, WR-075, WR-076, WR-077
- size: S
- paths: `api/openapi.yaml`, `app/src/main/java/wardrobe/app/StatusConfig.java`, `app/src/main/java/wardrobe/app/web/StatusHistoryController.java`, `app/src/test/java/wardrobe/app/StatusHistoryApiTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.StatusHistoryApiTest'`
- expect: green; a PUT of a status adds exactly one history entry dated by the server clock; the body matches the contract

1. In `StatusConfig` (WR-077) build the `ChangeStatus` bean with the recording constructor of WR-075:
   `new ChangeStatus(catalog, history, () -> new Day(LocalDate.now(clock).toEpochDay()))`, `history` = the
   `InMemoryStatusHistory` bean (WR-076), `clock` = the `Clock` bean (WR-077). Nothing else changes: every status
   change (PUT, trips) now goes through this one bean.
2. Contract first: `GET /items/{id}/history` → `{ "item": Item, "since": date|null, "changes": [ { from, to, on } ]
   }` (statuses as `Item.status` enum, `on` `format: date`), changes oldest first. `since` from
   `StatusTimeline.since` (WR-074). Unknown id → 404 `UNKNOWN_ITEM`.

`StatusHistoryApiTest` (real HTTP, fixed clock via `@TestConfiguration @Primary Clock`, `@DirtiesContext`): a seed
item has `since: null` and no changes; `PUT /items/{id}/status` CLEAN → IN_WASH then IN_WASH → CLEAN gives two
entries with the clock's day and `since` = that day; a refused PUT (409) adds nothing.

### WR-088 — REST: items stuck in the wash (or repair) for N days
- status: todo
- depends: WR-074, WR-076, WR-077
- size: S
- paths: `api/openapi.yaml`, `app/src/main/java/wardrobe/app/web/StuckController.java`, `app/src/test/java/wardrobe/app/StuckApiTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.StuckApiTest'`
- expect: green; known and since-unknown items are separate lists; bodies match the contract

Contract first: `GET /stats/stuck?status=IN_WASH&days=3&asOf=` (`status` one of the four, default IN_WASH; `days`
integer ≥ 0, default 3; `asOf` date, default today from the `Clock` of WR-077) → `{ "status", "days", "asOf",
"known": [ { item: Item, since: date, days: integer } ], "sinceUnknown": [Item] }`. Bad parameters → 400 `Error`.
The controller only calls `StatusTimeline.longIn(catalog.all(), history.all(), …)` (WR-074).

Test: record `StatusChange`s directly into the `StatusHistory` bean (do not depend on the PUT wiring), fixed clock,
`@DirtiesContext`: the seed's `blue-jeans` (IN_WASH, no history) is in `sinceUnknown`; a recorded change into
IN_WASH 5 days ago for an item that is now IN_WASH (change its status through the `ItemCatalog` bean's `replace`)
appears in `known` with `days: 5` for `days=3` and not for `days=6`.

### WR-089 — REST: plan what to pack for a trip
- status: todo
- depends: WR-078, WR-005, WR-008
- size: S
- paths: `api/openapi.yaml`, `app/src/main/java/wardrobe/app/web/TripPlanController.java`, `app/src/main/java/wardrobe/app/web/CorsConfig.java`, `app/src/test/java/wardrobe/app/TripPlanApiTest.java`, `app/src/test/java/wardrobe/app/TripCorsTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.TripPlanApiTest'`
- expect: green; only clean items in the answer; shortages listed; 400 for an invalid trip, all against the contract

Contract first: `POST /trips/plan` with `{ "days": 4, "minTemp": -5, "maxTemp": 8, "laundry": false }` →
`{ "seasons": [Season], "slots": [ { "type", "needed", "items": [Item] } ], "shortages": [ { "type", "needed",
"found", "message" } ] }`, slots in enum order. A plan changes nothing (no status change). Invalid fields → 400
`Error` `BAD_REQUEST` naming the field. The controller calls `PackTrip.pack(trip, catalog.all(),
Combination.standard())` (WR-078, WR-005) and maps. CORS: if `CorsConfig` does not allow POST yet, add it with a
preflight test in `TripCorsTest` (as in WR-021).

Test over the seed catalogue (real HTTP, bodies validated): a 3-day summer trip lists only CLEAN items (never
`blue-jeans`, `beige-coat`, `green-dress`); a long winter trip reports shortages; `days: 0` → 400.

### WR-090 — REST: depart on a trip and come back
- status: todo
- depends: WR-079, WR-077
- size: S
- paths: `api/openapi.yaml`, `app/src/main/java/wardrobe/app/web/TripMovesController.java`, `app/src/main/java/wardrobe/app/web/TripErrors.java`, `app/src/main/java/wardrobe/app/web/CorsConfig.java`, `app/src/test/java/wardrobe/app/TripMovesApiTest.java`, `app/src/test/java/wardrobe/app/TripMovesCorsTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.TripMovesApiTest'`
- expect: green; a refused departure changes no item; 200 / 400 / 404 / 409 against the contract

Contract first: `POST /trips/departures` `{ "items": ["white-shirt", "striped-tee"] }` → 200 `{ "items": [Item] }`
(all now ON_TRIP); `POST /trips/returns` `{ "items": [ { "id": "white-shirt", "status": "IN_WASH" }, … ] }` → 200
`{ "items": [Item] }`. Errors (`Error` of WR-008): unknown id → 404 `UNKNOWN_ITEM`; `TripRefused` → 409
`ILLEGAL_STATUS_CHANGE` with every problem in `message` (map it in `TripErrors`, scoped to this controller); empty
list, duplicates, a return status other than CLEAN/IN_WASH → 400 `BAD_REQUEST`.

The controller builds `new TripMoves(catalog, changeStatus)` (WR-079) with the **`ChangeStatus` bean** of WR-077 —
never `new ChangeStatus(…)` — so history (when wired) records trips too. CORS POST as in WR-089 if not yet allowed
(`TripMovesCorsTest`).

Test over real HTTP, `@DirtiesContext`: depart two clean seed items → ON_TRIP in `GET /items`; depart with
`blue-jeans` (IN_WASH) → 409 and every listed item unchanged; return one CLEAN and one IN_WASH; return an item not
on a trip → 409.

### WR-091 — REST: what the wardrobe lacks
- status: todo
- depends: WR-069, WR-008
- size: S
- paths: `api/openapi.yaml`, `app/src/main/java/wardrobe/app/web/GapsController.java`, `app/src/test/java/wardrobe/app/GapsApiTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.GapsApiTest'`
- expect: green; on the seed catalogue the answer is SHOES for SMART_CASUAL and SHOES for BUSINESS, valid against the contract

Contract first: `GET /wardrobe/gaps` → `{ "gaps": [ { "slot": ItemType, "formality": Formality, "example": Item,
"message": string } ] }` in the domain's order. The controller only calls `Gaps.find(catalog.all())` (WR-069).
Test over real HTTP with schema validation on the seed catalogue (`InMemoryItemCatalog`): exactly the two gaps of
`expect`, in that order. If the seed catalogue has changed since this task was written, work the expected gaps out
from the seed and the rule in WR-069 and write them in the test with a comment — do not change the rule.

### WR-092 — REST: should I buy this?
- status: todo
- depends: WR-080, WR-081, WR-091
- size: S
- paths: `api/openapi.yaml`, `app/src/main/java/wardrobe/app/web/ShouldBuyController.java`, `app/src/main/java/wardrobe/app/web/CorsConfig.java`, `app/src/test/java/wardrobe/app/ShouldBuyApiTest.java`, `app/src/test/java/wardrobe/app/ShouldBuyCorsTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.ShouldBuyApiTest'`
- expect: green; every answer has a verdict, its reasons and the numbers it is based on, valid against the contract; nothing is stored

Contract first: `POST /buy/check` with a candidate card `{ "name"?, "type", "colour", "pattern", "fabric",
"seasons", "formality" }` (enums as in `Item`; UNKNOWN colour/pattern/fabric → 400) → `{ "answer": BUY|THINK|SKIP,
"reasons": [ { code, text } ], "similar": [Item], "pairs": [ { item: Item, reason } ], "outfits": integer|null,
"outfitExamples": [[itemId]], "fills": [Gap] }`. Reuse WR-091's `Gap` schema.
Nothing is stored; the candidate never joins the catalogue.

The controller composes the domain and decides nothing: `Similar.to` (WR-068), `Opens.with(…,
Combination.standard())` (WR-080), `Gaps.find` (WR-069), then `ShouldBuy.judge(c, similar, pairs.size(), gaps)`
(WR-081). CORS POST as in WR-089 if not yet allowed (`ShouldBuyCorsTest`).

Test on the seed catalogue (real HTTP, bodies validated): black plain leather BUSINESS shoes for autumn–spring fill
the BUSINESS shoes gap and pair with the clean White shirt and Navy trousers → BUY (work it out from the seed and
the rules, write the reasoning in a comment; if the result differs, check the rules, not the test data); a second
white business shirt has the White shirt as similar; UNKNOWN colour → 400.


## Items, cards, collections and client logic

### WR-096 — Readable ids from names: one slug rule for items and collections
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/Slugs.java`, `domain/src/test/java/wardrobe/domain/SlugsTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.SlugsTest'`
- expect: green; Russian, Kazakh and Latin names give stable latin ids, a taken id gets the first free suffix

New items (WR-116) and collections (WR-107) need ids made from what the person typed, like the seed ids
`white-shirt`, `navy-trousers` in `app/src/main/java/wardrobe/app/catalog/InMemoryItemCatalog.java`. This task
writes the one rule for that; it changes no existing class.

`wardrobe.domain.Slugs` (plain Java; the ArchUnit test in `app/` allows only `java.lang..` and `java.util..` in
the domain, so no `java.text.Normalizer`): `static String next(String name, Set<String> taken)`.
- Lower-case with `Locale.ROOT`. Latin letters and digits stay. Cyrillic is transliterated through **one** table
  in the class: а→a, б→b, в→v, г→g, д→d, е→e, ё→e, ж→zh, з→z, и→i, й→y, к→k, л→l, м→m, н→n, о→o, п→p, р→r, с→s,
  т→t, у→u, ф→f, х→kh, ц→ts, ч→ch, ш→sh, щ→shch, ъ→(nothing), ы→y, ь→(nothing), э→e, ю→yu, я→ya, and the Kazakh
  letters ә→a, ғ→g, қ→k, ң→n, ө→o, ұ→u, ү→u, һ→h, і→i.
- Every other character (spaces, punctuation, emoji, other alphabets) becomes a hyphen; runs of hyphens collapse
  to one; no hyphen at either end.
- At most 40 characters: cut, then drop a trailing hyphen.
- Nothing left (blank name, only symbols) → `item`.
- If the result is in `taken`, append `-2`, `-3`, … and return the first one not taken (the suffix counts within
  the 40 characters: cut the base so base + suffix ≤ 40).
- Deterministic: the same name and the same `taken` always give the same id. No random, no clock.

Tests in `SlugsTest` (new file): «Белая рубашка» → `belaya-rubashka`; «Қызыл көйлек» → `kyzyl-koylek`;
"Navy  Trousers!!" → `navy-trousers`; "  " → `item`; "★★★" → `item`; a 60-character name is cut to ≤ 40 without a
trailing hyphen; taken {`white-shirt`, `white-shirt-2`} → `white-shirt-3`; a 40-character base that is taken gets a
shorter base and `-2`, total ≤ 40; every result matches `[a-z0-9]+(-[a-z0-9]+)*`. Write the transliteration choice
(simple table, not a standard, Kazakh letters included) in `DECISIONS.md` under «Backlog run (December 2026)».

### WR-097 — Filter and search items in the domain: type, colour, season, status, words of the name
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/ItemQuery.java`, `domain/src/test/java/wardrobe/domain/ItemQueryTest.java`, `domain/src/test/java/wardrobe/domain/QueryItems.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.ItemQueryTest'`
- expect: green; each filter alone, two filters together, the empty query and Russian text search are tested

The wardrobe screen will search and filter («Шкаф» in `docs/design/mockups/mockups.html`). The rule of what a
filter means lives here once; the REST task WR-113 only reads query parameters into an `ItemQuery`.

`wardrobe.domain.ItemQuery` (record): `Set<ItemType> types`, `Set<Colour> colours`, `Set<Season> seasons`,
`Set<ItemStatus> statuses`, `String text` (null or blank = no text filter). Defensive copies; `ItemQuery.all()` =
everything empty. `boolean matches(Item)` and `List<Item> filter(List<Item>)` (keeps the input order, returns a new
list). Meaning:
- an empty set does not filter; within one field the values are alternatives (TOP or DRESS); different fields must
  all hold (AND);
- seasons: an item matches when it shares **at least one** season with the set (a winter-and-spring coat matches
  «winter»);
- text: trimmed, compared case-insensitively with `Locale.ROOT` lower-casing, «ё» treated as «е» on both sides; the
  item matches when **every** word of the text (split on whitespace) is a substring of the name. No fuzzy matching,
  no transliteration («рубашка» does not find "shirt").

Test helper `QueryItems` (new file) with 8–10 invented items covering the fields (Russian and English names, e.g.
«Тёмно-синие брюки», "Striped T-shirt"). Tests: `all()` returns everything in order; each field alone; type + colour
together; a season set that only overlaps; «темно синие» finds «Тёмно-синие брюки»; "SHIRT" finds "Striped T-shirt";
blank text = no filter; the input list is not changed. Write the text rule (all words, substring, ё = е) in
`DECISIONS.md`.

### WR-098 — The contract's item enums are exactly the Java enums
- status: todo
- size: S
- paths: `app/src/test/java/wardrobe/app/ContractEnumsTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.ContractEnumsTest'`
- expect: green now; it fails (naming the property and the differing values) when `api/openapi.yaml` and a domain enum disagree

A test only. Today nothing checks that `api/openapi.yaml` (schema `Item`) lists the same values as the domain
enums; a new colour added on one side only would pass every test. `ContractEnumsTest` (new file in `app/`):
- read the contract as text (it is on the test classpath as `openapi.yaml`, see `app/build.gradle`; or
  `Path.of("../api/openapi.yaml")` — Gradle runs `:app` tests in `app/`). No YAML library: find the block of the
  `Item` schema (from the line `    Item:` to the next line with exactly four spaces of indentation, or the end of the
  file) and, inside it, for each property the first `enum: [ … ]` after the property's name (one line in the current
  file; split on commas, trim);
- compare, value by value and **in order**: `type` ↔ `ItemType`, `colour` ↔ `Colour`, `pattern` ↔ `Pattern`,
  `fabric` ↔ `Fabric`, `seasons` ↔ `Season`, `formality` ↔ `Formality`, `status` ↔ `ItemStatus`. The failure
  message names the property and both lists;
- properties not in this table are ignored (a later task may add enum fields; this test must not block it);
- one small test of the extraction itself on an inline YAML string with a second schema after `Item`, to show
  that enums outside `Item` are not read.

Do not change the contract or the enums in this task; if they disagree today, the test is right — park with the
difference.

### WR-100 — ArchUnit: controllers use ports, domain packages have no cycles
- status: todo
- size: S
- paths: `app/src/test/java/wardrobe/app/PackageRulesTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.PackageRulesTest'`
- expect: green on the current code; rules 1 and 4 are not vacuous

The queue adds packages (`domain.card`, `domain.avatar`, `domain.outfit`, `domain.collection`, controllers in
`app.web`). `ArchitectureTest` covers domain ← app only and must not be edited. New `PackageRulesTest` (ArchUnit
is already a test dependency; same `@AnalyzeClasses(packages = "wardrobe", importOptions =
DoNotIncludeTests)` style):
1. classes in `wardrobe.app.web..` do not depend on `wardrobe.app.catalog..` — a controller talks to a domain port
   (`ItemCatalog`), never to the in-memory adapter;
2. `slices().matching("wardrobe.domain.(*)..")` are free of cycles;
3. `wardrobe.domain.card..` does not depend on `wardrobe.domain.match..`, `..outfit..` or `..avatar..` (a card is
   parsed without knowing the rules);
4. classes annotated `@RestController` reside in `wardrobe.app.web..` and their simple names end with `Controller`.
Use `.allowEmptyShould(true)` only for rules 2 and 3 (their packages may not exist yet); rules 1 and 4 check
classes that exist today (`ItemsController`), so they must not pass vacuously. If a rule fails on code already merged
(for example a `match` ↔ `outfit` cycle), do not weaken it: park with the finding.

### WR-101 — Invented items for client tests
- status: todo
- size: S
- paths: `client/src/fixtures/items.ts`, `client/test/fixtures.test.mjs`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/fixtures.test.mjs && npx tsc --noEmit`
- expect: green; every fixture passes `parseItems`, every value is in the contract, every value of today's enums appears at least once

Client logic tests and later view-models need a shared set of believable items. `client/src/fixtures/items.ts`
exports `FIXTURE_ITEMS` and `fixtureById(id)`. Build the fixtures as `export const FIXTURE_ITEMS: readonly Item[] =
parseItems([...raw objects...])` (`Item` and `parseItems` from `client/src/items.ts`), so a field added to `Item`
later does not break them:
24–30 invented items with Russian names in the spirit of the mockups («Белая рубашка», «Тёмно-синие брюки»,
«Шалфейный джемпер», «Горчичная сумка»), ids in the style `white-shirt`, no brands, no people. Cover every status
(at least 3 not clean), every type (at least two dresses and two accessories), every colour including `UNKNOWN`,
every pattern and fabric including `UNKNOWN`, every formality, items with one season and with all four. Seasons in
calendar order (WINTER, SPRING, SUMMER, AUTUMN), as the server sends them.

`fixtures.test.mjs` (new file): `parseItems(FIXTURE_ITEMS)` succeeds and returns the same length; ids unique; every
value of type, colour, pattern, fabric, seasons, formality and status is one of the `enum` lists of the `Item`
schema read as text from `../api/openapi.yaml` (from the line `    Item:` to the next line with four spaces of
indentation); coverage against a **fixed list in the test** of today's values (so a value added to the contract
later does not turn this red).
Node runs `.ts` by stripping types: use only erasable syntax (no `enum`, no namespaces, no parameter properties).

### WR-102 — Client: one HTTP helper with typed errors, and listItems
- status: todo
- size: S
- paths: `client/src/api/http.ts`, `client/src/api/items.ts`, `client/test/api-http.test.mjs`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/api-http.test.mjs && npx tsc --noEmit`
- expect: green; success, the server's `Error`, a non-JSON error body, a network failure and 204 are each tested with a fake fetch

The client will call many endpoints; each must read errors the same way. `client/src/api/http.ts` (no React):
- `class ApiError extends Error` with readonly fields `status: number` (0 for a network failure), `code: string`,
  `fields: string[]` (empty unless the server sent `fields`), set in the constructor body (no parameter
  properties: Node strips types and accepts only erasable syntax);
- `request(baseUrl, method, path, body?, fetchFn = fetch): Promise<unknown>`: JSON body with
  `content-type: application/json` when `body` is given; 2xx → the parsed JSON, or `undefined` for 204 or an empty
  body; non-2xx → `ApiError` with the server's `code` and `message` when the body is an object with string `code`
  and `message` (the `Error` schema of WR-008), else code `HTTP_<status>` and a message naming the status;
  `fetchFn` rejecting → `ApiError` status 0, code `NETWORK`. No retries, no timers.
- `client/src/api/items.ts`: `listItems(baseUrl, fetchFn = fetch)` = `request(..., 'GET', '/items')` then
  `parseItems` from `client/src/items.ts` (reuse it; do not write a second parser).

Do not touch `App.tsx` (screens belong to other tasks) or `client/src/api.ts` (WR-025 may create it). Tests with a
fake `fetch` (records method, URL, headers and body; returns a `Response` built with `new Response(...)`): the path
is appended to the base URL without a double slash; success; 404 with an `Error` body → `ApiError` code
`UNKNOWN_ITEM`; 500 with an HTML body → code `HTTP_500`; network failure → `NETWORK`; 204 → `undefined`; listItems
rejects a broken item through `parseItems`.

### WR-103 — Client: Russian plurals for counts («1 вещь», «3 вещи», «17 вещей»)
- status: todo
- size: S
- paths: `client/src/plural.ts`, `client/test/plural.test.mjs`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/plural.test.mjs && npx tsc --noEmit`
- expect: green; 0, 1, 2, 4, 5, 11–14, 21, 22, 25, 101, 111 and 1 000 000 give the right form

The mockups show counts everywhere («64 вещи · без ограничений», «17 вещей», «8 вещей», «образов записано»).
`client/src/plural.ts`: `plural(n, one, few, many)` with the Russian rule (n % 10 == 1 and n % 100 != 11 → one;
n % 10 in 2..4 and n % 100 not in 12..14 → few; else many); `countText(n, forms)` → «17 вещей» (number, space,
word); a ready `ITEM_FORMS = ['вещь', 'вещи', 'вещей']` and `itemsCount(n)`; `OUTFIT_FORMS = ['образ', 'образа',
'образов']`. A negative or non-integer `n` throws (a count is never fractional). No `Intl.PluralRules` (its
availability in the phone runtime is not guaranteed; write that in `DECISIONS.md`). Tests: the cases in `expect`
for both word sets, and the throw.

### WR-104 — Client: which builder tab an item belongs to
- status: todo
- size: S
- paths: `client/src/tabs.ts`, `client/test/tabs.test.mjs`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/tabs.test.mjs && npx tsc --noEmit`
- expect: green; every `ItemType` of the contract has exactly one tab; counts and order tested

The outfit builder (mockup «Конструктор образа») has `CategoryTabs`: «Все · Верх · Низ · Верхняя · Обувь ·
Аксессуары». This is display grouping, not a wardrobe rule. `client/src/tabs.ts`:
- `TABS` (readonly, in mockup order): `{ key: 'ALL' | 'TOP' | 'BOTTOM' | 'OUTER' | 'SHOES' | 'ACCESSORIES', title }`
  with the Russian titles above;
- `tabOf(type: string)` → the tab key: TOP → TOP, BOTTOM → BOTTOM, OUTERWEAR → OUTER, SHOES → SHOES, ACCESSORY →
  ACCESSORIES, **DRESS → TOP** (the mockup has no dress tab; adding one changes the look, which is Aika's — write
  this in `DECISIONS.md` as reversible); an unknown type → `null` (shown only under «Все»);
- `itemsInTab(items, key)` keeps the input order (ALL = everything); `tabCounts(items)` → a count for every tab,
  zero included.
Tests (new file): read the `type` enum of the `Item` schema from `../api/openapi.yaml` as text (from `    Item:` to the
next line with four spaces of indentation) and check every value has a tab; DRESS lands in TOP; an unknown type
only in ALL; counts with an empty list are all zero; input order kept. Use `FIXTURE_ITEMS` from
`client/src/fixtures/items.ts` if it exists, else inline items. Erasable TypeScript only (no `enum`).

### WR-105 — Client: centimetres for people, millimetres inside
- status: todo
- size: S
- paths: `client/src/units.ts`, `client/test/units.test.mjs`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/units.test.mjs && npx tsc --noEmit`
- expect: green; round trips for 0–3000 mm, every refused input tested; no floating-point arithmetic in units.ts

The server speaks integer millimetres (intent 01, invariant 6); `MeasureRow` and fit notes show centimetres
(«рукав короче на 2 см», DESIGN.md). `client/src/units.ts`, string and integer arithmetic only (no `parseFloat`,
no division producing fractions, no `toFixed`):
- `mmToCmText(mm)` → «165» for 1650, «165,5» for 1655, «0,5» for 5, «−2» for −20 (a minus sign for differences);
  the decimal comma, no trailing «,0»; a non-integer `mm` throws;
- `cmTextToMm(text)` → integer mm or `null`: accepts «165», «165,5», «165.5», surrounding spaces and an optional
  «см» / «cm» suffix; refuses (null) an empty string, letters, two separators, more than one decimal digit
  («165,55» — we do not round what a person typed), a negative value, and anything above 3000 mm.
- `diffText(mm)` → «на 2 см» / «на 0,5 см» (absolute value), for fit notes.
Tests: the examples above; for every mm 0..3000, `cmTextToMm(mmToCmText(mm)) === mm`; a test that `units.ts`
source contains no `parseFloat`, `toFixed` or `Math.round` (read the file as text).

### WR-106 — Saved model answers for more kinds of garment, with the garment words they use
- status: todo
- depends: WR-011, WR-013
- size: S
- paths: `domain/src/test/resources/card-kinds/**`, `docs/cards.md`
- verify: `cd domain/src/test/resources/card-kinds && n=0; for f in *.txt; do test -f "${f%.txt}.expected" || { echo "missing ${f%.txt}.expected"; exit 1; }; grep -q "$f" ../../../../../docs/cards.md || { echo "$f not in docs/cards.md"; exit 1; }; n=$((n+1)); done; test "$n" -ge 8 || exit 1; echo "$n fixtures"`
- expect: prints `N fixtures` with N ≥ 8; every `.txt` has its `.expected` and is listed in `docs/cards.md`

WR-011's fixtures use the enum words for `type`. A real model says "skirt", "hoodie", «ботинки». This task writes
fixtures for that and the table they are judged by; WR-114 implements the table in the parser.

Read `docs/cards.md` and the fixtures of WR-011 in `domain/src/test/resources/cards/` first and keep exactly their
format (`NN-short-name.txt` + `NN-short-name.expected`, the same keys and order, `?` and `UNKNOWN` as there). Put
the new files in the **new folder** `domain/src/test/resources/card-kinds/` — never in `cards/`: the tests of
WR-012..014 read that folder and must not see answers their parser was not built for.

In `docs/cards.md` add a section «Garment words»: one table word → `ItemType`, English and Russian, singular and
plural, e.g. shirt, blouse, t-shirt, sweater, jumper, hoodie, cardigan, рубашка, блузка, футболка, свитер, джемпер,
худи, кардиган → TOP; trousers, jeans, skirt, shorts, брюки, джинсы, юбка, шорты → BOTTOM; dress, платье → DRESS;
coat, jacket, trench, raincoat, пальто, куртка, тренч, плащ → OUTERWEAR; shoes, boots, sneakers, sandals, туфли,
ботинки, кроссовки, сапоги → SHOES; bag, scarf, belt, hat, сумка, шарф, ремень, шапка → ACCESSORY. And a list of
words that stay unknown because they are ambiguous: jumpsuit, overalls, set, комбинезон, костюм (two items or one?).
Then at least 8 fixtures: a skirt, a hoodie in Russian («худи»), ankle boots ("ankle boots" — two words; say in
the table whether the last word decides), a scarf, a cardigan, a jumpsuit (type `?`, the doubt is the point), a
trench coat with `type: Trench`, plural «джинсы». In every key except `type` use only English enum words or words already in WR-013's table; the
garment words are the only new vocabulary. Invented items only, no brands. Each `.expected` is what a correct
parser with this table gives. Check every file twice against the table before pushing: they are append-only.

### WR-107 — Collections («подборки») in the domain
- status: todo
- depends: WR-007, WR-096
- size: S
- paths: `domain/src/main/java/wardrobe/domain/collection/**`, `domain/src/test/java/wardrobe/domain/collection/**`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.collection.*'`
- expect: green; every rule below has a test; plain Java

The wardrobe mockup has «Подборки»: named sets of items («Офис — 17 вещей»). Package
`wardrobe.domain.collection` (avoid the names `Collection`/`Collections`, they clash with `java.util`):
- `CollectionId` (record, not blank); `ItemCollection` (record: id, name, `List<ItemId> items`): name trimmed, 1–40
  characters; items in the order they were added, no duplicates; immutable copies.
- Port `CollectionStore`: `List<ItemCollection> all()` (stable order), `Optional<ItemCollection> find(CollectionId)`,
  `void save(ItemCollection)` (insert or replace by id), `void delete(CollectionId)`.
- Use case `CollectionBook(CollectionStore, ItemCatalog)`: `create(name)` → id from `Slugs.next(name, taken ids)`
  (WR-096); `rename(id, name)`; `addItem(id, itemId)` — the item must exist (`ItemCatalog.find` of WR-007, else
  `UnknownItem`), adding an item already there changes nothing; `removeItem(id, itemId)` — not there → nothing
  changes; `delete(id)`; `view(id)` → `CollectionView(collection, List<Item> items)` with the items resolved from
  the catalogue in collection order, **skipping ids the catalogue no longer has** (archived or gone), so a count is
  always of real items. Unknown collection → `UnknownCollection` (new exception). Two collections may not share a
  name ignoring case → `DuplicateCollectionName`.
- An item may be in many collections; items of any status may be in one (a collection is not an outfit); no limit
  on collections or items (intent 01, invariant 9).
Tests with an in-memory fake store (new test file) and a fake catalogue (reuse WR-007's `FakeCatalog` if it fits;
never edit it). Write the choices (case-insensitive unique names, idempotent add, skipped missing items) in
`DECISIONS.md`.

### WR-108 — Archive an item instead of deleting it
- status: todo
- depends: WR-007
- size: S
- paths: `domain/src/main/java/wardrobe/domain/ItemCatalog.java`, `app/src/main/java/wardrobe/app/catalog/InMemoryItemCatalog.java`, `app/src/test/java/wardrobe/app/catalog/ArchiveCatalogTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.catalog.ArchiveCatalogTest'`
- expect: green; an archived item leaves `all()` and `find()`, comes back on restore with its status, and nothing is ever deleted

Items are never deleted in version 1 (a mistaken delete loses a card for good); they are archived and can come
back. Add to the port `ItemCatalog` (WR-007 extended it with `find`/`replace`):
`Item archive(ItemId)`, `Item restore(ItemId)`, `List<Item> archived()` — as **`default` methods that throw
`UnsupportedOperationException("read-only catalogue")`**: test fakes of earlier tasks (WR-007's `FakeCatalog`,
WR-032's catalogue of 2 000 items) implement this interface and can never be edited, so an abstract method would
break their compilation. `InMemoryItemCatalog` overrides them:
- `all()` and `find()` see only active items (so outfits, matches and status changes never see an archived one);
  `archived()` lists archived items in the order they were archived;
- `archive(id)`: not an active item → `UnknownItem`; keeps the item's status; `restore(id)`: not archived →
  `UnknownItem`; the item goes back to the end of `all()` with the status it had;
- under the same lock as WR-007's changes; `replace` of an archived id → `UnknownItem`.
Archiving is allowed in any status (an item on a trip can be archived; write it in `DECISIONS.md`). Test (new file):
archive, restore, the errors, order, status kept, and that the seed list without archiving is unchanged.

### WR-109 — REST: one item by id
- status: todo
- depends: WR-007, WR-008
- size: S
- paths: `api/openapi.yaml`, `app/src/main/java/wardrobe/app/web/ItemController.java`, `app/src/test/java/wardrobe/app/ItemApiTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.ItemApiTest'`
- expect: green; 200 with an `Item` (including `next`) and 404 with `Error`, both valid against the contract

Contract first: `GET /items/{id}` (operationId `getItem`) → 200 `Item`; unknown id → 404 `Error` with code
`UNKNOWN_ITEM`. New controller `ItemController` (not `ItemsController`, which WR-009 and WR-113 change): it calls
`ItemCatalog.find` (WR-007) and maps with `ItemView.of` (WR-008 added `next`); throw `UnknownItem` and let WR-008's
`@RestControllerAdvice` answer — do not write a second mapping. `ItemApiTest` (real HTTP like `ItemsApiTest`):
validates both bodies against the schemas; the item equals the same item in `GET /items`; an id with URL-encoded
characters (`%20`) gives 404, not 500.

### WR-110 — The API says whether an item can be worn today
- status: todo
- depends: WR-008
- size: S
- paths: `api/openapi.yaml`, `app/src/main/java/wardrobe/app/web/ItemView.java`, `app/src/test/java/wardrobe/app/WearableApiTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.WearableApiTest'`
- expect: green; every item of `GET /items` carries `wearable`, true exactly for the clean ones

Invariant 1 ("only a clean item is offered for an outfit") is `Item.availableForOutfit()`. Screens fade items that
cannot be worn (builder `ItemStrip`); without this field the client would write `status === 'CLEAN'` itself — a
second copy of the rule. Add a required boolean `wearable` to the `Item` schema (description: "from the server's
rule; the client never derives it from status") and to `ItemView` (`item.availableForOutfit()`). Read WR-008's
`ItemView` first and keep `next`. `WearableApiTest` (new): every item valid against the schema; `wearable` equals
`availableForOutfit()` of the catalogue's item (compare with the `ItemCatalog` bean, not with a status string).
`ItemsApiTest` must stay green untouched.

### WR-111 — Bad requests answer with the Error schema; the web build may POST and DELETE
- status: todo
- depends: WR-008
- size: S
- paths: `api/openapi.yaml`, `app/src/main/java/wardrobe/app/web/*.java`, `app/src/main/java/wardrobe/app/web/CorsConfig.java`, `app/src/test/java/wardrobe/app/BadInputApiTest.java`, `app/src/test/java/wardrobe/app/WriteCorsTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.BadInputApiTest' && ./gradlew :app:test --tests 'wardrobe.app.WriteCorsTest'`
- expect: green; malformed JSON, an unknown path and a wrong method each give the `Error` schema; POST and DELETE preflights are allowed

Read WR-008's `@RestControllerAdvice` and extend **that** class (one place maps errors; no second advice). Contract:
add `NOT_FOUND` and `METHOD_NOT_ALLOWED` to `Error.code`, and an optional `fields: [string]` (keys a request got
wrong; later tasks fill it); also add `List<String> fields` to WR-008's error record (left out of the JSON when
empty). Map: unreadable body (`HttpMessageNotReadableException`) → 400 `BAD_REQUEST` (if WR-008
already maps it, keep that); an unknown path (`NoResourceFoundException`) → 404 `NOT_FOUND`; a wrong method
(`HttpRequestMethodNotSupportedException`) → 405 `METHOD_NOT_ALLOWED`; unsupported content type → 415 with
`BAD_REQUEST`. Messages in plain English, never a stack trace or a class name. `BadInputApiTest`: `PUT
/items/white-shirt/status` with body `{` → 400; `GET /nowhere` → 404; `DELETE /items` → 405 — each body valid against
`Error`. CORS: the later tasks (WR-115, WR-118, WR-119, WR-120, WR-121) POST and DELETE from the Expo web build.
Allow POST and DELETE with header `content-type` from the same local origins (`CorsConfig`; if WR-021 or WR-030
already allowed POST, keep one mapping). `WriteCorsTest`: preflight `OPTIONS` with `Origin: http://localhost:8081`
for POST (with `Access-Control-Request-Headers: content-type`) and DELETE → allowed; from `http://example.com` →
refused.

### WR-112 — Client: Russian text for every error the server can send
- status: todo
- depends: WR-008, WR-102
- size: S
- paths: `client/src/errors.ts`, `client/test/errors.test.mjs`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/errors.test.mjs && npx tsc --noEmit`
- expect: green; no stale code in the table; an unknown code falls back to the server's message

`client/src/errors.ts`: `errorText(e: ApiError)` (from `client/src/api/http.ts`, WR-102) → `{ title, detail }` in
Russian: a title per code from one table (`UNKNOWN_ITEM` «Такой вещи нет», `ILLEGAL_STATUS_CHANGE` «Так статус
поменять нельзя», `BAD_REQUEST` «Сервер не понял запрос», `NETWORK` «Нет связи с сервером», and any code the
contract has when you work); `detail` is the server's own `message` as is (the client never re-words the reason
of a rule). An unknown code → title «Что-то пошло не так», detail the server's message — so a code added later never
breaks the screen. Test (new file): every key of the table except client-only ones (`NETWORK`, `HTTP_*`) is in the
`code` enum of the `Error` schema read as text from `../api/openapi.yaml`; the fallback; `fields` (when present)
listed in `detail` after the message. Do not assert completeness against the contract (other tasks add codes
without touching the client).

### WR-113 — REST: filter the list by type, colour, season and words
- status: todo
- depends: WR-097, WR-009
- size: S
- paths: `api/openapi.yaml`, `app/src/main/java/wardrobe/app/web/ItemsController.java`, `app/src/test/java/wardrobe/app/SearchApiTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.SearchApiTest'`
- expect: green; each parameter alone and together, an unknown value → 400 `Error` naming the parameter

Contract first: `GET /items` gets optional repeatable query parameters `type`, `colour`, `season` (enum values;
`?type=TOP&type=DRESS`) and `q` (text, at most 100 characters), next to WR-009's `status`. The controller builds an
`ItemQuery` (WR-097) and calls `filter` — it decides nothing itself. If WR-009 filtered by status in the controller,
move that into the same `ItemQuery` (`statuses`) so all filters live in one place; `FilterApiTest` must stay green
untouched. An unknown enum value or a `q` over 100 characters → 400 `BAD_REQUEST` naming the parameter (through
WR-008's advice when it already maps it, otherwise an `@ExceptionHandler` inside `ItemsController` building WR-008's
error record; put the parameter's name in `fields` if WR-111 has added it). `SearchApiTest` (real HTTP, bodies
validated against `Item`): `type=BOTTOM` gives only bottoms; `season=WINTER&type=OUTERWEAR`; `q=navy` finds "Navy
trousers"; `q` with Cyrillic URL-encoded works; `colour=TEAL` → 400.

### WR-114 — The parser knows garment words
- status: todo
- depends: WR-014, WR-106
- size: S
- paths: `domain/src/main/java/wardrobe/domain/card/**`, `domain/src/test/java/wardrobe/domain/card/CardParserKindsTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.card.CardParserKindsTest' && ./gradlew :domain:test --tests 'wardrobe.domain.card.*'`
- expect: green on every fixture in `card-kinds/` (draft and doubts) and the earlier card tests unchanged

Implement the «Garment words» table of `docs/cards.md` (WR-106) in the parser: extend the **one** word table WR-013
created in `wardrobe.domain.card` (do not start a second table) with the garment words → `ItemType`, English and
Russian, case-insensitive. The ambiguous words of the doc stay unknown and give a doubt `UNREADABLE` with the raw
value; a word in no table stays unknown as before (never the closest match). For multi-word values follow what
`docs/cards.md` says (e.g. the last word decides «ankle boots»). `CardParserKindsTest` (new) reads every
`card-kinds/*.txt` with `getResourceAsStream` (list the names in the test; the domain has no I/O) and compares with
its `.expected`, plus the doubts for the jumpsuit fixture. If an earlier fixture in `cards/` expects `?` for a word
the table now maps, the earlier tests break: then do not change them — park with the word and the fixture.

### WR-115 — REST: read a saved model answer into a card draft
- status: todo
- depends: WR-014, WR-008, WR-111
- size: S
- paths: `api/openapi.yaml`, `app/src/main/java/wardrobe/app/web/CardsController.java`, `app/src/main/java/wardrobe/app/web/CardDraftView.java`, `app/src/test/java/wardrobe/app/CardsApiTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.CardsApiTest'`
- expect: green; a clean answer, a garbled one and an empty one each come back valid against the contract with the parser's doubts

Version 1 has no model calls; a person (or a test) pastes the text a model would answer. Contract first:
`POST /cards/parse` (operationId `parseCard`) with `{ "answer": string }` (at most 10 000 characters) → 200
`{ draft: CardDraft, doubts: [Doubt] }`. `CardDraft`: `name`, `type`, `formality` — string or `null` when unknown;
`colour`, `pattern`, `fabric` — the enum including `UNKNOWN`; `seasons` — array in enum order, may be empty.
`Doubt`: `key`, `raw` (string or null, as the domain gives), `why` (`MISSING`, `UNREADABLE`, `CONFLICTING`). Nothing
is stored: a draft becomes an item only through `POST /items` (WR-121). Over-long or missing `answer` → 400 `Error`.
`CardsController` calls `CardParser.read` (WR-014) and maps with `CardDraftView`; it decides nothing. `CardsApiTest`
(real HTTP, inline invented answers — the domain's test fixtures are not on `app`'s classpath): a clean answer gives
no doubts; `colour: blueish ?` → `UNKNOWN` with an `UNREADABLE` doubt; an empty answer → every field unknown and
one doubt per key; every body validated against the schemas.

### WR-116 — Add an item: a confirmed card gets an id and joins the catalogue
- status: todo
- depends: WR-007, WR-015, WR-096, WR-108
- size: S
- paths: `domain/src/main/java/wardrobe/domain/ItemCatalog.java`, `domain/src/main/java/wardrobe/domain/DuplicateItem.java`, `domain/src/main/java/wardrobe/domain/card/AddItem.java`, `domain/src/test/java/wardrobe/domain/card/AddItemTest.java`, `domain/src/test/java/wardrobe/domain/card/AddingCatalog.java`, `app/src/main/java/wardrobe/app/catalog/InMemoryItemCatalog.java`, `app/src/test/java/wardrobe/app/catalog/AddCatalogTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.card.AddItemTest' && ./gradlew :app:test --tests 'wardrobe.app.catalog.AddCatalogTest'`
- expect: green; an incomplete card is refused with its keys, a complete one is added CLEAN at the end with a fresh id

One rule in one place: what makes a card complete is `ConfirmCard` (WR-015). Adding an item goes through it.
- Port: `void add(Item)` on `ItemCatalog` as a **`default` method throwing `UnsupportedOperationException`** (test
  fakes of earlier tasks implement the interface and are never edited). An id already present (active or archived,
  WR-108) → `DuplicateItem` (new, in `wardrobe.domain`).
- `InMemoryItemCatalog.add`: appends at the end of `all()`, under the lock of WR-007. No cap (invariant 9).
- Use case `AddItem(ItemCatalog)` in `wardrobe.domain.card`: `Item add(CardDraft draft, Corrections corrections)`:
  name = the corrected or drafted name (blank or unknown → let `ConfirmCard` refuse it); id =
  `Slugs.next(name or "item", taken)`, taken = ids of `all()` plus ids of `archived()`; `ConfirmCard.confirm(id, draft, corrections)` (throws `IncompleteCard`
  untouched); `catalog.add`. On `DuplicateItem` (another request took the id between the two steps) add the refused
  id to taken and recompute (at most 3 times), then rethrow.
Tests: `AddItemTest` with a new fake `AddingCatalog` (incomplete card → `IncompleteCard` and nothing added; two
items named «Белая рубашка» → `belaya-rubashka` and `belaya-rubashka-2`; a fake that reports a duplicate once →
retried; archive `belaya-rubashka`, then add «Белая рубашка» → `belaya-rubashka-2`); `AddCatalogTest`: added at the end, duplicate id refused (active or archived), 8 threads × 50 adds of
items with distinct ids end with all 400 present, none lost. WR-108 changed the same two files first: keep its archive methods intact.

### WR-117 — Edit an item's card fields
- status: todo
- depends: WR-007, WR-015
- size: S
- paths: `domain/src/main/java/wardrobe/domain/card/EditCard.java`, `domain/src/main/java/wardrobe/domain/card/CardDraft.java`, `domain/src/test/java/wardrobe/domain/card/EditCardTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.card.EditCardTest'`
- expect: green; an edit keeps id and status, refuses what `ConfirmCard` refuses, and leaves the catalogue unchanged on refusal

A wrong colour on a card must be fixable without archiving and re-adding. `EditCard(ItemCatalog)`:
`Item edit(ItemId id, Corrections corrections)`:
- find the item (`UnknownItem` when absent — WR-007);
- build a draft from the item (`CardDraft.of(Item)`, a small static factory added to `CardDraft` if WR-012 has
  none), and run `ConfirmCard.confirm(id, draft, corrections)` — the same completeness rule as for a new card, never
  a second check (UNKNOWN colour set by an edit is refused the same way);
- the result keeps the **old status** (an edit is not a status change: build the item with the confirmed card and the
  old status — do not go through `withStatus`, the transition table does not apply) and the old id even when the name
  changes (ids are stable; write in `DECISIONS.md`);
- `catalog.replace` (WR-007).
Tests (new file, a fake catalogue — WR-007's `FakeCatalog` may be reused, never edited): change colour and name;
status IN_WASH stays IN_WASH; setting `UNKNOWN` colour → `IncompleteCard` and the stored item is unchanged; unknown id
→ `UnknownItem`; empty corrections → the same card.

### WR-118 — REST: archive and restore items
- status: todo
- depends: WR-108, WR-008, WR-111
- size: S
- paths: `api/openapi.yaml`, `app/src/main/java/wardrobe/app/web/ArchiveController.java`, `app/src/test/java/wardrobe/app/ArchiveApiTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.ArchiveApiTest'`
- expect: green; archive → gone from `GET /items`, listed in `GET /archive`; restore → back; unknown → 404; all valid against the contract

Contract first: `POST /items/{id}/archive` → 200 `Item`; `GET /archive` → array of `Item` (archived, in archive
order); `POST /archive/{id}/restore` → 200 `Item`. (`/archive` and not `/items/archived`, so no item id can clash with
a path word.) Unknown id → 404 `UNKNOWN_ITEM` through WR-008's advice. There is no DELETE of an item in version 1
(write in the contract description: items are archived, never deleted). New `ArchiveController` calls the port
methods of WR-108. `ArchiveApiTest` (real HTTP; tests that change the shared catalogue use `@DirtiesContext`, not "restore in
the same test"): bodies validated; the item keeps its status through archive and
restore; archiving twice → 404 the second time.

### WR-119 — REST: list, open and create collections
- status: todo
- depends: WR-107, WR-008, WR-111
- size: S
- paths: `api/openapi.yaml`, `app/src/main/java/wardrobe/app/web/CollectionsController.java`, `app/src/main/java/wardrobe/app/web/CollectionView.java`, `app/src/main/java/wardrobe/app/catalog/InMemoryCollectionStore.java`, `app/src/main/java/wardrobe/app/CollectionConfig.java`, `app/src/test/java/wardrobe/app/CollectionsApiTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.CollectionsApiTest'`
- expect: green; list, one collection, create, duplicate name and unknown id each checked against the contract

Contract first: `GET /collections` → `[{ id, name, count, preview: [Item] }]` (`preview` = the first 4 resolved
items, for the 2×2 collage of `CollectionCard`); `GET /collections/{id}` → `{ id, name, items: [Item] }`;
`POST /collections` `{ name }` → 201 with the collection and a `Location` header. Errors (`Error`, add the codes to
its enum): blank or over-long name → 400 `BAD_REQUEST`; a name already used (ignoring case) → 409
`DUPLICATE_NAME`; unknown id → 404 `UNKNOWN_COLLECTION`. Map the new domain exceptions with `@ExceptionHandler`
methods **inside `CollectionsController`** (several queued tasks add exceptions; they must not all edit the shared
advice); build the body with
the error record WR-008 created. `InMemoryCollectionStore` (thread-safe like WR-007's catalogue) seeded with three
invented collections over the seed items: «Офис» (white-shirt, navy-trousers, beige-coat), «Выходные» (blue-jeans,
striped-tee, white-sneakers), «Лето» (striped-tee, green-dress). `CollectionConfig` wires `CollectionBook`.
Controllers call `CollectionBook` only (WR-107). `CollectionsApiTest` (real HTTP, bodies validated): the seeds;
`count` equals the length of `items`; create then open; duplicate «офис» → 409; unknown → 404.

### WR-120 — REST: rename a collection, add and remove items, delete it
- status: todo
- depends: WR-119
- size: S
- paths: `api/openapi.yaml`, `app/src/main/java/wardrobe/app/web/CollectionsController.java`, `app/src/test/java/wardrobe/app/CollectionChangesApiTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.CollectionChangesApiTest'`
- expect: green; each change and each error checked against the contract; deleting a collection never touches items

Contract first, in the same `CollectionsController`: `PUT /collections/{id}` `{ name }` → 200 (rename; same errors
as create); `PUT /collections/{id}/items/{itemId}` → 200 the collection (add; already there → 200, unchanged);
`DELETE /collections/{id}/items/{itemId}` → 200 (remove; not there → 200, unchanged); `DELETE /collections/{id}` →
204. Unknown collection → 404 `UNKNOWN_COLLECTION`; unknown item on add → 404 `UNKNOWN_ITEM`. CORS for DELETE comes
from WR-111. Every rule is `CollectionBook`'s (WR-107); the controller only maps. `CollectionChangesApiTest` (real
HTTP; create its own collection first so the seeds stay as WR-119's test expects): rename, add twice (one entry),
remove, delete then 404; after deleting a collection `GET /items` still has every item.

### WR-121 — REST: add an item from a card
- status: todo
- depends: WR-116, WR-008, WR-111
- size: S
- paths: `api/openapi.yaml`, `app/src/main/java/wardrobe/app/web/AddItemController.java`, `app/src/main/java/wardrobe/app/AddItemConfig.java`, `app/src/test/java/wardrobe/app/AddItemApiTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.AddItemApiTest'`
- expect: green; 201 with `Location` and an `Item`; an incomplete card → 400 `INCOMPLETE_CARD` with the missing keys in `fields`

Contract first: `POST /items` (operationId `addItem`) with `NewItem` — the card fields `name, type, colour, pattern,
fabric, seasons, formality`, **every one optional** in the schema (enum values as in `Item`, `UNKNOWN` allowed), so
the domain, not the schema, decides what is missing (one rule in one place: `ConfirmCard`). The client sends what the
person confirmed or typed (usually a draft from `POST /cards/parse` with corrections). → 201, `Location:
/items/{id}`, body `Item` in status CLEAN. Incomplete → 400 with code `INCOMPLETE_CARD` (add to the enum) and
`fields` = the keys `IncompleteCard` lists (add `fields` to `Error` if WR-111 has not). The controller turns the
body into `Corrections` over an empty draft and calls `AddItem` (WR-116); handle `IncompleteCard` with an
`@ExceptionHandler` inside `AddItemController`. `AddItemConfig` wires `AddItem`. `AddItemApiTest` (real HTTP, bodies
validated; tests that change the shared catalogue use `@DirtiesContext`): a complete card → 201 and the item is last in `GET /items`; the same name twice → two ids; missing
`fabric` and `colour: UNKNOWN` → 400 with both keys; an unknown enum word → 400 `BAD_REQUEST`.

### WR-122 — REST: edit an item's card
- status: todo
- depends: WR-117, WR-008, WR-111, WR-121
- size: S
- paths: `api/openapi.yaml`, `app/src/main/java/wardrobe/app/web/ItemCardController.java`, `app/src/test/java/wardrobe/app/ItemCardApiTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.ItemCardApiTest'`
- expect: green; 200 with the edited `Item` (same id and status), 404 for an unknown id, 400 `INCOMPLETE_CARD` for an unknown value

Contract first: `PUT /items/{id}/card` (operationId `editCard`) with `CardFields` — all seven card fields
**required** (a full replacement of the card; status is not part of it: statuses change only through `PUT
/items/{id}/status`). → 200 `Item`. Unknown id → 404 `UNKNOWN_ITEM` (WR-008's advice). A field set to `UNKNOWN` → 400
`INCOMPLETE_CARD` with `fields`; map
`IncompleteCard` with an `@ExceptionHandler` inside `ItemCardController`. The controller calls `EditCard` (WR-117)
only. PUT is already allowed by CORS (WR-008). `ItemCardApiTest` (real HTTP, bodies validated; edit an item no other
test asserts on and restore it at the end, or use `@DirtiesContext`): change the colour of `beige-coat` → status
IN_REPAIR kept, id kept; `colour: UNKNOWN` → 400 and the item unchanged in `GET /items`; a missing field → 400
`BAD_REQUEST` (the controller refuses a null field before calling the domain).

### WR-123 — Client: a parsed card draft in plain Russian
- status: todo
- depends: WR-022, WR-102, WR-115
- size: S
- paths: `client/src/api/cards.ts`, `client/src/cardDraft.ts`, `client/test/card-draft.test.mjs`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/card-draft.test.mjs && npx tsc --noEmit`
- expect: green; every field, every doubt kind and the empty answer are worded; no wardrobe rule in the client

The «add an item» flow will show what was read from a model answer and what the person must fill in.
`client/src/api/cards.ts`: `parseCard(baseUrl, answer, fetchFn = fetch)` → `{ draft, doubts }` via `request` of
WR-102, with a shape check like `parseItems` (throws on a body the contract does not allow; `null` allowed where the
contract allows it). `client/src/cardDraft.ts`: `draftRows(result)` → one row per card key in the order of
`docs/cards.md` (name, type, colour, pattern, fabric, seasons, formality): `{ key, title }` with a Russian title per
key («Название», «Вид», «Цвет», «Узор», «Ткань», «Сезоны», «Строгость»), `value` — the Russian label from
`client/src/labels.ts` (WR-022) or `null` when unknown (`null`, `UNKNOWN`, empty seasons), and `doubt` — the Russian
sentence for the key's doubt: MISSING «нет в ответе — заполните», UNREADABLE «не разобрать: „{raw}“», CONFLICTING
«несколько значений: „{raw}“». `unknownKeys(result)` lists the keys whose value is null — display only; whether the
card can be saved is decided by the server at `POST /items` (WR-121). Tests with a fake fetch and three answers (clean,
one garbled, empty).

### WR-124 — Client: collections from the server, ready for CollectionCard
- status: todo
- depends: WR-102, WR-103, WR-119
- size: S
- paths: `client/src/api/collections.ts`, `client/src/collections.ts`, `client/test/collections.test.mjs`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/collections.test.mjs && npx tsc --noEmit`
- expect: green; API functions tested with a fake fetch; the card view tested for 0, 1, 4, 5 and 23 items

`client/src/api/collections.ts`: `listCollections`, `getCollection`, `createCollection` (as in the contract of
WR-119) via `request` of WR-102; items parsed with `parseItems` (reuse; no second parser); a body the contract does
not allow → throws. `client/src/collections.ts` (pure): `collectionCard(c)` → `{ id, name, countText, thumbs, more }`
for `CollectionCard` (2×2 collage, mockup «Шкаф»): `countText` from `itemsCount` of WR-103 («17 вещей»); when
`count ≤ 4`, `thumbs` = all preview items and `more = null`; otherwise `thumbs` = the first 3 and `more = '+' +
(count − 3)` in the fourth cell (the mockup: 17 → «+14», 23 → «+20», 8 → «+5»). `count` is the server's, never the
length of `preview`. Tests: the counts in `expect`; «+N» matches the mockup numbers; an empty collection → no thumbs,
«0 вещей»; `createCollection` sends `{name}` and surfaces a 409 as `ApiError` code `DUPLICATE_NAME`.

### WR-125 — Client: typed calls for one item, adding, editing and the archive
- status: todo
- depends: WR-102, WR-109, WR-118, WR-121, WR-122
- size: S
- paths: `client/src/api/items.ts`, `client/test/api-items.test.mjs`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/api-items.test.mjs && npx tsc --noEmit`
- expect: green; each function's method, path and body checked with a fake fetch; errors arrive as `ApiError` with `fields`

Extend `client/src/api/items.ts` (WR-102 created it with `listItems`): `getItem(baseUrl, id)` (`GET /items/{id}`),
`addItem(baseUrl, card)` (`POST /items`, returns the new `Item`), `editCard(baseUrl, id, card)` (`PUT
/items/{id}/card`), `archiveItem(baseUrl, id)` (`POST /items/{id}/archive`), `listArchive(baseUrl)` (`GET /archive`),
`restoreItem(baseUrl, id)` (`POST /archive/{id}/restore`) — each with `fetchFn = fetch` last, ids URL-encoded with
`encodeURIComponent`, answers parsed with `parseItems` from `client/src/items.ts` (one item: `parseItems([body])[0]`).
Types `NewItem` (all fields optional) and `CardFields` (all required) as in the contract. No retries, no caching, no
rule: an `INCOMPLETE_CARD` answer is passed on as `ApiError` with its `fields`, never pre-checked in the client.
Tests (new file): method, URL and JSON body of every function; an id with a space and «/» encoded; 404 → `ApiError`
`UNKNOWN_ITEM`; 400 `INCOMPLETE_CARD` keeps `fields`; a malformed item in the answer throws.


## Screens and components from the approved mockups

### WR-128 — Dates in Russian and the WeatherStrip (вид проверяет Aika)
- status: todo
- depends: WR-028, WR-035, WR-126
- size: S
- paths: `client/src/dates.ts`, `client/src/weather.ts`, `client/src/ui/WeatherStrip.tsx`, `client/src/screens/Sheet.tsx`, `client/test/dates.test.mjs`, `docs/backlog/reports/screens/WR-128.png`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; dates agree with JavaScript's `Date` (UTC) for every day of 2000–2040; the PR says «draft — вид проверяет Aika»

`WeatherStrip` (DESIGN.md): «Чт, 3 декабря · Алматы · −4° снег» (mockups: home and builder).

1. `client/src/dates.ts` (pure, integer arithmetic, no `Intl`, no `toLocale*`; ISO `YYYY-MM-DD` strings in and
   out): `isoDate(y, m, d)`, `parseIso(s)` (strict, throws), `weekday(iso)` (0 = Monday), `daysInMonth(y, m)`,
   `addDays(iso, n)`, `dayTitle(iso)` → «Чт, 3 декабря», `dayMonth(iso)` → «1 декабря» (genitive months),
   `monthTitle(y, m)` → «Декабрь» (nominative), `WEEKDAYS_SHORT` «Пн…Вс», and `monthGrid(y, m)` → weeks (Monday
   first) of `{ iso, day, inMonth }`, padded with the neighbour months' days to whole weeks.
2. `client/src/weather.ts` (pure): `type Weather = { celsius: number; rain: boolean; snow: boolean }` (the
   contract's `Weather`, WR-049); `temperatureText(c)` → «−4°» with a real minus «−», «0°», «12°»; `weatherWord(w)`
   → «снег» / «дождь» / «без осадков» (snow wins over rain); `WEATHER_PRESETS` — five choices a person taps until a
   weather source exists: «мороз» −10 snow, «холодно» 0, «прохладно» 8, «тепло» 18, «жарко» 28 (rain and snow are
   separate toggles) and `DEFAULT_PRESET` = «прохладно»; `CITY = 'Алматы'`. These are display defaults, not a
   wardrobe rule — what the weather asks for is the server's (WR-041); write them in `DECISIONS.md` as Aika's to
   change.
3. `client/src/ui/WeatherStrip.tsx`: props `{ date: string, city: string, weather: Weather, onPress? }`; one line as
   in the mockup (bold date and temperature, small dots between); only DESIGN.md tokens; `Pressable` when `onPress`.
   Append a sample to `SHEET` in `client/src/screens/Sheet.tsx`.

`dates.test.mjs` (new): every day 2000-01-01…2040-12-31 — `weekday` and `addDays` agree with `Date.UTC`; leap
years; `monthGrid(2026, 12)` starts on Mon 30 November and has 5 weeks; titles for each month; bad ISO strings throw;
the weather texts and preset table.

Screenshot: `cd client && npm run screenshot -- WR-128 --route '/#/sheet'` writes
`docs/backlog/reports/screens/WR-128.png`; read it, compare with `WeatherStrip` in `docs/design/mockups/mockups.html`,
commit the PNG and name it in the PR. The PR says «draft — вид проверяет Aika» and describes the look in words.

### WR-129 — StatTile (вид проверяет Aika)
- status: todo
- depends: WR-028, WR-035, WR-126
- size: S
- paths: `client/src/ui/StatTile.tsx`, `client/src/ui/statTile.ts`, `client/src/screens/Sheet.tsx`, `client/test/stat-tile.test.mjs`, `docs/backlog/reports/screens/WR-129.png`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; the label splitting is tested; the PR says «draft — вид проверяет Aika»

`StatTile` (DESIGN.md: number + label on a `PaperCard`; mockup «Календарь образов», «Итоги месяца»: «14 / образов
записано», a drawing / «чаще всего: тёмные брюки», «6 / вещей не надевались»). `client/src/ui/StatTile.tsx`: props
`{ value: string | number | ReactNode, label: string }` — a number is shown with `numberText`, a node (e.g. a
`ClothingDrawing` passed by a screen) is shown as is; the label in `xs`, `ink-soft`, at most two lines, centred.
Card look of the mockup's `.stat` (card colour, radius `card`, shadow), tokens only, `View`/`Text`/`StyleSheet`.

`client/src/ui/statTile.ts` (pure): `numberText(n)` → «14», «1 234» (thin no-break space U+202F between groups of
three, no `toLocaleString`), negative numbers and non-integers throw (a count is whole). Test (new file): 0, 7, 999,
1000, 1 234 567, the throws. Append two samples to `SHEET` (a number and a short text value).

Screenshot: `cd client && npm run screenshot -- WR-129 --route '/#/sheet'` writes
`docs/backlog/reports/screens/WR-129.png`; read it, compare with `StatTile` in `docs/design/mockups/mockups.html`,
commit the PNG and name it in the PR. The PR says «draft — вид проверяет Aika» and describes the look in words.

### WR-130 — CategoryTabs (вид проверяет Aika)
- status: todo
- depends: WR-028, WR-035, WR-126
- size: S
- paths: `client/src/ui/CategoryTabs.tsx`, `client/src/ui/categoryTabs.ts`, `client/src/screens/Sheet.tsx`, `client/test/category-tabs.test.mjs`, `docs/backlog/reports/screens/WR-130.png`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; the tab model is tested; the PR says «draft — вид проверяет Aika»

`CategoryTabs` (DESIGN.md: text tabs with an underline in `terracotta`; used in the builder «Все · Верх · Низ ·
Верхняя · Обувь · Аксессуары» and on the doll «Верх · Низ · Платья · Верхняя»). The component is generic: the
screen passes the tabs (the builder will pass `TABS` of WR-104; do not import it here).

`client/src/ui/CategoryTabs.tsx`: props `{ tabs: { key: string; title: string; count?: number }[], selected:
string, onSelect(key) }`; a horizontal row (scrolls sideways when it does not fit at 390 px) of `Pressable` texts,
`sm` bold, `ink-faint`, the selected one `ink` with a 2.5 px `terracotta` underline, a hairline `rule` under the
row — as `.tabs` in the mockup. An optional count is shown small after the title. Tokens only.

`client/src/ui/categoryTabs.ts` (pure): `tabCells(tabs, selected)` → `{ key, title, selected }[]` in input order;
a `selected` key that is not among the tabs selects the first; an empty list → `[]`; duplicate keys throw. Test (new
file) for these. Append a sample to `SHEET` (the builder's six titles, «Верх» selected).

Screenshot: `cd client && npm run screenshot -- WR-130 --route '/#/sheet'` writes
`docs/backlog/reports/screens/WR-130.png`; read it, compare with `CategoryTabs` in `docs/design/mockups/mockups.html`,
commit the PNG and name it in the PR. The PR says «draft — вид проверяет Aika» and describes the look in words.

### WR-131 — NewCard (вид проверяет Aika)
- status: todo
- depends: WR-028, WR-035, WR-126
- size: S
- paths: `client/src/ui/NewCard.tsx`, `client/src/screens/Sheet.tsx`, `client/test/new-card.test.mjs`, `docs/backlog/reports/screens/WR-131.png`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; the PR says «draft — вид проверяет Aika»

`NewCard` (DESIGN.md: dashed card with «+» and a label; mockup «Шкаф»: «+ Новая подборка» beside the collection
cards). `client/src/ui/NewCard.tsx`: props `{ label: string, onPress?, minHeight?: number }`: a 1.5 dashed border
in `ink-faint`, radius `card`, no fill and no shadow, «+» in size `title` above the label in `sm` bold `ink-soft`,
centred — as `.newc` in the mockup. Without `onPress` it is a plain `View` (no pressed state); with it, a
`Pressable`. Tokens only; `View`/`Text`/`Pressable`/`StyleSheet`.

There is no pure logic here; `new-card.test.mjs` (new) reads `client/src/ui/NewCard.tsx` as text and checks it uses
no colour literal (`#…`, `rgb(`) and imports `tokens.ts` — colours come from the tokens only. Append a sample to
`SHEET`.

Screenshot: `cd client && npm run screenshot -- WR-131 --route '/#/sheet'` writes
`docs/backlog/reports/screens/WR-131.png`; read it, compare with `NewCard` in `docs/design/mockups/mockups.html`,
commit the PNG and name it in the PR. The PR says «draft — вид проверяет Aika» and describes the look in words.

### WR-132 — HelperTile (вид проверяет Aika)
- status: todo
- depends: WR-028, WR-033, WR-035, WR-126, WR-127
- size: S
- paths: `client/src/ui/HelperTile.tsx`, `client/src/ui/helperTile.ts`, `client/src/screens/Sheet.tsx`, `client/test/helper-tile.test.mjs`, `docs/backlog/reports/screens/WR-132.png`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; label and counter logic tested; the PR says «draft — вид проверяет Aika»

`HelperTile` (DESIGN.md: square tile, drawn icon, two-line label, optional counter; mockup «Главная»: «Собрать
образ», «Что с чем носить», «Сборы в поездку», «Сейчас в стирке» with «3»). `client/src/ui/HelperTile.tsx`: props
`{ icon: keyof ICONS, accent: 'terracotta' | 'sage' | 'mustard' | 'dusty-blue' | 'plum', label: string, count?:
number, onPress? }`. The icon is `iconXml` of WR-127 rendered with `SvgXml` (react-native-svg, ADR-0003), 30 × 30
in the accent colour; the label `sm` bold, two lines; the counter a small `dusty-blue` pill with `card`-coloured
text in the top right corner (as `.tile .count`). Card look of `.tile`: `card` fill, radius `card`, shadow,
padding `md`, min height 88. Tokens only.

`client/src/ui/helperTile.ts` (pure): `splitLabel(label)` → two lines: an explicit `\n` wins; otherwise break at
the space nearest the middle («Что с чем носить» → «Что с чем» / «носить», as the mockup); one word → one line.
`counterText(n)` → `null` for `undefined` or 0 (no pill), «3», «99+» above 99; negative or fractional throws. Test
(new file) for both. Append the four mockup tiles to `SHEET`.

Screenshot: `cd client && npm run screenshot -- WR-132 --route '/#/sheet'` writes
`docs/backlog/reports/screens/WR-132.png`; read it, compare with `HelperTile` in `docs/design/mockups/mockups.html`,
commit the PNG and name it in the PR. The PR says «draft — вид проверяет Aika» and describes the look in words.

### WR-133 — RoundAction (вид проверяет Aika)
- status: todo
- depends: WR-028, WR-033, WR-035, WR-126, WR-127
- size: S
- paths: `client/src/ui/RoundAction.tsx`, `client/src/screens/Sheet.tsx`, `client/test/round-action.test.mjs`, `docs/backlog/reports/screens/WR-133.png`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; the PR says «draft — вид проверяет Aika»

`RoundAction` (DESIGN.md: round button with a drawn icon and a word under it; mockup «Шкаф»: «Носка», «Хочу»,
«Поездка», «Нужно ли?»). `client/src/ui/RoundAction.tsx`: props `{ icon, accent, label, onPress? }` (same `icon` and
`accent` types as `HelperTile` if WR-132 is merged — import its types rather than repeating them; else declare them
in this file and let the later task import them). A 56 px circle in `card` with the shadow, the icon of WR-127 via
`iconXml` + `SvgXml`, 26 px, in the accent colour; the word under it `xs` bold `ink`, centred, width 76 — as
`.ract` in the mockup. Without `onPress` it is shown at `ink-faint` for the word and does not react (a place that
has no screen yet). Tokens only.

`round-action.test.mjs` (new): reads the component as text and checks there is no colour literal and that every
icon name used in `SHEET` exists in `ICONS` (import `icons.ts`). Append the four mockup actions to `SHEET`.

Screenshot: `cd client && npm run screenshot -- WR-133 --route '/#/sheet'` writes
`docs/backlog/reports/screens/WR-133.png`; read it, compare with `RoundAction` in `docs/design/mockups/mockups.html`,
commit the PNG and name it in the PR. The PR says «draft — вид проверяет Aika» and describes the look in words.

### WR-134 — StatusSwitch: only the moves the server allows (вид проверяет Aika)
- status: todo
- depends: WR-025, WR-028, WR-033, WR-035, WR-126, WR-127
- size: S
- paths: `client/src/ui/StatusSwitch.tsx`, `client/src/ui/statusSwitch.ts`, `client/src/screens/Sheet.tsx`, `client/src/screens/ItemDetails.tsx`, `client/test/status-switch.test.mjs`, `docs/backlog/reports/screens/WR-134.png`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; every status × every `next` subset gives the right cells; the PR says «draft — вид проверяет Aika»

`StatusSwitch` (DESIGN.md: four-way control of an item's status; only the moves the server allows are active;
mockup «Карточка вещи»: «Чистое · В стирке (current) · В ремонт · В поездку (off)»). The client never knows the
transition table: the allowed moves are the item's `next` from the server (WR-008) — one rule in one place.

`client/src/ui/statusSwitch.ts` (pure): `switchCells(status, next)` → four cells in the order CLEAN, IN_WASH,
IN_REPAIR, ON_TRIP: `{ status, label, icon, state: 'current' | 'move' | 'off' }` — current when it is the item's
status (label = `STATUS_LABEL` of `client/src/items.ts` with a capital first letter: «В стирке»); move when it is in
`next` (label = the move word: «Чистое», «В стирку», «В ремонт», «В поездку»); otherwise off (move word). The
move-words table moves from WR-025's code to this component (`statusSwitch.ts`) and is imported there
(`ItemDetails.tsx`; one table). Icons: `clean`, `wash`, `repair`, `trip` of WR-127. A `next` holding the current status
or an unknown status throws.

`client/src/ui/StatusSwitch.tsx`: props `{ status, next, onMove(status), busy? }`; the `.sw` look: a `paper-deep`
track, radius `card`; the current cell raised (`card`, shadow, `ink`), move cells `ink-soft` and `Pressable`, off
cells at opacity .38 and not pressable; while `busy` nothing is pressable. Each cell shows its status colour
(`status` token) as the icon colour — colour together with the word (DESIGN.md rule). Tokens only.

Test (new file): for each of the four statuses and every subset of the other three as `next`, the states and labels;
the throws. Append three samples to `SHEET` (the mockup case: IN_WASH with next CLEAN, IN_REPAIR).

Screenshot: `cd client && npm run screenshot -- WR-134 --route '/#/sheet'` writes
`docs/backlog/reports/screens/WR-134.png`; read it, compare with `StatusSwitch` in `docs/design/mockups/mockups.html`,
commit the PNG and name it in the PR. The PR says «draft — вид проверяет Aika» and describes the look in words.

### WR-135 — BottomNav on the main screens (вид проверяет Aika)
- status: todo
- depends: WR-028, WR-033, WR-035, WR-126, WR-127
- size: S
- paths: `client/src/ui/BottomNav.tsx`, `client/src/ui/bottomNav.ts`, `client/App.tsx`, `client/src/screens/Sheet.tsx`, `client/test/bottom-nav.test.mjs`, `docs/backlog/reports/screens/WR-135.png`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; the place model is tested; the bar shows on the main routes only; the PR says «draft — вид проверяет Aika»

`BottomNav` (DESIGN.md: five places, the middle one a raised round «+»; mockups «Главная», «Шкаф», «Календарь»:
Главная · Шкаф · (+) · Календарь · Я).

`client/src/ui/bottomNav.ts` (pure): `PLACES` — `home` «Главная», `wardrobe` «Шкаф», `add` (no word), `calendar`
«Календарь», `me` «Я», with their icons of WR-127 (`home`, `wardrobe`, `plus`, `calendar`, `me`); `placeOf(route)`
→ the active place for a route name (`MAIN_ROUTES` of `client/src/nav.ts`), `null` elsewhere; `routeOfPlace(key)` →
the route a place opens: the four main routes and `add` → `{ name: 'builder' }` (a new outfit: there is no
add-an-item screen yet, see the questions for Aika; write this in `DECISIONS.md` as reversible).
`showsBar(route)` → true only on `MAIN_ROUTES`.

`client/src/ui/BottomNav.tsx`: props `{ active, onPlace(key) }`; the `.nav` look: `card` bar with a `rule` hairline
on top, five equal columns, icon 24 + word `xs` bold, `ink-faint`, the active one `ink`; the middle place a 56 px
`terracotta` circle raised by `xl` with a `paper` ring and the `plus` icon in `on-accent`. Tokens only (the
shadow of the round button may use `terracotta` at low opacity as in the mockup — derive it from the token).
In `App.tsx` show it under the screen when `showsBar(current)`; a place calls `reset(routeOfPlace(key))` (a tab
switch clears the back stack). A place whose route is not registered yet in `ROUTES` still renders and opens the
default route (unknown names fall back, WR-126).

Test (new file): five places in order, `placeOf` for each main route and `null` for `item`, `routeOfPlace('add')`.

Append a sample bar (active «Шкаф») to `SHEET`. Screenshot: `cd client && npm run screenshot -- WR-135 --route
'/#/sheet'` writes `docs/backlog/reports/screens/WR-135.png`; read it, compare with
`BottomNav` in `docs/design/mockups/mockups.html`, commit the PNG and name it in the PR. The PR says «draft — вид
проверяет Aika» and describes the look in words.

### WR-136 — OutfitCanvas: items as a flat lay on ruled paper (вид проверяет Aika)
- status: todo
- depends: WR-028, WR-033, WR-035, WR-126
- size: S
- paths: `client/src/ui/OutfitCanvas.tsx`, `client/src/ui/flatLay.ts`, `client/src/screens/Sheet.tsx`, `client/test/flat-lay.test.mjs`, `docs/backlog/reports/screens/WR-136.png`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; the layout is deterministic, inside the sheet, integer pixels; the PR says «draft — вид проверяет Aika»

`OutfitCanvas` (DESIGN.md: ruled paper sheet where items lie as a flat lay; mockups «Главная» (coat, shirt,
trousers, shoes, scarf) and «Конструктор образа»). Positions and sizes of drawings on a canvas are not tokens
(DESIGN.md); they come from one pure function.

`client/src/ui/flatLay.ts` (pure): `flatLay(items: {id, type}[], width, height)` → `{ id, x, y, size, z }[]` in
integer pixels. Zones by type, as in the mockups: OUTERWEAR large at the left behind (lowest `z`), TOP upper
middle, DRESS upper-middle taller, BOTTOM lower middle, SHOES bottom right, ACCESSORY right; two items of the same
type step aside by a fixed offset; an unknown type goes to the right column. Every box lies inside the canvas; the
same input gives the same output; input order is kept within a type; no layout rule about whether the items go
together (that is the server's).

`client/src/ui/OutfitCanvas.tsx`: props `{ items: Item[], height: number, onItemPress?(id) }`; measures its width
(`onLayout`), draws the ruled paper (`paper` with `rule` hairlines every `xl`, radius `chip`) and each item with
`ClothingDrawing` of WR-033 (kind from the mapping in `client/src/ui/garments.ts`, colour by the item's `Colour` from
the `item` tokens), absolutely placed by `flatLay`, with the soft contact shadow the drawing already has. An empty
list shows the sheet with a centred `ink-faint` line «Пока пусто». Tokens for everything but positions.

Test (new file): the mockup's five items in a 340 × 182 canvas are all inside and do not share a box; two TOPs do
not overlap fully; determinism; z order puts OUTERWEAR first; an empty list → `[]`. Append the home mockup's outfit
(invented items) to `SHEET`.

Screenshot: `cd client && npm run screenshot -- WR-136 --route '/#/sheet'` writes
`docs/backlog/reports/screens/WR-136.png`; read it, compare with `OutfitCanvas` in `docs/design/mockups/mockups.html`,
commit the PNG and name it in the PR. The PR says «draft — вид проверяет Aika» and describes the look in words.

### WR-137 — CalendarMonth (вид проверяет Aika)
- status: todo
- depends: WR-028, WR-033, WR-035, WR-126
- size: S
- paths: `client/src/ui/CalendarMonth.tsx`, `client/src/ui/calendarMonth.ts`, `client/src/screens/Sheet.tsx`, `client/test/calendar-month.test.mjs`, `docs/backlog/reports/screens/WR-137.png`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; the cell model is tested; the PR says «draft — вид проверяет Aika»

`CalendarMonth` (DESIGN.md: month grid; a day holds the thumb of that day's outfit; mockup «Календарь образов»).
The grid itself (weeks, Monday first, neighbour days) is computed by the caller with `monthGrid` of WR-128 and
passed in — this component does no date arithmetic (one rule in one place; if WR-128 is merged, the sample on the
sheet uses it, otherwise a hand-written grid).

`client/src/ui/calendarMonth.ts` (pure): `cellModels(weeks, thumbs: Record<iso, Item>, today: iso)` → rows of
`{ iso, day, kind: 'out' | 'day' | 'today', item: Item | null }` — `out` for days outside the month (no thumb even if
one is given), `today` for the given day inside the month. `weeks` that are not 7 wide throw.

`client/src/ui/CalendarMonth.tsx`: props `{ weeks, thumbs, today, onDay?(iso) }`; the `.cal` look: a header row
«Пн … Вс» (`xs`, extra bold, `ink-faint`), day cells with aspect .78, `card` fill, radius `chip`, shadow, the day
number top centre (`xs` bold `ink-soft`); `out` cells transparent with `ink-faint`; `today` with an inset 2 px
`terracotta` ring; a day's item as a small `ClothingDrawing` (WR-033) at the bottom of the cell. Tokens only (the
drawing size is not a token).

Test (new file): kinds for a month starting on Monday and one starting on Sunday; a thumb on an `out` day is
dropped; `today` outside the month gives no `today`; the throw. Append December 2026 with three invented thumbs to
`SHEET`.

Screenshot: `cd client && npm run screenshot -- WR-137 --route '/#/sheet'` writes
`docs/backlog/reports/screens/WR-137.png`; read it, compare with `CalendarMonth` in `docs/design/mockups/mockups.html`,
commit the PNG and name it in the PR. The PR says «draft — вид проверяет Aika» and describes the look in words.

### WR-138 — CollectionCard (вид проверяет Aika)
- status: todo
- depends: WR-028, WR-033, WR-035, WR-124, WR-126
- size: S
- paths: `client/src/ui/CollectionCard.tsx`, `client/src/screens/Sheet.tsx`, `client/test/collection-card.test.mjs`, `docs/backlog/reports/screens/WR-138.png`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; the PR says «draft — вид проверяет Aika»

`CollectionCard` (DESIGN.md: 2×2 collage of `ItemThumb`s, «+N», name, count; mockup «Шкаф»: «Офис · 17 вещей ·
+14»). The view model is already made by WR-124: `collectionCard(c)` in `client/src/collections.ts` → `{ id, name,
countText, thumbs, more }`. Reuse it; do not compute «+N» or the count text here.

`client/src/ui/CollectionCard.tsx`: props `{ card: ReturnType<typeof collectionCard>, onPress? }`; a `PaperCard`
(WR-028) with padding `sm`; a 2 × 2 grid of square cells (`paper` fill, radius `chip`, gap `xs`) holding the
`thumbs` as item drawings (use `ItemThumb` of WR-033 in its square form, or `ClothingDrawing` inside the cell if
`ItemThumb` cannot be square — read its props), the fourth cell «+N» (`sm`, extra bold, `ink-soft`) when `more` is
not null, empty cells left empty; then the name `sm` bold and `countText` `xs` `ink-soft`. Tokens only.

`collection-card.test.mjs` (new): builds the three mockup collections with `collectionCard` (counts 17, 23, 8) and
checks what the component will be given: 3 thumbs and «+14», «+20», «+5»; a collection of 2 → 2 thumbs, no «+N»
(this pins the use of WR-124's model, not a second one). Append the three mockup collections (invented items) to
`SHEET`.

Screenshot: `cd client && npm run screenshot -- WR-138 --route '/#/sheet'` writes
`docs/backlog/reports/screens/WR-138.png`; read it, compare with `CollectionCard` in `docs/design/mockups/mockups.html`,
commit the PNG and name it in the PR. The PR says «draft — вид проверяет Aika» and describes the look in words.

### WR-139 — ItemStrip: items that cannot be worn are faded, by the server's word (вид проверяет Aika)
- status: todo
- depends: WR-025, WR-028, WR-033, WR-035, WR-110, WR-126, WR-101
- size: S
- paths: `client/src/items.ts`, `client/src/fixtures/items.ts`, `client/src/ui/ItemStrip.tsx`, `client/src/ui/itemStrip.ts`, `client/src/screens/Sheet.tsx`, `client/test/item-strip.test.mjs`, `docs/backlog/reports/screens/WR-139.png`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; `wearable` is read from the server and drives the fading; the PR says «draft — вид проверяет Aika»

`ItemStrip` (DESIGN.md: horizontal row of `ItemThumb`s; items not clean are faded with their status word; mockup
«Конструктор образа»: «Рубашка · в стирке (faded) · Брюки · в ремонте (faded) · Юбка»). Whether an item can be worn
is the server's rule (invariant 1, `Item.availableForOutfit()`), sent as `wearable` since WR-110; the client never
writes `status === 'CLEAN'` for it.

1. `client/src/items.ts`: `Item` gets `wearable: boolean | null`; `parseItems` reads it when present (not a boolean
   → throw, like the other fields) and sets `null` when absent (older server). Keep everything WR-025 added
   (`next`). `client/test/items.test.mjs` must stay green untouched. In `client/src/fixtures/items.ts` (WR-101)
   give every fixture a `wearable` matching the server rule for its status.
2. `client/src/ui/itemStrip.ts` (pure): `stripEntries(items)` → `{ id, item, caption, faded }`: `faded` =
   `wearable === false`; caption = the status word (`STATUS_LABEL`) when faded, otherwise the item's name; with
   `wearable === null` nothing is faded (we do not guess the rule). Input order kept.
3. `client/src/ui/ItemStrip.tsx`: props `{ items, selected?: string[], onItemPress?(id) }`; a horizontal
   `ScrollView` of 64-wide columns: a square `ItemThumb` (WR-033) and the caption (`xs` bold `ink-soft`, one line,
   ellipsis); faded entries at opacity .45 (as `.strip .it.away`); a selected entry has an `ink` outline on its
   thumb. Faded items stay pressable — the server says ✗ when an outfit holds them (the mockup's «Чистота» line).
   Tokens only.

Test (new file): `parseItems` with `wearable` true/false/absent/garbled; `stripEntries` fading and captions;
order. Append the mockup strip (invented items, two not wearable) to `SHEET`.

Screenshot: `cd client && npm run screenshot -- WR-139 --route '/#/sheet'` writes
`docs/backlog/reports/screens/WR-139.png`; read it, compare with `ItemStrip` in `docs/design/mockups/mockups.html`,
commit the PNG and name it in the PR. The PR says «draft — вид проверяет Aika» and describes the look in words.

### WR-140 — Client: outfit suggestions, the fit check and their reasons in Russian
- status: todo
- depends: WR-022, WR-030, WR-049, WR-102, WR-103
- size: S
- paths: `client/src/api/outfits.ts`, `client/src/checks.ts`, `client/test/outfits-client.test.mjs`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; every `CheckCode` and `CheckName` of `api/openapi.yaml` has Russian text; every call checked with a fake fetch

The home and builder screens show the server's suggestions and verdicts; invariant 8 — every answer says why, the
empty one included. Read `api/openapi.yaml` (schemas of WR-049: `SuggestResult`, `Suggestion`, `CheckLine`,
`Rejection`, `FitAnswer`, `Weather`, `Occasion`; `WhyLine` of WR-030).

1. `client/src/api/outfits.ts` (through `request` of WR-102; items parsed with `parseItems`, no second parser;
   a body the contract does not allow throws): `getToday(baseUrl, {occasion, weather})` (`GET /outfits/today`),
   `getSuggestions(baseUrl, {limit?, occasion?, weather?})` (`GET /outfits/suggestions`), `getAround(baseUrl, id,
   {…})` (`GET /items/{id}/outfits`, id URL-encoded), `fitOutfit(baseUrl, {items, occasion?, weather?})` (`POST
   /outfits/fit`), `checkOutfit(baseUrl, items)` (`POST /outfits/check`, WR-030) — each with `fetchFn = fetch`
   last. Query parameters only when given; `rain`/`snow` only with `celsius`.
2. `client/src/checks.ts` (pure): `OCCASION_LABEL` («офис», «выходной», «вечер», «спорт»); `checkText(line)` →
   `{ mark: '✓' | '✗', title, text }` — title per `CheckName` («Акценты», «Комплект», «Аксессуары», «Повод»,
   «Сезон», «Верхняя одежда», «Ткань», «Обувь», «Повтор», «Отбор»), text from one Russian template per `CheckCode`
   (e.g. OUTERWEAR_MISSING «на такую погоду нужна верхняя одежда», REPEATS_OUTFIT «этот образ уже был на днях»), item
   names when the template needs them; `emptyText(result)` → Russian lines for an empty `SuggestResult`: one per
   `missing` type («нет чистой обуви»), then one per rejection with its count (`countText` of WR-103: «3 вещи в
   стирке»). It only words the server's answer — it never decides anything.

`outfits-client.test.mjs` (new): read the `CheckCode`, `CheckName` and `Occasion` enums from `../api/openapi.yaml` as
text (only those schemas) and check each has a label/template; method, path, query and body of every call with a
fake fetch; a 409 `ITEM_NOT_CLEAN` arrives as `ApiError`; three worded examples; an empty result is never worded
as an empty list. Erasable TypeScript only.

### WR-141 — Client: the wear log and wear statistics
- status: todo
- depends: WR-082, WR-083, WR-084, WR-086, WR-102, WR-103, WR-129
- size: S
- paths: `client/src/api/wear.ts`, `client/src/wearText.ts`, `client/test/wear-client.test.mjs`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; every call checked with a fake fetch; `null` values stay `null`; money and counts worded in Russian

The calendar and statistics screens read the wear log (WR-082) and the statistics (WR-083, WR-084, WR-086). Read
their schemas in `api/openapi.yaml` first (`WearEvent`, `ItemWear`, the answers of `/stats/*`).

1. `client/src/api/wear.ts` (through `request` of WR-102; items parsed with `parseItems`; a body the contract does
   not allow throws): `logWear(baseUrl, items, on?)` (`POST /wear`), `listWear(baseUrl, {from?, to?})` (`GET
   /wear`), `wearStats(baseUrl, {from?, to?})` (`GET /stats/wear`), `forgotten(baseUrl, {days?, to?})`, `mostWorn(
   baseUrl, {from?, to?})`, `costPerWear(baseUrl, {to?})` — each with `fetchFn = fetch` last; dates as ISO strings
   (`YYYY-MM-DD`), passed through unchanged; `lastWorn`, `daysSinceLastWorn`, `tenge`, `perWear` keep `null`
   (unknown is never 0 — invariant 5).
2. `client/src/wearText.ts` (pure): `tengeText(n)` → «3 333 ₸» (groups of three with U+202F: use `numberText` of
   `client/src/ui/statTile.ts` (WR-129) for thousands grouping, no `toLocaleString`, integers only, throws otherwise); `timesText(n)` → «1 раз», «2 раза», «5 раз» (with `plural` of
   WR-103); `sinceText(days)` → «сегодня», «вчера», «12 дней назад», `null` → «ни разу»; `perWearText(row)` →
   «3 333 ₸ за носку», «цена не указана» (no price), «ещё не носили» (never worn). No statistic is computed here:
   the numbers are the server's.

Test (new file): method, path, query of every call; 400 `BAD_REQUEST` arrives as `ApiError`; nulls kept; the
texts for 0, 1, 2, 5, 11, 21, 1 000, 1 234 567 and the throws.

### WR-142 — Home screen: the outfit of the day and helper tiles (вид проверяет Aika)
- status: todo
- depends: WR-023, WR-028, WR-031, WR-033, WR-035, WR-057, WR-102, WR-126, WR-128, WR-132, WR-136, WR-140
- size: S
- paths: `client/src/screens/Home.tsx`, `client/src/home.ts`, `client/src/screens/routes.tsx`, `client/test/home.test.mjs`, `docs/backlog/reports/screens/WR-142.png`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; greeting, occasion default and recent items tested; the PR says «draft — вид проверяет Aika»

Mockup «1 · Главная». Route `home`; set `DEFAULT_ROUTE` to it in `client/src/screens/routes.tsx`. Built only from
DESIGN.md components with its tokens; RN core only (`ScrollView`, `Pressable`); no new dependency.

Top to bottom: `ScreenTitle` with `greeting(hour)` («Доброе утро» 5–11, «Добрый день» 12–17, «Добрый вечер» 18–22,
«Доброй ночи» otherwise; no name in the code); `WeatherStrip` (WR-128) with today's date (`isoDate` from the
device clock), `CITY` and the chosen weather — tapping it shows a row of `Chip`s with `WEATHER_PRESETS`, «дождь»,
«снег» and the occasions (`OCCASION_LABEL` of WR-140), state kept in the screen only. `SectionTitle` «Образ на
сегодня» with the link «другой» (next suggestion, round robin; hidden with one or none). A `PaperCard` with `Tape`
holding `OutfitCanvas` (WR-136, height 182) of the suggestion's items and `WhyItFits` of its `why` lines worded by
`whyText` (WR-031). The data: `getToday` of WR-140 with the occasion (`defaultOccasion(isoDate)`: OFFICE Monday–Friday,
WEEKEND Saturday–Sunday — a display default; write it in `DECISIONS.md`) and the weather. No suggestion → the card
shows `emptyText(result)` lines instead (never an empty card: invariant 8). `SectionTitle` «Помощник» and a 2 × 2
grid of `HelperTile`s (WR-132): «Собрать образ» → `builder`; «Что с чем носить» → `list`; «Сборы в поездку» →
`trip`; «Сейчас в стирке» with the IN_WASH count from `countsByStatus` of WR-023 (`client/src/filter.ts`) →
`{name:'list', param:'IN_WASH'}`. `SectionTitle` «Недавно добавлены» with «все» → `list`, and a row of up to five
round `ItemThumb`s with `StatusDot`: `recentItems(items, 5)` = the last five of `GET /items` (the server appends new
items at the end), newest first; a thumb opens `{name:'item', param:id}`. An error shows the server's message.

`client/src/home.ts` (pure): `greeting`, `defaultOccasion`, `recentItems`, `nextIndex(i, n)`. Test (new file) each,
at the boundaries. Root `View` `testID="screen"` once loaded.

Screenshot: `cd client && npm run screenshot -- WR-142 --route '/#/home'` writes
`docs/backlog/reports/screens/WR-142.png`; read it, compare with «1 · Главная» in `docs/design/mockups/mockups.html`,
commit the PNG and name it in the PR. The PR says «draft — вид проверяет Aika» and describes the look in words.

### WR-143 — Wardrobe screen: statuses and collections (вид проверяет Aika)
- status: todo
- depends: WR-023, WR-028, WR-033, WR-035, WR-102, WR-103, WR-124, WR-126, WR-131, WR-133, WR-138
- size: S
- paths: `client/src/screens/Wardrobe.tsx`, `client/src/wardrobe.ts`, `client/src/screens/routes.tsx`, `client/test/wardrobe.test.mjs`, `docs/backlog/reports/screens/WR-143.png`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; the subtitle and the status chips are tested; the PR says «draft — вид проверяет Aika»

Mockup «2 · Шкаф». Route `wardrobe`. Built only from DESIGN.md components with its tokens; RN core only; no new
dependency.

`ScreenTitle` «Мой шкаф» with the subtitle `subtitle(n)` → «64 вещи · без ограничений» (`itemsCount` of WR-103;
n = the length of `GET /items` via `listItems` of WR-102 — no limit on items, invariant 9). A row of four
`RoundAction`s (WR-133): «Носка» → `wear`, «Хочу» without `onPress` (no wish list exists; see the questions for
Aika), «Поездка» → `trip`, «Нужно ли?» → `buy`. `SectionTitle` «Где вещи сейчас» and a wrapping row of `Chip`s:
«Все 64», then each status with its `StatusDot` colour, its word and its count from `countsByStatus` of WR-023
(`client/src/filter.ts`, zero included — reuse, do not count again); a chip opens `{name:'list', param: status}`
(«Все» → `list`). `SectionTitle` «Подборки» and a two-column grid of `CollectionCard`s (WR-138) from
`listCollections` + `collectionCard` of WR-124, then a `NewCard` (WR-131) «Новая подборка» without `onPress`
(naming a collection needs a text field, which DESIGN.md has not got yet). Collections that fail to load show the
server's message in place of the grid; the status part still shows.

`client/src/wardrobe.ts` (pure): `subtitle(n)`, `statusChips(counts, total)` → `{ key, label, count }` in the order
Все, CLEAN, IN_WASH, IN_REPAIR, ON_TRIP with the words of `STATUS_LABEL` capitalised. Test (new file): 0, 1, 64
items; chips with zero counts present. Root `View` `testID="screen"` once loaded.

Screenshot: `cd client && npm run screenshot -- WR-143 --route '/#/wardrobe'` writes
`docs/backlog/reports/screens/WR-143.png`; read it, compare with «2 · Шкаф» in `docs/design/mockups/mockups.html`,
commit the PNG and name it in the PR. The PR says «draft — вид проверяет Aika» and describes the look in words.

### WR-144 — Outfit builder: put items together, the server says why (вид проверяет Aika)
- status: todo
- depends: WR-028, WR-031, WR-033, WR-035, WR-055, WR-104, WR-126, WR-128, WR-130, WR-136, WR-139, WR-140, WR-141
- size: S
- paths: `client/src/screens/Builder.tsx`, `client/src/builder.ts`, `client/src/screens/routes.tsx`, `client/test/builder.test.mjs`, `docs/backlog/reports/screens/WR-144.png`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; choosing, the fit request and the reason lines are tested; the PR says «draft — вид проверяет Aika»

Mockup «3 · Конструктор образа». Route `builder`, optional param = an item id chosen at the start. Built only from
DESIGN.md components with its tokens; RN core only; no new dependency.

Header: «‹» back (WR-126 convention), `ScreenTitle` «Новый образ», `Button` «Сохранить». `WeatherStrip` (WR-128)
with today and the chosen preset (tap → `Chip`s of `WEATHER_PRESETS`, «дождь», «снег», as on the home screen). A
`PaperCard` with `Tape` holding `OutfitCanvas` (WR-136, height 250) of the chosen items — tapping a drawn item removes
it — and `WhyItFits` of the answer of `fitOutfit` (WR-140) for the chosen items and weather: first the `why` lines
worded by `whyText` (WR-031), then the check lines that say ✗ worded by `checkText` (WR-140); nothing chosen →
the line «Выберите вещи снизу». Under the card: `CategoryTabs` (WR-130) with `TABS` and `tabCounts` of WR-104,
then `ItemStrip` (WR-139) of `itemsInTab(items, tab)`; tapping an entry toggles it in the outfit (`selected`
outlined). Any item may be chosen: a dirty or doubled one is the server's ✗, never refused by the client (one rule
in one place). The fit request is sent after each change (the latest answer wins: ignore an older reply that arrives
late). «Сохранить» calls `logWear` of WR-141 for today with the chosen ids, then `reset({name:'calendar'})`; an
error shows the server's message (`client/src/errors.ts` of WR-112 if it exists, else the `ApiError` message).
Saving an outfit = recording it as worn today in the calendar: write this in `DECISIONS.md` as reversible.

`client/src/builder.ts` (pure): `toggle(chosen, id)` (order kept, an id once), `fitRequest(chosen, weather)` →
the body of `POST /outfits/fit` (`null` when nothing is chosen), `latest(seq)` helper for "the newest reply wins".
Test (new file) each. Root `View` `testID="screen"` once the items have loaded.

Screenshot: `cd client && npm run screenshot -- WR-144 --route '/#/builder/white-shirt'` (an item id of the seed;
check `GET /items`) writes `docs/backlog/reports/screens/WR-144.png`; read it, compare with «3 · Конструктор образа»
in `docs/design/mockups/mockups.html`, commit the PNG and name it in the PR. The PR says «draft — вид проверяет
Aika» and describes the look in words.

### WR-145 — Calendar of outfits with the month's totals (вид проверяет Aika)
- status: todo
- depends: WR-028, WR-033, WR-035, WR-126, WR-128, WR-129, WR-137, WR-139, WR-141
- size: S
- paths: `client/src/screens/Calendar.tsx`, `client/src/calendarScreen.ts`, `client/src/screens/routes.tsx`, `client/test/calendar-screen.test.mjs`, `docs/backlog/reports/screens/WR-145.png`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; day thumbs and month totals are tested; the PR says «draft — вид проверяет Aika»

Mockup «4 · Календарь образов». Route `calendar`, optional param `YYYY-MM` (default: this month by the device
clock). Built only from DESIGN.md components with its tokens; RN core only; no new dependency.

`ScreenTitle` with `monthTitle` (WR-128) and «‹ 2026 ›» on the right (‹ › move one month: `go` with the new param).
`CalendarMonth` (WR-137) with `monthGrid(y, m)` and the day thumbs from `listWear` of WR-141 for the month (`from`
= the 1st, `to` = the last day). `SectionTitle` «Итоги месяца» and three `StatTile`s (WR-129): the number of wear
events of the month with «образов записано» (`OUTFIT_FORMS` of WR-103 for the word: «1 образ записан» / «14 образов
записано»); «чаще всего:» + the name and a small drawing of the item with the highest `timesWorn` in `wearStats` for
the month (ties: the first in the server's order; none worn → «—»); the count of items with `timesWorn` 0 with
«вещей не надевались» (plural). Then a `PaperCard`: the first item of `wearStats` with `timesWorn` 0 and `wearable`
false — its `ItemThumb` with `StatusDot`, «{name} ни разу за месяц — сейчас {status word}» and its `StatusBadge`;
no such item → no card. An empty month shows the grid with no thumbs and the tiles with 0 (logs start empty).

`client/src/calendarScreen.ts` (pure): `dayThumbs(events, itemsById)` → `Record<iso, Item>`: for each day the
**last** event of that day; its item shown is the first DRESS, else the first TOP, else the first item (a display
choice: write it in `DECISIONS.md`); `monthTotals(events, stats)` → the three tile values; `shiftMonth('2026-12',
±1)`. Test (new file): two events on a day, a day with only shoes, year boundaries, ties, the empty month.
Root `View` `testID="screen"` once loaded.

Screenshot: `cd client && npm run screenshot -- WR-145 --route '/#/calendar'` writes
`docs/backlog/reports/screens/WR-145.png`; read it, compare with «4 · Календарь образов» in
`docs/design/mockups/mockups.html`, commit the PNG and name it in the PR. The PR says «draft — вид проверяет Aika»
and describes the look in words (the log is empty on a fresh server: say so).

### WR-146 — Item card as in the mockup: status since, switch, what goes with it (вид проверяет Aika)
- status: todo
- depends: WR-010, WR-024, WR-025, WR-028, WR-031, WR-033, WR-035, WR-087, WR-109, WR-126, WR-128, WR-134, WR-140
- size: S
- paths: `client/src/screens/ItemDetails.tsx`, `client/src/itemCard.ts`, `client/src/api/itemCard.ts`, `client/src/api/items.ts`, `client/test/item-card.test.mjs`, `docs/backlog/reports/screens/WR-146.png`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; chips, the badge text and the hint from `next` are tested; the PR says «draft — вид проверяет Aika»

Mockup «5 · Карточка вещи — статусы». Route `item` (param = id), the screen of WR-024/WR-025, reworked to the
mockup. Read `client/src/screens/ItemDetails.tsx` first; keep its logic tests green untouched.

Top: «‹» back and a `StatusBadge` «в стирке с 1 декабря» (`badgeText(status, since)`; `since` from `GET
/items/{id}/history` of WR-087 formatted by `dayMonth` of WR-128; `since` null → only the status word). A
`PaperCard` with `Tape` and the item's large drawing (`ClothingDrawing` of WR-033, about 150 px). `ScreenTitle`
with the name; a row of `Chip`s `attributeChips(item)`: type, fabric, formality (labels of WR-022) and seasons
(«Круглый год» when all four, else the season labels joined by «, »). `SectionTitle` «Где она сейчас»,
`StatusSwitch` (WR-134) with the item's `next`; a move calls `changeStatus` of WR-025 and reloads; a refusal shows
the server's message. Under it a small `ink-soft` line `nextHint(next)` («Отсюда можно: в шкаф, в ремонт.»; empty
`next` → «Сейчас статус не меняется.») — built from `next` only, never from a table of the client.
`SectionTitle` «С чем носить» with «все N» (N = `goes.length`) → `{name:'builder', param:id}`, and a `PaperCard` with
`WhyItFits` of two lines: the first item of `goes` with ✓ and the first of `doesNot` with ✗ (from `GET
/items/{id}/matches`, WR-010); each line's text is `whyText` (WR-031) of one line of `checkOutfit([id, partner])`
(WR-140): for ✗ the first failing line, for ✓ the COLOUR line. Empty lists → no line for that side.

Data: `getItem` (`GET /items/{id}`, WR-109) — if `client/src/api/items.ts` has it (WR-125), use it; otherwise add it
there exactly as WR-125 describes. `client/src/api/itemCard.ts`: `getMatches`, `getHistory` through `request` of
WR-102. `client/src/itemCard.ts` (pure): `badgeText`, `attributeChips`, `nextHint`. Test (new file): each, every
status, a fake fetch for both calls. Root `View` `testID="screen"` once loaded.

Screenshot: `cd client && npm run screenshot -- WR-146 --route '/#/item/blue-jeans'` (a seed item in the wash; check
`GET /items`) writes `docs/backlog/reports/screens/WR-146.png`; read it, compare with «5 · Карточка вещи» in
`docs/design/mockups/mockups.html`, commit the PNG and name it in the PR. The PR says «draft — вид проверяет Aika»
and describes the look in words.

### WR-147 — Wear statistics screen: forgotten, most worn, cost per wear (вид проверяет Aika)
- status: todo
- depends: WR-022, WR-028, WR-033, WR-035, WR-126, WR-128, WR-129, WR-141
- size: S
- paths: `client/src/screens/WearStats.tsx`, `client/src/wearScreen.ts`, `client/src/screens/routes.tsx`, `client/test/wear-screen.test.mjs`, `docs/backlog/reports/screens/WR-147.png`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; the period and the rows are tested; the PR says «draft — вид проверяет Aika»

There is no mockup of this screen: build it only from DESIGN.md components with its tokens, in the manner of the
calendar's «Итоги месяца» (no new look, no new component; if something is missing, park with a proposal). Route
`wear` (the «Носка» action of the wardrobe screen). RN core only; no new dependency.

«‹» back; `ScreenTitle` «Носка» with the subtitle of the period; a row of `Chip`s «30 дней · 90 дней · всё время»
(selected = ink outline). Three `StatTile`s: wear events in the period (`listWear`), items worn at least once and
items never worn in the period (`wearStats` of WR-141). `SectionTitle` «Давно не надевала» — up to 10 rows from
`forgotten` (`days` = the period, 30 for «всё время»), each on a `PaperCard`: round `ItemThumb` with `StatusDot`,
the name and `sinceText`. `SectionTitle` «Чаще всего» — one row per type from `mostWorn` («Верх» label of WR-022,
the item's name, `timesText`). `SectionTitle` «Цена за носку» — rows from `costPerWear` with `perWearText`; items
without a price come last as one line «у N вещей не указана цена» (prices are set elsewhere; this screen only reads).
Empty logs show zeros and the line «Пока ничего не записано» — never a blank screen.

`client/src/wearScreen.ts` (pure): `periodRange(key, todayIso)` → `{from, to}` (`addDays` of WR-128; «всё время» →
no `from`); `costRows(answer)` → priced rows in the server's order plus the count of unpriced ones. Test (new file):
the three periods across a month and a year boundary; cost rows with nulls. Root `View` `testID="screen"` once
loaded.

Screenshot: `cd client && npm run screenshot -- WR-147 --route '/#/wear'` writes
`docs/backlog/reports/screens/WR-147.png`; read it, check it against DESIGN.md and the calendar mockup, commit the PNG
and name it in the PR. The PR says «draft — вид проверяет Aika» and describes the look in words.

### WR-148 — Trip packing screen: plan, depart and come back (вид проверяет Aika)
- status: todo
- depends: WR-022, WR-028, WR-033, WR-035, WR-089, WR-090, WR-102, WR-103, WR-126
- size: S
- paths: `client/src/screens/Trip.tsx`, `client/src/trip.ts`, `client/src/api/trips.ts`, `client/src/screens/routes.tsx`, `client/test/trip.test.mjs`, `docs/backlog/reports/screens/WR-148.png`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; the calls, the presets and the shortage texts are tested; the PR says «draft — вид проверяет Aika»

There is no mockup of this screen: build it only from DESIGN.md components with its tokens (no new look; no text
field — choices are `Chip`s). Route `trip` (home tile «Сборы в поездку», wardrobe action «Поездка»). RN core only.

1. `client/src/api/trips.ts` (through `request` of WR-102, items parsed with `parseItems`): `planTrip(baseUrl,
   {days, minTemp, maxTemp, laundry})` (`POST /trips/plan`, WR-089), `depart(baseUrl, ids)` (`POST
   /trips/departures`, WR-090), `returnItems(baseUrl, [{id, status}])` (`POST /trips/returns`); `fetchFn` last.
2. `client/src/trip.ts` (pure): `TRIP_DAYS` [2, 3, 5, 7, 10, 14]; `TRIP_TEMPS` — «мороз» −15…−5, «холодно» −5…5,
   «прохладно» 5…15, «тепло» 15…25, «жара» 25…35 (display presets, not a rule: what to pack is the server's
   `PackTrip`; write them in `DECISIONS.md`); `shortageText(s)` → «Обувь: нужно 2, нашлось 1» (type label of WR-022);
   `planIds(plan)` → every item id of the slots, in slot order, once.
3. Screen: «‹» back; `ScreenTitle` «Сборы в поездку»; `SectionTitle`s with `Chip` rows for days, temperature and
   «есть стирка»; `Button` «Собрать» → the plan: per slot a `SectionTitle` «{type} · нужно N» and a row of
   `ItemThumb`s; shortages as `WhyItFits`-style ✗ lines if `WhyItFits` accepts plain lines (read its props), else
   `ink-soft` text lines. `Button` «Взять в поездку» → `depart(planIds)`; success shows «{countText} в поездке»; a
   409 shows the server's message (`client/src/errors.ts` of WR-112 if it exists). Section «Вернуться»: the items
   of `GET /items` whose status is ON_TRIP (a display filter on the server's status) with two quiet `Button`s «Всё
   чистое» and «Всё в стирку» → `returnItems`. Nothing changes status without a tap.

Test (new file): calls with a fake fetch (method, path, body), `planIds` with an item in two slots, every shortage
type worded. Root `View` `testID="screen"`.

Screenshot: `cd client && npm run screenshot -- WR-148 --route '/#/trip'` writes
`docs/backlog/reports/screens/WR-148.png`; read it, check it against DESIGN.md, commit the PNG and name it in the PR.
The PR says «draft — вид проверяет Aika» and describes the look in words.

### WR-149 — «Нужно ли?»: check a thing before buying it (вид проверяет Aika)
- status: todo
- depends: WR-022, WR-028, WR-033, WR-035, WR-092, WR-102, WR-103, WR-126
- size: S
- paths: `client/src/screens/ShouldBuy.tsx`, `client/src/buy.ts`, `client/src/api/buy.ts`, `client/src/screens/routes.tsx`, `client/test/buy.test.mjs`, `docs/backlog/reports/screens/WR-149.png`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; every reason code and answer of the contract has Russian text; the PR says «draft — вид проверяет Aika»

There is no mockup of this screen: build it only from DESIGN.md components with its tokens (no text field —
the candidate is described with `Chip`s). Route `buy` (wardrobe action «Нужно ли?»). RN core only. The verdict is the
server's (WR-092, `ShouldBuy`); the client only words it.

1. `client/src/api/buy.ts`: `checkBuy(baseUrl, candidate, fetchFn = fetch)` (`POST /buy/check`) through `request` of
   WR-102; `similar` and `pairs[].item` parsed with `parseItems`; a body the contract does not allow throws.
2. `client/src/buy.ts` (pure): `ANSWER_TITLE` (BUY «Брать», THINK «Подумать», SKIP «Не брать»); `reasonText(reason,
   answer)` → Russian per code from the answer's own data: NO_SIMILAR «Похожего у тебя нет», ALREADY_HAVE_SIMILAR
   «Похожее уже есть: {names of similar}», OPENS_PAIRS «Есть с чем носить: {countText(pairs.length)}»,
   OPENS_NO_PAIRS «Из чистого не с чем носить», FILLS_GAP «Закроет пробел: {type} для «{formality}»» (the n-th
   FILLS_GAP reason ↔ the n-th of `fills`), FILLS_NO_GAP «Пробелов не закрывает»; `candidateComplete(c)` — every
   field chosen (seasons at least one); UNKNOWN is never offered.
3. Screen: «‹» back; `ScreenTitle` «Нужно ли?»; `SectionTitle`s «Что это», «Цвет», «Узор», «Ткань», «Сезоны»,
   «Строгость» with `Chip` rows of the values (labels of WR-022, UNKNOWN left out; seasons multi-select); `Button`
   «Проверить» (active when `candidateComplete`) → a `PaperCard` with `Tape`: `SectionTitle` of the answer title,
   `WhyItFits` lines of the reasons if it accepts plain lines (read its props) else text lines, «Похожие» and «С чем
   носить» as rows of `ItemThumb`s. Nothing is stored; a 400 shows the server's message.

Test (new file): read the answer and reason-code enums from the `/buy/check` response schema in `../api/openapi.yaml`
(if the codes are not an enum there, use the six above) and check each has text; worded examples; the call with a
fake fetch. Root `View` `testID="screen"`.

Screenshot: `cd client && npm run screenshot -- WR-149 --route '/#/buy'` writes
`docs/backlog/reports/screens/WR-149.png`; read it, check it against DESIGN.md, commit the PNG and name it in the PR.
The PR says «draft — вид проверяет Aika» and describes the look in words.

### WR-150 — Measurements and fit notes beside the doll: MeasureRow, FitNote (вид проверяет Aika)
- status: todo
- depends: WR-021, WR-027, WR-028, WR-035, WR-105, WR-126
- size: S
- paths: `client/src/ui/MeasureRow.tsx`, `client/src/ui/FitNote.tsx`, `client/src/ui/fitNotes.ts`, `client/src/screens/Avatar.tsx`, `client/src/screens/Sheet.tsx`, `client/test/fit-notes.test.mjs`, `docs/backlog/reports/screens/WR-150.png`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; every fit-note code of the contract has Russian text; centimetres only from `units.ts`; the PR says «draft — вид проверяет Aika»

Mockup «6 · Кукла для примерки»: beside the doll «Мерки» (Рост 168 см, Грудь 88 см …) and under it «Как сидит»
(«1 Рубашка: рукав короче на 2 см, в груди свободно.», «2 Брюки: по длине и в талии сидят.»).

1. `client/src/ui/MeasureRow.tsx` (DESIGN.md: a measurement name and value in centimetres, mm inside): props
   `{ name, mm }`; value = `mmToCmText(mm) + ' см'` of WR-105 (never divide here); `.measure` look: `sm`, the value
   extra bold, a dashed `rule` line between rows. 
2. `client/src/ui/FitNote.tsx` (DESIGN.md: one line about fit with a small numbered marker): props `{ n, garment,
   text, ok }`; an 18 px circle with `n` in `on-accent` — `mustard` when there is a problem, `sage` when the garment
   fits — then «{garment}: {text}». The doll's matching numbered markers are WR-027's; reuse its numbering.
3. `client/src/ui/fitNotes.ts` (pure): `noteText(note)` → Russian per code of the fit notes in the `POST
   /avatar/dress` answer (WR-021; read the codes and fields from `api/openapi.yaml`): TOO_TIGHT «тесно в {груди /
   талии / бёдрах}», TOO_LOOSE «свободно в …», SLEEVE_SHORT «рукав короче», SLEEVE_LONG «рукав длиннее», LEG_SHORT
   «брюки короче», LEG_LONG «брюки длиннее», plus `diffText` of WR-105 («на 2 см») when the note carries a
   difference; `garmentLine(notes)` → the notes joined by «, » with a capital letter and a full stop, or «сидит.»
   when there are none (marker `ok`); `MEASURE_ROWS` — the measurement names in order (Рост, Плечи, Грудь, Талия,
   Бёдра, Рука, Шаг) mapped to the request's fields.
4. `client/src/screens/Avatar.tsx` (WR-027): add the «Мерки» column of `MeasureRow`s for the invented figure and the
   «Как сидит» `PaperCard` of `FitNote`s, one per garment of the answer, as in the mockup. Keep the doll and its
   scaling as they are; WR-027's tests stay untouched. Append one sample of each component to `SHEET`.

Test (new file): every fit-note code from the contract has text; `garmentLine` with none, one and three notes;
`MEASURE_ROWS` covers every measurement field of the request schema.

Screenshot: `cd client && npm run screenshot -- WR-150 --route '/#/me'` writes
`docs/backlog/reports/screens/WR-150.png`; read it, compare with «6 · Кукла для примерки» in
`docs/design/mockups/mockups.html`, commit the PNG and name it in the PR. The PR says «draft — вид проверяет Aika» and
describes the look in words.

## Follow-ups decided on 26 November

### WR-151 — TextField (вид проверяет Aika)
- status: todo
- depends: WR-028, WR-035, WR-126, WR-129
- size: S
- paths: `client/src/ui/TextField.tsx`, `client/src/ui/textField.ts`, `client/src/screens/Sheet.tsx`, `client/test/text-field.test.mjs`, `docs/backlog/reports/screens/WR-151.png`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; the length note and the colour-literal check are tested; the PR says «draft — вид проверяет Aika»

`TextField` (DESIGN.md component table, added 26 November: one-line input on `card`, radius `chip`, label above in
`ink-soft`, placeholder `ink-faint`, error below in `terracotta`; a multiline variant for pasting a saved model
answer; see `.field` in the component sheet of `docs/design/mockups/mockups.html`). Read both first; do not invent
anything the table and the sheet do not show.

`client/src/ui/TextField.tsx`: props `{ label, value, onChange(text), placeholder?, error?: string | null,
multiline?: boolean, maxLength?: number, editable?: boolean }`. React Native `TextInput` (core, no new dependency):
`card` fill, radius `chip`, shadow as the sheet shows, padding `sm`/`md`, text `md` `ink`, placeholder colour
`ink-faint`; the label `xs` bold `ink-soft` above; the error `xs` `terracotta` below (the error is a sentence given
by the screen — this component decides nothing); multiline: at least 6 lines tall, text aligned to the top, scrolls
inside. Tokens only.

`client/src/ui/textField.ts` (pure; erasable TypeScript; imports with `.ts`): `lengthNote(value, max)` → `null`
until the text reaches 90 % of `max`, then «9 500 / 10 000» (groups of three with U+202F: use `numberText` of
`client/src/ui/statTile.ts` (WR-129) for thousands grouping — do not write a second grouping); no `max` → `null`. The component
shows the note right-aligned under the field when not null.

`text-field.test.mjs` (new): `lengthNote` at 0, 89 %, 90 %, 100 %, no max; reads `TextField.tsx` as text and checks
it has no colour literal (`#…`, `rgb(`) and imports `tokens.ts`. Append to `SHEET` the two samples of the mockup
sheet: «Название» filled with «Голубые джинсы», and «Ответ модели» multiline with the placeholder «Вставь
сохранённый ответ…» and the error «Не вижу тип вещи — выбери его».

Screenshot: `cd client && npm run screenshot -- WR-151 --route '/#/sheet'` writes
`docs/backlog/reports/screens/WR-151.png`; read it, compare with `TextField` in `docs/design/mockups/mockups.html`,
commit the PNG and name it in the PR. The PR says «draft — вид проверяет Aika» and describes the look in words.

### WR-152 — Add an item from a pasted saved model answer (вид проверяет Aika)
- status: todo
- depends: WR-022, WR-028, WR-033, WR-035, WR-112, WR-123, WR-125, WR-126, WR-142, WR-151
- size: S
- paths: `client/src/screens/AddItem.tsx`, `client/src/addItem.ts`, `client/src/errors.ts`, `client/src/screens/routes.tsx`, `client/src/screens/Home.tsx`, `client/test/add-item.test.mjs`, `docs/backlog/reports/screens/WR-152.png`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; the request body and the field errors are tested; nothing about completeness is decided in the client; the PR says «draft — вид проверяет Aika»

Version 1 has no model calls: the person pastes the text a model answered and confirms the card with corrections
(intent 01, invariant 5 — what the answer lacks stays unknown until the person chooses it). Route `add`. Built only
from DESIGN.md components with its tokens; RN core only; no new dependency.

Screen: «‹» back; `ScreenTitle` «Новая вещь»; a multiline `TextField` (WR-151) «Ответ модели» (`maxLength` 10 000,
as `POST /cards/parse` allows) and `Button` «Разобрать» → `parseCard` of WR-123. Then one block per row of
`draftRows` (WR-123), in its order: `SectionTitle` with the row's title; for `name` a `TextField` prefilled with the
draft's name; for the other keys a wrapping row of `Chip`s with the values of that enum (labels of WR-022; seasons
multi-select; the drafted value selected; `UNKNOWN` never offered as a choice — choosing nothing leaves it unknown);
the row's `doubt` sentence under it in `terracotta` while the person has not chosen. `Button` «Добавить» → `addItem`
of WR-125 with `addBody(result, chosen)`; 201 → `reset` to `{name:'item', param: newId}`. A 400 `INCOMPLETE_CARD`
marks the listed `fields` with the sentence of `client/src/errors.ts` (WR-112) for that code (add the `INCOMPLETE_CARD` entry if missing); other errors show the
server's message on top. The client never pre-checks completeness: the server's `ConfirmCard` decides (one rule in
one place) — «Добавить» is always active once something was parsed.

Entry point: on the home screen (WR-142) a quiet `Button` «Добавить вещь» under the «Недавно добавлены» row → `add`
(no second link in its `SectionTitle`; the central «+» keeps opening the builder — decided 26 November; write it in `DECISIONS.md`).

`client/src/addItem.ts` (pure): `addBody(result, chosen)` → `NewItem`: for each key the person's choice if any,
else the draft's value when it is known, else the key is left out (never `UNKNOWN` invented, never a guess);
`fieldErrors(apiError)` → `Record<key, sentence>` from `ApiError.fields`. Test (new file): a clean draft with no
choices, a garbled draft corrected, an empty draft with only a name; seasons order kept; `fieldErrors` with two
fields and with none.

Screenshot: `cd client && npm run screenshot -- WR-152 --route '/#/add'` writes
`docs/backlog/reports/screens/WR-152.png`; read it, check it against DESIGN.md and the `TextField` sample of the
mockups, commit the PNG and name it in the PR. The PR says «draft — вид проверяет Aika» and describes the look in
words (the empty form; describe the parsed state from running it by hand with an invented answer).

### WR-153 — Name a new collection: NewCard opens a TextField (вид проверяет Aika)
- status: todo
- depends: WR-028, WR-035, WR-112, WR-124, WR-126, WR-143, WR-151
- size: S
- paths: `client/src/screens/NewCollection.tsx`, `client/src/newCollection.ts`, `client/src/errors.ts`, `client/src/screens/Wardrobe.tsx`, `client/src/screens/routes.tsx`, `client/test/new-collection.test.mjs`, `docs/backlog/reports/screens/WR-153.png`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; the trimmed name and the error mapping are tested; the PR says «draft — вид проверяет Aika»

The wardrobe screen (WR-143) shows `NewCard` «Новая подборка» without an action. Give it `onPress` → `go({name:
'collection-new'})` — the only change to `Wardrobe.tsx`.

Route `collection-new`: «‹» back; `ScreenTitle` «Новая подборка»; a `TextField` (WR-151) «Название» (placeholder
«Например, Офис»); `Button` «Создать» → `createCollection` of WR-124 with `trimmedName(text)`; success → `back()`
(the wardrobe reloads its collections when it is shown again — check how WR-143 loads them; if it loads only once,
reload on focus by re-running its load when the route becomes current, without changing its look). Errors: 409
`DUPLICATE_NAME` and 400 `BAD_REQUEST` are shown under the field as the sentence of `client/src/errors.ts` (WR-112; add `DUPLICATE_NAME` if missing);
the server decides what a valid or duplicate name is (`CollectionBook`, WR-107) — the client only trims.

`client/src/newCollection.ts` (pure): `trimmedName(text)` (outer spaces removed, inner runs of spaces collapsed;
nothing else); `nameError(apiError)` → a sentence for the field or `null` for errors that belong on top. Test (new
file): trimming cases; 409 and 400 map to the field, a network error does not; the create call with a fake fetch
sends `{name}`.

Screenshot: `cd client && npm run screenshot -- WR-153 --route '/#/collection-new'` writes
`docs/backlog/reports/screens/WR-153.png`; read it, check it against DESIGN.md, commit the PNG and name it in the PR.
The PR says «draft — вид проверяет Aika» and describes the look in words.

### WR-154 — Open a collection: its items, read-only (вид проверяет Aika)
- status: todo
- depends: WR-028, WR-033, WR-035, WR-103, WR-124, WR-126, WR-143, WR-153
- size: S
- paths: `client/src/screens/Collection.tsx`, `client/src/collectionScreen.ts`, `client/src/screens/Wardrobe.tsx`, `client/src/screens/routes.tsx`, `client/test/collection-screen.test.mjs`, `docs/backlog/reports/screens/WR-154.png`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; the grid rows and the subtitle are tested; the PR says «draft — вид проверяет Aika»

`CollectionCard`s on the wardrobe screen (WR-143) go nowhere yet. Give them `onPress` → `go({name:'collection',
param: id})` — the only change to `Wardrobe.tsx` (WR-153 changed the `NewCard` line; keep it).

Route `collection` (param = collection id): «‹» back; `ScreenTitle` with the collection's name and the subtitle
`itemsCount` of WR-103 («17 вещей», from the server's items); a grid of three columns of round `ItemThumb`s (WR-033)
with `StatusDot` and the name under each (`xs` bold, one line, ellipsis); a thumb opens `{name:'item', param:id}`.
Data: `getCollection` of WR-124. An empty collection shows «Здесь пока пусто» in `ink-faint`; an unknown id (404
`UNKNOWN_COLLECTION`) shows the server's message and the back mark. Read-only: renaming and adding/removing items
(WR-120) are not part of this task. Built only from DESIGN.md components with its tokens; RN core only.

`client/src/collectionScreen.ts` (pure): `gridRows(items, columns)` → rows of at most `columns` items in the
server's order, the last row padded with `null`; `columns < 1` throws. Test (new file): 0, 1, 3, 4, 17 items.
Root `View` `testID="screen"` once loaded.

Screenshot: `cd client && npm run screenshot -- WR-154 --route '/#/collection/<id>'` (an id from `GET
/collections`, e.g. the seeded «Офис») writes `docs/backlog/reports/screens/WR-154.png`; read it, check it against
DESIGN.md, commit the PNG and name it in the PR. The PR says «draft — вид проверяет Aika» and describes the look in
words.

### WR-155 — «Хочу» opens «Нужно ли?» (вид проверяет Aika)
- status: todo
- depends: WR-028, WR-035, WR-143, WR-147, WR-148, WR-149, WR-153, WR-154
- size: S
- paths: `client/src/screens/Wardrobe.tsx`, `client/src/wardrobe.ts`, `client/test/wardrobe-actions.test.mjs`, `docs/backlog/reports/screens/WR-155.png`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; every round action of the wardrobe opens a registered route; the PR says «draft — вид проверяет Aika»

Decided on 26 November: «Хочу» on the wardrobe screen has no wish list behind it; a wish is a thing one is thinking
of buying, so it opens the «Нужно ли?» screen (route `buy`, WR-149). Write the decision in `DECISIONS.md` (reversible).

In `client/src/wardrobe.ts` (WR-143) add `ROUND_ACTIONS` — the four actions in mockup order with their label, icon,
accent and route: «Носка» → `wear`, «Хочу» → `buy`, «Поездка» → `trip`, «Нужно ли?» → `buy` — and make
`Wardrobe.tsx` render the row from it (no other change; keep the `NewCard` and `CollectionCard` lines of WR-153/154
if present). `wardrobe-actions.test.mjs` (new; `client/test/wardrobe.test.mjs` stays untouched): four actions in
order, every one has a route, and each route name appears as a key in `client/src/screens/routes.tsx` (read that
file as text: it imports React components, which Node cannot load).

Screenshot: `cd client && npm run screenshot -- WR-155 --route '/#/wardrobe'` writes
`docs/backlog/reports/screens/WR-155.png`; read it, compare with «2 · Шкаф» in `docs/design/mockups/mockups.html`,
commit the PNG and name it in the PR. The PR says «draft — вид проверяет Aika» and describes the look in words.

### WR-156 — Choose what the doll tries on: CategoryTabs and the item strip (вид проверяет Aika)
- status: todo
- depends: WR-028, WR-035, WR-130, WR-139, WR-150
- size: S
- paths: `client/src/screens/Avatar.tsx`, `client/src/avatar/tryOn.ts`, `client/test/try-on.test.mjs`, `docs/backlog/reports/screens/WR-156.png`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; choosing per tab is tested; impossible outfits are the server's answer; the PR says «draft — вид проверяет Aika»

Mockup «6 · Кукла для примерки»: under the fit notes, `CategoryTabs` «Верх · Низ · Платья · Верхняя». Let the person
choose what the doll wears.

`client/src/avatar/tryOn.ts` (pure): `TRY_TABS` — `TOP` «Верх», `BOTTOM` «Низ», `DRESS` «Платья», `OUTERWEAR`
«Верхняя» (the doll's own tabs, as in the mockup; the builder's `TABS` of WR-104 are a different grouping — do not
change them); `itemsForTab(items, key)` keeps the server's order; `choose(chosen, item)` → the new list of chosen ids:
at most one item per tab (choosing another item of the same tab replaces it, choosing the chosen one removes it),
order of tabs kept. Whether a dress goes with a top, or an outfit is possible at all, is the server's: `POST
/avatar/dress` answers 409 with the problems (WR-021) — show them, never pre-check them.

`client/src/screens/Avatar.tsx`: add `CategoryTabs` (WR-130) with `TRY_TABS` under «Как сидит», and an `ItemStrip`
(WR-139) of `itemsForTab(items of GET /items, tab)`; a tap calls `choose` and asks `POST /avatar/dress` again with the
same invented figure and the chosen items (reuse WR-027's call and its scaling; the doll, `MeasureRow`s and
`FitNote`s of WR-150 update from the new answer). Send sizes only for the items WR-027 invented sizes for; a chosen item without
a size gets the FitNote line «размер не указан» (not ok), never «сидит.». A 409 shows the server's problems in
`ink-soft` and keeps the last good drawing. WR-027's and WR-150's tests stay untouched.

Test (new file): each tab's items; replace within a tab; remove; two tabs chosen keep tab order; an unknown type is
in no tab; a chosen item without a size gets «размер не указан» (not ok), never «сидит.».

Screenshot: `cd client && npm run screenshot -- WR-156 --route '/#/me'` writes
`docs/backlog/reports/screens/WR-156.png`; read it, compare with «6 · Кукла для примерки» in
`docs/design/mockups/mockups.html`, commit the PNG and name it in the PR. The PR says «draft — вид проверяет Aika» and
describes the look in words.

### WR-157 — «У тебя уже есть N похожих» after adding an item
- status: todo
- depends: WR-068, WR-109, WR-121
- size: S
- paths: `api/openapi.yaml`, `domain/src/main/java/wardrobe/domain/buy/Candidate.java`, `domain/src/main/java/wardrobe/domain/buy/OwnedLike.java`, `domain/src/test/java/wardrobe/domain/buy/OwnedLikeTest.java`, `app/src/main/java/wardrobe/app/web/SimilarController.java`, `app/src/test/java/wardrobe/app/SimilarApiTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.buy.OwnedLikeTest' && ./gradlew :app:test --tests 'wardrobe.app.SimilarApiTest'`
- expect: green; the count comes from `Similar.to` (WR-068) only; the item itself is never counted

The problem behind the app: things are bought three times. What counts as «similar» is decided once, by fragment
B's `Similar.to` (WR-068: same type, same colour family, same formality) — reuse it, never a second rule.

Why not a field in the `POST /items` body: WR-121's `AddItemApiTest` validates the 201 body against `Item`
(`additionalProperties: false`), and existing tests are never changed. So the answer comes from a new read-only
endpoint the client calls right after adding (write this in `DECISIONS.md`).

1. Domain: `Candidate.of(Item)` (static, in `Candidate.java` of WR-068) → the card of an owned item; an item with an
   `UNKNOWN` colour, pattern or fabric → `Optional.empty()` (the candidate refuses unknown fields — we cannot vouch
   for it; never guess). `OwnedLike.of(ItemId id, List<Item> catalogue)` → `Optional<List<Item>>`: the item is looked
   up (absent → `IllegalArgumentException`), then `Similar.to(candidate, catalogue without that item)`; empty when
   the candidate is empty. `OwnedLikeTest` (new; reuse `BuyItems` of WR-068, add a new helper file if you need other
   items): the item itself never counted; two similar; none; UNKNOWN colour → empty; unknown id → IAE.
2. REST, contract first: `GET /items/{id}/similar` → `{ "known": boolean, "count": integer ≥ 0, "items": [Item] }`
   (`known` false and `count` 0 when the domain answered empty; `additionalProperties: false`); unknown id → 404
   `UNKNOWN_ITEM` (throw `UnknownItem`, WR-008's advice answers). New `SimilarController` calls `OwnedLike` with
   `catalog.all()` and maps items with `ItemView.of`; mind the route order next to `/items/{id}` (WR-109).
   `SimilarApiTest` (real HTTP, bodies validated against the contract) on the seed catalogue: work the expected
   count out from the seed and the rule of WR-068 and write the reasoning in a comment; 404.
The client part (the sentence on the add screen) is WR-158.

### WR-158 — The add screen says how many similar items you already have (вид проверяет Aika)
- status: todo
- depends: WR-157, WR-152, WR-035
- size: S
- paths: `client/src/api/similar.ts`, `client/src/screens/AddItem.tsx`, `client/test/similar.test.mjs`, `docs/backlog/reports/screens/WR-158.png`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; the client words the server's number and decides nothing about similarity; the PR says «draft — вид проверяет Aika»

The server counts similar items you already own (`GET /items/{id}/similar`, WR-157; the rule is WR-068's
`Similar.to`) — the client only words the answer.
1. `client/src/api/similar.ts` — `getSimilar(baseUrl, id, fetchFn = fetch)` through `request` of WR-102, items
   parsed with `parseItems`; `similarText(answer)` → `null` when `known` is false or `count` is 0, else «У тебя уже
   есть N похожих вещей» with the plural of WR-103 («У тебя уже есть 1 похожая вещь», «… 2 похожие вещи», «… 5
   похожих вещей») — words only.
2. `client/src/screens/AddItem.tsx` (WR-152): after a successful add, call `getSimilar` for the new id and show the
   sentence in `ink-soft` (pass it to the item card's route as a one-time note, or show it on the add screen for a
   moment before moving on — choose the simplest and describe it in the PR). `known: false` → no sentence; a failed
   call shows nothing either and never undoes the add. WR-152's tests stay untouched.
`similar.test.mjs` (new): the call with a fake fetch; the texts for 0, 1, 2, 5, 11, 21 and `known: false`.
Screenshot: `cd client && npm run screenshot -- WR-158 --route '/#/add'` writes
`docs/backlog/reports/screens/WR-158.png`; read it, check it against DESIGN.md, commit the PNG and name it in the PR.
The PR says «draft — вид проверяет Aika» and describes the look in words (the sentence appears only after an add:
describe it from running the add by hand with an invented answer).

## Tech debt of 27 November

### WR-160 — The filter Chip shows a status dot, as on the wardrobe mockup (вид проверяет Aika)
- status: todo
- depends: WR-028, WR-035
- size: S
- paths: `client/src/ui/Chip.tsx`, `client/src/ui/chipStatus.ts`, `client/test/chip-status.test.mjs`, `client/src/filter.ts`, `client/App.tsx`, `client/src/screens/ItemList.tsx`, `docs/backlog/reports/screens/WR-160.png`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; a status chip shows the status colour dot before its word, the «Все» chip has no dot; screenshot WR-160.png

Tech debt `docs/backlog/tech-debt/2026-11-27-WR-023-1.md`. The approved mockup (`docs/design/mockups/mockups.html`,
wardrobe screen, «Где вещи сейчас») shows each status chip with a small dot in the status colour before the word —
the status is word **and** colour (DESIGN.md rule). Decision (without Aika, 27 November): this is the mockup's look,
not a new one — add an optional `status` prop to `Chip` that draws `StatusDot` (reuse `client/src/ui/StatusDot.tsx`
and the status → colour table of `client/src/ui/status.ts`; never a second table) before the label. Pure logic
(which chips get which status) in `client/src/ui/chipStatus.ts`, tested in `chip-status.test.mjs`; pass the
status from the list screen's chip row (`client/App.tsx`, or `client/src/screens/ItemList.tsx` after WR-126).
Screenshot: `cd client && npm run screenshot -- WR-160`, compare with the mockup, name it in the PR.

### WR-161 — The item list screen built from the «уютный блокнот» components (вид проверяет Aika)
- status: todo
- depends: WR-126, WR-159, WR-160, WR-033
- size: S
- paths: `client/src/screens/ItemList.tsx`, `client/src/screens/itemListView.ts`, `client/test/item-list-view.test.mjs`, `docs/backlog/reports/screens/WR-161.png`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; the screen uses only DESIGN.md components and tokens (no hex colour or pixel size in `ItemList.tsx`); screenshot WR-161.png

Tech debt `docs/backlog/tech-debt/2026-11-27-WR-023-2.md`: the list screen still has its own hex colours, sizes and
plain `Text`. Rebuild it from the components only: `ScreenTitle` («Мой шкаф» and the count line «N вещей · без
ограничений» — plural from WR-103 if merged, else a local helper in `itemListView.ts`), the chip row (WR-160),
`PaperCard` rows with `ItemThumb` (WR-033), the name and a `StatusBadge`. No hex colour, no pixel number in
`ItemList.tsx`: everything from `client/src/ui/tokens.ts`. Pure logic (row models, count line) in
`client/src/screens/itemListView.ts`, tested; the same test reads `client/src/screens/ItemList.tsx` as text and
asserts it has no hex colour (`#[0-9a-fA-F]{3,8}`) and no bare pixel number in a style (`:\s*\d+[,}]`). Keep the behaviour (load, error text, filter) unchanged — the
existing tests of `filter.ts` and `items.ts` stay green. Screenshot WR-161, compare with the wardrobe mockup, name it
in the PR.

## Added by intake

Appended by `scripts/backlog/backlog.py intake`: every proposal, tech-debt file or `tech-debt` issue that passes the filter (small, checked by a command, allowed paths).

### AUTO-20261126-1 — The client reaches the server from an Android emulator by default
- status: todo
- size: S
- paths: `client/src/apiUrl.ts`, `client/src/config.ts`, `client/test/api-url.test.mjs`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/api-url.test.mjs && npx tsc --noEmit`
- expect: green; with no `EXPO_PUBLIC_API_URL`, Android gets `http://10.0.2.2:8080`, every other platform `http://localhost:8080`; a set `EXPO_PUBLIC_API_URL` always wins
- source: issue#41#1
- added: 2026-11-26

Why: `client/src/config.ts:2` — the default `http://localhost:8080` points an Android emulator at itself, so the app cannot load items there; found by the independent review of the skeleton, 2026-11-25

Add `client/src/apiUrl.ts` with a pure function `defaultApiUrl(os: string, envUrl: string | undefined): string`:
`envUrl` when it is a non-empty string; otherwise `http://10.0.2.2:8080` for `os === 'android'` (the emulator's
address of the host machine) and `http://localhost:8080` for anything else. No React Native import in this file, so
`node --test` can load it. `client/src/config.ts` keeps exporting `API_URL`, now
`defaultApiUrl(Platform.OS, process.env.EXPO_PUBLIC_API_URL)` (`Platform` from `react-native`). Test the three cases
and the empty-string case in `client/test/api-url.test.mjs`. The screenshot script (web) is not affected.

### AUTO-20261126-2 — Show ItemThumb, ClothingDrawing and PaperDoll on the component sheet
- status: todo
- size: S
- paths: `client/src/screens/Sheet.tsx`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; `#/sheet` shows the three components under their names
- source: docs/backlog/tech-debt/2026-11-27-WR-033-1.md#1
- added: 2026-11-26

Why: `client/src/screens/Sheet.tsx:17` — "a component task appends one entry to SHEET", but WR-033's paths did not include `Sheet.tsx`, so its three new components appear on no screen yet; found by WR-033, executor, 2026-11-27

Append three entries to `SHEET`: `ItemThumb` (a few invented items of different types and statuses, one square),
`ClothingDrawing` (every kind of `GARMENT_KINDS` in a different item colour, size 56) and `PaperDoll` (bare and
dressed in WHITE / NAVY, height 260). The WR-033 PR's screenshot was taken with exactly these entries added locally.

### AUTO-20261126-3 — Read the server's error message in one place on the client
- status: todo
- size: S
- paths: `client/src/api.ts`, `client/src/avatar/api.ts`, `client/test/avatar.test.mjs`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; `client/src/avatar/api.ts` no longer reads `Error.message` itself but uses the one helper exported from `client/src/api.ts`; the refusal test in `client/test/avatar.test.mjs` still passes
- source: issue#51#1
- added: 2026-11-26

Why: `client/src/avatar/api.ts:67-76` copies the private message-reading of `client/src/api.ts:7-11` (WR-027 could not touch `client/src/api.ts`); two copies drift apart when the `Error` contract changes. Found by WR-027, reviewer, 2026-11-27

Export the existing helper in `client/src/api.ts` that turns a refused response into its `Error.message` (or `HTTP <status>`), and use it in `dress` in `client/src/avatar/api.ts` instead of the inline copy. No behaviour change.

### AUTO-20261126-4 — Ignore a late answer for an earlier route on the item and avatar screens
- status: todo
- size: S
- paths: `client/src/screens/ItemScreen.tsx`, `client/src/screens/Avatar.tsx`, `client/test/screens.test.mjs`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; a new test where the answer for the first `route.param` resolves after the second one's leaves the second one shown; it failed before the fix
- source: issue#54#1
- added: 2026-11-26
- priority: bug

Why: `client/src/screens/ItemScreen.tsx:21` and `client/src/screens/Avatar.tsx:28` — the `useEffect` that loads on `route.param` has no cleanup, so when the param changes while a request is in flight (e.g. `#/me/a` then `#/me/b`), whichever answer arrives last is shown, possibly the one for the old param. Found by WR-027, reviewer, 2026-11-27.

In each of the two `useEffect`s keep a `let live = true`, return `() => { live = false }` as the cleanup, and only call `setState`/`setItem`/`setError` while `live`. If the screens have no test harness for effects, move the load into a small pure helper that takes an "is still current" check and test that helper with two fake promises resolving out of order.

### AUTO-20261126-5 — Drop a late status-change answer for an earlier item on the item screen
- status: todo
- size: S
- paths: `client/src/screens/ItemScreen.tsx`, `client/test/screens.test.mjs`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; a new test where `changeStatus` for item `a` resolves after `route.param` changed to `b` leaves item `b` shown (and `moving` false for `b`); it failed before the fix
- source: issue#57#1
- added: 2026-11-26
- priority: bug

Why: `client/src/screens/ItemScreen.tsx:38-45` — `move` calls `changeStatus(...).then(setItem).catch(setMoveError).finally(() => setMoving(false))` with no check that the route is still the same item, so if the hash changes from `#/item/a` to `#/item/b` (the screen stays mounted) while the move is in flight, item `a` replaces item `b` on screen. Same class of bug AUTO-20261126-4 fixed for the load effect; found by AUTO-20261126-4, reviewer, 2026-11-27.

Keep the current `route.param` in a ref (updated by the load effect) and in `move` capture the param at call time; only call `setItem`/`setMoveError`/`setMoving` when the ref still equals the captured param. Test it with the existing fake-hooks harness in `client/test/screens.test.mjs`: start a move on `a`, change to `b`, resolve the move, assert `b` is shown.

### AUTO-20261127-1 — Test that a late status-change answer for an earlier item is dropped on the item screen
- status: todo
- size: S
- paths: `client/test/screens-move.test.mjs`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; the new test starts a move on item `a`, changes `route.param` to `b`, resolves the move, and `b` stays shown with `moving` false; with the AUTO-20261126-5 change of `ItemScreen.tsx` reverted locally the test fails
- source: docs/backlog/proposals/2026-11-27-summary.md#1
- added: 2026-11-27
- priority: bug
- depends: AUTO-20261126-5

Why: issue #58 — AUTO-20261126-5 cannot add its test to `client/test/screens.test.mjs` (append-only since #55 merged); the fix then lands without a test unless a new test file follows

Decision (without Aika): the test of AUTO-20261126-5 lives in a new file `client/test/screens-move.test.mjs`, and
AUTO-20261126-5 itself changes only `client/src/screens/ItemScreen.tsx`; not taken: an append-only exception for
existing test files (changes `scripts/backlog/`, Aika's), the fix with no test; undo: delete
`client/test/screens-move.test.mjs`. Add this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`.

Read first: `client/src/screens/ItemScreen.tsx` (the `move` function and the ref holding the current `route.param`,
added by AUTO-20261126-5) and `client/test/screens.test.mjs` (the fake-hooks harness: `deepStub`, `fakeReact`,
`loadScreen`). Do not edit `screens.test.mjs`. Copy the harness you need into the new file (it exports nothing) and
add `useRef` to the fake React if the screen uses it (`useRef(init)` returns a stable `{ current: init }` per slot).
Drive it: render for `a`, start `move` with a pending `changeStatus` promise, re-render for `b` (run the load
effect's cleanup and the new effect, load resolves with item `b`), then resolve the pending move with an item `a`.
Assert the shown item is `b`, no move error is set and `moving` is false. Check locally that the test fails with
the `ItemScreen.tsx` fix reverted, and say so in the PR.

### AUTO-20261127-2 — Refuse the same accessory listed twice in an outfit
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/outfit/OutfitCheck.java`, `domain/src/main/java/wardrobe/domain/outfit/OutfitProblem.java`, `domain/src/test/java/wardrobe/domain/outfit/OutfitCheckTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.outfit.OutfitCheckTest'`
- expect: green; a new test (an outfit with one ACCESSORY item listed twice gives a problem) failed before the fix
- source: issue#67#1
- added: 2026-11-27
- priority: bug

Why: `domain/src/main/java/wardrobe/domain/outfit/OutfitCheck.java:41` skips ACCESSORY in the two-of-a-kind loop, and `Outfit` accepts the same item id twice. So an outfit with one bag listed twice passes the check, and `AccessoryRule` (WR-039) counts that bag twice: 2 distinct accessories listed 4 times give TOO_MANY_ACCESSORIES. Found by the WR-039 reviewer (dim=deep), 2026-11-28.

In `OutfitCheck.check`, report a problem when the same `ItemId` shows up more than once, for any type, accessories included. Either add a new `OutfitProblem` kind (and write it in DECISIONS.md) or reuse `TwoOfAKind`, whichever is easier to undo. Test: one accessory listed twice gives one problem; two different accessories give none.

### AUTO-20261128-1 — Test that the same accessory listed twice in an outfit is refused
- status: todo
- size: S
- paths: `domain/src/test/java/wardrobe/domain/outfit/OutfitCheckDuplicateTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.outfit.OutfitCheckDuplicateTest'`
- expect: green; one ACCESSORY item listed twice gives exactly one `TwoOfAKind` problem whose reason says the item is listed twice; two different accessories give no problem; with the AUTO-20261127-2 change of `OutfitCheck.java` reverted locally the first test fails
- source: docs/backlog/proposals/2026-11-28-summary.md#1
- added: 2026-11-28
- priority: bug
- depends: AUTO-20261127-2

Why: issue #68 — AUTO-20261127-2 cannot add its test to `OutfitCheckTest.java` (append-only under `**/src/test/**`), so the fix would land without a test unless a new test file follows

Decision (without Aika): a repeated item id in an outfit (accessories included) is reported as the existing
`OutfitProblem.TwoOfAKind` with `a == b` and the reason "X is listed twice"; AUTO-20261127-2 changes only
`OutfitCheck.java` and `OutfitProblem.java`, and its test lives in the new file `OutfitCheckDuplicateTest.java`;
not taken: a new `OutfitProblem.Duplicate` kind (controller and contract change), refusing duplicates when an
`Outfit` is built; undo: delete `OutfitCheckDuplicateTest.java` and revert the AUTO-20261127-2 change. Add this as
one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`.

Read first: `domain/src/main/java/wardrobe/domain/outfit/OutfitCheck.java` (the two-of-a-kind loop, after the
AUTO-20261127-2 change), `OutfitProblem.java` (`TwoOfAKind` and its reason), and
`domain/src/test/java/wardrobe/domain/outfit/OutfitCheckTest.java` for how items and the `ALL_GO` rule are built.
Do not edit `OutfitCheckTest.java`; copy the small item helper you need into the new class. Tests: (a) one invented
accessory listed twice → exactly one problem, a `TwoOfAKind` with type ACCESSORY and `a`, `b` the same item, and
the reason contains "listed twice"; (b) two different accessories → no problem; (c) the same top listed twice still
gives one `TwoOfAKind` (as `AvatarApiTest.theSameItemTwiceIsTwoOfAKind` pins over REST). Check locally that (a)
fails with the `OutfitCheck.java` change reverted, and say so in the PR.

### AUTO-20261129-1 — Record that AUTO-20261127-2 ships its fix without a test of its own
- status: todo
- size: S
- paths: `DECISIONS.md`
- verify: `grep -c 'AUTO-20261127-2' DECISIONS.md`
- expect: at least 1; the new bullet under `## Backlog run (December 2026)` names AUTO-20261127-2, AUTO-20261128-1 and `OutfitCheckDuplicateTest.java`
- source: docs/backlog/proposals/2026-11-29-summary.md#1
- added: 2026-11-29

Why: issue #77 — AUTO-20261127-2 was parked a second time for the same reason as issue #68, because its `expect` asks for a test it cannot add

Decision (without Aika): AUTO-20261127-2 changes only `OutfitCheck.java` and `OutfitProblem.java` and does not
touch `OutfitCheckTest.java`; a repeated item id in an outfit, accessories included, is the existing
`OutfitProblem.TwoOfAKind` with `a == b` and the reason "X is listed twice"; the test the task's `expect` asks for is
AUTO-20261128-1 (new file `OutfitCheckDuplicateTest.java`); not taken: widening the task's `paths`, letting tasks
append to existing test files (`scripts/backlog/`, protected), dropping the task; undo: revert the AUTO-20261127-2
change and delete `OutfitCheckDuplicateTest.java`.

Add exactly this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)` (skip it if a bullet with
the same content is already there, e.g. added by the AUTO-20261127-2 executor). Change nothing else.

### AUTO-20261129-2 — Record that a task parked only by Maven Central continues its WIP branch
- status: todo
- size: S
- paths: `DECISIONS.md`
- verify: `grep -c 'Maven Central' DECISIONS.md`
- expect: at least 1; the new bullet under `## Backlog run (December 2026)` names issues #82, #83, #85, #87, #89 and says the WIP branch is continued, not redone
- source: docs/backlog/proposals/2026-11-29-summary.md#2
- added: 2026-11-29

Why: issues #82, #83, #85, #87, #89 — five tasks parked on 29 Nov because Gradle could not resolve dependencies, not because of their code

Decision (without Aika): a task parked only because Gradle could not reach Maven Central (WR-043, WR-059, WR-068,
WR-070, WR-072; issues #82, #83, #85, #87, #89) is continued from its existing WIP branch by the next executor, who
runs `verify` and `make test`, fixes what is red and opens the PR; if Gradle still cannot resolve, it parks again
with the error text; not taken: opening the PR unverified for GitHub CI to test, a warm Gradle cache or a mirror in
the cloud setup (Aika's), dropping the branches; undo: delete the branch and let the task start fresh.

Add exactly this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`. Change nothing else.

### AUTO-20261129-3 — Make `missing` take the anchor into account in `Suggest`
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/suggest/Suggest.java`, `domain/src/test/java/wardrobe/domain/suggest/SuggestTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.suggest.SuggestTest'`
- expect: green; a new test with anchor = a BOTTOM, a DRESS and SHOES but no TOP in the catalogue gets `missing = [TOP]` and no `PAIRS/NO_OUTFIT` rejection (the test fails before the fix)
- source: issue#100#1
- added: 2026-11-29

Why: `domain/src/main/java/wardrobe/domain/suggest/Suggest.java` (`missing(pool, outerwearRequired)`) — `missing` ignores the anchor, so a DRESS in the pool counts as "a body". When the anchor is a BOTTOM (or a TOP) and the pool has no TOP (no BOTTOM) but has a dress, the generator can build nothing and the answer says `PAIRS/NO_OUTFIT` ("nothing goes together") instead of "you have no top". Same for anchor = TOP with no BOTTOM. The user is shown a wrong reason for an empty answer. This follows the WR-050 task text as written, so it is not a defect of PR #95. Found by WR-050, reviewer (dim=deep), 2026-11-30.

With an anchor of type BOTTOM, a dress cannot complete the body: `missing` should report TOP when the pool has no TOP; with an anchor of type TOP, BOTTOM when there is no BOTTOM; with an anchor of type DRESS, nothing for the body. Without an anchor keep the current rule. Write the choice in `DECISIONS.md`.

### AUTO-20261129-4 — Answer a wrong Content-Type with the contract's Error, not Spring's default body
- status: todo
- size: S
- paths: `app/src/main/java/wardrobe/app/web/ApiErrors.java`, `app/src/test/java/wardrobe/app/MediaTypeErrorsTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.MediaTypeErrorsTest'`
- expect: green; a POST to `/outfits/fit` (and `/outfits/check`) with `Content-Type: text/plain` answers 415 with a body `{code, message}` valid against the contract's `Error`; the new test failed before the fix
- source: issue#106#1
- added: 2026-11-29
- priority: bug

Why: `app/src/main/java/wardrobe/app/web/ApiErrors.java` — no handler for `HttpMediaTypeNotSupportedException`, so `curl -X POST -H 'Content-Type: text/plain' --data '{"items":["white-shirt"]}' localhost:8080/outfits/fit` answers 415 `{"timestamp":…,"status":415,"error":"Unsupported Media Type","path":…}`, a shape outside the contract's `Error`; found by WR-055, reviewer, 2026-11-30

Add an `@ExceptionHandler(HttpMediaTypeNotSupportedException.class)` with `@ResponseStatus(UNSUPPORTED_MEDIA_TYPE)` to
`ApiErrors` returning `ErrorView(BAD_REQUEST-like code agreed in the contract, "the body must be application/json")`;
add the 415 response to the contract first if it is missing, and write the choice of code in `DECISIONS.md`.

### AUTO-20261130-1 — Record how an executor gets past the cloud Gradle 404 while setup-env.sh skips the mirror
- status: todo
- size: S
- paths: `DECISIONS.md`
- verify: `grep -c 'cloud-maven-mirror.gradle' DECISIONS.md`
- expect: at least 1; the new bullet under `## Backlog run (December 2026)` names `scripts/cloud/setup-env.sh`, its fast-path exit and `~/.gradle/init.d/cloud-maven-mirror.gradle`
- source: docs/backlog/proposals/2026-11-30-summary.md#1
- added: 2026-11-30

Why: tech-debt notes `docs/backlog/tech-debt/2026-11-30-WR-054-1.md`, `2026-11-30-WR-059-1.md`, `2026-11-30-WR-068-1.md` — three executors on 30 Nov hit "Could not find org.springframework…" because the fast path of `scripts/cloud/setup-env.sh` (the `exit 0` near line 50) leaves before the mirror init script (lines 124–145) is written; the file is protected, so no task may fix it

Decision (without Aika): `scripts/cloud/setup-env.sh` stays as it is until Aika (protected); an executor whose
Gradle fails with "Could not find org.springframework…" in the cloud writes
`~/.gradle/init.d/cloud-maven-mirror.gradle` itself by running the init-script block of `scripts/cloud/setup-env.sh`
(the `mkdir -p "$HOME/.gradle/init.d"` and the `cat > … <<'GRADLE'` that follows) in its own shell, then retries;
it never commits that file; not taken: an agent change of `scripts/cloud/setup-env.sh` (protected, Aika's), parking
the task; undo: delete this bullet once Aika fixes the fast path.

Add exactly this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`. Read the script first and
quote its real line numbers. Change nothing else.

### AUTO-20261130-2 — Refuse request bodies the contract forbids: unknown fields and non-string item ids
- status: todo
- size: S
- paths: `app/src/main/resources/application.properties`, `app/src/main/java/wardrobe/app/web/StrictJson.java`, `app/src/test/java/wardrobe/app/StrictBodyApiTest.java`
- verify: `./gradlew :app:test`
- expect: green; the new `StrictBodyApiTest` shows `POST /outfits/check` and `POST /outfits/fit` with `{"items":["white-shirt"],"extra":1}` → 400 `Error`, and `{"items":[5]}` → 400 `Error` (not 404); every existing app test stays green; the new test failed before the fix
- source: docs/backlog/proposals/2026-11-30-summary.md#2
- added: 2026-11-30

Why: issue #109 — `api/openapi.yaml` request schemas say `additionalProperties: false` and `items: string[]`, but `application.properties` sets no Jackson strictness, so an unknown field (a typo such as `"wheather"`) is dropped silently and a number id is coerced to a string and answered 404; found by the WR-055 reviewer, 2026-11-30

Decision (without Aika): the server refuses unknown request fields and scalar-to-string coercion with 400 `Error`,
as the contract already says; not taken: loosening the contract (a contract change), Jackson annotations on each
request class (the same rule in many places); undo: remove the strictness lines from `application.properties`
(or delete `StrictJson.java`). Add this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`.

Read first: `app/src/main/resources/application.properties`, the request schemas of `/outfits/check` and
`/outfits/fit` in `api/openapi.yaml`, and the existing `HttpMessageNotReadableException` handling in
`app/src/main/java/wardrobe/app/web/` (an unreadable body must come out through it as 400 `Error`). Turn on
failing on unknown properties and turn off coercion of scalars to `String` for request bodies — with Spring Boot
properties if they exist for the Jackson version in use, otherwise with a small customizer bean in the new
`StrictJson.java` (one place). Check that every other POST/PATCH endpoint still accepts what the contract allows
(the existing app tests show it) and that the client (`client/src/api.ts`, `client/src/avatar/api.ts`) sends no
field the contract lacks; if it does, stop and park with the field named. New test in the new file
`StrictBodyApiTest.java` only; do not edit existing tests.

### AUTO-20261201-1 — Refuse query booleans other than `true` and `false`, as the contract says
- status: todo
- size: S
- paths: `app/src/main/java/wardrobe/app/web/StrictQuery.java`, `app/src/test/java/wardrobe/app/StrictQueryApiTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.StrictQueryApiTest'`
- expect: green; `GET /weather/needs?celsius=5&rain=yes`, `…&rain=1`, `…&snow=on` and `GET /outfits/today?occasion=OFFICE&celsius=5&rain=TRUE` each answer 400 with the contract's `Error` body; `rain=true` and `rain=false` still answer 200; the new test failed before the fix; every existing app test stays green
- source: docs/backlog/proposals/2026-12-01-analyst.md#1
- added: 2026-12-01
- priority: bug

Why: `api/openapi.yaml:238` ("rain or snow is not a boolean" → 400), `:264` and `:292` say the same for suggestions; but `WeatherController.java:35-36`, `TodayController.java:44-45` and `SuggestionsController.java:41-42,53-54` bind `rain`/`snow` with Spring's default String→Boolean converter, which accepts `yes`/`on`/`1` (and `no`/`off`/`0`) — so a request the contract calls bad is answered 200 with a guessed value. WR-055 refused the same kind of coercion for JSON bodies (`DECISIONS.md`, WR-055 fix round 1); query parameters were left tolerant

Decision (without Aika): only the exact lowercase `true` and `false` are booleans in a query; anything else is 400
`Error`; not taken: Spring's tolerant converter (contradicts the contract), loosening the contract, case-insensitive
words; undo: delete `StrictQuery.java`. Add this as one bullet to `DECISIONS.md` under
`## Backlog run (December 2026)`.

Read first: `app/src/main/java/wardrobe/app/web/WeatherErrors.java`, `TodayErrors.java`, `SuggestionErrors.java`
and `ApiErrors.java` — each already turns a `MethodArgumentTypeMismatchException` (including one for a `boolean` /
`Boolean` parameter) into 400 `Error`. Add one place for the rule: new `StrictQuery` (`@Configuration` implementing
`WebMvcConfigurer`) whose `addFormatters` registers a `Converter<String, Boolean>` that returns `TRUE` for exactly
`"true"`, `FALSE` for exactly `"false"`, and throws `IllegalArgumentException` for anything else, so Spring reports a
type mismatch that the existing advices answer. Do not touch the controllers or the advices; do not add a new
`Error.code`. Check that the client (`grep -rn "rain\|snow" client/src`) sends `true`/`false`; if it sends anything
else, stop and park with the file named. New test file only (`@SpringBootTest` with real HTTP like
`WeatherApiTest`; validate the `Error` body against the contract the way the existing API tests do); do not edit
existing tests.

### AUTO-20261201-2 — ArchUnit: the app reads "today" only through the `Clock` bean
- status: todo
- size: S
- paths: `app/src/test/java/wardrobe/app/ClockRulesTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.ClockRulesTest'`
- expect: green on the current code; a second test method imports a small fixture class (nested in the test) that calls `LocalDate.now()` and shows the rule reports it, so the rule is not vacuous
- source: docs/backlog/proposals/2026-12-01-analyst.md#2
- added: 2026-12-01

Why: `app/src/main/java/wardrobe/app/ClockConfig.java:10-20` and `DECISIONS.md` (WR-077) make "today" the local date in Asia/Almaty from the one `Clock` bean; `TodayController.java:47` does it right (`LocalDate.now(clock)`), but nothing stops a later controller from writing `LocalDate.now()` — the container's zone is UTC, so a wear logged in Almaty after 19:00 would land on the wrong day. Six queued REST tasks compute a default "today" (WR-082, WR-083, WR-084, WR-086, WR-087, WR-088); `ArchitectureTest.java:19` guards only the domain

New `ClockRulesTest` in the style of `ArchitectureTest` (`@AnalyzeClasses(packages = "wardrobe", importOptions =
ImportOption.DoNotIncludeTests.class)`; do not edit `ArchitectureTest`). Rule: no class in `wardrobe.app..` calls
the no-argument or `ZoneId` overloads of `now` on `java.time.LocalDate`, `LocalDateTime`, `ZonedDateTime`,
`OffsetDateTime`, `LocalTime`, nor `Instant.now()`, `System.currentTimeMillis()`, `Clock.systemDefaultZone()` or
`Clock.systemUTC()`; and no class other than `wardrobe.app.ClockConfig` calls `Clock.system(ZoneId)`. The
`now(Clock)` overloads stay allowed. Second method: `new ClassFileImporter().importClasses(Fixture.class)` with a
nested `static class Fixture { LocalDate d() { return LocalDate.now(); } }` and assert that checking the rule against
it fails (e.g. `assertThrows(AssertionError.class, () -> RULE.check(classes))`). If the rule fails on merged main
code, do not weaken it: park with the class named.

### AUTO-20261201-3 — ArchUnit: only `StatusConfig` builds a `ChangeStatus` in the app
- status: todo
- size: S
- paths: `app/src/test/java/wardrobe/app/ChangeStatusRulesTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.ChangeStatusRulesTest'`
- expect: green on the current code; a second test method shows the rule reports a fixture class (nested in the test) that calls `new ChangeStatus(catalog)`, so it is not vacuous
- source: docs/backlog/proposals/2026-12-01-analyst.md#3
- added: 2026-12-01

Why: `app/src/main/java/wardrobe/app/StatusConfig.java:9-12` says every status change in the app goes through its one bean, so history (WR-087: `QUEUE.md`, "every status change (PUT, trips) now goes through this one bean") is recorded in one place; WR-090 says "never `new ChangeStatus(…)`". `StatusWiringTest` only counts beans: a controller that builds its own `ChangeStatus` with `new` (as `StatusController` did before WR-077) passes it while silently skipping the status history

New `ChangeStatusRulesTest` (`@AnalyzeClasses(packages = "wardrobe", importOptions = DoNotIncludeTests)`): no class
in `wardrobe.app..` other than `wardrobe.app.StatusConfig` calls any constructor of `wardrobe.domain.ChangeStatus`
(use `callConstructorWhere(target(owner(type(ChangeStatus.class))))` or the equivalent predicate, so every
constructor overload is covered, the WR-075 recording one included). Second method: import a nested fixture class
that calls `new ChangeStatus(…)` with `ClassFileImporter` and assert the rule fails on it. Do not edit existing
tests or main code; if the rule fails on merged main code, park with the class named.

### AUTO-20261201-4 — Every route a controller serves is in the contract
- status: todo
- size: S
- paths: `app/src/test/java/wardrobe/app/ContractRoutesTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.ContractRoutesTest'`
- expect: green on the current code (12 routes: `GET /items`, `GET /items/orphans`, `PUT /items/{id}/status`, `GET /items/{id}/matches`, `GET /items/{id}/outfits`, `POST /avatar/dress`, `POST /outfits/check`, `POST /outfits/fit`, `GET /outfits/suggestions`, `GET /outfits/today`, `GET /occasions`, `GET /weather/needs`); the failure message names each method + path served but missing from `api/openapi.yaml`
- source: docs/backlog/proposals/2026-12-01-analyst.md#4
- added: 2026-12-01

Why: CLAUDE.md "Workflow: Intent → ADR → contract (`api/openapi.yaml`) → code"; today the contract and the controllers agree route for route, but no test says so, and about fifteen queued REST tasks (WR-082…WR-092, WR-109, WR-113, WR-115, WR-118…WR-122) each add a path to both by hand — a path typo in either is a route the client (built from the contract) cannot reach, while the task's own test calls the controller's spelling and passes

New `@SpringBootTest` `ContractRoutesTest`: read `api/openapi.yaml` (the way `SuggestionContractTest` finds it;
parse with the YAML library already on the test classpath — add no dependency) into a set of `METHOD path`; get the
`RequestMappingHandlerMapping` bean and collect `METHOD pattern` for every handler method whose bean class is in
`wardrobe.app.web` (skip Spring's own `/error`). Assert that every served route is in the contract (path variables
compared by position, so `{id}` matches `{id}`). Do **not** assert the reverse: a contract-first task (as WR-049 was)
may list a path before any controller serves it. Do not edit existing tests.

### AUTO-20261201-5 — No floating point in the domain (intent 01, invariant 6)
- status: todo
- size: S
- paths: `domain/src/test/java/wardrobe/domain/NoFloatingPointTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.NoFloatingPointTest'`
- expect: green on the current code; the test reports file and line of any `double`, `float`, `Double`, `Float` used as a type, outside comments, in `domain/src/main/java`; a second test method feeds the scanner a small source string with `double x` and shows it is found, and one with the word only in a comment and shows it is not
- source: docs/backlog/proposals/2026-12-01-analyst.md#5
- added: 2026-12-01

Why: intent 01, invariant 6 ("the avatar never uses floating-point for sizes it compares") and CLAUDE.md ("no floating point for anything compared"); WR-067's `expect` says "no floating point anywhere" (`QUEUE.md:1293`); today only a comment mentions it (`domain/src/main/java/wardrobe/domain/wear/Price.java:5`), and no test or ArchUnit rule checks it — `ArchitectureTest` allows all of `java.lang`

New plain JUnit test: walk `src/main/java` of the domain module (Gradle runs tests with the module directory as
the working directory; resolve the path from there and fail clearly if it does not exist), strip `//` line comments,
`/* … */` block comments and string literals, then match `\b(double|float|Double|Float)\b`. Keep the scanner a
static method of the test so the second method can feed it strings. Do not change main code; if it finds a real use
in merged code, park with the file and line named.

### AUTO-20261201-6 — A refused status change says what is allowed instead
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/IllegalStatusChange.java`, `domain/src/test/java/wardrobe/domain/IllegalStatusChangeMessageTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.IllegalStatusChangeMessageTest' && ./gradlew :app:test --tests 'wardrobe.app.StatusApiTest'`
- expect: green; `new IllegalStatusChange(id("white-shirt"), IN_WASH, ON_TRIP).getMessage()` is `item white-shirt cannot go from IN_WASH to ON_TRIP; from IN_WASH it can go to CLEAN or IN_REPAIR`; `(…, IN_WASH, IN_WASH)` is `item white-shirt is already IN_WASH`; every from/to pair the table refuses gives a message naming `from.next()` in enum order
- source: docs/backlog/proposals/2026-12-01-user.md#1
- added: 2026-12-01

Why: `PUT /items/white-shirt/status {"status":"IN_WASH"}` twice answered `409 "item white-shirt cannot go from IN_WASH to IN_WASH"` — a person who pressed twice reads that the shirt may not go where it already is. `PUT /items/beige-coat/status {"status":"ON_TRIP"}` answered `"item beige-coat cannot go from IN_REPAIR to ON_TRIP"` with no word on what *is* possible. The text is built in `IllegalStatusChange.java:6`

Build the message in the constructor from `ItemStatus.next()` (the one table; do not copy it): same status →
`item <id> is already <STATUS>`; otherwise the current sentence, then `; from <FROM> it can go to <A>, <B> or <C>`
(one name: just it; names in the enum's order CLEAN, IN_WASH, IN_REPAIR, ON_TRIP). Keep the class, its constructor
signature and the 409 `ILLEGAL_STATUS_CHANGE` code as they are. New test file only; run `make test` to see no
existing test pinned the old text (none did on 1 December: `grep -rn "cannot go from" */src/test`).

### AUTO-20261201-7 — The client words server refusals in Russian
- status: todo
- size: S
- paths: `client/src/errorText.ts`, `client/src/api.ts`, `client/src/screens/loadItems.ts`, `client/test/errorText.test.mjs`
- verify: `cd client && node --test test/errorText.test.mjs test/api.test.mjs test/screens-move.test.mjs && npx tsc --noEmit`
- expect: green; `messageOf` of an `ApiError` with code `ILLEGAL_STATUS_CHANGE` is a Russian sentence (no `IN_WASH`, no item id), of `UNKNOWN_ITEM` another, of a `TypeError` (no network) «Нет связи с сервером», of an `ApiError` with a code the table lacks the server's message as is, of a plain `Error('HTTP 502')` the same text as before; `api.test.mjs` unchanged and green
- source: docs/backlog/proposals/2026-12-01-user.md#2
- added: 2026-12-01

Why: `client/src/screens/ItemDetails.tsx:14` — "a refused change shows the server's message as is" — so on a Russian screen the person reads `item white-shirt cannot go from IN_WASH to ON_TRIP` (id and enum names included); a lost connection shows «Не удалось загрузить вещи: Failed to fetch» (`ItemScreen.tsx:75` + `loadItems.ts:16`)

Decision (without Aika): a Russian code table in the client; unknown codes show the server's message; not taken:
Russian on the server, raw messages; undo: `messageOf` returns `e.message` again. Add this as one bullet to
`DECISIONS.md` under `## Backlog run (December 2026)`.

In `api.ts`, export `class ApiError extends Error` with `code: string | null` and `status: number`; `changeStatus`
throws it with the **same** `message` as today (server's `Error.message`, or `HTTP <n>`), so `api.test.mjs` stays
green. New pure `errorText.ts` (no React): `ERROR_TEXT: Record<code, string>` for the contract's `Error.code` values
(`UNKNOWN_ITEM`: «Этой вещи больше нет в гардеробе — обновите список»; `ILLEGAL_STATUS_CHANGE`: «Так переложить
нельзя: место вещи успело измениться — откройте её заново»; `BAD_REQUEST`: «Приложение отправило непонятный запрос —
это ошибка приложения, не ваша»; `ITEM_NOT_CLEAN`: «Вещь не чистая — сначала верните её в шкаф»;
`IMPOSSIBLE_OUTFIT`: «Такой комплект не надеть: вещи одного вида или платье с верхом/низом») and `errorText(e)`:
table word for a known `ApiError` code; «Нет связи с сервером» for a `TypeError`; otherwise `e.message` (or
`String(e)`). `loadItems.ts`: `messageOf` delegates to `errorText`. Do not touch `ItemScreen.tsx` or `ItemDetails.tsx`
(drafts whose look Aika checks; the screen test stubs `messageOf`). The client never decides a rule: these texts
only word the server's code. New test file only.

### AUTO-20261201-8 — Record that a test the merge gate forbids never parks a task
- status: todo
- size: S
- paths: `DECISIONS.md`
- verify: `grep -c 'never parks' DECISIONS.md`
- expect: at least 1; the new bullet under `## Backlog run (December 2026)` names `check-paths`, the tech-debt note and issues #68, #77, #91, #114
- source: docs/backlog/proposals/2026-12-01-summary.md#1
- added: 2026-12-01

Why: issue #114 — AUTO-20261127-2 was parked a fourth time (after #68, #77, #91) because its `expect` asks for a new test while its only test path is an existing, append-only file; each parking cost a full executor run, and the task is `priority: bug`, so it is picked first every time

Decision (without Aika): when a task's `expect` asks for a test that its `paths` cannot hold (the only test path is
an existing file, which `check-paths` refuses to change, and a new test file is outside `paths`), the executor does
the fix inside `paths`, runs `verify` and `make test`, opens the PR, says in the PR body which part of `expect` is
not met and why, and writes a tech-debt note proposing the missing test as a new file; it never parks for this.
Not taken: parking (four runs lost on #68, #77, #91, #114); a rule change in `scripts/backlog/` (protected, Aika's);
dropping the task. Undo: delete this bullet.

Add exactly this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`, naming issues #68, #77,
#91 and #114 as the reason. Change nothing else.

### AUTO-20261201-9 — Record that the 415 answer is not yet in the contract
- status: todo
- size: S
- paths: `DECISIONS.md`
- verify: `grep -c 'UnsupportedMediaType' DECISIONS.md`
- expect: at least 1; the new bullet under `## Backlog run (December 2026)` names AUTO-20261129-4, the 415 answer, `api/openapi.yaml` and the tech-debt note `2026-11-30-AUTO-20261129-4-1.md`
- source: docs/backlog/proposals/2026-12-01-summary.md#2
- added: 2026-12-01

Why: tech-debt note `docs/backlog/tech-debt/2026-11-30-AUTO-20261129-4-1.md` — since AUTO-20261129-4 the server answers a non-JSON body with 415 `Error`, but no operation in `api/openapi.yaml` lists 415; intake cannot take a change of `api/**`, so the note was not taken (intake log, 2026-11-30)

Decision (without Aika): `api/openapi.yaml` stays as it is; the 415 `Error` answer to a body that is not
`application/json` is known and not yet listed in the contract; adding a shared `components/responses/UnsupportedMediaType`
and a `'415'` on every operation with a JSON body is a contract task for Aika's queue, as the note describes. Not
taken: a contract change through intake (intake refuses `api/**`); removing the 415 answer from the server (it
replaced Spring's default body on purpose, AUTO-20261129-4). Undo: delete this bullet when the contract lists 415.

Add exactly this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`. Change nothing else.

### AUTO-20261201-10 — Make readable ids ignore combining accent marks, so decomposed «й», «ё» give the same id
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/Slugs.java`, `domain/src/test/java/wardrobe/domain/SlugsTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.SlugsTest'`
- expect: green; «йогурт» typed as и + U+0306 gives `yogurt` (same as precomposed й), «ёлка» as е + U+0308 gives `elka`, "İstanbul" gives `istanbul`; the new tests fail before the change
- source: issue#144#1
- added: 2026-12-01

Why: `domain/src/main/java/wardrobe/domain/Slugs.java:58` — a combining mark (U+0300–U+036F) is treated as "other character" and becomes a hyphen, so the same name pasted in decomposed form (NFD, common when text is copied from some apps) gives a different, broken id: `йогурт` → `i-ogurt` instead of `yogurt`; `İstanbul` → `i-stanbul`. Ids are still valid and stable, only less readable and not equal to the precomposed spelling. Found by WR-096, reviewer, 2026-12-02.

In `Slugs.slug`, skip combining marks U+0300–U+036F instead of turning them into a hyphen (plain Java, no `java.text.Normalizer` — ArchUnit forbids it in the domain). Special case the two Cyrillic letters that carry a mark in the table: `и` followed by U+0306 → `y` (й), `е` followed by U+0308 → `e` (ё; skipping already does this). Add tests for the decomposed spellings above next to the precomposed ones. Write the choice in `DECISIONS.md` under «Backlog run (December 2026)».

### AUTO-20261202-1 — Every copy of an item enum in the contract is the Java enum
- status: todo
- size: S
- paths: `app/src/test/java/wardrobe/app/ContractEnumCopiesTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.ContractEnumCopiesTest'`
- expect: green on the current code; the failure message names the schema/line and both lists; a second test method feeds the extractor a small inline YAML with a wrong copy (`[TOP, BOTTOM]`) and shows it is reported
- source: docs/backlog/proposals/2026-12-02-analyst.md#1
- added: 2026-12-02

Why: `ContractEnumsTest` (WR-098) checks only the enums inside schema `Item` (`api/openapi.yaml:846-860`), but the contract repeats `ItemType` inline in eight more places (`:930`, `:1036`, `:1228`, `:1368`, `:1405`, `:1416`, `:1461`, `:1472`), `Season` (`:1142`, `:1370-1372`), `Formality` (`:1111-1113`), `ItemStatus` (`:867-869`) and the colour/pattern/fabric lists of `BuyCandidate` (`:1475-1477`, the Item lists minus `UNKNOWN`); DECISIONS.md (WR-084) says these copies were made on purpose because there is no shared schema. A value added to a Java enum and to `Item` only passes WR-098's test while `/stats/most-worn`, `/wardrobe/gaps` or `/buy/check` answer a value their own schema forbids

New test only (do not edit `ContractEnumsTest`; you may copy its way of reading `openapi.yaml` from the test
classpath as text). Collect every `enum: [ … ]` list in the file (a list may span lines, as at `:1073-1074`). Then:
every list that contains `TOP` equals `ItemType.values()` in order; every list that contains `WINTER` equals
`Season.values()`; every list that contains `SMART_CASUAL` equals `Formality.values()`; every list that contains
`IN_REPAIR` equals `ItemStatus.values()`; every list that contains `NAVY` equals `Colour.values()` either whole or
without `UNKNOWN`; the same for `PRINTED` (`Pattern`) and `SYNTHETIC` (`Fabric`). Also: the `TripReturnLine.status`
list (`:1560`) equals `ItemStatus.ON_TRIP.next()` in enum order (so which return statuses the contract allows is the
domain's table). Name each matched list by its line number in the failure message. If a rule fails on merged
code, do not weaken it: park with the line named.

### AUTO-20261202-2 — The contract's verdict and answer codes are the Java enums
- status: todo
- size: S
- paths: `app/src/test/java/wardrobe/app/ContractCodesTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.ContractCodesTest'`
- expect: green on the current code; one assertion per pair below, the failure message names the schema property and both lists
- source: docs/backlog/proposals/2026-12-02-analyst.md#2
- added: 2026-12-02

Why: the client words these codes itself (CLAUDE.md: the server decides, the client shows the answer; `client/src/why.ts` maps reason codes to Russian), so a code the Java enum gains without the contract reaches the client unannounced. Pinned today only for the suggestion checks (`SuggestionsApiTest.java:243-256`); not pinned: `WhyLine.code` = `ReasonCode` (`api/openapi.yaml:1073-1074`, 16 values incl. `UNCODED`), `WhyLine.rule` = `WhyLine.Rule` (`:1069`; `OutfitCheckApiTest.java:84` only counts lines), `BuyCheck.answer` = `BuyVerdict.Answer` (`:1489`) and `BuyReason.code` = `BuyVerdict.BuyReason.Code` (`:1524`, both new in WR-092), `ScoreLine.criterion` = `RankCriterion` (`:1174`), `FitNote.kind`/`part` = `FitNote.Kind`/`Part` (`:1028-1029`), `WeatherNeeds.band` = `WeatherBand` (`:1137`), `WeatherNeeds.outerwear` = `Outerwear` (`:1143`)

New plain JUnit test (no Spring context needed): read `openapi.yaml` from the test classpath as text, as
`ContractEnumsTest` does; for each schema/property pair above take the first `enum: [ … ]` inside that property's
block (bounded to the block, as WR-098 did, and allowing a list that spans lines) and compare with the Java enum's
`values()` names, in order. Do not edit existing tests or main code. If a pair differs on merged code, park with
the pair named.

### AUTO-20261202-3 — The contract's numeric bounds are the domain's constants
- status: todo
- size: S
- paths: `app/src/test/java/wardrobe/app/ContractBoundsTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.ContractBoundsTest'`
- expect: green on the current code; each bound is asserted against its named constant, the failure message names the contract line and the constant
- source: docs/backlog/proposals/2026-12-02-analyst.md#3
- added: 2026-12-02

Why: each limit is written twice — once as a Java constant, once as a number in `api/openapi.yaml` — and nothing compares them: `Weather.MIN_CELSIUS`/`MAX_CELSIUS` vs `:819`, `:825`, `:1128`, `:1136`; `Trip.MIN_DAYS`/`MAX_DAYS`/`MIN_TEMP`/`MAX_TEMP` vs `:1378-1380`; `Price.MAX_TENGE` vs `:1285`, `:1296`, `:1439`, `:1446`; `SuggestRequest.MAX_LIMIT` vs `:802`; the `Measurements` ranges written in prose at `:940-941` vs `Measurements.MIN_*`/`MAX_*`. A change to one side alone makes the server refuse what the contract allows (or the reverse) while every existing test stays green; the two different temperature ranges (see «Decided without Aika») show how easily they diverge

New plain JUnit test: read `openapi.yaml` as text from the test classpath; for each place above, find the
`minimum:`/`maximum:` of that property (or, for `Measurements`, parse the `name low–high` pairs in its description;
the dash is U+2013) and assert it equals the constant. Reference the constants by name (`Weather.MIN_CELSIUS`, …),
never by literal. Do not edit main code or existing tests; if a bound differs on merged code, park with the line
and the constant named.

### AUTO-20261202-4 — A pair verdict without a reason is refused (intent 01, invariant 8)
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/match/Verdict.java`, `domain/src/test/java/wardrobe/domain/match/VerdictReasonTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.match.VerdictReasonTest'`
- expect: green; `new Verdict(true, "", ReasonCode.NEUTRAL)`, `Verdict.yes("  ")` and `Verdict.no(ReasonCode.STEPS_APART, "")` each throw `IllegalArgumentException` whose message names invariant 8; a non-blank reason still builds; the new test failed before the fix; `make test` stays green
- source: docs/backlog/proposals/2026-12-02-analyst.md#4
- added: 2026-12-02
- priority: bug

Why: intent 01, invariant 8 ("there is no verdict without [a reason]"); every other verdict refuses a blank reason — `WholeVerdict.java:36-37`, `OccasionVerdict.java:23-24`, `RepeatVerdict.java:19-20`, `BuyVerdict.java:16-17,31-32` — but the pair `Verdict` (`domain/src/main/java/wardrobe/domain/match/Verdict.java:11-13`) only refuses null, so `Verdict.yes("")` is a verdict without a reason; the contract's `WhyLine.reason` and `Match.reason` require `minLength: 1` (`api/openapi.yaml:1080`, `:904-906`), so such a verdict would also be an answer the contract forbids

In the compact constructor of `Verdict`, after the null checks, throw `IllegalArgumentException("a pair verdict
needs a reason (invariant 8)")` when `reason.isBlank()` — the same wording as `WholeVerdict`. Every current caller
(`ColourRule`, `FormalityRule`, `PatternRule`, `SeasonRule`, `Combination`, `Layers.ANY_PAIR`) passes a non-blank
text; if `make test` shows one that does not, fix the caller's text, not the check. New test file only.

### AUTO-20261202-5 — One period rule for the wear log
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/wear/Period.java`, `domain/src/test/java/wardrobe/domain/wear/PeriodTest.java`, `domain/src/main/java/wardrobe/domain/wear/WearStats.java`, `app/src/main/java/wardrobe/app/web/WearController.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.wear.PeriodTest' && ./gradlew :app:test --tests 'wardrobe.app.WearApiTest' --tests 'wardrobe.app.WearStatsApiTest' --tests 'wardrobe.app.WearHighlightsApiTest'`
- expect: green; `WearController` and `WearStats` no longer compare days themselves (`grep -c compareTo app/src/main/java/wardrobe/app/web/WearController.java` prints 0); every existing wear test stays green unchanged
- source: docs/backlog/proposals/2026-12-02-analyst.md#5
- added: 2026-12-02

Why: CLAUDE.md "One rule lives in one place": what "in the period" means (both ends inclusive, an absent end is unbounded, a start after the end is refused) is written twice — in `WearStats.of` (`domain/src/main/java/wardrobe/domain/wear/WearStats.java:45-46,58`) and again in the adapter, `WearController.list` (`app/src/main/java/wardrobe/app/web/WearController.java:75-80`), which compares days and refuses a reversed period itself. A later change to one (say, an exclusive end for "last 30 days") would make `GET /wear` and `GET /stats/wear` disagree about the same period

New `record Period(Optional<Day> from, Optional<Day> to)` in `wardrobe.domain.wear` (plain Java): the constructor
refuses nulls and a `from` after `to` (`IllegalArgumentException`, message "period start X is after its end Y", the
words `WearStats` uses today); `boolean contains(Day d)` with both ends inclusive and an empty end unbounded. Use it
in `WearStats.of` (build `new Period(from, Optional.of(to))` and keep its signature and messages) and in
`WearController.list` (catch the `IllegalArgumentException` and throw the existing
`StatusController.BadRequest` with the message it sends today, "from X is after to Y", so the 400 body stays as it is). `PeriodTest`: inclusive ends, empty ends, a
one-day period, a reversed period refused. Do not change the contract or existing tests.

### AUTO-20261202-6 — Record that a trip's temperature range differs from the weather's
- status: todo
- size: S
- paths: `DECISIONS.md`
- verify: `grep -c 'Trip.MIN_TEMP' DECISIONS.md`
- expect: at least 1; the new bullet under `## Backlog run (December 2026)` names `Trip.MIN_TEMP`/`MAX_TEMP` (−50…50), `Weather.MIN_CELSIUS`/`MAX_CELSIUS` (−60…60) and `api/openapi.yaml`
- source: docs/backlog/proposals/2026-12-02-analyst.md#6
- added: 2026-12-02

Why: `domain/src/main/java/wardrobe/domain/trip/Trip.java:14-15` (−50…50) and `api/openapi.yaml:1379-1380` vs `domain/src/main/java/wardrobe/domain/weather/Weather.java:9-10` and `api/openapi.yaml:819,825` (−60…60): the same quantity, whole degrees Celsius of a day, has two ranges; no DECISIONS bullet (WR-070, WR-089) says it was chosen

Decision (without Aika): both ranges stay as they are; a trip is −50…50 °C, a day's weather −60…60 °C; aligning
them is a contract task for Aika's queue (`TripRequest` in `api/openapi.yaml` and `Trip`). Not taken: widening `Trip`
now (a contract change intake cannot take); narrowing `Weather` (could refuse what the client already sends).
Undo: delete this bullet when the ranges are aligned.

Add exactly this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`. Change nothing else.

### AUTO-20261202-7 — One "today" for every controller
- status: todo
- size: S
- paths: `app/src/main/java/wardrobe/app/Today.java`, `app/src/test/java/wardrobe/app/TodayBeanTest.java`, `app/src/main/java/wardrobe/app/web/WearController.java`, `app/src/main/java/wardrobe/app/web/CostPerWearController.java`, `app/src/main/java/wardrobe/app/web/WearHighlightsController.java`, `app/src/main/java/wardrobe/app/web/WearStatsController.java`, `app/src/main/java/wardrobe/app/web/StuckController.java`, `app/src/main/java/wardrobe/app/web/TodayController.java`, `app/src/main/java/wardrobe/app/StatusConfig.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.TodayBeanTest' && ! grep -rn 'LocalDate.now(clock)' app/src/main/java --exclude=Today.java`
- expect: the test is green; the grep prints nothing (only `Today.java` turns the clock into a `Day`); every existing app test stays green unchanged
- source: docs/backlog/proposals/2026-12-02-analyst.md#7
- added: 2026-12-02

Why: CLAUDE.md "One rule lives in one place": "today on the server" (WR-077, DECISIONS.md: the local date in Asia/Almaty from the one `Clock` bean) is turned into a `Day` by the same expression `new Day(LocalDate.now(clock).toEpochDay())` seven times (`grep -rn 'LocalDate.now(clock)' app/src/main/java`: `StatusConfig.java:22`, `WearController.java:55`, `CostPerWearController.java:43`, `WearHighlightsController.java:77`, `WearStatsController.java:42`, `TodayController.java:47`, `StuckController.java:48`), and several queued REST tasks will add more; one of them written as `LocalDate.now()` or with another conversion lands a wear on the wrong day

New `@Component` `wardrobe.app.Today` with the `Clock` bean injected and one method `Day day()` returning
`new Day(LocalDate.now(clock).toEpochDay())`. Replace each of the seven expressions with `today.day()` (inject
`Today` instead of `Clock` where the clock is used for nothing else; in `StatusConfig` pass `today::day` as the day
supplier of `ChangeStatus`). Tests that declare their own `@Primary Clock` keep working, because `Today` reads the
`Clock` bean. `TodayBeanTest` (`@SpringBootTest` with a fixed `@Primary Clock` at 2026-12-01T20:30Z): `today.day()`
is 2026-12-02 (Almaty is UTC+5). Do not edit existing tests.

### AUTO-20261201-11 — Make a 2xx body that fails to read an ApiError NETWORK in the client HTTP helper
- status: todo
- size: S
- paths: `client/src/api/http.ts`, `client/test/api-http.test.mjs`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/api-http.test.mjs && npx tsc --noEmit`
- expect: green; a new test where the fake fetch returns a 200 `Response` whose body stream errors (`new ReadableStream({ start(c) { c.error(new Error('drop')) } })`) expects `ApiError` status 0, code `NETWORK`; it failed before the fix
- source: issue#153#1
- added: 2026-12-01
- priority: bug

Why: `client/src/api/http.ts:71` — `await r.text()` on a 2xx answer is outside any try, so a connection dropped while the body is read rejects with a plain `Error`/`TypeError`, not `ApiError`; a screen that branches on `instanceof ApiError` / `code` would miss it, breaking the "every screen sees the same `ApiError`" promise of WR-102. (The error-path read in `toApiError` is already guarded.) Found by WR-102, reviewer (dim=deep), 2026-12-02

In `request`, wrap the success-path `await r.text()` in try/catch and throw `new ApiError(0, 'NETWORK', ...)` (the same code as a rejected fetch: the server's answer was not fully received). Keep `BAD_JSON` for a body that was read but is not JSON. Add the test above.

### AUTO-20261202-8 — An outfit with an item that is not in the wardrobe says where it is, not "not clean"
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/outfit/OutfitProblem.java`, `domain/src/test/java/wardrobe/domain/outfit/NotCleanMessageTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.outfit.NotCleanMessageTest' && ./gradlew :domain:test --tests 'wardrobe.domain.outfit.*' && ./gradlew :app:test --tests 'wardrobe.app.OutfitCheckApiTest'`
- expect: green; `new OutfitProblem.NotClean(item).message()` is exactly `<name> is in the wash` (IN_WASH), `<name> is in repair` (IN_REPAIR), `<name> is away on a trip` (ON_TRIP); the text contains neither `not clean` nor an enum name
- source: docs/backlog/proposals/2026-12-02-user.md#1
- added: 2026-12-02

Why: `POST /outfits/check {"items":["white-shirt","beige-coat"]}` answered `"Beige coat is not clean (IN_REPAIR)"`, and with the green dress `"Green dress is not clean (ON_TRIP)"`. A coat at the tailor is not dirty; a person reads that the wardrobe thinks it needs washing. Text built in `OutfitProblem.java:20` (`NotClean.message()`), also used by `Explain`'s CLEAN line

Change only `NotClean.message()`: a `switch` on `item.status()` giving the three sentences above; for CLEAN (cannot
happen: `OutfitCheck` adds `NotClean` only for an item not available) keep a plain `<name> is not available`.
Keep the record, its name, the problem code `NOT_CLEAN` and the order of problems as they are. No test pins the old
text (`grep -rn "is not clean (" */src/test` finds none on 2 December). New test file only; build items the way
`OutfitCheckTest` does. Run `make test`.

### AUTO-20261202-9 — A coat has room for the clothes under it; a straight top is not "too loose at the waist"
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/avatar/Fit.java`, `domain/src/test/java/wardrobe/domain/avatar/FitLayerTest.java`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.avatar.*' && ./gradlew :app:test --tests 'wardrobe.app.AvatarApiTest'`
- expect: green; with `TestFigures.MEDIUM` (chest 920, waist 740): OUTERWEAR chest 1100 and sleeve 570 → no note (today `TOO_LOOSE CHEST`); OUTERWEAR chest 1039 → `TOO_TIGHT CHEST`, 1040 → no note, 1200 → no note, 1201 → `TOO_LOOSE CHEST`; TOP waist 1000 → no note (today `TOO_LOOSE WAIST`); TOP waist 759 → `TOO_TIGHT WAIST`; BOTTOM waist 941 → `TOO_LOOSE WAIST` (unchanged); `FitTest` unchanged and green
- source: docs/backlog/proposals/2026-12-02-user.md#2
- added: 2026-12-02

Why: dressing the invented figure (chest 880, waist 700) in a coat of chest 1100 / waist 1060 answered `TOO_LOOSE CHEST` and `TOO_LOOSE WAIST` — an ordinary coat worn over a sweater; a T-shirt of chest 960 / waist 940 answered `TOO_LOOSE WAIST` — an ordinary straight tee. `Fit.java` uses one ease table for every type (`MIN_EASE_*`, `MAX_EASE = 200`) and checks TOP/DRESS/OUTERWEAR waist both ways

Decision (without Aika): OUTERWEAR limits shift by a new `public static final int OUTERWEAR_LAYER_EASE = 80` (both
the minimum and the maximum, every girth); on TOP, DRESS and OUTERWEAR the waist is checked for TOO_TIGHT only;
not taken: per-type ease tables, leaving it; undo: set the constant to 0 and remove the waist exemption. Add this as
one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`.

Keep the existing constants and their values (`FitTest.startingValuesAsWrittenInDecisions` pins them), the order
of notes, and `relevantParts`. Do not touch `Placement` (its widths use the minimum eases for drawing; a draft whose
look Aika checks). New test file only; `FitTest` must stay green as is.

### AUTO-20261202-10 — A measurement given in centimetres gets a hint, not just "outside the range"
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/avatar/Measurements.java`, `domain/src/test/java/wardrobe/domain/avatar/MeasurementsHintTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.avatar.*' && ./gradlew :app:test --tests 'wardrobe.app.AvatarApiTest'`
- expect: green; height 165 → message `height: 165 mm is outside 1300–2200 mm; in centimetres? 165 cm is 1650 mm`; waist 70 → `…; in centimetres? 70 cm is 700 mm`; height 1200 (×10 out of range) and height 2300 (too big) → the message as today, no hint; `field()` unchanged; every message still starts with `<field>:` (`MeasurementsTest` stays green)
- source: docs/backlog/proposals/2026-12-02-user.md#3
- added: 2026-12-02

Why: `POST /avatar/dress` with `"height":165` answered `"measurements.height: 165 mm is outside 1300–2200 mm"`. A person thinks of height and girths in centimetres (the client itself shows «Рост 168 см», `client/src/avatar/outfit.ts:22`); the answer does not say what went wrong. Text built in `Measurements.inRange`

In `inRange`, when `value < min` and `value * 10` is within `[min, max]`, append `; in centimetres? <value> cm is
<value * 10> mm`. Integer arithmetic only. Nothing else changes; the app's 400 already passes the domain message
after the field path. New test file only.

### AUTO-20261202-11 — An avatar row without fit notes says whether the fit was checked
- status: todo
- size: S
- paths: `client/src/avatar/outfit.ts`, `client/src/screens/Avatar.tsx`, `client/test/avatar-fit-rows.test.mjs`, `DECISIONS.md`
- verify: `cd client && node --test test/avatar.test.mjs test/avatar-fit-rows.test.mjs && npx tsc --noEmit`
- expect: green; `fitRows(layers, items)` (no third argument) words a layer with no notes «размер не указан — посадку не проверить»; `fitRows(layers, items, new Set(['x']))` words layer `x` with no notes «сидит по размеру»; a layer with notes is worded as today; an undrawn type still ends with «; на кукле не нарисовано»; `ok` is unchanged (true exactly when there are no notes); `avatar.test.mjs` unchanged and green
- source: docs/backlog/proposals/2026-12-02-user.md#4
- added: 2026-12-02

Why: `client/src/avatar/outfit.ts:79` writes «замечаний нет (размер не указан)» for every layer without notes. Today the client sends no sizes, so the server checked nothing — yet «замечаний нет» reads as «сидит хорошо»; and once a size is sent and fits, the same row would claim the size was missing

Decision (without Aika): the two texts above; not taken: one text for both, greying the marker (look is Aika's);
undo: the old string in `fitRows`. Add this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`.

Add an optional third parameter `sized: ReadonlySet<string> = new Set()` — ids of the items the request sent with a
`size`. In `Avatar.tsx`, build the request once, pass it to `dress`, and pass
`new Set(request.items.filter((i) => i.size !== undefined).map((i) => i.id))` to `fitRows`; change nothing about how
the screen looks (styles, layout, components). The client decides no fit: it only says whether it asked for one.

### AUTO-20261202-12 — Pin that three items sharing a season pair by pair pass the SEASON line, and record it
- status: todo
- size: S
- paths: `domain/src/test/java/wardrobe/domain/outfit/SeasonPairwiseTest.java`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.outfit.SeasonPairwiseTest'`
- expect: green; a light coat (SPRING, AUTUMN), a linen dress (SUMMER, AUTUMN) and sandals (SPRING, SUMMER), all clean and otherwise going together, give `Explain.outfit(...)` a SEASON line with `goes == true` and `OutfitCheck.check(..., Combination.standard())` no `Clash` about season — although no one season holds all three; `DECISIONS.md` has the bullet
- source: docs/backlog/proposals/2026-12-02-user.md#5
- added: 2026-12-02

Why: `SeasonRule` judges pairs (`SeasonRule.java:18`) and `Explain` marks the SEASON line ✓ when every pair passes; a person asking «coat, linen dress and sandals?» gets «Сезон ✓» though there is no time of year for all three. A whole-outfit season check would need a new code in `api/openapi.yaml`

Decision (without Aika): keep the pair rule; not taken: a whole-outfit season check (needs a new contract code, which
intake does not take); undo: delete the test and the bullet. Add this as one bullet to
`DECISIONS.md` under `## Backlog run (December 2026)`. Change no production code; build the items the way
`ExplainTest` does, choose formality, colour and pattern so every other rule passes.

### AUTO-20261202-13 — Record that white sneakers with office trousers stay a clash
- status: todo
- size: S
- paths: `DECISIONS.md`
- verify: `grep -n "SPORT" DECISIONS.md`
- expect: a bullet under `## Backlog run (December 2026)` naming white sneakers (SPORT) with a shirt or trousers (BUSINESS) as refused by `FormalityRule` (3 steps apart, at most 1), the choice to keep it and how to undo
- source: docs/backlog/proposals/2026-12-02-user.md#6
- added: 2026-12-02

Why: `POST /outfits/check {"items":["white-shirt","navy-trousers","white-sneakers"]}` answered two clashes `formality BUSINESS and SPORT are 3 steps apart (at most 1)`. A shirt, trousers and white sneakers is a common office outfit; a person would disagree. `navy-trousers` with `striped-tee` is refused the same way (2 steps), and so is the green dress with the sneakers

Decision (without Aika): keep `FormalityRule` as is; not taken: a softer formality step for SHOES (changes Aika's
starting rule and `FormalityRuleTest`), retagging the sample sneakers CASUAL (hides the question); undo: delete the
bullet. Add exactly this one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`; no code changes.

### AUTO-20261202-14 — Show avatar measurements through units.ts instead of rounding to whole centimetres
- status: todo
- size: S
- paths: `client/src/avatar/outfit.ts`, `client/test/avatar-units.test.mjs`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/avatar-units.test.mjs && npx tsc --noEmit`
- expect: green; the new test failed before the fix (a 1655 mm height shows «165,5 см», not «166 см»)
- source: docs/backlog/tech-debt/2026-12-02-WR-105-1.md#1
- added: 2026-12-02
- priority: bug

Why: `client/src/avatar/outfit.ts:21` — `measureRows` formats millimetres with its own

  `Math.round(mm / 10)`, a second mm→cm rule beside `mmToCmText` in `client/src/units.ts` (WR-105), and it rounds
  away the half centimetre a person typed; found by WR-105, executor, 2026-12-02

In `measureRows`, replace the local `cm` helper with `` `${mmToCmText(mm)} см` `` imported from `../units`. Add a
new test file (do not edit existing tests) checking that 1655 mm shows «165,5 см» and 1650 mm «165 см». If an
existing avatar test expects a rounded value, say so in the PR rather than changing it.

### AUTO-20261203-1 — Read Russian pattern and formality words in every adjective form, as colours are
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/card/RussianWords.java`, `domain/src/test/java/wardrobe/domain/card/RussianAdjectiveFormsTest.java`, `domain/src/test/resources/cards/11-russian-neuter-coat.txt`, `domain/src/test/resources/cards/11-russian-neuter-coat.expected`, `docs/cards.md`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.card.*'`
- expect: green; `CardParser.parse("pattern: однотонное\nformality: повседневное")` gives PLAIN and CASUAL; the same for `однотонная/однотонные`, `цветочная/цветочное/цветочные`, `спортивная/спортивное/спортивные`, `повседневная/повседневные`, `деловая/деловое/деловые`, `официальная/официальное/официальные`; `в цветочек`, `нарядное` and `полоски` stay UNKNOWN / empty; fixture 11 parses to its `.expected`; every existing card test unchanged and green
- source: docs/backlog/proposals/2026-12-03-user.md#1
- added: 2026-12-03

Why: I read `type: верхняя одежда / colour: бежевое / pattern: однотонное / fabric: шерсть / seasons: осень, зима / formality: повседневное / name: Пальто` and got `pattern=UNKNOWN`, `formality=empty` with doubts `pattern: однотонное UNREADABLE`, `formality: повседневное UNREADABLE`; the same for jeans (`однотонные`, `повседневные`) and a tee (`повседневная`). The colour in the very same answer was read (`бежевое` → BEIGE): `RussianWords.java` lists four forms for colours and only the masculine for patterns and formality. A model agreeing adjectives with «пальто», «джинсы», «футболка» loses two fields on most items; Aika fixes them by hand every time

Decision (without Aika): add the feminine, neuter and plural forms of the adjective words of `RussianWords`
(`однотонный`, `цветочный`, `спортивный`, `повседневный`, `деловой`, `официальный`); not taken: one form only,
stems/fuzzy matching; undo: remove the added entries. Add this as one bullet to `DECISIONS.md` under
`## Backlog run (December 2026)`, pointing at the WR-013 bullet it extends.

Exact words only, as WR-013 says (lower-cased, «ё» read as «е»): `однотонная, однотонное, однотонные`,
`цветочная, цветочное, цветочные`, `спортивная, спортивное, спортивные`, `повседневная, повседневное, повседневные`,
`деловая, деловое, деловые`, `официальная, официальное, официальные`. Phrases (`в полоску`, `смарт-кэжуал`) do not
change. `Map.ofEntries` refuses a duplicate key, so the table stays one word → one enum. New fixture 11 (append-only
folder; existing fixtures untouched): the coat answer above, `.expected` per `docs/cards.md` (`type: OUTERWEAR`,
`colour: BEIGE`, `pattern: PLAIN`, `fabric: WOOL`, `seasons: WINTER,AUTUMN`, `formality: CASUAL`, `name: Пальто`,
file ends with a newline); add its row to the fixtures table of `docs/cards.md`. New test file only; read the
fixture the way `CardParserTolerantTest.resource` does.

### AUTO-20261203-2 — Read a card line with a Markdown list marker or bold key
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/card/CardParser.java`, `domain/src/test/java/wardrobe/domain/card/CardParserMarkdownTest.java`, `domain/src/test/resources/cards/12-markdown-list-jeans.txt`, `domain/src/test/resources/cards/12-markdown-list-jeans.expected`, `docs/cards.md`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.card.*'`
- expect: green; `- type: bottom`, `* type: bottom`, `• type: bottom`, `**Type:** bottom`, `**type**: bottom`, `__type__: bottom` each give type BOTTOM and no doubt for `type`; `- name: **Navy jeans**` gives name `Navy jeans`; `- note: anything` is still skipped; `Sure! Note: I looked` is still skipped; fixture 12 parses to its `.expected`; existing card tests unchanged and green
- source: docs/backlog/proposals/2026-12-03-user.md#2
- added: 2026-12-03

Why: the answer `- type: bottom` / `- colour: navy` / … / `- name: Navy jeans` (a list, as chat models often answer) gave an empty card and seven doubts `Doubt[key=type, raw=, why=MISSING]` …; so did the bold form `**Type:** top`. MISSING says "the answer has no line for the key" (`Doubt.java:22`) — untrue, every line was there. A person reading «модель ничего не сказала» would not trust the next card either. `CardParser.valuesByKey` takes the text before the colon as the key, so `- type` and `**Type` are no keys

Decision (without Aika): before splitting a line, drop one leading list marker (`-`, `*`, `•`, then spaces); in
the key, drop `*` and `_` at both ends; in the value, drop `*` and `_` at both ends, then trim; not taken: leaving
it; undo: remove the helper. Add this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`.

Only `valuesByKey` changes; the key must still be exactly one of `KEYS` after this, so prose stays skipped. Do not
strip anything inside a value (`name: T-shirt *new* model` keeps its inner asterisks). New fixture 12 (the list
answer above with `pattern: plain`, `fabric: denim`, `seasons: spring, autumn`, `formality: casual`) and its
`.expected`; add its row to `docs/cards.md`'s fixtures table. New test file only.

### AUTO-20261203-3 — Read American spellings and "smart casual" as the card words
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/card/CardParser.java`, `domain/src/test/java/wardrobe/domain/card/CardParserSpellingTest.java`, `docs/cards.md`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.card.*'`
- expect: green; `color: gray` → colour GREY with no doubt; `seasons: autumn, fall` → AUTUMN only; `seasons: fall, winter` → WINTER, AUTUMN; `formality: smart casual`, `Smart-casual`, `SMART CASUAL` → SMART_CASUAL; `colour: grey` + `color: gray` on two lines → UNKNOWN with doubt `colour`, raw `grey | gray`, CONFLICTING; `colour: greyish`, `seasons: autumn/winter` stay unknown; existing card tests unchanged and green
- source: docs/backlog/proposals/2026-12-03-user.md#3
- added: 2026-12-03

Why: `type: top / color: gray / … / formality: smart casual` gave `colour=UNKNOWN` with `Doubt[key=colour, raw=, why=MISSING]` (the line was there, spelled `color`), and `formality: smart casual UNREADABLE`; `Formality: Smart-casual` and `seasons: autumn, winter, fall` (whole line lost: `UNREADABLE`) likewise. These are not guesses — the same word spelled another way; `docs/cards.md` asks for `colour`/`grey`/`smart_casual`, but a person would not understand losing a card over a spelling

Decision (without Aika): a key alias `color` → `colour` (lines collected under `colour`, so two differently spelled
values are CONFLICTING, as `blue`/`синий` are, WR-014) and word aliases `gray` → GREY, `fall` → AUTUMN; in
formality, a space or hyphen reads as `_`; not taken: closest match, `/` or `and` as season separators (ambiguous,
left unknown); undo: remove the alias map. Add this as one bullet to `DECISIONS.md` under
`## Backlog run (December 2026)` and one sentence under «What real answers look like» in `docs/cards.md`.

One small `private static final Map` in `CardParser` (English aliases are not Russian; keep `RussianWords` as the
only Russian table). Doubts keep the key `colour` for a `color:` line. New test file only.

### AUTO-20261203-4 — Weather reasons name the item, not only its id
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/weather/WeatherCheck.java`, `domain/src/test/java/wardrobe/domain/weather/WeatherReasonNamesTest.java`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.weather.*' && ./gradlew :app:test --tests 'wardrobe.app.FitApiTest' --tests 'wardrobe.app.SuggestionContractTest'`
- expect: green; with an item id `white-sneakers` named `White sneakers` (SHOES, SPRING–AUTUMN) at −5 °C with snow, the SHOES reason is `White sneakers (white-sneakers) is not winter shoes, and it snows at -5 °C`, the SEASON reason starts `White sneakers (white-sneakers) is not for freezing weather`; two items: `A (a), B (b) are …`; the FABRIC UNKNOWN_FABRIC reason names `<name> (<id>)` too; `items` lists stay ids; `WeatherCheckTest` unchanged and green
- source: docs/backlog/proposals/2026-12-03-user.md#4
- added: 2026-12-03

Why: `POST /outfits/fit {"items":["white-shirt","navy-trousers","white-sneakers"],"occasion":"OFFICE","weather":{"celsius":-5,"rain":false,"snow":true}}` answered, in one list, OCCASION `"… White sneakers (white-sneakers) is SPORT"` but SEASON `"white-shirt, white-sneakers are not for freezing weather, -5 °C (winter)"` and SHOES `"white-sneakers is not winter shoes, …"`. A person reads names; a slug with hyphens looks like a code. `WeatherCheck.names` (line ~165) joins `ItemId::value`; `OccasionCheck.java:34` already writes `name (id)`

Decision (without Aika): `<name> (<id>)` in every `WeatherCheck` reason that lists items; not taken: name only,
ids only; undo: `names` back to ids. Add this as one bullet to `DECISIONS.md` under
`## Backlog run (December 2026)`.

Change the private helpers to take the `Item`s (not their ids) for the text, keep `ids(...)` for the verdict's
`items`. Codes, checks, `goes`, order and every other word of the reasons stay as they are. No test pins the id text
(`grep -rn "is not winter shoes\|are not for" */src/test` finds none on 3 December); `FitApiTest` compares the
API's reason with the domain's, so it follows. New test file only.

### AUTO-20261203-5 — Pin that `missing` lists the alternatives, a top and bottom or a dress, and record it
- status: todo
- size: S
- paths: `domain/src/test/java/wardrobe/domain/suggest/SuggestMissingAlternativesTest.java`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.suggest.SuggestMissingAlternativesTest'`
- expect: green; a pool of one clean bottom and nothing else gives `missing` = `[TOP, DRESS, SHOES]`; one clean dress and clean shoes gives `[]` though there is no top or bottom; one clean top and one clean bottom and shoes gives `[]` though there is no dress; `DECISIONS.md` has the bullet
- source: docs/backlog/proposals/2026-12-03-user.md#5
- added: 2026-12-03

Why: `GET /outfits/today?occasion=OFFICE&celsius=-5&snow=true` answered `"missing":["TOP","DRESS","OUTERWEAR","SHOES"]`. Read as a list, it says I need a top *and* a dress; the domain means «верх (к брюкам) или платье» (`Suggest.missing`, `Suggest.java:176`). The contract says only "The item types the wardrobe lacks" (`SuggestResult.missing`); a client that shows the list as is would mislead

Decision (without Aika): keep the domain's list; a client words TOP/BOTTOM and DRESS appearing together as
alternatives («нужен верх и низ или платье»); not taken: changing the contract text now (intake does not take
`api/openapi.yaml`); undo: delete the test and the bullet. Add this as one bullet to `DECISIONS.md` under
`## Backlog run (December 2026)`. Change no production code; build the request the way the existing
`domain/src/test/java/wardrobe/domain/suggest/` tests build theirs.

### AUTO-20261203-6 — Suggestions and "today" judge pairs with the server's one combination rule bean
- status: todo
- size: S
- paths: `app/src/main/java/wardrobe/app/MatchConfig.java`, `app/src/main/java/wardrobe/app/web/SuggestionsController.java`, `app/src/main/java/wardrobe/app/web/TodayController.java`, `app/src/test/java/wardrobe/app/CombinationBeanWiringTest.java`, `DECISIONS.md`
- verify: `./gradlew :app:test --tests 'wardrobe.app.CombinationBeanWiringTest' --tests 'wardrobe.app.SuggestionsApiTest' --tests 'wardrobe.app.TodayApiTest' && ! grep -rn 'Suggest.standard();' app/src/main/java`
- expect: green; the grep prints nothing (no controller builds its own `Suggest`); the new test, with a `@Primary CombinationRule` that refuses every pair of two different items, gets `GET /outfits/suggestions` with an empty `suggestions` array and at least one rejection with check `PAIRS` — the test failed before the change; every existing test stays green unchanged
- source: docs/backlog/proposals/2026-12-03-analyst.md#1
- added: 2026-12-03

Why: `MatchConfig.java:9` says it is "which combination rules the server judges with … built in one place", and `OutfitCheckController`, `OrphansController`, `ShouldBuyController`, `TripPlanController` take that bean; but `SuggestionsController.java:30` and `TodayController.java:32` each build `Suggest.standard()` (`Suggest.java:54`: `new Suggest(Combination.standard())`) and never see the bean. CLAUDE.md "One rule lives in one place": once the bean changes (Aika tunes a rule, or a variant is wired), `/outfits/check` and `/outfits/suggestions` judge the same pair differently

Decision (without Aika): the suggestion controllers take a `Suggest` bean built from the `CombinationRule` bean;
not taken: leaving `Suggest.standard()` in the controllers; undo: restore the two fields and drop the bean. Add this
as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`.

In `MatchConfig` add `@Bean Suggest suggest(CombinationRule combination) { return new Suggest(combination); }`.
In `SuggestionsController` and `TodayController` replace the field initialiser with a constructor parameter
`Suggest suggest` (keep every other parameter and behaviour; update the class Javadoc that names
`Suggest#standard()`). New test `CombinationBeanWiringTest`: `@SpringBootTest(webEnvironment = RANDOM_PORT)` with a
nested `@TestConfiguration` declaring a `@Primary CombinationRule` that answers `Verdict.yes(ReasonCode.SAME_ITEM,
"same item")` when both ids are equal and `Verdict.no("refused by the test rule")` otherwise; call
`GET /outfits/suggestions` over HTTP and assert the result above. Also assert the context holds exactly one
`Suggest` bean. If another bean of type `CombinationRule` makes the context ambiguous, name the bean method
`combination` explicitly and keep `@Primary` only in the test. Do not edit existing tests or `domain/`.

### AUTO-20261203-7 — The client's fixture items offer the moves the server's status table allows
- status: todo
- size: S
- paths: `app/src/test/java/wardrobe/app/ClientFixtureStatusTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.ClientFixtureStatusTest'`
- expect: green on the current code; for every fixture line the `next` list equals `ItemStatus.valueOf(status).next()` in enum order, the failure message names the fixture id and both lists; a second test method feeds the reader an inline line with `status: 'IN_WASH', next: ['CLEAN', 'ON_TRIP']` and shows it is reported; the test fails (not passes) when no fixture line is found
- source: docs/backlog/proposals/2026-12-03-analyst.md#2
- added: 2026-12-03

Why: `client/src/fixtures/items.ts:9` and on: each fixture writes `next` out by hand (DECISIONS.md, WR-101: "If the server rule changes, the fixtures only show an old answer"), while the one status table is `ItemStatus.next()` (`domain/src/main/java/wardrobe/domain/ItemStatus.java:17-24`) and `ItemView.java:20` sends it in enum order. `client/test/fixtures.test.mjs:62` only checks each value is a status name, so a fixture offering IN_WASH → ON_TRIP passes; queued screens (WR-134 StatusSwitch, WR-139 ItemStrip) read `next` from these fixtures in their tests

Decision (without Aika): keep the literal lists of WR-101 and pin them from the server side; not taken: computing
`next` in the client (the status rule would live twice); undo: delete the test.

New plain JUnit test (no Spring context): read `../client/src/fixtures/items.ts` relative to the Gradle project
directory of `app` (`Path.of(System.getProperty("user.dir")).resolve("../client/src/fixtures/items.ts")`, normalised;
fail with a clear message when the file is missing). With a regex, take every `id: '…'`, `status: '…'` and
`next: [ … ]` of one fixture object (they sit on one or two lines per object; read the file object by object between
`{` and `}`, as written) and compare `next` with `ItemStatus.valueOf(status).next()` sorted in enum order. Assert at
least 20 fixtures were read. Do not edit client files or existing tests. If a fixture differs on merged code, park
with its id named.

### AUTO-20261203-8 — "Neutral" in the colour families is the colour's own neutral flag
- status: todo
- size: S
- paths: `domain/src/test/java/wardrobe/domain/buy/ColourFamilyNeutralTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.buy.ColourFamilyNeutralTest'`
- expect: green on the current code; for every `Colour`: `ColourFamily.of(c)` is `DARK_NEUTRAL` or `LIGHT_NEUTRAL` exactly when `c.neutral()` is true; `UNKNOWN` maps to `ColourFamily.UNKNOWN`; the failure message names the colour, its family and its flag
- source: docs/backlog/proposals/2026-12-03-analyst.md#3
- added: 2026-12-03

Why: which colours are neutral is written twice: as the constructor flag of `Colour` (`domain/src/main/java/wardrobe/domain/Colour.java:11-16`, used by `ColourRule` and `AccentRule`) and again as the families of `ColourFamily.of` (`domain/src/main/java/wardrobe/domain/buy/ColourFamily.java:15-16`, used by «стоит ли покупать» to find "something like it"). Both are tables Aika tunes (DECISIONS.md WR-068 and the colour table); if she makes BROWN an accent in `Colour`, «Нужно ли?» still counts brown as a neutral like black. `SimilarTest.java:89-94` only checks every colour has some family

New test file only: loop over `Colour.values()` and assert the equivalence above. Do not change `ColourFamily` or
`Colour`. If it fails on merged code, park with the colour named.

### AUTO-20261203-9 — Pin that the server's combination rule bean is the standard set the why lines explain
- status: todo
- size: S
- paths: `app/src/test/java/wardrobe/app/CombinationBeanIsStandardTest.java`, `DECISIONS.md`
- verify: `./gradlew :app:test --tests 'wardrobe.app.CombinationBeanIsStandardTest'`
- expect: green; the `CombinationRule` bean is a `Combination` whose `rules()` have the classes `FormalityRule`, `ColourRule`, `PatternRule`, `SeasonRule`, in that order — the same classes, in order, as `Combination.standard().rules()`; the failure message says that `Explain` (the why lines) only knows the standard set; `DECISIONS.md` has the bullet
- source: docs/backlog/proposals/2026-12-03-analyst.md#4
- added: 2026-12-03

Why: `POST /outfits/check` answers `ok` from `OutfitCheck` with the bean (`OutfitCheckController.java:87`) and `why` from `Explain.outfit`, which builds `Combination.standard()` itself (`domain/src/main/java/wardrobe/domain/outfit/Explain.java:35`). Nothing ties the two: a different bean gives `ok: false` with every why line ✓ (or the reverse), breaking intent 01 invariant 8 (a verdict comes with its reasons, one per rule)

Decision (without Aika): `Explain` stays bound to the standard set and a test pins the bean to it; not taken: passing
the bean into `Explain` (needs a `WhyLine.Rule` for a rule it does not know — a contract change); undo: delete the test
and the bullet. Add this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`.

New test: `@SpringBootTest` (no web server needed), autowire `CombinationRule`, assert as above, comparing
`getClass()` lists. Do not edit main code or existing tests.

### AUTO-20261203-10 — The contract's query defaults are the controllers' constants
- status: todo
- size: S
- paths: `app/src/test/java/wardrobe/app/web/ContractDefaultsTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.web.ContractDefaultsTest'`
- expect: green on the current code; one assertion per default below, each against the constant by name (never a literal), the failure message names the contract line and the constant
- source: docs/backlog/proposals/2026-12-03-analyst.md#5
- added: 2026-12-03

Why: each default is written twice — once as a constant in a controller, once in `api/openapi.yaml` — and the queued bounds test (AUTO-20261202-3) compares only `minimum`/`maximum`: `SuggestionsController.DEFAULT_LIMIT` (`SuggestionsController.java:27`) vs `default: 10` (`api/openapi.yaml:802`); `WearHighlightsController.DEFAULT_DAYS` (`:31`) vs `default: 30` (`:584`); `StuckController.DEFAULT_DAYS` (`:31`) vs `default: 3` (`:553`, `/stats/stuck`); `StuckController.DEFAULT_STATUS` (`:30`) vs the prose "Absent means IN_WASH" (`:547`). A change to one side makes the client (which reads the contract) and the server disagree about what an absent parameter means, while every test stays green

New plain JUnit test in package `wardrobe.app.web` (the constants are package-private): read `openapi.yaml` from the
test classpath as text, as `ContractEnumsTest` does; for each parameter find its block (the `Limit` parameter under
`components.parameters`; `days` under `/stats/forgotten` and under `/stats/stuck`; `status` under `/stats/stuck`) and compare its `default:` (or, for `status`, the word after "Absent means") with the constant.
Do not edit main code or existing tests; if a default differs on merged code, park with the line and the constant
named.

### AUTO-20261203-11 — Record that pull_request_target runs fail at startup and merges wait for the sweep
- status: todo
- size: S
- paths: `DECISIONS.md`
- verify: `grep -c 'startup_failure' DECISIONS.md`
- expect: at least 1; the new bullet under `## Backlog run (December 2026)` names `pull_request_target`, `startup_failure`, 2026-12-02 22:59 UTC and PRs #157, #158, #159
- source: docs/backlog/proposals/2026-12-03-summary.md#1
- added: 2026-12-03

Why: GitHub Actions runs of `automerge` with event `pull_request_target` — every one since 2026-12-02 22:59 UTC is `startup_failure` (run 47179929799 and six before it); the 2026-12-03 sweeps at 18:07 UTC left #157, #158, #159 open and `backlog.py plan` answered `WIP-LIMIT`

Decision (without Aika): the `pull_request_target` workflows (`automerge`, `scrub-attribution`) fail at startup since
2026-12-02 22:59 UTC while `automerge.yml` is unchanged; nothing in the repository changes for it — agent PRs merge
in the sweeps started by CI on `main` and by the cron, so a passed review can wait hours (PRs #157, #158, #159 on
2026-12-03); the cause is in repository or account Actions settings and is Aika's to check after the trip. Not
taken: editing `.github/workflows/automerge.yml` (protected); a new scheduled sweep workflow (protected, Actions
minutes). Undo: delete this bullet when `pull_request_target` runs start again.

Add exactly this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`. Change nothing else.

### AUTO-20261204-1 — The avatar call throws the client's one ApiError, with the server's code
- status: todo
- size: S
- paths: `client/src/avatar/api.ts`, `client/test/avatar-api-error.test.mjs`, `DECISIONS.md`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/avatar.test.mjs test/avatar-api-error.test.mjs && npx tsc --noEmit`
- expect: green; a 409 `{"code":"IMPOSSIBLE_OUTFIT","message":"two tops"}` makes `dress` reject with an `ApiError` (from `src/api/http.ts`) whose `status` is 409, `code` `IMPOSSIBLE_OUTFIT`, `message` `two tops`; a 404 `UNKNOWN_ITEM` the same with its code; a fetch that rejects gives `code` `NETWORK`; a 2xx answer is still read by `parseDressed`; `avatar.test.mjs` unchanged and green
- source: docs/backlog/proposals/2026-12-04-user.md#1
- added: 2026-12-04

Why: `POST /avatar/dress` with the white shirt and the striped tee answered `409 IMPOSSIBLE_OUTFIT "the avatar does not draw this outfit: White shirt and Striped T-shirt are both TOP; an outfit has one"`. The screen shows «Не удалось одеть фигуру: the avatar does not draw this outfit: …» (`client/src/screens/Avatar.tsx:58`). `dress` (`client/src/avatar/api.ts:68-76`) throws a plain `Error` with only the message, so the code is lost and AUTO-20261201-7's Russian table can never word it

Decision (without Aika): `dress` calls `request(baseUrl, 'POST', '/avatar/dress', request, fetchFn)` of
`client/src/api/http.ts` and passes the result to `parseDressed`; not taken: a Russian table inside the avatar;
undo: restore the inline `fetch`. Add this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`.

Keep the `dress(baseUrl, request, fetchFn)` signature. This also does what AUTO-20261126-3 asks for `dress` (one
error reader); if that task already changed `dress`, replace its helper call with `request`. Do not touch
`Avatar.tsx`, `errorText.ts` or `api.ts`. New test file only; build responses with `new Response(...)` as
`avatar.test.mjs:145` does.

### AUTO-20261204-2 — The avatar screen says which items of its link are not in the wardrobe
- status: todo
- size: S
- paths: `client/src/avatar/outfit.ts`, `client/src/screens/Avatar.tsx`, `client/test/avatar-missing.test.mjs`, `DECISIONS.md`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/avatar.test.mjs test/avatar-missing.test.mjs test/screens.test.mjs && npx tsc --noEmit`
- expect: green; `missingIds(items, 'white-shirt,nope,nope,,x')` is `['nope', 'x']` when only `white-shirt` exists; `missingIds(items, undefined)` and `missingIds(items, '')` are `[]`; `outfitRequest` is unchanged (its request still has only `measurements` and `items`); existing tests unchanged and green
- source: docs/backlog/proposals/2026-12-04-user.md#2
- added: 2026-12-04

Why: `outfitRequest` (`client/src/avatar/outfit.ts:41`) drops ids it does not find, without a word. A link `#/me/white-shirt,navy-trousrs` (one typo) shows the shirt alone; `#/me/nope` shows «Вещей нет — фигура без одежды.» (`Avatar.tsx:74`) — the person reads that she asked for nothing

Decision (without Aika): a pure `missingIds(items, param): string[]` (ids of the param not among the items, in
order, each once, empty parts skipped) and, on the screen, one line «Нет в гардеробе: <ids>» when it is not empty;
not taken: refusing the whole link; undo: remove the function and the line. Add this as one bullet to
`DECISIONS.md` under `## Backlog run (December 2026)`.

In `Avatar.tsx`, render the line inside the fit card above the rows with the existing `styles.note`; add no style,
component or layout (draft — вид проверяет Aika; say so in the PR). Do not add a field to the request: the server
refuses unknown fields. New test file only.

### AUTO-20261204-3 — Read the client's own words «торжественный» and «джинса» on a card
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/card/RussianWords.java`, `domain/src/test/java/wardrobe/domain/card/RussianClientWordsTest.java`, `docs/cards.md`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.card.*'`
- expect: green; `CardParser.parse("formality: торжественный")` gives FORMAL with no doubt, so do `торжественная`, `торжественное`, `торжественные`; `fabric: джинса` gives DENIM; `деним` and `официальный` still read as before; `в цветочек` is not added; every existing card test unchanged and green
- source: docs/backlog/proposals/2026-12-04-user.md#3
- added: 2026-12-04

Why: the item card shows FORMAL as «торжественный» and DENIM as «джинса» (`client/src/labels.ts:57,76`), but `RussianWords.java:71,85` read only «деним» and «официальный». A person who copies a word from her own card into a saved answer (or a model told to use the app's words) gets `formality: торжественный UNREADABLE` — the app does not understand the word it taught her

Decision (without Aika): add «торжественный, торжественная, торжественное, торжественные» → FORMAL and «джинса» →
DENIM; not taken: changing the client's words (chosen in WR-024, DECISIONS.md); «в цветочек» (AUTO-20261203-1 pins
it as unknown); undo: remove the entries. Add this as one bullet to `DECISIONS.md` under
`## Backlog run (December 2026)` and the words to the Russian table of `docs/cards.md`.

Exact words only, lower-cased, «ё» read as «е», as WR-013 says. If AUTO-20261203-1 has not landed, add only these
entries; `Map.ofEntries` refuses a duplicate key. New test file only.

### AUTO-20261204-4 — A why line about an unknown colour names the item
- status: todo
- size: S
- paths: `client/src/why.ts`, `client/test/why-unknown-colour.test.mjs`, `DECISIONS.md`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/why.test.mjs test/why-unknown-colour.test.mjs && npx tsc --noEmit`
- expect: green; for a line `UNKNOWN_COLOUR` with items `shirt` (colour UNKNOWN, name «Рубашка») and `jeans` (BLUE, «Джинсы») the text is `Рубашка и Джинсы: у вещи «Рубашка» не указан цвет, поручиться нельзя`; both UNKNOWN → `…: у обеих вещей не указан цвет, поручиться нельзя`; when the client knows neither item, or neither known item is UNKNOWN, the text is today's; the mark stays the server's `goes`; `why.test.mjs` unchanged and green
- source: docs/backlog/proposals/2026-12-04-user.md#4
- added: 2026-12-04

Why: `WHY_TEMPLATE.UNKNOWN_COLOUR` (`client/src/why.ts:76`) says «у одной из вещей не указан цвет, поручиться нельзя». Which one? The person has to open both cards to find the one to fix; the client already holds the colour it shows on the details screen

Decision (without Aika): name the item(s) whose colour the client has as `UNKNOWN`; not taken: today's text; undo:
the old template. Add this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`.

The verdict stays the server's: the client only reads `items[i]?.colour === 'UNKNOWN'` to pick the words, as other
templates read colour and pattern. New test file only.

### AUTO-20261204-5 — A coat sleeve may be a little longer than a shirt sleeve
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/avatar/Fit.java`, `domain/src/test/java/wardrobe/domain/avatar/FitOuterwearSleeveTest.java`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.avatar.*' && ./gradlew :app:test --tests 'wardrobe.app.AvatarApiTest'`
- expect: green; on an arm of 560: an OUTERWEAR sleeve of 620 gives no sleeve note, 621 gives SLEEVE_LONG, 529 gives SLEEVE_SHORT; a TOP or DRESS sleeve of 591 still gives SLEEVE_LONG; `Fit.OUTERWEAR_SLEEVE_ALLOWANCE == 30`; `FitTest` unchanged and green
- source: docs/backlog/proposals/2026-12-04-user.md#5
- added: 2026-12-04

Why: the beige coat with a 600 mm sleeve on a 560 mm arm came back `{"kind":"SLEEVE_LONG","part":"SLEEVE"}` — «рукав длиннее». A coat sleeve that covers a shirt cuff by 2–3 cm is the normal coat; `Fit.length` (`Fit.java:92`) uses one `SLEEVE_TOLERANCE` (30) for every type

Decision (without Aika): `OUTERWEAR_SLEEVE_ALLOWANCE = 30` mm added to the long side only, for OUTERWEAR only;
not taken: leaving it; a wider tolerance for all types; undo: set the constant to 0. Add this as one bullet to
`DECISIONS.md` under `## Backlog run (December 2026)`, beside the WR-018 eases (starting values for Aika to tune).

Integer millimetres. The short side and every other type stay as they are. If AUTO-20261202-9 already added an
OUTERWEAR girth ease, keep it and place this constant beside it. New test file only.

### AUTO-20261205-1 — Blue jeans go with any colour of top
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/match/ColourRule.java`, `domain/src/test/java/wardrobe/domain/match/ColourRuleDenimTest.java`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.match.*' --tests 'wardrobe.domain.outfit.*' && ./gradlew :app:test --tests 'wardrobe.app.MatchesApiTest' --tests 'wardrobe.app.SuggestionsApiTest'`
- expect: green. A BLUE DENIM bottom with a GREEN cotton top goes, with code `NEUTRAL` and reason `blue denim goes with any colour`, and the same holds in both orders and with a RED or PURPLE top. A BLUE COTTON top with a GREEN top is still `NOT_FRIENDS`. BLUE DENIM with an UNKNOWN colour is still `UNKNOWN_COLOUR`. BLUE DENIM with YELLOW is still `FRIENDS`, and with WHITE it is still `NEUTRAL` with reason `WHITE is neutral and goes with any colour`. Every existing test is unchanged and green.
- source: docs/backlog/proposals/2026-12-05-user.md#1
- added: 2026-12-05

Why: on the sample wardrobe, `POST /outfits/check {"items":["weekend-green-linen-shirt","weekend-blue-jeans","weekend-white-sneakers"]}` answered `"ok": false` and `CLASH Sage linen shirt and Mid blue jeans do not go: GREEN and BLUE do not go together`. A green shirt with jeans is one of the most ordinary weekend outfits, and a person would not believe this answer. A red top with jeans is refused the same way. The cause is `ColourRule.java:32`: only `Colour.neutral()` counts as neutral, and BLUE is not neutral, whatever the fabric.

Decision (without Aika): blue denim counts as neutral in `ColourRule` only; not taken: GREEN/BLUE and RED/BLUE in
`FRIENDS`, any-colour denim, changing `AccentRule`; undo: remove the denim branch. Add this as one bullet to
`DECISIONS.md` under `## Backlog run (December 2026)`. Say in the bullet that `AccentRule` still counts blue jeans
as an accent, so the ranking's `AT_MOST_ONE_ACCENT` can disagree with the pair verdict.

Read `ColourRule.java` and `ColourRuleTest.java` first. In `judge`, keep the current order: same item, then unknown
colour, then a neutral colour, then the same colour, then friends. Between the friends check and the final
`NOT_FRIENDS`, add one branch: if either item has `colour() == Colour.BLUE` and `fabric() == Fabric.DENIM`, return
`Verdict.yes(ReasonCode.NEUTRAL, "blue denim goes with any colour")`. Because the branch comes this late, the
existing answers stay the same: unknown, a real neutral, same colour and friends all still win first. Update the
class Javadoc in one sentence. Do not add a `ReasonCode` (the contract lists the codes), and do not touch
`Colour.java`, `AccentRule` or any client file. The client's `NEUTRAL` sentence («…: нейтральный цвет подходит к
любому», `client/src/why.ts:72`) already fits. Build items in the new test with
`new Item(new ItemId(…), …, Fabric.DENIM, …)`, as `ColourItems.java` does with `Fabric.COTTON`. Run `make test`.

### AUTO-20261205-2 — Today's three outfits are not the same clothes with a different accessory
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/suggest/Suggest.java`, `domain/src/main/java/wardrobe/domain/suggest/RepeatCheck.java`, `domain/src/test/java/wardrobe/domain/suggest/SuggestAccessoryTwinTest.java`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.suggest.*' && ./gradlew :app:test --tests 'wardrobe.app.SuggestionsApiTest' --tests 'wardrobe.app.TodayApiTest' --tests 'wardrobe.app.SuggestionContractTest'`
- expect: green. For a catalogue of a shirt, trousers, shoes and a belt (all clean, one formality, one season), the suggestions with limit 3 never hold both `[shirt, trousers, shoes]` and `[shirt, trousers, shoes, belt]`, and the one kept is the one that ranked higher. With a second top in the catalogue, the second slot goes to an outfit with other clothes. Two outfits that differ only in shoes are both still offered. `SuggestPropertiesTest` and every existing test are unchanged and green.
- source: docs/backlog/proposals/2026-12-05-user.md#2
- added: 2026-12-05

Why: on the sample wardrobe, `GET /outfits/today?occasion=OFFICE&celsius=4` answered outfit 1 as `office-white-cotton-shirt, office-navy-wool-trousers, office-camel-wool-coat, office-black-loafers` and outfit 2 as the same four plus `office-brown-leather-belt`. A morning gets only three outfits, and one of them is spent on «the same, with a belt». After `POST /wear` of outfit 1, the next answer repeated the pattern: the ankle-boots version, then the ankle-boots version with the belt. The cause is in `Suggest.java:147`: `Diversify.pick` limits only how often a main piece repeats (`MAX_PER_MAIN = 2`), and an accessory-only twin shares that main piece.

Decision (without Aika): drop accessory-only twins before `Diversify`, keeping the higher-ranked one; not taken:
folding shoe-only differences, doing it inside `Diversify`; undo: remove the filter. Add this as one bullet to
`DECISIONS.md` under `## Backlog run (December 2026)`.

Read `Suggest.java` (around lines 130–155), `RepeatCheck.java` and `SuggestPropertiesTest.java` first. In
`RepeatCheck`, extract the existing «non-accessory ids as a set» step into a package-private
`static Set<ItemId> clothes(List<Item> items)` and use it in `judge`, without changing its behaviour. That keeps one
definition of «the same clothes». In `Suggest`, after `Ranking.rank(passed)` and before `Diversify.pick`, walk the
ranked list in order and keep a candidate only if its `RepeatCheck.clothes(...)` was not already seen. An outfit
made only of accessories (an empty set) is always kept. Filtering a list that is already sorted keeps the order, so
the score order and «non-empty when something passed» in `SuggestPropertiesTest` still hold. Do not count the
dropped twins as a `Rejection`, because a new check name would need a contract change. Leave `candidatesTried` as
it is. New test file only; run `make test`.

### AUTO-20261204-6 — Pin that the last-word rule of garment words reads `type` only
- status: todo
- size: S
- paths: `domain/src/test/java/wardrobe/domain/card/CardParserLastWordScopeTest.java`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.card.CardParserLastWordScopeTest'`
- expect: green on the current code and after WR-114: `colour: dark blue`, `colour: темно синий`, `colour: light grey`, `fabric: stretch denim`, `fabric: натуральная кожа`, `pattern: small checked`, `formality: very casual`, `seasons: late autumn` each leave the field unknown (UNKNOWN / empty) with one `Doubt` of that key, the raw value as written and `UNREADABLE`; `DECISIONS.md` has the bullet
- source: docs/backlog/proposals/2026-12-04-analyst.md#1
- added: 2026-12-04

Why: `docs/cards.md:94` («Several words: the last word decides») sits in the «Garment words» section but does not say it is for `type` only, and `CardParser.java:114-121` reads every key through one `word(...)` helper; WR-114 (queued next, «For multi-word values follow what `docs/cards.md` says») can put the last-word step into that shared helper. Then «темно синий» (no hyphen) reads its last word «синий» → BLUE although it means NAVY, and "dark blue" → BLUE: a guessed colour, against intent 01 invariant 5 and CLAUDE.md "never guess it"

Decision (without Aika): the last-word rule is for `type` only; not taken: a last-word lookup for every key;
undo: delete the test and the bullet. Add this as one bullet to `DECISIONS.md` under
`## Backlog run (December 2026)`, pointing at the WR-106 bullet it narrows.

New test file only, plain JUnit like `CardParserDoubtsTest`: for each case call `CardParser.read("<key>: <value>")`
and assert the draft's field is unknown and `doubts()` holds `new Doubt(key, value, Doubt.Why.UNREADABLE)` for that
key. One `@ParameterizedTest` with the eight cases above is enough. Do not change main code or existing tests. If a
case is read as a value on merged code (WR-114 already merged with a shared last-word step), do not weaken the test:
park with the case named.

### AUTO-20261204-7 — Every word of the «Garment words» table reads as its type
- status: todo
- size: S
- paths: `app/src/test/java/wardrobe/app/GarmentWordsDocTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.GarmentWordsDocTest'`
- expect: green; at least 80 words are read from the table of `docs/cards.md`; each one, as written and capitalised, gives `type` = the row's `ItemType` with no `type` doubt; each word of the «Ambiguous words stay unknown» list gives an empty `type` with a `type` doubt `UNREADABLE`; the multi-word examples of that section (`ankle boots`, `trench coat`, `denim jumpsuit`, `кожаные ботинки`, `верхняя одежда`) read as the section says; the failure message names the word and the row
- source: docs/backlog/proposals/2026-12-04-analyst.md#2
- added: 2026-12-04
- depends: WR-114

Why: `docs/cards.md:71-100` is the specification of WR-114, about 90 words, but WR-114's own test reads only the ten fixtures of `card-kinds/` (QUEUE.md, WR-114: "reads every `card-kinds/*.txt`"), so a missed or misspelt word («кроссовок», "trenches", «тренчи») passes CI. CLAUDE.md "One rule lives in one place": the doc and the word table can drift apart silently

Needs WR-114 merged (the parser knows garment words). New plain JUnit test (no Spring context), as
`ClientFixtureStatusTest` reads client files: read `../docs/cards.md` relative to the Gradle project directory of
`app` (`Path.of(System.getProperty("user.dir")).resolve("../docs/cards.md").normalize()`; fail clearly when
missing). Take the lines between `## Garment words` and the next `## `; in each table row `| … | … | `TYPE` |`
(skip the header and the `|---|` line) split the first two cells on commas, trim, and map each word to the third
cell's enum. The ambiguous words are the comma list after the colon of the paragraph starting
`**Ambiguous words stay unknown**`, up to its first full stop. Call `CardParser.read("type: " + word)` (and with the
first letter upper-cased). Do not edit main code, the doc or existing tests. If a word fails on merged code, park
with the word named — do not change the table.

### AUTO-20261204-8 — No photo and no key anywhere in the repository, fixtures text only
- status: todo
- size: S
- paths: `client/test/repo-no-photos.test.mjs`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/repo-no-photos.test.mjs`
- expect: green on the current tree; the test lists tracked files with `git ls-files -z` from the repository root and fails on: a photo extension (`.jpg .jpeg .heic .heif .webp .gif .bmp .tif .tiff .dng`, any case) anywhere; a `.png` outside `docs/backlog/reports/screens/` and `client/`; a file with a NUL byte under `domain/src/test/resources/` or `app/src/test/resources/`; a key-like string (the `KEY_PATTERNS` of `client/test/no-secrets.test.mjs`) in any tracked text file outside the excluded task texts; small unit cases on invented paths and contents show each problem is reported
- source: docs/backlog/proposals/2026-12-04-analyst.md#3
- added: 2026-12-04

Why: CLAUDE.md:34-36 says no key "in the client, in the repository, or in a fixture" and photos are "never committed … Fixtures are text", but the only check, `client/test/no-secrets.test.mjs:8-17`, walks `client/` alone (and knows only `.jpg .jpeg .heic`); a photo or key added to `domain/src/test/resources/`, `docs/` or `app/` passes `make test`

New test file only. Repository root: `resolve(fileURLToPath(new URL('../..', import.meta.url)))`; run
`execFileSync('git', ['ls-files', '-z'], { cwd: root })` and fail with a clear message if git is not there. Skip for
the key check only: this file, `client/test/no-secrets.test.mjs`, `docs/backlog/QUEUE.md`, `docs/backlog/intake-log.md`,
`docs/backlog/proposals/**`, `docs/backlog/tech-debt/**` (task texts quote the patterns) and binary files (a NUL
byte). Build the patterns so this file does not match itself (e.g. copy them from the other test as written there,
and skip self). Keep one pure `problems(path, bytes)` function and test it on invented inputs (`x/Photo.JPG`, a
fixture with a NUL byte, a text with a key-like line, a screenshot under `docs/backlog/reports/screens/` that is
allowed). Do not change `no-secrets.test.mjs` or any other file. If the tree fails on merged code, park with the
file named.

### AUTO-20261204-9 — Read the words the app shows as card values
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/card/RussianWords.java`, `app/src/test/java/wardrobe/app/ClientLabelsReadBackTest.java`, `DECISIONS.md`
- verify: `./gradlew :app:test --tests 'wardrobe.app.ClientLabelsReadBackTest' && ./gradlew :domain:test --tests 'wardrobe.domain.card.*'`
- expect: green; for every entry of `TYPE_LABEL`, `COLOUR_LABEL`, `PATTERN_LABEL`, `FABRIC_LABEL`, `SEASON_LABEL`, `FORMALITY_LABEL` in `client/src/labels.ts` except `UNKNOWN` and the one listed exception `PATTERN_LABEL.FLORAL` («в цветочек», kept unknown by AUTO-20261203-1), `CardParser.read("<key>: <label>")` gives that enum constant with no doubt for the key; `торжественная`, `торжественное`, `торжественные` → FORMAL too; the test failed before the change on «джинса» and «торжественный»; every existing card test stays green
- source: docs/backlog/proposals/2026-12-04-analyst.md#4
- added: 2026-12-04

Why: the Russian word for an enum value is written twice with different words: `client/src/labels.ts:57` shows DENIM as «джинса» and `:76` FORMAL as «торжественный», while `RussianWords.java:71` reads only «деним» and `:85` only «официальный» for them. A model asked in Russian, or a person copying the word the card screen shows, gets `fabric: UNKNOWN` and `formality: empty` for a value the app itself names that way

Decision (without Aika): `RussianWords` gains «джинса» → DENIM and «торжественный, торжественная, торжественное,
торжественные» → FORMAL; «в цветочек» stays unknown (AUTO-20261203-1 pins it); not taken: changing the client's
labels (an existing client test pins «джинса»), leaving the vocabularies apart; undo: remove the five entries and
the test. Add this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`, pointing at the WR-013
bullet it extends.

Add the five `Map.entry` lines in the Fabric and Formality blocks (`Map.ofEntries` refuses a duplicate key, so a
clash with another task's words fails loudly; if one does, park). New plain JUnit test in `app` (no Spring
context): read `../client/src/labels.ts` as `ClientFixtureStatusTest` reads the fixtures; for each of the six
`export const <NAME>: Record<…> = { … };` blocks take every `KEY: 'word'` line; map the table to its card key
(`type`, `colour`, `pattern`, `fabric`, `seasons`, `formality`) and enum class; assert as in `expect`. Assert at
least 40 labels were read. Do not edit client files or existing tests.

### AUTO-20261204-10 — Every `Pattern:` header names an ADR that exists
- status: todo
- size: S
- paths: `app/src/test/java/wardrobe/app/PatternHeaderTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.PatternHeaderTest'`
- expect: green on the current code (at least 3 headers found: `WholeRule`, `Combination`, `CombinationRule`); every Java file under `domain/src/main/java` and `app/src/main/java` whose Javadoc has a line `* Pattern: <name> — <why>` has `See docs/adr/NNNN-<slug>.md` within that comment and the file exists under `docs/adr/`; a second test method on an inline header without `See docs/adr/…` (and one naming `docs/adr/9999-none.md`) shows it is reported; the failure message names the class and the ADR path
- source: docs/backlog/proposals/2026-12-04-analyst.md#5
- added: 2026-12-04

Why: CLAUDE.md:21 "A class implementing a named pattern starts with `Pattern: <name> — <why>. See docs/adr/NNNN-….md`" is a rule a test can check (CLAUDE.md: what a test can check is checked there), but nothing checks it; `Combination.java:9-10` and `CombinationRule.java:6-7` carry the header over two lines, so a hand check by grep misses the ADR line

New test file only, plain JUnit: walk both source trees from `Path.of(System.getProperty("user.dir"))` (`src/main/java`
and `../domain/src/main/java`, normalised), read each `.java` file, for every `/** … */` block join its lines
(strip leading `*`), and where it contains `Pattern: ` require the regex `See (docs/adr/\d{4}-[a-z0-9-]+\.md)` in the
same block and `Files.exists(root.resolve(match))`. Keep the check in a static method so the second test can feed
it inline text. Do not edit main code or existing tests.

### AUTO-20261205-3 — Test that a 2xx body that fails to read becomes ApiError NETWORK (re-proposed)
- status: todo
- size: S
- paths: `client/test/api-http-body.test.mjs`, `DECISIONS.md`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/api-http-body.test.mjs && npx tsc --noEmit`
- expect: green; the new file has a test where the fake fetch returns a 200 `Response` whose body stream errors (`new ReadableStream({ start(c) { c.error(new Error('drop')) } })`) and expects an `ApiError` with status 0 and code `NETWORK`, and a test that a 200 body read in full but not JSON stays `BAD_JSON`; reverting the try/catch around `r.text()` in `http.ts` makes the first test fail; `DECISIONS.md` has the bullet
- source: docs/backlog/proposals/2026-12-05-analyst.md#1
- added: 2026-12-05

Why: `client/src/api/http.ts:71-77` (merged in #162 on 2026-12-05) ships the fix without a test; its PR body and the `DECISIONS.md` bullet of AUTO-20261201-11 say "the test comes as its own task", proposed in `docs/backlog/proposals/2026-12-02-summary.md:13`, but `intake-log.md` has no line for that title: the file was merged on 2026-12-04 (#158) and `.github/workflows/intake.yml:47` / `automerge.yml:75` read only yesterday's and today's dates

Decision (without Aika): the test of AUTO-20261201-11 comes as this task, re-proposed because the summary's proposal
was never taken in; not taken: leaving the fix untested; undo: delete the test file and the bullet. Add this as one
bullet to `DECISIONS.md` under `## Backlog run (December 2026)`, after the AUTO-20261201-11 bullet: "AUTO-20261201-11's
test came as a separate task (issue #155), re-proposed by the analyst of 2026-12-05 because the 2026-12-02 summary
proposal was merged too late for intake".

Read `client/src/api/http.ts` (`request`, `ApiError`) and `client/test/api-http.test.mjs` (how fetch is faked) first.
The branch `claude/auto-20261201-11` held a ready version of this test in commit `c758826`
(`git show c758826:client/test/api-http-body.test.mjs` if the commit is still reachable from
`origin/claude/auto-20261201-11`; otherwise write it). Keep it to the two cases in `expect`. Check the "fails without
the fix" part locally by reverting the try/catch, then restore it; do not commit any change to `http.ts`. Do not
change the existing test file. Change nothing else.

### AUTO-20261205-4 — Record why a proposal can miss the queue and why the executor waits on proposal PRs
- status: todo
- size: S
- paths: `DECISIONS.md`
- verify: `grep -c 'intake reads only yesterday' DECISIONS.md && grep -c 'count toward the executor' DECISIONS.md`
- expect: each grep prints at least 1; both bullets are under `## Backlog run (December 2026)`; no other file changes
- source: docs/backlog/proposals/2026-12-05-analyst.md#2
- added: 2026-12-05

Why: (a) intake reads only the proposal files dated yesterday and today (`.github/workflows/intake.yml:47`, `.github/workflows/automerge.yml:75`), so a proposals or summary PR merged two UTC days after its date is never taken in — it already happened to `proposals/2026-12-02-summary.md` (merged 2026-12-04 by #158), and proposal PRs now wait 15–28 hours (#158, #159, #161) instead of minutes (#151: 13 min); (b) `decide_executor` and `next` (`scripts/backlog/backlog.py:870-888`, `:991-995`) count every open `claude/` PR of a known kind, proposals and summary PRs included, against `MAX_OPEN_AGENT_PRS = 3` (`:43`): on 2026-12-05 `backlog.py next` prints `WIP-LIMIT: 3 agent PRs are open (claude/summary-2026-12-04, claude/proposals-analyst-2026-12-04, claude/auto-20261202-14)`, so no task is started while the day's proposal PRs wait; merged tasks fell from 21 on 2026-12-02 to 1 a day since 2026-12-04

Decision (without Aika): agents change nothing in the backlog rules (`scripts/backlog/`, `.github/workflows/` are
Aika's); the effect is written down, and the analyst run re-proposes any proposal whose title is missing from
`docs/backlog/intake-log.md`; not taken: widening intake's window or leaving proposal PRs out of the WIP count (both
protected; for Aika when back); undo: delete the two bullets.

Add two bullets to `DECISIONS.md` under `## Backlog run (December 2026)`:
1. "Analyst 2026-12-05: intake reads only yesterday's and today's proposal files (`intake.yml`, `automerge.yml`), so a
   proposals or summary PR merged two UTC days after its date is lost (2026-12-02 summary, issue #155's test); the
   analyst run re-proposes any title missing from `intake-log.md`. For Aika: read every date not yet taken, or the
   dates of proposal files added since the last intake. Undo: delete this bullet."
2. "Analyst 2026-12-05: proposals and summary PRs count toward the executor's limit of 3 open agent PRs
   (`decide_executor`, `next` in `backlog.py`), so while the day's proposal PRs wait for a sweep no task starts. For
   Aika: count only task branches. Undo: delete this bullet."
Keep the wording close to this, with the file and function names. Touch no other file.

### AUTO-20261205-5 — Every fit note the contract allows has Russian words on the avatar screen
- status: todo
- size: S
- paths: `client/test/fit-words.test.mjs`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/fit-words.test.mjs`
- expect: green on the current code; the test reads the `kind` and `part` enums of schema `FitNote` from `api/openapi.yaml` (at least 6 kinds and 5 parts); for every kind, with the parts the server sends it with (TOO_TIGHT/TOO_LOOSE: CHEST, WAIST, HIPS; SLEEVE_SHORT/SLEEVE_LONG: SLEEVE; LEG_SHORT/LEG_LONG: INSEAM), `noteText` gives a non-empty text with Cyrillic letters and no Latin letters; a kind written in the contract with no case in `noteText` fails with the kind named; the existing fallback case (`noteText({ kind: 'NEW', part: 'NECK' })` → `NEW NECK`) is not changed
- source: docs/backlog/proposals/2026-12-05-analyst.md#3
- added: 2026-12-05

Why: the server words nothing for the screen; the client puts each `FitNote` into Russian in `client/src/avatar/outfit.ts:55-71` (`noteText`, `GIRTH`) and falls back to the raw `KIND PART` for anything else. `client/test/why.test.mjs:34-50` pins every `WhyLine` code of the contract to a Russian sentence, but nothing pins `FitNote.kind`/`part` (`api/openapi.yaml:1028-1029`, the domain's `FitNote.Kind`/`Part`, `domain/src/main/java/wardrobe/domain/avatar/FitNote.java:8-26`): a kind added on the server (queued AUTO-20261202-9 and AUTO-20261204-5 touch the fit rules) or a girth part outside `GIRTH` would show «TOO_TIGHT SLEEVE» to Aika while every test stays green

New test file only, in the style of `client/test/why.test.mjs`: read `../../api/openapi.yaml` with `readFileSync`, take
the lines of `    FitNote:` up to the next schema (four-space indentation), and from them the `enum: [ … ]` of `kind` and of
`part`. Import `noteText` from `../src/avatar/outfit.ts`. Assert each kind of the contract is one of the six named in
`expect` (so a new kind fails with its name: it needs a Russian case before the server may send it), then the text
checks above (`/[а-яё]/i` present, `/[a-z]/i` absent). Also assert every part of the contract appears in at least one
of the kind→parts lists of `expect`. Do not change `outfit.ts`, `types.ts` or existing tests. If a check fails on
merged code, park with the kind and part named — do not weaken it.

### AUTO-20261205-6 — Answer container-rejected item ids with the contract's JSON Error, not Tomcat's HTML page
- status: todo
- size: S
- paths: `app/src/main/java/wardrobe/app/web/ApiErrors.java`, `app/src/main/resources/application.properties`, `app/src/test/java/wardrobe/app/RejectedPathApiTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.RejectedPathApiTest'`
- expect: green; `GET /items/%2F`, `/items/a%2Fb/history`, `/items/%5C`, `/items/%00`, `/items/%FF` answer 400 with a body valid against `Error` (code `BAD_REQUEST`); the new test failed before the fix (HTML body)
- source: issue#173#1
- added: 2026-12-05

Why: Tomcat refuses an encoded `/`, `\`, NUL or invalid UTF-8 in the path before Spring sees the request and answers `400` with an HTML page (`<h1>HTTP Status 400 – Bad Request</h1>`). The contract (`api/openapi.yaml`, every `/items/{id}…` path) promises an `Error` JSON body, so the client gets a body it cannot parse. Same behaviour on main for `/items/{id}/history` before WR-109; found by WR-109 review (deep), reviewer, 2026-12-06

Make the container's own 400 answer as `Error {code: BAD_REQUEST, message}`. One way: a Tomcat error page / `ErrorPageRegistrar` for 400 routed to a small error controller that writes `ErrorView`, or the Spring Boot `server.error` settings with a JSON `ErrorController`. Do not allow encoded slashes as ids (ids have no `/`). Test over real HTTP with `java.net.http.HttpClient` (it sends the raw encoded path) and validate the body against `#/components/schemas/Error`.

### AUTO-20261205-7 — Answer a query string with invalid percent-encoding with the contract's Error, not Spring Boot's default body
- status: todo
- size: S
- paths: `app/src/main/java/wardrobe/app/web/ApiErrors.java`, `app/src/main/resources/application.properties`, `app/src/test/java/wardrobe/app/RejectedQueryApiTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.RejectedQueryApiTest'`
- expect: green; `GET /items?q=%FF`, `/items?q=%ED%A0%80`, `/items?status=%FF` answer 400 with a body valid against `Error` (code `BAD_REQUEST`); the new test failed before the fix
- source: issue#180#1
- added: 2026-12-05
- priority: bug

Why: `api/openapi.yaml` (`GET /items`, 400) promises an `Error` body, but a query with invalid UTF-8 percent-encoding is rejected before the controller and answers Spring Boot's `{"timestamp","status","error","path"}` instead. Same on main for `?status=%FF`; found by WR-113 review (deep), reviewer, 2026-12-06

Send `GET /items?q=%FF` over real HTTP and see the default error body. Make the container/error path answer with
`ErrorView` (code `BAD_REQUEST`), probably together with AUTO-20261205-6, which does the same for rejected paths.
Do not change existing tests.

### AUTO-20261206-1 — A new item or collection id never takes a fixed route word such as `orphans`
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/Slugs.java`, `domain/src/test/java/wardrobe/domain/SlugsReservedTest.java`, `app/src/test/java/wardrobe/app/ReservedIdsContractTest.java`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.SlugsReservedTest' && ./gradlew :app:test --tests 'wardrobe.app.ReservedIdsContractTest'`
- expect: green; `Slugs.next("Orphans", Set.of())` is `orphans-2`; `Slugs.next("Белая рубашка", Set.of())` is still `belaya-rubashka`; the app test reads `api/openapi.yaml` and fails, naming the word, when a fixed path segment sits beside an `{id}` path of the same parent (today `/items/orphans` beside `/items/{id}`) and is not in `Slugs.RESERVED`
- source: docs/backlog/proposals/2026-12-06-analyst.md#1
- added: 2026-12-06
- priority: bug

Why: `app/src/main/java/wardrobe/app/web/ItemController.java:13` says "the fixed path `/items/orphans` wins over this one", and `api/openapi.yaml:34` and `:52` declare both; `Slugs.next` (`domain/src/main/java/wardrobe/domain/Slugs.java`) is the one id rule for new items (queued WR-116: `Slugs.next(name or "item", taken)`) and collections (WR-107), and nothing keeps it from giving an item named «Orphans» the id `orphans` — whose `GET /items/orphans` would answer the orphan list, never the item

Decision (without Aika): `Slugs` gets `public static final Set<String> RESERVED = Set.of("orphans")`, and `next`
treats every reserved word as taken (so the first free suffix is used); not taken: renaming the route (contract
change) or a check only in `AddItem`; undo: empty `RESERVED`. Add this bullet to `DECISIONS.md` under
`## Backlog run (December 2026)`.

Read `Slugs.java` and its existing test first; do not edit existing tests. In `next`, check `taken.contains(x) ||
RESERVED.contains(x)` for the base and for every candidate. New `SlugsReservedTest`: the two cases of `expect`, and
that `orphans-2` taken gives `orphans-3`. New `ReservedIdsContractTest` (plain JUnit, read `openapi.yaml` from the
test classpath as `ContractEnumsTest` does): collect the path keys (lines matching `^  /[^:]+:$`); for each parent
that has a child `/{…}` segment (e.g. `/items/{id}`), every literal sibling segment (`/items/orphans`) must be in
`Slugs.RESERVED`. Also assert every word of `RESERVED` is such a sibling today (no stale words). Change nothing else.

### AUTO-20261206-2 — Pin how an archived item looks to collections, status changes and trips
- status: todo
- size: S
- paths: `app/src/test/java/wardrobe/app/catalog/ArchiveConsumersTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.catalog.ArchiveConsumersTest'`
- expect: green on the current code; with a real `InMemoryItemCatalog`: an archived item is skipped by `CollectionBook.view` but kept in the stored collection and shown again, in its old place, after `restore`; `addItem` of an archived id throws `UnknownItem`; `removeItem` of it works; `ChangeStatus.change` of it throws `UnknownItem` and its status is the same after restore; an item archived while ON_TRIP makes `TripMoves.comeBack` of it plus a second trip item throw `UnknownItem` with nothing moved, and after restore both come back
- source: docs/backlog/proposals/2026-12-06-analyst.md#2
- added: 2026-12-06

Why: `DECISIONS.md` (WR-107: "an item that comes back reappears"; WR-108: archiving allowed in any status, status kept) promise cross-feature behaviour that no test checks: `domain/src/test/java/wardrobe/domain/collection/CollectionBookTest.java:205` uses a fake that removes items, not the real archive; `app/src/test/java/wardrobe/app/catalog/ArchiveCatalogTest.java` checks the catalogue alone. Queued WR-118/WR-120/WR-143 build REST and screens on this

New test file only. Read `InMemoryItemCatalog` (archive, restore), `CollectionBook`, `ChangeStatus` (the
one-argument constructor needs no history) and `TripMoves` first. Use a small in-test `CollectionStore` (a
`LinkedHashMap`; the domain test's `FakeCollectionStore` is not visible from `app`). Pick seed items by id from
`InMemoryItemCatalog` (read `SampleWardrobe`/`SEED` for ids and statuses; send two clean items on a trip with
`TripMoves.depart` first). Do not change main code; if a case fails on merged code, park with the case named.

### AUTO-20261206-3 — Collection names are compared in one Unicode form
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/collection/ItemCollection.java`, `domain/src/test/java/wardrobe/domain/collection/CollectionNameFormTest.java`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.collection.*'`
- expect: green; «Мой офис» written with a composed «й» (U+0439) and with «и» + U+0306 clash as `DuplicateCollectionName`; the stored name is NFC; a 40-letter name with decomposed «й»/«ё» is accepted (length counted after NFC); every existing collection test still passes
- source: docs/backlog/proposals/2026-12-06-analyst.md#3
- added: 2026-12-06

Why: `domain/src/main/java/wardrobe/domain/collection/ItemCollection.java:38-48` trims and lower-cases (`Locale.ROOT`) but does not normalise, so two names that look identical — iOS and pasted text often give decomposed «й», «ё» — do not clash, and the decomposed one counts more code points against `MAX_NAME`; the ids already ignore the difference (queued AUTO-20261201-10 for `Slugs`), the names would not

Decision (without Aika): `checkedName` normalises with `java.text.Normalizer.normalize(…, Form.NFC)` before
stripping and counting, so the stored name and the `nameKey` are NFC; not taken: leaving forms distinct; undo: drop
that line. Add this bullet to `DECISIONS.md` under `## Backlog run (December 2026)`, after the WR-107 bullets.
`java.text` is plain JDK (no I/O, no clock), allowed in `domain/`. New test file only; do not edit existing tests.

### AUTO-20261206-4 — Client: Russian titles for NOT_FOUND and METHOD_NOT_ALLOWED
- status: todo
- size: S
- paths: `client/src/errors.ts`, `client/test/errors-titles.test.mjs`, `DECISIONS.md`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/errors-titles.test.mjs && npx tsc --noEmit`
- expect: green; the new test reads the `Error.code` enum from `api/openapi.yaml` (`code: { type: string, enum: [ … ] }` inside `    Error:`) and checks every code has its own entry in `ERROR_TITLES` (not `FALLBACK_TITLE`), with Cyrillic letters; `NOT_FOUND` → «Здесь ничего нет», `METHOD_NOT_ALLOWED` → «Так сделать нельзя»
- source: docs/backlog/proposals/2026-12-06-analyst.md#4
- added: 2026-12-06
- depends: WR-112

Why: issue #179 (not taken by intake: no description). WR-111 (`api/openapi.yaml:1602`) added `NOT_FOUND` and `METHOD_NOT_ALLOWED` to `Error.code` while WR-112 (#176) was open; its `ERROR_TITLES` in `client/src/errors.ts` covers only the five older server codes, so these two show «Что-то пошло не так», though WR-112 asked for a title for every code of the contract

Decision (without Aika): titles «Здесь ничего нет» (NOT_FOUND) and «Так сделать нельзя» (METHOD_NOT_ALLOWED); not
taken: leaving the fallback; undo: delete the two entries. Add this bullet to `DECISIONS.md` under
`## Backlog run (December 2026)`. Add the two entries to `ERROR_TITLES` beside the other server codes; change nothing
else in `errors.ts`; write the new test file in the style of `client/test/why.test.mjs` (read the YAML with
`readFileSync`). Do not edit WR-112's own test file. If WR-112 is not merged yet when you start, stop: the task is
blocked by `depends`.

### AUTO-20261206-5 — Every error code the server sends is in the contract, and every contract code is sent
- status: todo
- size: S
- paths: `app/src/test/java/wardrobe/app/ErrorCodesContractTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.ErrorCodesContractTest'`
- expect: green on the current code; the test collects every code string used to build an `ErrorView` in `app/src/main/java/wardrobe/app/web/*.java` and compares the set with `Error.code` in `api/openapi.yaml` both ways; a failure names the code and the file
- source: docs/backlog/proposals/2026-12-06-analyst.md#5
- added: 2026-12-06

Why: error codes live as string constants in two classes (`ErrorView.java:11-16`, `SuggestionErrors.java:24`) and the contract's enum (`api/openapi.yaml:1602`); WR-111 added two codes and the client table of the open WR-112 already missed them (issue #179); queued WR-122 adds `INCOMPLETE_CARD` in a controller of its own. Queued AUTO-20261202-2 pins Java enums only, not these strings, and the schema validation of single answers in API tests only checks the answers each test happens to provoke

New plain JUnit test, no Spring context: read the source files under `app/src/main/java/wardrobe/app/web/` (path
relative to the `app` project dir, as other tests read files; check how `ArchitectureTest` or `ContractEnumsTest`
locate files) and take (a) values of `static final String NAME = "VALUE"` whose name equals the value, and (b)
literal first arguments of `new ErrorView("…"`. Read the `Error` schema's `code` enum from `openapi.yaml` on the
test classpath. Assert both directions. Do not edit main code or existing tests; if it fails on merged code, park
with the code named.

### AUTO-20261206-6 — Every HTTP method the contract uses passes the web build's CORS preflight
- status: todo
- size: S
- paths: `app/src/test/java/wardrobe/app/ContractCorsTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.ContractCorsTest'`
- expect: green on the current code; for each operation of `api/openapi.yaml` (path + method), a preflight `OPTIONS` with `Origin: http://localhost:8081`, `Access-Control-Request-Method: <METHOD>` and, for operations with a `requestBody`, `Access-Control-Request-Headers: content-type` is allowed (status 200 and `Access-Control-Allow-Origin` echoed); `{id}` placeholders are filled with `white-shirt`; a failure names the path and method
- source: docs/backlog/proposals/2026-12-06-analyst.md#6
- added: 2026-12-06

Why: `app/src/main/java/wardrobe/app/web/CorsConfig.java:14` lists the methods by hand (`GET, PUT, POST, DELETE`), and each feature checks only its own route (`StatusCorsTest`, `WearCorsTest`, `TripCorsTest`, `WriteCorsTest`, …); a later task adding a `PATCH` or a new route under another mapping would work in tests and on the phone but fail only in the Expo web build, where Aika checks screens

New test file only, real HTTP as `WriteCorsTest` does (copy its setup). Collect operations from the YAML: path keys
(`^  /[^:]+:$`) and the method keys under them (`^    (get|put|post|patch|delete):$`), noting `requestBody` inside
an operation. Do not change `CorsConfig` or existing tests; if a preflight is refused on merged code, park naming it.

### AUTO-20261206-7 — The word "unknown" in a card answer leaves the field unknown with a doubt
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/card/CardParser.java`, `domain/src/test/java/wardrobe/domain/card/CardParserUnknownWordTest.java`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.card.*'`
- expect: green; `CardParser.read("colour: unknown")` gives colour UNKNOWN **and** a doubt `colour`, raw `unknown`, UNREADABLE; the same for `pattern: Unknown` and `fabric: UNKNOWN`; `type: unknown`, `formality: unknown`, `seasons: unknown` give UNREADABLE doubts as before; `name: unknown` is still the name `unknown` (docs/cards.md allows it); `colour: white` is still WHITE with no doubt; every existing card test unchanged and green
- source: docs/backlog/proposals/2026-12-06-user.md#1
- added: 2026-12-06
- priority: bug

Why: the answer `type: top / colour: unknown / pattern: unknown / fabric: Unknown / seasons: winter / formality: casual / name: Tee` gave a draft with colour, pattern and fabric UNKNOWN and `doubts=[]`. `CardParser.read`'s Javadoc promises "for each field left unknown, a Doubt"; `CardParser.word` (`CardParser.java`, the loop over `getEnumConstants()`) matches the enum constant `UNKNOWN` by name, so the field is "read" as unknown and no reason is given. In the same answer `type: unknown` gives `UNREADABLE`. A person confirming the card sees three empty fields and no word why; `ConfirmCard` then refuses them (WR-015)

Decision (without Aika): in `CardParser.word`, skip a constant whose name is `UNKNOWN`, so the word falls through to
`RussianWords` and, unread there, gives `UNREADABLE` with the raw value; not taken: a new `Doubt.Why`, `MISSING`;
undo: drop the skip. Add this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`, pointing at
the WR-014 bullet it completes.

Read `CardParser.java`, `Doubt.java` and `CardParserDoubtsTest.java` first. Change only `word`: inside the loop,
`if (constant.name().equals("UNKNOWN")) continue;`. `ItemType` and `Formality` have no `UNKNOWN`, so nothing else
moves. Do not touch `ConfirmCard`, `Corrections` or any fixture. New test file only; run `make test`.

### AUTO-20261206-8 — One pair of quotes around a card value is not part of it
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/card/CardParser.java`, `domain/src/test/java/wardrobe/domain/card/CardParserQuotesTest.java`, `docs/cards.md`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.card.*'`
- expect: green; `name: "White tee"` → name `White tee`; `name: «Белая футболка»` → `Белая футболка`; `name: 'Navy jeans'`, `name: “Coat”`, `name: „Пальто“` likewise; `colour: "white"` → WHITE with no doubt; `seasons: "winter, spring"` → WINTER, SPRING; `name: Пальто "Осень"` keeps its quotes (they do not wrap the whole value); `name: "Осень" и "Зима"` is kept as written (a quote inside); `name: ""` → MISSING doubt; `name: "` (one quote) is kept as `"`; every existing card test unchanged and green
- source: docs/backlog/proposals/2026-12-06-user.md#2
- added: 2026-12-06

Why: `name: "White tee"` gave the name `"White tee"` with the quotes, and `name: «Белая футболка»` gave `«Белая футболка»` — a card shown forever with quote marks around its name. `colour: "white"` gave colour UNKNOWN, doubt raw `"white"` UNREADABLE, though the word is right. Models often quote a name. `CardParser.valuesByKey` keeps everything after the colon, trimmed

Decision (without Aika): after trimming a value, drop one pair of quotes that wraps the whole value — `"…"`, `'…'`,
`«…»`, `“…”`, `„…“` — only when the opening and closing marks are a pair and the inside has no further mark of that
pair; trim again. Not taken: removing quotes inside a value; leaving them. Undo: remove the helper. Add this as one
bullet to `DECISIONS.md` under `## Backlog run (December 2026)`, and one line to the list under «What real answers
look like around it» in `docs/cards.md` («a value in quotes, `name: "White tee"` — the quotes are dropped»).

Add a `private static String unquote(String value)` to `CardParser` and apply it to the value in `valuesByKey`
(after `strip()`), so the conflict check and the doubts see the unquoted text. If AUTO-20261203-2 has landed and
strips `*`/`_` at the ends of a value in the same place, unquote after that stripping. Change nothing else; fixtures
are append-only and none is needed. New test file only; run `make test`.

### AUTO-20261206-9 — Read «all seasons» and «демисезонный» as the seasons they name
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/card/CardParser.java`, `domain/src/main/java/wardrobe/domain/card/RussianWords.java`, `domain/src/test/java/wardrobe/domain/card/CardParserSeasonPhrasesTest.java`, `docs/cards.md`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.card.*'`
- expect: green; `seasons: all`, `All seasons`, `all-season`, `year-round`, `круглый год`, `все сезоны`, `всесезонный`, `всесезонная`, `всесезонное`, `всесезонные` each give WINTER, SPRING, SUMMER, AUTUMN with no doubt for `seasons`; `демисезонный`, `демисезонная`, `демисезонное`, `демисезонные` give SPRING, AUTUMN; `seasons: winter, all` and `зима и осень` stay unknown with an UNREADABLE doubt; `seasons: зима, весна` and every existing card test unchanged and green
- source: docs/backlog/proposals/2026-12-06-user.md#3
- added: 2026-12-06

Why: `seasons: all` → doubt `seasons: all UNREADABLE`; the same for `all seasons`, `круглый год`, `демисезонный`. A model looking at a cotton tee or a pair of jeans says exactly this, and «демисезонный» is the ordinary Russian label on a spring-and-autumn coat. Each time the person fills four seasons by hand for an answer that already said them; `CardParser.seasons` only splits on commas and reads each part as one season

Decision (without Aika): a whole-value phrase table for seasons, looked up before the comma split — English phrases
in `CardParser`, Russian in `RussianWords` (the one Russian file); not taken: leaving them unknown; new separators;
undo: remove the two phrase tables. Add this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`,
and the phrases as one sentence under the format table of `docs/cards.md`.

In `RussianWords`, add a second, separate `Map<String, Set<Season>>` (`SEASON_PHRASES`) and
`static Optional<Set<Season>> seasonPhrase(String value)`, normalised like `lookup` (trim, lower case, «ё» → «е»);
do not put sets into the existing `WORDS` map. In `CardParser.seasons`, first look up the whole value in the English
phrases (lower-cased, a small `private static final Map`) and then `RussianWords.seasonPhrase`; if found, return it;
otherwise split on commas exactly as today. A phrase never mixes with other words (`winter, all` stays unknown).
New test file only; run `make test`.

### AUTO-20261206-10 — Read Russian keys of a card answer
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/card/CardParser.java`, `domain/src/main/java/wardrobe/domain/card/RussianWords.java`, `domain/src/test/java/wardrobe/domain/card/CardParserRussianKeysTest.java`, `docs/cards.md`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.card.*'`
- expect: green; `тип: верх / цвет: белый / узор: однотонный / ткань: хлопок / сезоны: лето / формальность: повседневный / название: Футболка` gives TOP, WHITE, PLAIN, COTTON, SUMMER, CASUAL, `Футболка` and no doubt; `Цвет:` (capital) works; `рисунок` → pattern, `материал` → fabric, `сезон` → seasons; `цвет: белый` and `colour: black` in one answer → colour UNKNOWN, doubt key `colour`, raw `белый | black`, CONFLICTING; `стиль: деловой` is skipped (formality MISSING); doubts keep the English keys; every existing card test unchanged and green
- source: docs/backlog/proposals/2026-12-06-user.md#4
- added: 2026-12-06

Why: an answer written wholly in Russian — `тип: верх / цвет: белый / узор: однотонный / ткань: хлопок / сезоны: лето / формальность: повседневный / название: Футболка` — gave an empty card and seven `MISSING` doubts. MISSING says the answer has no line for the key (`Doubt.java`), which is untrue: every line was there. The values were all words the parser knows (`RussianWords`); only the keys were Russian, and `CardParser.valuesByKey` compares the key with the English `KEYS` set

Decision (without Aika): Russian keys `тип` → type, `цвет` → colour, `узор`, `рисунок` → pattern, `ткань`,
`материал` → fabric, `сезон`, `сезоны` → seasons, `формальность` → formality, `название` → name, lines collected
under the English key; not taken: `стиль` (ambiguous), `имя`; undo: remove the key table. Add this as one bullet to
`DECISIONS.md` under `## Backlog run (December 2026)` and one line to «What real answers look like around it» in
`docs/cards.md`.

In `RussianWords` add a separate `Map<String, String> KEYS` and `static Optional<String> key(String word)`
(normalised like `lookup`); keep `RussianWords` the only Russian table. In `valuesByKey`, after lower-casing the key,
map it through `RussianWords.key(...)` when it is not already an English key. If AUTO-20261203-3 has landed with a
`color` → `colour` alias in the same place, keep both: one normalising step, English aliases in `CardParser`,
Russian in `RussianWords`. New test file only; run `make test`.

### AUTO-20261206-11 — Read polyester, acrylic and nylon as synthetic fabric
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/card/CardParser.java`, `domain/src/main/java/wardrobe/domain/card/RussianWords.java`, `domain/src/test/java/wardrobe/domain/card/CardParserSyntheticTest.java`, `docs/cards.md`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.card.*'`
- expect: green; `fabric: polyester`, `Acrylic`, `nylon`, `полиэстер`, `акрил`, `нейлон` each give SYNTHETIC with no doubt; `fabric: viscose`, `вискоза`, `cotton, polyester`, `polyester blend` stay UNKNOWN with an UNREADABLE doubt; `fabric: synthetic` and `синтетика` still SYNTHETIC; every existing card test unchanged and green
- source: docs/backlog/proposals/2026-12-06-user.md#5
- added: 2026-12-06

Why: `fabric: polyester` → `fabric: полиэстер UNREADABLE`, the same for `nylon`. A label and a model name the fibre, not the class; polyester, acrylic and nylon are synthetic by definition (no guess), yet the person must pick «синтетика» by hand each time. Fabric matters to the weather check (`Fabric` weights), so an unknown fabric costs more than one field

Decision (without Aika): six exact words → `SYNTHETIC` (English in a small `private static final Map` in
`CardParser`, consulted by `word` for `Fabric` only; Russian in `RussianWords.WORDS`); not taken: viscose (semi-
synthetic), blends, elastane; undo: remove the six entries. Add this as one bullet to `DECISIONS.md` under
`## Backlog run (December 2026)` and one sentence under the format table of `docs/cards.md`.

Exact words only, as WR-013 says. If AUTO-20261203-3 has landed with an English word-alias map in `CardParser`, add
the three English words there instead of a new map. `Map.ofEntries` refuses a duplicate key: check none of the words
is already in `WORDS`. New test file only; run `make test`.

### AUTO-20261206-12 — Pin that a sleeve or inseam left out of a size gives no fit note, and record it for the size form
- status: todo
- size: S
- paths: `domain/src/test/java/wardrobe/domain/avatar/FitShortByDesignTest.java`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.avatar.FitShortByDesignTest'`
- expect: green on the current code; on `TestFigures.MEDIUM`: a TOP of chest 1000, waist 900, sleeve 200 gives `[SLEEVE_SHORT SLEEVE]`, the same TOP without a sleeve gives `[]`; a BOTTOM of waist 760, hips 1040, inseam 120 gives `[LEG_SHORT INSEAM]`, without the inseam `[]`; a DRESS of chest 1000, waist 800, hips 1060, sleeve 180 gives `[SLEEVE_SHORT SLEEVE]`, without the sleeve `[]`; `DECISIONS.md` has the bullet
- source: docs/backlog/proposals/2026-12-06-user.md#6
- added: 2026-12-06

Why: `POST /avatar/dress` with the client's invented figure answered the white tee (sleeve 200) `SLEEVE_SHORT`, the running shorts (inseam 120) `LEG_SHORT` and the short-sleeved red dress (sleeve 180) `SLEEVE_SHORT` — on the screen «рукав короче», «по длине коротко» (`client/src/avatar/outfit.ts:60-66`) for clothes that are short by design. `Fit` cannot tell a design from a misfit, and `FitTest.topLooksAtChestWaistAndSleeve` pins a 100 mm sleeve as `SLEEVE_SHORT`; the size a person enters is the only place to say it. No size form exists yet (version 1 sends none), so writing the rule now keeps the later form from asking a sleeve for a tee

Decision (without Aika): keep `Fit`; the size form, when it comes, leaves `sleeve` empty for short sleeves and
`inseam` empty for shorts, skirts and cropped legs (an absent field gives no note); not taken: a percent threshold in
`Fit` (breaks pinned `FitTest`), a new `FitNote` kind (contract); undo: delete the test and the bullet. Add this as
one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`, pointing at the WR-018 bullet on eases.

Read `Fit.java`, `GarmentSize.java`, `FitTest.java` and `TestFigures.java` first. Build sizes with
`GarmentSize.empty().withChest(…)…`. Change no production code; if a case fails on merged code (AUTO-20261202-9
changes the TOP/DRESS waist rule — then drop the waist from those sizes), park with the case named. New test file
only.

### AUTO-20261206-13 — Record that wearable is sent always but not required by the schema (WR-110)
- status: todo
- size: S
- paths: `DECISIONS.md`
- verify: `grep -c 'WR-110' DECISIONS.md`
- expect: at least 1; the new bullet under `## Backlog run (December 2026)` names `wearable`, `required`, `SuggestionContractTest` and issue #174
- source: docs/backlog/proposals/2026-12-06-summary.md#1
- added: 2026-12-06

Why: issue #174 parked WR-110: a required `wearable` makes `SuggestionContractTest > goodExamplesValidate()` fail (its `SHIRT` / `TROUSERS` Item examples have no `wearable`), and that file is an existing test agents may not change

Decision (without Aika): `wearable` is in the `Item` schema of `api/openapi.yaml` as an optional boolean that the
server always sends (`ItemView`, from `item.availableForOutfit()`); `WearableApiTest` pins that every item of
`GET /items` carries it, so the client may rely on it from this server. Not taken: adding
`app/src/test/java/wardrobe/app/SuggestionContractTest.java` to WR-110's paths, or a task that edits its examples —
both change an existing test, which agent PRs may not do. Undo: add `wearable` to `required` of `Item` and
`"wearable": true` to the `SHIRT` and `TROUSERS` examples of `SuggestionContractTest` in one commit (Aika's change).

Add exactly this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`, prefixed `WR-110 (issue
#174):`. Change nothing else.

### AUTO-20261207-1 — Name the packed items that go with none of the packed bottoms
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/trip/PackTrip.java`, `domain/src/main/java/wardrobe/domain/trip/PackingList.java`, `domain/src/test/java/wardrobe/domain/trip/PackTripAloneTest.java`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.trip.*' && ./gradlew :app:test --tests 'wardrobe.app.TripPlanApiTest'`
- expect: green; with a stub rule where only `t1` goes with the packed bottom, `alone()` lists the other packed tops (and any packed shoes or outerwear that go with no bottom) in slot order; with a rule where everything goes, `alone()` is empty; with no bottom packed, `alone()` is empty; `PackTripTest` and `TripPlanApiTest` unchanged and green
- source: docs/backlog/proposals/2026-12-07-user.md#1
- added: 2026-12-07

Why: `POST /trips/plan {"days":4,"minTemp":-15,"maxTemp":-5,"laundry":false}` on the sample wardrobe packs bottoms «Navy wool trousers» and «Grey wool trousers» (BUSINESS) and tops «Grey chunky knit sweater» and «Grey cotton hoodie» (CASUAL); `GET /items/sport-grey-cotton-hoodie/matches` says of each trouser «formality CASUAL and BUSINESS are 2 steps apart (at most 1)». The plan says nothing: a person packs two tops she cannot wear with anything in the bag. `PackTrip.goingWithFirst` (`PackTrip.java:68`) fills a slot with «the rest» silently.

Decision (without Aika): `PackingList` gains `List<Item> alone`; not taken: changing the packing order; undo: remove
the component. Add this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`.

`PackingList` gets a fourth component `List<Item> alone` (copied with `List.copyOf`). Its only constructor call is
`PackTrip.java:48`. In `PackTrip.pack`, after choosing, `alone` = the chosen TOP, SHOES and OUTERWEAR items (in that
slot order, each slot in its chosen order) for which `rule.judge(item, bottom).goes()` is false for **every** chosen
bottom; when no bottom was chosen, `alone` is empty. Judge only through the rule passed in (no formality or colour
here). Update the Javadoc of both classes. Do not touch `TripPlanController` or `api/openapi.yaml` (showing it over
REST needs a contract change, listed below). New test file built with `TripItems` and small stub rules as
`PackTripTest` does; do not edit `PackTripTest`.

### AUTO-20261207-2 — Keep the suitable items that are not clean with a short trip slot
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/trip/PackTrip.java`, `domain/src/main/java/wardrobe/domain/trip/PackingList.java`, `domain/src/test/java/wardrobe/domain/trip/PackTripWaitingTest.java`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.trip.*' && ./gradlew :app:test --tests 'wardrobe.app.TripPlanApiTest'`
- expect: green; a winter trip short of tops, with one all-year IN_WASH top and one summer-only IN_REPAIR top, has `waiting().get(TOP)` = only the IN_WASH one; a slot that is not short has no key; `PackTripTest` and `TripPlanApiTest` unchanged and green
- source: docs/backlog/proposals/2026-12-07-user.md#2
- added: 2026-12-07

Why: the same −15…−5 °C plan answers `{"type":"TOP","needed":4,"found":3,"message":"need 4 TOP for this trip, found 3 clean that suit it"}` while «Sky blue cotton shirt» (all four seasons) is in the wash. A person reads «not enough» when washing one shirt would do; the domain knows what is close and drops it.

Decision (without Aika): `PackingList` keeps the suitable-but-not-clean items of every short slot; not taken: a
longer `Shortage.message()` or a new `Shortage` component (pinned in `PackTripTest`), packing them (invariant 1);
undo: remove the component. Add this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`.

`PackingList` gets a component `Map<ItemType, List<Item>> waiting` (EnumMap copy, unmodifiable, lists copied): for
every slot that has a `Shortage`, the items of that type, in catalogue order, whose status is not CLEAN and whose
seasons would otherwise suit the trip — the same test `PackTrip.suitable` uses (OUTERWEAR against the coldest
seasons). Reuse it, do not copy it: split `suitable` so the season test is one private method used by both. Slots
without a shortage have no key. Do not change `Shortage`. If `PackingList` already has an `alone` component (the
proposal above), keep it and add this one after it. Do not touch `TripPlanController` or `api/openapi.yaml`. New test
file; do not edit `PackTripTest`.

### AUTO-20261207-3 — An outfit around an item in the wash names the item and says where it is
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/suggest/ItemNotClean.java`, `domain/src/main/java/wardrobe/domain/suggest/OutfitGenerator.java`, `domain/src/main/java/wardrobe/domain/suggest/Suggest.java`, `domain/src/test/java/wardrobe/domain/suggest/ItemNotCleanMessageTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.suggest.*' && ./gradlew :app:test --tests 'wardrobe.app.SuggestionsApiTest'`
- expect: green; the message for a shirt named «Sky blue cotton shirt» in IN_WASH is exactly `Sky blue cotton shirt is in the wash; outfits are built only from clean items` (IN_REPAIR → `is in repair`, ON_TRIP → `is away on a trip`); it contains neither the id nor an enum name; the old two-argument constructor still works
- source: docs/backlog/proposals/2026-12-07-user.md#3
- added: 2026-12-07

Why: `GET /items/office-blue-cotton-shirt/outfits` after putting the shirt in the wash answered `409 {"code":"ITEM_NOT_CLEAN","message":"item office-blue-cotton-shirt is IN_WASH, only a CLEAN item can be worn"}` — an id and two enum names where the trip departure for the same shirt says «Sky blue cotton shirt is IN_WASH: only clean items go on a trip». Text built in `ItemNotClean.java:13`.

Add a constructor `ItemNotClean(ItemId id, String name, ItemStatus status)` whose message is
`<name> is <where>; outfits are built only from clean items`, with `<where>` = `in the wash` / `in repair` / `away
on a trip` (the same words the queued `OutfitProblem.NotClean` task uses; if that task has landed and exposes those
words, reuse them instead of a second table). Keep the two-argument constructor (tests may call it). Call the new one
from `OutfitGenerator.java:41` and `Suggest.java:100` with `a.name()`. `id()` and `status()` unchanged. New test file.

### AUTO-20261207-4 — A single-valued query parameter given twice is a 400, not its first value
- status: todo
- size: S
- paths: `app/src/main/java/wardrobe/app/web/SingleQueryValues.java`, `app/src/test/java/wardrobe/app/RepeatedQueryApiTest.java`, `DECISIONS.md`
- verify: `./gradlew :app:test --tests 'wardrobe.app.RepeatedQueryApiTest' && ./gradlew :app:test --tests 'wardrobe.app.FilterApiTest' --tests 'wardrobe.app.SearchApiTest'`
- expect: green; over real HTTP `/weather/needs?celsius=20&celsius=-10`, `/items?status=CLEAN&status=IN_WASH`, `/items?q=navy&q=shirt`, `/outfits/suggestions?limit=1&limit=3` and `/stats/stuck?days=1&days=30` answer 400 with a body valid against `Error`, code `BAD_REQUEST`, `fields` = [that parameter]; `/items?type=TOP&type=DRESS`, `/items?colour=NAVY&colour=WHITE`, `/items?season=WINTER&season=SPRING` still answer 200; a second test method reads `api/openapi.yaml` and shows the repeatable set of `SingleQueryValues` equals the query parameters declared `type: array` there (today `type`, `colour`, `season` of `GET /items`)
- source: docs/backlog/proposals/2026-12-07-analyst.md#1
- added: 2026-12-07
- priority: bug

Why: `app/src/main/java/wardrobe/app/web/ItemsController.java:47-48` binds `status` and `q` as single `@RequestParam`s; Spring converts a repeated value to the target by taking the first element (enums, integers) or by joining with commas (strings). Probed on merged `main`: `GET /weather/needs?celsius=20&celsius=-10` → band `WARM` (the −10 is dropped), `GET /items?status=CLEAN&status=IN_WASH` → 4 clean items, `?status=IN_WASH&status=CLEAN` → 1 item; `?q=navy&q=shirt` → `[]`. A silent «the first one wins» is what `CardParser` forbids for card keys (`domain/src/main/java/wardrobe/domain/card/CardParser.java` javadoc, intent 01 invariant 5), and WR-113 (`DECISIONS.md`, WR-113 bullet) decided `status` stays single-valued without saying what a repeat does

Decision (without Aika): a query parameter that is not declared repeatable and arrives more than once is refused with
400 `BAD_REQUEST`, message `the parameter <name> must be given once`, `fields: [<name>]`, on every endpoint; not
taken: last value wins, first value wins (today's accident), making `status` repeatable (a contract change); undo:
delete `SingleQueryValues`. Add this bullet to `DECISIONS.md` under `## Backlog run (December 2026)`.

Read `ItemsController`, `StrictQuery` and `ErrorView` first. Write one new class `SingleQueryValues` in
`wardrobe.app.web`: a `@Configuration` implementing `WebMvcConfigurer` that adds a `HandlerInterceptor`, plus (in the
same file, e.g. a nested `@RestControllerAdvice` class or the same class annotated with both) an `@ExceptionHandler`
for its own exception building `new ErrorView(ErrorView.BAD_REQUEST, message, List.of(name))` with status 400.
Exceptions thrown in `preHandle` go through `@ExceptionHandler`s like controller exceptions. Count names of the
**query string only** (split `request.getQueryString()` on `&`; the name is before the first `=`; decode it with
`URLDecoder` in UTF-8; a name that fails to decode is skipped, so the percent-encoding path of open PR #183 /
AUTO-20261205-7 still answers it). `REPEATABLE`: a `Map<String, Set<String>>` from `"GET /items"` to `type`,
`colour`, `season`; any other name seen twice for that method and path → the 400. Do not touch `ApiErrors.java` (PR
#183 changes it), `ItemsController`, the contract, or existing tests. The contract test: collect query parameters
with `type: array` per path and method from `openapi.yaml` (test classpath, read as text as `ContractEnumsTest`
does) and compare with `REPEATABLE`. Validate error bodies against `#/components/schemas/Error` as
`StrictQueryApiTest` does.

### AUTO-20261207-5 — Search words find a name written with decomposed «й» or «ё»
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/ItemQuery.java`, `domain/src/test/java/wardrobe/domain/ItemQueryUnicodeTest.java`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.ItemQuery*'`
- expect: green; a name «Тёмно-синие брюки» written with «е» + U+0308 is found by `темно` and by `тёмно` (composed); a name «Мой серый свитер» with a composed «й» is found by the text `мой` written «и» + U+0306, and the reverse; `тмно` still finds nothing (no fuzzy match); every case of `ItemQueryTest` still passes untouched
- source: docs/backlog/proposals/2026-12-07-analyst.md#2
- added: 2026-12-07

Why: `domain/src/main/java/wardrobe/domain/ItemQuery.java:66-67` lower-cases and replaces the composed «ё» (U+0451) only; a decomposed «ё» stays «е» + U+0308 and a decomposed «й» stays «и» + U+0306, so `GET /items?q=темно` (WR-113, `api/openapi.yaml:54-57`: «ё» read as «е») misses a name pasted from iOS or a model answer in decomposed form, though the same text looks identical on screen. Ids (queued AUTO-20261201-10) and collection names (queued AUTO-20261206-3) already ignore the difference; the search would be the one place that does not

Decision (without Aika): `normalise` first applies `java.text.Normalizer.normalize(value, Normalizer.Form.NFC)`, then
lower-cases and reads «ё» as «е», on both the text and the name; not taken: leaving forms distinct; undo: drop the
`Normalizer` call. Add this bullet to `DECISIONS.md` under `## Backlog run (December 2026)`, after the WR-097 text
rule. `java.text` is plain JDK (no I/O, no clock), allowed in `domain/`. Build the decomposed strings with explicit
`̆` / `̈` escapes in the test so they survive editors. New test file only; do not edit `ItemQueryTest` or
`QueryItems`.

### AUTO-20261207-6 — Client: ask the server for a filtered item list
- status: todo
- size: S
- paths: `client/src/api/items.ts`, `client/test/items-query.test.mjs`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/items-query.test.mjs && npx tsc --noEmit`
- expect: green; `listItems(base, fetch)` still calls `GET /items` with no query; `listItems(base, fetch, { types: ['TOP', 'DRESS'], seasons: ['WINTER'], q: 'тёмно синие' })` calls `/items?type=TOP&type=DRESS&season=WINTER&q=…` (each value its own repeated parameter, never joined with commas; `q` URL-encoded so the server decodes it back to the same text); empty arrays and a blank `q` add no parameter; `status` is sent once when given; the answer is read by `parseItems` as before
- source: docs/backlog/proposals/2026-12-07-analyst.md#3
- added: 2026-12-07
- depends: WR-113

Why: WR-113 (`api/openapi.yaml:9-58`) made the server decide what a filter means (`ItemQuery`, WR-097: «the rule of what a filter means lives here once»), but `client/src/api/items.ts:6` can only ask for every item, so a search screen (mockup «Шкаф», WR-097's stated reason) would have to filter in the client — the re-implementation CLAUDE.md forbids («the client shows the answer and never re-implements it»); WR-113's decision (`DECISIONS.md`, WR-113 bullet) makes `?type=TOP,DRESS` a 400, so a client that joins with commas would fail

Add to `client/src/api/items.ts` an exported type `ItemFilter = { status?: string; types?: string[]; colours?:
string[]; seasons?: string[]; q?: string }` and an optional last parameter `filter?: ItemFilter` of `listItems`,
after `fetchFn` (which stays second, defaulting to `fetch`), so existing callers `(base)` and `(base, fetchFn)` are
unchanged. Build the query with
`URLSearchParams.append` once per value, in the order status, type, colour, season, q; skip empty arrays and a `q`
that is blank after trimming (send `q` as given otherwise — trimming and word splitting are the server's). No
validation of the enum words in the client (the server answers 400; the caller shows it with `errorText`). New test
file with a fake `fetch` recording the URL (copy the `fakeFetch` of `client/test/api.test.mjs`); decode the recorded
URL with `new URL(...).searchParams.getAll(...)` to check values. Do not edit existing tests or screens.

### AUTO-20261207-7 — The contract's `q` length is the controller's `MAX_TEXT`
- status: todo
- size: S
- paths: `app/src/test/java/wardrobe/app/ContractTextLimitTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.ContractTextLimitTest'`
- expect: green on the current code; the test reads the `maxLength` of the `q` parameter of `GET /items` from `api/openapi.yaml` and asserts it equals `ItemsController.MAX_TEXT` (referenced by name, not as `100`); a second method feeds the extractor a small inline YAML with `maxLength: 50` and shows the mismatch is reported with the line
- source: docs/backlog/proposals/2026-12-07-analyst.md#4
- added: 2026-12-07

Why: WR-113 wrote the limit twice — `api/openapi.yaml:58` (`maxLength: 100`) and `app/src/main/java/wardrobe/app/web/ItemsController.java:38` (`MAX_TEXT = 100`) — and nothing compares them; queued AUTO-20261202-3 («numeric bounds are the domain's constants») lists its places by hand and predates this one. A change to one side alone makes the server refuse what the contract allows, while `SearchApiTest` (which sends 101 «ё») stays green if both sides move or only the test's own literal does

New plain JUnit test (no Spring context) in package `wardrobe.app` — `MAX_TEXT` is package-private in
`wardrobe.app.web`, so read it by reflection (`ItemsController.class.getDeclaredField("MAX_TEXT")`, `setAccessible`)
rather than changing main code. Find the `q` parameter block under `  /items:` → `    get:` → `parameters` and take
its `maxLength:`. Do not edit main code, the contract or existing tests; if the values differ on merged code, park
with both named.

### AUTO-20261207-8 — An error answer to a request that does not accept JSON is its 4xx, not a 500
- status: todo
- size: S
- paths: `app/src/main/java/wardrobe/app/web/ApiErrors.java`, `app/src/test/java/wardrobe/app/NonJsonAcceptApiTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.NonJsonAcceptApiTest'`
- expect: green; over real HTTP with `Accept: text/plain`, `GET /items/nope` answers 404 and `GET /weather/needs?celsius=999999` answers 400 (status kept, as `GET /weather/needs?celsius=abc` already does), never 500; the new test failed before the fix
- source: issue#193#1
- added: 2026-12-07
- priority: bug

Why: `app/src/main/java/wardrobe/app/web/ApiErrors.java` (and the other `*Errors` advices) return `ErrorView` as JSON only; when the request's `Accept` excludes JSON, writing it throws `HttpMediaTypeNotAcceptableException` inside the `@ExceptionHandler` ("Failure in @ExceptionHandler" in the log) and the client gets a 500 instead of the 4xx. Probed on `make dev PORT=8091`: `curl -H 'Accept: text/plain' /items/nope` → 500, `/weather/needs?celsius=999999` → 500, `/items?q=a&q=b` (PR #190) → 500. Found by AUTO-20261207-4, reviewer (dim=deep), 2026-12-08

Decide in one place (e.g. an advice handling `HttpMediaTypeNotAcceptableException` raised while writing an error, or always writing `ErrorView` as `application/json` regardless of `Accept`) that an error keeps its status; record the choice in `DECISIONS.md`. Do not change the `Error` schema.

### AUTO-20261207-9 — Name the right body in the 400 for an unreadable body on /cards/parse and /items
- status: todo
- size: S
- paths: `app/src/main/java/wardrobe/app/web/ApiErrors.java`, `app/src/test/java/wardrobe/app/UnreadableBodyMessageTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.UnreadableBodyMessageTest'`
- expect: green; the new test failed before the fix: `POST /cards/parse` with body `[]` (or `null`, or `{"answer":{}}`) answers 400 `Error` whose message names `answer`, not `status`/`IN_WASH`; the `/avatar/`, `/outfits/` and status messages are unchanged
- source: issue#194#1
- added: 2026-12-07
- priority: bug

Why: `app/src/main/java/wardrobe/app/web/ApiErrors.java` (`unreadable`) — every path except `/avatar/` and `/outfits/` falls through to "the body must be JSON like {"status": "IN_WASH"} with one of CLEAN, IN_WASH, IN_REPAIR, ON_TRIP". `curl -X POST -H 'Content-Type: application/json' --data '[]' localhost:8080/cards/parse` answers that status message, which tells whoever pasted a model answer to send a status. Found by WR-115, reviewer (dim=deep), 2026-12-08

In `ApiErrors.unreadable`, add a branch for `/cards/` with a message like `the body must be JSON like {"answer": "type: top\ncolour: blue\n…"}`. Check which other POST/PUT bodies (for example `POST /items`) reach the status fallback, and give each its own example, or keep the status example only for the status path. Pin the messages with a real-HTTP test.

### AUTO-20261208-1 — Refuse a query parameter the route does not declare
- status: todo
- size: S
- paths: `app/src/main/java/wardrobe/app/web/KnownQueryParameters.java`, `app/src/test/java/wardrobe/app/UnknownQueryApiTest.java`, `DECISIONS.md`
- verify: `./gradlew :app:test --tests 'wardrobe.app.UnknownQueryApiTest' --tests 'wardrobe.app.FilterApiTest' --tests 'wardrobe.app.SearchApiTest' --tests 'wardrobe.app.RepeatedQueryApiTest' --tests 'wardrobe.app.RejectedQueryApiTest'`
- expect: green; over real HTTP `GET /items?colur=NAVY`, `GET /stats/stuck?day=1` and `GET /occasions?foo=1` answer 400 with a body valid against `Error`, code `BAD_REQUEST`, `fields` = [that name]; `GET /occasions?x=%FF` answers 400 `Error` (today 200: a route that reads no parameter never triggers the container's decoding, the doubt left in PR #183); `GET /items?status=CLEAN&type=TOP&type=DRESS&colour=NAVY&season=WINTER&q=shirt`, `GET /weather/needs?celsius=5&rain=true&snow=false`, `GET /stats/stuck?status=IN_WASH&days=3&asOf=2026-12-01` and `GET /items` answer 200; a CORS preflight `OPTIONS /items?foo=1` is not refused; the new test failed before the change
- source: docs/backlog/proposals/2026-12-08-analyst.md#1
- added: 2026-12-08
- depends: AUTO-20261207-4

Why: `app/src/main/java/wardrobe/app/web/ItemsController.java:47-49` and `StuckController.java:44-45` bind named parameters and Spring drops every other name without a word, so `GET /items?colur=NAVY` returns the whole wardrobe as if filtered; intent 01 invariant 2 and AUTO-20261130-2 (unknown JSON fields refused) choose «rejected, not ignored»; `RejectedQueryApiTest` / PR #183 commit message: «an endpoint that never reads a query parameter … simply ignores a badly encoded query»

Decision (without Aika): a query parameter name the route does not declare is refused with 400 `BAD_REQUEST`, message
`the parameter <name> is not known here; known: <names, comma-separated, or none>`, `fields: [<name>]`; not taken:
ignoring it (today); undo: delete `KnownQueryParameters`. Add this bullet to `DECISIONS.md` under
`## Backlog run (December 2026)`.

Read `SingleQueryValues` (AUTO-20261207-4) first and copy its shape: one new `@Configuration` class
`KnownQueryParameters` in `wardrobe.app.web` implementing `WebMvcConfigurer`, adding a `HandlerInterceptor`, plus an
`@ExceptionHandler` for its own exception building `ErrorView(ErrorView.BAD_REQUEST, message, List.of(name))`. In
`preHandle`: skip unless `request.getDispatcherType() == REQUEST`, `handler instanceof HandlerMethod` and the bean
type's package is `wardrobe.app.web` (so preflight and `/error` pass). For a `GET` first call
`request.getParameterMap()`: an invalid percent-encoding throws Tomcat's `InvalidParameterException`, which
`ApiErrors` (PR #183) already answers 400 — do not catch it. The known names of a handler: for every method parameter
annotated `@RequestParam` whose type is not a `Map`, the annotation's `name()`/`value()` or else
`MethodParameter.getParameterName()`; plus `SingleQueryValues.REPEATABLE.get("<METHOD> <best matching pattern>")`
(for `GET /items`: `type`, `colour`, `season`, read through its `MultiValueMap`) — reuse that map, do not write the
three names again. Make the name collection a package-visible static method `known(HandlerMethod, String key)` (the
next proposal calls it). Names come from the query string only (split `getQueryString()` on `&`, the name before the
first `=`, URL-decoded in UTF-8; an empty name is skipped). Do not touch `ItemsController`, `ApiErrors`,
`SingleQueryValues`, the contract or existing tests; if an existing API test sends an undeclared parameter and goes
red, park with its name rather than changing it.

### AUTO-20261208-2 — Every route's query parameters are the contract's, name for name
- status: todo
- size: S
- paths: `app/src/test/java/wardrobe/app/QueryNamesContractTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.QueryNamesContractTest'`
- expect: green on merged code; for every handler method of `RequestMappingHandlerMapping` in `wardrobe.app.web`, the set `KnownQueryParameters.known(...)` equals the `in: query` parameter names `api/openapi.yaml` declares for that path and method (`$ref: '#/components/parameters/…'` resolved); a mismatch fails naming the route and the extra or missing names; a second method shows the comparison reports `GET /x: contract has [a], server has [a, b]` for a small inline case
- source: docs/backlog/proposals/2026-12-08-analyst.md#2
- added: 2026-12-08
- depends: AUTO-20261207-4

Why: once undeclared names are refused (proposal above), a parameter the contract declares but a controller spells differently is a 400 for every client built from the contract; today parameter names are written twice by hand — e.g. `limit`, `occasion`, `celsius`, `rain`, `snow` in `SuggestionsController.java:38-54` and as `components/parameters` in `api/openapi.yaml:866-890` — and queued AUTO-20261201-4 compares routes only, AUTO-20261203-10 defaults only

New `@SpringBootTest` (no web server needed) reading `api/openapi.yaml` from the test classpath with Jackson's
`YAMLFactory` (on the test classpath through `json-schema-validator`), as a tree: for each path and method, collect
`parameters` (path-level and operation-level) with `in: query`, following a `$ref` to `components.parameters`. From
the `RequestMappingHandlerMapping` bean, for every handler whose bean type is in `wardrobe.app.web`, take each pattern
and HTTP method and call `KnownQueryParameters.known` if that class (the proposal above) is on `main`; if it is not
yet, compute the same set in the test: `@RequestParam` names of non-`Map` parameters (annotation name, else
`MethodParameter.getParameterName()`) plus `SingleQueryValues.REPEATABLE` for the route. Compare as sets. Test file only; if a route differs on merged
code, park naming it.

### AUTO-20261208-3 — The global 400 for a mistyped query value names that parameter's own values
- status: todo
- size: S
- paths: `app/src/main/java/wardrobe/app/web/ApiErrors.java`, `app/src/main/java/wardrobe/app/web/StatusController.java`, `app/src/main/java/wardrobe/app/web/StuckController.java`, `app/src/test/java/wardrobe/app/TypeMismatchMessageTest.java`, `DECISIONS.md`
- verify: `./gradlew :app:test --tests 'wardrobe.app.TypeMismatchMessageTest' --tests 'wardrobe.app.StatusApiTest' --tests 'wardrobe.app.StuckApiTest' --tests 'wardrobe.app.BadInputApiTest'`
- expect: green; a probe controller defined in the test only, with `@RequestParam Occasion occasion` and `@RequestParam int n` and no advice of its own, answers `?occasion=PARTY` with 400 `Error` message `the parameter occasion must be one of <Occasion names>` and `?n=x` with `the parameter n is not valid`, both with `fields` = [the name]; neither message contains `IN_WASH`; every status message (`StatusController`, `StuckController`, the status fallback of `ApiErrors.unreadable`) is byte-for-byte the text it is today, now built from `ItemStatus.values()`
- source: docs/backlog/proposals/2026-12-08-analyst.md#3
- added: 2026-12-08

Why: `app/src/main/java/wardrobe/app/web/ApiErrors.java:75-80` answers every `MethodArgumentTypeMismatchException` not caught by a controller's own advice with «must be one of CLEAN, IN_WASH, IN_REPAIR, ON_TRIP» — written when only `/items?status` reached it; WR-113 moved that case into `ItemsController.java:69`, so today no route reaches it and the next typed `@RequestParam`/`@PathVariable` without its own advice will tell the client to send a status. The four names are also typed by hand at `ApiErrors.java:66`, `StatusController.java:34` and `StuckController.java:61` (CLAUDE.md: one rule lives in one place)

Decision (without Aika): `ApiErrors.badParameter` builds its message from `e.getRequiredType()` — an enum lists its
constants in declaration order, anything else is `is not valid` — and adds `fields: [e.getName()]`; not taken:
leaving the status list; undo: restore the literal. Add this bullet to `DECISIONS.md` under
`## Backlog run (December 2026)`.

Add one package-visible helper (e.g. `static String names(Class<? extends Enum<?>>)` in `ApiErrors`, joining with
`", "`) and use it for all four messages; the status texts must come out identical (enum order is CLEAN, IN_WASH,
IN_REPAIR, ON_TRIP). The probe controller: a `@RestController` nested static class in the test, mapped under
`/test-probe/…`, added with `@Import`; real HTTP (`RANDOM_PORT`), bodies validated against
`#/components/schemas/Error` as `StrictQueryApiTest` does. Do not touch `ItemsController`, `WeatherErrors`,
`TodayErrors`, `SuggestionErrors` or existing tests. If AUTO-20261207-8 or -9 changed `ApiErrors` first, keep their
changes.

### AUTO-20261208-4 — No Russian card word reads as an `UNKNOWN` constant
- status: todo
- size: S
- paths: `domain/src/test/java/wardrobe/domain/card/RussianWordsNoUnknownTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.card.RussianWordsNoUnknownTest'`
- expect: green on merged code; the test reads every value of `RussianWords`' word table and asserts none is a constant named `UNKNOWN`, failing with the word if one is; a second method shows `CardParser.read("colour: неизвестный")` gives colour `UNKNOWN` with an `UNREADABLE` doubt, raw `неизвестный`
- source: docs/backlog/proposals/2026-12-08-analyst.md#4
- added: 2026-12-08

Why: AUTO-20261206-7 (`domain/src/main/java/wardrobe/domain/card/CardParser.java:119-121`) skips `UNKNOWN` only on the English path of `word`; the Russian path returns whatever `RussianWords.lookup` (`RussianWords.java:151`) finds, and the table is Aika's to extend (`RussianWords.java:17`), so an entry «неизвестный» → `Colour.UNKNOWN` would bring back a field left unknown with no doubt — the hole the task closed (intent 01, invariant 5; `CardParser.read` Javadoc: «for each field left unknown, a Doubt»)

Test only. `WORDS` is private: read it by reflection in the same package (`RussianWords.class.getDeclaredField("WORDS")`,
`setAccessible(true)`), iterate its values as `Enum<?>` and check `name()`. Do not change main code or existing
tests; if the table already has such an entry, park naming it.

### AUTO-20261208-5 — Read the garment words a model uses for ordinary items
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/card/RussianWords.java`, `domain/src/test/java/wardrobe/domain/card/CardParserMoreGarmentsTest.java`, `docs/cards.md`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.card.*'`
- expect: green; `CardParser.read("type: <word>")` gives the type below with no doubt for `type`, for every added word; `type: black leather loafers` → SHOES and `type: running jacket` → OUTERWEAR (last word, as today); `type: jumpsuit`, `type: костюм`, `type: vest` stay unknown with an UNREADABLE doubt; every existing card test, including the «Garment words» table test, unchanged and green
- source: docs/backlog/proposals/2026-12-08-user.md#1
- added: 2026-12-08

Why: `CardParser.read("type: loafers")` → `type=Optional.empty`, doubt `type: loafers UNREADABLE`; the same for `heels`, `trainers`, `blazer`, `leggings`, `joggers`, `puffer`, `parka`, `tote`, `clutch`, `cap`, `gloves`, `beanie`, and in Russian «лоферы», «кеды», «леггинсы», «пиджак», «жакет», «блейзер», «топ», «водолазка», «пуховик», «шуба», «кепка», «клатч», «перчатки». Half of these name items of the sample wardrobe itself (`office-black-loafers`, `evening-black-heels`, `weekend-black-puffer`, `sport-black-leggings`, `sport-navy-joggers`, `office-grey-checked-blazer`, `evening-pink-silk-clutch`, `weekend-orange-tote`, `sport-grey-knit-beanie`). The «Garment words» table of `docs/cards.md` stops at shirt/trousers/coat/boots/bag, so a person photographing their shoes gets a card without a type most mornings

Decision (without Aika): add the words below to the garment words; a blazer, «пиджак», «жакет», «блейзер» are
OUTERWEAR, as the sample wardrobe files `office-grey-checked-blazer`; not taken: leaving them unknown; blazer as TOP;
undo: remove the added entries and table cells. Add this as one bullet to `DECISIONS.md` under
`## Backlog run (December 2026)`, pointing at the WR-114 bullet it extends.

Read `docs/cards.md` «Garment words» and the garment block of `RussianWords.WORDS` first. Add, exact words only
(lower case; «ё» is read as «е» by the lookup): TOP (`top` is already the enum word) — `tops`,
`tee`, `tees`, `turtleneck`, `turtlenecks`, `топ`, `топы`, `водолазка`, `водолазки`; BOTTOM — `leggings`,
`joggers`, `леггинсы`, `лосины`; OUTERWEAR — `blazer`, `blazers`, `puffer`, `puffers`, `parka`, `parkas`,
`пиджак`, `пиджаки`, `жакет`, `жакеты`, `блейзер`, `блейзеры`, `пуховик`, `пуховики`, `шуба`, `шубы`;
SHOES — `trainers`, `heel`, `heels`, `loafer`, `loafers`, `лоферы`, `кеды`; ACCESSORY — `tote`, `totes`, `clutch`,
`clutches`, `cap`, `caps`, `beanie`, `beanies`, `glove`, `gloves`, `клатч`, `клатчи`, `кепка`, `кепки`,
`перчатки`. Do not add `vest` (an undershirt or a sleeveless jacket) or anything in `AMBIGUOUS`. `Map.ofEntries`
refuses a duplicate key, so a word already present fails at start-up — check first. Add the same words to the
matching rows of the «Garment words» table in `docs/cards.md`, so the table and the parser stay one list. New test
file only, one parameterised test over the added words and the three unknown ones above. Run `make test`.

### AUTO-20261208-6 — Read the pattern nouns a model uses: stripes, solid, plaid, polka dot
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/card/RussianWords.java`, `domain/src/test/java/wardrobe/domain/card/CardParserPatternNounsTest.java`, `docs/cards.md`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.card.*'`
- expect: green; `pattern: stripes`, `stripe` → STRIPED; `solid` → PLAIN; `plaid`, `check`, `checks`, `checkered`, `chequered` → CHECKED; `polka dot`, `polka dots`, `dots` → DOTTED; `print` and «принт» → PRINTED; each with no doubt for `pattern`; `pattern: small checks`, `pattern: floral print`, `pattern: полоски` stay UNKNOWN with an UNREADABLE doubt; every existing card test unchanged and green
- source: docs/backlog/proposals/2026-12-08-user.md#2
- added: 2026-12-08

Why: `CardParser.read("pattern: stripes")` → `pattern=UNKNOWN`, doubt `pattern: stripes UNREADABLE`; the same for `solid` (how a model most often says «plain»), `plaid`, `polka dot`, `checks`, `print`. The Russian phrases are read (`в полоску` → STRIPED, `в горошек` → DOTTED, `с принтом` → PRINTED, `RussianWords.java:114-118`) but the English nouns, which a model writes more often than the adjective the format asks for (`docs/cards.md`: `plain, striped, checked, floral, dotted, printed`), are not. Not a guess: each word names exactly one pattern of the list

Decision (without Aika): read these whole values as the pattern they name, beside the English garment words in
`RussianWords` (the one word table, WR-114); not taken: leaving them unknown; closest-word matching; undo: remove the
entries. Add this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)` and one sentence under
«What real answers look like around it» in `docs/cards.md`.

Whole values only: no last-word rule for patterns (that rule is for `type` only, AUTO-20261204-6), so `floral print`
and `small checks` stay unknown. Do not add «полоски» or «в цветочек»: AUTO-20261203-1 keeps them unknown. New test
file only; run `make test`.

### AUTO-20261208-7 — A why line about two patterns says when one pattern is not known
- status: todo
- size: S
- paths: `client/src/why.ts`, `client/test/why-unknown-pattern.test.mjs`, `DECISIONS.md`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/why.test.mjs test/why-unknown-pattern.test.mjs && npx tsc --noEmit`
- expect: green; for a line `TWO_PATTERNS` with items `dress` (pattern UNKNOWN, name «Синее платье») and `scarf` (PRINTED, «Шарф») the text is `Синее платье и Шарф: у вещи «Синее платье» не указан узор, поручиться нельзя`; both UNKNOWN → `…: у обеих вещей не указан узор, поручиться нельзя`; when neither known item is UNKNOWN, or the client knows neither item, the text is today's; the mark stays the server's `goes`; `why.test.mjs` unchanged and green
- source: docs/backlog/proposals/2026-12-08-user.md#3
- added: 2026-12-08

Why: `POST /outfits/check` with `evening-navy-long-dress` (pattern UNKNOWN in the sample wardrobe) and `evening-yellow-silk-scarf` (PRINTED) answers PATTERN ✗ `TWO_PATTERNS`, reason «two patterns: unknown pattern of item evening-navy-long-dress and PRINTED». The client's template (`client/src/why.ts`, `TWO_PATTERNS`) words it «Navy long dress (узор не указан) и Gold printed silk scarf (принт) — два узора спорят». The dress may well be plain: nobody saw two patterns. A person reads «два узора спорят», looks at a plain-looking dress and stops trusting the check. The server's rule is right (an unknown pattern is never vouched for, intent 01 invariant 5); only the words claim more than it knows

Decision (without Aika): when an item of a `TWO_PATTERNS` line has pattern `UNKNOWN` in the client, say the pattern
is not known and name that item, as AUTO-20261204-4 does for colour; not taken: today's text; undo: the old template.
Add this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`.

The verdict stays the server's: the client only reads `items[i]?.pattern === 'UNKNOWN'` to pick the words, as the
template already reads the pattern label. If AUTO-20261204-4 has merged, reuse its helper for «у вещи … / у обеих
вещей» rather than writing a second one. New test file only; `why.test.mjs` stays untouched.

### AUTO-20261208-8 — One trailing full stop on a card value is not part of it
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/card/CardParser.java`, `domain/src/test/java/wardrobe/domain/card/CardParserFullStopTest.java`, `docs/cards.md`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.card.*'`
- expect: green; the answer `type: top.` / `colour: white.` / `pattern: plain.` / `fabric: linen.` / `seasons: spring, summer.` / `formality: casual.` / `name: Linen shirt.` gives TOP, WHITE, PLAIN, LINEN, SPRING+SUMMER, CASUAL with no doubts and the name `Linen shirt.` as written; `colour: white..`, `colour: .`, `colour: white!` stay unknown with an UNREADABLE doubt; every existing card test unchanged and green
- source: docs/backlog/proposals/2026-12-08-user.md#4
- added: 2026-12-08

Why: that answer, a model writing each line as a sentence, gave `type=Optional.empty, colour=UNKNOWN, pattern=UNKNOWN, fabric=UNKNOWN, seasons=[], formality=Optional.empty` with six `UNREADABLE` doubts (`top.`, `white.` …) — a whole card lost to a full stop. The doubt shows `white.`, and a person would not see why «white.» is not white

Decision (without Aika): strip exactly one trailing `.` (after trimming) from a value before it is read, for every
key except `name` (free text, kept as written, `docs/cards.md`); not taken: leaving the card unknown; stripping any
punctuation (`!`, `?` stay doubts — a `?` is the model's own doubt); undo: remove the strip. Add this as one bullet to
`DECISIONS.md` under `## Backlog run (December 2026)` and one sentence under «What real answers look like around it»
in `docs/cards.md`.

Do it in one place, where a key's value is taken before the reader is applied (`CardParser.field`), keeping the raw
value of a doubt as written. For `seasons`, strip the whole value once (`spring, summer.`), not each part. New test
file only; run `make test`.

### AUTO-20261209-1 — Test that a 2xx body that fails to read becomes ApiError NETWORK
- status: todo
- size: S
- paths: `client/test/api-http-body.test.mjs`, `DECISIONS.md`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/api-http-body.test.mjs && npx tsc --noEmit`
- expect: green; the new file has a test where the fake fetch returns a 200 `Response` whose body stream errors (`new ReadableStream({ start(c) { c.error(new Error('drop')) } })`) and expects `ApiError` status 0, code `NETWORK`, and a test that a read 200 body that is not JSON stays `BAD_JSON`; `grep -c 'issue #155' DECISIONS.md` prints at least 1
- source: docs/backlog/proposals/2026-12-02-summary.md#1
- added: 2026-12-09
- depends: AUTO-20261201-11

Why: issue #155 — AUTO-20261201-11 was parked because its test could live neither in the existing append-only `client/test/api-http.test.mjs` nor in a new file outside its `paths`; the fix goes in without the test, so the test needs its own task

Decision (without Aika): the fix of AUTO-20261201-11 is merged without its test, and the test comes in this task as
a new file; not taken: widening that task's `paths` (`QUEUE.md` is protected), appending to an existing test file
(`check-paths` rules are Aika's), taking the branch by hand; undo: delete the test file and the bullet.

Read `client/src/api/http.ts` (`request`, `ApiError`) and `client/test/api-http.test.mjs` (how fetch is faked) first.
The branch `claude/auto-20261201-11` already holds a ready version of this test in
`client/test/api-http-body.test.mjs` (`git show origin/claude/auto-20261201-11:client/test/api-http-body.test.mjs`):
take it, check it against `main`, and keep it to the two cases in `expect`. Do not change `http.ts` or the existing
test file. Add one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`: "AUTO-20261201-11's test came as
a separate task (issue #155): the fix was merged without it because its only test path was an existing,
append-only file". Change nothing else.

### AUTO-20261209-2 — A malformed body to POST /cards/parse is answered with a message about the card answer, not about item status
- status: todo
- size: S
- paths: `app/src/main/java/wardrobe/app/web/ApiErrors.java`, `app/src/test/java/wardrobe/app/CardsApiTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.CardsApiTest'`
- expect: green; `POST /cards/parse` with body `{bad` → 400 `BAD_REQUEST` whose message names the `{"answer": "..."}` shape and does not mention `status` or `IN_WASH`; `PUT /items/{id}/status` with `{bad` keeps its current message; the new test failed before the fix
- source: issue#205#1
- added: 2026-12-09
- priority: bug

Why: `app/src/main/java/wardrobe/app/web/ApiErrors.java:66-80` — `unreadable` falls back to "the body must be JSON like {"status": "IN_WASH"} with one of CLEAN, IN_WASH, IN_REPAIR, ON_TRIP" for every path except `/avatar/` and `/outfits/`, so `curl -X POST -H 'Content-Type: application/json' -d '{bad' /cards/parse` tells the client to send an item status; found by AUTO-20261207-8, reviewer (dim=deep), 2026-12-09

Give `/cards/` its own message in `ApiErrors.unreadable` (like the `/avatar/` and `/outfits/` branches), e.g. "the body must be JSON like {"answer": "..."}", or a `CardsController`-scoped `HttpMessageNotReadableException` handler as other controllers have. Check whether `POST /cards` (if present) needs the same. Do not change the `Error` schema.

### AUTO-20261209-3 — Make a read-modify-write of one item atomic in the catalogue (status change vs card edit)
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/ItemCatalog.java`, `app/src/main/java/wardrobe/app/catalog/InMemoryItemCatalog.java`, `domain/src/main/java/wardrobe/domain/ChangeStatus.java`, `domain/src/main/java/wardrobe/domain/card/EditCard.java`, `app/src/test/java/wardrobe/app/catalog/AtomicUpdateTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.catalog.AtomicUpdateTest'`
- expect: green; the new test (many threads, one item: status changes and card edits interleaved) failed before the fix with a lost colour or a lost status, and passes after it
- source: issue#210#1
- added: 2026-12-09
- priority: bug

Why: `domain/src/main/java/wardrobe/domain/ChangeStatus.java:55-57` and `domain/src/main/java/wardrobe/domain/card/EditCard.java:28-32` (WR-117) both do `find` → build → `replace` with no check that the stored item is still the one read. `InMemoryItemCatalog` locks each call, not the pair: an edit that read CLEAN can write CLEAN back over a status change to IN_WASH made in between (the item silently comes back as clean and is offered for outfits, while the status history says IN_WASH), and a status change can drop a just-made colour fix. Harmless while `EditCard` has no endpoint; a lost write once it gets one. Found by WR-117, reviewer, 2026-12-09

Give the port one atomic step for a single item, e.g. `Item update(ItemId id, UnaryOperator<Item> change)` (throws
`UnknownItem`; the function runs under the catalogue's lock and may throw to leave the item unchanged), implement it
in `InMemoryItemCatalog`, and make `ChangeStatus` and `EditCard` use it instead of `find` + `replace`. Keep the
existing behaviour and tests; add the concurrency test above.

### AUTO-20261209-4 — A full-card edit refuses a field sent as UNKNOWN, in the domain
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/card/EditCard.java`, `domain/src/test/java/wardrobe/domain/card/EditCardReplaceTest.java`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.card.EditCardReplaceTest' --tests 'wardrobe.domain.card.EditCardTest'`
- expect: green; `replace` with `colour` `UNKNOWN` throws `IncompleteCard` naming `colour` and the catalogue is unchanged; with all seven fields known it stores them, keeping id, status and (for the same type) cut; `EditCardTest` still green
- source: docs/backlog/proposals/2026-12-09-analyst.md#2
- added: 2026-12-09

Why: queued WR-122 (`docs/backlog/QUEUE.md:2398`, `:2403`) expects `PUT /items/{id}/card` with `colour: UNKNOWN` → 400 `INCOMPLETE_CARD` and says the controller calls `EditCard` only; but `EditCard.edit` merges corrections over the stored card, and `Corrections` treats `UNKNOWN` as "not set", so the old colour is kept and no error comes (`DECISIONS.md:721`, `EditCard.java:30`). WR-122 cannot meet its `expect` without a second completeness check in the controller.

Decision (without Aika): `EditCard` gets a second method, `replace(ItemId, Corrections)`, for a full replacement of
the card: it confirms the corrections over `CardDraft.unknown()` instead of over the stored card, so any field the
body leaves unknown is named by `ConfirmCard`'s `IncompleteCard` (one rule, one place); not taken: a check in the
controller, changing `edit`, or dropping WR-122's expectation; undo: delete `replace`. Add this bullet to
`DECISIONS.md` under `## Backlog run (December 2026)`, and say there that WR-122's controller should call `replace`.

Read `EditCard.java`, `ConfirmCard.java`, `CardDraft.java` (`unknown()`), `Corrections.java` and `EditCardTest.java`
(reuse its fake catalogue if it is accessible; otherwise use `AddingCatalog` from the same test package). `replace`:
find the item (or `UnknownItem`), `ConfirmCard.confirm(id, CardDraft.unknown(), corrections)`, then build the stored
item exactly as `edit` does (status kept, `current.cut().keptFor(type)`) and `catalog.replace` it. Share the build
step with `edit` through one private method. New `EditCardReplaceTest`: the cases of `expect`, plus `Corrections.none()`
→ `IncompleteCard` naming all seven keys, and an unknown id → `UnknownItem`. Do not change `EditCardTest`.

### AUTO-20261209-5 — The combination rules never read an item's cut
- status: todo
- size: S
- paths: `app/src/test/java/wardrobe/app/CutIsLookOnlyTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.CutIsLookOnlyTest'`
- expect: green on the current code; the rule fails (shown once by hand, not committed) when a class in `wardrobe.domain.match` calls `Item.cut()`
- source: docs/backlog/proposals/2026-12-09-analyst.md#3
- added: 2026-12-09

Why: ADR-0005 (`docs/adr/0005-item-cut.md`, "Why this and not the alternatives" and the teaching note) says "the rules read only the type, the drawing reads the cut"; nothing checks it. Today only `Item`, `Cut`, `EditCard` and `app.web.ItemView` read the cut (`grep -rn "cut()" domain/src/main app/src/main`). CLAUDE.md: what a test can check is checked there.

New ArchUnit test in the style of `app/src/test/java/wardrobe/app/ArchitectureTest.java` (`@AnalyzeClasses(packages
= "wardrobe", importOptions = ImportOption.DoNotIncludeTests.class)`; do not edit that file). One `@ArchTest`: no class
in `wardrobe.domain.match..`, `.outfit..`, `.suggest..`, `.occasion..`, `.trip..`, `.buy..`, `.wear..`, `.weather..`,
`.avatar..`, `.collection..` or `.history..` depends on `wardrobe.domain.Cut` or calls `wardrobe.domain.Item.cut()`.
Javadoc: ADR-0005, the cut is the look and the rules read the type. If a package above does not exist, leave it out
rather than letting ArchUnit fail on an empty set (or use `allowEmptyShould(true)`).

### AUTO-20261209-6 — An item keeps its cut through a status change, archive and restore over HTTP
- status: todo
- size: S
- paths: `app/src/test/java/wardrobe/app/CutKeptApiTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.CutKeptApiTest'`
- expect: green on the current code; `striped-tee` answers `cut: TEE` after `PUT /items/striped-tee/status` to `IN_WASH`, in `POST /items/striped-tee/archive`, in `GET /archive`, and after `POST /archive/striped-tee/restore`
- source: docs/backlog/proposals/2026-12-09-analyst.md#4
- added: 2026-12-09

Why: ADR-0005 adds `cut` to every item (`domain/src/main/java/wardrobe/domain/Item.java:12`) and keeps a 9-argument constructor that silently gives `UNKNOWN` (`Item.java:35`); `CutTest` pins only `withStatus` in the domain and `ItemsApiTest.java:62` only the seed. A later change that rebuilds an item in the archive path or the status path with the short constructor would quietly turn every T-shirt back into a shirt on screen.

New API test in the style of `ArchiveApiTest` (real HTTP, `@DirtiesContext` after each method). One test per path of
`expect`, each reading the `cut` field from the answer and, where there is one, from the following list
(`GET /items` or `GET /archive`). Also `white-shirt` (`SHIRT`) through archive and restore. Do not change existing tests.

### AUTO-20261209-7 — The token check also reads the client's .ts files
- status: todo
- size: S
- paths: `client/test/ui-raw-values-ts.test.mjs`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/ui-raw-values-ts.test.mjs`
- expect: green on the current code; the self-check shows a literal `'#b00020'` and `fontSize: 12` in `.ts` text are found, while `` `rgba(${r},${g},${b},${a})` `` (computed from a token) and a line inside a `/** … */` comment are not
- source: docs/backlog/proposals/2026-12-09-analyst.md#5
- added: 2026-12-09

Why: ADR-0004 (b) makes "no colour literal and no number for a font size … in `src/screens/`, `src/ui/`, `src/avatar/`" a check, but `client/test/ui-raw-values.test.mjs:12` takes only `.tsx` files. `src/ui/garments.ts` (the stripe colours, ADR-0005), `src/ui/status.ts`, `src/avatar/fit.ts` and `src/screens/loadItems.ts` are not read; the stripe colour is right today (`garments.ts:76` takes tokens) but nothing keeps it so.

New test file (do not edit `ui-raw-values.test.mjs`): the same two regexes as there, over every `.ts` file in
`src/screens`, `src/ui`, `src/avatar`, except `src/ui/tokens.ts` (the one place of values) and
`src/ui/garments.data.ts` (generated drawing data; say so in a comment). Differences from the `.tsx` check, each
with a comment: lines that are inside a block comment (start with `/*`, `*` or `*/` after spaces) are skipped, and a
`rgba(` directly followed by `${` is computed, not a literal. A first test shows the check sees what it should (the
cases of `expect`); a second asserts no offences, listing `file:line: text` on failure.

### AUTO-20261209-8 — Draw trousers down to the inseam their size gives
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/avatar/Placement.java`, `domain/src/test/java/wardrobe/domain/avatar/PlacementInseamTest.java`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.avatar.*' && ./gradlew :app:test --tests 'wardrobe.app.AvatarApiTest'`
- expect: green; on a figure with inseam 760, a BOTTOM with `withInseam(860)` and no length has `bottom == min(figure.crotch() + 860, figure.floor())` and `clamped` true when it passes the floor; `withInseam(700)` gives `bottom == figure.crotch() + 700`, above the floor and below the knee line; `withInseam(700).withLength(900)` still gives `bottom == figure.waist() + 900` (length wins); a BOTTOM with neither stays at `figure.ankle()`; TOP, DRESS and OUTERWEAR with an inseam are unchanged; `PlacementTest` and `AvatarApiTest` unchanged and green
- source: docs/backlog/proposals/2026-12-09-user.md#1
- added: 2026-12-09

Why: `POST /avatar/dress` with navy trousers `{"waist":740,"hips":1020,"inseam":860}` on a 760 mm leg answered `fit: [LEG_LONG INSEAM]` («по длине длинно») and `shape.bottom: 1579` — the ankle, the same as trousers with no size. `Placement.of` (`domain/src/main/java/wardrobe/domain/avatar/Placement.java`, `int hem = size.length().isPresent() ? … : defaultHem(…)`) ignores the inseam, while `Fit.check` judges it, so the doll shows the opposite of the note and the INSEAM marker (`client/src/avatar/fit.ts`, `markerAt`, at `shape.bottom`) sits at the ankle

Decision (without Aika): trousers whose size gives an inseam but no length are drawn to that inseam; length wins
when given; not taken: the ankle for every trouser without a length, deriving a length for the fit check; undo:
remove the inseam branch. Add this bullet to `DECISIONS.md` under `## Backlog run (December 2026)`.

Read `Placement.java` and `Figure.java` (crotch = height − inseam, landmarks in mm from the top of the head). In
`Placement.of`, for `ItemType.BOTTOM` only, when `size.length()` is empty and `size.inseam()` is present, the hem is
`figure.crotch() + inseam` (then clamped to the floor exactly as today, setting `clamped`). Update the class
Javadoc's «Length:» paragraph in one sentence. Integer arithmetic only. New test file only; do not change
`Fit.java`, the controller or existing tests.

### AUTO-20261209-9 — Refuse a garment size key the contract does not know
- status: todo
- size: S
- paths: `app/src/main/java/wardrobe/app/web/AvatarController.java`, `app/src/test/java/wardrobe/app/AvatarSizeKeysTest.java`, `DECISIONS.md`
- verify: `./gradlew :app:test --tests 'wardrobe.app.AvatarSizeKeysTest' --tests 'wardrobe.app.AvatarApiTest'`
- expect: green; `{"chest":980,"sleeves":480}` for `items[0]` answers 400 `BAD_REQUEST` whose message starts with `items[0].size.sleeves:` and names the six keys `chest, waist, hips, length, sleeve, inseam`; a size with only known keys answers 200 as today; an empty size `{}` answers 200; `AvatarApiTest` unchanged and green
- source: docs/backlog/proposals/2026-12-09-user.md#2
- added: 2026-12-09

Why: `POST /avatar/dress` with the white shirt and size `{"chest":980,"sleeves":480}` answered 200 with `fit: []`; the client would show «замечаний нет» for a sleeve 9 cm short. `AvatarController.size` reads only the six names it knows (`optional(at, s, "chest")` …) and drops the rest; `GarmentSize` in `api/openapi.yaml` (line ~1132) has no `additionalProperties: false`, unlike `Figure` and the other answer schemas

Decision (without Aika): a size key the contract does not know is refused with 400 naming it and the six keys;
not taken: ignoring it, a warning field in the answer; undo: remove the check. Add this bullet to `DECISIONS.md`
under `## Backlog run (December 2026)`, and say in it that `GarmentSize` in `api/openapi.yaml` should get
`additionalProperties: false` by a run allowed to edit the contract (do not edit `api/openapi.yaml` here).

In `AvatarController.size`, before reading the fields, refuse any key of the map that is not one
of the six with `StatusController.BadRequest(at + "." + key + ": not a size field; the fields are chest, waist,
hips, length, sleeve, inseam")`, the first unknown key in the map's order. Keep the six names in one list constant.
Do not change the domain. New test file in the style of `AvatarApiTest` (MockMvc; copy its request helpers, do not
import from it unless they are package-visible).

### AUTO-20261209-10 — A garment girth given in centimetres is refused with a hint
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/avatar/GarmentSize.java`, `domain/src/test/java/wardrobe/domain/avatar/GarmentSizePlausibleTest.java`, `app/src/main/java/wardrobe/app/web/AvatarController.java`, `app/src/test/java/wardrobe/app/AvatarSizeCentimetresTest.java`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.avatar.*' && ./gradlew :app:test --tests 'wardrobe.app.AvatarSizeCentimetresTest' --tests 'wardrobe.app.AvatarApiTest'`
- expect: green; `GarmentSize.empty().withChest(98).requirePlausible()` throws `IllegalArgumentException` with message `chest: 98 mm is less than 300 mm for a garment girth; in centimetres? 98 cm is 980 mm`; the same for waist and hips; 300 passes; `withSleeve(60)`, `withInseam(50)`, `withLength(100)` pass; the REST answer to a shirt `{"chest":98}` is 400 `BAD_REQUEST` starting `items[0].size.chest: 98 mm is less than 300 mm`; `FitTest`, `PlacementTest`, `AvatarApiTest` unchanged and green
- source: docs/backlog/proposals/2026-12-09-user.md#3
- added: 2026-12-09

Why: `POST /avatar/dress` with the white shirt `{"chest":98,"sleeve":60}` answered 200 with `TOO_TIGHT CHEST` and `SLEEVE_SHORT` and `shape.topHalfWidth: 15` — «в груди тесно, рукав короче» and a shirt 3 cm wide on the doll. A person thinks in centimetres (the screen shows «Грудь 88 см», `client/src/avatar/outfit.ts`); body measurements get a hint (AUTO-20261202-10), garment sizes get nothing: `GarmentSize` only checks `> 0`

Decision (without Aika): a garment girth below 300 mm is refused at the REST door with a centimetres hint;
lengths are not checked; the check is a domain method the controller calls, not the constructor; not taken:
refusing in the constructor (existing tests build 100 mm sizes), a hint without a refusal; undo: remove the call
in the controller. Add this bullet to `DECISIONS.md` under `## Backlog run (December 2026)`.

In `GarmentSize` add `public static final int MIN_GIRTH = 300;` and a method `requirePlausible()` returning `this`
or throwing `IllegalArgumentException("<field>: <v> mm is less than 300 mm for a garment girth; in centimetres? <v>
cm is <v*10> mm")` for the first of chest, waist, hips below `MIN_GIRTH` (integer arithmetic). Do not call it from
the constructor. In `AvatarController.size`, call it on the built size inside the existing `try`, whose `catch`
already prefixes `at + "."`. New test files only.

### AUTO-20261209-11 — Show the cut on the item details when it is known
- status: todo
- size: S
- paths: `client/src/details.ts`, `client/test/details-cut.test.mjs`, `DECISIONS.md`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/details.test.mjs test/details-cut.test.mjs && npx tsc --noEmit`
- expect: green; `describeItem` of a TOP with `cut: 'TEE'` gives a row `{ label: 'Крой', value: 'футболка' }` right after «Тип»; `SHIRT` → «рубашка», `KNIT` → «вязаный верх» (words from `CUT_LABEL`); `cut: 'UNKNOWN'` or no `cut` gives no «Крой» row (the six rows as today); a cut the table lacks (`'POLO'`) is shown as it came; `details.test.mjs` unchanged and green
- source: docs/backlog/proposals/2026-12-09-user.md#4
- added: 2026-12-09

Why: the details of «Navy striped T-shirt» read «Тип: верх» (`client/src/details.ts`, `describeItem`), while the server sends `cut: TEE`, the list draws it as a T-shirt (`client/src/ui/ItemThumb.tsx`, `garmentKind(item.type, item.cut)`) and `labels.ts` already has `CUT_LABEL` (with `cut` in `LABELS`) that no screen uses. A person sees a T-shirt on the list and «верх» on its card

Decision (without Aika): a «Крой» row after «Тип» when the cut is known, nothing when it is `UNKNOWN`; not taken:
«Тип: футболка» (type and cut stay apart, ADR-0005), a «крой не указан» row on every item; undo: remove the row.
Add this bullet to `DECISIONS.md` under `## Backlog run (December 2026)`. The item details screen is a draft: in the
PR say «вид проверяет Aika» for the extra row.

In `describeItem`, after the «Тип» row, add `{ label: 'Крой', value: label('cut', item.cut) }` only when
`item.cut` is a non-empty string other than `'UNKNOWN'`. Keep the comment's list of rows true. Do not touch
`labels.ts`, the screen file or existing tests. New test file in the style of `details.test.mjs`.

### AUTO-20261209-12 — A why line about strictness does not say «не известно стиль»
- status: todo
- size: S
- paths: `client/src/why.ts`, `client/test/why-steps-unknown.test.mjs`, `DECISIONS.md`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/why.test.mjs test/why-steps-unknown.test.mjs && npx tsc --noEmit`
- expect: green; `whyText({ rule: 'FORMALITY', goes: false, code: 'STEPS_APART', items: ['x1', 'x2'], reason: 'x' }, new Map())` gives text `x1 — строгость не известна, x2 — строгость не известна: слишком далеко по строгости`; with both items known the text is as today (`А — спортивный стиль, Б — торжественный: слишком далеко по строгости`); `why.test.mjs` unchanged and green
- source: docs/backlog/proposals/2026-12-09-user.md#5
- added: 2026-12-09

Why: `WHY_TEMPLATE.STEPS_APART` in `client/src/why.ts` builds `${a(c)} — ${formality(c, 0)} стиль`, and `word()` returns «не известно» for an item the client does not have, so the line reads «x1 — не известно стиль, x2 — не известно: слишком далеко по строгости» — broken Russian; the colour lines say «(не известно)» in brackets, which reads fine and stays

Decision (without Aika): an unknown item's formality in STEPS_APART reads «строгость не известна»; not taken:
leaving it; undo: restore the template. Add this bullet to `DECISIONS.md` under `## Backlog run (December 2026)`.

In `STEPS_APART` only, word each side as `${name} — ${formality} стиль` for the first item and
`${name} — ${formality}` for the second (as today) when the item is known, and `${name} — строгость не известна`
when `c.items[i]?.formality` is undefined. Do not change `word()` (the colour test pins «(не известно)») or other
templates. New test file only.

### AUTO-20261209-13 — Refuse collection names that are only invisible or control characters
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/collection/ItemCollection.java`, `domain/src/test/java/wardrobe/domain/collection/ItemCollectionTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.collection.ItemCollectionTest'`
- expect: green; new cases — a name of only `\^@`, only `` (zero-width space), or containing a control character is refused with IllegalArgumentException; «Офис» and an emoji name still pass. The new cases failed before the fix.
- source: issue#219#1
- added: 2026-12-09
- priority: bug

Why: `domain/src/main/java/wardrobe/domain/collection/ItemCollection.java:39` — `checkedName` only `strip()`s whitespace, so `POST /collections {"name":"\^@"}` answers 201 (id `item-3`), and a zero-width-space name does too: a collection card with an empty-looking title that cannot be told apart. Found by WR-119, reviewer (dim=deep), 2026-12-09.

In `ItemCollection.checkedName`, after stripping, refuse a name that contains a control character (`Character.isISOControl`) or that has no visible character (every code point is whitespace, a format character `Character.FORMAT`, or a control). Keep the 1–40 code-point length rule. Add the cases to `ItemCollectionTest`; the REST layer already turns the IllegalArgumentException into 400 `BAD_REQUEST` with `fields: [name]`.

### AUTO-20261209-14 — Give CollectionBook a list of every collection's view
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/collection/CollectionBook.java`, `domain/src/test/java/wardrobe/domain/collection/CollectionBookListTest.java`, `app/src/main/java/wardrobe/app/web/CollectionsController.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.collection.*' && ./gradlew :app:test --tests 'wardrobe.app.CollectionsApiTest'`
- expect: green; `CollectionBook.all()` returns every collection's `CollectionView` in the store's order; the controller no longer takes `CollectionStore`
- source: docs/backlog/tech-debt/2026-12-09-WR-119-1.md#1
- added: 2026-12-09

Why: `app/src/main/java/wardrobe/app/web/CollectionsController.java` — `GET /collections` reads ids from the `CollectionStore` port because `CollectionBook` has no list; the queue says controllers call `CollectionBook` only. Found by WR-119, executor, 2026-12-09

Add `List<CollectionView> all()` to `CollectionBook` (store order, each built like `view`), test it with the existing
fakes in a new test file, and make `CollectionsController.collections` call it and drop its `CollectionStore`.

### AUTO-20261209-15 — Make creating a collection atomic, so two concurrent creates cannot overwrite each other
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/collection/CollectionBook.java`, `domain/src/main/java/wardrobe/domain/collection/CollectionStore.java`, `app/src/main/java/wardrobe/app/catalog/InMemoryCollectionStore.java`, `app/src/test/java/wardrobe/app/catalog/CollectionStoreConcurrencyTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.catalog.CollectionStoreConcurrencyTest'`
- expect: green; 8 threads × 50 creates of distinct names give 400 collections; concurrent creates of «Дача» and «дача» give one 201 and one `DuplicateCollectionName`; the test failed before the fix
- source: docs/backlog/tech-debt/2026-12-09-WR-119-2.md#1
- added: 2026-12-09
- priority: bug

Why: `domain/src/main/java/wardrobe/domain/collection/CollectionBook.java:26` — `create` checks the name and picks the id from `store.all()`, then `save`s; two concurrent creates whose names slug alike both pass and get the same id, the second `save` silently replaces the first. Found by WR-119, executor, 2026-12-09

Follow WR-116's pattern (`ItemCatalog.add` refusing a taken id with `DuplicateItem`, `AddItem` retrying): give the
store an insert that refuses a taken id or name key under its lock, and let `CollectionBook.create` retry with a fresh
id when the id is taken and throw `DuplicateCollectionName` when the name is.

### AUTO-20261209-16 — Record a status change in the history in the same order the catalogue applied it
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/ChangeStatus.java`, `app/src/test/java/wardrobe/app/StatusHistoryOrderTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.StatusHistoryOrderTest'`
- expect: green; with many threads changing one item's status, each history entry's `from` equals the previous entry's `to`
- source: docs/backlog/tech-debt/2026-12-09-AUTO-20261209-3-1.md#1
- added: 2026-12-09

Why: `domain/src/main/java/wardrobe/domain/ChangeStatus.java` — after AUTO-20261209-3 the catalogue step is

  atomic, but `history.record(...)` runs after it, outside the catalogue lock, so two concurrent changes of one
  item can be appended in the opposite order (history reads CLEAN→IN_WASH, CLEAN→IN_REPAIR instead of a chain);
  found by AUTO-20261209-3, executor, 2026-12-09

Options: record inside the `update` function (the history then runs under the catalogue lock; cheap, but a failing
record leaves the item changed), or a lock in `ChangeStatus` around update + record. Pick the first only if the
history adapter cannot throw; add a new test file, do not edit existing tests.

### AUTO-20261209-17 — Collection names that differ only by a leading/trailing format character do not clash
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/collection/ItemCollection.java`, `domain/src/test/java/wardrobe/domain/collection/ItemCollectionEdgeNameTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.collection.ItemCollectionEdgeNameTest'`
- expect: green; `ItemCollection.checkedName(" Офис ")` and `checkedName("Офис")` both return `Офис`; `nameKey("Офис")` equals `nameKey("Офис")`, so a second «Офис» with a hidden zero-width space is a `DUPLICATE_NAME`. The new cases fail before the fix.
- source: issue#222#1
- added: 2026-12-09
- priority: bug

Why: `domain/src/main/java/wardrobe/domain/collection/ItemCollection.java:44` — `strip()` removes only whitespace, so after AUTO-20261209-13 a name like `"Офис"` is still accepted as-is and does not clash with «Офис»: two cards with titles that look identical. Found by AUTO-20261209-13, reviewer (dim=deep), 2026-12-09.

Trim leading and trailing format characters (`Character.FORMAT`) together with whitespace in `checkedName`, before the length rule. Inner format characters (e.g. ZWJ inside an emoji sequence) stay.

### AUTO-20261209-18 — Make renaming a collection atomic, so a concurrent create or rename cannot take the same name
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/collection/CollectionBook.java`, `domain/src/main/java/wardrobe/domain/collection/CollectionStore.java`, `app/src/main/java/wardrobe/app/catalog/InMemoryCollectionStore.java`, `app/src/test/java/wardrobe/app/catalog/CollectionRenameConcurrencyTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.catalog.CollectionRenameConcurrencyTest'`
- expect: green; a rename to «Дача» racing a create of «дача» (and two renames to «Дача» racing each other) leave exactly one collection named «дача» ignoring case, the other call throws `DuplicateCollectionName`; the test failed before the fix
- source: docs/backlog/tech-debt/2026-12-09-AUTO-20261209-15-1.md#1
- added: 2026-12-09
- priority: bug

Why: `domain/src/main/java/wardrobe/domain/collection/CollectionBook.java` — `rename` still checks the name with `refuseTakenName` over `store.all()` and then `save`s; AUTO-20261209-15 made only `create` atomic (`CollectionStore.insert`). Two requests can both pass the check and leave two collections with one name. Found by AUTO-20261209-15, executor, 2026-12-09

Give the store a rename step that checks the name key and replaces under its lock (default method on the port, as
`insert`, so the domain fakes keep working), and let `CollectionBook.rename` use it instead of `refuseTakenName` + `save`.

### AUTO-20261210-1 — Test that collection names of only invisible or control characters are refused
- status: todo
- size: S
- paths: `domain/src/test/java/wardrobe/domain/collection/ItemCollectionNameTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.collection.ItemCollectionNameTest'`
- expect: green; a name of only `\u0000`, only `​` (zero-width space), only `﻿`, or containing a control character (`"Оф\u0007ис"`) is refused with IllegalArgumentException; «Офис», « Офис 2 » (trimmed) and an emoji name pass
- source: docs/backlog/tech-debt/2026-12-09-AUTO-20261209-13-1.md#1
- added: 2026-12-10

Why: `domain/src/main/java/wardrobe/domain/collection/ItemCollection.java:39` — AUTO-20261209-13 shipped the check without its test: its only test path, `ItemCollectionTest.java`, is an existing, append-only file; found by AUTO-20261209-13, executor, 2026-12-09

Add a new test file `ItemCollectionNameTest` (same package as `ItemCollectionTest`, which must not be edited) with the
cases above, calling `ItemCollection.empty(new CollectionId("x"), name)`. Do not change `ItemCollection.java`.

### AUTO-20261210-2 — An archived item is sent as not wearable and with no status moves
- status: todo
- size: S
- paths: `app/src/main/java/wardrobe/app/web/ItemView.java`, `app/src/main/java/wardrobe/app/web/ArchiveController.java`, `app/src/test/java/wardrobe/app/ArchivedItemViewApiTest.java`, `DECISIONS.md`
- verify: `./gradlew :app:test --tests 'wardrobe.app.ArchivedItemViewApiTest' --tests 'wardrobe.app.ArchiveApiTest' --tests 'wardrobe.app.ItemsApiTest'`
- expect: green; archiving the clean `white-shirt` answers `wearable: false`, `next: []`, status `CLEAN` kept; `GET /archive` lists it the same way; after `POST /archive/white-shirt/restore` the answer and `GET /items` show `wearable: true` and the usual `next` again; every body valid against the contract
- source: docs/backlog/proposals/2026-12-09-summary.md#1
- added: 2026-12-10
- priority: bug

Why: `ArchiveController.java` maps archived items with `ItemView.of`, which sends `wearable = availableForOutfit()` and `next = status.next()`; an archived item leaves `all()` and `find()` of the catalogue, so it is offered for no outfit and `PUT /items/{id}/status` answers 404 for it; the contract calls `next` "the statuses this item may change to now" and `wearable` "whether the item can be worn today". From analyst 2026-12-09 #1, not taken by intake only for its `api/openapi.yaml` path

Decision (without Aika): an archived item is sent with `wearable: false` and `next: []`, and `api/openapi.yaml` is
not changed (its descriptions of `wearable` and `next` already cover this); not taken: leaving both as for an active
item and having the client ignore them (a rule in the client), adding a sentence to the contract (protected path);
undo: use `ItemView.of` again in `ArchiveController`. Add this as one bullet to `DECISIONS.md` under
`## Backlog run (December 2026)`, prefixed `AUTO-<this task's id>:`.

Read `ItemView.java`, `ArchiveController.java`, the archive/restore javadoc of the catalogue, and the archive paths of
`api/openapi.yaml` (read only). Add `static ItemView archived(Item item)` to `ItemView`: the same fields as `of`, but
`next = List.of()` and `wearable = false`, with a javadoc saying why (archive takes the item out of every view, so
nothing may be done to it but restore). Use it in `ArchiveController` for the archive answer and the `GET /archive`
list; `restore` keeps `ItemView.of`. New `ArchivedItemViewApiTest` (real HTTP, `@DirtiesContext` after each method as
in `ArchiveApiTest`, bodies validated against the contract like the other API tests) with the cases of `expect`, plus:
an archived `IN_WASH` item keeps `status: IN_WASH` and has `next: []`. Do not change existing tests or the contract.

### AUTO-20261210-3 — Answer DuplicateItem after the id retries as 409, not 500
- status: todo
- size: S
- paths: `app/src/main/java/wardrobe/app/web/ApiErrors.java`, `app/src/test/java/wardrobe/app/DuplicateItemApiTest.java`, `DECISIONS.md`
- verify: `./gradlew :app:test --tests 'wardrobe.app.DuplicateItemApiTest'`
- expect: green; with a catalogue whose `add` always throws `DuplicateItem`, `POST /items` answers 409 with a body valid against the contract's `Error`, code `DUPLICATE_NAME`; the new test failed (500) before the fix
- source: docs/backlog/proposals/2026-12-09-summary.md#2
- added: 2026-12-10
- priority: bug

Why: `domain/src/main/java/wardrobe/domain/card/AddItem.java` rethrows `DuplicateItem` after `AddItem.RETRIES` lost races and no advice handles it, so `POST /items` answers a bare 500; tech-debt note `2026-12-09-WR-121-1.md` (WR-121 executor), not taken by intake only for its `api/openapi.yaml` path

Decision (without Aika): `DuplicateItem` is answered 409 with the existing `Error` code `DUPLICATE_NAME`, message
saying no free id was found and to send the item again; `api/openapi.yaml` is not changed — the 409 under `POST /items`
is known and not yet listed in the contract (like the 415, `2026-12-01-summary.md`); not taken: a new code in the
`Error` enum and a 409 entry in the contract (protected path, Aika's), 503; undo: delete the handler. Add this as one
bullet to `DECISIONS.md` under `## Backlog run (December 2026)`, prefixed `AUTO-<this task's id>:`.

Read `ApiErrors.java`, `CollectionsController.java` (how it builds the `DUPLICATE_NAME` `ErrorView`), `AddItem.java`
and `domain/src/main/java/wardrobe/domain/DuplicateItem.java`. Add one `@ExceptionHandler(DuplicateItem.class)` to
`ApiErrors` returning 409 `ErrorView("DUPLICATE_NAME", message, …)` (no `fields`: the client sent no id). New
`DuplicateItemApiTest` (real HTTP) replacing the catalogue bean with a stub whose `add` always throws `DuplicateItem`
(a `@TestConfiguration` with `@Primary`, or `@MockitoBean` if the project already uses it), posting a valid card as the
WR-116 tests do, and validating the body against `Error`. Do not change existing tests, the domain or the contract.

### AUTO-20261210-4 — Make adding and removing an item of a collection atomic, so two concurrent changes cannot lose one
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/collection/CollectionBook.java`, `domain/src/main/java/wardrobe/domain/collection/CollectionStore.java`, `app/src/main/java/wardrobe/app/catalog/InMemoryCollectionStore.java`, `app/src/test/java/wardrobe/app/catalog/CollectionItemsConcurrencyTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.catalog.CollectionItemsConcurrencyTest'`
- expect: green; two threads adding different items to one collection at once (and an add racing a rename) keep every added item and the new name; the test failed before the fix
- source: docs/backlog/tech-debt/2026-12-10-AUTO-20261209-18-1.md#1
- added: 2026-12-10
- priority: bug

Why: `domain/src/main/java/wardrobe/domain/collection/CollectionBook.java` — `addItem` and `removeItem` read the collection, change it and `save` the whole of it outside the store's lock; two concurrent adds each write back the items they read, so one item is lost (an add racing a rename can also undo the rename). Found by AUTO-20261209-18, executor, 2026-12-10

Give the store an update step that applies a change to the stored collection under its lock (default method on the
port, as `insert` and `rename`), and let `addItem`/`removeItem` use it.

### AUTO-20261210-5 — Keep a deleted collection deleted when an add or remove of an item races the delete
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/collection/CollectionBook.java`, `domain/src/main/java/wardrobe/domain/collection/CollectionStore.java`, `app/src/main/java/wardrobe/app/catalog/InMemoryCollectionStore.java`, `app/src/test/java/wardrobe/app/catalog/CollectionItemsConcurrencyTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.catalog.CollectionItemsConcurrencyTest'`
- expect: green; many threads adding/removing items of one collection while another thread deletes it: after the delete returns, the collection is never found again; the test failed before the fix
- source: issue#229#1
- added: 2026-12-10
- priority: bug

Why: `domain/src/main/java/wardrobe/domain/collection/CollectionBook.java` (`addItem`, `removeItem`) — they `find` the collection, then `store.save` the changed copy outside the store lock; `InMemoryCollectionStore.save` is a `put`, so a `DELETE /collections/{id}` (WR-120, 204) landing between the find and the save is undone and the collection comes back. Found by WR-120, reviewer, 2026-12-10

Same root as AUTO-20261210-4 (lost adds): do both with one store step that changes the stored collection under the
lock and does nothing (returns empty → `UnknownCollection`) when it is no longer there. If AUTO-20261210-4 is done
that way, this is only the extra test case.

### AUTO-20261210-6 — Test that a deleted collection stays deleted while items are added and removed
- status: todo
- size: S
- paths: `app/src/test/java/wardrobe/app/catalog/CollectionDeleteRaceTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.catalog.CollectionDeleteRaceTest'`
- expect: green; several threads adding and removing items of the seed collection «Лето» while another thread deletes it, many rounds on a fresh `InMemoryCollectionStore`: after `delete` returns, `find` never sees the collection again, and every add/remove either succeeds before the delete or throws `UnknownCollection`
- source: docs/backlog/tech-debt/2026-12-10-AUTO-20261210-5-1.md#1
- added: 2026-12-10

Why: `domain/src/main/java/wardrobe/domain/collection/CollectionBook.java` (`addItem`, `removeItem`) — the fix (one locked `CollectionStore.update` step, AUTO-20261210-4) has no test for the delete race; AUTO-20261210-5 could not add it because its only test path is an existing, append-only file; found by AUTO-20261210-5, executor, 2026-12-10

A new test file only; change no production code. Use the shape of `CollectionItemsConcurrencyTest` (a fixed pool,
a `CountDownLatch` start, 500 rounds). The deleting thread, after `book.delete(id)` returns, checks
`store.find(id).isEmpty()` repeatedly while the other threads still run. Checked by hand: such a test fails when
`InMemoryCollectionStore.update` does find, change and save outside the lock.

### AUTO-20261210-7 — GET /collections never answers 404 when a collection is deleted while the list is built
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/collection/CollectionBook.java`, `domain/src/test/java/wardrobe/domain/collection/CollectionBookListRaceTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.collection.CollectionBookListRaceTest'`
- expect: green; with a store whose `all()` lists collections «Офис» and «Лето» but whose `find` no longer has «Лето» (deleted between the two reads), `CollectionBook.all()` returns both views (or only «Офис») and never throws `UnknownCollection`; the test fails when `all()` builds each entry with `view(id)`
- source: docs/backlog/proposals/2026-12-10-analyst.md#1
- added: 2026-12-10
- priority: bug
- depends: AUTO-20261209-14

Why: `app/src/main/java/wardrobe/app/web/CollectionsController.java:53-57` — the list reads `store.all()` and then calls `book.view(collection.id())`, which reads the store again (`CollectionBook.java:84-91` → `get(id)` → `UnknownCollection`); a `DELETE /collections/{id}` landing between the two reads turns the whole `GET /collections` into 404 `UNKNOWN_COLLECTION`, which the contract (`api/openapi.yaml`, `listCollections`) does not allow. AUTO-20261209-14 moves the list into `CollectionBook.all()` "each built like `view`" — built through `view(id)` it keeps the race.

Read `CollectionBook.java` and `CollectionView.java` first. Make `CollectionBook.all()` (added by AUTO-20261209-14)
build each entry from the `ItemCollection` of the one `store.all()` snapshot: add a `public CollectionView
view(ItemCollection collection)` that resolves its items from the catalogue (skipping ids the catalogue lacks, as
`view(CollectionId)` does), let `view(CollectionId)` call it after `get(id)`, and let `all()` map the snapshot through
it — no second `find`. If AUTO-20261209-14 already did exactly this, only add the test. The test is a new file in the
same package with a small store stub (implement `CollectionStore`; do not edit `FakeCollectionStore`) whose `all()`
and `find` disagree as in `expect`, and the existing `CollectionCatalog` fake for items. Change no other file.

### AUTO-20261210-8 — A collection change is answered from the collection it changed, not from a second read
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/collection/CollectionBook.java`, `app/src/main/java/wardrobe/app/web/CollectionsController.java`, `app/src/test/java/wardrobe/app/CollectionChangeAnswerTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.CollectionChangeAnswerTest' --tests 'wardrobe.app.CollectionChangesApiTest' --tests 'wardrobe.app.CollectionsApiTest'`
- expect: green; with a store that deletes the collection right after a successful `update` or `rename`, `PUT /collections/ofis/items/blue-jeans` answers 200 with `blue-jeans` in `items`, `DELETE /collections/ofis/items/white-shirt` answers 200 without it, and `PUT /collections/ofis` answers 200 with the new name — not 404; every body valid against `Collection`; the new test fails before the change
- source: docs/backlog/proposals/2026-12-10-analyst.md#2
- added: 2026-12-10
- priority: bug

Why: `app/src/main/java/wardrobe/app/web/CollectionsController.java:81-82,94-104` — `rename`, `addItem` and `removeItem` drop the `ItemCollection` the book returns and answer `book.view(collection)`, a second read of the store; a `DELETE` racing in between turns a change that was applied into a 404 `UNKNOWN_COLLECTION`, and the client then believes the change failed. The book already returns the changed collection (`CollectionBook.java:52,63,71`).

If `CollectionBook` has no `public CollectionView view(ItemCollection collection)` yet (see the proposal above), add
it: the items resolved from the catalogue, ids it lacks skipped, exactly like `view(CollectionId)`, which then calls
it. In the controller answer each change with `CollectionView.of(book.view(<the collection the book returned>))`;
`create` may stay as it is. The new test is a `@SpringBootTest` over real HTTP with a test `@Primary`
`CollectionStore` bean that extends `InMemoryCollectionStore` and, in `update` and `rename`, calls `super`, then
`delete(id)`, then returns the result. Do not edit existing tests.

### AUTO-20261210-9 — Test that no domain exception reaches the client as a 500
- status: todo
- size: S
- paths: `app/src/test/java/wardrobe/app/DomainExceptionsHandledTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.DomainExceptionsHandledTest'`
- expect: green; the test lists every class in `wardrobe.domain..` that extends `RuntimeException` and fails naming any that no `@ExceptionHandler` method in `wardrobe.app.web` handles (by its own class or a superclass other than `RuntimeException`/`Exception`) and that is not on a short allow-list with a reason (`InvalidMeasurement`: caught by name in `AvatarController`); removing the `DuplicateItem` handler from `ApiErrors` would make it fail
- source: docs/backlog/proposals/2026-12-10-analyst.md#3
- added: 2026-12-10

Why: `domain/src/main/java/wardrobe/domain/DuplicateItem.java` was thrown by `POST /items` with no handler and reached the client as a bare 500 until AUTO-20261210-3 (`app/src/main/java/wardrobe/app/web/ApiErrors.java:63`); the next new domain exception has nothing that catches the same omission. CLAUDE.md: what a test can check is checked there.

A new test file only; change no production code. Use ArchUnit's `ClassFileImporter` (already a test dependency of
`app`, see `ArchitectureTest.java`) to import `wardrobe.domain` and `wardrobe.app.web`; collect the exception types
named in every `@ExceptionHandler` annotation value (and, for a handler with no value, its parameter types); a domain
exception counts as handled when it or one of its superclasses below `RuntimeException`/`IllegalArgumentException`/
`IllegalStateException` is in that set. Keep the allow-list a `Map<String, String>` of class name → reason. Today
every domain exception is handled except the allow-listed one (checked by hand on 2026-12-10).

### AUTO-20261210-10 — POST /items refuses a key the NewItem card does not declare
- status: todo
- size: S
- paths: `app/src/main/java/wardrobe/app/web/AddItemController.java`, `app/src/test/java/wardrobe/app/AddItemUnknownKeyTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.AddItemUnknownKeyTest' --tests 'wardrobe.app.AddItemApiTest' --tests 'wardrobe.app.DuplicateItemApiTest'`
- expect: green; a complete card with an extra `"cut": "SLIM"` or a misspelt `"colur": "RED"` answers 400 `BAD_REQUEST` whose `fields` is `["cut"]` / `["colur"]` and adds nothing to `GET /items`; the same card without the extra key still answers 201; bodies valid against `Error`/`Item`; the new test fails before the change
- source: docs/backlog/proposals/2026-12-10-analyst.md#4
- added: 2026-12-10
- priority: bug

Why: `api/openapi.yaml` schema `NewItem` has `additionalProperties: false`, but `AddItemController.java:48` binds the body to a plain record and Jackson ignores unknown keys (no `FAIL_ON_UNKNOWN_PROPERTIES` in `app/src/main/resources/application.properties`), so a `cut` sent with the card is silently dropped — the item is added with a cut the person did not give (intent 01, invariant 5: a value is never guessed) — and a misspelt key is silently ignored.

Decision (without Aika): only `POST /items` refuses undeclared keys, with 400 `BAD_REQUEST` naming them in `fields`;
not taken: keep ignoring them (the contract says the body has no other keys), switching `FAIL_ON_UNKNOWN_PROPERTIES`
on for every request body (wider: the avatar and outfit bodies the client builds would need checking first), adding
`cut` to `NewItem` (a contract change, `api/**`, Aika's); undo: remove the annotation and the handler branch. Add this
bullet to `DECISIONS.md` under `## Backlog run (December 2026)`.

Put `@JsonIgnoreProperties(ignoreUnknown = false)` on the `NewItem` record (or the equivalent for the Jackson version
in use) and, in the controller's `HttpMessageNotReadableException` handler, when the cause is an unrecognized-property
exception answer `BAD_REQUEST` with message `"<key>: not a key of the card (name, type, colour, pattern, fabric,
seasons, formality)"` and `fields: [<key>]`; other unreadable bodies keep today's message. Do not touch
`ApiErrors.java` or any other controller; do not edit existing tests.

### AUTO-20261210-11 — Collect the answers the server sends that the contract does not list, in one report for Aika
- status: todo
- size: S
- paths: `docs/backlog/reports/contract-gaps.md`
- verify: `test -f docs/backlog/reports/contract-gaps.md && grep -c '^- ' docs/backlog/reports/contract-gaps.md`
- expect: the file exists and lists at least 3 gaps, each one bullet naming the operation, the status and code the server sends, the class and method that send it, and the `DECISIONS.md` bullet or tech-debt note that left it out of the contract — at least: 415 `BAD_REQUEST` on every JSON body (`ApiErrors#unsupportedMediaType`, tech-debt `2026-11-30-AUTO-20261129-4-1.md`), 409 `DUPLICATE_NAME` on `POST /items` (`ApiErrors#duplicateItem`, AUTO-20261210-3), `wearable: false`/`next: []` for archived items not described under `/archive` (AUTO-20261210-2)
- source: docs/backlog/proposals/2026-12-10-analyst.md#5
- added: 2026-12-10

Why: `scripts/backlog/backlog.py:97` puts `api/**` in `INTAKE_DENY`, so no proposal or tech-debt note can bring the contract up to date (intake-log 2026-12-10: the WR-121 note «not taken … api/openapi.yaml is protected»), while executors keep shipping answers the contract does not list and record «contract unchanged» (`DECISIONS.md:507-509`, `:808-811`, `:813-817`). The gaps are scattered over `DECISIONS.md`; Aika can close them in one contract task only if they are in one place.

Decision (without Aika): contract gaps are gathered in `docs/backlog/reports/contract-gaps.md` for one contract task by
Aika after the holiday; not taken: proposals that edit `api/openapi.yaml` (the intake refuses them), leaving the gaps
only in `DECISIONS.md`; undo: delete the report. Add this bullet to `DECISIONS.md` under
`## Backlog run (December 2026)`.

Read `DECISIONS.md` (section `## Backlog run (December 2026)`) and `docs/backlog/tech-debt/` for every «contract
unchanged», «not yet listed» or «protected path» about `api/openapi.yaml`, and check each against the controller and
the contract. One bullet per gap, in path order of the contract, plus a first line saying the file is for Aika and is
appended to by later tasks that leave a contract gap. Change no code.

### AUTO-20261210-12 — Say an archived item is in the archive, not that it does not exist
- status: todo
- size: S
- paths: `app/src/main/java/wardrobe/app/web/ApiErrors.java`, `app/src/test/java/wardrobe/app/ArchivedItemMessageApiTest.java`, `DECISIONS.md`
- verify: `./gradlew :app:test --tests 'wardrobe.app.ArchivedItemMessageApiTest'`
- expect: green; after `POST /items/office-white-cotton-shirt/archive`, a second archive, `PUT /items/office-white-cotton-shirt/status`, `GET /items/office-white-cotton-shirt`, `GET /items/office-white-cotton-shirt/matches` and `POST /wear` with that id each answer 404 `UNKNOWN_ITEM` whose message is `item office-white-cotton-shirt is in the archive; restore it first`; `GET /items/no-such-thing` still answers `no item with id no-such-thing`; every existing test unchanged and green
- source: docs/backlog/proposals/2026-12-10-user.md#1
- added: 2026-12-10
- priority: bug

Why: `ApiErrors.java:51-55` answers every `UnknownItem` with «no item with id …», so tapping archive twice on the white shirt (or changing its status from a stale screen) says the shirt does not exist; the client shows it under «Такой вещи нет» (`client/src/errors.ts`). The catalogue knows the id is archived (`ItemCatalog.archived()`).

Decision (without Aika): keep 404 `UNKNOWN_ITEM` and change only the message for an id that is in the archive to
`item <id> is in the archive; restore it first`; not taken: a new error code or a 409 (the contract's enum and the
client's titles would have to change); undo: remove the archive check in `ApiErrors.unknownItem`. Add this bullet to
`DECISIONS.md` under `## Backlog run (December 2026)`.

Read `ApiErrors.java` (the `UnknownItem` handler), `ItemCatalog.java` (`archived()`), `ArchiveApiTest.java` (how
the sample catalogue is reached in an API test). Give `ApiErrors` the `ItemCatalog` bean through its constructor
(it is a `@RestControllerAdvice`; check no other advice or test constructs it by hand). In `unknownItem`, when
`catalog.archived()` holds an item with `e.id()`, use the archive message; otherwise the message stays as it is.
Do not change `UnknownItem`, the domain, the contract or any existing test. The new test archives in its own
Spring context (`@DirtiesContext` or a fresh context) so other tests keep the seed.

### AUTO-20261210-13 — Say a restored id is already in the wardrobe, not that it does not exist
- status: todo
- size: S
- paths: `app/src/main/java/wardrobe/app/web/ArchiveController.java`, `app/src/test/java/wardrobe/app/RestoreActiveItemApiTest.java`, `DECISIONS.md`
- verify: `./gradlew :app:test --tests 'wardrobe.app.RestoreActiveItemApiTest'`
- expect: green; `POST /archive/office-blue-cotton-shirt/restore` on the seed (the shirt is not archived) answers 404 `UNKNOWN_ITEM` with message `item office-blue-cotton-shirt is not in the archive; it is in the wardrobe`; `POST /archive/no-such-thing/restore` still answers `no item with id no-such-thing`; a restore of an archived item still answers 200; every existing test unchanged and green
- source: docs/backlog/proposals/2026-12-10-user.md#2
- added: 2026-12-10

Why: `POST /archive/{id}/restore` for a shirt that hangs in the wardrobe (a second tap, a stale archive screen) answers «no item with id office-blue-cotton-shirt» — while `GET /items` lists it. `ArchiveController.restore` passes the domain's `UnknownItem` through to the generic message.

Decision (without Aika): keep 404 `UNKNOWN_ITEM`; when the id is an active item (`catalog.find(id)` present), answer
the message `item <id> is not in the archive; it is in the wardrobe`; not taken: answering 200 with the item (it
hides that the screen was stale); undo: remove the check in `ArchiveController.restore`. Add this bullet to
`DECISIONS.md` under `## Backlog run (December 2026)`.

In `ArchiveController.restore`, catch the `UnknownItem` from `catalog.restore`, and if `catalog.find(id)` is
present answer the 404 with the new message (an `ErrorView` with `ErrorView.UNKNOWN_ITEM` through a small exception
handled in this controller, or a `ResponseEntity`); otherwise rethrow. If the first proposal of this file is
already merged, its archive check in `ApiErrors` stays as it is. Do not change the domain, the contract or any
existing test.

### AUTO-20261210-14 — Name the existing collection by its own name when a new name is taken
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/collection/DuplicateCollectionName.java`, `domain/src/main/java/wardrobe/domain/collection/CollectionStore.java`, `app/src/main/java/wardrobe/app/catalog/InMemoryCollectionStore.java`, `domain/src/test/java/wardrobe/domain/collection/DuplicateNameMessageTest.java`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.collection.*' && ./gradlew :app:test --tests 'wardrobe.app.Collection*'`
- expect: green; with the seed collection «Выходные», creating «выходные» throws `DuplicateCollectionName` whose message is `another collection is already called "Выходные"`; renaming «Лето» to «ОФИС» gives `another collection is already called "Офис"`; `name()` is still the name asked for and `holder()` still the holder's id; every existing test unchanged and green
- source: docs/backlog/proposals/2026-12-10-user.md#3
- added: 2026-12-10

Why: `POST /collections {"name":"выходные"}` answers `collection vykhodnye is already called "выходные"` (`DuplicateCollectionName.java:9`): a slug the person never typed, and the person's own spelling given as the other collection's name. `CollectionsController.duplicateName` sends `e.getMessage()` as is.

Decision (without Aika): the message names the existing collection by its stored name, `another collection is
already called "<holder's name>"`; not taken: the slug, the spelling asked for; undo: the message in
`DuplicateCollectionName`. Add this bullet to `DECISIONS.md` under `## Backlog run (December 2026)`.

Add a third constructor argument, the holder's name (`String holderName`, with an accessor), and build the message
from it. Pass `other.name()` at both throws in `CollectionStore` (`insert` and `rename`), and wherever
`InMemoryCollectionStore` throws it (it may only call the defaults; check). No test constructs the exception today
(`grep -rn "new DuplicateCollectionName" */src/test`); if one does by the time you run, keep a two-argument
constructor that uses the asked name. The new test uses `FakeCollectionStore` or `CollectionBook` as
`CollectionBookTest` does.

### AUTO-20261210-15 — Refuse an item name longer than 80 characters
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/card/ConfirmCard.java`, `app/src/main/java/wardrobe/app/web/AddItemController.java`, `domain/src/test/java/wardrobe/domain/card/ConfirmCardNameTest.java`, `app/src/test/java/wardrobe/app/AddItemNameApiTest.java`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.card.*' && ./gradlew :app:test --tests 'wardrobe.app.AddItem*'`
- expect: green; `ConfirmCard.MAX_NAME` is 80; a name of 80 code points (Cyrillic) is confirmed; 81 code points, or a name containing a newline or a tab inside it, is refused with `IllegalArgumentException` naming `name`; `POST /items` with a 500-letter name answers 400 `BAD_REQUEST` with `fields: ["name"]` and adds nothing (`GET /items` length unchanged); a complete card with a normal name still answers 201; every existing test unchanged and green
- source: docs/backlog/proposals/2026-12-10-user.md#4
- added: 2026-12-10

Why: `POST /items` took a name of 500 letters (`"aaaa…"`) and answered 201; collections stop at 40 (`ItemCollection` `MAX_NAME`), items have no bound (`ConfirmCard.java` checks only that the name is not blank). One paste of a whole model answer into the name field becomes the item's name in every list, outfit and collection.

Decision (without Aika): an item name has 1–80 code points after trimming and no control characters
(`Character.isISOControl`), checked in `ConfirmCard` so add and edit share it; a breach is 400 `BAD_REQUEST` with
`fields: ["name"]`; not taken: 40 as for collections (real names run longer), cutting the name to fit (a guess,
intent 01 invariant 5); undo: remove the check in `ConfirmCard.confirm`. Add this bullet to `DECISIONS.md` under
`## Backlog run (December 2026)`, and note that the contract's `NewItem.name` `maxLength: 80` is left to a run
allowed to edit `api/openapi.yaml`.

Read `ConfirmCard.java`, `EditCard.java` (it goes through `ConfirmCard`), `AddItemController.java` (its
`BadValues` and handlers) and `ItemCollection.checkedName` (the collection rule, for the code-point count). Check
the name after the existing unknown-field check (an incomplete card still answers `INCOMPLETE_CARD` first). Map the
refusal in `AddItemController` to 400 `BAD_REQUEST` with `fields: ["name"]` and a message `name: an item name has
1–80 characters and no line breaks`. Seed names are all shorter; do not change them, the contract or any existing
test.

### AUTO-20261211-1 — Trim no-break spaces at the edges of a collection name
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/collection/ItemCollection.java`, `domain/src/test/java/wardrobe/domain/collection/ItemCollectionNoBreakSpaceNameTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.collection.ItemCollectionNoBreakSpaceNameTest'`
- expect: green; `ItemCollection.checkedName(" Офис")`, `checkedName("Офис ")` and `checkedName(" Офис ")` return `Офис`, so `nameKey(" Офис")` equals `nameKey("Офис")` (a `DUPLICATE_NAME`); a no-break space inside a name («Лето 2026» with U+00A0) stays. The new cases fail before the fix.
- source: issue#249#1
- added: 2026-12-11
- priority: bug

Why: `domain/src/main/java/wardrobe/domain/collection/ItemCollection.java` `trimmable()` uses `Character.isWhitespace`, which excludes the no-break spaces U+00A0, U+2007 and U+202F, so `checkedName(" Офис")` returns `" Офис"`. It does not clash with «Офис», and two cards whose titles look the same can exist. This is the same class of problem as AUTO-20261209-17, and the same on `main` (`strip()`). Found by the dim=deep review of AUTO-20261209-17 (PR #244), 2026-12-11; not a regression of that PR.

In `ItemCollection.trimmable()`, also treat `Character.isSpaceChar(codePoint)` as trimmable at the edges (it covers the no-break spaces). Inner spaces stay as they are.

### AUTO-20261211-2 — Client: Russian titles for DUPLICATE_NAME, UNKNOWN_COLLECTION and INCOMPLETE_CARD
- status: todo
- size: S
- paths: `client/src/errors.ts`, `client/test/errors-collection-titles.test.mjs`, `DECISIONS.md`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/errors-collection-titles.test.mjs test/errors.test.mjs && npx tsc --noEmit`
- expect: green; `errorText` gives `DUPLICATE_NAME` → «Это название уже занято», `UNKNOWN_COLLECTION` → «Такой подборки нет», `INCOMPLETE_CARD` → «Карточка заполнена не до конца», each with the server's message as the detail; none of the three is `FALLBACK_TITLE`; the new test fails before the change
- source: docs/backlog/proposals/2026-12-11-analyst.md#1
- added: 2026-12-11

Why: `api/openapi.yaml:2080` lists ten `Error` codes, `client/src/errors.ts:16-25` titles five of them, so a taken collection name, a deleted collection and an incomplete card all show «Что-то пошло не так». The queued AUTO-20261206-4 expects «every code has its own entry in `ERROR_TITLES`» but tells its executor to add only `NOT_FOUND` and `METHOD_NOT_ALLOWED` and «change nothing else» — its own test cannot pass while these three are missing. WR-152/WR-153 each say «add … if missing», so whichever runs first would choose the wording alone.

Decision (without Aika): titles «Это название уже занято» (DUPLICATE_NAME), «Такой подборки нет» (UNKNOWN_COLLECTION),
«Карточка заполнена не до конца» (INCOMPLETE_CARD); not taken: «Такая подборка уже есть» for DUPLICATE_NAME (the
server also sends DUPLICATE_NAME on `POST /items` when no free item id is left, AUTO-20261210-3, so the title must not
speak of collections only), leaving the fallback; undo: delete the three entries. Add this bullet to `DECISIONS.md`
under `## Backlog run (December 2026)`.

Read `client/src/errors.ts` and `client/test/errors.test.mjs`. Add the three entries to `ERROR_TITLES` beside the other
server codes (the client calls a collection «подборка», see `client/src/screens/`); change nothing else in
`errors.ts`. Write the new test file in the style of `errors.test.mjs` (build an `ApiError` per code, check
`errorText(...).title` and that the detail is the message). Do not edit existing tests.

### AUTO-20261211-3 — POST /items refuses a null inside seasons instead of dropping it
- status: todo
- size: S
- paths: `app/src/main/java/wardrobe/app/web/AddItemController.java`, `app/src/test/java/wardrobe/app/AddItemNullSeasonTest.java`, `DECISIONS.md`
- verify: `./gradlew :app:test --tests 'wardrobe.app.AddItemNullSeasonTest' --tests 'wardrobe.app.AddItemApiTest' --tests 'wardrobe.app.AddItemUnknownKeyTest'`
- expect: green; a complete card with `"seasons": [null, "SUMMER"]` and one with `"seasons": [null]` each answer 400 `BAD_REQUEST` whose `fields` is `["seasons"]` (not 201 with only SUMMER, not 400 `INCOMPLETE_CARD`), and `GET /items` has no new item; the same card with `"seasons": ["SUMMER"]` still answers 201; bodies valid against `Error`/`Item`; the new test fails before the change
- source: docs/backlog/proposals/2026-12-11-analyst.md#2
- added: 2026-12-11
- priority: bug

Why: `app/src/main/java/wardrobe/app/web/AddItemController.java:93-94,104-107` — `word(...)` returns empty for `null`, so a `null` season is silently dropped (the item is saved with fewer seasons than sent; with `[null]` the person is told seasons are «still unknown» though they sent a value). The contract's `NewItem.seasons` items are season names, never null, and `ShouldBuyController.java:109-110` already refuses `seasons` containing null — the same body shape gets two answers.

Decision (without Aika): a `null` element of `seasons` on `POST /items` is a 400 `BAD_REQUEST` with `fields: ["seasons"]`;
not taken: keep dropping it (a value the person sent is lost, intent 01 invariant 5), also refusing a season named twice
as `ShouldBuyController` does (a set collapses it harmlessly; wider change); undo: remove the null check in
`corrections`. Add this bullet to `DECISIONS.md` under `## Backlog run (December 2026)`.

In `corrections`, when `body.seasons` contains `null`, add `"seasons"` to `bad` (once, like `word` does) so the
existing `BadValues` 400 answers it; other keys are unchanged (a `null` top-level value still means «not given»). The
new test is a `@SpringBootTest` over real HTTP in the style of `AddItemUnknownKeyTest`, in its own context so the seed
of other tests is kept. Do not touch `ApiErrors.java`, other controllers, or existing tests.

### AUTO-20261211-4 — Screenshot one catalogue entry with --entry
- status: todo
- size: S
- paths: `client/scripts/screenshot.mjs`, `client/test/screenshot-entry-args.test.mjs`, `DECISIONS.md`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/screenshot-entry-args.test.mjs test/screenshot-args.test.mjs`
- expect: green; `parseScreenshotArgs(['WR-140', '--route', '/#/sheet', '--entry', 'new-card'], root).entry` is `'new-card'`; without `--entry` the result has no `entry` key at all (the existing deep-equal test stays green); `--entry` with no value, an empty value or a value that is not lower-case letters, digits and dashes throws with the usage line
- source: docs/backlog/proposals/2026-12-11-analyst.md#3
- added: 2026-12-11

Why: `npm run screenshot -- <id> --route '/#/sheet'` shoots only the top of the catalogue, so four UI tasks in one day (WR-128, WR-130, WR-131, WR-133; `DECISIONS.md`, «the screenshot» bullets) each wrote the same workaround and shipped `look` shots instead of the PNG their task names. 38 queued tasks still name that command (`grep -c 'screenshot -- WR' docs/backlog/QUEUE.md`).

Decision (without Aika): `screenshot.mjs` gets `--entry <slug>`, which shoots the element `[data-testid="sheet-<slug>"]`
(scrolled into view) instead of the viewport; not taken: a full-page shot (the catalogue is long, the entry tiny in
it), changing every queued task's command (the queue is Aika's); undo: remove the option. Add this bullet to
`DECISIONS.md` under `## Backlog run (December 2026)`.

Read `client/scripts/screenshot.mjs` and how `client/scripts/look.mjs` shoots a catalogue entry (`SHEET_ENTRY_PREFIX`,
`scrollIntoViewIfNeeded`). In `parseScreenshotArgs` accept `--entry <slug>` (`/^[a-z0-9]+(?:-[a-z0-9]+)*$/`) and add
`entry` to the result only when given; extend `USAGE`. In the main block, when `args.entry` is set, wait for that
element (timeout as for the screen) and save `locator.screenshot({ path: args.out })`; otherwise keep
`page.screenshot`. Change no other script and no existing test; do not touch `package.json`.

### AUTO-20261211-5 — CategoryTabs writes a tab's count like StatTile, «1 234»
- status: todo
- size: S
- paths: `client/src/ui/categoryTabs.ts`, `client/src/ui/CategoryTabs.tsx`, `client/test/category-tabs-count.test.mjs`, `DECISIONS.md`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/category-tabs-count.test.mjs test/category-tabs.test.mjs test/stat-tile.test.mjs && npx tsc --noEmit`
- expect: green; `tabCountText(1234)` is `'1 234'`, `tabCountText(0)` is `'0'`, and `-1`, `1.5`, `NaN` throw `RangeError`; `CategoryTabs.tsx` renders the count and its `accessibilityLabel` through `tabCountText`; `tabCells` output is unchanged (its test still green)
- source: docs/backlog/proposals/2026-12-11-analyst.md#4
- added: 2026-12-11

Why: `client/src/ui/CategoryTabs.tsx:31,36` prints `{count}` as a raw number, while `client/src/ui/statTile.ts:8-16` (WR-129) writes counts with Russian digit groups and refuses a negative or fractional count — two rules for one count text, and a tab with 1234 items reads «1234» beside a tile reading «1 234». One rule lives in one place (CLAUDE.md).

Decision (without Aika): a tab count is written by `numberText` of `statTile.ts`; not taken: leaving raw numbers,
moving `numberText` to a new shared file (a rename of WR-129's export); undo: render `{count}` again. Add this bullet to
`DECISIONS.md` under `## Backlog run (December 2026)`; the PR says «вид проверяет Aika» for the digit grouping.

In `categoryTabs.ts` add `export function tabCountText(count: number): string` that returns `numberText(count)` (import
from `./statTile.ts`); do not add the text to `TabCell` (the existing test pins that the count is not part of a cell).
Use it in `CategoryTabs.tsx` for the shown count and the accessibility label. New test file only; do not edit
existing tests.

### AUTO-20261211-6 — The SEASON tick of an outfit names the season every item shares
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/match/SeasonRule.java`, `domain/src/main/java/wardrobe/domain/outfit/Explain.java`, `domain/src/test/java/wardrobe/domain/outfit/ExplainSeasonReasonTest.java`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.outfit.ExplainSeasonReasonTest' --tests 'wardrobe.domain.outfit.ExplainTest' --tests 'wardrobe.domain.match.SeasonRuleTest'`
- expect: green; for trousers (WINTER, SPRING, AUTUMN), a tee (SPRING, SUMMER, AUTUMN), loafers (SPRING, SUMMER, AUTUMN) and a coat (WINTER, AUTUMN) the SEASON line of `Explain.outfit` is ✓, code SHARED_SEASON, reason `all are worn in AUTUMN`; for two items the reason is today's `both are worn in …`; for a light coat (SPRING, AUTUMN), a linen dress (SUMMER, AUTUMN) and sandals (SPRING, SUMMER) — pairs share, all three do not (AUTO-20261202-12) — the line stays ✓ with today's joined pair reasons
- source: docs/backlog/proposals/2026-12-11-user.md#1
- added: 2026-12-11

Why: `POST /outfits/check` with `office-navy-wool-trousers`, `weekend-navy-striped-tee`, `office-black-loafers`, `office-camel-wool-coat` (sample wardrobe) answers SEASON ✓ «both are worn in SPRING; both are worn in WINTER; both are worn in AUTUMN»: «both» for four items, and spring and winter named though the coat is no spring item and the tee no winter one — only AUTUMN is shared by all. `Explain.ruleLine` joins each pair's `SeasonRule` reason (`Explain.java`, «its reason the pairs' distinct reasons joined»), and `SeasonRule` names the first shared season of a pair only

Read `domain/.../match/SeasonRule.java`, `domain/.../outfit/Explain.java` and `ExplainTest.java` first. In
`SeasonRule` add a public static `EnumSet<Season> sharedByAll(List<Item> items)` (the seasons every item has; empty
for an empty list) — the season logic stays in the season rule (one rule in one place). In `Explain.ruleLine`, only for
`WhyLine.Rule.SEASON`, when the line goes, has more than two items and `sharedByAll` is not empty, the reason is
`"all are worn in " + <the shared seasons in enum order joined with " and ">` (e.g. `all are worn in WINTER and
AUTUMN`); otherwise the reason is today's. Code, items and `goes` do not change; no other rule's line changes. Update
the Javadoc of `Explain` (one sentence). New test file only; do not edit existing tests (none pins the joined season
reason: `grep -rn "both are worn" */src/test` is empty on 11 December). Add a bullet to `DECISIONS.md` under
`## Backlog run (December 2026)`: the wording, not taken: listing pair reasons (misleading with 3+ items), naming
every season of every item; undo: drop the SEASON branch in `Explain.ruleLine`.

### AUTO-20261211-7 — StatTile's label agrees with its number
- status: todo
- size: S
- paths: `client/src/ui/statTile.ts`, `client/src/ui/StatTile.tsx`, `client/src/screens/Sheet.tsx`, `client/test/stat-label.test.mjs`, `DECISIONS.md`
- verify: `cd client && node --test test/stat-label.test.mjs test/stat-tile.test.mjs && npx tsc --noEmit`
- expect: green; `statLabel(1, F)` → «вещь не надевалась», `statLabel(3, F)` → «вещи не надевались», `statLabel(1234, F)` → «вещи не надевались», `statLabel(11, F)` and `statLabel(0, F)` → «вещей не надевались» for `F = ['вещь не надевалась', 'вещи не надевались', 'вещей не надевались']`; a plain string label is returned as is; the `#/sheet` entry shows «1 234» over «вещи не надевались»
- source: docs/backlog/proposals/2026-12-11-user.md#2
- added: 2026-12-11

Why: `client/src/screens/Sheet.tsx:193` shows `<StatTile value={1234} label="вещей не надевались" />` — «1 234 вещей», which no Russian reader writes; `StatTile` (`client/src/ui/StatTile.tsx`) takes one fixed `label`, so the screens that will use it («Итоги месяца», «Календарь образов») print «1 образов записано» or «3 вещей не надевались» for counts the server sends

Read `client/src/plural.ts` (`plural`, `PluralForms`) and `client/src/ui/statTile.ts` first. In `statTile.ts` add
`statLabel(n: number, label: string | PluralForms): string` — a string is returned as is; three forms are chosen
with `plural(n, …)` of `plural.ts` (no second plural rule). `StatTile` accepts `label: string | PluralForms`; with a
number value it shows `statLabel(value, label)`, with a node value and forms it shows the `many` form. In
`Sheet.tsx` the 1234 entry passes the three forms above and the 14 entry `['образ записан', 'образа записано',
'образов записано']`. New test file only; `stat-tile.test.mjs` stays unchanged. The `#/sheet` shot changes: list it
as «вид проверяет Aika» in the PR. One `DECISIONS.md` bullet under `## Backlog run (December 2026)`: forms passed by
the caller, not taken: a fixed label (wrong forms), the tile building the words itself; undo: `label: string` again.

### AUTO-20261211-8 — Pin that a casual scarf with office clothes stays a formality clash, and record it
- status: todo
- size: S
- paths: `domain/src/test/java/wardrobe/domain/match/FormalityAccessoryTest.java`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.match.FormalityAccessoryTest'`
- expect: green; `new FormalityRule().judge(scarf, trousers)` for an ACCESSORY of formality CASUAL and a BOTTOM of formality BUSINESS gives `goes == false`, code STEPS_APART, and the same both ways round; an ACCESSORY of SMART_CASUAL with the same trousers goes (CLOSE_ENOUGH); `DECISIONS.md` has the bullet
- source: docs/backlog/proposals/2026-12-11-user.md#3
- added: 2026-12-11

Why: `POST /outfits/check` with `office-yellow-silk-blouse`, `office-grey-wool-trousers`, `office-black-loafers`, `weekend-grey-checked-scarf` answers «Grey wool trousers and Grey checked wool scarf do not go: formality BUSINESS and CASUAL are 2 steps apart (at most 1)». A person wears a warm scarf over office clothes all winter, and the ranking already leaves accessories out of SAME_FORMALITY (`RankCriterion`, DECISIONS.md) — the rule and the ranking disagree, and nothing records that it is on purpose

Decision (without Aika): an ACCESSORY's formality is judged by `FormalityRule` like any item's; not taken: skipping
accessories in `FormalityRule` (changes intent 01, invariant 4, so it needs an ADR first); undo: write that ADR and
add the skip, changing this test with it. Add this bullet to `DECISIONS.md` under `## Backlog run (December 2026)`,
naming the scarf example and the SAME_FORMALITY difference so Aika sees both in one place. Read
`domain/.../match/FormalityRule.java` and `FormalityRuleTest.java` (for how items are built) first. Test only: do not
change `FormalityRule` or any existing test.

### AUTO-20261211-9 — Move the move-words table into statusSwitch.ts
- status: todo
- size: S
- paths: `client/src/items.ts`, `client/src/ui/statusSwitch.ts`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test && npx tsc --noEmit`
- expect: green; `MOVE_LABEL` is declared only in `client/src/ui/statusSwitch.ts`; `client/src/items.ts` no longer declares or exports it
- source: docs/backlog/tech-debt/2026-12-11-WR-134-1.md#1
- added: 2026-12-11

Why: `client/src/ui/statusSwitch.ts` — WR-134 was to move `MOVE_LABEL` from `items.ts` into the switch, but `items.ts` was outside its paths, so `statusSwitch.ts` re-exports it (DECISIONS.md, WR-134); found by WR-134, executor, 2026-12-11

Move the `MOVE_LABEL` declaration (with its doc comment) from `items.ts` into `statusSwitch.ts`, replacing the
re-export. No other file imports it from `items.ts` (`ItemDetails.tsx` already takes it from `statusSwitch.ts`).

### AUTO-20261212-1 — Refuse a collection name that holds a lone UTF-16 surrogate
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/collection/ItemCollection.java`, `domain/src/test/java/wardrobe/domain/collection/ItemCollectionSurrogateNameTest.java`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.collection.ItemCollectionSurrogateNameTest' --tests 'wardrobe.domain.collection.ItemCollectionEdgeNameTest' --tests 'wardrobe.domain.collection.ItemCollectionTest'`
- expect: green; `ItemCollection.checkedName("\uD800")`, `checkedName("x\uD800")`, `checkedName("\uDC00x")` and `checkedName("a\uDC00b")` throw `IllegalArgumentException`; a well-formed pair (an emoji such as `"👗"`, England's flag with its tag characters) is still accepted; the new refusal cases fail before the fix; `ItemCollectionEdgeNameTest` and `ItemCollectionTest` still green
- source: docs/backlog/proposals/2026-12-11-summary.md#1
- added: 2026-12-12
- priority: bug

Why: `ItemCollection.checkedName` (`ItemCollection.java:47`) checks length, controls and visibility by code point, and a lone surrogate is its own code point of type SURROGATE, so it passes: `checkedName("\uD800")` returns `"\uD800"`. A JSON body can carry one as `"\ud800"`; it shows as «�», and two names with different lone surrogates both look like «�» yet do not clash. Found by the deep review of AUTO-20261209-17 (PR #244); issue #246

Decision (without Aika): a collection name that contains a lone (unpaired) UTF-16 surrogate anywhere is refused with
`IllegalArgumentException` (the REST layer already turns it into 400); not taken: replacing lone surrogates with
U+FFFD and accepting the name (silently changes what was sent), leaving it as is; undo: remove the one check in
`checkedName`. Add this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`, prefixed
`AUTO-<this task's id>:`.

Read `ItemCollection.checkedName` and its javadoc, and `ItemCollectionEdgeNameTest` for the style of the tests. In
`checkedName`, after trimming, refuse the name when any of its code points has
`Character.getType(cp) == Character.SURROGATE` (a well-formed pair is one supplementary code point, so only lone
halves match), with a message such as "a collection name has no unpaired surrogate"; mention it in the javadoc's
list of refusals. Write `ItemCollectionSurrogateNameTest` with the four refused names and two accepted ones from
`expect`. Do not change trimming, `nameKey` or any other class.

### AUTO-20261212-2 — Resolve unknown routes in App's go/reset, so the history never holds an unregistered route
- status: todo
- size: S
- paths: `client/App.tsx`, `client/src/nav.ts`, `client/test/nav.test.mjs`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; a new nav test shows that a move to an unregistered name ends at the fallback route, with a history of one entry for it, not two
- source: issue#269#1
- added: 2026-12-12

Why: `client/App.tsx:40` — `go(r)` pushes `r` as it is. On the home screen (WR-142), the «Собрать образ» and «Сборы в поездку» tiles go to `builder` / `trip`, which are not registered yet. The app renders the default screen under the name `builder` and writes `#/builder`. The hashchange then resolves that to `home` and resets the whole history, so the screen mounts twice (two fetches) and «назад» loses its place. BottomNav avoids this by calling `known()` first; `go`/`reset` do not. Found by WR-142, reviewer (dim=deep), 2026-12-12.

Run the route through `known()` (`resolveRoute` with `DEFAULT_ROUTE`) inside `go` and `reset` in `App.tsx`, or add a pure helper to `nav.ts` that does it and test it in `nav.test.mjs`. A move to an unknown name should then act like a move to the default route.

### AUTO-20261212-3 — Wire the item card's «все N» to the outfit builder and load the item by GET /items/{id}
- status: todo
- size: S
- paths: `client/src/screens/ItemScreen.tsx`, `client/test/item-screen-builder.test.mjs`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; pressing «все N» on the card goes to `{name:'builder', param:<item id>}`; the item comes from `getItem`
- source: docs/backlog/tech-debt/2026-12-12-WR-146-2.md#1
- added: 2026-12-12

Why: `client/src/screens/ItemScreen.tsx` — WR-146 gave `ItemDetails` an `onOpenBuilder` prop, but the route screen

  (outside WR-146's paths) does not pass it, so «все N» does nothing; it also still finds the item in `GET /items`
  though `getItem` now exists. Found by WR-146, executor, 2026-12-12.

In `ItemScreen`, pass `onOpenBuilder={() => go({ name: 'builder', param: item.id })}` to `ItemDetails` (once a
`builder` route exists; until then it lands on the default route) and load the item with `getItem` of
`client/src/api/items.ts`, keeping the late-answer guards of AUTO-20261126-4/5 and their tests green.

### AUTO-20261212-4 — Remove or reuse describeItem now that the item card shows chips
- status: todo
- size: S
- paths: `client/src/details.ts`, `client/test/details.test.mjs`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; no unused module left in `client/src`
- source: docs/backlog/tech-debt/2026-12-12-WR-146-3.md#1
- added: 2026-12-12

Why: `client/src/details.ts` — WR-146 reworked `ItemDetails` to the mockup's chips, so `describeItem` (rows with

  colour, pattern and the formality hint) is used by no screen any more. Found by WR-146, executor, 2026-12-12.

Either delete `details.ts` and its test (if no screen needs colour and pattern rows), or show its rows in a
collapsed «Подробнее» on the card. Decide by the easiest to undo and write it in DECISIONS.md.

### AUTO-20261212-5 — The item card's ✓ partner is one the server lets you wear with the item
- status: todo
- size: S
- paths: `client/src/api/itemCard.ts`, `client/test/item-card-wearable-partner.test.mjs`, `DECISIONS.md`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/item-card-wearable-partner.test.mjs test/item-card.test.mjs && npx tsc --noEmit`
- expect: green; when the first partners of `goes` get a `POST /outfits/check` verdict with a `TWO_OF_A_KIND` or `DRESS_WITH_SEPARATES` problem, the ✓ line names the first later partner whose verdict has neither; when none of the first five has such a clean verdict there is no ✓ line (the ✗ line is unchanged); `goesCount` is still `matches.goes.length`; the new test fails before the change; `item-card.test.mjs` stays green unchanged
- source: docs/backlog/proposals/2026-12-12-analyst.md#1
- added: 2026-12-12
- priority: bug

Why: `client/src/api/itemCard.ts:102,105` takes `matches.goes[0]` as the ✓ line of «С чем носить». `GET /items/{id}/matches` is the pair rules only (`app/src/main/java/wardrobe/app/web/MatchesController.java:49-55`, pinned by `MatchesApiTest.verdictsAndReasonsAreTheDomainsOwn`), while `domain/src/main/java/wardrobe/domain/outfit/OutfitCheck.java:49,59` forbids two tops and a dress with a top or a bottom. Run against the sample wardrobe (`SPRING_PROFILES_ACTIVE=sample`): for all 16 tops the first `goes` partner is another TOP (e.g. `office-white-cotton-shirt`: 6 of its 27 `goes` are tops), and in the default seed `green-dress` «goes» with `white-shirt`. The card (WR-146) therefore says ✓ «wear this shirt with that shirt».

Decision (without Aika): the card walks `matches.goes` in order and checks at most the first five partners one by one with
`checkOutfit([item.id, partner.id])` (it already calls it for the ✓ line); the first whose verdict has no problem with
code `TWO_OF_A_KIND` or `DRESS_WITH_SEPARATES` gives the ✓ line (its COLOUR line, as now); none → no ✓ line. `/matches`
itself stays pair-only, and «все N» still counts its `goes`. Not taken: filtering `/matches` on the server (breaks an
existing pinned test and the contract text «both lists hold the CLEAN items»), the client deciding slots itself from
`type` (a rule re-implemented on the client), `GET /items/{id}/outfits` (answers 409 for an item that is not clean, and
the card is opened for items in the wash). Undo: take `matches.goes[0]` again. Add this bullet to `DECISIONS.md` under
`## Backlog run (December 2026)`.

Read `client/src/api/itemCard.ts` (`partnerLine`, `loadCardExtras`), `client/src/api/outfits.ts` (`OutfitVerdict`,
`OutfitProblem`) and `client/test/item-card.test.mjs` (its `fakeFetch` and `why` helpers; copy what you need into the
new file — do not import from or edit the existing test). Read the problem codes from the verdict; never compare
`type`s on the client. Keep the ✗ line and the call order otherwise as they are: the existing test expects the checks
`[j,t]` and `[j,w]` when the first partner is fine.

### AUTO-20261212-6 — The item card keeps «since» when one partner check fails
- status: todo
- size: S
- paths: `client/src/api/itemCard.ts`, `client/test/item-card-partial.test.mjs`, `DECISIONS.md`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/item-card-partial.test.mjs test/item-card.test.mjs && npx tsc --noEmit`
- expect: green; with history and matches answered and `POST /outfits/check` answering 500 (or 404) for one partner, `loadCardExtras` resolves with `since` from the history, the right `goesCount` and only the other partner's line; with every check failing it resolves with `lines: []`; a failing history or matches call still rejects with `ApiError` (the existing test stays green); the new test fails before the change
- source: docs/backlog/proposals/2026-12-12-analyst.md#2
- added: 2026-12-12

Why: `client/src/api/itemCard.ts:101-110` awaits the pair checks with `Promise.all`, and `client/src/screens/ItemDetails.tsx:47-49` turns any rejection into no extras at all. One partner archived between `GET /matches` and `POST /outfits/check` (or one dropped request) therefore hides «с 1 декабря», «все N» and both partner lines, though the history answered fine.

Decision (without Aika): a pair check that fails gives no line for that partner and nothing else changes; history and
matches stay required. Not taken: retrying the check (more calls, same outcome when the partner is gone), showing an
error line in «С чем носить» (a new look). Undo: `Promise.all` without the per-check catch. Add this bullet to
`DECISIONS.md` under `## Backlog run (December 2026)`.

Catch per partner check (e.g. a small `try/catch` in `partnerLine` returning `null`), not around the whole function.
If the task «The item card's ✓ partner is one the server lets you wear with the item» has landed, a failed check of a
✓ candidate counts as "not this one" and the walk goes on. New test file only.

### AUTO-20261212-7 — The avatar's default outfit prefers what the server calls wearable
- status: todo
- size: S
- paths: `client/src/avatar/outfit.ts`, `client/test/avatar-wearable-pick.test.mjs`, `DECISIONS.md`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/avatar-wearable-pick.test.mjs test/avatar.test.mjs && npx tsc --noEmit`
- expect: green; with no route param, a TOP with `status: 'CLEAN', wearable: false` is passed over for a later TOP with `wearable: true`; a TOP with `status: 'IN_WASH', wearable: true` is picked first; items without `wearable` (an older server, as in `avatar.test.mjs`) are picked as today; the new test fails before the change
- source: docs/backlog/proposals/2026-12-12-analyst.md#3
- added: 2026-12-12

Why: `client/src/avatar/outfit.ts:44-45` picks «clean ones first» by `i.status === 'CLEAN'`, the only place left in `client/src` that decides wearability from the status (`grep -rn "=== 'CLEAN'" client/src`). Since WR-110/WR-139 the server sends `wearable` (`Item.availableForOutfit()`), and `client/src/items.ts` says nothing is to be decided from `status` when the server has said it (one rule in one place, CLAUDE.md).

Decision (without Aika): prefer `wearable === true`; only when the server did not send `wearable` (`null` or absent)
fall back to `status === 'CLEAN'`, so old servers and the existing test behave as before. Not taken: `wearable` only
(breaks the existing test, whose items carry no `wearable`), leaving it. Undo: one line in `outfitRequest`. Add this
bullet to `DECISIONS.md` under `## Backlog run (December 2026)`.

Change only the default pick in `outfitRequest`; named ids keep their order. Do not edit `avatar.test.mjs`.

### AUTO-20261212-8 — The outfit of the day also says why it suits the occasion and the weather (вид проверяет Aika)
- status: todo
- size: S
- paths: `client/src/home.ts`, `client/src/screens/Home.tsx`, `client/test/home-checks.test.mjs`, `DECISIONS.md`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/home-checks.test.mjs test/home.test.mjs && npm test`
- expect: green; `todayChecks(checks)` keeps the lines whose `check` is OCCASION, SEASON, OUTERWEAR, FABRIC or SHOES, in the server's order, and drops the rest (PREFILTER, ACCENTS, COMPLETE, ACCESSORIES, REPEAT, PAIRS); the home card's `WhyItFits` shows the `why` lines and then these, each worded by `checkText` of `client/src/checks.ts`; the PR says «draft — вид проверяет Aika»
- source: docs/backlog/proposals/2026-12-12-analyst.md#4
- added: 2026-12-12

Why: `client/src/screens/Home.tsx:90-95` words only `suggestion.why` (the pair rules: formality, colour, pattern, season, clean). The outfit was picked by `GET /outfits/today` for the chosen occasion and weather (`client/src/api/outfits.ts:219`), and its `checks` (`Suggestion.checks`, `client/src/api/outfits.ts:27`) say why it suits them — but the card never shows them, so «Образ на сегодня» for «офис, 0°, снег» never says the coat or the shoes were chosen for the weather. Intent 01: every suggested outfit says why it fits.

Decision (without Aika): show the five checks about today's question after the rule lines; not taken: every check
(PAIRS repeats the `why` lines, PREFILTER and COMPLETE say nothing about this outfit to a person), a separate block
(a new look). Undo: drop `todayChecks` from the card. Add this bullet to `DECISIONS.md` under
`## Backlog run (December 2026)`.

`todayChecks` is pure (in `home.ts`); the screen maps each kept line through `checkText(line, itemsById)` to a
`RuleLine` `{ rule: title, fits: line.goes, reason: text }`. No new component, no DESIGN.md change; new test file only.

### AUTO-20261212-9 — Home says the weather is a guess until it is chosen (вид проверяет Aika)
- status: todo
- size: S
- paths: `client/src/home.ts`, `client/src/screens/Home.tsx`, `client/test/home-weather-hint.test.mjs`, `DECISIONS.md`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/home-weather-hint.test.mjs test/home.test.mjs && npm test`
- expect: green; `weatherHint(false)` is «погода примерная — нажми, чтобы указать» and `weatherHint(true)` is `null`; the home screen shows the hint under `WeatherStrip` until the person taps any weather chip (a preset, «дождь» or «снег»), then never again on that screen; the PR says «draft — вид проверяет Aika»
- source: docs/backlog/proposals/2026-12-12-analyst.md#5
- added: 2026-12-12

Why: `client/src/screens/Home.tsx:53` starts from `DEFAULT_PRESET` (8°, no rain; `DECISIONS.md`, WR-128) and the strip prints «Сб, 12 декабря · Алматы · 8° без осадков» as if it were today's weather, and the outfit of the day is chosen for it. There is no weather source in version 1 (intent 01, out of scope), so the number is a default, not a fact; intent 01, invariant 5: what nobody gave is not presented as known.

Decision (without Aika): keep the default (the server needs a temperature to suggest) and say under the strip that it
is approximate until chosen; not taken: no outfit until the weather is chosen (an empty home every morning), a word
inside `WeatherStrip` (a DESIGN.md component's look is Aika's), remembering the choice (needs storage). Undo: remove
the hint line. Add this bullet to `DECISIONS.md` under `## Backlog run (December 2026)`.

The hint is a small `Text` in `xs` `ink-soft` (tokens only) below the strip; a `weatherChosen` state in the screen
becomes true on any weather chip's press (not on an occasion chip). Pure `weatherHint` in `home.ts`; new test file only.

### AUTO-20261212-10 — Key WhyItFits lines by position, not by rule title
- status: todo
- size: S
- paths: `client/src/ui/WhyItFits.tsx`, `client/src/screens/Builder.tsx`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; `WhyItFits` renders two lines with the same title without a duplicate React key; the builder shows its reasons in one `WhyItFits`
- source: docs/backlog/tech-debt/2026-12-12-WR-144-1.md#1
- added: 2026-12-12
- priority: bug

Why: `client/src/ui/WhyItFits.tsx:15` — `key={line.rule}`: two lines with one title (a `why` «Сезон» and a check «Сезон» of `POST /outfits/fit`) give React a duplicate key, which can drop or repeat a line on update; WR-144 worked around it with two lists (DECISIONS.md); found by WR-144, executor, 2026-12-12

Use the line's index (or `rule` + index) as the key in `WhyItFits`. Then the builder can pass `[...why, ...failed]`
to one `WhyItFits` and the WR-144 bullet about two lists in `DECISIONS.md` can be marked undone.

### AUTO-20261212-11 — A T-shirt's short sleeve is not "рукав короче"
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/Cut.java`, `domain/src/main/java/wardrobe/domain/avatar/Fit.java`, `domain/src/test/java/wardrobe/domain/avatar/FitShortSleeveTest.java`, `app/src/main/java/wardrobe/app/web/AvatarController.java`, `app/src/test/java/wardrobe/app/AvatarTeeSleeveApiTest.java`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.avatar.*' --tests 'wardrobe.domain.CutTest' && ./gradlew :app:test --tests 'wardrobe.app.AvatarTeeSleeveApiTest' --tests 'wardrobe.app.AvatarApiTest'`
- expect: green; on an arm of 580: `Fit.check(body, TOP, size.withSleeve(200), true)` gives no sleeve note, `withSleeve(611)` with `true` still gives SLEEVE_LONG; the same 200 sleeve with `false` (and the existing 3-argument `check`) still gives SLEEVE_SHORT; `Cut.TEE.shortSleeved()` true, `SHIRT`, `KNIT`, `UNKNOWN` false; over HTTP with the sample wardrobe `weekend-white-cotton-tee` with `{"sleeve":200}` answers `fit: []` and `office-white-cotton-shirt` with `{"sleeve":200}` answers `SLEEVE_SHORT`; `FitTest`, `AvatarApiTest` unchanged and green; `wardrobe.domain.avatar` does not import `Cut`
- source: docs/backlog/proposals/2026-12-12-user.md#1
- added: 2026-12-12

Why: `POST /avatar/dress` with `{"id":"weekend-white-cotton-tee","size":{"chest":980,"sleeve":200}}` on the app's own figure (arm 580, `client/src/avatar/outfit.ts` `INVENTED_FIGURE`) answered `{"kind":"SLEEVE_SHORT","part":"SLEEVE"}`, which the screen words «рукав короче» (`outfit.ts`, `noteText`). The server files that item as cut `TEE` (`GET /items`), yet `Fit.check` (`Fit.java`, `length(... SLEEVE ...)`) compares every TOP's sleeve with the whole arm. A person reads "the T-shirt doesn't fit"

Decision (without Aika): a TEE-cut top gets no SLEEVE_SHORT; SLEEVE_LONG still applies; not taken: leaving the note,
skipping the whole sleeve check for a tee; undo: remove the 4-argument `Fit.check` and `Cut.shortSleeved`, the
controller calls the 3-argument one again. Add this as one bullet to `DECISIONS.md` under
`## Backlog run (December 2026)`, pointing at the WR-018 and ADR-0005 bullets.

The avatar package must not depend on `Cut` (ADR-0005: the cut is the look; queued AUTO-20261209-5 will forbid it by
ArchUnit), so: add `public boolean shortSleeved()` to `wardrobe.domain.Cut` (true only for `TEE`; Javadoc: a cut
whose sleeve is short by design). Add `Fit.check(Measurements body, ItemType type, GarmentSize size, boolean
shortSleeved)`: the same as today, except that when `shortSleeved` is true a sleeve below the arm minus the tolerance
gives no note. The existing 3-argument `check` delegates with `false` and keeps its behaviour. In `AvatarController`
(the loop over `ordered`, `Fit.check(measurements, item.type(), size)`) pass `item.cut().shortSleeved()`. Fit
stays the one place of the rule; the controller decides nothing. Two new test files only (domain: plain JUnit on a
figure of arm 580; app: in the style of `AvatarApiTest`, sample profile). Do not change existing tests or
`api/openapi.yaml` (the answer's shape does not change). Run `make test`.

### AUTO-20261212-12 — Draft an ADR for Aika: a knit top over a shirt is one outfit
- status: todo
- size: S
- paths: `docs/backlog/reports/adr-draft-second-top-layer.md`, `DECISIONS.md`
- verify: `test -f docs/backlog/reports/adr-draft-second-top-layer.md && grep -q 'Status: Proposed' docs/backlog/reports/adr-draft-second-top-layer.md && grep -q 'ADR-0005' docs/backlog/reports/adr-draft-second-top-layer.md && grep -q 'AUTO-20261209-5' docs/backlog/reports/adr-draft-second-top-layer.md`
- expect: the file exists, follows the sections of `docs/adr/0000-template.md`, has `Status: Proposed`, names ADR-0005 and AUTO-20261209-5, lists the classes that would change; no code or test changed
- source: docs/backlog/proposals/2026-12-12-user.md#2
- added: 2026-12-12

Why: on the sample wardrobe `POST /avatar/dress` with `office-white-cotton-shirt` + `office-grey-wool-jumper` + `office-camel-wool-coat` answered 409 «White cotton shirt and Grey fine wool jumper are both TOP; an outfit has one», and `office-grey-checked-blazer` + `office-camel-wool-coat` «both OUTERWEAR; an outfit has one» (`OutfitCheck.java`, one item per slot, WR-006). A shirt under a jumper is the ordinary office morning in an Almaty December; the sample wardrobe's cardigan (`weekend-beige-cardigan`, cut KNIT), two jumpers and the blazer are worn only over something, so no suggestion, check or avatar can ever show how they are really worn

Decision (without Aika): write the ADR draft (Status: Proposed) as a report, since `docs/adr/` is not an agent path, recommending one `KNIT`-cut top over one `SHIRT`- or `TEE`-cut
top as one outfit (shirt drawn under the knit), and a blazer under a coat later, once OUTERWEAR has cuts; not taken:
changing `OutfitCheck` now without an ADR (costly: every rule that counts slots), leaving the question unwritten;
undo: delete the draft. Add this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`.

Copy the sections of `docs/adr/0000-template.md` into the report (title «0006. A second top as a layer»); do not create anything under `docs/adr/`; read `docs/adr/0005-item-cut.md`, `intent/01-wardrobe.md`, and the WR-006 bullets
in `DECISIONS.md` first. Context: the facts above (quote the two 409 messages). Decision as recommended: an outfit may
hold two TOPs exactly when one is cut `KNIT` and the other `SHIRT` or `TEE`; an `UNKNOWN` cut never pairs (nothing
guessed); the pair rules (formality, colour, pattern, season) apply to the two tops as to any pair; `Layers` draws the
shirt or tee under the knit. Say plainly that this makes a rule read the cut, so on acceptance it supersedes ADR-0005
in the sentence "the rules read only the type", and the queued ArchUnit test AUTO-20261209-5 must allow
`wardrobe.domain.outfit` (and `avatar` for `Layers`) to read `Cut`. List the classes a later task would change
(`OutfitCheck`, `Layers`, `Placement`, the generator in `wardrobe.domain.suggest`, `AvatarController`) and split the
work into size-S steps under "Later". Alternatives table: split TOP into types; a `layer` flag on the item; leave as
is. The blazer-under-coat case goes under "Later" (needs an OUTERWEAR cut such as `BLAZER`). Status stays Proposed —
only Aika moves it to `docs/adr/` and accepts it. No code.

### AUTO-20261212-13 — The garment word of a card answer also names the cut (domain only)
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/card/GarmentCuts.java`, `domain/src/main/java/wardrobe/domain/card/CardParser.java`, `domain/src/test/java/wardrobe/domain/card/CardParserCutTest.java`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.card.*'`
- expect: green; `CardParser.cut("type: t-shirt")` → `TEE`, also `T-Shirts`, `tee`, `футболка`, `футболки`, `white cotton t-shirt` (last word); `shirt`, `рубашка` → `SHIRT`; `sweater`, `jumper`, `cardigan`, `свитер`, `джемпер`, `кардиган` (and their plurals) → `KNIT`; `top`, `blouse`, `hoodie`, `худи`, `jumpsuit`, `skirt`, an empty answer, no `type` line, and `type: shirt` + `type: t-shirt` (two values) → `UNKNOWN`; every fixture of `cards/` gives `UNKNOWN` (their types are enum words), `card-kinds/05-cardigan.txt` gives `KNIT`; `CardParser.read` and every existing card test unchanged and green
- source: docs/backlog/proposals/2026-12-12-user.md#3
- added: 2026-12-12

Why: `POST /cards/parse` with `type: shirt` answered `"type":"TOP"` and nothing else about it; `docs/cards.md` «Garment words» maps t-shirt, shirt, sweater, jumper, cardigan all to TOP and the word is dropped. ADR-0005 was written because a T-shirt drawn as a shirt looked wrong to Aika, and lists "a `cut` key in the model card" under Later; a new card always gets `UNKNOWN` (`ConfirmCard`), so every photographed T-shirt will be drawn as a shirt again, although the model already said "t-shirt"

Decision (without Aika): the garment word names the cut, read in the domain first as `CardParser.cut(String answer)`;
`ParsedCard`, `POST /cards/parse` and `POST /items` stay as they are until a contract task carries it; not taken:
guessing the cut from the free-text name (invariant 5), waiting for the contract; undo: delete `GarmentCuts` and the
method. Add this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`, pointing at ADR-0005
"Later" and noting that wiring it into `ParsedCard` and the contract is the next step.

Read `CardParser.type` and `RussianWords` (the garment block) first. New package-private class `GarmentCuts` in
`wardrobe.domain.card` with one `Map<String, Cut>` (exact words, lower case, «ё» read as «е», as `RussianWords`):
TEE — `t-shirt`, `t-shirts`, `tee`, `tees`, `футболка`, `футболки`; SHIRT — `shirt`, `shirts`, `рубашка`,
`рубашки`; KNIT — `sweater`, `sweaters`, `jumper`, `jumpers`, `cardigan`, `cardigans`, `свитер`, `свитера`,
`джемпер`, `джемперы`, `кардиган`, `кардиганы`. Javadoc: why these and not blouse or hoodie (no cut exists for them
yet, ADR-0005). Add `public static Cut cut(String answer)` to `CardParser`: take the `type` value the way `read`
does (the one value, or the same value repeated ignoring case; otherwise `UNKNOWN`), look up the whole value, then
its last word (as `type`); a word in no table → `UNKNOWN`. Do not change `read`, `ParsedCard`, `CardDraft`, the
fixtures or `docs/cards.md`'s tables. New test file only. Run `make test`.

### AUTO-20261212-14 — Calendar: do not crash on the last months of year 9999
- status: todo
- size: S
- paths: `client/src/calendarScreen.ts`, `client/src/screens/Calendar.tsx`, `client/test/calendar-screen.test.mjs`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; a new test shows `#/calendar/9999-12` (and «›» on it, «‹» on 0001-01) no longer throws — it failed before the fix
- source: issue#276#1
- added: 2026-12-12
- priority: bug

Why: `client/src/dates.ts:127` — `monthGrid(9999, 12)` pads the last week into 10000-01-02 and throws `RangeError: year out of range: 10000`; `parseYearMonth` (WR-145, `client/src/calendarScreen.ts`) accepts `9999-12`, so `Calendar` throws during render (no error boundary → blank app), and «›» on 9999-11/12 or «‹» on 0001-01 throws in `shiftMonth` inside the press handler. Reachable only by a hand-typed URL; found by WR-145, reviewer, 2026-12-12

Make the calendar's accepted month range one the grid can draw: e.g. `parseYearMonth` (or a calendar-only check beside
it) refuses a month whose `monthGrid` would leave years 1–9999, so the screen falls back to this month as for any bad
param, and hide or disable «‹»/«›» when `shiftMonth` would leave that range. Keep `dates.ts` as is unless the grid
itself is the better place; one rule in one place.

### AUTO-20261212-15 — Keep one device-today helper for the client screens
- status: todo
- size: S
- paths: `client/src/screens/Calendar.tsx`, `client/src/screens/WearStats.tsx`, `client/src/screen-today.ts`, `client/test/screen-today.test.mjs`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; `grep -rn "function deviceToday" client/src` prints one line, and both screens import it
- source: issue#280#1
- added: 2026-12-12

Why: `client/src/screens/WearStats.tsx:54` repeats the private `deviceToday()` of `client/src/screens/Calendar.tsx:45`. If one copy changes (for example how today is read from the device clock) the calendar and the wear screen could use different "today" values. Found by WR-147, reviewer, 2026-12-12

Move the three-line `deviceToday()` (today from the device clock as an ISO day, via `isoDate` of `dates.ts`) into one small client module and import it from both screens. No behaviour change.

### AUTO-20261213-1 — Test that WhyItFits keys lines by position and the builder shows one list
- status: todo
- size: S
- paths: `client/test/why-it-fits.test.mjs`, `DECISIONS.md`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; the new test renders `WhyItFits` with two lines titled «Сезон» and finds both rendered with distinct child keys, and finds the builder rendering exactly one `WhyItFits` holding the `why` lines followed by the failed checks; with `key={line.rule}` put back locally in `client/src/ui/WhyItFits.tsx` the key test fails
- source: docs/backlog/proposals/2026-12-12-summary.md#1
- added: 2026-12-13
- priority: bug
- depends: AUTO-20261212-10

Why: PR #274 (AUTO-20261212-10) was parked: its review (round 1, Q3) found nothing pins the positional key or the single list, and the task's `paths` allow no test file

Decision (without Aika): AUTO-20261212-10 changes only `client/src/ui/WhyItFits.tsx` and `client/src/screens/Builder.tsx`;
its pinning test is this task; not taken: widening AUTO-20261212-10's `paths` (`QUEUE.md` is protected), merging it
untested, dropping the fix; undo: revert AUTO-20261212-10 and delete `client/test/why-it-fits.test.mjs`. Add this as
one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`, prefixed `AUTO-<this task's id>:`.

Read `client/test/screens.test.mjs` first: it transpiles a real `.tsx` with TypeScript and runs it with a tiny fake
React; reuse that approach (copy the helpers into the new file; do not edit `screens.test.mjs`). Test 1: render
`WhyItFits` with `[{ rule: 'Сезон', … }, { rule: 'Сезон', … }]` (the line shape from `client/src/builder.ts`
`fitLines`), assert two line elements and that their `key`s differ. Test 2: render `Builder` with a stubbed fit answer
that has one `why` line and one failed check, assert one `WhyItFits` element whose `lines` are the `why` line then the
failed one. Change no source file.

### AUTO-20261213-2 — Chip draws the status dot inside the pill (вид проверяет Aika)
- status: todo
- size: S
- paths: `client/src/ui/Chip.tsx`, `client/src/screens/Wardrobe.tsx`, `client/src/screens/Sheet.tsx`, `client/test/chip-status.test.mjs`, `DECISIONS.md`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; the new test shows `Chip` with `status` renders a dot of `statusColour(status)` inside the pill before the label, and without `status` renders no dot; the wardrobe screen's four status chips pass `status` and no `StatusDot` stands beside them; the PR says «draft — вид проверяет Aika»
- source: docs/backlog/proposals/2026-12-12-summary.md#2
- added: 2026-12-13

Why: `client/src/screens/Wardrobe.tsx:77` — `Chip` has no place for a dot, so WR-143 puts a `StatusDot` beside each status chip, outside the pill; the mockup «2 · Шкаф» draws it inside (`.chip .badge i`). Tech-debt note `docs/backlog/tech-debt/2026-12-12-WR-143-1.md`, not taken by intake because it listed `docs/design/DESIGN.md`

Decision (without Aika): `Chip` gets an optional `status` and draws its colour dot inside the pill, as the mockup;
`docs/design/DESIGN.md` is not touched (it is Aika's) — the change is recorded in `DECISIONS.md` instead; not taken:
leaving the dot beside the pill, editing `DESIGN.md`; undo: drop the prop and put the `StatusDot` back beside the
chip. Add this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`, prefixed
`AUTO-<this task's id>:`.

In `Chip.tsx` add `status?: ItemStatus`; when set, draw a small round `View` filled with `statusColour(status)` from
`client/src/ui/status.ts` before the label (size and gap from `tokens.ts`, no raw numbers — `ui-raw-values.test.mjs`
checks). In `Wardrobe.tsx` pass `status={c.key}` to the status chips and remove the wrapper with the `StatusDot`.
Add a `Chip` with `status` to the Chip entry of `#/sheet`. The test uses the fake renderer of
`client/test/screens.test.mjs` (copy its helpers; do not edit that file). Run `npm run look -- shoot before/after`
and list changed shots as «вид проверяет Aika».

### AUTO-20261213-3 — StatusBadge says «с 1 декабря» inside the pill (вид проверяет Aika)
- status: todo
- size: S
- paths: `client/src/ui/StatusBadge.tsx`, `client/src/screens/ItemDetails.tsx`, `client/src/screens/Sheet.tsx`, `client/test/status-badge-label.test.mjs`, `DECISIONS.md`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; the new test shows `StatusBadge` with `label` renders that text inside the pill and without it the status word; the item card passes `badgeText(status, since)` and draws no separate «с …» text beside the badge; with `since` null the badge shows only the word; the PR says «draft — вид проверяет Aika»
- source: docs/backlog/proposals/2026-12-12-summary.md#3
- added: 2026-12-13

Why: `client/src/screens/ItemDetails.tsx:62` — `StatusBadge` shows only the status word, so WR-146 puts «с 1 декабря» beside the pill; the mockup «5 · Карточка вещи» has it inside. Tech-debt note `docs/backlog/tech-debt/2026-12-12-WR-146-1.md`, not taken by intake because it listed `docs/design/DESIGN.md`

Decision (without Aika): `StatusBadge` gets an optional `label` (default: the status word) and the item card passes
`badgeText(status, since)`, so «в стирке с 1 декабря» is one pill, as the mockup; `docs/design/DESIGN.md` is not
touched (Aika's) — recorded in `DECISIONS.md`; not taken: leaving «с …» beside the pill, editing `DESIGN.md`; undo:
drop the prop and put the text back beside the badge. Add this as one bullet to `DECISIONS.md` under
`## Backlog run (December 2026)`, prefixed `AUTO-<this task's id>:`; mark the WR-146 bullet about «с 1 декабря»
beside the badge as undone by this task.

In `StatusBadge.tsx` add `label?: string` and render `label ?? statusWord(status)`. In `ItemDetails.tsx` pass
`label={badgeText(item.status, since)}` (from `client/src/itemCard.ts`, do not re-implement it), remove the separate
`since` text and its comment, keep the accessibility label. Add a badge with a label to `#/sheet`. The test uses the
fake renderer of `client/test/screens.test.mjs` (copy its helpers; do not edit that file). Run
`npm run look -- shoot before/after` and list changed shots as «вид проверяет Aika».

### AUTO-20261213-4 — Test that the calendar shows only months its grid can draw
- status: todo
- size: S
- paths: `client/test/calendar-range.test.mjs`
- verify: `make client/node_modules/.ci-stamp && cd client && npm test`
- expect: green; the new test covers `calendarMonth` and `calendarNeighbour` at both edges of years 1–9999
- source: docs/backlog/tech-debt/2026-12-13-AUTO-20261212-14-1.md#1
- added: 2026-12-13

Why: `client/src/calendarScreen.ts` — AUTO-20261212-14 fixed the crash on `#/calendar/9999-12` (and «›» on 9999-11/12, «‹» on 0001-01) but shipped without its test: the task's only test path, `client/test/calendar-screen.test.mjs`, is an existing, append-only file; found by AUTO-20261212-14, executor, 2026-12-13

Add a new test file `client/test/calendar-range.test.mjs` (do not edit `calendar-screen.test.mjs`). Check:
`calendarMonth('9999-12')` is `null` (its grid would pad into 10000-01-02); `calendarMonth('9999-11')` and
`calendarMonth('0001-01')` are months (0001-01-01 is a Monday, so its grid needs no earlier days); a bad param such as
`'2026-13'` is `null`; `calendarNeighbour('9999-11', 1)`, `calendarNeighbour('9999-12', 1)` and
`calendarNeighbour('0001-01', -1)` are `null`; `calendarNeighbour('9999-11', -1)` is `'9999-10'` and
`calendarNeighbour('2026-12', 1)` is `'2027-01'`.

### AUTO-20261213-5 — The trip screen shows and takes a plan only for the choices it was asked with
- status: todo
- size: S
- paths: `client/src/trip.ts`, `client/src/screens/Trip.tsx`, `client/test/trip-plan-choice.test.mjs`, `DECISIONS.md`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/trip-plan-choice.test.mjs test/trip.test.mjs && npm test`
- expect: green; `sameTripChoice({days: 5, tempKey: 'warm', laundry: false}, {days: 5, tempKey: 'warm', laundry: false})` is true and false when any one of the three differs; in the screen (fake renderer), after «Собрать» answers for 5 days and the person then taps «14 дней», the plan's slots and «Взять в поездку» are no longer rendered, and a plan answer that arrives for the earlier choice after the chip changed is not shown; tapping «5 дней» again shows the stored plan again (it is still that choice's plan); `depart` is only ever called with `planIds` of a plan whose choice equals the chips on screen; the new test fails before the change; `trip.test.mjs` stays green unchanged
- source: docs/backlog/proposals/2026-12-13-analyst.md#1
- added: 2026-12-13
- priority: bug

Why: `client/src/screens/Trip.tsx:42,71-75,132-160` (WR-148, merged today) keeps `plan` in state when a days, weather or «есть стирка» chip changes, and the plan block carries no title saying what it was made for. Ask for 5 days in «тепло», tap «14 дней» and «мороз», then «Взять в поездку»: `take(plan)` sends the 5-day summer items to `POST /trips/departures`, while the chips say 14 days of frost. `ask` also has no guard against a late answer (two quick «Собрать» taps with different chips: the slower, older answer wins). The buy screen solved the same problem with `latestOnly` (`client/src/buy.ts`, WR-149); the trip screen did not.

Decision (without Aika): the screen stores each plan together with the choice it was asked with (`{days, tempKey,
laundry}`) and renders the plan block, its shortages and «Взять в поездку» only while that choice equals the chips on
screen; a late answer is stored with its own choice, so it can never appear under other chips. Not taken: clearing the
plan on every chip tap (flipping back would lose a good plan and cost another call), a title «план на 5 дней, тепло»
over the plan (a new line of look, Aika's), `latestOnly` tickets (they drop a correct answer when she flips back).
Undo: render `plan` unconditionally again. Add this bullet to `DECISIONS.md` under `## Backlog run (December 2026)`,
prefixed with this task's id.

Read `client/src/screens/Trip.tsx` and `client/src/trip.ts` first. Add to `trip.ts` (pure): `type TripChoice = { days:
number; tempKey: string; laundry: boolean }` and `sameTripChoice(a, b)`. In the screen keep `plan` as
`{ choice: TripChoice; plan: TripPlan } | null`, set it from `ask` with the choice captured when the tap happened, and
derive `shown = plan && sameTripChoice(plan.choice, current) ? plan.plan : null`; use `shown` for the plan block, `ids`
and `take`. Nothing else on the screen changes (no new text, no new component). The screen test copies the fake
React and transpile helpers of `client/test/screens.test.mjs` into the new file (do not import from or edit that
file) and stubs `planTrip`/`depart`/`listItems`. Do not edit `trip.test.mjs`.

### AUTO-20261213-6 — The wardrobe screen's status chips draw their dot through Chip's own status prop
- status: todo
- size: S
- paths: `client/src/screens/Wardrobe.tsx`, `client/test/wardrobe-status-chips.test.mjs`, `DECISIONS.md`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/wardrobe-status-chips.test.mjs test/chip-status.test.mjs && npm test`
- expect: green; rendering `Wardrobe` with the fake renderer finds five `Chip`s in «Где вещи сейчас»: «Все» without a `status` prop and the four status chips with `status` equal to `chipStatus(key)` (CLEAN, IN_WASH, IN_REPAIR, ON_TRIP), and no `StatusDot` element and no wrapper `View` beside them; `Wardrobe.tsx` no longer imports `StatusDot`; the new test fails before the change; `chip-status.test.mjs` stays green unchanged; the PR says «draft — вид проверяет Aika»
- source: docs/backlog/proposals/2026-12-13-analyst.md#2
- added: 2026-12-13

Why: WR-160 (merged today, `client/src/ui/Chip.tsx:10-24`) gave `Chip` a `status` prop that draws the dot inside the pill, and `client/src/ui/chipStatus.ts` says which chip stands for which status; the list screen uses it. `client/src/screens/Wardrobe.tsx:72-79` still draws a separate `StatusDot` in a wrapper `View` beside each status `Chip` (WR-143), outside the pill, unlike the mockup «2 · Шкаф» — two ways to draw one status chip (tech-debt note `docs/backlog/tech-debt/2026-12-13-WR-160-1.md`, not in proposal format, so intake has not taken it). The queued AUTO-20261213-2 asks for the same, but its only test path `client/test/chip-status.test.mjs` was created by WR-160 and is now an existing, append-only file (`APPEND_ONLY` in `scripts/backlog/backlog.py`), and its `Chip.tsx` half is already done — as written it cannot pass the merge gate.

Decision (without Aika): the Wardrobe half of AUTO-20261213-2 is done by this task with its own new test file; the
`Chip.tsx` half is WR-160's (merged). The AUTO-20261213-2 executor, finding both halves on `main`, records in its PR or
issue that it is done by WR-160 and this task (no code). Not taken: widening AUTO-20261213-2 (`QUEUE.md` is
protected), editing `chip-status.test.mjs` (append-only), leaving two drawings of the status chip. Undo: put the
wrapper `View` with `StatusDot` back in `Wardrobe.tsx`. Add this bullet to `DECISIONS.md` under
`## Backlog run (December 2026)`, prefixed with this task's id.

In `Wardrobe.tsx`: `<Chip key={c.key} label={c.label} count={c.count} status={chipStatus(c.key)} onPress={…} />` for
the four status chips (import `chipStatus` from `../ui/chipStatus.ts`; never a second status → colour table), remove
the wrapper `View`, the `StatusDot` import and the `statusChip` style; the «Все» chip is unchanged. The test copies the
fake React and transpile helpers of `client/test/screens.test.mjs` into the new file (do not import from or edit that
file) and inspects the elements `Wardrobe` returns. Run `npm run look -- shoot before` / `shoot after` /
`diff before after` and list the changed shots as «вид проверяет Aika».

### AUTO-20261213-7 — Refuse a body key that `POST /outfits/fit` does not know
- status: todo
- size: S
- paths: `app/src/main/java/wardrobe/app/web/FitController.java`, `app/src/test/java/wardrobe/app/FitUnknownKeysTest.java`, `DECISIONS.md`
- verify: `./gradlew :app:test --tests 'wardrobe.app.FitUnknownKeysTest' --tests 'wardrobe.app.FitApiTest'`
- expect: green; with the sample-free test catalogue, `{"items":[…],"ocasion":"OFFICE"}` answers 400 `BAD_REQUEST` whose message starts with `ocasion:` and names `items, occasion, weather`, and `fields` is `["ocasion"]`; `{"items":[…],"celsius":-15}` answers 400 naming `celsius`; `{"items":[…],"weather":{"celsius":-15,"rain":false,"snow":true,"wind":3}}` answers 400 naming `weather.wind` and `celsius, rain, snow`; a body with only known keys answers 200 exactly as today; `FitApiTest` unchanged and green
- source: docs/backlog/proposals/2026-12-13-user.md#1
- added: 2026-12-13
- priority: bug

Why: `POST /outfits/fit` with `{"items":["office-white-cotton-shirt","office-navy-wool-trousers","office-black-loafers"],"ocasion":"OFFICE","celsius":-15}` on port 8091 answered `ok: true` with checks `ACCENTS, COMPLETE, ACCESSORIES` only — the misspelt occasion and the top-level celsius were dropped, so loafers at −15 °C passed. `FitController.FitRequest(List<String> items, String occasion, WeatherBody weather)` is bound by Jackson, which ignores unknown keys; `api/openapi.yaml` `FitRequest` says `additionalProperties: false`

Decision (without Aika): a body key the contract does not name is refused with 400 naming it and the known keys;
not taken: ignoring it, a warning field in the answer; undo: remove the check. Add this as one bullet to
`DECISIONS.md` under `## Backlog run (December 2026)`.

Read `FitController.java`, `ErrorView.java` and `SingleQueryValues.java` (how a 400 names a field in `fields`), and
AUTO-20261209-9 in `docs/backlog/QUEUE.md` (the same decision for a garment size key). In `FitController`, before the
existing reading, check the top-level key names against `items, occasion, weather` and, when `weather` is an object,
its key names against `celsius, rain, snow`; the first unknown key (in body order) gives 400 `BAD_REQUEST`, message
`<key>: not a field of this request; the fields are items, occasion, weather` (for weather: `weather.<key>: …; the
fields are celsius, rain, snow`), `fields: [<key>]`. One way: take the body as a Jackson `JsonNode` (or keep the
record and add a `@JsonAnySetter` map) — choose the smaller change; do not turn on
`FAIL_ON_UNKNOWN_PROPERTIES` globally (that changes every endpoint). Do not touch `api/openapi.yaml`, the domain,
the client or any existing test. New test `FitUnknownKeysTest` as `FitApiTest` builds its requests. Run `make test`.

### AUTO-20261213-8 — Refuse a query parameter that today's outfits and the suggestions do not know
- status: todo
- size: S
- paths: `app/src/main/java/wardrobe/app/web/KnownQueryNames.java`, `app/src/test/java/wardrobe/app/KnownQueryNamesApiTest.java`, `DECISIONS.md`
- verify: `./gradlew :app:test --tests 'wardrobe.app.KnownQueryNamesApiTest' --tests 'wardrobe.app.TodayApiTest' --tests 'wardrobe.app.SuggestionsApiTest' --tests 'wardrobe.app.RepeatedQueryApiTest'`
- expect: green; `GET /outfits/today?occasion=OFFICE&celsius=-8&snwo=true` answers 400 `BAD_REQUEST`, message starts with `snwo:` and names `occasion, celsius, rain, snow`, `fields: ["snwo"]`; `GET /outfits/suggestions?occasion=OFFICE&celcius=-8` answers 400 naming `celcius` and `limit, occasion, celsius, rain, snow`; the same requests with correct names answer 200 as today; `GET /items?foo=1` and every other path are unchanged; the existing tests named in verify unchanged and green
- source: docs/backlog/proposals/2026-12-13-user.md#2
- added: 2026-12-13

Why: `GET /outfits/today?occasion=OFFICE&celsius=-8&snwo=true` on port 8091 answered 200 and the snow check was simply not run; `GET /outfits/suggestions?occasion=OFFICE&celcius=-8` answered 200 with the weather not checked at all (`api/openapi.yaml`: "with no celsius the weather is not checked"). One wrong letter in a bookmark or a client call silently drops the weather that the morning is about

Decision (without Aika): on these two paths a query name the contract does not list is refused with 400 naming it
and the known names; not taken: ignoring it (today), refusing on every endpoint at once (more contract to check than
one run); undo: delete `KnownQueryNames.java`. Add this as one bullet to `DECISIONS.md` under
`## Backlog run (December 2026)`.

Read `SingleQueryValues.java` first and copy its shape: a `@Configuration` + `@RestControllerAdvice` with a
`HandlerInterceptor`, a table `KNOWN` per `"<METHOD> <path>"` — `GET /outfits/today`: `occasion, celsius, rain, snow`;
`GET /outfits/suggestions`: `limit, occasion, celsius, rain, snow` (check them against the parameters of these two
paths in `api/openapi.yaml`; the contract wins) — and the 400 `ErrorView` with `fields: [<name>]`. Paths not in the
table are untouched. Count only the query string, skip names that cannot be decoded (as `SingleQueryValues` does).
Do not change `SingleQueryValues`, the controllers, the contract or any existing test. Run `make test`.

### AUTO-20261213-9 — List the recently worn items on the FRESH line of the repeat check
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/suggest/RepeatCheck.java`, `domain/src/test/java/wardrobe/domain/suggest/RepeatCheckWornItemsTest.java`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.suggest.*' && ./gradlew :app:test --tests 'wardrobe.app.TodayApiTest' --tests 'wardrobe.app.SuggestionsApiTest' --tests 'wardrobe.app.SuggestionContractTest'`
- expect: green; candidate top+jeans+shoes, window 7, a wear today of top+skirt+shoes: verdict FRESH, `items()` = `[top, shoes]` (candidate order), reason still `not worn together in the last 7 days`; a wear 7 or more days ago gives `items()` = `[]`; a worn scarf is never listed; no wears → `[]` and `nothing worn in the last 7 days`; `RepeatCheckTest`, `SuggestTest` and the app tests unchanged and green
- source: docs/backlog/proposals/2026-12-13-user.md#3
- added: 2026-12-13

Why: after `POST /wear` of `office-blue-cotton-shirt, office-navy-wool-trousers, office-camel-wool-coat, office-brown-ankle-boots` this morning, `GET /outfits/today?occasion=OFFICE&celsius=-8&snow=true` answered three outfits, two with the same shirt, coat and boots, each REPEAT line `{"code":"FRESH","items":[],"reason":"not worn together in the last 7 days"}`. `RepeatCheck.judge` (`RepeatCheck.java:46-61`) compares only whole sets, so the line cannot say that the shirt was on me an hour ago; `api/openapi.yaml` `CheckLine.items` is "Ids of the items the line is about"

Decision (without Aika): a FRESH line lists the candidate's non-accessory items that appear in any wear inside the
window; the verdict and its reason text do not change; not taken: ranking such outfits lower (a scoring change),
listing only items worn today; undo: return `fresh(reason)` with no items again. Add this as one bullet to
`DECISIONS.md` under `## Backlog run (December 2026)`.

Read `RepeatCheck.java`, `RepeatVerdict.java` and `RepeatCheckTest.java`. In the loop over wears in the window,
collect the candidate's non-accessory ids that the wear holds; when the verdict is FRESH because no set matched,
return it with those ids (candidate order, each once). The "only accessories" and "window of 0 days" answers keep
`[]`. A REPEATS_OUTFIT verdict is unchanged. If an existing app or domain test turns out to pin `items: []` on a
FRESH line with an in-window wear, stop and leave a note in the PR instead of changing that test. Run `make test`.

### AUTO-20261213-10 — Say «на днях в таком сочетании не надевала», not «давно не надевали»
- status: todo
- size: S
- paths: `client/src/checks.ts`, `client/test/check-fresh.test.mjs`
- verify: `cd client && node --test test/check-fresh.test.mjs test/outfits-client.test.mjs && npx tsc --noEmit`
- expect: green; `checkText({check:'REPEAT',goes:true,code:'FRESH',items:[],reason:'x'}).text` is `в таком сочетании на днях не надевала`; with `items:['shirt']` and `shirt` named `Sky blue cotton shirt` in `itemsById` it is `в таком сочетании на днях не надевала; по отдельности уже было: Sky blue cotton shirt`; an unknown id stays the id; `outfits-client.test.mjs` unchanged and green
- source: docs/backlog/proposals/2026-12-13-user.md#4
- added: 2026-12-13

Why: `client/src/checks.ts:87` words every FRESH line «этот образ давно не надевали», yet the server's FRESH means only "not worn together in the last 7 days" (`RepeatCheck.java`): eight days ago is FRESH, and so is a new outfit around the shirt I wore this morning. «Давно» promises something the check never looked at; REPEATS_OUTFIT already says «на днях» (`checks.ts:88`), so the pair reads as one scale

Change only the `FRESH` template in `CHECK_TEMPLATE` (a small function: no names → the first sentence, names → the
second form above); keep «на днях» rather than a number of days (the window is the server's). Do not touch
`REPEATS_OUTFIT`, the parser or any existing test. The names appear once the server lists them (the proposal «List
the recently worn items on the FRESH line of the repeat check»); until then the first sentence shows. New test file
only; run `make test`.

### AUTO-20261213-11 — Refuse a body key that `POST /trips/plan` does not know
- status: todo
- size: S
- paths: `app/src/main/java/wardrobe/app/web/TripPlanController.java`, `app/src/test/java/wardrobe/app/TripPlanUnknownKeysTest.java`, `DECISIONS.md`
- verify: `./gradlew :app:test --tests 'wardrobe.app.TripPlanUnknownKeysTest' --tests 'wardrobe.app.TripPlanApiTest'`
- expect: green; `{"days":4,"minTemp":-15,"maxTemp":-5,"laundry":false,"occasions":["OFFICE"]}` answers 400 `BAD_REQUEST`, message starts with `occasions:` and names `days, minTemp, maxTemp, laundry`, `fields: ["occasions"]`; `{"days":4,"mintemp":-15,"maxTemp":-5,"laundry":false}` answers 400 naming `mintemp` (not «minTemp is required»); a body with the four known keys answers 200 as today; `TripPlanApiTest` unchanged and green
- source: docs/backlog/proposals/2026-12-13-user.md#5
- added: 2026-12-13

Why: `POST /trips/plan` with an extra `"occasions":["OFFICE"]` answered 200 with a plan that ignored it — I believed the trip was packed for the office; `TripPlanController.TripRequest(Object days, Object minTemp, Object maxTemp, Object laundry)` drops unknown keys, while `api/openapi.yaml` `TripRequest` says `additionalProperties: false`

Decision (without Aika): as for `POST /outfits/fit` — an unknown body key is refused with 400 naming it and the known
keys; not taken: ignoring it; undo: remove the check. Add this as one bullet to `DECISIONS.md` under
`## Backlog run (December 2026)` (one bullet may cover both endpoints if the other task already wrote it).

Check the key names first, before the existing field checks, so a misspelt key is named as unknown rather than its
correct spelling reported missing. Same message shape as the `/outfits/fit` task: `<key>: not a field of this
request; the fields are days, minTemp, maxTemp, laundry`, `fields: [<key>]`. Do not turn on
`FAIL_ON_UNKNOWN_PROPERTIES` globally; do not touch the contract, the domain or any existing test. Run `make test`.

### AUTO-20261213-12 — Name an empty body key on `POST /outfits/fit` without an empty `fields` entry
- status: todo
- size: S
- paths: `app/src/main/java/wardrobe/app/web/FitController.java`, `app/src/test/java/wardrobe/app/FitUnknownKeysTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.FitUnknownKeysTest'`
- expect: green; a new case `{"items":["white-shirt"],"":1}` answers 400 `BAD_REQUEST` whose body is valid against the contract's `Error` schema (no `""` in `fields`, message not starting with `:`); the new case failed before the fix
- source: issue#301#1
- added: 2026-12-13
- priority: bug

Why: `FitController.java` `refuseUnknownKeys` / `unknownKey` (added by AUTO-20261213-7) answer the key `""` with `{"message":": not a field of this request; …","fields":[""]}`, but `api/openapi.yaml` `Error.fields.items` has `minLength: 1`, so the answer breaks the contract. No current caller sends that key (the client builds the body from fixed keys and tolerates the shape), so nothing breaks today; found by AUTO-20261213-7, reviewer (dim=deep), 2026-12-13

Refuse an empty key name as well, but word it so that the answer keeps to the contract: e.g. leave `fields` out for
an empty key and say `an empty key is not a field of this request; the fields are items, occasion, weather`. Check
the answer against the `Error` schema in the test as `FitUnknownKeysTest` already does for the other cases.

### AUTO-20261214-1 — ArchUnit: the ChangeStatus rule also catches a `ChangeStatus::new` method reference
- status: todo
- size: S
- paths: `app/src/test/java/wardrobe/app/ChangeStatusRulesTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.ChangeStatusRulesTest'`
- expect: green on the current code; a new test method imports a nested fixture holding `Function<ItemCatalog, ChangeStatus> f = ChangeStatus::new` with `ClassFileImporter` and asserts the rule reports it (that method fails on the rule as merged by AUTO-20261201-3)
- source: issue#317#1
- added: 2026-12-14

Why: `app/src/test/java/wardrobe/app/ChangeStatusRulesTest.java:30-34` — `callConstructorWhere(...)` matches constructor *calls* only; ArchUnit records `ChangeStatus::new` as a constructor *reference*, so a class in `wardrobe.app` that builds its own `ChangeStatus` through a method reference passes the rule while skipping the status history. Found by AUTO-20261201-3, reviewer (dim=deep), 2026-12-14: a planted `app/src/main/java/wardrobe/app/RogueRef.java` with `ChangeStatus::new` left the test green.

Extend the rule so it covers constructor references as well as calls: e.g. combine it with `.orShould().accessTargetWhere(...)` / a `JavaAccess` predicate on `JavaConstructorReference` whose target owner is `ChangeStatus`, or use `should().dependOnClassesThat()`-style access to any `ChangeStatus` constructor. Keep `StatusConfig` exempt. Add the fixture method described in `expect`. Do not edit main code.

### AUTO-20261214-2 — Refuse an item status or card value sent as a number or a digit string
- status: todo
- size: S
- paths: `app/src/main/java/wardrobe/app/web/StrictJson.java`, `app/src/test/java/wardrobe/app/StrictEnumBodyApiTest.java`, `DECISIONS.md`
- verify: `./gradlew :app:test --tests 'wardrobe.app.StrictEnumBodyApiTest' --tests 'wardrobe.app.StrictBodyApiTest' --tests 'wardrobe.app.StatusApiTest'`
- expect: green; `PUT /items/white-shirt/status` with `{"status":1}` and with `{"status":"1"}` each answer 400 `Error` (code `BAD_REQUEST`, valid against the contract's `Error`) and a following `GET /items/white-shirt` still says `"status":"CLEAN"`; `POST /trips/returns` with `{"items":[{"id":"white-shirt","status":1}]}` answers 400 `BAD_REQUEST` (not `ILLEGAL_STATUS_CHANGE`); `POST /buy/check` with `"type":0` (other fields valid strings) answers 400 `BAD_REQUEST`; `{"status":"IN_WASH"}` still answers 200; the new test fails before the change; `StrictBodyApiTest` and `StatusApiTest` unchanged and green
- source: docs/backlog/proposals/2026-12-14-analyst.md#1
- added: 2026-12-14
- priority: bug

Why: probed on `main` today (a9961d3, `make dev PORT=8091`): `PUT /items/white-shirt/status {"status":1}` answered 200 and moved the shirt to `IN_WASH`, `{"status":"1"}` did the same, `{"status":0}` moved it back to `CLEAN`; `POST /trips/returns … "status":3` was read as `ON_TRIP`; `POST /buy/check` with every enum field `0` answered `SKIP` as if the candidate were the first constant of each enum. Jackson reads a number (and a digit string) as the enum's ordinal. `api/openapi.yaml` `ItemStatus` and the card enums are strings with a fixed list; `StrictJson.java:22-29` (AUTO-20261130-2, merged today) closed number→string coercion for `LogicalType.Textual` only, not for enums. A status changed by an index breaks intent 01, invariant 2 in spirit (a change that names no allowed status is applied, not rejected) and invariant 5 (a garbled value becomes a known one).

Read `app/src/main/java/wardrobe/app/web/StrictJson.java` and `app/src/test/java/wardrobe/app/StrictBodyApiTest.java`
first. In the same customizer, make every enum in a request body refuse an integer input and a string that is only
digits (for example `DeserializationFeature`/`EnumFeature` `FAIL_ON_NUMBERS_FOR_ENUMS` plus a coercion config for
`LogicalType.Enum`; check the digit string separately — it is a different path in Jackson's enum reader). One place
for the rule, no per-record annotations. The refusals come out as an unreadable body, answered 400 by `ApiErrors` or
the endpoint's own advice, as today's coercion refusals do. New test file in the style of `StrictBodyApiTest`
(`@SpringBootTest` on a random port, schema-check the `Error`); use `@DirtiesContext` or restore the shirt's status
so other tests see the sample catalogue unchanged. Do not change existing tests.

Add a bullet to `DECISIONS.md` under `## Backlog run (December 2026)`, prefixed with this task's id: an enum value in
a request body is only its name; a number or digit string is refused 400 (`StrictJson.java`). In the same bullet note
that the AUTO-20261213-7 bullet's "no global `FAIL_ON_UNKNOWN_PROPERTIES`" was overtaken by AUTO-20261130-2: the
global refusal of unknown keys is the floor for every body, and endpoints that name the key in `fields`
(`/outfits/fit`, `POST /items`) answer before it. Undo: remove the enum lines from `StrictJson.java`.

### AUTO-20261214-3 — Refuse a key the price body does not know
- status: todo
- size: S
- paths: `app/src/main/java/wardrobe/app/web/PriceController.java`, `app/src/test/java/wardrobe/app/PriceUnknownKeyTest.java`, `DECISIONS.md`
- verify: `./gradlew :app:test --tests 'wardrobe.app.PriceUnknownKeyTest' --tests 'wardrobe.app.PriceApiTest'`
- expect: green; `PUT /items/white-shirt/price` with `{"tenge":12000,"currency":"USD"}` answers 400 `Error` (code `BAD_REQUEST`, valid against the contract) whose message starts with `currency:` and says the only field is `tenge`, and `GET /items/white-shirt/price` afterwards still has no price (`tenge` null or the earlier one); `{"tenge":12000}` still answers 200; the new test fails before the change; `PriceApiTest` unchanged and green
- source: docs/backlog/proposals/2026-12-14-analyst.md#2
- added: 2026-12-14
- priority: bug

Why: `api/openapi.yaml` `PriceRequest` (line ~1738) has `additionalProperties: false`, and AUTO-20261130-2 (`StrictJson.java`, merged today) refuses unknown keys for every body read into a record — but `PriceController.set` (`app/src/main/java/wardrobe/app/web/PriceController.java:47`) takes the body as a `JsonNode`, so the global rule never runs there, and `price()` (lines ~70-86) reads only `tenge`. `{"tenge":100,"currency":"USD"}` is stored as 100 ₸: a price in another currency silently read as tenge feeds cost-per-wear (`/stats/cost-per-wear`) with a wrong number. `/outfits/fit` (the other `JsonNode` body) already checks its keys itself (AUTO-20261213-7).

Decision (without Aika): an unknown key on the price body is refused 400 naming it, like `/outfits/fit` does; not
taken: ignoring it, reading the body into a record so `StrictJson` applies (it would lose the endpoint's own messages
for `tenge`). Undo: remove the key check. Add this bullet to `DECISIONS.md` under `## Backlog run (December 2026)`,
prefixed with this task's id.

In `PriceController.price`, when the body is an object, refuse the first key in body order that is not `tenge` with
`StatusController.BadRequest("<key>: not a field of this request; the only field is tenge")`, before reading `tenge`.
Keep the known name in one constant. New test file in the style of `PriceApiTest` (copy its helpers; do not import
from or edit it); use a fresh item or `@DirtiesContext` so the price store is not shared with other tests.

### AUTO-20261214-4 — Refuse a measurement key the avatar does not know
- status: todo
- size: S
- paths: `app/src/main/java/wardrobe/app/web/AvatarController.java`, `app/src/test/java/wardrobe/app/AvatarMeasurementKeysTest.java`, `DECISIONS.md`
- verify: `./gradlew :app:test --tests 'wardrobe.app.AvatarMeasurementKeysTest' --tests 'wardrobe.app.AvatarApiTest'`
- expect: green; `POST /avatar/dress` with the seven valid measurements plus `"neck":380` answers 400 `BAD_REQUEST` whose message starts with `measurements.neck:` and names the seven keys `height, shoulders, chest, waist, hips, arm, inseam`; a valid body plus `"extra":1` at the top level, and a valid body plus `"x":1` inside `items[0]`, each answer 400 `Error` (pinning what `StrictJson` already does); the valid body answers 200 as today; the new test's `neck` case fails before the change; `AvatarApiTest` unchanged and green
- source: docs/backlog/proposals/2026-12-14-analyst.md#3
- added: 2026-12-14

Why: probed on `main` today: `POST /avatar/dress` with `"neck":1` among the measurements answered 200 and ignored it, while the same request with `"y":2` at the top level answered 400 — since AUTO-20261130-2 (`StrictJson.java`) record fields are strict but `DressRequest.measurements` is a `Map<String, Number>` (`app/src/main/java/wardrobe/app/web/AvatarController.java:38`), so one body is strict at one level and silent one level down. `measurements()` (lines ~135-151) reads only the seven names in `MEASUREMENTS` (line ~86). The size map is AUTO-20261209-9 (queued); issue #312 found the top-level half and asks for a contract edit that intake cannot take (`api/**`).

Decision (without Aika): the whole `/avatar/dress` body is strict — unknown keys at the top level, in an item and in
the measurements are refused 400 (the size map by AUTO-20261209-9); `api/openapi.yaml` `DressRequest`, `DressItem`
and `Measurements` should get `additionalProperties: false` by a run allowed to edit the contract (intake refuses
`api/**`; do not edit it here). Not taken: loosening the server back to the contract's silence (the client sends no
extra key; every other request schema is strict), a warning field. Undo: remove the measurement key check. Add this
bullet to `DECISIONS.md` under `## Backlog run (December 2026)`, prefixed with this task's id, and say it answers the
server half of issue #312.

In `AvatarController.measurements`, before reading the values, refuse the first key of the map (map order) that is
not in `MEASUREMENTS` with `StatusController.BadRequest("measurements." + key + ": not a measurement; the measurements
are height, shoulders, chest, waist, hips, arm, inseam")` built from the constant. Do not touch `size()` (that is
AUTO-20261209-9) or the domain. New test file in the style of `AvatarApiTest` (copy its request helpers; do not import
from or edit it).

### AUTO-20261214-5 — A ticked why line does not open with an item compared with itself
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/outfit/Explain.java`, `domain/src/test/java/wardrobe/domain/outfit/ExplainSelfPairTest.java`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.outfit.*' && ./gradlew :app:test --tests 'wardrobe.app.OutfitCheckApiTest' --tests 'wardrobe.app.FitApiTest' --tests 'wardrobe.app.SuggestionsApiTest'`
- expect: green; for items [dress `d` BLACK, bag `g` BLACK, `g` again] the COLOUR line is ✓ with code `NEUTRAL`, items `[d, g, g]` (as today) and reason `BLACK is neutral and goes with any colour`; the PATTERN line is ✓ with `ONE_PATTERN` and reason `a plain item goes with any pattern`; for [`g`, `g`] alone COLOUR and PATTERN stay ✓ `SAME_ITEM` with `an item goes with itself`; an outfit with distinct ids gives exactly today's lines; a ✗ line is unchanged; `ExplainTest` unchanged and green
- source: docs/backlog/proposals/2026-12-14-user.md#1
- added: 2026-12-14
- priority: bug

Why: `POST /outfits/check {"items":["office-black-leather-bag","office-black-leather-bag","office-black-wool-dress"]}` (sample wardrobe) answered COLOUR ✓ code `SAME_ITEM`, reason «an item goes with itself; BLACK is neutral and goes with any colour», and PATTERN ✓ `SAME_ITEM` the same way. The client words a ✓ line by its code (`client/src/why.ts:68`): «Одна и та же вещь — с собой она сочетается» — for an outfit of a dress and a bag. `Explain.ruleLine` takes the first pair's code, and the first pair here is the bag with itself; the duplicate is already reported as `TWO_OF_A_KIND` («Black leather work bag is listed twice; an outfit has it once»), so the tick says nothing about the real pair

Decision (without Aika): in a ✓ line a pair of the same `ItemId` is skipped for the line's code and reasons, unless
every pair is such a pair (then it stays `SAME_ITEM`); not taken: dropping duplicates from `items` (the line is
about every item as sent, WR-029), a new reason code (the contract's `ReasonCode` list would change); undo: remove
the skip in `Explain.ruleLine`. Add this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`,
pointing at WR-029.

Read `domain/src/main/java/wardrobe/domain/outfit/Explain.java` (`ruleLine`) and `ExplainTest` first. In the
pair loop, when `a.id().equals(b.id())` and the verdict goes, do not let it set `firstCode` or add its reason;
remember it only as a fallback. After the loop, if no other pair passed, use the fallback (`SAME_ITEM` and its
reason) so a line still has a code and a non-blank reason (`WhyLine` requires one). A failing self-pair cannot
happen (every rule lets an item go with itself, invariant 3); keep the ✗ path exactly as it is. `items` of the
line stays every id as sent, duplicates included. New test file only, plain JUnit in the style of `ExplainTest`
(build items with the same helpers or a small local factory); do not change `ExplainTest`, the rules, `OutfitCheck`
or `api/openapi.yaml`. Run `make test`.

### AUTO-20261214-6 — The avatar never says a garment fits where the server measured nothing
- status: todo
- size: S
- paths: `client/src/avatar/outfit.ts`, `client/test/avatar-fit-words.test.mjs`, `DECISIONS.md`
- verify: `cd client && node --test test/avatar-fit-words.test.mjs test/avatar.test.mjs test/try-on.test.mjs test/fit-notes.test.mjs && npx tsc --noEmit`
- expect: green; `fitRows` words a drawn layer with no notes «по указанным меркам замечаний нет» and an undrawn one (SHOES) «по указанным меркам замечаний нет; на кукле не нарисовано»; `sizedFitRows` still turns a layer sent without a size into «размер не указан» (not ok); for layers of every type with `fit: []`, sized or not, no row text contains «сидит» or «(размер не указан)»; a layer with notes is worded as today; `avatar.test.mjs`, `try-on.test.mjs`, `fit-notes.test.mjs` unchanged and green
- source: docs/backlog/proposals/2026-12-14-user.md#2
- added: 2026-12-14

Why: `client/src/avatar/outfit.ts` (`fitRows`) writes «замечаний нет (размер не указан)» for every layer without notes. Since WR-156 the screen passes the rows through `sizedFitRows` (`client/src/avatar/tryOn.ts`), which already says «размер не указан» for an item sent without a size — so the parenthesis now survives only on rows that *were* sent with a size, where it is false. I dressed my figure with black loafers `{"length":240}` and a shift dress without a size: the server answered `fit: []` for both; the loafers' row would read «замечаний нет (размер не указан); на кукле не нарисовано» although I gave a size, and `Fit.relevantParts` checks nothing for SHOES or ACCESSORY, and no `length` at all (DECISIONS.md, WR-018). Queued AUTO-20261202-11 (written before WR-156) would make such a row «сидит по размеру» — a claim about shoes nobody measured

Decision (without Aika): a layer sent with a size and given no note reads «по указанным меркам замечаний нет», never
«сидит»; not taken: «сидит по размеру» (AUTO-20261202-11: the client cannot tell which parts the server measured
without re-implementing `Fit.relevantParts`), a new field in the answer saying what was measured (a contract change);
undo: the old string in `fitRows`. Add this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`,
pointing at WR-018 and WR-156. If AUTO-20261202-11 has already merged, replace its «сидит по размеру» by this text
and its «размер не указан — посадку не проверить» is left as it is (only the sized text changes).

Read `client/src/avatar/outfit.ts` (`fitRows`, `noteText`) and `client/src/avatar/tryOn.ts` (`sizedFitRows`)
first. Change only the text of a row without notes in `fitRows`; `ok` stays exactly as today (true when there
are no notes — `sizedFitRows` sets it false for an unsized item), the «; на кукле не нарисовано» suffix stays, the
words of server notes stay. The client decides nothing about fit and must not list which types the server measures.
New test file only (`node --test`, in the style of `try-on.test.mjs`): a TOP and a SHOES layer with `fit: []`, once
with a request that sends sizes for both and once with none, through `sizedFitRows(fitRows(...), ids, request)`.
Do not change existing tests, `Avatar.tsx`'s layout or any style (look is Aika's). Run `make test`.

### AUTO-20261214-7 — Refuse an enum name in a request body that has leading or trailing whitespace
- status: todo
- size: S
- paths: `app/src/main/java/wardrobe/app/web/StrictJson.java`, `app/src/test/java/wardrobe/app/StrictEnumBodyApiTest.java`, `DECISIONS.md`
- verify: `./gradlew :app:test --tests 'wardrobe.app.StrictEnumBodyApiTest' --tests 'wardrobe.app.StatusApiTest'`
- expect: green; `PUT /items/white-shirt/status` with `{"status":"IN_WASH "}` and with `{"status":" IN_WASH"}` each answer 400 `BAD_REQUEST` and a following `GET /items/white-shirt` still says `"status":"CLEAN"`; `POST /buy/check` with `"colour":"WHITE "` answers 400; `{"status":"IN_WASH"}` still answers 200; the new tests failed before the fix
- source: issue#328#1
- added: 2026-12-14
- priority: bug

Why: `app/src/main/java/wardrobe/app/web/StrictJson.java:26-36`: Jackson's enum reader trims a string it cannot find and tries again, so `PUT /items/white-shirt/status {"status":"IN_WASH "}` answers 200 and moves the shirt to `IN_WASH`. This is the same on `main` (13a1f6c: `{"status":"CLEAN "}` was read as `CLEAN`). `api/openapi.yaml` `ItemStatus` and the card enums are exact string lists, so a padded name is a value the contract does not allow, and it is applied rather than refused (intent 01, invariant 5). `POST /items` already compares names exactly (`AddItemController.word`). Found by AUTO-20261214-2, reviewer (dim=deep), 2026-12-14

In the same `StrictJson` customizer, make an enum in a request body accept only its exact name. Jackson trims and retries in `EnumDeserializer`'s fallback path, so check which feature or coercion turns that off in the Jackson version in use. If none does, use one enum-wide approach in `StrictJson` with no per-record annotations. Add tests next to the AUTO-20261214-2 ones and a DECISIONS.md bullet. Do not change existing tests.

### AUTO-20261215-1 — Pin that /avatar/dress refuses an unknown key the contract does not forbid yet
- status: todo
- size: S
- paths: `app/src/test/java/wardrobe/app/AvatarStrictBodyTest.java`, `DECISIONS.md`
- verify: `./gradlew :app:test --tests 'wardrobe.app.AvatarStrictBodyTest' --tests 'wardrobe.app.AvatarApiTest'`
- expect: green; `POST /avatar/dress` with a valid body plus `"extra":1` at top level answers 400 `Error` (`BAD_REQUEST`), and with `"extra":1` inside `items[0]` answers 400 `Error` (`BAD_REQUEST`); a `DECISIONS.md` bullet names `DressRequest`, `DressItem`, `additionalProperties` and issue #312; `AvatarApiTest` unchanged
- source: docs/backlog/proposals/2026-12-14-summary.md#1
- added: 2026-12-15

Why: issue #312 — `api/openapi.yaml` `DressRequest`/`DressItem` have no `additionalProperties: false`, but since AUTO-20261130-2 (`StrictJson.java`) the server refuses unknown keys there with 400; intake cannot take a change of `api/**` (intake log 2026-12-14, «not taken»)

Decision (without Aika): `api/openapi.yaml` stays as it is; the server's 400 for an unknown key in `DressRequest`
or `DressItem` is known and not yet in the contract; adding `additionalProperties: false` to both schemas is a
contract task for Aika's queue (issue #312). Not taken: a contract change through intake (intake refuses `api/**`);
letting the server accept unknown keys on `/avatar/dress` (AUTO-20261130-2 made every body strict on purpose). Undo:
delete the bullet and the test file when the contract changes. Add this as one bullet to `DECISIONS.md` under
`## Backlog run (December 2026)`, prefixed `AUTO-<this task's id>:`.

Read `app/src/test/java/wardrobe/app/AvatarApiTest.java` (a valid dress body and the `@SpringBootTest` setup) and
`app/src/test/java/wardrobe/app/StrictBodyApiTest.java` (how a 400 `Error` is checked against the contract's `Error`
schema) first. Write only the new test file: one case with the extra key at top level, one inside `items[0]`, both
expecting 400 and an `Error` body valid against the contract. Change no source file and no existing test. If the
answer is not 400, do not change the server: write what it answers in the PR and a tech-debt note.

### AUTO-20261215-2 — Add tests for slugs of names typed with decomposed accent marks
- status: todo
- size: S
- paths: `domain/src/test/java/wardrobe/domain/SlugsDecomposedTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.SlugsDecomposedTest'`
- expect: green; the tests cover «и» + U+0306 + «огурт» → `yogurt`, «е» + U+0308 + «лка» → `elka`, "İstanbul" → `istanbul`, "cafe" + U+0301 + " noir" → `cafe-noir`, a name of only combining marks → `item`
- source: docs/backlog/tech-debt/2026-12-14-AUTO-20261201-10-1.md#1
- added: 2026-12-15

Why: `domain/src/main/java/wardrobe/domain/Slugs.java` — AUTO-20261201-10 made `Slugs` skip combining marks, but its only test path was the existing `SlugsTest.java`, which the merge gate refuses to change, so the behaviour has no committed test (DECISIONS.md, AUTO-20261201-8); found by AUTO-20261201-10, executor, 2026-12-14

Create the new test file `SlugsDecomposedTest.java` (do not touch `SlugsTest.java`) with one assertion per case above,
writing the combining marks as `̆`, `̈`, `́` escapes so they are visible in the source. These cases
were checked locally by AUTO-20261201-10: they fail on the code before it and pass after.

### AUTO-20261215-3 — Add tests for anchor-aware missing types in Suggest
- status: todo
- size: S
- paths: `domain/src/test/java/wardrobe/domain/suggest/SuggestMissingAnchorTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.suggest.SuggestMissingAnchorTest'`
- expect: green; four tests: anchor BOTTOM with a DRESS and SHOES but no TOP → no suggestions, `missing = [TOP]`, no rejections; anchor TOP with a DRESS and SHOES but no BOTTOM → `missing = [BOTTOM]`, no rejections; anchor DRESS with a TOP (no shoes) → `missing = [SHOES]`; anchor SHOES with a DRESS → `missing = []`, one suggestion `d+s`
- source: docs/backlog/tech-debt/2026-12-15-AUTO-20261129-3-1.md#1
- added: 2026-12-15

Why: `domain/src/main/java/wardrobe/domain/suggest/Suggest.java` (`missing`) — AUTO-20261129-3 made `missing` take the anchor into account, but its only test path was the existing `SuggestTest.java`, which the merge gate refuses to change, so the behaviour has no committed test (DECISIONS.md, AUTO-20261201-8; issue #309); found by AUTO-20261129-3, executor, 2026-12-15

Create the new test file `SuggestMissingAnchorTest.java` (do not touch `SuggestTest.java`) with the content
below (also in commit `a6d1983` of the branch `claude/auto-20261129-3`, while it exists);
it uses the helpers of `SuggestItems` (`item`, `id`, `ids`, `YES`) and builds the request as
`new SuggestRequest(20, Optional.of(id(anchor)), Optional.empty(), Optional.empty(), Optional.empty())`.
AUTO-20261129-3 checked it locally: the BOTTOM and TOP tests fail on the code before the fix, all four pass after.

```java
package wardrobe.domain.suggest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static wardrobe.domain.suggest.SuggestItems.YES;
import static wardrobe.domain.suggest.SuggestItems.id;
import static wardrobe.domain.suggest.SuggestItems.ids;
import static wardrobe.domain.suggest.SuggestItems.item;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import wardrobe.domain.Item;
import wardrobe.domain.ItemType;

/** {@code missing} with the anchor in mind (AUTO-20261129-3). */
class SuggestMissingAnchorTest {

    private static SuggestRequest anchored(String anchor) {
        return new SuggestRequest(20, Optional.of(id(anchor)), Optional.empty(), Optional.empty(), Optional.empty());
    }

    @Test
    void aBottomAnchorWithADressButNoTopIsMissingTheTop() {
        List<Item> catalogue = List.of(item("b", ItemType.BOTTOM), item("d", ItemType.DRESS),
                item("s", ItemType.SHOES));

        SuggestResult result = new Suggest(YES).suggest(catalogue, anchored("b"));

        assertEquals(List.of(), result.suggestions());
        assertEquals(List.of(ItemType.TOP), result.missing());
        assertEquals(List.of(), result.rejections());
    }

    @Test
    void aTopAnchorWithADressButNoBottomIsMissingTheBottom() {
        List<Item> catalogue = List.of(item("t", ItemType.TOP), item("d", ItemType.DRESS),
                item("s", ItemType.SHOES));

        SuggestResult result = new Suggest(YES).suggest(catalogue, anchored("t"));

        assertEquals(List.of(ItemType.BOTTOM), result.missing());
        assertEquals(List.of(), result.rejections());
    }

    @Test
    void aDressAnchorMissesNothingForTheBody() {
        List<Item> catalogue = List.of(item("d", ItemType.DRESS), item("t", ItemType.TOP));

        SuggestResult result = new Suggest(YES).suggest(catalogue, anchored("d"));

        assertEquals(List.of(ItemType.SHOES), result.missing());
    }

    @Test
    void aShoesAnchorKeepsTheBodyFree() {
        List<Item> catalogue = List.of(item("s", ItemType.SHOES), item("d", ItemType.DRESS));

        SuggestResult result = new Suggest(YES).suggest(catalogue, anchored("s"));

        assertEquals(List.of(), result.missing());
        assertEquals(List.of("d+s"), ids(result));
    }
}
```

### AUTO-20261215-4 — A coat without a size is drawn with room for the clothes under it (вид проверяет Aika)
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/avatar/Placement.java`, `domain/src/test/java/wardrobe/domain/avatar/PlacementOuterwearTest.java`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.avatar.*' && ./gradlew :app:test --tests 'wardrobe.app.AvatarApiTest'`
- expect: green; with `TestFigures` (the figure `PlacementTest` uses), an OUTERWEAR of `GarmentSize.empty()` has `topHalfWidth` = `figure.chestHalfWidth() + Figure.halfWidthOfGirth(Fit.MIN_EASE_CHEST + Fit.OUTERWEAR_LAYER_EASE)` and `bottomHalfWidth` = `figure.hipHalfWidth() + Figure.halfWidthOfGirth(Fit.MIN_EASE_HIPS + Fit.OUTERWEAR_LAYER_EASE)`, each wider than a sizeless TOP's at the same edge; the girth that width stands for is not `TOO_TIGHT` by `Fit.check` for OUTERWEAR (within the 1 mm rounding `PlacementTest` already allows); a sizeless TOP, DRESS and BOTTOM keep today's widths; a coat whose size gives a chest keeps exactly `Figure.halfWidthOfGirth(chest)`; the new test's OUTERWEAR cases fail before the change; `PlacementTest` unchanged and green
- source: docs/backlog/proposals/2026-12-15-analyst.md#1
- added: 2026-12-15

Why: AUTO-20261202-9 (merged 2026-12-15, `domain/src/main/java/wardrobe/domain/avatar/Fit.java:28,54`) decided that outerwear needs `OUTERWEAR_LAYER_EASE` = 80 mm more girth than the body + minimum ease, so a coat at body + `MIN_EASE_CHEST` is `TOO_TIGHT`. But `Placement.halfWidth` (`Placement.java:94-98`, called from `halfWidthAt`, lines ~84-92) draws every sizeless garment at body + minimum ease, outerwear included: the default coat is drawn exactly as wide as the top under it, at a width the server's own fit rule calls too tight. Two rules about the same coat disagree; the task of AUTO-20261202-9 told its executor not to touch `Placement`, so nobody closed it.

Decision (without Aika): a sizeless OUTERWEAR is drawn at body + minimum ease + `Fit.OUTERWEAR_LAYER_EASE` at every
girth (chest, waist, hips), reusing the constant from `Fit` (one number in one place); not taken: leaving the drawing
as it is (the drawn coat contradicts `Fit`), a second drawing-only constant (two numbers to keep equal). Undo: drop the
layer argument in `Placement.halfWidthAt`. Add this as one bullet to `DECISIONS.md` under
`## Backlog run (December 2026)`, prefixed with this task's id, and say the look is a draft that Aika checks.

Read `Placement.java`, `Fit.java` and `PlacementTest.java` first. In `Placement`, pass the garment type to
`halfWidthAt` and add `Fit.OUTERWEAR_LAYER_EASE` to the ease only when the type is OUTERWEAR and the size has no girth
for that edge; a girth given by the size is drawn as it is. Update the class comment's "Width at an edge" sentence.
Do not change `Fit`, `Figure`, the client or any existing test. New test file only, in the style of `PlacementTest`.
The PR says «draft — вид проверяет Aika»: a coat without a size now looks a little wider than the top under it.

### AUTO-20261215-5 — The contract's check names, check codes and occasions are the domain's
- status: todo
- size: S
- paths: `app/src/test/java/wardrobe/app/ContractCheckCodesTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.ContractCheckCodesTest'`
- expect: green on the current code; the contract's `CheckCode` enum equals, in order, `WholeVerdict.Code`, then `OccasionVerdict.Code`, then `WeatherVerdict.Code`, then `RepeatVerdict.Code`, then `NOT_CLEAN`, `WRONG_FORMALITY`, `NO_OUTFIT`; `CheckName` equals `PREFILTER`, `WholeVerdict.Check`, `OCCASION`, `WeatherVerdict.Check`, `REPEAT`, `PAIRS`, and also equals `Suggest.CHECK_ORDER`; `Occasion` equals `Occasion.values()`; `Doubt.why` equals `Doubt.Why.values()`; each failure message names the schema and the Java enum
- source: docs/backlog/proposals/2026-12-15-analyst.md#2
- added: 2026-12-15

Why: `ContractCodesTest.java:34-43` (AUTO-20261202-2) compares nine code lists with their Java enums, and `ContractEnumsTest`/`ContractEnumCopiesTest` cover the item enums, but the contract's `CheckName` and `CheckCode` (`api/openapi.yaml` ~1603-1612), `Occasion` (~1566-1568) and `Doubt.why` (~2062) are compared with nothing on the server side. The client words every `CheckCode` (`client/src/checks.ts:62`, `CHECK_TEMPLATE`, checked against the contract by `outfits-client.test.mjs`), so a code the domain gains (say a new `WeatherVerdict.Code`) without the contract reaches the client unannounced while every test stays green — the gap AUTO-20261202-2 closed for the other codes. The prefilter codes are strings in `Suggest.java:44-45,158-170`.

Read `app/src/test/java/wardrobe/app/ContractCodesTest.java` and `ContractEnumsTest.java` first (how the yaml is read
as text from the test classpath; `ContractEnumsTest.schemaBlock`/`enumOf` are package-visible and may be reused).
`Occasion`, `CheckName` and `CheckCode` are top-level `type: string` schemas, so read the `enum: [ … ]` of the schema
block itself (it spans lines for `CheckCode`). `Suggest.CHECK_ORDER` is package-private: read it by reflection
(`getDeclaredField("CHECK_ORDER")`, `setAccessible(true)`), or leave that one comparison out and say so in the PR.
Reference the enums by class, never by a copied literal list (the three prefilter-only codes and the five plain check
names are the only literals). Do not edit main code or existing tests; if a list differs on merged code, do not change
the contract: write which list and which enum in the PR and in a tech-debt note.

### AUTO-20261215-6 — ArchUnit: only `Today` turns the clock into a day
- status: todo
- size: S
- paths: `app/src/test/java/wardrobe/app/TodayRulesTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.TodayRulesTest'`
- expect: green on the current code; a rule says no class in `wardrobe.app..` other than `wardrobe.app.Today` and `wardrobe.app.ClockConfig` depends on `java.time.Clock`; a second test method checks a small fixture class nested in the test (one that holds a `Clock` and calls `LocalDate.now(clock)`) and shows the rule reports it, so the rule is not vacuous
- source: docs/backlog/proposals/2026-12-15-analyst.md#3
- added: 2026-12-15

Why: AUTO-20261202-7 (merged 2026-12-15) made `app/src/main/java/wardrobe/app/Today.java` the one place that turns the `Clock` bean into a `Day`, replacing seven copies; its `verify` was a one-off `grep`, and `ClockRulesTest.java:32-36` (AUTO-20261201-2) forbids only the clock-less `LocalDate.now()`, explicitly allowing `now(Clock)`. Nothing keeps the next REST task from injecting `Clock` again and writing its own conversion — the duplication AUTO-20261202-7 removed (CLAUDE.md: what a test can check is checked there). Today `grep -rn Clock app/src/main/java` finds only `Today.java` and `ClockConfig.java`.

Read `app/src/test/java/wardrobe/app/ClockRulesTest.java` (how the classes are imported and how its non-vacuity
check is done) and `ArchitectureTest.java` first, and copy that style. Import only main classes for the real rule
(`ImportOption.DoNotIncludeTests`), so test configurations with their own `@Primary Clock` are not caught. Do not edit
`ClockRulesTest`, `ArchitectureTest` or any main code.

### AUTO-20261215-7 — Say «Вещь сейчас не в шкафу», not «не чистая», when the server refuses an item that is away
- status: todo
- size: S
- paths: `client/src/errors.ts`, `client/test/errors-not-clean.test.mjs`, `DECISIONS.md`
- verify: `cd client && node --test test/errors-not-clean.test.mjs test/errors.test.mjs test/outfits-client.test.mjs && npx tsc --noEmit`
- expect: green; `errorText(new ApiError(409, 'ITEM_NOT_CLEAN', m))` gives title `Вещь сейчас не в шкафу — в стирке, в ремонте или в поездке` and detail `m`; the title contains neither «чист» nor an enum name; the new test fails before the change; `errors.test.mjs` unchanged and green
- source: docs/backlog/proposals/2026-12-15-analyst.md#4
- added: 2026-12-15

Why: AUTO-20261202-8 (merged 2026-12-15) changed the server's words because «a coat at the tailor is not dirty» (`domain/src/main/java/wardrobe/domain/outfit/OutfitProblem.java:18-27`), but the client's title for the same refusal still says it: `client/src/errors.ts:21` `ITEM_NOT_CLEAN: 'Вещь сейчас не чистая'`. Since AUTO-20261201-7 (`client/src/screens/loadItems.ts`, `messageOf`) a screen shows that title instead of the server's message, so an anchor in repair (409 `ITEM_NOT_CLEAN` from `GET /items/{id}/outfits`, `client/src/api/outfits.ts:233`) reads «не чистая» again. The client's other text for the same case already names the three places: `client/src/checks.ts:96` «в стирке, в ремонте или в поездке».

Decision (without Aika): the `ITEM_NOT_CLEAN` title is «Вещь сейчас не в шкафу — в стирке, в ремонте или в поездке»;
not taken: keeping «не чистая» (the wording AUTO-20261202-8 removed on the server), naming the one status in the
title (the title is chosen by code only; the server's message is the detail). Undo: restore the old string. Add this
as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`, prefixed with this task's id.

Change only that one entry of `ERROR_TITLES`. No test pins the old title (`grep -rn "не чистая" client/test` finds
none on 15 December). New test file in the style of `client/test/errors.test.mjs` (import `errors.ts` and
`api/http.ts` directly). Do not touch `checks.ts`, `why.ts` or `builder.test.mjs` (their «не чистое» lines are pinned by
existing tests and are about a different line).

### AUTO-20261215-8 — One wording of a failed call for every screen
- status: todo
- size: S
- paths: `client/src/errors.ts`, `client/src/screens/Calendar.tsx`, `client/src/screens/WearStats.tsx`, `client/src/screens/Wardrobe.tsx`, `client/src/screens/Collection.tsx`, `client/src/screens/Home.tsx`, `client/test/fail-text.test.mjs`
- verify: `cd client && node --test test/fail-text.test.mjs test/errors.test.mjs test/errorText.test.mjs test/screens.test.mjs test/trip-plan-choice.test.mjs && npx tsc --noEmit && ! grep -nE 'const (serverMessage|messageOf) =' src/screens/*.tsx`
- expect: green; the grep prints nothing; `errors.ts` exports `failDetail(e)` (an `ApiError` → `errorText(e).detail`, an `Error` → its message, anything else → `String(e)`) and `failText(e)` (an `ApiError` → `<title>: <detail>`, otherwise as `failDetail`); the five screens show the same text as before (Calendar, WearStats, Wardrobe, Collection the detail; Home title and detail); `messageOf` in `loadItems.ts` and `errorText.test.mjs` unchanged
- source: docs/backlog/proposals/2026-12-15-analyst.md#5
- added: 2026-12-15

Why: CLAUDE.md "One rule lives in one place": what a screen says about a failed call is written six times — the same `serverMessage` lambda in `client/src/screens/Calendar.tsx:42`, `WearStats.tsx:51`, `Wardrobe.tsx:27`, `Collection.tsx:28`, and the same title-plus-detail function as `messageOf` in `Home.tsx:48-49` (shadowing the exported `messageOf` of `loadItems.ts`, which since AUTO-20261201-7 means something else: the title only) and as `failText` in `Trip.tsx:26-30`. Two functions named `messageOf` that answer differently invite the next screen to pick the wrong one.

Add `failDetail` and `failText` to `client/src/errors.ts` next to `errorText` (import `ApiError` as a value from
`./api/http.ts`; check that `http.ts` does not import `errors.ts`, so there is no cycle). In each of the five screens
delete the local function and use the matching export; keep every screen's text exactly as it is today. Do not change
`loadItems.ts`'s `messageOf` (pinned by `errorText.test.mjs` for the item screen) or any existing test. New test file
covering both functions for an `ApiError` with and without `fields`, a plain `Error` and a string. No look changes.
Leave `Trip.tsx`'s `failText` as it is: `client/test/trip-plan-choice.test.mjs:139` loads Trip with a fake
`../errors.ts` that has only `errorText`, and that existing test cannot be edited; say so in the PR.

### AUTO-20261215-9 — A hedged card type stays unknown instead of being read by its last word
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/card/CardParser.java`, `domain/src/test/java/wardrobe/domain/card/CardParserHedgedTypeTest.java`, `docs/cards.md`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.card.*' && ./gradlew :app:test --tests 'wardrobe.app.*Card*'`
- expect: green; `CardParser.read` of `type: top or dress`, `type: dress or top`, `type: not a dress`, `type: dress, not a skirt`, `type: unsure, maybe a dress`, `type: shoes or bag`, `type: jacket / coat`, `type: top and skirt`, `type: платье или юбка`, `type: не платье`, `type: может быть платье` each give type empty and one `Doubt` with key `type`, the raw value as written and `UNREADABLE`; `type: ankle boots` → SHOES, `type: trench coat` → OUTERWEAR, `type: shirt dress` → DRESS, `type: кожаные ботинки` → SHOES, `type: верхняя одежда` → OUTERWEAR, all with no doubt for `type`; every existing card test (fixtures of `cards/` and `card-kinds/`) unchanged and green
- source: docs/backlog/proposals/2026-12-15-user.md#1
- added: 2026-12-15
- priority: bug

Why: `POST /cards/parse` with `{"answer":"type: top or dress"}` answered `"type":"DRESS"` and no doubt for `type`; `dress or top` → TOP, `not a dress` → DRESS, `dress, not a skirt` → BOTTOM, `unsure, maybe a dress` → DRESS, `shoes or bag` → ACCESSORY. `CardParser.type` (lines ~134-141) reads any several-word value by its last word alone ("the earlier words are never looked up", `docs/cards.md`, «Several words: the last word decides»), so a model that hesitates between two kinds gets the second one picked for it, silently. Intent 01 invariant 5 and CLAUDE.md: a field a model answer garbles stays unknown; never guess it

Read `CardParser.java` (the `type` method and the class comment), `docs/cards.md` («Garment words», «Several words:
the last word decides») and `CardParserKindsTest.java` first.

Change only the last-word step of `CardParser.type`: the whole-value lookup stays first and unchanged (so
«верхняя одежда» and any whole table word still read). Before falling back to the last word, the value is
**hedged** — and then the type stays unknown (empty, which already produces the `UNREADABLE` doubt in `read`) — when,
after lower-casing (and «ё» → «е», as elsewhere):

- it holds any of the characters `,` `/` `;` `?` `(` `|` `&` `+`, or
- any of its whitespace-separated words is one of: `or`, `and`, `not`, `no`, `maybe`, `perhaps`, `possibly`,
  `probably`, `unsure`, `either`, `with`, `или`, `либо`, `и`, `не`, `нет`, `может`, `возможно`, `наверное`,
  `похоже`, `с`.

Keep the hedge words in one `private static final Set<String>` in `CardParser` with a comment saying why (a model
that hesitates names two kinds; the last word would pick one). Do not look up the earlier words in the type tables
(«shirt dress» stays DRESS by its last word). Seasons, colour and the other keys are not touched.

New test file only (`CardParserHedgedTypeTest`), the cases of `expect`, each asserting both the type and the doubt.
In `docs/cards.md` add one sentence at the end of «Several words: the last word decides»: «A value that hedges — a
comma, slash, semicolon, question mark or bracket, or a word such as or, and, not, maybe, или, и, не, может — is not
read by its last word: `type` stays unknown with a doubt.» (Do not change the fixture tables; fixtures are
append-only.)

Decision (without Aika): a hedged several-word type is unknown with an UNREADABLE doubt; not taken: reading the first
type word, refusing every several-word value, looking up earlier words to detect two kinds; undo: delete the hedge
check in `CardParser.type`. Add this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`.

### AUTO-20261215-10 — Count «days since last worn» to today when the period asked ends after today
- status: todo
- size: S
- paths: `app/src/main/java/wardrobe/app/web/WearStatsController.java`, `app/src/main/java/wardrobe/app/web/WearHighlightsController.java`, `app/src/test/java/wardrobe/app/WearFutureEndApiTest.java`, `docs/backlog/tech-debt/2026-12-15-stats-future-end.md`, `DECISIONS.md`
- verify: `./gradlew :app:test --tests 'wardrobe.app.WearFutureEndApiTest' --tests 'wardrobe.app.WearStatsApiTest' --tests 'wardrobe.app.WearHighlightsApiTest'`
- expect: green; with the test clock's today and an item worn today: `GET /stats/wear?from=<first of month>&to=<last of month>` answers `"to"` = the last of month (as asked), `timesWorn` 1 and `daysSinceLastWorn` 0; `GET /stats/forgotten?days=14&to=<today + 16>` does not list that item; `GET /stats/most-worn?to=<today + 16>` gives it `daysSinceLastWorn` 0; `GET /stats/wear?from=<today + 10>&to=<today + 20>` answers 200 with every `timesWorn` 0 (not a 400); a `to` of today or earlier answers exactly as before; `WearStatsApiTest` and `WearHighlightsApiTest` unchanged and green
- source: docs/backlog/proposals/2026-12-15-user.md#2
- added: 2026-12-15

Why: after `POST /wear` of today's outfit (sky blue shirt, navy trousers, camel coat, ankle boots, 2026-12-15), `GET /stats/forgotten?days=14&to=2026-12-31` listed all four as forgotten with `daysSinceLastWorn: 16`, and `GET /stats/wear?from=2026-12-01&to=2026-12-31` — the period the calendar asks for (`client/src/calendarScreen.ts:70`, `monthPeriod`, used in `screens/Calendar.tsx:86`) — said `daysSinceLastWorn: 16` for a shirt worn this morning. The contract allows a `to` after today and counts «days from lastWorn to the period's end» (`api/openapi.yaml`, `ItemWear.daysSinceLastWorn`), a day that has not come; no wear can be logged after today (`LogWear` refuses it), so a future end only inflates the number

Read `WearStatsController.java`, `WearHighlightsController.java`, the `ItemWear` and the three `/stats/*` entries
of `api/openapi.yaml`, and `WearStatsApiTest.java` (how the test clock and `WearLog` are set up) first.

In both controllers, after the asked end is read, compute the **counted end**: the earlier of the asked end and
`today.day()`, but never before `from` when `from` is given (so a period wholly in the future is not turned into
«from is after to»). Pass the counted end to `WearStats.of` instead of the asked end. The answer's `to` stays the day
asked (the calendar shows its month). The domain is not changed: counts are identical, since nothing is logged after
today. Do not edit `api/openapi.yaml` (intake does not take it); instead add the tech-debt note
`docs/backlog/tech-debt/2026-12-15-stats-future-end.md` in the format of `docs/backlog/TECH-DEBT.md`, asking for one
sentence in the descriptions of `/stats/wear`, `/stats/forgotten` and `/stats/most-worn` («A `to` after today is
counted as today: no wear is logged after today, and days since the last wear are counted to today.») and for
`daysSinceLastWorn` to read «Days from lastWorn to the period's end or today, whichever is earlier; null if never
worn in the period.». The answers' shapes do not change, so every contract test stays green. New test file only.

Decision (without Aika): count to the earlier of `to` and today, echo `to` as asked; not taken: refusing a `to` after
today with 400 (the calendar asks for whole months), counting to the future day (today's behaviour); undo: pass the
asked end again. Add this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`.

### AUTO-20261215-11 — Logging the same outfit twice on one day keeps one event
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/wear/LogWear.java`, `domain/src/test/java/wardrobe/domain/wear/LogWearSameEventTest.java`, `app/src/test/java/wardrobe/app/WearSameEventApiTest.java`, `docs/backlog/tech-debt/2026-12-15-wear-same-event.md`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.wear.*' && ./gradlew :app:test --tests 'wardrobe.app.WearSameEventApiTest' --tests 'wardrobe.app.WearApiTest'`
- expect: green; `LogWear.log(day, [shirt, trousers], today)` twice leaves one event in the log and both calls return an equal `WearEvent`; `[trousers, shirt]` after `[shirt, trousers]` on the same day is the same event (one in the log); `[shirt]` after `[shirt, trousers]` on the same day is a second event (two in the log, as `DECISIONS.md` WR-071 allows); the same items on another day are a second event; over HTTP two identical `POST /wear` bodies both answer 201 with the same body and `GET /wear` lists the event once; `LogWearTest` and `WearApiTest` unchanged and green
- source: docs/backlog/proposals/2026-12-15-user.md#3
- added: 2026-12-15

Why: I pressed «Надела» twice this morning: two `POST /wear` with `office-blue-cotton-shirt, office-navy-wool-trousers, office-camel-wool-coat, office-brown-ankle-boots` both answered 201 and the log holds the outfit twice for 2026-12-15. The statistics count distinct days, so they are right, but the calendar's «Итоги месяца» counts events (`client/src/calendarScreen.ts`, `monthTotals`: `outfits: events.length`) — «2 образа записано» for one morning — and the day shows the outfit twice. `LogWear.log` appends whatever it is given

Read `LogWear.java`, `WearEvent.java`, `WearLog.java`, `LogWearTest.java`, `FakeWearLog.java` and the `/wear` entry
of `api/openapi.yaml` first.

In `LogWear.log`, after the event is built and its ids checked, look through `log.all()` for an event on the same
day whose items are the same **set** of ids (order does not matter); if there is one, return it and do not append.
Otherwise append as today. Keep every refusal and its order as it is; the answer stays 201 with the event, so the
client and the contract's shapes need no change. Do not edit `api/openapi.yaml` (intake does not take it); add the
tech-debt note `docs/backlog/tech-debt/2026-12-15-wear-same-event.md` in the format of `docs/backlog/TECH-DEBT.md`,
asking for one sentence in the `/wear` POST description: «An event with the same day and the same set of items as one
already logged is not logged again; the answer is that event.» Two new test files only.

Decision (without Aika): an identical event (same day, same set) is kept once and answered as logged; not taken:
refusing it with 409 (a double tap is not an error), merging overlapping events, a way to delete an event (a feature);
undo: remove the look-up in `LogWear.log`. Add this as one bullet to `DECISIONS.md` under
`## Backlog run (December 2026)`.

### AUTO-20261215-12 — Read a singular `season:` key as `seasons`
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/card/CardParser.java`, `domain/src/test/java/wardrobe/domain/card/CardParserSeasonKeyTest.java`, `docs/cards.md`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.card.*'`
- expect: green; `CardParser.read("season: autumn, winter")` gives seasons WINTER, AUTUMN and no doubt for `seasons`; `Season: Summer` gives SUMMER; `season: summer` and `seasons: summer` in one answer give SUMMER (the same value twice is not a conflict, as for any key today); `season: summer` and `seasons: winter` give seasons empty with one doubt, key `seasons`, `CONFLICTING`; doubts keep the key `seasons`; every existing card test unchanged and green
- source: docs/backlog/proposals/2026-12-15-user.md#4
- added: 2026-12-15

Why: `POST /cards/parse` with `type: coat / colour: camel / … / season: autumn, winter / …` answered `seasons: []` and the doubt `{"key":"seasons","raw":"","why":"MISSING"}` — the line was there, written in the singular, which is how a model naturally titles one line of a card. `CardParser` keeps only lines whose key is exactly one of `KEYS` (line ~77), so the person fills two seasons by hand that the answer already gave. Not a guess: the same key spelled in the singular

Read `CardParser.java` (`valuesByKey`, around lines 70-80) first. Where a line's key is read, map `season` to
`seasons` before the `KEYS` check, through one small `private static final Map<String, String> KEY_ALIASES`
(`season` → `seasons`) with a comment; if a queued task has already added such a map (`color` → `colour`,
AUTO-20261203-3; Russian keys, AUTO-20261206-10), add the entry to that map instead of making a second one. Values
under the alias are collected with the canonical key, so a different value under `season` and `seasons` is
CONFLICTING by the existing rule. In `docs/cards.md`, under «What real answers look like around it», add one bullet:
«the key `season` in the singular — read as `seasons`». New test file only.

Decision (without Aika): `season` is an alias of the key `seasons`; not taken: other key aliases nobody has met yet
(`style`, `material`, `kind`), leaving the line unread; undo: remove the alias entry. Add this as one bullet to
`DECISIONS.md` under `## Backlog run (December 2026)`.

### AUTO-20261215-13 — Strip a value's Markdown emphasis only when it wraps the whole value
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/card/CardParser.java`, `domain/src/test/java/wardrobe/domain/card/CardParserEmphasisPairTest.java`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.card.*'`
- expect: green; `name: **Navy** jeans` gives name `**Navy** jeans` (not `Navy** jeans`), `name: Top *new*` gives `Top *new*` (not `Top *new`), `name: snake_` keeps `snake_`; `name: **Navy jeans**`, `**Type:** bottom`, `**type**: bottom`, `__type__: bottom` still read as before (CardParserMarkdownTest unchanged and green); the new test failed before the fix
- source: issue#351#1
- added: 2026-12-15
- priority: bug

Why: `domain/src/main/java/wardrobe/domain/card/CardParser.java` (`unemphasised`, `EMPHASIS_AT_ENDS`, added by AUTO-20261203-2) drops `*`/`_` at each end independently, so emphasis on only the first or last word of a name is half-stripped and the card shows a garbled name (`Navy** jeans`) as if it were known; found by AUTO-20261203-2, reviewer (dim=deep), 2026-12-15

In the value, drop a run of `*`/`_` at the start only together with the same run at the end (wrapping the whole
value). The `**Type:** bottom` form leaves `** bottom` as the value: handle it by recognising the bold key as a whole
(`**key:**` or `**key**:` at the start of the line) before splitting, not by stripping one-sided runs in the value.
Add a DECISIONS.md bullet under `## Backlog run (December 2026)`.

### AUTO-20261216-1 — Read a key or value wrapped in mirrored mixed emphasis (`**_x_**`, `_**x**_`)
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/card/CardParser.java`, `domain/src/test/java/wardrobe/domain/card/CardParserMixedEmphasisTest.java`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.card.*'`
- expect: green; `**_Type_**: bottom` and `_**Type**_: bottom` read type BOTTOM, `name: **_Navy_**` gives `Navy`; `**_Navy** jeans_`, `**Navy jeans*`, `**Navy** jeans` still stay as written; CardParserEmphasisPairTest and CardParserMarkdownTest unchanged and green; the new test failed before the fix
- source: issue#356#1
- added: 2026-12-16

Why: `domain/src/main/java/wardrobe/domain/card/CardParser.java` (`EMPHASISED_KEY`, `EMPHASIS_AROUND`, from AUTO-20261215-13) need the *same* run of `*`/`_` at both ends, so bold-italic written with mixed markers is no longer unwrapped: `**_Type_**: bottom` was BOTTOM before AUTO-20261215-13 and is now a skipped line (type MISSING), and `name: **_Navy_**` is shown as the known name `**_Navy_**`. Nothing is guessed (the field is unknown or literal), but a valid Markdown card shape is lost; found by AUTO-20261215-13, reviewer (dim=deep), 2026-12-16

Treat a closing run that is the mirror (reverse) of the opening run as wrapping too: `**_` … `_**` and `_**` … `**_`,
in both the emphasised key and the value. Keep the rule that the run must wrap the whole value and must not occur
inside it. Add a DECISIONS.md bullet under `## Backlog run (December 2026)`.

### AUTO-20261216-2 — Leave seasons unknown with a doubt when the seasons value has no season word
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/card/CardParser.java`, `domain/src/test/java/wardrobe/domain/card/CardParserSeasonsEmptyPartTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.card.*'`
- expect: green; `seasons: ,` → seasons empty with `Doubt[key=seasons, raw=",", why=UNREADABLE]`; `seasons: winter,,summer` and `seasons: winter,` → UNREADABLE (an empty part is not a season); `seasons: winter, summer` unchanged; the new test failed before the fix
- source: issue#357#1
- added: 2026-12-16
- priority: bug

Why: `domain/src/main/java/wardrobe/domain/card/CardParser.java` `seasons()` — `value.split(",")` drops trailing empty parts, so `seasons: ,` reads as a *known* empty set with no doubt at all (the card says nothing is uncertain), and `seasons: fall,` silently drops the empty part. Intent 01 invariant 5: a garbled field stays unknown with its doubt. Found by AUTO-20261203-3, reviewer, 2026-12-16 (pre-existing on main).

In `seasons()`, split with `split(",", -1)` so empty parts are kept; an empty part makes `word(Season.class, "")` empty, so the whole seasons value is unknown with an UNREADABLE doubt, as for any other unread word. Add one new test file with the cases above; do not change existing tests.

### AUTO-20261216-3 — Add committed tests for refusing a padded enum name in a request body
- status: todo
- size: S
- paths: `app/src/test/java/wardrobe/app/StrictEnumNameWhitespaceApiTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.StrictEnumNameWhitespaceApiTest' --tests 'wardrobe.app.StatusApiTest'`
- expect: green, 10 tests; with `StrictJson.ExactEnumName` removed from `StrictJson.strictRequestBodies`, 8 of the 10 fail (all padded cases; the 2 exact-name controls pass)
- source: docs/backlog/tech-debt/2026-12-16-AUTO-20261214-7-1.md#1
- added: 2026-12-16

Why: `app/src/main/java/wardrobe/app/web/StrictJson.java` — AUTO-20261214-7 refuses `"IN_WASH "`, `" IN_WASH"` and other padded enum names, but its tests could not be committed: main's `StrictEnumBodyApiTest.java` is protected and a new file was outside the task's paths (decision on PR #329, as AUTO-20261201-8). Found by AUTO-20261214-7, executor, 2026-12-16

Create `app/src/test/java/wardrobe/app/StrictEnumNameWhitespaceApiTest.java` from
`app/src/test/java/wardrobe/app/StrictEnumBodyApiTest.java` at commit `5492cce` (branch `claude/auto-20261214-7`),
renaming the class to `StrictEnumNameWhitespaceApiTest`. It covers: `PUT /items/white-shirt/status` with
`"IN_WASH "`, `" IN_WASH"`, `"\tIN_WASH"`, `"IN_WASH\n"`, `" "` → 400 `BAD_REQUEST` and a following
`GET /items/white-shirt` still `"status":"CLEAN"`; `POST /buy/check` with `"colour":"WHITE "` and with a padded
season in `seasons` → 400; exact `IN_WASH` → 200 and exact candidate → 200. This exact content was run on
2026-12-16 against the change: 10/10 green, and 8/10 failed with main's `StrictJson` before it. Do not change
main's `StrictEnumBodyApiTest.java`.

### AUTO-20261216-4 — Test that POST /outfits/fit refuses an empty body key within the contract
- status: todo
- size: S
- paths: `app/src/test/java/wardrobe/app/FitEmptyKeyTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.FitEmptyKeyTest'`
- expect: green; both cases fail against `FitController.java` as it was before AUTO-20261213-12 (checked by AUTO-20261213-12's run: 2 tests, 2 failed)
- source: docs/backlog/tech-debt/2026-12-16-AUTO-20261213-12-1.md#1
- added: 2026-12-16

Why: `app/src/main/java/wardrobe/app/web/FitController.java` `UnknownKey.of` — AUTO-20261213-12 fixed the answer to an empty key, but its task's `paths` named only the existing, append-only `FitUnknownKeysTest.java`, so the PR carries no test (decision on issue #306); found by AUTO-20261213-12, executor, 2026-12-16

Add a new file `FitEmptyKeyTest.java` with the same `@SpringBootTest(webEnvironment = RANDOM_PORT)` setup as
`FitUnknownKeysTest` (a `@Primary` `InMemoryItemCatalog(FitApiTest.ITEMS)`), posting to `/outfits/fit` and checking
every answer is 400 with `code` `BAD_REQUEST` and valid against `FitApiTest.ERROR`. Two cases:
1. `{"items":["white-shirt"],"":1}` → message exactly `an empty key is not a field of this request; the fields are
   items, occasion, weather`, and no `fields` member.
2. `FitUnknownKeysTest.ITEMS` plus `"weather": {"celsius": -15, "rain": false, "snow": true, "": 3}` → message starts
   with `weather: an empty key` and contains `celsius, rain, snow`; `fields` is `["weather"]`.

### AUTO-20261216-5 — Every reason about an unknown colour names the item as `<name> (<id>)`, written in one place
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/Item.java`, `domain/src/main/java/wardrobe/domain/match/ColourRule.java`, `domain/src/main/java/wardrobe/domain/outfit/rule/AccentRule.java`, `domain/src/main/java/wardrobe/domain/weather/WeatherCheck.java`, `domain/src/main/java/wardrobe/domain/occasion/OccasionCheck.java`, `domain/src/test/java/wardrobe/domain/ItemLabelTest.java`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.ItemLabelTest' --tests 'wardrobe.domain.match.*' --tests 'wardrobe.domain.outfit.*' --tests 'wardrobe.domain.weather.*' --tests 'wardrobe.domain.occasion.*' && ./gradlew :app:test --tests 'wardrobe.app.FitApiTest' --tests 'wardrobe.app.MatchesApiTest' --tests 'wardrobe.app.OutfitCheckApiTest' && test "$(grep -rn 'name() + " ("' domain/src/main/java | grep -c 'id()')" = 0`
- expect: green; the grep count is 0; `Item.label()` of an item `white-shirt` named `White shirt` is `White shirt (white-shirt)`; `new ColourRule().judge(black a, unknown b)` gives reason `colour of <b.label()> is unknown`, two unknown items `colours of <a.label()> and <b.label()> are unknown`; the `AccentRule` UNKNOWN_COLOUR reason is `the colour of <label>, <label> is not known, so the accents cannot be counted`; the `WeatherCheck` and `OccasionCheck` reasons are word for word as before (`WeatherReasonNamesTest`, `OccasionTest` unchanged and green); codes, `goes` and `items` lists unchanged; the new test's ColourRule and AccentRule cases fail before the change; `ColourRuleTest` and `WholeRulesTest` unchanged and green
- source: docs/backlog/proposals/2026-12-16-analyst.md#1
- added: 2026-12-16

Why: AUTO-20261203-4 (merged 2026-12-16) decided that a reason names an item as a person reads it, `<name> (<id>)` (`domain/src/main/java/wardrobe/domain/weather/WeatherCheck.java:146-149`, as `domain/src/main/java/wardrobe/domain/occasion/OccasionCheck.java:34`), but the two reasons about an unknown colour still give bare slugs: `domain/src/main/java/wardrobe/domain/match/ColourRule.java:30,45-50` («colour of item white-shirt is unknown», which reaches `/items/{id}/matches`, the buy check and `POST /outfits/check` through `Combination`) and `domain/src/main/java/wardrobe/domain/outfit/rule/AccentRule.java:36-39` (the ACCENTS line of `POST /outfits/fit`, in the same list as the named weather and occasion lines). The `<name> (<id>)` format itself is now written twice (WeatherCheck, OccasionCheck); two more copies would make four (CLAUDE.md: one rule lives in one place).

Decision (without Aika): an unknown-colour reason names each item as `<name> (<id>)`, and that format lives in one
public method `Item.label()`; not taken: bare ids (the wording AUTO-20261203-4 moved away from), a fifth private
helper per class; undo: make `label()` return `id().value()`, or inline it back. Add this as one bullet to
`DECISIONS.md` under `## Backlog run (December 2026)`, prefixed with this task's id.

Read `Item.java`, `ColourRule.java`, `AccentRule.java`, `WeatherCheck.java` (its private `name(Item)`) and
`OccasionCheck.java` first. Add `public String label()` to `Item` returning `name + " (" + id.value() + ")"`, with a
Javadoc saying it is how a reason names an item. Replace `WeatherCheck.name` and the inline copy in `OccasionCheck`
with it (their output must not change by one character). In `ColourRule.unknownIds` (rename it freely) and in
`AccentRule`'s UNKNOWN_COLOUR branch, use `label()` instead of the id; keep every other word. Existing tests pin only
fragments (`ColourRuleTest.java:19-28` checks that the reason contains `b`, `unknown`, and not `item a`; items there
are named `test a`, `test b`), so they stay green — run them. Do not change `Ranking.java`: `RankingTest.java:158`
pins `the pattern of b is not known`, and an existing test may not change; say so in the PR. New test file only, with
items built in the test (invented names). No client change: the client words its own lines from codes.

### AUTO-20261216-6 — ArchUnit: only `MatchConfig` builds the combination rules the server judges with
- status: todo
- size: S
- paths: `app/src/test/java/wardrobe/app/StandardRulesTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.StandardRulesTest'`
- expect: green on the current code; one rule says no class in `wardrobe.app..` other than `wardrobe.app.MatchConfig` calls `Combination.standard()`, `Suggest.standard()`, the constructor `Combination(List)` or the constructor `Suggest(CombinationRule)`; a second test method imports a small fixture class nested in the test (one method calling `Suggest.standard()`, one calling `Combination.standard()`) and shows the rule reports both, so it is not vacuous
- source: docs/backlog/proposals/2026-12-16-analyst.md#2
- added: 2026-12-16

Why: AUTO-20261203-6 (merged 2026-12-16, `app/src/main/java/wardrobe/app/MatchConfig.java:16-24`) replaced the `Suggest.standard()` fields of `SuggestionsController` and `TodayController` with a bean built from the one `CombinationRule` bean, so suggestions and `/outfits/check` judge a pair with the same rule. Its `verify` was a one-off `grep 'Suggest.standard();'`; `CombinationBeanWiringTest` checks only these two endpoints. Nothing keeps the next REST task from writing `Suggest.standard()` or `Combination.standard()` again — `domain/src/main/java/wardrobe/domain/suggest/Suggest.java:53` keeps the factory public, and it is the easy call (CLAUDE.md: what a test can check is checked there). Today `grep -rn "standard()" app/src/main/java` finds only `MatchConfig.java:18`.

Read `app/src/test/java/wardrobe/app/ClockRulesTest.java` first (its `ONLY_CLOCK_CONFIG_BUILDS_THE_SYSTEM_CLOCK` rule
with `doNotHaveFullyQualifiedName`, and how its `Fixture` is imported to show the rules are not vacuous) and copy
that style. Import only main classes for the real rule (`ImportOption.DoNotIncludeTests`), so test configurations
with their own `@Primary CombinationRule` (as in `CombinationBeanWiringTest`) are not caught. The domain is not
covered (`Explain` builds `Combination.standard()` by design; queued AUTO-20261203-9 pins the bean to that set with
a test). Do not edit `ClockRulesTest`, `ArchitectureTest`, `CombinationBeanWiringTest` or any main code.

### AUTO-20261216-7 — Read a card line with a numbered list marker (`1. type: skirt`)
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/card/CardParser.java`, `domain/src/test/java/wardrobe/domain/card/CardParserNumberedListTest.java`, `docs/cards.md`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.card.*'`
- expect: green; an answer whose seven lines are `1. type: bottom` … `7. name: Plaid skirt` (also `1) type: bottom`, leading spaces, a tab after the marker, two-digit `10.`) reads the same card and doubts as the clean answer; `1.type: bottom` (no space after the marker) and `2024. type: bottom` (more than three digits) stay skipped, so `type` is MISSING; `1. **Type:** bottom` reads `BOTTOM`; a prose line `1. Here is the card` is still skipped; the new test's numbered cases fail before the change; every existing card test unchanged and green; `docs/cards.md` names numbered lists next to the `-` list fixture
- source: docs/backlog/proposals/2026-12-16-analyst.md#3
- added: 2026-12-16

Why: AUTO-20261203-2 (merged 2026-12-16, `domain/src/main/java/wardrobe/domain/card/CardParser.java:41-42,116`) drops one leading bullet (`-`, `*`, `•`) because «a card answered as a Markdown list gave an empty card with seven MISSING doubts» (`DECISIONS.md`, AUTO-20261203-2). A chat model numbers such lists as often as it bullets them, and `1. type: skirt` still splits at the colon into the key `1. type`, which is not in `KEYS` (line 40): an empty card and seven MISSING doubts, which say the answer had no line for each key — untrue (`Doubt.java`). Nothing in the queue covers it (`grep -n -i numbered docs/backlog/QUEUE.md` finds only a fit-marker task).

Decision (without Aika): one leading ordered-list marker — 1 to 3 digits, then `.` or `)`, then at least one space or
tab — is dropped like a bullet; not taken: leaving it (empty cards for a common answer shape), any digits glued to
the key (`1.type`, as Markdown does not take it as a list either); undo: drop the digits branch of `LIST_MARKER`.
Add this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`, prefixed with this task's id.

Read `CardParser.java` (`LIST_MARKER`, `valuesByKey`) and `CardParserMarkdownTest.java` first. Widen `LIST_MARKER`
(or add a second pattern next to it) so it drops at most one marker; update its Javadoc and the `valuesByKey`
Javadoc. In `docs/cards.md`, section «What real answers look like around it», add one bullet: the card as a Markdown
list, bulleted (`- type: bottom`) or numbered (`1. type: bottom`), with keys in bold (`**Type:** bottom`). Do not
add a fixture file (the fixture tests read every file in `cards/`); build the answers in the new test as strings, in
the style of `CardParserMarkdownTest`. Do not change any existing test or fixture.

### AUTO-20261216-8 — Test that the garment words and fixture lists of `docs/cards.md` are what the parser reads
- status: todo
- size: S
- paths: `domain/src/test/java/wardrobe/domain/card/CardsDocTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.card.CardsDocTest'`
- expect: green on the current code; for every word in the «Garment words» table of `docs/cards.md` (both word columns, split on commas), `CardParser.read("type: " + word)` gives that row's `ItemType` with no `type` doubt; every word of the «Ambiguous words stay unknown» sentence gives an empty type with an UNREADABLE doubt; the fixture names in the two «fixtures» tables equal, as sets, the `.txt` files in `src/test/resources/cards/` and `src/test/resources/card-kinds/`; the test fails (names the word or file) when one word of the table is misspelled in a copy of the text passed to the same helper
- source: docs/backlog/proposals/2026-12-16-analyst.md#4
- added: 2026-12-16

Why: `docs/cards.md` is the card format a model will be asked for and the spec the parser follows (`CardParser.java` Javadoc: «the card format of `docs/cards.md`»; `RussianWords.java` Javadoc: «the garment words of `docs/cards.md`»), but nothing compares them: `CardParserKindsTest` reads ten fixtures, not the table, and the table holds about 90 words. Four parser tasks merged in the last day (AUTO-20261203-1/-2/-3, AUTO-20261215-9) and more are queued (Russian keys AUTO-20261206-10, «all seasons» AUTO-20261206-9); a word added to one side only — the drift CLAUDE.md's «one rule lives in one place» guards against — would go unseen. A test can check it, so it is checked there.

Read `docs/cards.md`, `domain/src/test/java/wardrobe/domain/NoFloatingPointTest.java` (how a domain test finds a
file from the module directory: `Path.of(...)`, with an `assertTrue(Files.isRegularFile(...))` that says where it
looked — here `Path.of("..", "docs", "cards.md")`) and `CardParserKindsTest.java` first. Parse the Markdown with
plain string code: the table rows between the «## Garment words» heading and the next blank line after the table, the
last cell being the `ItemType` in backticks; the ambiguous words are the comma list after the colon in the
«Ambiguous words stay unknown» paragraph, up to the full stop; fixture names are the backticked `NN-….txt` in the
first cell of the «The fixtures» and «Fixtures of garment words» tables. Keep the parsing in small package-private
helpers that take the text, so the non-vacuity case can feed a changed copy. If a word or file differs on merged
code, do not change the parser or the doc: write which in the PR and in a tech-debt note. No main code changes.

### AUTO-20261216-9 — A sized garment that fits says «по меркам замечаний нет», not «размер не указан»
- status: todo
- size: S
- paths: `client/src/avatar/outfit.ts`, `client/test/fit-rows-sized.test.mjs`, `DECISIONS.md`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/avatar.test.mjs test/try-on.test.mjs test/fit-notes.test.mjs test/fit-rows-sized.test.mjs && npx tsc --noEmit`
- expect: green; the new test: `sizedFitRows(fitRows([{itemId:'t1',type:'TOP',fit:[]}], items), ['t1'], {measurements: INVENTED_FIGURE, items:[{id:'t1', size:{chest:1000}}]})` gives text «по меркам замечаний нет», ok true; the same layer without a size still gives «размер не указан», ok false; an undrawn sized layer gives «по меркам замечаний нет; на кукле не нарисовано»; no row text contains «(размер не указан)» when a size was sent; the new test fails before the change; existing tests unchanged and green
- source: docs/backlog/proposals/2026-12-16-user.md#1
- added: 2026-12-16

Why: `client/src/avatar/outfit.ts` `fitRows` words every layer without notes as «замечаний нет (размер не указан)», and `sizedFitRows` (`tryOn.ts`) only replaces rows of *unsized* items. So a shirt sent with a size that fits reads on the screen «Белая рубашка: замечаний нет (размер не указан).» — I gave the size, and the doll tells me I did not. The unsized case is already worded by `sizedFitRows`, so the parenthesis in `fitRows` is never right

Decision (without Aika): «по меркам замечаний нет» for a layer with no fit notes; not taken: «сидит» (the server
checks only the parts it has measurements for, so it claims too much), keeping the text; undo: restore the old string
in `fitRows`. Add this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`.

In `fitRows` change only the `ok` text: `'замечаний нет (размер не указан)'` → `'по меркам замечаний нет'`. Leave
`sizedFitRows`, `noteText` and the undrawn suffix as they are (`; на кукле не нарисовано` is appended as today).
Check first that no existing test pins the old string: `grep -rn "замечаний нет" client/test client/src` (on
16 December only `outfit.ts` had it; `try-on.test.mjs` compares `sizedFitRows` output with `fitRows` output, which
still holds). If `client/src/screens/Sheet.tsx` shows the old string as an example, leave it — it is not in `paths`.
New test file only.

### AUTO-20261216-10 — A dress is not «в бёдрах свободно»: its hips are checked for too tight only
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/avatar/Fit.java`, `domain/src/test/java/wardrobe/domain/avatar/FitDressHipsTest.java`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.avatar.*'`
- expect: green; the new test: with `M = TestFigures.MEDIUM` (as `FitTest` uses), `Fit.check(M, DRESS, empty().withHips(M.hips() + Fit.MAX_EASE + 300))` is empty; `withHips(M.hips() + Fit.MIN_EASE_HIPS - 1)` on a DRESS is `[TOO_TIGHT HIPS]`; BOTTOM with hips `M.hips() + Fit.MAX_EASE + 1` is still `[TOO_LOOSE HIPS]`; OUTERWEAR with hips past `MAX_EASE + OUTERWEAR_LAYER_EASE` is still `[TOO_LOOSE HIPS]`; a DRESS chest past `MAX_EASE` is still `[TOO_LOOSE CHEST]`; the new test fails before the change; every existing test in `domain/src/test/java/wardrobe/domain/avatar/` unchanged and green
- source: docs/backlog/proposals/2026-12-16-user.md#2
- added: 2026-12-16

Why: `Fit.check` (`domain/.../avatar/Fit.java`, the `HIPS` girth call) passes `canBeLoose = true` for every type. My flared midi dress, measured flat at the hip line, is 1200 mm on my 960 mm hips: 240 mm over, past `MAX_EASE` 200, so the doll says «в бёдрах свободно» (`outfit.ts` `noteText`). A skirt part of a dress flares by its cut; that is not a dress that is too big. The same reasoning already keeps the waist of a top, a dress and outerwear from «too loose» (AUTO-20261202-9, `noUpperGarmentIsTooLooseAtTheWaist`)

Decision (without Aika): on a DRESS the hips are checked for TOO_TIGHT only; trousers and skirts (BOTTOM) and
outerwear keep both checks (outerwear's loose hips are pinned by `FitLayerTest`). Not taken: keeping the loose check
for dresses (flags every A-line dress); a cut for dresses (a contract change, ADR-0005 covers tops only). Undo: let
the hips' `canBeLoose` be true for DRESS again. Add this as one bullet to `DECISIONS.md` under
`## Backlog run (December 2026)`.

In `Fit.check`, compute a second flag beside `waistCanBeLoose`, e.g. `boolean hipsCanBeLoose = type != ItemType.DRESS;`,
and pass it to the `HIPS` `girth` call. Update the class Javadoc sentence about the waist to say the dress's hips too.
Keep the constants and their values (`startingValuesAsWrittenInDecisions` pins them). New test file only.

### AUTO-20261216-11 — A temperature chip keeps the «снег» toggle the person set, while it is at or below zero
- status: todo
- size: S
- paths: `client/src/weather.ts`, `client/src/screens/Home.tsx`, `client/src/screens/Builder.tsx`, `client/test/weather-preset.test.mjs`, `DECISIONS.md`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/weather-preset.test.mjs test/dates.test.mjs test/home.test.mjs test/builder.test.mjs && npx tsc --noEmit`
- expect: green; the new test: `withPreset({celsius: 8, rain: false, snow: true}, холодно)` is `{celsius: 0, rain: false, snow: true}`; `withPreset({celsius: 0, rain: true, snow: false}, мороз)` is `{celsius: -10, rain: true, snow: true}`; `withPreset({celsius: -10, rain: false, snow: true}, жарко)` is `{celsius: 28, rain: false, snow: false}`; `withPreset({celsius: 0, rain: false, snow: true}, прохладно)` has snow false; rain is always kept; `grep -n "snow: p.snow" src/screens` finds nothing; the new test fails before the change (no `withPreset`); existing tests unchanged and green
- source: docs/backlog/proposals/2026-12-16-user.md#3
- added: 2026-12-16

Why: on the home screen I tap the weather, turn on «снег», then tap «холодно» (0 °C): the snow chip switches itself off and the outfit is asked for dry weather. `client/src/screens/Home.tsx:110` sets `snow: p.snow` on every preset tap, and `client/src/screens/Builder.tsx:134` repeats the same line — a choice I made is silently thrown away, and the rule lives in two screens

Decision (without Aika): a preset sets the temperature, keeps rain, and keeps the person's snow while the preset is at
or below 0 °C; «мороз» (its `snow: true`) turns snow on; above 0 °C snow goes off. Not taken: always taking the
preset's snow (today's behaviour, loses the toggle); always keeping it (snow at +28 °C after «мороз»). Undo: make
`withPreset` return the preset's `snow`. Add this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`.

Add to `client/src/weather.ts`, beside `presetWeather` (keep that function and its tests as they are):
`export function withPreset(w: Weather, p: WeatherPreset): Weather` returning
`{ celsius: p.celsius, rain: w.rain, snow: p.snow || (w.snow && p.celsius <= 0) }`, with a one-line comment that this
is a display choice of the chips, not a wardrobe rule (what weather asks of clothes is the server's, WR-041). In
`Home.tsx` and `Builder.tsx` replace the inline object of the preset chip's `onPress` with `withPreset(...)`; touch
nothing else in the screens. Look is unchanged (same chips, same order), so no screenshot is needed. New test file
only.

### AUTO-20261216-12 — The item details say «не указаны» for an item with no seasons, not an empty value
- status: todo
- size: S
- paths: `client/src/details.ts`, `client/test/details-no-seasons.test.mjs`, `DECISIONS.md`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/details.test.mjs test/details-no-seasons.test.mjs && npx tsc --noEmit`
- expect: green; the new test: `describeItem` of an item with `seasons: []` has the row `{ label: 'Сезоны', value: 'не указаны' }`; `['SUMMER']` still gives «лето»; `['WINTER', 'MONSOON']` still gives «зима, MONSOON»; the new test fails before the change; `details.test.mjs` unchanged and green
- source: docs/backlog/proposals/2026-12-16-user.md#4
- added: 2026-12-16

Why: `client/src/details.ts` `seasonsValue` joins an empty list into `''`, so the details screen shows «Сезоны» with nothing after it — I could not tell whether the item has no season, the screen failed, or something is still loading. Every other unknown value has words: «цвет не указан», «узор не указан», «ткань не указана» (`labels.ts`), and the reasons say «сезон не известен» (`why.ts`)

Decision (without Aika): «не указаны» (plural, after the label «Сезоны»); not taken: hiding the row (every other row
is always shown), «сезон не известен» (repeats the label). Undo: return `''` for an empty list in `seasonsValue`. Add
this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`.

In `seasonsValue` return `'не указаны'` when the joined list is empty (no known and no unknown values). Do not change
the item card's chips (`itemCard.ts` leaves the season chip out when there is none; that is pinned and fine). New test
file only.

### AUTO-20261216-13 — Make the oversized form body test independent of when the server closes the socket
- status: todo
- size: S
- paths: `app/src/test/java/wardrobe/app/RejectedQueryApiTest.java`, `app/src/test/java/wardrobe/app/OversizedFormBodyApiTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.*FormBody*' --rerun-tasks`
- expect: the oversized-body check passes 20 runs in a row (e.g. with `@RepeatedTest(20)` in the new test); the 413 status and Error body are still asserted
- source: docs/backlog/tech-debt/2026-12-16-AUTO-20261203-11-1.md#1
- added: 2026-12-16

Why: `app/src/test/java/wardrobe/app/RejectedQueryApiTest.java:72` — `oversizedFormBodyKeepsTheContainersStatus` sends 3 MiB with `java.net.http.HttpClient`; Tomcat answers 413 and closes before the upload ends, so the client sometimes throws `java.io.IOException` (broken pipe, `SocketDispatcher`) instead of reading the response. CI on PR #371 (run 49879872104, a DECISIONS.md-only change) failed on it while `main` at the same base was green; found by AUTO-20261203-11, executor, 2026-12-16

Move the check to a new test file that sends the body with `Expect: 100-continue` (`HttpRequest.Builder.expectContinue(true)`)
so the server answers 413 before the body is sent, or with a raw socket that reads the response after a write error.
Keep asserting the 413 and the Error schema. Existing tests are protected: leave the old method and propose its removal.

### AUTO-20261217-1 — Record that app:test does not track the client fixture file and how to re-run it
- status: todo
- size: S
- paths: `DECISIONS.md`
- verify: `grep -q 'ClientFixtureStatusTest' DECISIONS.md && grep -q -- '--rerun-tasks' DECISIONS.md`
- expect: both greps succeed; `DECISIONS.md` has one new bullet under `## Backlog run (December 2026)` and nothing else changes
- source: docs/backlog/proposals/2026-12-16-summary.md#1
- added: 2026-12-17

Why: issue #367 (not taken by intake on 2026-12-16): `ClientFixtureStatusTest` (AUTO-20261203-7, PR #364) reads `../client/src/fixtures/items.ts`, which is not a declared input of `:app:test`, so a local `make test` can stay green after only that file changed; the fix lives in `app/build.gradle`, a protected build file

Decision (without Aika): leave `app/build.gradle` unchanged and record the gap; not taken: declaring the file as a test input in `app/build.gradle` (protected build configuration, Aika's after the trip), moving the check into the client tests (a second copy of the server's status table); undo: delete the bullet when `app/build.gradle` declares the input.

Add one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`, starting with the decision line above. Say in
plain words: `ClientFixtureStatusTest` reads `client/src/fixtures/items.ts`, which `:app:test` does not list as an
input; CI is not affected (fresh checkout, no build cache); locally, after changing only that file, run
`./gradlew :app:test --rerun-tasks` (or `--tests 'wardrobe.app.ClientFixtureStatusTest' --rerun-tasks`); the
one-line fix for Aika is `tasks.named('test') { inputs.file(rootProject.file('client/src/fixtures/items.ts')) }` in
`app/build.gradle`. Touch no other file.

### AUTO-20261217-2 — Blue denim is not an accent colour, as it is neutral for the pair rule
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/match/ColourRule.java`, `domain/src/main/java/wardrobe/domain/outfit/rule/AccentRule.java`, `domain/src/test/java/wardrobe/domain/outfit/rule/AccentRuleBlueDenimTest.java`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.outfit.*' --tests 'wardrobe.domain.match.*' --tests 'wardrobe.domain.suggest.*' && ./gradlew :app:test --tests 'wardrobe.app.SuggestionsApiTest' --tests 'wardrobe.app.TodayApiTest' --tests 'wardrobe.app.FitApiTest' --tests 'wardrobe.app.OutfitCheckApiTest'`
- expect: green; an outfit of a BLUE DENIM bottom, a RED top and a PINK scarf (every pair goes by `ColourRule`) gets the ACCENTS line `goes = true`, code `FEW_ACCENTS`, reason `2 accent colours: red, pink` (before the change: `TOO_MANY_ACCENTS`, three accents); a BLUE DENIM bottom with neutral items only gives `all colours are neutral`; a BLUE DENIM bottom with a BLUE COTTON top still counts `blue` once, named by the cotton top's id; `AccentRule.accents` (and so `Ranking`'s `AT_MOST_ONE_ACCENT`) leaves out blue denim items; an UNKNOWN colour still answers `UNKNOWN_COLOUR`; the test's first case fails before the change; `ColourRuleDenimTest`, `WholeRulesTest` and every other existing test unchanged and green
- source: docs/backlog/proposals/2026-12-17-analyst.md#1
- added: 2026-12-17

Why: AUTO-20261205-1 (merged 2026-12-17) made a BLUE DENIM item go with any known colour in `ColourRule` (`domain/src/main/java/wardrobe/domain/match/ColourRule.java:44-52`, code `NEUTRAL`), but `AccentRule.firstOfEachAccent` (`domain/src/main/java/wardrobe/domain/outfit/rule/AccentRule.java:55-64`) counts every non-neutral `Colour`, blue jeans included, and `Ranking.atMostOneAccent` (`domain/src/main/java/wardrobe/domain/suggest/Ranking.java:68-84`) uses the same `AccentRule.accents`. So jeans + red top + pink scarf passes every pair («blue denim goes with any colour») and is turned down by the whole-outfit check as three accents. The task's own `DECISIONS.md` bullet (AUTO-20261205-1, «Note: `AccentRule` still counts blue jeans as an accent, so the ranking's `AT_MOST_ONE_ACCENT` can disagree with the pair verdict») names the contradiction and leaves it open; nothing in `QUEUE.md` closes it (`grep -n AccentRule docs/backlog/QUEUE.md`).

Decision (without Aika): a BLUE DENIM item is not an accent in `AccentRule` (so not in the ranking either), and
«is this item blue denim» lives once, in a public static `ColourRule.goesWithAnyColour(Item)` that both classes call;
not taken: leaving the two rules apart (the outfit check refuses what the pair rule vouches for), making `Colour.BLUE`
neutral (would also pass a blue cotton shirt); undo: drop the `goesWithAnyColour` filter from `AccentRule`. Add this
as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`, prefixed with this task's id, and say it
closes the «Note» of the AUTO-20261205-1 bullet (do not edit that bullet).

Read `ColourRule.java`, `AccentRule.java`, `Ranking.java` (only to see that it calls `AccentRule.accents`),
`ColourRuleDenimTest.java` and `WholeRulesTest.java` / `WholeItems.java` first. In `ColourRule`, make the private
`blueDenim(Item)` a `public static boolean goesWithAnyColour(Item item)` with a Javadoc (BLUE colour and DENIM fabric;
DECISIONS.md AUTO-20261205-1) and use it in `judge` as now — its verdicts must not change. In
`AccentRule.firstOfEachAccent`, skip an item for which `ColourRule.goesWithAnyColour(item)` is true; update the class
Javadoc («an accent is a distinct non-neutral colour, not counting blue denim»). The UNKNOWN check stays first and
unchanged. Do not change `Ranking.java`. New test file only, with items built in the test (invented names, as
`ColourRuleDenimTest` does). Run `make test`; if an existing test (for instance a suggestion order in
`SuggestionsApiTest`, which has a `blue-jeans` item) changes its result, do not edit it — stop, describe it in the PR
and in a tech-debt note.

### AUTO-20261217-3 — The why line does not call blue jeans «нейтральный цвет»
- status: todo
- size: S
- paths: `client/src/why.ts`, `client/test/why-blue-denim.test.mjs`, `DECISIONS.md`
- verify: `cd client && node --test test/why-blue-denim.test.mjs test/why.test.mjs test/why-unknown-colour.test.mjs test/why-it-fits.test.mjs && npx tsc --noEmit`
- expect: green; a COLOUR line `goes: true`, code `NEUTRAL`, items `['jeans', 'top']` where the client holds `jeans` as colour `BLUE`, fabric `DENIM` named «Джинсы» and `top` as `RED` named «Футболка» reads `Джинсы и Футболка: синий деним подходит к любому цвету` (in either order of the items); a `NEUTRAL` line for a WHITE cotton top and a RED skirt still reads `… : нейтральный цвет подходит к любому`; a BLUE COTTON item does not get the denim wording; with more than two items the sentence still ends with `. Остальные пары тоже подходят` (`pairSentence`); the mark is still the line's `goes`; the new test's first case fails before the change; every existing client test unchanged and green
- source: docs/backlog/proposals/2026-12-17-analyst.md#2
- added: 2026-12-17

Why: since AUTO-20261205-1 (merged 2026-12-17) `ColourRule` answers code `NEUTRAL` for blue jeans with a red or green top (`domain/src/main/java/wardrobe/domain/match/ColourRule.java:44-46`, reason «blue denim goes with any colour»), and the contract has no other code for it (`api/openapi.yaml:1531`). The client words every `NEUTRAL` line as `нейтральный цвет подходит к любому` (`client/src/why.ts:85`), so «Джинсы и Футболка (красная)» is explained by a neutral colour neither item has — a why line that is not true, against the intent's promise that every pair says why it fits (`intent/01-wardrobe.md`, «What sets it apart»).

Decision (without Aika): the client picks the words «синий деним подходит к любому цвету» for a `NEUTRAL` line when
either of the line's first two items it holds is colour `BLUE` and fabric `DENIM`; not taken: a new `WhyLine` code
(a contract change in `api/openapi.yaml`, which intake does not take), keeping today's sentence (untrue for jeans
with a red top); undo: remove the branch from the `NEUTRAL` template. Add this as one bullet to `DECISIONS.md` under
`## Backlog run (December 2026)`, prefixed with this task's id.

Read `client/src/why.ts` (the `Ctx` type, `pairSentence`, `whoseColourIsUnknown` of AUTO-20261204-4, which picks
words from the items the client holds in the same way) and `client/test/why-unknown-colour.test.mjs` (copy its
`item`/`byId`/`line` helpers and style) first. Add a small helper next to `whoseColourIsUnknown` that says whether
`c.items[0]` or `c.items[1]` is `colour === 'BLUE' && fabric === 'DENIM'`, with a comment that only words are picked
here and the verdict is the server's (`ColourRule`, DECISIONS.md AUTO-20261205-1). Use it in the `NEUTRAL` template;
keep `pairSentence` around both sentences. No other template, no screen, no server change. New test file only.

### AUTO-20261217-4 — Read `navy blue` as the colour NAVY
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/card/CardParser.java`, `domain/src/test/java/wardrobe/domain/card/CardParserNavyBlueTest.java`, `docs/cards.md`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.card.*'`
- expect: green; `CardParser.read("colour: navy blue")`, `Navy Blue`, `navy-blue` and `color: navy blue` each give colour NAVY with no doubt for `colour`; `colour: dark blue`, `light navy`, `navy blue-ish`, `navy blue and white` stay UNKNOWN with one UNREADABLE doubt; `colour: navy` and `colour: navy blue` on two lines are CONFLICTING (`field` compares the values as written, as with `grey`/`gray`; pin it); every existing card test, including `CardParserLastWordScopeTest`, unchanged and green
- source: docs/backlog/proposals/2026-12-17-user.md#1
- added: 2026-12-17

Why: `POST /cards/parse` with `type: top / colour: navy blue / pattern: plain / fabric: cotton / seasons: spring, summer / formality: casual / name: Navy tee` answered `"colour": "UNKNOWN"` and the doubt `{"key":"colour","raw":"navy blue","why":"UNREADABLE"}`, while `colour: тёмно-синий` (`RussianWords.java:93`) gives NAVY — and «тёмно-синий» is the app's own label for NAVY (DECISIONS.md, line 250). "Navy blue" is the full English name of the palette colour NAVY, not a shade of BLUE, so reading it is not a guess

Decision (without Aika): `navy blue` (a space or a hyphen between the words, any case) is an English spelling of
NAVY, like `gray` of GREY; not taken: a last-word or first-word rule for colours (AUTO-20261204-6 keeps «dark blue»
unknown, and this does not touch it), leaving it unknown; undo: remove the alias entries. Add this as one bullet to
`DECISIONS.md` under `## Backlog run (December 2026)`.

Read `CardParser.java` first: `WORD_ALIASES` (around line 49) and `word(...)`. Add `"NAVY BLUE"` and `"NAVY-BLUE"` →
`Colour.NAVY` to `WORD_ALIASES` (the value is stripped and upper-cased before the lookup, inner spaces kept as written,
so `navy  blue` with two spaces stays unknown; pin that too). If the map grows past
`Map.of`'s pairs, use `Map.ofEntries`. Update the Javadoc above `KEY_ALIASES` to name the new spelling. In
`docs/cards.md`, in the paragraph on American spellings, add «`navy blue` is `NAVY`». New test file only; do not edit
existing tests. Run `make test`.

### AUTO-20261217-5 — Read a fabric value marked `100%` as that fabric
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/card/CardParser.java`, `domain/src/test/java/wardrobe/domain/card/CardParserWholeFabricTest.java`, `docs/cards.md`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.card.*'`
- expect: green; `fabric: 100% cotton`, `100 % cotton`, `cotton 100%`, `100% Wool`, «100% хлопок», «шерсть 100%», «100% шерсть» each give the fabric of the word (COTTON, WOOL) with no doubt for `fabric`; `fabric: 95% cotton, 5% elastane`, `50% wool`, `100% cotton blend`, `100%`, `100% unknown`, `100% stretch denim` stay UNKNOWN with one UNREADABLE doubt whose `raw` is the value as written; `fabric: cotton` and `fabric: 100% cotton` on two lines are CONFLICTING (the existing rule compares the values as written; pin it); every existing card test unchanged and green
- source: docs/backlog/proposals/2026-12-17-user.md#2
- added: 2026-12-17

Why: `POST /cards/parse` with `fabric: 100% cotton` answered `"fabric": "UNKNOWN"` and `{"key":"fabric","raw":"100% cotton","why":"UNREADABLE"}`; the same for `cotton 100%`, `100 % wool`, «100% хлопок», «шерсть 100%». A care label and a model write the fabric exactly this way; «100% cotton» names one fabric of the list and nothing else, so reading it is not a guess (intent 01, invariant 5), while any other percentage is a blend and stays unknown

Decision (without Aika): a fabric value that is one fabric word with `100%` (or `100 %`) before or after it reads as
that word; not taken: reading the biggest share of a blend (a guess), a general «strip numbers» rule, leaving it
unknown; undo: remove the branch and its test. Add this as one bullet to `DECISIONS.md` under
`## Backlog run (December 2026)`.

Read `CardParser.java` first (`read`, `field`, `word`). Change only the fabric reader in `read`: instead of
`word -> word(Fabric.class, word)`, a small private `fabric(String value)` that, when the stripped value matches
`^100\s*%\s+(\S+)$` or `^(\S+)\s+100\s*%$`, reads group 1 with `word(Fabric.class, …)`; otherwise reads the whole
value as today. The doubt's `raw` stays the value as written (`field` already does that). No other key changes. One
sentence in `docs/cards.md` under «What real answers look like around it». New test file only; run `make test`.

### AUTO-20261217-6 — Read the key `material` as `fabric`
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/card/CardParser.java`, `domain/src/test/java/wardrobe/domain/card/CardParserMaterialKeyTest.java`, `docs/cards.md`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.card.*'`
- expect: green; `material: cotton`, `Material: Cotton`, `MATERIAL: wool` give fabric COTTON / WOOL with no `fabric` doubt; `fabric: cotton` with `material: cotton` gives COTTON; `fabric: cotton` with `material: polyester` gives fabric UNKNOWN with one CONFLICTING doubt whose `raw` holds both values; `material: blueish ?` gives UNKNOWN with an UNREADABLE doubt under the key `fabric`; an answer without either key still gives a MISSING doubt for `fabric`; every existing card test, including `CardParserTolerantTest` and the fixture tests, unchanged and green
- source: docs/backlog/proposals/2026-12-17-user.md#3
- added: 2026-12-17

Why: `POST /cards/parse` with `type: top / color: navy / pattern: plain / material: cotton / seasons: spring, summer / formality: casual / name: Navy tee` answered `"fabric": "UNKNOWN"` and `{"key":"fabric","raw":"","why":"MISSING"}` — the fabric was right there, under «material», the word a model (and a care label) uses for it most. And when an answer has both `fabric: cotton` and `material: polyester`, today the second line is silently dropped as an unasked key, so a contradiction is hidden instead of becoming a doubt. AUTO-20261215-12 left `material` out only because nobody had met it yet

Decision (without Aika): `material` is an alias of the key `fabric`, beside `color` → `colour`; not taken: `category`
→ `type` and `style` → `formality` (each can mean something else in an answer: a shop category, a look), leaving the
line unread; undo: remove the alias entry. Add this as one bullet to `DECISIONS.md` under
`## Backlog run (December 2026)`.

Read `CardParser.java` first: `KEY_ALIASES` (around line 48) and `valuesByKey`. Add `"material"` → `FABRIC` to
`KEY_ALIASES` (if a queued task has already added `season` → `seasons` or Russian keys, add the entry to the same
map). Values under the alias are collected under `fabric`, so the existing CONFLICTING rule applies. Check first that
no existing fixture under `domain/src/test/resources/cards/` has a `material:` line beside a `fabric:` line that would
now conflict (`grep -ril '^material' domain/src/test/resources/cards/` — empty on 17 December); if one does, do not
make the change and say so in the PR. Update the Javadoc above `KEY_ALIASES` and `valuesByKey`; one bullet in
`docs/cards.md` under «What real answers look like around it»: «the key `material` — read as `fabric`». New test file
only; run `make test`.

### AUTO-20261218-1 — No tracked png in the client outside `client/assets/`, and no raw camera, AVIF or video file anywhere
- status: todo
- size: S
- paths: `client/test/repo-no-photos-client.test.mjs`, `DECISIONS.md`
- verify: `cd client && node --test test/repo-no-photos-client.test.mjs test/repo-no-photos.test.mjs`
- expect: green on the current tree; the new test lists the tracked files (`git ls-files -z` from the repository root, as `repo-no-photos.test.mjs` does) and fails, naming the path, on a `.png` under `client/` that is not under `client/assets/`, and on any tracked file ending (any letter case) in `.avif`, `.jxl`, `.raw`, `.cr2`, `.cr3`, `.nef`, `.arw`, `.orf`, `.rw2`, `.mov`, `.mp4`, `.m4v`, `.3gp`; its helper cases show `client/src/me.png` and `client/test/fixtures/item.PNG` reported, `client/assets/icon.png` and `docs/backlog/reports/screens/x.png` not reported, `x/IMG_1.CR2`, `a.avif`, `client/b.MOV` reported; `repo-no-photos.test.mjs` unchanged and green
- source: docs/backlog/proposals/2026-12-18-analyst.md#1
- added: 2026-12-18

Why: CLAUDE.md:40 says photos of Aika and of her items are never committed, and AUTO-20261204-8 (merged 2026-12-18) checks it in `client/test/repo-no-photos.test.mjs`, but its `PNG_ALLOWED` (`client/test/repo-no-photos.test.mjs:22`) lets a `.png` anywhere under `client/` pass — a photo of an item saved as `client/src/item.png` or a test fixture would be green — although `git ls-files | grep -i '\.png$'` shows no png under `client/` at all today (the 62 tracked pngs are under `docs/backlog/reports/screens/` and `docs/design/proposals/`). Its `PHOTO_EXT` (line 21) also misses what a phone or camera writes besides JPEG/HEIC: raw files, AVIF/JPEG XL and video (a short clip of Aika in an outfit is the same personal data). The existing test may not be edited (append-only), so a new file closes the gap.

Decision (without Aika): inside `client/` a png is allowed only under `client/assets/` (where an Expo app keeps its
icon and splash); raw camera, AVIF, JPEG XL and video extensions are refused anywhere; not taken: keeping all of
`client/` open (nothing there needs it), refusing every png in `client/` (an app icon will come); undo: delete the new
test file. Add this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`, prefixed with this task's
id, and say it narrows `PNG_ALLOWED` of AUTO-20261204-8 without editing that test.

Read `client/test/repo-no-photos.test.mjs` first and copy its style: `ROOT`, `trackedFiles()`, a pure
`problems(path)` helper over the repository-relative path, one test over the real listing and small tests feeding the
helper invented paths. Paths only — no file contents are read. No other file changes; do not edit
`repo-no-photos.test.mjs` or `no-secrets.test.mjs`. Run `make test`.

### AUTO-20261218-2 — Read a season phrase written with a space or a hyphen alike, and «круглый год»'s near phrases
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/card/CardParser.java`, `domain/src/main/java/wardrobe/domain/card/RussianWords.java`, `domain/src/test/java/wardrobe/domain/card/CardParserSeasonPhraseGapTest.java`, `docs/cards.md`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.card.*'`
- expect: green; `seasons:` `all season`, `all-seasons`, `All  Seasons` (two spaces), `year round`, `Year-Round`, `all year`, `all year round`, `all-year-round` each give WINTER, SPRING, SUMMER, AUTUMN with no `seasons` doubt; «весь год», «круглый  год» (two spaces) and «круглый-год» give all four; «демисезон» gives SPRING, AUTUMN; `all, winter`, `year`, `round`, `all summer`, `зима, демисезон` stay unknown with one UNREADABLE doubt whose `raw` is the value as written; the new test's first case fails before the change; `CardParserSeasonPhrasesTest` and every other existing test unchanged and green
- source: docs/backlog/proposals/2026-12-18-analyst.md#2
- added: 2026-12-18

Why: AUTO-20261206-9 (merged 2026-12-17) reads season phrases by an exact lower-cased lookup (`CardParser.java:58-62`, `:313`; `RussianWords.java:180`, `:216`), so `all-season` and `all seasons` are all four seasons but `all season`, `all-seasons` and `year round` are UNREADABLE — while the same parser reads spaces and hyphens alike in a formality (`WORD_GAP`, `CardParser.java:64`, `:255`; `docs/cards.md`: «a formality may use a space or a hyphen for `_`»). «Демисезон», the noun on most Russian spring-and-autumn labels, is missing although every adjective form of «демисезонный» is read.

Decision (without Aika): before the phrase lookup (English and Russian alike) the value is lower-cased and every run
of spaces and hyphens becomes one space; the tables hold the spaced form (`all`, `all season`, `all seasons`,
`year round`, `all year`, `all year round`; `круглый год`, `все сезоны`, `весь год`, the «всесезонный» and
«демисезонный» forms, and `демисезон`); not taken: a closest-word match (a guess, intent 01 invariant 5), leaving the
variants unknown; undo: drop the gap normalising and the three added phrases. Add this as one bullet to
`DECISIONS.md` under `## Backlog run (December 2026)`, prefixed with this task's id.

Read `CardParser.seasons`, `RussianWords.seasonPhrase`, `CardParserSeasonPhrasesTest.java` and the AUTO-20261206-9
bullet of `DECISIONS.md` first. Put the gap rule in one small private helper in `CardParser` that both lookups use
(pass the normalised value to `RussianWords.seasonPhrase`, which keeps its own «ё» → «е»). The comma split for
ordinary season lists stays as it is. In `docs/cards.md`, in the season phrase sentence, list the new phrases and add
«spaces and hyphens between the words of a phrase are alike». New test file only.

### AUTO-20261218-3 — Test that the Russian keys, season phrases and fibres listed in `docs/cards.md` are what the parser reads
- status: todo
- size: S
- paths: `domain/src/test/java/wardrobe/domain/card/CardsDocWordsTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.card.CardsDocWordsTest'`
- expect: green on the current code; every backticked key of the «keys in Russian» bullet of `docs/cards.md` (split also on `/`) is recognised — `CardParser.read(key + ": zzz")` gives fewer than seven MISSING doubts — and `стиль`, `имя` give seven MISSING doubts; every backticked phrase of the season-phrase sentence after «(AUTO-20261206-9):» and before «are all four» gives all four seasons, `демисезонный` gives SPRING, AUTUMN, and `winter, all` stays unknown; every backticked fibre before «read as fabric `synthetic`» gives SYNTHETIC and every backticked value after «viscose and blends» stays UNKNOWN; each helper fails, naming the word, when fed a copy of the text with one word misspelled (non-vacuity)
- source: docs/backlog/proposals/2026-12-18-analyst.md#3
- added: 2026-12-18

Why: three parser tasks merged in the last day each added a list to `docs/cards.md` and a table in code — Russian keys (`docs/cards.md:36`, `RussianWords.java:167`), season phrases (`docs/cards.md:22-24`, `CardParser.java:58`, `RussianWords.java:180`), synthetic fibres (`docs/cards.md:26-27`, `CardParser.java:51-53`) — and nothing compares them; the queued AUTO-20261216-8 (`CardsDocTest`) covers only the garment-word table and fixture lists. A word added to one side only would go unseen, and the doc is the spec a model will be asked to follow.

Read `docs/cards.md`, the queued task AUTO-20261216-8 in `docs/backlog/QUEUE.md` (same approach: find the file with
`Path.of("..", "docs", "cards.md")` and an `assertTrue(Files.isRegularFile(...))` saying where it looked, as
`domain/src/test/java/wardrobe/domain/NoFloatingPointTest.java` does) and `CardParserRussianKeysTest.java` first.
Find each sentence by a fixed anchor («keys in Russian», «reads as the seasons it names», «read as fabric
`synthetic`») and take the backticked words with plain string code in small package-private helpers that take the
text. «(every form)» is not expanded: the forms are tested elsewhere. If a word differs on merged code (for example
the season-phrase task of this file landed first and the sentence changed), follow the doc as it is on `main`; if
doc and code disagree, do not change either: write which in the PR and in a tech-debt note. No main code changes.

### AUTO-20261218-4 — Read the Russian keys `сезонность` as `seasons` and `состав` as `fabric`
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/card/RussianWords.java`, `domain/src/test/java/wardrobe/domain/card/CardParserRussianLabelKeysTest.java`, `docs/cards.md`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.card.*'`
- expect: green; `Сезонность: зима, осень` gives WINTER, AUTUMN with no `seasons` doubt; `состав: хлопок` gives COTTON with no `fabric` doubt; `**Состав:** шерсть` gives WOOL; `состав: хлопок` with `ткань: шерсть` is one CONFLICTING `fabric` doubt; `состав: хлопок 95%, эластан 5%` stays UNKNOWN with one UNREADABLE `fabric` doubt whose `raw` is the value as written; `сезонный: зима` and `составы: хлопок` are not keys (seven MISSING doubts for a card of that line alone); the new test's first case fails before the change; every existing test unchanged and green
- source: docs/backlog/proposals/2026-12-18-analyst.md#4
- added: 2026-12-18

Why: AUTO-20261206-10 (merged 2026-12-17) reads Russian keys from a table (`RussianWords.java:167-175`) with `сезон`/`сезоны` and `ткань`/`материал`, but a Russian clothing label or a model answering in the shape of one says «Сезонность:» and «Состав:» — both are skipped as prose today, so the whole line is lost and the person fills seasons and fabric by hand. The decision left out only `стиль` and `имя` as ambiguous (`DECISIONS.md`, AUTO-20261206-10); these two name one key each.

Decision (without Aika): `сезонность` → `seasons`, `состав` → `fabric`, exact words in `RussianWords.KEYS`; a blend
under `состав` stays unknown as any blend does (AUTO-20261206-11); not taken: `уход`, `страна` and other label keys
(not card fields, ignored as now), a fuzzy key match; undo: remove the two entries. Add this as one bullet to
`DECISIONS.md` under `## Backlog run (December 2026)`, prefixed with this task's id.

Read `RussianWords.java` (`KEYS`, `key`), `CardParser.valuesByKey` and `CardParserRussianKeysTest.java` first; copy
the test's style. Two map entries and their comment only — no change to `CardParser`. In `docs/cards.md`, add
`сезонность` and `состав` to the «keys in Russian» bullet (`сезон`/`сезоны`/`сезонность`, `ткань`/`материал`/`состав`).
New test file only.

### AUTO-20261218-5 — Drop curly single quotes around a card value, and emphasis inside the quotes
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/card/CardParser.java`, `domain/src/test/java/wardrobe/domain/card/CardParserQuoteKindsTest.java`, `docs/cards.md`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.card.*'`
- expect: green; `name: ‘White tee’` (U+2018 … U+2019) is `White tee`; `colour: ‘white’` is WHITE with no doubt; `name: ‚Mantel‘` (U+201A … U+2018) is `Mantel`; `name: "**White tee**"` and `name: «*Пальто*»` are `White tee` and `Пальто`; `name: ‘Bob’s coat’` (a mark of the pair inside) and `name: ’x‘` (wrong order) stay as written; every case of `CardParserQuotesTest` and every other existing test unchanged and green; the new test's first case fails before the change
- source: docs/backlog/proposals/2026-12-18-analyst.md#5
- added: 2026-12-18

Why: AUTO-20261206-8 (merged 2026-12-17) drops one pair of quotes around a value, but its pairs (`CardParser.java:79-80`) have the straight `'` and not the typographic single quotes `‘…’` that a chat model or a phone keyboard's smart punctuation writes, so `colour: ‘white’` is UNREADABLE and `name: ‘White tee’` keeps its marks. And `unquote(unemphasised(value))` (`CardParser.java:157`) strips emphasis only outside the quotes: `name: "**White tee**"` becomes the name `**White tee**`, asterisks included, though `name: **"White tee"**` is read as `White tee` — the same value written two ways gives two names.

Decision (without Aika): add the pairs `‘…’` and `‚…‘` to the quote tables, and after one pair of quotes is dropped
drop emphasis that wraps the rest once more (`unemphasised(unquote(unemphasised(value)))`, at most one layer each);
not taken: removing quotes or emphasis inside a value, repeating until nothing changes; undo: remove the two pairs
and the outer `unemphasised` call. Add this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`,
prefixed with this task's id.

Read `CardParser.valuesByKey`, `unemphasised`, `unquote`, `CardParserQuotesTest.java` and
`CardParserEmphasisPairTest.java` first. Keep `QUOTE_OPENINGS`/`QUOTE_CLOSINGS` as aligned strings (watch that `‘`
is an opening of one pair and the closing of `‚…‘`, as `“` already is for `„…“`: `indexOf` finds the first opening,
so check both pairs in the test). Update the Javadoc of `unquote` and, in `docs/cards.md`, the
bullet «a value in quotes» (straight, curly or guillemets; emphasis inside the quotes is dropped too). New test file
only.

### AUTO-20261218-6 — Let ItemNotClean and OutfitProblem.NotClean share one table of where an item is
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/ItemStatus.java`, `domain/src/main/java/wardrobe/domain/outfit/OutfitProblem.java`, `domain/src/main/java/wardrobe/domain/suggest/ItemNotClean.java`, `domain/src/test/java/wardrobe/domain/ItemStatusWhereTest.java`
- verify: `./gradlew :domain:test`
- expect: green; «in the wash», «in repair», «away on a trip» appear in exactly one main source file of `domain/`
- source: docs/backlog/tech-debt/2026-12-18-AUTO-20261207-3-1.md#1
- added: 2026-12-18

Why: `domain/src/main/java/wardrobe/domain/suggest/ItemNotClean.java` (`where`) repeats the words of `domain/src/main/java/wardrobe/domain/outfit/OutfitProblem.java:22-24`, because `OutfitProblem.NotClean` builds whole sentences from an `Item` and exposes no per-status words; one wording lives in two places; found by AUTO-20261207-3, executor, 2026-12-18

Add one place that turns a not-clean `ItemStatus` into words (for example a method `where()` on `ItemStatus`, or a
small public helper in `domain/`), and make both `OutfitProblem.NotClean#message()` and `ItemNotClean`'s
three-argument constructor use it. The messages must not change by a single character. A new test file checks the
three words.

### AUTO-20261218-7 — The empty outfit of the day says «для повода», not «нет чистой обуви» when the shoes are clean
- status: todo
- size: S
- paths: `client/src/checks.ts`, `client/src/screens/Home.tsx`, `client/test/empty-text-occasion.test.mjs`
- verify: `cd client && node --test test/empty-text-occasion.test.mjs test/outfits-client.test.mjs && npx tsc --noEmit`
- expect: green; `emptyText({candidatesTried: 0, missing: ['SHOES'], rejections: []}, 'OFFICE')` is `['нет обуви для повода «офис» среди чистых вещей']` (or an equally plain line that names the occasion); without the second argument every line is exactly as before (`outfits-client.test.mjs:193-203` unchanged and green); Home passes its selected occasion
- source: docs/backlog/proposals/2026-12-18-user.md#2
- added: 2026-12-18

Why: with the default seven items `GET /outfits/today?occasion=OFFICE&celsius=5` answers `"missing":["TOP","DRESS","SHOES"]` and Home shows «нет чистой обуви» (`client/src/checks.ts:103-109`, used at `:148`) although the white sneakers are clean — `missing` is counted after the occasion and weather filters (`api/openapi.yaml:1684`). A person checks the shoe rack and stops trusting the screen.

Read `client/src/checks.ts` (`MISSING_TEXT`, `emptyText`, `OCCASION_LABEL`) and `client/src/screens/Home.tsx:141`
first. Add an optional second parameter `occasion?: Occasion` to `emptyText`. When it is given, each missing line
names the type and the occasion instead of «чистой»: e.g. `нет обуви для повода «офис» среди чистых вещей`, `нет
верха для повода «офис» среди чистых вещей` (build it from one small table of type words; do not change
`MISSING_TEXT`, which the old test pins). Without the parameter nothing changes. Pass `occasion` from Home (it always
has one). The rejection lines stay. The text changes on the home screen: «вид проверяет Aika» in the PR; logic only is
tested. New test file only.

### AUTO-20261218-8 — A status body with an unknown key names that key
- status: todo
- size: S
- paths: `app/src/main/java/wardrobe/app/web/StatusController.java`, `app/src/test/java/wardrobe/app/StatusUnknownKeyApiTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.StatusUnknownKeyApiTest' --tests 'wardrobe.app.UnreadableBodyMessageTest' --tests 'wardrobe.app.StatusApiTest'`
- expect: green; `PUT /items/white-shirt/status {"status":"CLEAN","note":"x"}` is 400 `BAD_REQUEST` with message `note: not a field of this request; the only field is status` and `fields: ["note"]` (or without `fields` if the error view used there has none), and the item's status is unchanged; `[]`, `null` and `{"status":"DIRTY"}` keep the message `UnreadableBodyMessageTest` pins
- source: docs/backlog/proposals/2026-12-18-user.md#3
- added: 2026-12-18

Why: today that body answers «the body must be JSON like {"status": "IN_WASH"} with one of CLEAN, IN_WASH, IN_REPAIR, ON_TRIP» (`ApiErrors.java:133-134`), though CLEAN is one of them — the message points at the wrong thing. `PriceController.java:78-83` already words the same case as `<key>: not a field of this request; the only field is tenge`.

Read `StatusController.java`, `ApiErrors.java:118-135`, `PriceController.java:75-95` and
`UnreadableBodyMessageTest.java` first. Find how the status body is read (it fails on the unknown key today); make the
unknown key reach a `StatusController.BadRequest` with the message above, the first unknown key in body order. Do not
change `ApiErrors.unreadable` or the pinned message. New test file only.

### AUTO-20261218-9 — A missing parameter of today's outfit says what to send
- status: todo
- size: S
- paths: `app/src/main/java/wardrobe/app/web/TodayErrors.java`, `app/src/test/java/wardrobe/app/TodayMissingParameterTest.java`
- verify: `./gradlew :app:test --tests 'wardrobe.app.TodayMissingParameterTest' --tests 'wardrobe.app.TodayApiTest' --tests 'wardrobe.app.StrictQueryApiTest'`
- expect: green; `GET /outfits/today` → 400 `the parameter occasion is required: one of OFFICE, WEEKEND, EVENING, SPORT`; `GET /outfits/today?occasion=OFFICE` → 400 `the parameter celsius is required: a whole number of degrees from -60 to 60`; the occasion list is read from `Occasion.values()` and the range from `Weather.MIN_CELSIUS`/`MAX_CELSIUS`, not typed
- source: docs/backlog/proposals/2026-12-18-user.md#4
- added: 2026-12-18

Why: today both answer only «the parameter occasion is required» / «the parameter celsius is required» (`TodayErrors.java:24-28`), while a wrong value of the same parameter lists the choices (`TodayErrors.java:30-44`) and `GET /weather/needs` without celsius says «a whole number of degrees from -60 to 60». A person must guess.

Read `TodayErrors.java` and `TodayApiTest.java:150-158` (it checks only that the message contains `occasion`) first.
In `missing`, append `: ` and the same words the type-mismatch branch uses for that parameter (one private helper
shared by both handlers, so the words live once). Any other missing parameter keeps the plain message. New test file
only.

### AUTO-20261218-10 — A trip return refused for its status names the item and the statuses as words
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/trip/TripMoves.java`, `domain/src/test/java/wardrobe/domain/trip/TripReturnStatusMessageTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.trip.*' && ./gradlew :app:test --tests '*Trip*'`
- expect: green; bringing back the sample's `weekend-white-linen-dress` as IN_REPAIR throws with message `item weekend-white-linen-dress cannot come back from a trip as IN_REPAIR: only CLEAN or IN_WASH` (statuses joined as «A or B», «A, B or C», from `ItemStatus.ON_TRIP.next()` in enum order), with no `[` or `]`; nothing moves; existing trip tests unchanged and green
- source: docs/backlog/proposals/2026-12-18-user.md#5
- added: 2026-12-18

Why: `POST /trips/returns {"items":[{"id":"weekend-white-linen-dress","status":"IN_REPAIR"}]}` answers «… as IN_REPAIR: only [CLEAN, IN_WASH]» (`TripMoves.java:80-81` prints a Java `Set`), while `IllegalStatusChange` words the same table as «it can go to CLEAN or IN_REPAIR».

Read `TripMoves.java:70-95` and `IllegalStatusChange.java` (its private `names`) first. Word the list as
`IllegalStatusChange` does; if you make that helper reachable instead of copying it, keep `IllegalStatusChange`'s
messages exactly as they are (`IllegalStatusChangeMessageTest`). The check runs before the items are looked up, so it
has only the id; keep the id (a name lookup there would change the order of checks). New test file only.

### AUTO-20261218-11 — A score line names a patterned item by name, not by its slug
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/suggest/Ranking.java`, `domain/src/test/java/wardrobe/domain/suggest/RankingNamesTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.suggest.*' && ./gradlew :app:test --tests 'wardrobe.app.SuggestionsApiTest' --tests 'wardrobe.app.TodayApiTest'`
- expect: green; one patterned item `t` named `Test striped top` gives `one patterned item: Test striped top (t) (striped)`; two give `2 patterned items: <name> (<id>), <name> (<id>)`; the unknown-pattern and unknown-colour reasons stay word for word (`RankingTest.java:158` unchanged and green); points and `earned` unchanged
- source: docs/backlog/proposals/2026-12-18-user.md#6
- added: 2026-12-18

Why: `GET /outfits/today?occasion=SPORT&celsius=25` gives the score line «one patterned item: weekend-orange-tote (printed)» (`Ranking.java:111`) next to check lines that say «Orange printed cotton tote». AUTO-20261203-4 decided a reason names an item as `<name> (<id>)`.

Read `Ranking.java:100-120` and, if it exists by then, `Item.label()` (AUTO-20261216-5); use it, else write
`item.name() + " (" + item.id().value() + ")"` inline. Change only the two patterned-item branches. New test file only.

### AUTO-20261219-1 — Search and collection names compose decomposed «й» and «ё» through one domain helper
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/CyrillicText.java`, `domain/src/main/java/wardrobe/domain/ItemQuery.java`, `domain/src/main/java/wardrobe/domain/collection/ItemCollection.java`, `domain/src/test/java/wardrobe/domain/ItemQueryUnicodeTest.java`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.ItemQuery*' --tests 'wardrobe.domain.collection.*' && ./gradlew :app:test --tests 'wardrobe.app.ArchitectureTest'`
- expect: green; a name «Тёмно-синие брюки» written with «е» + U+0308 is found by `темно` and by `тёмно` (composed); a name «Мой серый свитер» with a composed «й» is found by the text `мой` written «и» + U+0306, and the reverse; `тмно` still finds nothing; every existing `ItemQueryTest` and collection test passes untouched; no `java.text` import in `domain/`
- source: docs/backlog/proposals/2026-12-18-summary.md#1
- added: 2026-12-19

Why: issue #412 — `ItemQuery.java:66-67` lower-cases and reads the composed «ё» only, so a decomposed name (iOS paste, model answer) is missed by `GET /items?q=`; `ItemCollection.composeCyrillic` (private, `ItemCollection.java:72`) already composes the four letters, and `java.text.Normalizer` is forbidden in `domain/` by `ArchitectureTest.domainIsPlainJava`

Decision (without Aika): move `ItemCollection.composeCyrillic` into a new public final class
`wardrobe.domain.CyrillicText` with `public static String compose(String)` (same behaviour: «и/И» + U+0306 → «й/Й»,
«е/Е» + U+0308 → «ё/Ё», nothing else), call it from `ItemCollection.checkedName` and first thing in
`ItemQuery.normalise` on both the text and the name, before lower-casing and reading «ё» as «е»; not taken: allowing
`java.text.Normalizer` in `ArchitectureTest` (Aika's protected test), dropping the fix; undo: inline the helper
back into `ItemCollection` and revert `ItemQuery.normalise`. Add this as one bullet to `DECISIONS.md` under
`## Backlog run (December 2026)`, prefixed with this task's id, and say it supersedes AUTO-20261207-5 (issue #412).

Read `ItemQuery.java`, `ItemCollection.java` (`checkedName`, `composeCyrillic`) and `ArchitectureTest.java` first.
The new class starts with a Javadoc saying it is the one place that composes these letters. Use only `java.lang`
and `java.util`. Build the decomposed strings with explicit `\u0306` / `\u0308` escapes in the new test so they
survive editors. New test file only: do not edit `ItemQueryTest`, any collection test or `QueryItems`.

### AUTO-20261219-2 — SPORT asks for one sports item and EVENING for one formal item, with the existing codes
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/occasion/Occasion.java`, `domain/src/main/java/wardrobe/domain/occasion/OccasionCheck.java`, `domain/src/test/java/wardrobe/domain/occasion/OccasionCoreTest.java`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.occasion.*' --tests 'wardrobe.domain.suggest.*' && ./gradlew :app:test --tests 'wardrobe.app.ContractEnumCopiesTest' --tests 'wardrobe.app.TodayApiTest' --tests 'wardrobe.app.SuggestionsApiTest'`
- expect: green; for SPORT, white cotton tee + black jeans + canvas sneakers (all CASUAL) is `goes=false`, code `TOO_FORMAL`, `items` = those three ids, reason names SPORT and says no item is SPORT; training tee (SPORT) + jeans + sneakers goes; for EVENING, BUSINESS shirt + trousers + boots is `TOO_CASUAL` with those three ids, the same with FORMAL heels goes; OFFICE and WEEKEND results unchanged; an accessory alone does not count as the core item; `OccasionVerdict.Code` keeps its three names; existing tests unchanged and green
- source: docs/backlog/proposals/2026-12-18-summary.md#2
- added: 2026-12-19

Why: `2026-12-18-user.md#1` (not taken by intake: it changed `api/openapi.yaml`) — `GET /outfits/today?occasion=SPORT&celsius=25` answers the same jeans, canvas sneakers and tote as WEEKEND, and EVENING answers the office shirt, trousers and boots; `Occasion.java:12-13` ranges SPORT..CASUAL and SMART_CASUAL..FORMAL admit an all-CASUAL or all-BUSINESS outfit

Decision (without Aika): an outfit for SPORT needs at least one non-accessory item of formality SPORT, for EVENING
at least one non-accessory item of formality FORMAL; when every item is in range but no non-accessory item has the
core formality, the answer is `TOO_FORMAL` (SPORT) or `TOO_CASUAL` (EVENING) with the non-accessory items listed; OFFICE
and WEEKEND ask for nothing more; not taken: a new code `NO_OCCASION_ITEM` (needs the protected contract — Aika's,
after the holiday), narrowing SPORT to SPORT..SPORT (breaks `OccasionTest.java:46`), a new rank criterion (score
must not depend on the occasion, `SuggestPropertiesTest.java:113`), leaving it; undo: give both occasions no core in
`Occasion.java`. Add this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`, prefixed with this
task's id.

Read `Occasion.java`, `OccasionCheck.java`, `OccasionVerdict.java` and `OccasionTest.java` first. Give each
`Occasion` an optional core formality (`Optional<Formality> core()`: SPORT → SPORT, EVENING → FORMAL, others empty).
In `OccasionCheck.judge` keep the out-of-range branch first and unchanged; only when nothing is outside the range,
the occasion has a core and no non-accessory item has it, return `goes=false` with the code above, the non-accessory
item ids in input order, and a reason like `nothing for SPORT: no item but accessories is SPORT`. Update the class
Javadoc. Do not touch `OccasionVerdict`, `api/openapi.yaml` or `client/`. New test file only. If an existing test
fails (for example one that asks SPORT or EVENING of the sample items), do not change it: stop and park the PR with
the failing test named.

### AUTO-20261219-3 — Make the oversized-form-body test robust to the server closing the connection early
- status: todo
- size: S
- paths: `app/src/test/java/wardrobe/app/OversizedFormBodyApiTest.java`
- verify: `./gradlew :app:test --tests '*OversizedFormBody*' --rerun-tasks` (run it 10 times)
- expect: green every time; the 413 body is still checked against the error schema
- source: docs/backlog/tech-debt/2026-12-19-AUTO-20261209-7-1.md#1
- added: 2026-12-19

Why: `app/src/test/java/wardrobe/app/RejectedQueryApiTest.java:72` — `oversizedFormBodyKeepsTheContainersStatus` streams 3 MB to `/wear`; the server answers 413 and may close the socket before the client has finished sending, so `HttpClient.send` sometimes throws `java.io.IOException` (SocketDispatcher) instead of returning the 413. CI on PR #429 (a client-only change) failed this way on 2026-12-19 while `main` was green on the same base. Found by AUTO-20261209-7, executor, 2026-12-19

Do not edit the existing test file (the gate refuses it): add a new test that sends the oversized body in a way that
still reads the 413 when the server stops reading early (e.g. send with `Expect: 100-continue` so the server
refuses before the body is sent, or a raw socket that writes the body in chunks and reads the response on the first
write error), then propose removing the flaky case from `RejectedQueryApiTest` in the same task's PR description.

### AUTO-20261219-4 — Drop a card value's trailing full stop outside quotes or emphasis too, and before repeated values are compared
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/card/CardParser.java`, `domain/src/test/java/wardrobe/domain/card/CardParserFullStopPlacesTest.java`, `docs/cards.md`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.card.*'`
- expect: green; `colour: "white".`, `colour: «белый».`, `colour: **white**.`, `colour: "white."` and `colour: **white.**` each give WHITE with no `colour` doubt; `colour: "white".` + `colour: white` and `colour: white` + `colour: white.` give WHITE with no doubt (alike after the stop); `colour: white` + `colour: black.` is one CONFLICTING doubt whose `raw` joins the values as written today (`white` and `black.`); `colour: "white.".` and `colour: white..` stay UNKNOWN with one UNREADABLE doubt whose `raw` is the value as collected today (stop included); `name: "Linen shirt".` keeps its name exactly as today; the new test's first case fails before the change; `CardParserFullStopTest`, `CardParserQuotesTest` and every other existing test unchanged and green
- source: docs/backlog/proposals/2026-12-19-analyst.md#1
- added: 2026-12-19

Why: AUTO-20261208-8 (merged 2026-12-19) strips one trailing `.` in `CardParser.field` (`CardParser.java:241`), but quotes and emphasis are removed earlier, in `valuesByKey` (`CardParser.java:157`, `unquote(unemphasised(value))`), and only when they wrap the whole value. So `colour: "white".` reaches the reader as `"white"` (quotes still on, because the `.` stood after them) and is UNREADABLE, as is `colour: **white**.`, although `colour: "white"` and `colour: white.` are each read. And the comparison of repeated values (`CardParser.java:233`) runs before the strip, so `colour: white` + `colour: white.` is CONFLICTING while every other normalisation (emphasis, quotes, case) is applied before the comparison (DECISIONS.md, AUTO-20261208-8, last sentence).

Decision (without Aika): one trailing `.` is dropped once per value, for every key but `name`, wherever it sits
relative to one layer of emphasis or quotes (`"white".` and `"white."` alike), and repeated values are compared after
that; never two stops (`"white.".`, `white..` stay unknown); doubts keep today's `raw`; not taken: keeping the
comparison before the strip (two lines that mean the same would conflict), stripping any other punctuation; undo:
move the strip back into `field`. Add this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`,
prefixed with this task's id, saying it extends AUTO-20261208-8.

Read `CardParser.valuesByKey`, `unemphasised`, `unquote`, `field`, `CardParserFullStopTest.java` and the
AUTO-20261208-8 bullet of `DECISIONS.md` first. Keep the value as collected today for `raw` (so the existing doubt
tests stay as they are), and add one private helper that gives the value to compare and read: drop one trailing `.`
if present, then apply the existing emphasis and quote removal; if no stop was dropped yet and the result ends in `.`,
drop that one. If AUTO-20261218-5 (curly single quotes, `unemphasised(unquote(unemphasised(value)))`) has landed, keep
its order inside the helper. `name` is never stripped. In `docs/cards.md`, in the AUTO-20261208-8 bullet, add
«also outside quotes or emphasis (`"white".`); `white` and `white.` given twice are alike». New test file only.

### AUTO-20261219-5 — The reason about an unknown pattern names the item as `<name> (<id>)`
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/match/PatternRule.java`, `domain/src/main/java/wardrobe/domain/Item.java`, `domain/src/test/java/wardrobe/domain/match/PatternRuleUnknownLabelTest.java`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.match.*' --tests 'wardrobe.domain.outfit.*' && ./gradlew :app:test --tests 'wardrobe.app.MatchesApiTest' --tests 'wardrobe.app.OutfitCheckApiTest'`
- expect: green; for items `dotted-scarf` named `Dotted scarf` (DOTTED) and `blue-dress` named `Blue dress` (UNKNOWN pattern), `new PatternRule().judge(scarf, dress)` gives code TWO_PATTERNS, `goes` false and reason `two patterns: DOTTED and unknown pattern of Blue dress (blue-dress)`; with both unknown, both are named that way; `two patterns: STRIPED and FLORAL` is unchanged (`PatternRuleTest` line 29); no main source file of `domain/` contains `unknown pattern of item `; the new test's first case fails before the change; `PatternRuleTest` and every other existing test unchanged and green
- source: docs/backlog/proposals/2026-12-19-analyst.md#2
- added: 2026-12-19

Why: `domain/src/main/java/wardrobe/domain/match/PatternRule.java:26` still names an item of unknown pattern by its bare slug («unknown pattern of item blue-dress»), which reaches `GET /items/{id}/matches`, the buy check and `POST /outfits/check` through `Combination`. AUTO-20261203-4 decided that a reason names an item as `<name> (<id>)` (`WeatherCheck.java`, `OccasionCheck.java`), and the queued AUTO-20261216-5 moves the two unknown-colour reasons to `Item.label()` — but its paths leave out `PatternRule`, the third rule that speaks of an unknown field, so after it lands the pair verdict will name items two ways in one list.

Decision (without Aika): the unknown-pattern reason uses `Item.label()` (`<name> (<id>)`); not taken: the bare id (the
wording AUTO-20261203-4 moved away from), a second private format helper; undo: return `"unknown pattern of item " +
item.id()` again. Add this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`, prefixed with this
task's id.

Read `PatternRule.java`, `PatternRuleTest.java` (it pins only fragments of the unknown case: `DOTTED`, `unknown`,
`b`) and the queued task AUTO-20261216-5 in `docs/backlog/QUEUE.md` first. If `Item.label()` exists on `main`, use it.
If it does not yet, add it to `Item` exactly as AUTO-20261216-5 describes (`public String label()` returning
`name + " (" + id.value() + ")"`, with a Javadoc saying it is how a reason names an item) and touch no other caller —
that task then only reuses it. Do not change `Ranking.java` (its pattern line is pinned by `RankingTest`). The client
words its own lines from codes (`client/src/why.ts`): no client change. New test file only, invented items.

### AUTO-20261219-6 — Test that a brand line in a text fixture holds only an invented word
- status: todo
- size: S
- paths: `client/test/repo-invented-brands.test.mjs`, `DECISIONS.md`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/repo-invented-brands.test.mjs`
- expect: green on the current tree (the one brand line, `brand: Vorellin` in `domain/src/test/resources/cards/09-extra-keys-knit-sweater.txt`, is allowed); the test lists tracked files with `git ls-files -z` from the repository root under `domain/src/test/resources/`, `app/src/test/resources/`, `client/src/fixtures/` and `client/test/fixtures/`, and fails, naming `file:line`, on a line whose key (after an optional list marker and `*`/`_` emphasis, case ignored) is `brand`, `maker`, `manufacturer`, `бренд`, `марка` or `производитель` and whose value (trimmed, quotes and one trailing `.` dropped) is not in the test's `INVENTED` list; its helper cases show `brand: Vorellin`, `**Brand:** Vorellin` and `- brand: "Vorellin".` allowed, `Brand: Zentaro` and `марка: Зентаро` reported, `brandy: x` and a line with no colon ignored; `repo-no-photos.test.mjs` and `no-secrets.test.mjs` unchanged
- source: docs/backlog/proposals/2026-12-19-analyst.md#3
- added: 2026-12-19

Why: CLAUDE.md:41 («No real brands (names, logos, shop names) in code, fixtures or copy») and intent 01 («No real brands anywhere (names, logos, fixtures)») have no check: the photo and key rules each have a test (`client/test/repo-no-photos.test.mjs`, `client/test/no-secrets.test.mjs`), the brand rule has none. Every new model-answer fixture is a place a real label could slip in — `docs/cards.md:40` and `:93` expect extra `brand:` lines in answers, and WR-011 (`docs/backlog/QUEUE.md:321-322`) asked for «an invented word, not a real brand» without anything checking it.

Decision (without Aika): an allowlist of invented brand words in the test (`INVENTED = ['Vorellin']`), so a new fixture
must add its invented word there on purpose; not taken: a denylist of real brands (it would itself put real brand names
in the code, which CLAUDE.md forbids), scanning prose and copy (too many false hits); undo: delete the test file. Add
this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`, prefixed with this task's id.

Read `client/test/repo-no-photos.test.mjs` first and copy its style: `ROOT`, a `trackedFiles()` over `git ls-files -z`,
a pure helper `brandProblems(path, text)` returning `file:line: text` strings, one test over the real files and small
tests feeding the helper invented text. The file comment says what is checked, why an allowlist, and that a new
invented word is added to `INVENTED` in the same PR as its fixture. No other file changes.

### AUTO-20261219-7 — A garment length or sleeve near the int limit overflows the hem to a negative y
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/avatar/Placement.java`, `domain/src/test/java/wardrobe/domain/avatar/PlacementOverflowTest.java`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.avatar.*'`
- expect: green; on any valid figure, a BOTTOM with `withLength(Integer.MAX_VALUE)` and a TOP with `withSleeve(Integer.MAX_VALUE)` give `bottom` / `sleeveEnd` equal to `figure.floor()` and `clamped` true; existing `PlacementTest` unchanged and green
- source: issue#434#1
- added: 2026-12-19
- priority: bug

why: `Placement.of` adds `top + size.length()` and `top + size.sleeve()` in `int`. `GarmentSize` only requires a positive value and `POST /avatar/dress` accepts any JSON integer, so `{"length":2147483647}` wraps to `bottom = -2147483026` with `clamped = false` (checked on a 1650/760 figure): the doll gets a hem above the head instead of a clamped one. Clamp before adding (e.g. `length > floor - top ? floor + 1 : top + length`) or add in `long`.

### AUTO-20261219-8 — Read more everyday tops and bottoms as garment words
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/card/RussianWords.java`, `domain/src/test/java/wardrobe/domain/card/CardParserEverydayTopsTest.java`, `docs/cards.md`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.card.*'`
- expect: green; `CardParser.read("type: <word>")` gives TOP with no `type` doubt for sweatshirt, sweatshirts, pullover, pullovers, толстовка, толстовки, свитшот, свитшоты, пуловер, пуловеры, майка, майки, лонгслив, лонгсливы, блуза, блузы; BOTTOM for chinos, slacks; `type: серая толстовка` → TOP (last word); `type: кофта`, `type: pants`, `type: vest` still unknown with one UNREADABLE doubt; every existing card test unchanged and green
- source: docs/backlog/proposals/2026-12-19-user.md#1
- added: 2026-12-19

Why: `POST /cards/parse` with `type: sweatshirt`, `толстовка`, `свитшот`, `пуловер`, `майка`, `лонгслив`, `блуза`, `chinos` each answered `"type": null` and `{"key":"type","raw":"…","why":"UNREADABLE"}`, while `hoodie`, `худи`, `sweater` and `блузка` are read (`RussianWords.java`, the TOP rows; `docs/cards.md`, the garment table). Each of these words names one kind only

Decision (without Aika): add these words as garment words of `ItemType.TOP` (sweatshirt, sweatshirts, pullover,
pullovers, толстовка, толстовки, свитшот, свитшоты, пуловер, пуловеры, майка, майки, лонгслив, лонгсливы, блуза,
блузы) and of `ItemType.BOTTOM` (chinos, slacks); not taken: `pants` (underwear in British English, like `vest`),
`кофта` (pinned unknown by existing tests), a closest-match rule; undo: remove the entries from `WORDS` and the table
rows. Add that bullet to `DECISIONS.md` under `## Backlog run (December 2026)`.

What to do: read `docs/cards.md` (the garment table and «Several words: the last word decides») and
`RussianWords.java` (`WORDS`, the block «AUTO-20261208-5»). Add the entries in a new commented block
`// AUTO-<this task>: more everyday tops and bottoms`, keys already lower-case and with «е» for «ё» (the lookup
normalises). Add the same words to the TOP and BOTTOM rows of the table in `docs/cards.md` (a queued test compares that
table with the parser — keep them identical). New test file only, in the style of `CardParserMoreGarmentsTest`
(a `@CsvSource` of word → type with no type doubt; a second one for the words that stay unknown). Do not touch
`AMBIGUOUS`, `HEDGE_WORDS` or any existing test.

### AUTO-20261219-9 — Read more everyday shoes, outerwear and accessories as garment words
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/card/RussianWords.java`, `domain/src/test/java/wardrobe/domain/card/CardParserEverydayShoesTest.java`, `docs/cards.md`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.card.*'`
- expect: green; `CardParser.read("type: <word>")` gives SHOES with no `type` doubt for босоножки, сандалии, ботильоны, балетки, мокасины, сапожки; OUTERWEAR for ветровка, ветровки, дубленка, дубленки, дублёнка, бомбер, бомберы, bomber, bombers, windbreaker, windbreakers; ACCESSORY for рюкзак, рюкзаки, backpack, backpacks, платок, платки; `type: замшевые ботильоны` → SHOES and `type: кожаный рюкзак` → ACCESSORY (last word); every existing card test unchanged and green
- source: docs/backlog/proposals/2026-12-19-user.md#2
- added: 2026-12-19

Why: `POST /cards/parse` with `type: босоножки`, `сандалии`, `ботильоны`, `балетки`, `мокасины`, `ветровка`, `дубленка`, `бомбер`, `рюкзак`, `платок` each answered `"type": null` with an UNREADABLE doubt, while the English `sandals` and `boots` are read (`RussianWords.java`, the SHOES rows). The sample catalogue's own «Шёлковый платок» is an ACCESSORY (`domain/src/test/java/wardrobe/domain/QueryItems.java:22`)

Decision (without Aika): add these words as garment words — SHOES: босоножки, сандалии, ботильоны, балетки,
мокасины, сапожки; OUTERWEAR: ветровка, ветровки, дубленка, дубленки, бомбер, бомберы, bomber, bombers,
windbreaker, windbreakers; ACCESSORY: рюкзак, рюкзаки, backpack, backpacks, платок, платки; not taken: singular
forms of the plural-only shoe words (босоножка, балетка: a model names a pair), a closest-match rule; undo: remove the
entries and the table words. Add that bullet to `DECISIONS.md` under `## Backlog run (December 2026)`.

What to do: as in the proposal above — read `docs/cards.md` and `RussianWords.java`; add the entries in their own
commented block, lower-case with «е» for «ё» (`дубленка`; the test also passes `дублёнка` to show the «ё»
normalisation); add the same words to the SHOES, OUTERWEAR and ACCESSORY rows of `docs/cards.md` and, for the
plural-only shoe words, to the sentence that lists words given in the plural only. New test file only, in the style
of `CardParserMoreGarmentsTest`. Do not touch `AMBIGUOUS`, `HEDGE_WORDS` or any existing test. If the proposal above
already landed, keep its block and add this one after it.

### AUTO-20261220-1 — The item details show the cut as a chip after the type, when it is known
- status: todo
- size: S
- paths: `client/src/itemCard.ts`, `client/test/item-card-cut.test.mjs`, `DECISIONS.md`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/item-card-cut.test.mjs test/item-card.test.mjs && npx tsc --noEmit`
- expect: green; `attributeChips` of a TOP with `cut: 'TEE'` gives the `CUT_LABEL` word for TEE, capitalised like the other chips, right after the type chip; with `cut: 'UNKNOWN'`, an empty string or no `cut` the chips are exactly as today; a cut the table lacks (e.g. `'POLO'`) is shown as it came; `item-card.test.mjs` unchanged and green
- source: docs/backlog/proposals/2026-12-19-summary.md#1
- added: 2026-12-20
- priority: bug

Why: issue #442 and PR #437 — the item details screen (`client/src/screens/ItemDetails.tsx:72`) renders `attributeChips` from `client/src/itemCard.ts:32`, which has no cut, so a T-shirt's card says only «Верх» while the list draws it as a T-shirt; `describeItem` (`client/src/details.ts`), where #437 put the cut, is imported by no screen

Decision (without Aika): the cut is a chip in `attributeChips`, right after the type chip, only when the cut is
known; `describeItem` is not touched; not taken: rendering `describeItem` on the screen (a second way to describe an
item), merging #437's dead code, deleting `describeItem` now; undo: remove the chip. Add this as one bullet to
`DECISIONS.md` under `## Backlog run (December 2026)`, prefixed with this task's id, and say it supersedes
AUTO-20261209-11 (PR #437).

Read `client/src/itemCard.ts`, `client/src/labels.ts` (`label`, `CUT_LABEL`) and `client/test/item-card.test.mjs`
first. Add `'cut'` to the `Pick<Item, …>` of `attributeChips` as an optional field if `Item.cut` is optional, and
insert `label('cut', item.cut)` after the type chip only when `item.cut` is a non-empty string other than
`'UNKNOWN'`. Update the function's doc comment. Do not touch `ItemDetails.tsx`, `details.ts` or any existing test;
the new test is a new file. The look is a draft: write «вид проверяет Aika» in the PR.

### AUTO-20261220-2 — Drop CollectionStore from CollectionsController, list collections through CollectionBook.all()
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/collection/CollectionBook.java`, `domain/src/test/java/wardrobe/domain/collection/CollectionBookListTest.java`, `app/src/main/java/wardrobe/app/web/CollectionsController.java`, `app/src/test/java/wardrobe/app/catalog/CollectionStoreConcurrencyTest.java`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.collection.*' && ./gradlew :app:test --tests 'wardrobe.app.CollectionsApiTest' --tests 'wardrobe.app.catalog.CollectionStoreConcurrencyTest' --tests 'wardrobe.app.ArchitectureTest'`
- expect: green; `CollectionBook.all()` returns every collection's `CollectionView` in the store's order; `CollectionsController` has one constructor taking only `CollectionBook`; the only change in `CollectionStoreConcurrencyTest.java` is dropping `, store` from the `new CollectionsController(…)` call
- source: docs/backlog/proposals/2026-12-19-summary.md#2
- added: 2026-12-20

Why: issue #440 — AUTO-20261209-14 could not meet its expect inside its paths: `CollectionStoreConcurrencyTest.java:85` builds `new CollectionsController(new CollectionBook(store, …), store)`, so the one-argument constructor breaks `:app:compileTestJava`

Decision (without Aika): this task does AUTO-20261209-14 with the concurrency test in its paths, changing only that
constructor call there; not taken: a deprecated two-argument constructor kept for the test (the controller would
still take the store), splitting into two tasks; undo: restore the two-argument constructor and the `, store`. Add
this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`, prefixed with this task's id, and say
it supersedes AUTO-20261209-14 (issue #440).

The work is already on branch `claude/auto-20261209-14` (commit 12db591 «WIP: Add CollectionBook.all and call it
from GET /collections»): `CollectionBook.all()`, the new `CollectionBookListTest`, and the controller change. Start
from it (`git cherry-pick 12db591` onto your branch, resolve against `main`), then drop `, store` at
`CollectionStoreConcurrencyTest.java:85`. If `main` already has `CollectionBook.all()` (AUTO-20261210-7 may have
added it, built from one `store.all()` snapshot), keep `main`'s version and its tests and only change the
controller and the test line. Change nothing else in any existing test.

### AUTO-20261220-3 — A garment size is the garment's own measurement: say it in the javadoc and pin it with a test
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/avatar/GarmentSize.java`, `domain/src/test/java/wardrobe/domain/avatar/FitOwnMeasurementTest.java`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.avatar.*' && grep -c "not the body measurements of a shop" domain/src/main/java/wardrobe/domain/avatar/GarmentSize.java`
- expect: green; the grep prints at least 1; the new test, with the figure height 1680, shoulders 380, chest 880, waist 700, hips 960, arm 580, inseam 780: a BOTTOM sized `waist 700, hips 960` gives `[TOO_TIGHT WAIST, TOO_TIGHT HIPS]`, a BOTTOM `waist 720, hips 990` gives no note; a TOP `chest 880` gives `[TOO_TIGHT CHEST]`, `chest 920` none; no behaviour changes
- source: docs/backlog/proposals/2026-12-19-summary.md#3
- added: 2026-12-20

Why: `2026-12-19-user.md#3` (not taken by intake: it changed `api/openapi.yaml`) — the javadoc of `GarmentSize.java:7` says «Sizes of a garment from its size chart»; a shop's size chart lists body measurements, so a user copying it onto her own figure gets «тесно» for trousers made for her waist; `Fit` compares the garment's own girth with body + ease, which is right, but nothing says whose measurements these are

Decision (without Aika): a garment size stays the garment's own measurements; the `GarmentSize` javadoc says so and a
test pins the numbers; the contract's description of `GarmentSize` is changed by Aika after the holiday (protected
file); not taken: reading a shop's body chart (adding the eases), a flag choosing between the two; undo: revert the
javadoc and delete the test. Add this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`,
prefixed with this task's id.

Read `GarmentSize.java`, `Fit.java` and `FitTest.java` first. Replace «from its size chart» in the class javadoc with
words to this effect: «The garment's own measurements, integer mm: chest, waist and hips are girths of the garment
itself, length and sleeve are measured on it, inseam on the trouser leg — not the body measurements of a shop's size
chart, which name the body the size is made for.» Keep the phrase `not the body measurements of a shop` exactly. Keep
the rest of the javadoc (absent field never guessed, `MIN_GIRTH`). Build the test like `FitTest` (`Fit.check`,
`GarmentSize.empty().withWaist(…)`, `new Measurements(…)`). If the expected notes differ from what `Fit` gives today,
do not change `Fit`: stop and park the PR with the actual notes. Do not touch `api/openapi.yaml` or existing tests.

### AUTO-20261220-4 — Test that a domain exception handled only by a scoped handler is raised only inside that scope
- status: todo
- size: S
- paths: `app/src/test/java/wardrobe/app/DomainExceptionsHandlerScopeTest.java`, `DECISIONS.md`
- verify: `./gradlew :app:test --tests 'wardrobe.app.DomainExceptionsHandlerScopeTest' --tests 'wardrobe.app.DomainExceptionsHandledTest'`
- expect: green on the current tree; the test names every pair (controller, domain exception) where a `@RestController` in `wardrobe.app.web` can reach a domain class that constructs the exception, while no global handler and no handler in scope of that controller handles it, unless the pair is on its allow-list with a non-blank reason; a companion case that drops `SuggestionsController` from the scope of `SuggestionErrors` names exactly the pair `(SuggestionsController, ItemNotClean)`; another checks every allow-list entry names an existing controller and domain exception; `DomainExceptionsHandledTest` unchanged and green
- source: docs/backlog/proposals/2026-12-20-analyst.md#1
- added: 2026-12-20

Why: `DomainExceptionsHandledTest` (merged today, AUTO-20261210-9) counts a domain exception as handled when any `@ExceptionHandler` in `wardrobe.app.web` names it (`app/src/test/java/wardrobe/app/DomainExceptionsHandledTest.java:97-123`), but most handlers are scoped: `ItemNotClean` only by `SuggestionErrors` (`@RestControllerAdvice(assignableTypes = SuggestionsController.class)`, `app/src/main/java/wardrobe/app/web/SuggestionErrors.java:20`), `IncompleteCard` only locally in `AddItemController` and `ItemCardController`, `UnknownCollection` and `DuplicateCollectionName` only in `CollectionsController`, `TripRefused` and `WearRefused` only for one controller each. `TodayController` and `FitController` also depend on `Suggest`, which throws `ItemNotClean` (`domain/src/main/java/wardrobe/domain/suggest/Suggest.java:103`); today they never pass an anchor, but the first one that does answers a bare 500 while the existing test stays green — its promise «never as a bare 500» does not hold for scoped handlers.

Decision (without Aika): a second ArchUnit test, class-level and over-approximating (a controller "can raise" X
when it depends on a domain class that constructs X, or on a domain class that transitively depends on one), with an
allow-list of `(controller, exception) → reason` for pairs that cannot happen; not taken: moving every handler to one
global advice (changes answers of the scoped ones, which tests pin), a call-graph analysis (too large for one task);
undo: delete the test file. Add this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`, prefixed
with this task's id.

Read `DomainExceptionsHandledTest.java` first and copy its importer (`wardrobe.domain`, `wardrobe.app.web`, no
tests) and its `TOO_GENERIC` idea; do not change it. In the new file:
1. Handlers with their scope: for each `@ExceptionHandler` method in `wardrobe.app.web`, its exception types (the
   annotation's `value`, else the Throwable parameter types) and its scope — GLOBAL for a class annotated
   `@RestControllerAdvice`/`@ControllerAdvice` with no `assignableTypes`, `basePackages`, `basePackageClasses`,
   `annotations` or `value`; the set `assignableTypes` when that is the only attribute set (fail the test with a clear
   message on any other attribute, so a new kind of scope is looked at); the declaring class itself for a handler in a
   `@RestController`.
2. Throwers: for each domain `RuntimeException` X (not generic), the domain classes that call a constructor of X
   (`getConstructorCallsToSelf()` origins' owners), closed transitively over domain classes that depend on one of them
   (`getDirectDependenciesFromSelf()`, targets inside `wardrobe.domain..`).
3. For each `@RestController` in `wardrobe.app.web` that depends directly on a thrower of X: fine if X (or a
   non-generic superclass) has a GLOBAL handler or a handler whose scope contains the controller; else the pair must be
   on `ALLOWED` (`Map<String, String>` keyed `"Controller -> Exception"` by simple names) with a reason. Exceptions on
   `DomainExceptionsHandledTest`'s allow-list (`InvalidMeasurement`) are skipped.
Run it on the current tree, then fill `ALLOWED` only with pairs you checked cannot happen, each with a one-line reason
that names the code (expected at least `TodayController -> ItemNotClean`: no anchor is passed, `TodayController.java`
`SuggestRequest` with `Optional.empty()`; `FitController -> ItemNotClean`: calls only static `Suggest.checks`). If a
pair can really happen, do not allow it: write a tech-debt note naming the request that gets a 500 and leave it
failing out of the test by listing it under a separate `KNOWN_GAPS` map whose test asserts the gap still exists (so
fixing it forces removing the entry). The companion test feeds the scan a handler set with `SuggestionsController`
removed from `SuggestionErrors`' scope, without touching production code.

### AUTO-20261220-5 — Say why «+» still opens the builder now that the add-item screen exists
- status: todo
- size: S
- paths: `client/src/ui/bottomNav.ts`, `DECISIONS.md`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/bottom-nav.test.mjs && npx tsc --noEmit && ! grep -q 'no add-an-item screen yet' src/ui/bottomNav.ts && grep -q 'WR-152' src/ui/bottomNav.ts`
- expect: green; `routeOfPlace('add')` still gives `{ name: 'builder' }`; the comment of `routeOfPlace` no longer says there is no add-an-item screen, and says why «+» keeps the builder (the existing test pins it) and that the add screen is reached from home; one `DECISIONS.md` bullet; no other file changes
- source: docs/backlog/proposals/2026-12-20-analyst.md#2
- added: 2026-12-20

Why: Aika's decisions of 26 November say «The central «+» opens the outfit builder until the add-item screen lands» (`DECISIONS.md:65`). The add-item screen landed today (WR-152, route `add`, `client/src/screens/routes.tsx:33`), yet WR-152's bullet cites the same 26 November decision for the opposite («the central «+» keeps opening the builder (decided 26 November)», `DECISIONS.md:1594`), and `client/src/ui/bottomNav.ts:24-25` still says «there is no add-an-item screen yet». The condition Aika set is met, but `client/test/bottom-nav.test.mjs:31` pins `routeOfPlace('add')` → `builder`, and an existing test is never changed by an agent.

Decision (without Aika): «+» keeps opening the builder for now, and the code and `DECISIONS.md` say so honestly; not
taken: «+» → `add` (what `DECISIONS.md:65` foresaw — it needs a change to the existing `bottom-nav.test.mjs:31`, which
only Aika may make), a menu of both (a component DESIGN.md lacks); undo: Aika changes `routeOfPlace` to return
`{ name: 'add' }` and line 31 of `client/test/bottom-nav.test.mjs` (two lines). Add this as one bullet to
`DECISIONS.md` under `## Backlog run (December 2026)`, prefixed with this task's id, saying that the 26 November
condition («until the add-item screen lands») is met with WR-152, that the WR-152 bullet misread it, and that the
flip is Aika's two-line change.

Change only the comment above `routeOfPlace` in `client/src/ui/bottomNav.ts` (and the `Place` comment if it says the
same): «`add` opens a new outfit (`builder`). The add-item screen exists (route `add`, WR-152, reached from home's
«Добавить вещь»); 26 November meant «+» to open it once it landed, but the existing test pins the builder, so the
flip waits for Aika (DECISIONS.md, <this task id>).» Do not change behaviour or any test.

### AUTO-20261220-6 — The wardrobe's «Где вещи сейчас» chips draw their status dot through `Chip status` (вид проверяет Aika)
- status: todo
- size: S
- paths: `client/src/screens/Wardrobe.tsx`, `client/test/wardrobe-status-chip.test.mjs`, `docs/backlog/reports/screens/wardrobe-status-chip.png`, `DECISIONS.md`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/wardrobe-status-chip.test.mjs && npm test`
- expect: green; the new test reads `client/src/screens/Wardrobe.tsx` as text and finds no `StatusDot` (import or element) and no `statusChip` style, and finds `status={chipStatus(` on the status chips; the «Все» chip stays without a dot; every chip still opens `list` with its key as today; the PR says «draft — вид проверяет Aika»
- source: docs/backlog/proposals/2026-12-20-analyst.md#3
- added: 2026-12-20

Why: tech-debt note `docs/backlog/tech-debt/2026-12-13-WR-160-1.md` (never taken by intake: it has no proposal fields) — `client/src/screens/Wardrobe.tsx:74-77` wraps each status `Chip` in a `View` with a `StatusDot` beside it, while WR-160 gave `Chip` a `status` prop that draws the dot inside the pill (`client/src/ui/Chip.tsx:9-23`, `client/src/ui/chipStatus.ts`), as on the list screen and the mockup. Two ways to draw one status chip; the dot sits outside the pill only on this screen.

Decision (without Aika): switch the wardrobe chips to `<Chip status={chipStatus(c.key)} …>` and drop the wrapper and
the `StatusDot` import; not taken: keeping both ways (two drawings of one component), changing `Chip`; undo: restore
the wrapper in `Wardrobe.tsx`. Add this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`,
prefixed with this task's id, citing the tech-debt note.

Read `client/src/ui/Chip.tsx`, `client/src/ui/chipStatus.ts` and the WR-160 bullets in `DECISIONS.md` first. In
`Wardrobe.tsx` render every chip of `statusChips(...)` as one `Chip` with `status={chipStatus(c.key)}`, `selected`
only for `ALL` as today, and the same `onPress` as today; remove `styles.statusChip` if nothing else uses it. Look
(ADR-0004): `npm run look -- shoot before` at the start, `shoot after` at the end, `npm run look -- diff before after`,
and `npm run screenshot -- wardrobe-status-chip --route '/#/wardrobe'` for the committed PNG; list every changed shot
as «вид проверяет Aika» and describe in words where the dots now sit. New test file only.

### AUTO-20261220-7 — Draft an ADR for Aika naming Strategy and Composite for the combination rules
- status: todo
- size: S
- paths: `docs/backlog/reports/adr-draft-rule-patterns.md`, `DECISIONS.md`
- verify: `test -f docs/backlog/reports/adr-draft-rule-patterns.md && grep -q 'Status: Proposed' docs/backlog/reports/adr-draft-rule-patterns.md && grep -q 'Strategy' docs/backlog/reports/adr-draft-rule-patterns.md && grep -q 'Composite' docs/backlog/reports/adr-draft-rule-patterns.md && grep -q 'CombinationRule' docs/backlog/reports/adr-draft-rule-patterns.md && grep -q 'WholeRule' docs/backlog/reports/adr-draft-rule-patterns.md`
- expect: the file exists with the sections of `docs/adr/0000-template.md`, `Status: Proposed`, `Pattern(s): Strategy, Composite`; it names `CombinationRule`, `Combination`, `WholeRule` and the line to put in each class's `Pattern:` header once accepted; no code, test or file under `docs/adr/` changed
- source: docs/backlog/proposals/2026-12-20-analyst.md#4
- added: 2026-12-20

Why: three classes cite ADR-0002 for a pattern it never names: `domain/src/main/java/wardrobe/domain/match/CombinationRule.java:6-7` (Strategy), `domain/src/main/java/wardrobe/domain/match/Combination.java:9-10` (Composite) and `domain/src/main/java/wardrobe/domain/outfit/rule/WholeRule.java:7` (Strategy) all say «See docs/adr/0002-stack-and-hexagon.md», but ADR-0002's `Pattern(s)` line is «Hexagonal architecture / Ports & Adapters, Dependency Inversion» (`docs/adr/0002-stack-and-hexagon.md:5`) and the words Strategy and Composite appear in no ADR (`grep -il 'strategy\|composite' docs/adr/*.md` finds nothing). CLAUDE.md's `Pattern:` rule means the cited ADR explains the pattern; `PatternHeaderTest` only checks the file exists. ADR-0002 is Accepted and cannot be edited, and `docs/adr/` is not an agent path.

Decision (without Aika): write the ADR as a draft report (as AUTO-20261212-12 did for the second top), recording the
design that is already merged: each pair rule is a Strategy behind `CombinationRule`, `Combination` is the Composite
that answers as one rule with every reason (invariant 8), each whole-outfit rule is a Strategy behind `WholeRule`;
not taken: editing ADR-0002 (Accepted), dropping the headers (CLAUDE.md requires them), creating a file under
`docs/adr/` (not an agent path); undo: delete the draft. Add this as one bullet to `DECISIONS.md` under
`## Backlog run (December 2026)`, prefixed with this task's id.

Read `docs/adr/0000-template.md`, `docs/adr/0002-stack-and-hexagon.md`, the three classes above, `MatchConfig.java`
(`app/`, the one place the rules are built) and intent 01 invariants 3 and 8 first. Context: the facts above.
Decision: as described, where each lives. Alternatives: one big `if` chain per verdict; an enum of rules with a
switch; a rules engine dependency. Risks: rule order shapes the reason text (pinned by tests). Teaching note: two or
three sentences Aika could say in an interview. End with «On acceptance»: the next free ADR number at that time, and
the replacement `See docs/adr/NNNN-….md` line for each of the three headers. Title the draft without a number.

### AUTO-20261220-8 — The builder says when a clashing pair is only the first one
- status: todo
- size: S
- paths: `client/src/builder.ts`, `client/src/screens/Builder.tsx`, `client/test/builder-first-pair.test.mjs`, `DECISIONS.md`
- verify: `cd client && node --test test/builder-first-pair.test.mjs test/builder.test.mjs && npx tsc --noEmit`
- expect: green; with an outfit of three items and a FORMALITY ✗ line naming trousers and tee, that line's reason ends with `. Названа первая такая пара — после замены проверка может найти ещё`; a COLOUR, PATTERN or SEASON ✗ line the same; a ✗ line in an outfit of exactly two items, a CLEAN ✗ line, every ✓ line and every check line are worded as today; `builder.test.mjs` unchanged and green
- source: docs/backlog/proposals/2026-12-20-user.md#1
- added: 2026-12-20

Why: `POST /outfits/check` for `office-navy-wool-trousers`, `weekend-navy-striped-tee`, `office-black-loafers` (sample wardrobe) answers two CLASH problems, but the FORMALITY ✗ why line names only the first failing pair (`Explain.ruleLine`, «✗ naming the first failing pair», DECISIONS.md WR-029); the builder shows only why lines and ✗ checks (`client/src/builder.ts:66`), so the second clash appears only after the person has changed something — for black jeans + grey jumper + work bag + ankle boots, she removes the bag and is then told the boots clash

Decision (without Aika): the client adds one fixed sentence to a ✗ pair line when the outfit has more than two
items; not taken: sending every failing pair in `FitAnswer` (a contract change), naming every failing pair in the ✗
line (changes `Explain`, pinned by its tests and WR-029); undo: drop the `outfitSize` argument.

Read `client/src/builder.ts` (`fitLines`), `client/src/why.ts` (`whyText`, the ✗ templates), `client/src/screens/Builder.tsx`
(where `fitLines(answer, items)` is called and where `chosen` is). Give `fitLines` an optional third argument
`outfitSize?: number`; when it is greater than 2, append the sentence above to the `reason` of each why line whose
`goes` is false and whose `rule` is `FORMALITY`, `COLOUR`, `PATTERN` or `SEASON` (not `CLEAN`: that line already
names every item that is not clean). Keep the sentence as one exported constant (`FIRST_PAIR_NOTE`) in `builder.ts`.
`Builder.tsx` passes `chosen.length`. The client decides nothing: the count of chosen items is a fact, not a rule. Add
`client/test/builder-first-pair.test.mjs` with the cases of `expect` (use the `ITEMS`-style fixtures of
`builder.test.mjs`, copied, not imported). Do not change any existing test or `why.ts`. Add a bullet with the decision
above to `DECISIONS.md` under `## Backlog run (December 2026)`. The sentence is copy on a draft screen: the PR says
«вид проверяет Aika» for the builder.

### AUTO-20261220-9 — The add-item field speaks as Aika's mockup does: «Вставь сохранённый ответ…»
- status: todo
- size: S
- paths: `client/src/addItem.ts`, `client/src/screens/AddItem.tsx`, `client/test/add-item-placeholder.test.mjs`, `DECISIONS.md`
- verify: `cd client && node --test test/add-item-placeholder.test.mjs test/add-item.test.mjs && npx tsc --noEmit`
- expect: green; `ANSWER_PLACEHOLDER` exported from `client/src/addItem.ts` equals `Вставь сохранённый ответ…`; `AddItem.tsx` uses it and contains no `Вставьте`; existing tests unchanged and green
- source: docs/backlog/proposals/2026-12-20-user.md#2
- added: 2026-12-20

Why: the add-item screen says «Вставьте сюда, что ответила модель» (`client/src/screens/AddItem.tsx:105`, «вы»), while Aika's mockup of this very field says «Вставь сохранённый ответ…» (`docs/design/mockups/mockups.html:453`, «ты») and `client/src/buy.ts:133` says «Похожего у тебя нет»; the person meets both voices within a minute

Decision (without Aika): the app addresses the person as «ты», as Aika's mockup sheet does; this task changes only
the add-item placeholder; not taken: rewording `NOTHING_CHOSEN` «Выберите вещи снизу» (`builder.ts:18`) and the
MISSING doubt «нет в ответе — заполните» (`cardDraft.ts:20`) now — both are pinned by existing tests
(`builder.test.mjs:111`, `card-draft.test.mjs:117`), which runs may not change; undo: put the old placeholder back.

Move the placeholder into `client/src/addItem.ts` as `export const ANSWER_PLACEHOLDER = 'Вставь сохранённый ответ…'`
(the mockup's words, ellipsis character `…`) and use it in `AddItem.tsx`. Add the new test asserting the constant and
that `AddItem.tsx` (read as text) no longer contains `Вставьте`. Add to `DECISIONS.md` under
`## Backlog run (December 2026)` the decision above, saying that the two pinned «вы» strings are left for Aika to
reword with their tests. Do not touch `docs/design/`.

### AUTO-20261220-10 — The add-item screen says what answer to paste
- status: todo
- size: S
- paths: `client/src/addItem.ts`, `client/src/screens/AddItem.tsx`, `client/test/add-item-hint.test.mjs`, `DECISIONS.md`
- verify: `cd client && node --test test/add-item-hint.test.mjs test/add-item.test.mjs && npx tsc --noEmit`
- expect: green; `ANSWER_HINT` exported from `client/src/addItem.ts` names every card key by its Russian title from `CARD_KEY_TITLE` of `cardDraft.ts` (Название, Вид, Цвет, Узор, Ткань, Сезоны, Строгость) and says one per line; the test builds the expected keys from `CARD_KEY_TITLE`, so a new key without a word fails it; `AddItem.tsx` shows the hint under the answer field until a draft exists
- source: docs/backlog/proposals/2026-12-20-user.md#3
- added: 2026-12-20

Why: the add-item screen (WR-152) is a field «Ответ модели» and a button «Разобрать» (`client/src/screens/AddItem.tsx:101-112`); nothing tells a person what to ask a chat assistant for or that the answer should be `key: value` lines — the format is only in `docs/cards.md` («One `key: value` per line, these seven keys»); a paragraph of prose would come back with every field unknown

Decision (without Aika): one quiet line under the field, built from the card titles the draft already uses, shown
only before the first «Разобрать»; not taken: a copyable full prompt (longer copy, and the request text is Aika's to
word), a help screen (a new route); undo: remove `ANSWER_HINT` and its `<Text>`.

Read `client/src/screens/AddItem.tsx`, `client/src/addItem.ts`, `client/src/cardDraft.ts` (`CARD_KEY_TITLE`,
`CARD_KEYS` order) and `docs/cards.md` (the format). In `addItem.ts` export `ANSWER_HINT`, built from `CARD_KEYS` and
`CARD_KEY_TITLE`: `Попроси описать вещь строками «ключ: значение» — ` + the titles in lower case joined with `, `
(«название, вид, цвет, узор, ткань, сезоны, строгость»). In `AddItem.tsx` render it as a `<Text>` under the
`TextField` while `result === null`, with the screen's existing small-text style (font `tokens.font.size.sm`,
colour `tokens.colour['ink-soft']`; tokens only, no new colours). Add the test of `expect`. Add the decision bullet to
`DECISIONS.md` under `## Backlog run (December 2026)`. The PR says «draft — вид проверяет Aika» and describes the line
in words. Do not touch `docs/design/` or the server.

### AUTO-20261220-11 — The name row of the add-item draft has one title, not two
- status: todo
- size: S
- paths: `client/src/screens/AddItem.tsx`, `client/test/add-item-name-title.test.mjs`, `DECISIONS.md`
- verify: `cd client && node --test test/add-item-name-title.test.mjs && npx tsc --noEmit`
- expect: green; the test reads `AddItem.tsx` as text and finds that the draft row for `name` renders no `SectionTitle` (its `TextField` label «Название» is the only title), while every chip row keeps its `SectionTitle`
- source: docs/backlog/proposals/2026-12-20-user.md#4
- added: 2026-12-20

Why: after «Разобрать» the add-item screen shows the section title «Название» and right under it a `TextField` labelled «Название» (`client/src/screens/AddItem.tsx:118-127`: `SectionTitle title={row.title}` for every row, then `TextField label={row.title}` for `name`); Aika's mockup of the field has only the field's own label (`docs/design/mockups/mockups.html:453`)

Decision (without Aika): for the `name` row show only the `TextField` with its label; not taken: dropping the
field's label (the mockup's `TextField` has it, and it is the accessibility label); undo: render `SectionTitle` for
every row again.

In `AddItem.tsx`, inside `draftRows(result).map(...)`, render `<SectionTitle title={row.title} />` only when
`row.key !== 'name'`. Add the text-reading test of `expect` (as other `client/test/*.test.mjs` read sources, e.g. a
`readFileSync` of the screen file). Add the decision bullet to `DECISIONS.md` under `## Backlog run (December 2026)`.
The PR says «draft — вид проверяет Aika».

### AUTO-20261221-1 — Edit and add both answer 400 for an item name over 80 characters
- status: todo
- size: S
- paths: `domain/src/main/java/wardrobe/domain/card/ConfirmCard.java`, `domain/src/test/java/wardrobe/domain/card/ConfirmCardNameTest.java`, `app/src/main/java/wardrobe/app/web/AddItemController.java`, `app/src/test/java/wardrobe/app/AddItemNameApiTest.java`, `app/src/main/java/wardrobe/app/web/ItemCardController.java`, `app/src/test/java/wardrobe/app/ItemCardNameApiTest.java`, `DECISIONS.md`
- verify: `./gradlew :domain:test --tests 'wardrobe.domain.card.*' && ./gradlew :app:test --tests 'wardrobe.app.AddItem*' --tests 'wardrobe.app.ItemCard*' --tests 'wardrobe.app.ArchitectureTest'`
- expect: green; `ConfirmCard.MAX_NAME` is 80; a name of 80 code points (Cyrillic) is confirmed; 81 code points, or a newline or tab inside it, is refused with `IllegalArgumentException` whose message starts with `name:`; `POST /items` and `PUT /items/{id}/card` with a 500-letter name each answer 400 `BAD_REQUEST` with `fields: ["name"]`, and the wardrobe is unchanged (`GET /items` length, and the edited item's card, as before); a normal name still answers 201 on add and 200 on edit; `ItemCardNameApiTest`'s 500-letter case answers 500 on `main`'s `ItemCardController`; every existing test unchanged and green
- source: docs/backlog/proposals/2026-12-20-summary.md#1
- added: 2026-12-21

Why: PR #461 review Q6 — with the check in `ConfirmCard`, `PUT /items/{id}/card` (`EditCard.replace` → `ConfirmCard.confirm`) answered a bare Spring 500 for a 500-letter name, because `ItemCardController` has no handler for the `IllegalArgumentException`; the contract declares only 200/400/404 there

Decision (without Aika): an item name has 1–80 code points after trimming and no control characters
(`Character.isISOControl`), checked once in `ConfirmCard`; both `AddItemController` and `ItemCardController` map
that refusal to 400 `BAD_REQUEST` `fields: ["name"]`; not taken: merging the add path first and fixing edit later (a
500 on `main` in between), checking the name only on add (one rule in two places), 40 as for collections, cutting
the name; undo: remove the check in `ConfirmCard.confirm` and the two handlers. Add this as one bullet to
`DECISIONS.md` under `## Backlog run (December 2026)`, prefixed with this task's id, say it supersedes
AUTO-20261210-15 (PR #461), and note that `NewItem.name` / the card's `maxLength: 80` in `api/openapi.yaml` is left
to Aika (protected file).

The add half is already done on branch `claude/auto-20261210-15` (reviewed, Q1–Q5 and Q7–Q8 pass): `ConfirmCard`
`MAX_NAME` and `checkName`, `AddItemController.BadName` and its handler, `ConfirmCardNameTest`,
`AddItemNameApiTest`. Start from it: `git checkout origin/claude/auto-20261210-15 -- <the four code/test files>`
onto your branch from `main`, and take its `DECISIONS.md` bullet into yours. Do **not** bring its tech-debt note
`docs/backlog/tech-debt/2026-12-20-AUTO-20261210-15-1.md` (this task fixes it). Then in `ItemCardController.replace`
catch the `IllegalArgumentException` whose message starts with `name:` and answer it as `AddItemController` does
(a small `BadName` exception and an `@ExceptionHandler` giving `ErrorView.BAD_REQUEST`, the message, `["name"]`);
rethrow anything else. Write `ItemCardNameApiTest` in the style of `AddItemNameApiTest` (an existing seed item,
`PUT /items/{id}/card` with a complete card whose name is 500 letters; one with a line break; one with 80 Cyrillic
letters → 200). Do not change the contract or any existing test.

### AUTO-20261221-2 — Client: «Это название уже занято» and «Такой подборки нет», «Не заполнено» stays
- status: todo
- size: S
- paths: `client/src/errors.ts`, `client/test/errors-collection-titles.test.mjs`, `DECISIONS.md`
- verify: `make client/node_modules/.ci-stamp && cd client && node --test test/errors-collection-titles.test.mjs test/errors.test.mjs test/errorText.test.mjs && npx tsc --noEmit`
- expect: green; `errorText` gives `DUPLICATE_NAME` → «Это название уже занято», `UNKNOWN_COLLECTION` → «Такой подборки нет», `INCOMPLETE_CARD` → «Не заполнено» (unchanged), each with the server's message as the detail; none of the three is `FALLBACK_TITLE`; the new test fails before the change (DUPLICATE_NAME and UNKNOWN_COLLECTION); existing tests unchanged and green
- source: docs/backlog/proposals/2026-12-20-summary.md#2
- added: 2026-12-21

Why: issue #462 — `client/src/errors.ts:22-23` already titles `DUPLICATE_NAME` «Такое название уже есть» and `INCOMPLETE_CARD` «Не заполнено» (WR-152's choice: it reads both under a field and as a title); AUTO-20261211-2 as written would replace the latter with «Карточка заполнена не до конца» on the add screen; `UNKNOWN_COLLECTION` still falls to «Что-то пошло не так»; AUTO-20261206-4 (#392) waits for these titles

Decision (without Aika): `DUPLICATE_NAME` «Это название уже занято», `UNKNOWN_COLLECTION` «Такой подборки нет»,
`INCOMPLETE_CARD` keeps WR-152's «Не заполнено»; not taken: AUTO-20261211-2 as written («Карточка заполнена не до
конца», superseding WR-152), only adding `UNKNOWN_COLLECTION`; undo: restore «Такое название уже есть» and delete
the `UNKNOWN_COLLECTION` entry. Add this as one bullet to `DECISIONS.md` under `## Backlog run (December 2026)`,
prefixed with this task's id, and say it supersedes AUTO-20261211-2 (issue #462).

Read `client/src/errors.ts`, `client/test/errors.test.mjs` and `client/src/addItem.ts` (`fieldErrors` uses the
`INCOMPLETE_CARD` title under fields). Change the `DUPLICATE_NAME` string and add `UNKNOWN_COLLECTION` beside the
other server codes; change nothing else in `errors.ts`. If an existing test pins «Такое название уже есть», stop and
park the PR naming that test (do not edit it). Write the new test in the style of `errors.test.mjs`. The screens'
look is a draft: write «вид проверяет Aika» in the PR.

### AUTO-20261221-3 — Let the screenshot script accept AUTO-YYYYMMDD-N task ids
- status: todo
- size: S
- paths: `client/scripts/screenshot.mjs`, `client/test/screenshot-args.test.mjs`
- verify: `cd client && node --test test/screenshot-args.test.mjs test/screenshot-entry-args.test.mjs`
- expect: green; `parseScreenshotArgs(['AUTO-20261211-7'], ROOT)` is accepted (the new test failed before the fix); `wr-035`, `../../x`, `WR-035/a` are still refused
- source: issue#471#1
- added: 2026-12-21
- priority: bug

Why: `client/scripts/screenshot.mjs:64` — the id pattern `^[A-Z][A-Z0-9]*-[0-9]+$` refuses the queue's own `AUTO-20261211-7` ids, so `npm run screenshot -- <task id>` (named by the reviewer prompt, question 7) fails for every AUTO task; found by AUTO-20261211-7, reviewer, 2026-12-21

Widen the task-id pattern in `parseScreenshotArgs` to also take ids with more than one dash-separated number part (e.g. `^[A-Z][A-Z0-9]*(-[0-9]+)+$`), keeping it safe as a path segment (no slash, no dots, upper case). Add a test case for an AUTO id.
