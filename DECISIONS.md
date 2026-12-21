# Decisions

Small behaviour choices, one bullet each, newest section last. Costly-to-reverse decisions are ADRs (`docs/adr/`).

## Version 1 skeleton (25 November 2026)

- **Status transitions** (`ItemStatus.next()`): clean → wash, repair, trip; wash → clean, repair (a hole found while
  washing); repair → clean, wash; trip → clean, wash. Wash → trip and repair → trip are refused: an item goes on a
  trip clean. Staying in the same status is not a change (refused). Undo: edit the table and `ItemStatusTest`'s
  copy of it in a new test.
- **Formality rule**: two items combine when their formality differs by at most one step of
  SPORT < CASUAL < SMART_CASUAL < BUSINESS < FORMAL (`FormalityRule.MAX_STEPS`).
- **Colours** are a fixed palette with `UNKNOWN` (no measured colours in version 1); pattern and fabric have
  `UNKNOWN` too, for cards a model answer left unclear (intent 01, invariant 5). Type and formality have no
  `UNKNOWN`: a confirmed item must have them.
- **JSON of an item** uses the enum names as they are (`IN_WASH`, `SMART_CASUAL`); the client maps them to Russian
  words. Seasons in calendar order of the enum (winter first).
- **The client sorts** clean items first, then wash, repair, trip, then by name — display order, not a rule.
- **CORS**: the server allows GET from `http://localhost:*` (the Expo web build); WR-008 adds PUT and WR-021 POST, each with a preflight test.
- **The backlog run is a copy** of `Aika8/learning-exchange`'s (`scripts/backlog/backlog.py` with its tests,
  workflows, prompts, `scripts/cloud/setup-env.sh`). Changed for this repository: repository name; Godot removed;
  `VISUAL` = only `docs/design/approved/**` (drafts of screens and the avatar are agent work, marked «вид
  проверяет Aika»); `APPEND_ONLY` for `client/test/**` and `*.test.*`; runs every 2 hours instead of hourly;
  automerge's safety sweep every 3 hours. **Later:** one shared library for the backlog rules used by all three
  projects (learning-exchange, signal-bot, wardrobe), so a fix lands once — its own task after the week.

## The week's queue: decided without Aika (26 November 2026)

Aika: «меня ничего не должно ждать» — every open question of the queue was decided by the recommended option (or the
one easiest to undo). Each line: the choice — what was not taken — how to undo.

- **Scope** (intent 01): wear log, statuses over time, trips, the «стоит ли покупать» check of an item the person
  describes, suggestions by occasion and by weather given as values, and the approved screens are in scope; a weather
  service and choosing purchases for the person are not. Undo: edit «Out of scope» in intent 01.
- **Daily intake cap removed**: every proposal that passes the filter becomes a task at once (automerge's sweep also
  runs intake). Not taken: the cap of 5. Undo: restore `MAX_INTAKE_PER_DAY` in `backlog.py` and its test.
- **Dates in the domain** are `wardrobe.domain.Day` (epoch day, WR-066), not `java.time`. Not taken: allowing
  `LocalDate` in the ArchUnit rule. Undo: allow it and replace `Day` (one type).
- **"Today"** is the server clock in Asia/Almaty (WR-077); requests may pass a date. Not taken: the phone always
  sends its date. Undo: change the `Clock` bean.
- **Wearing does not change the status** (WR-071 only logs). Not taken: auto-wash after N wears; the client asking
  «в стирку?». Undo: a rule in `LogWear`.
- **Logs start empty in memory** (wear, status history, prices); everything is lost on restart. Not taken: a demo
  seed; persistence (needs an ADR — after the holiday). Undo: seed or an ADR.
- **Starting tables are the tasks' values**, to be tuned by Aika: occasion ranges (OFFICE SMART_CASUAL–BUSINESS,
  WEEKEND CASUAL–SMART_CASUAL, EVENING SMART_CASUAL–FORMAL, SPORT SPORT–CASUAL; four occasions), weather bands
  (≤0, 1–10, 11–18, 19–25, ≥26 °C), at most 2 accent colours and 3 accessories, ranking points, trip counts and
  temperature bands, colour families, «стоит ли покупать» thresholds. Undo: the constants named in each task.
- **Patterned accessory**: `PatternRule` stays as is (two patterned items never pair, accessories included). Not
  taken: an accessory exemption. Undo: a new outfit rule (later).
- **Fabric weight** is used only against the weather, not as a pair rule. Undo: add a pair rule.
- **A dress** sits under «Верх» in the builder's tabs. Not taken: a sixth tab «Платья» (changes the look). Undo:
  `client` tab table (WR-104).
- **Archive instead of delete** (WR-108, WR-118). Not taken: a real delete. Undo: add a delete endpoint.
- **«Похожие уже есть»** on adding an item reuses the similar-items rule of «стоит ли покупать» (WR-068, WR-157):
  one rule, a warning, never a refusal.
- **A confirmed item may not keep an UNKNOWN colour, pattern or fabric** (as WR-015 recommends). Undo: allow it in
  `ConfirmCard`.
- **Item ids are readable slugs** from the name (WR-096). Not taken: random ids. Costly to change once real items
  exist — revisit before that.
- **Weather on the phone** is picked by the person from presets on `WeatherStrip`. Not taken: a weather service
  (may need an account — after the holiday). Undo: replace the presets with a call.
- **`TextField` added to the component set** (DESIGN.md and the component sheet), so the add-item screen and naming
  a collection can be built (WR-151…). Not taken: chips only. Undo: drop the component and those tasks.
- **The central «+»** opens the outfit builder until the add-item screen lands. **«Хочу»** opens «Нужно ли?».
  **«Сохранить»** in the builder logs the outfit as worn today. **The builder's tool row** is left out. **No name**
  in the greeting. The doll gets **CategoryTabs** to choose what to try on (WR-156).

- **27 November — nothing waits for Aika, also later**: the analyst, user and summary runs decide every open
  question (recommendation, else the option easiest to undo) and turn it into a proposal → task; the summary lists
  them under «Решено без тебя — посмотри после отпуска» and may add `proposals/<date>-summary.md`. Undo: the prompts
  and the summary rule in `check_paths`.
- **27 November — `check-paths` does not read the text of binary files** (a screenshot PNG made git mode crash;
  option б of the summary of 26 November). Not taken: decoding with `errors="replace"`; keeping the `--files`
  workaround. Undo: `added_text` in `backlog.py`.
- **27 November — the race of two status changes of the same item** (tech debt `2026-11-26-WR-007-1.md`): nothing
  now; optimistic versions come with real storage and its ADR (the recommendation). Not taken: `replace(expected,
  changed)` on the port now. Risk accepted: one user, data in memory.
- **27 November — tech debt into tasks**: the web padding bug first (WR-159); the chip's status dot (WR-160, the
  mockup's look) and the list screen from the components (WR-161) at the end.

- **27 November — tech debt becomes tasks by itself** (ported from learning-exchange PR #112): intake reads the
  day's proposals, every `docs/backlog/tech-debt/*.md` and open `tech-debt` issues (owner/collaborators) in the
  proposal format; `kind: bug` → `priority: bug`, picked first; an issue is closed once all its proposals are tasks.
  The automerge sweep runs it inline (kept instead of dispatching intake.yml). Maven 429: Gradle retries 8 times from
  3 s (`gradle.properties`). Undo: `intake_candidates` / `--issues` in the workflows; delete `gradle.properties`.

### After the holiday (not in the queue: needs money, keys, accounts or Aika herself)
- Optimistic versions against concurrent status changes (with storage). A weather service; a photo try-on avatar (paid model or GPU); adopting a background-removal option (after the
  WR-034 report); persistence (ADR); the shared backlog library for the three projects.

## Backlog run (December 2026)

<!-- Agents: one bullet per decision taken without Aika — task id, question, choice, options not taken and why. -->

- **WR-002, colour friends** (`ColourRule.FRIENDS`): which two non-neutral colours go together? Starting table
  from the task: BLUE–YELLOW, BLUE–ORANGE, BLUE–PINK, GREEN–PINK, PURPLE–YELLOW, RED–PINK; any other pair of
  different non-neutral colours does not go. Not taken: a colour-wheel formula (harder for Aika to read and edit).
  Undo: edit the set and the same list in `ColourRuleTest` (it pins every pair of different non-neutral colours).
- **WR-005, rule names in a "goes" verdict** (`Combination.name`): the task fixes the reason "goes: formality,
  colour, pattern, season" but rules carry no name. Choice: the class name without "Rule", lower case
  (`FormalityRule` → "formality"); a nested combination → "combination"; a lambda → "rule N". Not taken: a `name()`
  on `CombinationRule` (outside the task's paths) or a name map in the constructor (the task asks for a plain
  `List<CombinationRule>`). Undo: change `Combination.name`.
- **WR-006, an outfit with no BOTTOM and no DRESS** (`OutfitCheck`): not a problem in version 1, as the task
  says (a top and shoes, or only accessories, pass). Undo: add a problem kind in `OutfitProblem` and a check.
- **WR-006, three or more of one type** (`OutfitCheck`): each extra item is reported as `TwoOfAKind(type, first,
  extra)`, in input order, so three shoes give two problems. Not taken: one problem per type (the record holds two
  items) or every pair (noisier). Undo: change the loop in `OutfitCheck.check`.
- **WR-006, messages** of `OutfitProblem` are English plain words naming items by `name()`, like the rules'
  reasons; the client's Russian copy is not decided here. Undo: change `message()`.
- **WR-035, `playwright-core` version**: pinned exactly (`1.65.1`, installed with `--ignore-scripts`, so nothing
  downloads a browser), dev dependency only. Not taken: a caret range (a minor bump can change the CDP protocol the
  local Chrome speaks). Undo: edit the version in `client/package.json`.
- **WR-035, "waits for the list"**: the screenshot is taken once a status label (`чистое`, `в стирке`, …) shows; if
  the load-error text shows instead, the script fails without writing a PNG. Not taken: a `testID` on the list (would
  touch `App.tsx`, outside the task's paths). Undo: change the `waitForFunction` in `client/scripts/screenshot.mjs`.
- **WR-035, server log**: when the script starts `make dev PORT=8091` itself, its output goes to a temp log whose last
  25 lines are printed if the server dies before answering. Not taken: inheriting stdout (floods the output). Undo:
  `stdio` in `startServerIfNeeded`.
- **WR-028, fonts**: the handwritten `heading` (Caveat) and the `body` font (Nunito) need `expo-font`, a new dependency
  that waits for an ADR. Until then `ScreenTitle` and `SectionTitle` use the system font in bold, and no component
  sets `fontFamily`. Not taken: bundling fonts now (new dependency without an ADR). Undo: set `fontFamily` in
  `client/src/ui/ScreenTitle.tsx`, `SectionTitle.tsx` once the ADR lands.
- **WR-028, values the token block lacks**: the badge fill is the status colour at 20 % (`BADGE_FILL_ALPHA` in
  `client/src/ui/status.ts`; the mockup uses 18–22 %); the 1.5 px outline of a selected `Chip` and a quiet `Button`
  follows the mockup's CSS; `Tape` keeps the mockup's size (84 × 20), offset and turn as part of the drawing and drops
  its paper stripes (a gradient needs more than `View`); `Button` text is `md` (the mockup's 14 px is no token).
  Not taken: new tokens (DESIGN.md is Aika's). Undo: the constants in those files.
- **WR-028, pressing with only View and Text**: `Button` and `Chip` take presses through the View responder props
  (`client/src/ui/press.ts`), since the task allows only `View`, `Text` and `StyleSheet`. Not taken: `Pressable`
  (outside the allowed set). Undo: swap `pressProps` for `Pressable` in those two files.
- **WR-008, 409 message names the item by id**: the message is `IllegalStatusChange`'s own ("item green-dress
  cannot go from ON_TRIP to IN_REPAIR"), so the wording lives in the domain only. Not taken: a second message built in
  `ApiErrors` with the item's display name (two places for one sentence; the exception carries no name). Undo:
  `ApiErrors.illegalStatusChange`.
- **WR-008, same status (CLEAN → CLEAN) is a 409**, as the domain table says ("staying is not a change"). Not taken:
  200 as a no-op (would be a second rule in the web layer). Undo: a check in `StatusController.change`.
- **WR-008, 400 cases**: an unknown status name, `null`, a missing `status`, a body that is not JSON, an empty body and
  a blank id all answer `BAD_REQUEST`. Extra properties in the body are ignored (Spring's default), although the
  schema says `additionalProperties: false`. Not taken: turning on strict JSON reading app-wide (changes every future
  endpoint). Undo: `spring.jackson` deserialization setting.
- **WR-008, `ChangeStatus` wiring**: `StatusController` builds `new ChangeStatus(catalog)` itself. Not taken: a
  `@Bean` (domain stays free of Spring; a config class would be the only user). Undo: move it to a `@Configuration`.
- **WR-009, empty or blank `?status=`** means no filter (every item), as Spring binds a blank enum parameter to
  absent; `?status=clean` (other case) and `?status=CLEAN,IN_WASH` (several) are 400 `BAD_REQUEST`. Not taken: 400 for
  a blank value (a custom converter for one parameter); several statuses at once (not asked). Undo: a check in
  `ItemsController.items`.
- **WR-009, where the filter lives**: a one-line equality filter in `ItemsController`, not a domain method — it is a
  query, not a wardrobe rule. Undo: an `ItemCatalog.inStatus(...)` if a second caller appears.
- **WR-010, blank id on `/items/{id}/matches`** answers 400 `BAD_REQUEST`, as `PUT /items/{id}/status` does; the
  contract lists that 400. Not taken: 404 (a blank id cannot name an item, and `ItemId` refuses it). Undo: the check
  in `MatchesController.matches` and the `'400'` response in `api/openapi.yaml`.
- **WR-010, "clean" means `Item.availableForOutfit()`**, the domain's existing rule, not a status comparison in the
  controller. `MatchConfig` exposes `Combination.standard()` as a `CombinationRule` bean, so a test or a later rule
  set swaps it in one place. Undo: `wardrobe.app.MatchConfig`.
- **WR-011, `.expected` seasons** are written `WINTER,AUTUMN` (enum order, comma, no space); "two values for one
  key" is the same key on two lines with different values (fixture 08), not `colour: red, green` on one line. Not
  taken: `, ` with a space (one more thing to trim when comparing); a one-line pair (seasons already use commas, so
  the parser would read a comma two ways). Undo: a new fixture of the other shape in `cards/` (the files are
  append-only) and a line in `docs/cards.md`.
- **WR-012, seasons with one unreadable word** (`winter, monsoon`) are unknown as a whole (empty set), not the
  readable part — a partial list would be a guess. A key given twice alike (ignoring case) counts once; given twice
  differently it is unknown already here, so no run ever has "the first one wins" (WR-014 adds the doubts list).
  Not taken: keeping the readable seasons. Undo: `CardParser.seasons` and `CardParser.single`.
- **WR-013, scope of the Russian word table** (`wardrobe.domain.card.RussianWords`, the only place Russian card
  words live): for every enum word of `docs/cards.md`, one Russian word or phrase, matched exactly after trimming,
  lower-casing and reading «ё» as «е». Colours in all four adjective forms (`синий/синяя/синее/синие`); `NAVY` is
  `тёмно-синий`. Types: `верх, низ, платье, верхняя одежда, обувь, аксессуар`. Patterns: `однотонный, в полоску,
  в клетку, цветочный, в горошек, с принтом`. Fabrics as nouns: `хлопок, лён, шерсть, шёлк, деним, кожа, трикотаж,
  синтетика`. Seasons: `зима, весна, лето, осень`. Formality: `спортивный, повседневный, смарт-кэжуал, деловой,
  официальный`. Not taken: stems or fuzzy matching (`хлопковый`, `синеватый` would be guesses — they stay unknown),
  other case/gender forms of the non-colour words (the model is asked for one word; add a line when a real answer
  needs it). English and Russian may mix in one `seasons` line. A key given twice as `blue` and `синий` is still
  "two different values" → unknown (WR-012's raw comparison; WR-014 owns doubts). Undo: edit the map.
- **WR-014, shape of a doubt.** `Doubt(key, raw, why)` with `key` the lower-case card key and `raw` the trimmed text
  the answer gave; for `MISSING` `raw` is empty; for `CONFLICTING` it is every given value in answer order joined
  by ` | ` (a comma would clash with `seasons`). A key present with an empty value (`name:`) is `MISSING`, not
  `UNREADABLE` — there is nothing to read. `blue` and `синий` for one key stay `CONFLICTING` (raw text compared,
  as in WR-012/013), not merged by meaning. Doubts come in the key order of `docs/cards.md`. `CardParser.single`
  became `CardParser.field`, which also records the doubt. Not taken: `List<String>` for raw (one shape for all
  three reasons is simpler to show); unreadable seasons word-by-word (the whole line is one doubt, like the whole
  line is unknown). Undo: `Doubt`, `CardParser.field`.
- **WR-015, UNKNOWN colour/pattern/fabric and confirming.** Not confirmed as such in version 1: `ConfirmCard`
  throws `IncompleteCard` listing them, like a missing type or name, because the combination rules cannot judge an
  unknown colour, pattern or fabric. A correction of `UNKNOWN`, or a blank name, counts as "not set" (`Corrections`
  drops it), so the draft value is kept; an empty seasons correction keeps the draft's seasons. Keys in
  `IncompleteCard` come in the key order of `docs/cards.md`; names are trimmed. Not taken: an `allowUnknown` flag
  (no caller needs it yet). Undo: the `UNKNOWN` checks in `ConfirmCard.confirm`.
- WR-016: how is an out-of-range measurement rejected "with the field's name"? Choice: `InvalidMeasurement`
  (extends `IllegalArgumentException`) with `field()` equal to the record component's name (`"waist"`), message
  `"<field>: <value> mm is outside <min>–<max> mm"`. Ranges are inclusive at both ends. The "arm/inseam shorter
  than height" check is unreachable with today's ranges, so it is a package-private guard tested directly.
  Not taken: a plain `IllegalArgumentException` (callers would parse the message for the field); collecting all bad
  fields at once (no caller needs it yet). Undo: `Measurements` and `InvalidMeasurement` in `domain/avatar`.
- **WR-017, where the lines of a flat figure are** (`wardrobe.domain.avatar.Figure`, draft — вид проверяет Aika).
  Neck at 130‰ and shoulder line at 180‰ of the height from the top of the head; chest, waist, hips at 250‰, 550‰,
  850‰ of the torso (shoulder line to crotch) below the shoulder line; knee and ankle at 380‰ and 920‰ of the
  inseam below the crotch (rough adult proportions). Shares of the torso and of the inseam, not of the height, so
  the landmarks stay ordered for every valid `Measurements` (shortest torso: height 1300, inseam 1000). Half-width
  of a girth = `girth * 100 / 314 / 2`, both divisions rounding down: the girth is read as a circle (π ≈ 3.14).
  Source of error: a real torso is an ellipse wider than deep, so the circle gives a front width roughly 10–20 %
  too narrow at chest and hips; rounding loses at most 1 mm. Shoulders are already a width: half of it. Not taken:
  an ellipse with a fixed depth ratio (a second invented number to tune before Aika has seen the figure); fixed
  shares of the height for chest/waist/hips (could put the hips below the crotch for a long inseam). Undo: the
  constants and `halfWidthOfGirth` in `Figure`.
- **WR-018, garment sizes and the fit check** (`wardrobe.domain.avatar.Fit`, `GarmentSize`, `FitNote`). Eases and
  tolerances, starting values for Aika to tune, all as constants in `Fit`: minimum ease chest 40, waist 20, hips 30;
  maximum ease 200 for every girth; sleeve (against the arm) and inseam tolerance ±30 mm. Exactly at a limit fits;
  one millimetre past it gives the note. Parts checked per type: TOP chest, waist, sleeve; BOTTOM waist, hips,
  inseam; DRESS and OUTERWEAR chest, waist, hips, sleeve; SHOES and ACCESSORY nothing. `length` is stored but gives
  no note (the task names no length note and the body has no matching measure). A note names its kind and its part
  (`FitNote(kind, part)`), so "too tight" says where. Absent fields are `OptionalInt.empty()`; a present value must
  be positive. Not taken: nullable `Integer` fields (easy to unbox a null by mistake); a separate ease table class
  (one table in one place is enough). Undo: the three files in `domain/avatar`.
- **WR-019, drawing order on the avatar** (`wardrobe.domain.avatar.Layers`). `OutfitCheck.check` needs a
  combination rule, but the two refusing problems (`TwoOfAKind`, `DressWithSeparates`) do not depend on it, so
  `Layers` passes a private rule that lets every pair go and keeps only those two kinds; the outfit check stays the
  one place that decides them. An empty outfit is not refused: it gives an empty order (nothing to draw). TOP and
  DRESS share one layer (an outfit never has both). Not taken: `Layers.order(Outfit, CombinationRule)` (the task
  names one argument, and a clash is drawn anyway); refusing an empty outfit (the avatar can stand undressed).
  Undo: `Layers.java`.
- **WR-020, where a garment's edges fall** (`wardrobe.domain.avatar.Placement`). Questions the task left open:
  ACCESSORY has no placement (throws; it is not drawn on a body line). SHOES go from the ankle to the floor and
  ignore `length` (a shoe's chart length is the foot), as wide as the figure's hips. Width at an edge comes from the
  body part at that height (above the waist line chest, above the hip line waist, else hips); a hem below the hips
  keeps the hip width (flat draft). `Figure` holds half-widths, not girths, so without a garment girth the width is
  body half-width + `Figure.halfWidthOfGirth(min ease)` — at most 1 mm off reading the eased girth (tested). Sleeve
  end is shoulders + the size's sleeve, clamped to the floor (sets `clamped`); without a sleeve it stays unknown
  (`OptionalInt.empty()`), because the figure has no arm length and invariant 5 forbids guessing. Mid-thigh is
  `(crotch + knee) / 2`. Not taken: a sleeve default from the arm (would need `Measurements`, not in the task's
  signature); adding girths to `Figure` (changes WR-017's record). Undo: `Placement.java`.
- **WR-021, `POST /avatar/dress`** (`wardrobe.app.web.AvatarController`). Sizes travel in the request
  (`items[].size`), as the task says: version 1 stores no sizes, so nothing about storage is decided here; an
  absent `size` is a size with every field unknown. Contract choices: the figure is `{landmarks: {head…floor},
  halfWidths: {shoulders, chest, waist, hips}}`; a layer is `{itemId, type, shape, fit}`; `shape` is left out for an
  ACCESSORY (`Placement` has none) and `sleeveEnd` is left out when unknown, rather than `null`. A new `Error` code
  `IMPOSSIBLE_OUTFIT` for the 409 (the existing codes mean other things); its message is `Layers`' own list of
  problems. 400s keep `BAD_REQUEST` and the message starts with the field's path (`measurements.waist`,
  `items[1].size.inseam`) instead of adding a `field` property to `Error`. Numbers are read as JSON numbers and a
  fraction or a value beyond `int` is a 400 (Jackson would otherwise cut 1650.5 to 1650). The same item twice is two
  of a kind (409), from `Layers`. Validation order: measurements, then each item (id, size, known), then the outfit.
  CORS now allows POST; request headers stay Spring's default (any), which covers `Content-Type`. Not taken: storing
  sizes with the item (a storage format, needs its own task); `null` for absent fields (the contract would have to
  allow null everywhere). Undo: `AvatarController.java`, the `/avatar/dress` path and its schemas in
  `api/openapi.yaml`, `IMPOSSIBLE_OUTFIT` in `ErrorView`/`ApiErrors`, `"POST"` in `CorsConfig`.
- **WR-022, debatable Russian labels** (`client/src/labels.ts`): `SMART_CASUAL` → «смарт-кэжуал» with the hint
  «аккуратно, но не строго: между повседневным и деловым» (`FORMALITY_HINT`), not «умеренно-официальный» (not
  plain); `FORMAL` → «торжественный» (not «официальный», too close to «деловой»); `BLUE` → «синий», `NAVY` →
  «тёмно-синий» (not «голубой»: lighter than the colour friends assume); `DENIM` → «джинса» (not «деним»);
  `TOP`/`BOTTOM` → «верх»/«низ»; `UNKNOWN` → «цвет не указан», «узор не указан», «ткань не указана» (says the
  field is unknown, guesses nothing). A value without a word is shown as the API sent it (`label()`). Undo: edit
  the tables in `client/src/labels.ts`.
- **WR-023, chip words and the «Все» count**: the status chips read «Чистое», «В стирке», «В ремонте», «В поездке» —
  `STATUS_LABEL` with a capital first letter (`filterChips` in `client/src/filter.ts`), so the words live in one
  place; «Все» carries the total count, as in the mockup's «Где вещи сейчас». The chips wrap onto a second line
  (`flexWrap`, like the mockup's `.chips`) rather than scroll sideways. Not taken: a second table of capitalised words
  (two places for one word); «Все» without a count (the task's line omits it, the mockup has it). Undo:
  `filterChips` and the `chips` style in `client/App.tsx`.
- **WR-024, rows of the item details** (`describeItem` in `client/src/details.ts`): type, colour, pattern, fabric,
  seasons, formality — in that order, labelled «Тип, Цвет, Узор, Ткань, Сезоны, Стиль». The name is the screen
  title and the status the `StatusBadge` at the top (as in the mockup's item card), so neither is a row; `id` is not
  shown. Formality is labelled «Стиль» (plainer than «Формальность») and carries `FORMALITY_HINT` as an optional
  `hint` under the value. Unknown season words follow the known ones as they came. Not taken: a status row too (the
  badge already says it); the mockup's attribute chips (the task asks for label/value rows). Undo: `describeItem`.
- **WR-024, the way back and the background**: a quiet `Button` «‹ Назад» (DESIGN.md has no back control; the
  mockup's bare «‹» is not a component), and the details screen sits in the same `Screen` as the list (WR-159:
  `paper`, 16 px margins). Opening is plain state in `App.tsx` (`openId`), no navigation library. Undo: `App.tsx`.
- **WR-024, screenshot of the details**: `npm run screenshot` only shows the list and cannot tap, so the PNG was
  taken with a throwaway copy of the script that taps the last row of the list first (not committed). Undo: nothing.
- **WR-025, the status buttons**: one quiet `Button` per status in the item's `next`, in the server's order, under a
  `SectionTitle` «Где она сейчас» (the mockup's words); the move words («Чистое», «В стирку», «В ремонт», «В поездку»)
  are `MOVE_LABEL` in `client/src/items.ts` until WR-134 moves them into `StatusSwitch`. While a change is on its way
  the buttons do nothing; a refused change shows the server's `message` as is (English, the contract's plain text),
  in `terracotta` under the buttons, and is cleared on the next move or on leaving the screen. Not taken: translating
  server messages (would re-implement the rule's wording on the client). Undo: `ItemDetails.tsx`, `App.tsx`.
- **WR-025, `next` missing**: an item without `next` (an older server) gets `next: []` and no buttons; a `next` that is
  not a list of known statuses is refused like any other broken field. Undo: `parseItem` in `client/src/items.ts`.
- **WR-025, screenshot**: as WR-024, a throwaway copy of the screenshot script that taps the first item «в стирке»
  (not committed); the server was started first with `make dev PORT=8091`. Undo: nothing.
- **WR-126, back mark**: the «‹» back mark of the mockups is a `Pressable` with a `Text` in `ink-soft`, size
  `section`, calling `back()` — part of a screen header as drawn, not a new component. `ItemDetails` keeps its
  «‹ Назад» quiet `Button` for now (changing its look was not part of WR-126). Undo: this bullet.
- **WR-126, chip tap**: a status chip on the list is a `reset` to `list/<status>` (the list is the root of its place),
  not a `push` — so back does not walk through filters. Option not taken: `push` (back would undo filters one by one).
  An unknown filter param (`#/list/FOO`) shows «Все». Undo: `setFilter`/`filterOf` in `ItemList.tsx`.
- **WR-126, item screen data**: there is no `GET /items/{id}`, so the `item` route loads `GET /items` and finds its id
  (no contract change); an id not found shows «Такой вещи нет» with «‹ Назад». A status change updates only that
  screen; the list loads again when it comes back. Options not taken: a new endpoint (contract change), a shared
  item store in `App.tsx` (state the router was meant to remove). Undo: `ItemScreen.tsx`, `loadItems.ts`.
- **WR-126, hash sync**: a screen is remounted only when the route's name changes (`key={route.name}`), so a chip tap
  does not reload the list; a `hashchange` whose route equals the current one is ignored (our own hash writes).
  Undo: `App.tsx`.
- **WR-029, how a rule's code reaches `Explain`**: `Verdict` got a third component `code` (`ReasonCode`, in
  `wardrobe.domain.match`); each standard rule sets it where it already decides, so nothing is decided twice. The old
  `Verdict.yes(String)` / `no(String)` and the two-argument constructor stay and give `UNCODED` (lambdas, the
  composite). Not taken: a `code(a, b)` method per rule (a second computation). Undo: drop the component.
- **WR-029, codes the task did not list**: `SAME_ITEM` (colour and pattern let an item go with itself), `NO_PAIRS`
  (an outfit of 0 or 1 items: every rule line is ✓ with it), `UNCODED` (see above). Undo: rename in `ReasonCode`.
- **WR-029, a ✓ line** is about every item of the outfit; its code is the first pair's code (input order) and its
  reason the pairs' distinct reasons joined with "; ". A ✗ line names the first failing pair. The CLEAN ✗ line names
  every item `OutfitCheck` reports as `NotClean`, reasons joined with "; ". Not taken: a ✓ line naming only the first
  pair (the line would claim to be about two items while vouching for all). Undo: `Explain.ruleLine`/`cleanLine`.
- **WR-033, unknown item type**: an item whose `type` the contract does not know gets no garment drawing — its
  `ItemThumb` card stays empty with the item's name as accessibility label (`garmentKind` returns null; nothing is
  guessed). Options not taken: a default drawing (a guess), an error. Undo: `client/src/ui/garments.ts`.
- **WR-033, colour values**: `ClothingDrawing` and `PaperDoll` take the item's `Colour` from the API and fill from the
  `item` tokens; a value the tokens do not know draws as `UNKNOWN`. Only a `#RRGGBB` fill is ever put into the markup.
  Undo: `itemFill` in `client/src/ui/garments.ts`.
- **WR-033, PaperDoll scope**: draws the bare doll or the doll in shirt + trousers fills, exactly what
  `garments.py --json` exports; placing garments by the server's landmarks (`POST /avatar/dress`) is left to the avatar
  screen task. `DOLL_LANDMARKS` and `DOLL_BOX` are exported for it. Undo: `client/src/ui/PaperDoll.tsx`.
- **WR-033, ItemThumb status**: the corner status uses the existing `StatusDot` without its word (no new look of the
  dot). Undo: `client/src/ui/ItemThumb.tsx`.
- **WR-027, what the doll wears**: version 1 draws on the doll only a TOP (as the template's shirt) and a BOTTOM (as
  its trousers); DRESS, OUTERWEAR, SHOES and ACCESSORY are listed under «Как сидит» with their fit notes and «на кукле
  не нарисовано». The template's own shirt and trousers keep their cut: their hem and sleeve do not move to the
  server's `shape` yet; the shape places only the fit markers. Not taken: stretching the template garments to the shape
  (more geometry in the client, worth a task of its own). Undo: `drawnAs` in `client/src/avatar/fit.ts`.
- **WR-027, fitting the template**: the template says `head_top`/`chin` where the figure says `head`/`neck`; they are
  paired. Widths: the template's half-widths at its shoulder, chest, waist and hip lines are read off its own body
  outline (not typed); above the chin the width stays as drawn, below the hips it follows the hips. Every figure is
  drawn at the same height (head and floor where the template has them). Undo: `bands` in `client/src/avatar/fit.ts`.
- **WR-027, fit markers**: sleeve note at the sleeve end, left, at the garment's top half-width; length note at the
  hem, right, at its bottom half-width; girth note at the body's side on that line, right. One number per layer (its
  row in «Как сидит»); a layer without notes has no marker and a sage number. Undo: `markerAt` in `fit.ts`.
- **WR-027, outfit and figure**: route `me` (param: item ids, comma-separated) dresses the one invented figure of the
  mockup (168 cm; shoulders 38 cm added, the mockup has none) in the named items, else in the first top and bottom of
  the wardrobe, clean ones first. No sizes are sent (version 1 keeps none), so the notes say «замечаний нет (размер не
  указан)». Undo: `client/src/avatar/outfit.ts`.
- **AUTO-20261126-4, stale loads on the item and avatar screens**: each load `useEffect` keeps `let live = true` and
  its cleanup sets it false, so an answer (or failure) for an earlier `route.param` is dropped. No shared helper file:
  the task's paths name only the two screens and the test, so the fix stays inline in each effect. The test
  (`client/test/screens.test.mjs`) transpiles the real screen with TypeScript to CommonJS and runs its effect with a
  tiny fake React and stubbed imports, instead of adding a renderer dependency (react-test-renderer, jsdom) or a
  helper outside the paths. Undo: the `live` lines in `ItemScreen.tsx` and `Avatar.tsx`.
- **WR-030, `POST /outfits/check`** (`wardrobe.app.web.OutfitCheckController`). `ok` is "`OutfitCheck` found no
  problem"; `why` is `Explain`'s five lines as they are (`rule`, `goes`, `code`, `items` as ids, `reason`). A problem
  is `{code, message, items}`: `code` is the kind (`NOT_CLEAN`, `TWO_OF_A_KIND`, `DRESS_WITH_SEPARATES`, `CLASH`),
  `message` the domain's own, `items` the ids it names (the item; both of a kind; the dress and the separate; the
  pair). `EMPTY` is not in the enum: an empty list is a 400 before the domain is asked. Items may be in any status
  (not clean is a problem, not an error); the same id twice is passed on (two of a kind, or fine for an ACCESSORY).
  400 for a missing/null/empty `items`, a blank or null id, a body that is not JSON; the message names
  `items[i]`. CORS: POST was already open (WR-021); only a preflight test is added. Not taken: `ok` from the `why`
  lines (they do not see two of a kind or a dress with separates); a `reason` code per problem (the clash's codes are
  already in `why`). Undo: `OutfitCheckController.java`, the `/outfits/check` path and its four schemas.
- WR-031, how `whyText` words a line without deciding anything. Choice: no number of steps in STEPS_APART («Пиджак —
  деловой стиль, Худи — спортивный: слишком далеко по строгости») and no list of shared seasons, because counting steps
  or intersecting seasons on the client would be a second copy of the rule; a ✓ line over 3+ items names the first
  pair (its code is that pair's) and adds «Остальные пары тоже подходят»; `UNCODED` and a code the client does not
  know show the server's English `reason` after «Пояснения по-русски нет»; an item missing from `itemsById` shows its
  id, a missing property «не известно». Not taken: the task's «на {n} шага проще» (needs the step count — the server
  would have to send it, a contract change); hiding UNCODED lines (loses the server's answer). Undo: `client/src/why.ts`.
- **AUTO-20261126-5, how the item screen knows a move answer is late**: the current `route.param` sits in a mutable
  holder kept in `useState` (`shown`, the last hook of `ItemScreen`), set by the load effect. The holder also counts
  moves still in flight per param (`shown.inFlight`); the load effect sets `moving` to «this param has a move in
  flight», so returning `a→b→a` while `a`'s move is pending keeps `a` busy (fix round 1, deep review D1). A count,
  not one «moving for» param, so a move on `b` started meanwhile does not hide `a`'s. `move` captures the param when called and sets item, error and `moving` only while `shown`
  still holds it. Not taken: `useRef` (the fake React of `client/test/screens.test.mjs` has no `useRef`, so the
  existing screen tests would crash, and that file is append-only); a per-effect `live` flag (the move's closure
  cannot see the effect's cleanup). The test comes in the follow-up task (issue #58 decision). Undo:
  `client/src/screens/ItemScreen.tsx`.
- WR-038 (sample wardrobe): an item's capsule is its id prefix (`office-`, `weekend-`, `sport-`, `evening-`), so the
  test can pin each capsule's counts without a field the domain does not have; within a type the list runs office →
  weekend → sport → evening. Counts: 17 tops, 12 bottoms, 7 dresses, 7 outerwear, 9 shoes, 8 accessories; 50 clean.
  The unknown fields sit on a cardigan in the wash (fabric), a thermal top in repair (colour) and a long dress on a
  trip (pattern). Accent pairs: office blue/yellow, weekend green/pink and blue/orange, sport blue/orange, evening
  red/pink and purple/yellow. "Friends" is checked through `ColourRule.judge`, not a copy of the table. Undo:
  `app/src/main/java/wardrobe/app/catalog/SampleWardrobe.java`.
- **WR-037, fabric weight** (`Fabric.weight()`, `FabricWeight { LIGHT, MEDIUM, HEAVY, UNKNOWN }`). The table is
  Aika's to tune: LIGHT — COTTON, LINEN, SILK; MEDIUM — DENIM, KNIT, SYNTHETIC; HEAVY — WOOL, LEATHER; UNKNOWN —
  UNKNOWN (never guessed). Known coarseness: one weight per fabric, not per item — a thick cotton sweatshirt counts as
  LIGHT, a thin merino top as HEAVY. Undo/tune: the constructor arguments in `Fabric.java` and the table in
  `FabricWeightTest`.
- **WR-039, whole-outfit rules** (`wardrobe.domain.outfit.rule`). The limits are Aika's to tune:
  `AccentRule.MAX_ACCENTS = 2` (distinct non-neutral colours; an UNKNOWN colour makes the answer "no") and
  `AccessoryRule.MAX_ACCESSORIES = 3`. `CompleteRule` (a body — TOP and BOTTOM, or DRESS — plus SHOES) is for
  suggestions and for a check the person asks for; it does **not** change `OutfitCheck`, where a missing bottom stays
  not a problem (WR-006). Small choices: when a DRESS is there, the body is the first DRESS (even if a TOP is there
  too), else the first TOP and first BOTTOM; FEW_ACCENTS lists the first item of each accent colour (as
  TOO_MANY_ACCENTS does) and FEW_ACCESSORIES lists all accessories (as TOO_MANY_ACCESSORIES does) — options not
  taken: empty item lists, which tell the client less. Undo: the constants and the `items` lines in the three rules.
- AUTO-20261127-1: where the test of AUTO-20261126-5 lives — in a new file `client/test/screens-move.test.mjs`
  (with its own copy of the fake-hooks harness, plus `useRef` and a JSX runtime that returns plain objects so the
  test can call `ItemDetails`' `onMove`); AUTO-20261126-5 itself changes only `client/src/screens/ItemScreen.tsx`.
  Not taken: an append-only exception for existing test files (changes `scripts/backlog/`, Aika's), the fix with no
  test. Undo: delete `client/test/screens-move.test.mjs`.
- **WR-040, occasions** (`wardrobe.domain.occasion`). The table is Aika's to tune, both ends inclusive: OFFICE
  SMART_CASUAL–BUSINESS, WEEKEND CASUAL–SMART_CASUAL, EVENING SMART_CASUAL–FORMAL, SPORT SPORT–CASUAL; read only
  through `Occasion.allows`. `OccasionCheck.judge` counts every item (shoes, accessories); any item below → TOO_CASUAL
  (wins over too formal), else any above → TOO_FORMAL; `items` lists every item outside the range, both sides, in
  input order; the reason names each as `name (id) is FORMALITY`. Item status is not looked at (cleanliness is
  `OutfitCheck`'s job). Undo/tune: the constructor arguments in `Occasion.java` and the table in `OccasionTest`.
- **WR-041, weather tables (Aika's to tune).** Bands, inclusive: FREEZING ≤ 0 °C {winter}, outerwear required;
  COLD 1…10 {autumn, winter, spring}, required; MILD 11…18 {spring, autumn}, optional; WARM 19…25 {spring, summer},
  optional; HOT ≥ 26 {summer}, not wanted. Rain or snow make outerwear required in every band. Fabric: in HOT, a
  HEAVY top/bottom/dress/outerwear is too heavy; in FREEZING, LIGHT outerwear is too light; other bands are not
  judged. Undo/tune: `WeatherBand` constructor arguments, `WeatherCheck.JUDGED_IN_HEAT` / `JUDGED_IN_FREEZING`.
- **WR-041, small choices.** "A judged item" for UNKNOWN_FABRIC means the types that band judges (HOT: top, bottom,
  dress, outerwear; FREEZING: outerwear only), so an unknown-fabric top at −10 °C is FABRIC_OK. UNKNOWN_FABRIC,
  like UNKNOWN_COLOUR (WR-039), has `goes = false`. `items` of an OK verdict: OUTERWEAR_OK lists the outerwear,
  SHOES_OK the shoes, SEASON_FITS and FABRIC_OK none. With snow and no shoes in the list the verdict is SHOES_OK
  (the task says so) and the reason says "no shoes in the list". Temperatures in reasons read `15 °C`. Not taken:
  an UNKNOWN band or a "no shoes" code (no new contract names). Undo: `WeatherCheck`.
- **WR-046, anchor lookup and check order** (`OutfitGenerator.generate`): which item is the anchor when two items
  share its id, and which error wins when the anchor is both missing and unclean? Choice: the first item in
  catalogue order with that id; "not among the items" (`IllegalArgumentException`) is checked before "not clean"
  (`ItemNotClean`), and both are checked before any outfit is built, even when the answer would be empty. Not
  taken: rejecting duplicate ids here (the catalogue already keeps ids unique; a second check would be a second
  home for that rule). Undo: the anchor lookup at the top of `generate`.
- **WR-047, ranking outfits** (`wardrobe.domain.suggest`). The points are Aika's to tune, in `RankCriterion`:
  SAME_FORMALITY 2, AT_MOST_ONE_ACCENT 1, COMMON_SEASON 1, ONE_STATEMENT_PATTERN 1 (best score 5). Choices not in
  the task: an outfit with no items earns no criterion (reason "no items"), so it ranks last but is never dropped;
  an outfit of accessories only does not earn SAME_FORMALITY ("only accessories"); the unknown-colour check is the
  same `Colour.UNKNOWN` test as AccentRule's (its check is inline in `judge`, not a public method, so not reusable
  without touching AccentRule), the accent count is `AccentRule.accents`. Reasons are English, like WR-039's
  (enum names for formality as the task's examples; lower case for colours, seasons, patterns). `ScoreLine` and
  `Ranked` reject points or a score that do not add up. Undo: `Ranking`.
- WR-049: the task says every new object has all properties required, but `POST /outfits/fit` takes
  `occasion?` and `weather?`. Choice: the request schema `FitRequest` requires only `items`; every answer object
  requires all its properties. Also: `ScoreLine.earned` is a boolean and `points` is what the line added (0 when
  not earned); `Formality` is a new named enum used by `OccasionRange` (the inline enum in `Item` is left as it is);
  `missing` is unique item types; on `POST /outfits/fit` no occasion skips the OCCASION check and no weather skips
  SEASON, OUTERWEAR, FABRIC and SHOES. Not taken: making `Item.formality` a `$ref` (touches a served schema for no
  gain now). Undo: the schemas in `api/openapi.yaml`.
- WR-048: the seed catalogue is picked by Spring profile in `CatalogConfig`: no profile → the 7 default items,
  profile `sample` → the 60 items of `SampleWardrobe`. Run it with `SPRING_PROFILES_ACTIVE=sample make dev PORT=8091`
  (or `PORT=8080` for Aika; the Makefile has no target for it). `SampleWardrobe` stays package-private (not this
  task's file), so `SampleProfileApiTest` checks the served order against the catalogue bean the profile built, plus
  the first and last sample ids, instead of calling `SampleWardrobe.items()`. Not taken: making `SampleWardrobe`
  public (outside the task's paths). Undo: `CatalogConfig`, and put `@Component` back on `InMemoryItemCatalog`.
- WR-066: may a `Day` exist outside years 1–9999 (through `new Day(epochDay)` or `plusDays`)? Chosen: no — the
  record's constructor refuses an epoch day outside 0001-01-01..9999-12-31 with `IllegalArgumentException`, so
  `year()`/`toString()`/`parse` always round-trip in the strict 4-digit form. Not taken: an unchecked `long` (could
  print a 5-digit or negative year that `parse` refuses). Null arguments to `WearEvent`/`StatusChange` throw
  `NullPointerException` (`Objects.requireNonNull`, as `ChangeStatus` does), not IAE. Undo: drop the check in `Day`.
- **WR-051, wording and scope of orphans** (`Orphans`): the task gives only one example reason. Choice: missing
  parts are lower-case type names joined with ", " and a final " or " ("no clean top, bottom or shoes go with it");
  the verb is "go" for several parts or for shoes, else "goes". Outerwear and accessories are checked against all
  four parts (top, bottom, dress, shoes), so an outerwear item in a catalogue without a dress lists DRESS too, as the
  task's literal rule says. An item not clean is never reported (it is not offered for outfits anyway). Not taken:
  hiding DRESS when a top and a bottom both go (a second judgement of "which body is enough" that the generator
  already makes). Undo: `Orphans.reason` / `Orphans.relevant`.
- WR-043: words of the repeat verdict the task leaves open. A wear today reads "worn together on <day>, today",
  one day back "1 day ago"; FRESH reasons, checked in this order: "only accessories, nothing to repeat" (also an
  empty candidate), "repeat check is off (window of 0 days)", "nothing worn in the last N days" (no wear in the
  window), "not worn together in the last N days". A FRESH verdict lists no items. A candidate holding the same item
  twice is compared as a set. Not taken: "0 days ago" (reads oddly). Undo: `RepeatCheck.judge` / `RepeatCheck.days`.
- **WR-069, which items count for wardrobe gaps** (`wardrobe.domain.buy.Gaps`). Every owned item counts, whatever
  its status: a gap is about owning (what to buy), not about today's laundry — shoes in the wash still close a gap.
  Not taken: only clean items (a gap would come and go with the wash, and the buy list would flicker).
- WR-067: money is a `long` of whole tenge (₸); in version 1 the minor unit is the whole tenge, no tiyn. The price
  lives beside `Item` in a `PriceBook` port, not as a record component (that would break every `new Item(…)`); no
  price set means unknown (empty), never 0. Cost per wear of a never-worn item is empty, not the full price; else
  `price / times` rounded half up in integers. Not taken: tiyn as minor units (no use for them yet; changing means
  multiplying stored values by 100). Undo: `wear/Price`, `wear/CostPerWear`.
- WR-053: how `GET /weather/needs` turns bad parameters into `Error` when the global `ApiErrors` already maps a
  type mismatch (with a message about statuses) and maps no missing parameter. Choice: `WeatherErrors`, scoped to
  `WeatherController` and ordered first, names the parameter; an out-of-range celsius reuses `Weather`'s own message
  (the range lives in the domain only). Not taken: widening `ApiErrors` (one advice for every endpoint's wording) or
  a second range check in the controller. Undo: delete `WeatherErrors`.
- WR-071: logging a wear (`LogWear`) neither checks nor changes the items' statuses: a past day's status is
  unknown (only the current status is stored), and whether wearing sends an item to the wash is Aika's open
  question. So an item now in the wash or in repair can be logged as worn. The same item may be logged in two events
  on one day; statistics count distinct days. Empty list / id twice: `LogWear` builds the `WearEvent` and rethrows
  its `IllegalArgumentException` as `WearRefused` (the rule stays in `WearEvent`); unknown ids are checked after
  that, first in input order. Not taken: refusing items not clean (would forbid logging yesterday's shirt that is in
  the wash today). Undo: add a status check in `LogWear.log`.
- WR-050, composing suggestions (`wardrobe.domain.suggest.Suggest`). The constants are Aika's to tune:
  `CANDIDATES = 500`, `MAX_PER_MAIN = 2`, `DEFAULT_REPEAT_DAYS = 7`, `TODAY_LIMIT = 3`. Small choices the task leaves
  open: rejections of equal count and check are ordered by code alphabetically (not taken: the order of `CheckCode` in
  `api/openapi.yaml`, which would need a second copy of that list in the domain); `missing` is computed on the pool
  after the prefilter, so a type whose only items are in the wash, or the wrong season, counts as missing; when the
  anchor is filtered out, `missing` is empty and `candidatesTried` is 0. Undo: the comparator in `Suggest.sorted`,
  or pass the catalogue instead of the pool to `Suggest.missing`.
- WR-054 — REST suggestions: `rain` or `snow` given without `celsius` is a 400 whatever its value (`rain=false`
  too), as the contract says "given without celsius" (not taken: tolerate `false`, which would make the rule depend on
  the value). On `GET /items/{id}/outfits` the parameters are checked before the id is looked up, so a bad parameter
  is a 400 even for an unknown id (not taken: 404 first). The controller uses `Suggest.standard()` as the task says,
  not the `CombinationRule` bean of `MatchConfig` that `/outfits/check` uses; today they are the same rule. Undo: the
  first check in `SuggestionsController.request`, the order of two lines in `around`, or inject the rule.
- WR-068 (colour families for "what I already own that is like it"): `ColourFamily.of` groups the palette as
  DARK_NEUTRAL = BLACK, NAVY, GREY, BROWN; LIGHT_NEUTRAL = WHITE, BEIGE; WARM = RED, PINK, ORANGE, YELLOW;
  COOL = GREEN, BLUE, PURPLE; UNKNOWN = UNKNOWN (never similar). The table is Aika's to tune; undo/tune in
  `wardrobe.domain.buy.ColourFamily`. Also decided: a `Candidate` whose name is given but blank is refused (IAE),
  since `Item` refuses a blank name; not taken: silently falling back to "Candidate" (hides a typo).
- WR-055 (`POST /outfits/fit`): `ok` is true only when every check line and every why line goes and `OutfitCheck`
  finds no problem, as the task says; the contract's `ok` wording ("every check line goes") was widened to match.
  The body is checked before the catalogue is asked, so a bad occasion or weather is 400 even with an unknown id;
  a `weather` missing `celsius`, `rain` or `snow` is 400 (not read as false). Not taken: `ok` from the check lines
  only (a clash or an item in the wash would then pass). Undo in `wardrobe.app.web.FitController#fit`.
  Fix round 1: `celsius` must be a JSON whole number and `rain`/`snow` JSON booleans, else 400; Jackson's
  coercion (`-0.9` → 0, `"5"` → 5, `0` → false) is not let through, as `AvatarController#millimetres` does for
  millimetres. Undo in `FitController#weather`.
- WR-070, trip needs, a starting table for Aika to tune (constants in `TripNeeds`): bands t ≤ 0 → WINTER,
  1…15 → SPRING and AUTUMN, t ≥ 16 → SUMMER (separate from `WeatherBand` on purpose); TOP = days, or `min(days, 4)`
  with laundry; BOTTOM = `ceil(days / 3)`, or at most 2 with laundry; SHOES = 1; OUTERWEAR = 1 when minTemp ≤ 15,
  else 0. DRESS and ACCESSORY are not planned in version 1 and are absent from `counts`. Open choices: when
  minTemp > maxTemp the message names `minTemp`; each field's own range is checked before their order, so
  `Trip(3, -50, -51, …)` names `maxTemp`. Undo: the constants and `seasonsAt` in `TripNeeds`, the checks in `Trip`.
- WR-070, the run that stopped on an unreachable Maven Central (#87): option 1 — the next executor continues the
  WIP branch `claude/wr-070`, runs `verify` and `make test`, and opens the PR; nothing is redone. Not taken: opening
  the PR unverified, a Gradle cache or Maven mirror in the cloud setup (Aika's, after the holiday), dropping the
  branch. Undo: delete the branch and let the task start fresh.
- AUTO-20261129-4: a POST whose body is not `application/json` (e.g. `text/plain`) answers 415 with the contract's
  `Error`, code `BAD_REQUEST`, message "the body must be application/json". Not taken: a new code such as
  `UNSUPPORTED_MEDIA_TYPE` (a change to the contract's `Error.code` enum, not asked for). The 415 response itself
  is not yet listed in `api/openapi.yaml` (outside this task's paths) — tech-debt note
  `docs/backlog/tech-debt/2026-11-30-AUTO-20261129-4-1.md`. Undo in `wardrobe.app.web.ApiErrors#unsupportedMediaType`.
- WR-073: an item's "times worn" in `WearStats` is the number of **distinct days** in the period it was worn on — two
  wear events on one day count once (a change of clothes is not a second wear for cost per wear or "most worn").
  Not taken: counting events (would let a double log inflate the count). Undo in `WearStats.of`.
- WR-073: `WearStats.of` refuses an item list with the same id twice (IAE) rather than counting it twice or keeping
  the first; the catalogue never holds duplicates, so a duplicate is a caller bug. An empty `from` is read as "no
  lower bound", which is the same as "since the first event". Undo in `WearStats.of`.
- WR-077: "today" on the server is the local date in Almaty (`Asia/Almaty`, Aika's time zone): the one `Clock` bean
  is `Clock.system(Asia/Almaty)`. A test needing a fixed day declares its own `@TestConfiguration` with a
  `@Bean @Primary Clock`; there is no property for it. Not taken: UTC (a wear logged late in the evening would land on
  the next day). Undo in `wardrobe.app.ClockConfig`.
- WR-078: in `PackTrip`, "first the tops (shoes) that go with a chosen bottom" is read as an order, not a filter —
  after the going ones, the other clean tops (shoes) that suit the trip fill the slot, in catalogue order; a shortage
  is reported only when there are too few clean items that suit the trip at all. Not taken: packing only the going
  ones (would report a shortage while suitable clean tops stay at home). `Shortage` is nested in `PackingList`
  (the task's paths name no separate file); shortages are listed in `ItemType` order. Undo in
  `PackTrip#goingWithFirst`.
- **WR-080, OUTERWEAR and ACCESSORY in "what a candidate opens"** (`Opens`): they are not part of a basic outfit
  ({TOP, BOTTOM, SHOES}, {DRESS, SHOES}) in version 1, so `outfits` is empty for them (pairs are still listed). Not
  taken: counting outfits with an optional outer layer or accessory (no rule for which variants count). Undo: extend
  `Opens.BASIC`.
- **WR-080, counting without `OutfitGenerator`** (`Opens`): basic outfits are counted in nested loops, each checked by
  `OutfitCheck`, keeping only the count and three examples. Not taken: `OutfitGenerator` (WR-046) — it caps at 1000
  outfits (invariant 9 needs an exact count) and adds outerwear/accessory variants. Undo: call the generator instead.
- **WR-080, order of outfit examples for SHOES** (`Opens`): shoes are in both basic outfits; the {TOP, BOTTOM, SHOES}
  outfits come first, then {DRESS, SHOES}, each in nested catalogue-order loops; items inside an example are in slot
  order (top, bottom, shoes / dress, shoes). Not taken: interleaving by catalogue position (harder to explain).
  Undo: reorder `Opens.BASIC`.
- WR-079: `TripMoves` checks every item first and only then changes each through `ChangeStatus`; the check-then-change
  is not atomic against concurrent requests (version 1 is one person on one phone). If another request changes a
  status in between, `ChangeStatus` throws part-way and the items already moved stay moved. Not taken: a catalogue
  transaction or lock (a new port method, costly for one user). Also: `comeBack` with an empty map is an IAE, like an
  empty `depart`; a return target is checked against `ItemStatus.ON_TRIP.canBecome`, the table, not a copy. Undo in
  `TripMoves`.
- WR-082: `GET /wear?from=…&to=…` with `from` after `to` is 400 `BAD_REQUEST` (as `WearStats` refuses such a
  period), not an empty list. A blank or missing id and a bad `on` are 400 through `StatusController.BadRequest`
  before the domain is asked; an empty list or an id twice is `LogWear`'s `WearRefused`, 400 in `WearErrors`. In
  `api/openapi.yaml` the property name `on` is quoted (`'on'`): unquoted, YAML 1.1 reads it as the boolean `true`.
  Not taken: an empty list for a reversed period (hides a client bug). Undo in `WearController#list`.
- WR-081: «Should I buy it» thresholds, Aika's to tune, all in `ShouldBuy`: `MIN_PAIRS = 1` (fewer clean pairs →
  SKIP, checked first), any filled gap → BUY, `TOO_MANY_SIMILAR = 2` (that many similar owned and no gap → SKIP),
  otherwise THINK. `Answer`, `BuyReason` and its `Code` are nested in `BuyVerdict` (the task's paths allow only
  `ShouldBuy.java` and `BuyVerdict.java`); not taken: separate files (outside the paths). `BuyVerdict` refuses an
  empty reason list and `BuyReason` a blank text (invariant 8). Reason texts are English placeholders for the client.
- WR-085: `PUT /items/{id}/price` with `tenge` absent or null is 400, not "clear the price" (`PriceBook` has no
  remove; not taken: a DELETE or null-clears, a new contract the task did not ask for). The body is read as a JSON
  tree so `12000.5` is a 400 instead of being rounded by JSON reading; fields other than `tenge` are ignored, as on
  the other endpoints. The unreadable-body message for this path is a handler inside `PriceController` (the task's
  paths allow no `PriceErrors`). The range check is `Price`'s own. Undo: `web/PriceController`.
- WR-083: `GET /stats/wear` reads `from`/`to` as strings through `Day.parse` (strict `YYYY-MM-DD`, years 1–9999),
  so the domain's date rule is the only one; not taken: Spring's `LocalDate` binding (a second, looser parser). Its
  400 handler lives inside `WearStatsController` (the task's paths allow no separate advice class); the "from after
  to" refusal is `WearStats.of`'s own, the controller only turns it into `BAD_REQUEST`. `from` is always present in
  the body, `null` when absent; `lastWorn`/`daysSinceLastWorn` are `null`, not omitted, for a never-worn item.
- AUTO-20261201-1: only the exact lowercase `true` and `false` are booleans in a query; anything else (`yes`, `on`,
  `1`, `TRUE`, an empty value) is 400 `Error`. Not taken: Spring's tolerant converter (contradicts the contract),
  loosening the contract, case-insensitive words. Mechanism: a strict `PropertyEditor` registered for every controller
  by `@InitBinder` in `StrictQuery`, not the `Converter` the task named — when a converter throws, Spring's binder
  falls back to its default `CustomBooleanEditor`, which accepts `yes`/`on`/`1`, so a converter changed nothing (the
  new test stayed red with it). Undo: delete `StrictQuery.java`.
- WR-084: `GET /stats/forgotten` reads `days` as a string: digits with an optional minus sign, else 400; the
  "not negative" rule stays `WearStats.forgotten`'s own (its refusal becomes `BAD_REQUEST`), a number past `int` is
  400. Not taken: Spring's `Integer` binding (its type-mismatch 400 would need an advice outside the task's paths).
  Forgotten counts every wear up to `to` (no lower bound). `TypeMostWorn.type` repeats `Item.type`'s enum inline (the
  contract has no shared `ItemType` schema; extracting one would touch `Item`). The 400 handler lives in
  `WearHighlightsController`, as in WR-083; `ItemWear` is mapped by WR-083's `WearStatsController.ItemWearView`.
  Undo in `WearHighlightsController`.
- WR-087: "changes oldest first" in `GET /items/{id}/history` is the order the history recorded them (the order
  `StatusTimeline.since` reads), not a re-sort by day — with one server clock both agree; a sort would only differ if
  the clock jumped back, and then `since` and the list would disagree. A blank id is 400, as on `/items/{id}/matches`.
  Undo: sort `changes` by `on` in `StatusHistoryController`.
- WR-086: `GET /stats/cost-per-wear` names each item by `itemId` only (not the full `Item` as `/stats/wear` does) —
  the task's shape; the client joins with `/items`. `tenge` is always present, `null` when no price was set, so the
  client can tell "no price" from "never worn" (`perWear` is null for both). A bad `to` is 400 `BAD_REQUEST` through
  `StatusController.BadRequest` (the `ApiErrors` advice), not a new handler. Only `to` is taken; no `from` (the task
  counts all wears up to `to`). Undo: `web/CostPerWearController` and the two schemas in `api/openapi.yaml`.
- AUTO-20261127-2: the same item listed twice in an outfit is reported as `OutfitProblem.TwoOfAKind(type, item,
  item)` for every type, ACCESSORY included (before, a repeated accessory passed and `AccessoryRule` counted it
  twice). Its message reads "<name> is listed twice; an outfit has it once". Not taken: a new problem kind (the
  REST mapping's exhaustive switch in `OutfitCheckController`, outside the task, would need a new code). Side
  effect: the avatar refuses such an outfit as impossible, as it already did for a top listed twice. Undo in
  `wardrobe.domain.outfit.OutfitCheck#check`.
- WR-089: `POST /trips/plan` requires all four fields, `laundry` included (no default `false`): requiring is the
  stricter choice and relaxing it later breaks no client. Fields are read untyped, as in `POST /outfits/fit`, so
  `2.5`, `"4"` or a missing field is a 400 naming it instead of being coerced. The rule is the injected
  `CombinationRule` bean (`MatchConfig` → `Combination.standard()`, as every other controller), not a second
  `Combination.standard()` call. A new `Season` schema names the seasons list. Undo: in `TripPlanController` and
  `TripRequest` in `api/openapi.yaml`.
- AUTO-20261128-1: a repeated item id in an outfit (accessories included) is reported as the existing
  `OutfitProblem.TwoOfAKind` with `a == b` and the reason "X is listed twice"; AUTO-20261127-2 changes only
  `OutfitCheck.java` and `OutfitProblem.java`, and its test lives in the new file `OutfitCheckDuplicateTest.java`.
  Not taken: a new `OutfitProblem.Duplicate` kind (controller and contract change), refusing duplicates when an
  `Outfit` is built. Undo: delete `OutfitCheckDuplicateTest.java` and revert the AUTO-20261127-2 change.
- WR-090: `TripErrors` maps `IllegalArgumentException` (from `TripMoves`: no items, an id twice, a return status
  other than CLEAN/IN_WASH) to 400 `BAD_REQUEST` with the domain's message, scoped to `TripMovesController` only, so
  which return statuses are allowed stays `ItemStatus.ON_TRIP.next()`'s, not repeated in the controller. A return
  listing one id twice is refused in the controller (400) before the map is built, since the domain's map cannot see
  the duplicate. `CorsConfig` is unchanged: POST was already allowed (WR-089); `TripMovesCorsTest` pins it for both
  paths. Undo in `web/TripErrors` and `web/TripMovesController`.
- **WR-097, the text filter of `ItemQuery`**: the text is trimmed, lower-cased with `Locale.ROOT`, «ё» read as «е»
  on both sides, split on whitespace (any Unicode white space, the no-break space U+00A0 and em space included — text pasted from
  messengers carries them); an item matches when **every** word is a substring of its name (so
  «темно синие» finds «Тёмно-синие брюки», "SHIRT" finds "Striped T-shirt"). Null text, or text made only of such spaces, does not filter.
  Not taken: any-word matching (more results, less precise), word-prefix matching (misses "shirt" in "T-shirt"),
  fuzzy matching or transliteration (the task excludes them). Null sets are read as empty (no filter). Undo:
  `ItemQuery.textMatches` and `normalise`.
- WR-092, `POST /buy/check` (`ShouldBuyController`): in `outfitExamples` the candidate keeps its slot and appears
  as the id `candidate:new` (`Candidate.ID`), so the client sees where it sits; not taken: dropping it (the client
  would have to guess the slot). Seasons named twice are a 400, as the contract's `uniqueItems` says; not taken:
  silently de-duplicating. A value outside an enum (e.g. `"HAT"`) is a 400 with a body example, from the
  controller's own `HttpMessageNotReadableException` handler. `CorsConfig` is unchanged: POST was already allowed;
  `ShouldBuyCorsTest` pins it. Undo in `web/ShouldBuyController` and the `BuyCheck` schema.
- **WR-096, transliteration for readable ids** (`wardrobe.domain.Slugs`): one simple table in the class — Russian
  Cyrillic (ж→zh, х→kh, ц→ts, щ→shch, й/ы→y, ъ/ь dropped, ё→e) plus the Kazakh letters (ә→a, ғ→g, қ→k, ң→n, ө→o,
  ұ/ү→u, һ→h, і→i), lower-cased with `Locale.ROOT`. Latin letters with accents (`é`) and every other alphabet are
  not transliterated: they become a hyphen like punctuation (`café` → `caf`). Not taken: a standard (GOST/ISO 9,
  BGN; they need diacritics or `java.text.Normalizer`, which the domain may not use). Undo: edit the table.
- **WR-103, Russian plurals by hand** (`client/src/plural.ts`): the one/few/many rule is written out
  (n % 10, n % 100), not taken from `Intl.PluralRules`, whose availability in the phone runtime (Hermes) is not
  guaranteed. A count above `Number.MAX_SAFE_INTEGER` throws like a fractional one. Undo: replace `plural` with
  `new Intl.PluralRules('ru').select(n)` once the runtime is known to have it.
- **WR-102, a 2xx answer whose body is not JSON** (`client/src/api/http.ts`). The task names 2xx JSON, 2xx empty
  and 204 only; any other 2xx body throws `ApiError` with the answer's status and code `BAD_JSON`, so a screen
  shows one error path. Not taken: returning the raw text (callers would each have to check its type) or `undefined`
  (would hide a broken server). Also: `ApiError`'s message for a network failure includes the reason fetch gave.
- **WR-101, `next` in the fixture items**: each fixture carries `next` written out literally, as
  `ItemStatus.next()` answers today (clean → wash, repair, trip; wash → clean, repair; repair and trip → clean,
  wash), not computed by a client helper, so the status rule is not repeated in client code. If the server rule
  changes, the fixtures only show an old answer; nothing in the client decides from them. Undo: edit the list.
- **WR-104, which builder tab a dress belongs to** (`client/src/tabs.ts`, `TAB_OF_TYPE`): the mockup «Конструктор
  образа» has tabs «Все · Верх · Низ · Верхняя · Обувь · Аксессуары» and no dress tab, so DRESS is shown under
  «Верх»; an unknown type is shown only under «Все». Not taken: a separate «Платья» tab (changes the look, which is
  Aika's) or «Низ» (a dress is usually picked first, as a top is). Undo: change the DRESS line of `TAB_OF_TYPE` (or
  add a tab to `TABS`) and the DRESS test in `client/test/tabs.test.mjs`.
- **WR-106, multi-word garment values** (`docs/cards.md`, «Garment words»): the whole value is looked up first;
  if it is in no table, only its last word is looked up ("ankle boots" → `SHOES`, "denim jumpsuit" → unknown).
  Not taken: the first word deciding (wrong for "dress shoes", "shirt dress") or any word of the value matching
  (two words could read two ways). Ambiguous words (jumpsuit, overalls, set, комбинезон, костюм) stay unknown.
  Undo: the paragraph in `docs/cards.md` before WR-114 implements it; the fixtures are append-only, so a new rule
  needs new fixtures next to `03-ankle-boots`.
- **WR-105, what `cmTextToMm` accepts besides the task's list** (`client/src/units.ts`): the «см» / «cm» suffix is
  taken in any letter case and with or without a space before it («165СМ», «165 cm»); leading zeros are allowed
  («0300» → 3000); a separator needs a digit on both sides («,5» and «165,» are refused). Not taken: case-sensitive
  suffix (refuses what a phone keyboard's auto-capitalisation types) or accepting «,5» (one more shape to explain).
  Undo: change the `CM_TEXT` regex and the matching cases in `client/test/units.test.mjs`.
- AUTO-20261201-11 (decision on #155): a 2xx answer whose body cannot be read in full throws `ApiError` status 0,
  code `NETWORK` (the answer was not received, as with a rejected fetch); a body read in full but not JSON stays
  `BAD_JSON`. The fix ships without its test: the task's only test path is an existing, append-only file; the test
  comes as its own task in a new file. Not taken: a new code (`CUT_OFF`) screens would have to learn. Undo: remove
  the try/catch around `r.text()` in `client/src/api/http.ts`.
- AUTO-20261205-3: AUTO-20261201-11's test came as a separate task (issue #155), re-proposed by the analyst of
  2026-12-05 because the 2026-12-02 summary proposal was merged too late for intake.
- WR-109: `GET /items/%20` (a blank id). The task asks for 404 on URL-encoded ids, but a blank id cannot be an
  `ItemId` (so no `UnknownItem`); chosen: 400 `BAD_REQUEST`, the same answer `GET /items/{id}/history` already gives,
  declared in the contract. An encoded but non-blank id (`white%20shirt`) is a 404 `UNKNOWN_ITEM` as asked. Not taken:
  a 404 built outside `ApiErrors` (a second mapping). Undo: drop the blank check in `ItemController` and its 400.
- WR-108: archiving is allowed in any status (an item on a trip or in the wash can be archived) and keeps the
  status, which comes back on restore. Not taken: archive only clean items — it would block tidying a lost item
  that is still marked "on a trip". Undo: a status check at the top of `InMemoryItemCatalog.archive`.
- WR-107: collection names are unique ignoring case (`Офис` and ` ОФИС ` clash after trimming; lower case by
  `Locale.ROOT`) → `DuplicateCollectionName`; a collection may be renamed to its own name in another case. Name length
  is counted in code points after trimming. Not taken: case-sensitive names (two «офис» in the list read as a bug).
  Undo: `ItemCollection.nameKey`.
- WR-107: adding an item already in a collection, or removing one that is not there, changes nothing and does not
  write to the store (no error). Not taken: an error, which a double tap on the client would show. Undo:
  `CollectionBook.addItem`/`removeItem`.
- WR-107: `CollectionBook.view` skips item ids the catalogue no longer has (archived or gone) but keeps them in the
  stored collection, so an item that comes back reappears. Not taken: pruning the stored ids on view (a read that
  writes). Undo: `CollectionBook.view`. `delete` of an unknown collection throws `UnknownCollection`, like every
  other operation.
- AUTO-20261206-3: `ItemCollection.checkedName` composes a decomposed «й», «Й», «ё», «Ё» («и»/«И» + U+0306,
  «е»/«Е» + U+0308) into the single letter before trimming and counting, so the stored name and `nameKey` carry the
  composed letter: «Мой офис» written either way clashes as `DuplicateCollectionName`, and such a letter counts once
  against `MAX_NAME`. No `java.text` in `domain/` (decision in #391). Not taken: allowing `java.text.Normalizer` in
  `ArchitectureTest` (an existing test, Aika's call); normalising in the controllers (a domain caller that skips
  them would compare raw names). Undo: when Aika allows `java.text.Normalizer` in the ArchUnit rule, replace
  `composeCyrillic` with `Normalizer.normalize(…, Form.NFC)`.
- WR-111: a 405 also sends the `Allow` header with the methods the path takes, and the message names them
  ("/items does not take DELETE (it takes GET)"); a 404 for an unknown path says "there is nothing at <path>".
  `ErrorView` keeps a two-argument constructor so every existing error stays as it was; `fields` is left out of the
  JSON when empty. Undo: `ApiErrors.wrongMethod`, `ApiErrors.noSuchPath`.
- **WR-114, where the garment words live** (`wardrobe.domain.card.RussianWords`): the English and Russian garment
  words of `docs/cards.md` go into the one word table of WR-013 (the task asks not to start a second table), so the
  class now also holds English words; it keeps its name because queued tasks name `RussianWords.java` in their paths.
  The ambiguous words are listed in `RussianWords.AMBIGUOUS` and never read. The last-word rule applies to `type`
  only. Not taken: renaming the class to a neutral name (touches paths of queued tasks), a second table for English
  garment words. Undo: delete the garment block and `AMBIGUOUS`, and `CardParser.type`.
- WR-113: `type`, `colour` and `season` on `GET /items` are read raw from the query and only repeated parameters are
  alternatives: `?type=TOP,DRESS` is a 400 naming `type`, as `?status=CLEAN,IN_WASH` already was (Spring's list
  binding would have split on commas). An empty or blank value is ignored, as an empty `status` is. `q` is limited to
  100 Unicode characters (code points), not bytes, so 100 Cyrillic letters pass. `status` stays a single value; its
  400 now also names `status` in `fields` through a handler inside `ItemsController` (the general advice is
  untouched). Not taken: accepting comma lists (a second syntax nobody asked for). Undo: `ItemsController.names`.
- WR-112: titles for the codes the task does not name — `IMPOSSIBLE_OUTFIT` «Такой образ не собрать»,
  `ITEM_NOT_CLEAN` «Вещь сейчас не чистая», and the client-only `BAD_JSON` (WR-102) «Сервер ответил непонятно»,
  kept out of the contract check with `NETWORK` and `HTTP_*`. `HTTP_<status>` codes get the fallback title (no entry
  per status). `fields` go into `detail` as `<message> (поля: a, b)`. Not taken: a separate `fields` line in the
  result (changes the `{ title, detail }` shape the task fixes). Undo: `client/src/errors.ts`.
- AUTO-20261206-7 (completes the WR-014 doubts bullet): `CardParser.word` skips an enum constant named `UNKNOWN`, so
  `colour: unknown` (any case; same for `pattern`, `fabric`) is not "read" as `UNKNOWN` with no doubt but falls
  through to `RussianWords` and, unread there, gives an `UNREADABLE` doubt with the raw value. `name: unknown` stays
  a name. Not taken: a new `Doubt.Why`, `MISSING`. Undo: drop the skip in `CardParser.word`.
- AUTO-20261206-1: an item named «Orphans» could get the id `orphans`, shadowed by the fixed route `/items/orphans`.
  `Slugs` gets `RESERVED = Set.of("orphans")` and `next` treats every reserved word as taken (first free suffix,
  `orphans-2`). Not taken: renaming the route (contract change) or a check only in `AddItem` (a second place for the
  id rule). Undo: empty `Slugs.RESERVED`. `ReservedIdsContractTest` keeps `RESERVED` in step with `api/openapi.yaml`.
- **AUTO-20261207-8, an error answer to a request whose `Accept` excludes JSON.** Every error body is written as
  `application/json` whatever `Accept` says, and keeps its 4xx status: one `HandlerExceptionResolver`
  (`ApiErrors.JsonErrors`, first in order) presets the response's content type before the `@ExceptionHandler`
  methods run, so Spring skips negotiating against `Accept` (which failed with "Failure in @ExceptionHandler" and a
  500). Covers every `*Errors` advice and Spring's own 4xx (unknown path, bad parameter type), which now carry the
  `Error` body instead of an empty one. Not taken: answering 406 (hides the real error from the client), or a
  `HttpMediaTypeNotAcceptableException` handler (an exception thrown inside an `@ExceptionHandler` is not
  handled again). A 406 for a successful answer the client does not accept is left as it was. `Error` schema
  unchanged.
- **WR-115, `POST /cards/parse` details.** `Doubt.raw` is the domain's string as is: `""` for `MISSING` (the domain
  never gives null; the contract allows null as the task asks). The 10 000-character limit counts code points, as
  JSON Schema's `maxLength` does, so the server and the contract agree on emoji. An empty `answer` is valid (every
  field unknown, seven `MISSING` doubts); a missing or null `answer` is 400. `answer` given as a number is coerced to
  text by Jackson's default, not refused. Not taken: a strict type check on `answer` (a second body-reading rule).
  Undo: `CardsController.parse`.
- **WR-117, editing a card keeps the id and the status** (`wardrobe.domain.card.EditCard`). Ids are stable: a new
  name does not give a new id (other things — wear log, collections, history — point at the id). The status is kept
  as it was without going through `Item.withStatus`, because an edit is not a status change. Completeness is checked
  only by `ConfirmCard` on `CardDraft.of(item)`. The task asked for "setting `UNKNOWN` colour → `IncompleteCard`",
  but `Corrections` treats `UNKNOWN` as "not set" (WR-015), so such an edit keeps the old colour; a refusal happens
  when the stored item already has an `UNKNOWN` field the edit does not fix. Not taken: a second check in `EditCard`
  (one rule, one place) or changing `Corrections` (outside the task). Undo: `EditCard`, `CardDraft.of`.
- WR-116: "at most 3 times" read as three retries after the first attempt (four `add` calls in all, `AddItem.RETRIES`),
  and each retry re-reads the catalogue's active and archived ids as well as keeping the refused ones. Not taken: three
  attempts in all (one race fewer survived for no gain). Undo: `AddItem.RETRIES`.
- WR-119: `GET /collections` needs every collection, but `CollectionBook` (WR-107) has no list and the task's paths
  do not include the domain. `CollectionsController` reads only the ids and their order from the `CollectionStore` port
  and asks `CollectionBook.view` for each, so which items count stays the book's. Not taken: a list in the book (out of
  this task's paths; proposed in `docs/backlog/tech-debt/2026-12-09-WR-119-1.md`); parking (a REST task blocked by a
  one-method gap). Undo: `CollectionsController.collections`.
- WR-119: the seed collections name items of the default catalogue; under the `sample` profile those ids are absent, so
  the three seeds show `count: 0` there (the book skips unknown ids). Not taken: a second seed per profile. Undo:
  `InMemoryCollectionStore.SEED`. `POST /collections` answers the new collection in the `Collection` shape (empty
  `items`), and a bad or missing `name` is a 400 with `fields: ["name"]`; a taken name's 409 also names `name`.
- WR-118: a blank id on `POST /items/{id}/archive` and `POST /archive/{id}/restore` (`%20`) is a 400 `BAD_REQUEST`,
  as on `GET /items/{id}` and `PUT /items/{id}/status`, and the contract lists that 400. Not taken: 404 `UNKNOWN_ITEM`
  (the other id paths already answer 400). Undo: `ArchiveController.itemId`.
- **ADR-0005, the item's cut: small choices.** Sample cuts: only the tops whose cut is plain from what they are
  (three shirts, three T-shirts, the jumper, the knit sweater and the cardigan); blouses, the hoodie, the camisole and
  the sport tops stay `UNKNOWN` and are drawn as before (the shirt). The client reads a missing `cut` as `UNKNOWN`, as
  it reads a missing `next`. `cut` is not in `required` of the contract, like `wearable`. Russian words for the
  cut (`CUT_LABEL`) exist for the label test; no screen shows them yet. Stripes (pattern `STRIPED`): horizontal,
  8 units apart, 3.2 wide in the 100-unit box, clipped to the garment's cloth outline (its first shape), drawn
  under the script's shading and seams at 55 % opacity; ink on light cloth (relative luminance above one half), card
  on dark. The shoes start with a transformed group and stay unstriped. Not taken: stripes inside `garments.py`
  (Aika's script; a pattern is not a cut of the garment), stripes for the doll (it draws a template shirt). Undo:
  `withStripes` and `CUT_GARMENT` in `client/src/ui/garments.ts`.
- AUTO-20261209-13: a collection name is refused when it contains a control character (`Character.isISOControl`)
  or has no visible character — every code point is whitespace, a space separator (no-break space), a format
  character (`Character.FORMAT`: zero-width space, BOM) or a control. Other invisible letters (e.g. U+3164 Hangul
  filler) still pass. The fix ships without its test: the task's only test path is an existing, append-only file;
  the test comes as its own task in a new file (tech-debt note), as for AUTO-20261201-11. Not taken: a Unicode
  "printable" list (bigger rule, easy to get wrong). Undo: the two checks and `invisible` in `ItemCollection.checkedName`.
- AUTO-20261209-3: how does the port get an atomic single-item step without breaking the test fakes that implement
  `ItemCatalog`? `ItemCatalog.update(id, change)` is a default method doing plain `find` + `replace` (not atomic,
  enough for one-thread fakes); `InMemoryItemCatalog` overrides it to run the whole step under its lock. A `change`
  that returns another id is refused with `IllegalArgumentException`, item unchanged. Not taken: an abstract method
  (every fake would need editing, and existing tests are protected); dropping `replace` (public port method other
  callers use). The status history is still recorded after the catalogue step, outside the lock.
  The edited item takes the cut stored at the moment of writing too (`current.cut().keptFor(type)` inside the step).
- AUTO-20261209-15: creating a collection is atomic. `CollectionStore` got a default `insert` that throws
  `DuplicateCollectionName` when the name key is taken (wins when both are) and returns `false` when only the id is;
  `InMemoryCollectionStore` runs it under its lock. Not taken: an abstract method (the domain fake
  `FakeCollectionStore` is a protected existing test file); a new exception for a taken id (the task's paths allow no
  new file, and a boolean is enough for the one caller). `CollectionBook.create` retries with the refused id added
  and, unlike `AddItem`, without a retry limit: each refused id was just inserted by another create, so the loop
  always ends and a fixed limit would only turn heavy but valid contention into a 500.
- WR-121: on `POST /items` a value that is not an exact enum name (`SHIRT`, `summer`) is a 400 `BAD_REQUEST` whose
  `fields` names the keys, checked before completeness; absent, null, blank, empty seasons or `UNKNOWN` count as unknown
  and go to `INCOMPLETE_CARD`. Not taken: reading a wrong word as unknown (it would hide a client bug behind
  `INCOMPLETE_CARD`), or lower-case names (every other path takes exact names only). Undo: `AddItemController.word`.
- WR-121: an unreadable `POST /items` body (not JSON, a value of the wrong JSON type) is answered by
  `AddItemController`'s own handler with an example card, not by `ApiErrors`' status example. Undo: drop
  `AddItemController.unreadable`.
- WR-120: the body of `PUT /collections/{id}` (rename) reuses the schema `CollectionCreateRequest` (`{ name }`)
  rather than a new `CollectionRenameRequest`; the two are the same today. Not taken: a second identical schema
  (duplication). Undo: add the new schema and point the rename at it.
- WR-120: a blank collection or item id in the new paths answers 400 `BAD_REQUEST` (fields `[id]` / `[itemId]`), as
  `GET /collections/{id}` already did; a rename with a null name is checked after the id and before the collection
  exists (400 wins over 404). Undo: change `CollectionsController.collectionId`/`itemId`.
- AUTO-20261209-18: renaming a collection is atomic. `CollectionStore` got a default `rename(id, name)` that finds the
  collection, refuses a name key another collection has (`DuplicateCollectionName`) and saves the renamed one,
  returning empty when the id is gone; `InMemoryCollectionStore` runs it under the lock of `insert`.
  `CollectionBook.rename` keeps its error order (unknown id, then a bad name) and drops `refuseTakenName`. Not taken:
  a port step that takes the already renamed collection (it would write back items read before the lock, losing an
  item added meanwhile); an abstract method (`FakeCollectionStore` is a protected test file). Undo: put
  `refuseTakenName` + `save` back in `CollectionBook.rename`.
- AUTO-20261207-4: a query parameter that is not declared repeatable and arrives more than once is refused with
  400 `BAD_REQUEST`, message `the parameter <name> must be given once`, `fields: [<name>]`, on every endpoint
  (`SingleQueryValues`, an interceptor counting names of the query string only). Not taken: last value wins, first
  value wins (today's accident), making `status` repeatable (a contract change). Undo: delete `SingleQueryValues`.
  `RepeatedQueryApiTest` keeps its repeatable set (`GET /items`: `type`, `colour`, `season`) equal to the contract's
  `type: array` query parameters.
- AUTO-20261207-4 (fix after the closed PR #190): a query name is decoded as strict UTF-8 (percent escapes to bytes,
  `UTF_8.newDecoder()` with `CodingErrorAction.REPORT`; `+` is a space) and skipped when it is not UTF-8, a broken
  escape, or holds a raw non-ASCII character, so `GET /items?%FF=a&%FE=b` answers the percent-encoding 400 of
  `ApiErrors` with no `fields`, not `fields: ["�"]`. Not taken: merging with `URLDecoder` and a `[tech-debt]` bug.
  Undo: go back to `URLDecoder.decode` in `SingleQueryValues`.
- AUTO-20261207-4 (fix round 1 of #227): a name that decodes to the empty string (`?=a&=b`) is skipped like an
  undecodable one, so it keeps the percent-encoding 400 of `ApiErrors` with no `fields` (`Error.fields` items have
  `minLength: 1`). Undo: drop the `isEmpty()` check in `SingleQueryValues.firstRepeated`.
- AUTO-20261210-3: `DuplicateItem` thrown after `AddItem.RETRIES` lost id races is answered 409 with the existing
  `Error` code `DUPLICATE_NAME` (no `fields`: the client sent no id), message saying no free id was found and to send
  the item again (`ApiErrors.duplicateItem`); `api/openapi.yaml` is not changed — the 409 under `POST /items` is known
  and not yet listed in the contract (like the 415). Not taken: a new `Error` code with a 409 entry in the contract
  (protected path, Aika's), 503. Undo: delete the handler.
- AUTO-20261209-2: covered by #203 (AUTO-20261207-9) and UnreadableBodyMessageTest; no change
- AUTO-20261210-2: an archived item (the answer of `POST /items/{id}/archive` and every element of `GET /archive`) is
  sent with `wearable: false` and `next: []`, its `status` kept; `api/openapi.yaml` is not changed (its descriptions of
  `wearable` and `next` already cover this). Not taken: leaving both as for an active item and having the client ignore
  them (a rule in the client); adding a sentence to the contract (protected path). Undo: use `ItemView.of` again in
  `ArchiveController`.
- AUTO-20261210-5: a delete racing an add or remove no longer brings the collection back — already true on `main`:
  AUTO-20261210-4 made `addItem` and `removeItem` one `CollectionStore.update` step under the store lock, which stores
  nothing once the collection is gone. Checked locally with a throwaway race test (4 threads adding/removing, one
  deleting, 500 rounds): green on `main`, red with the old find-then-save. This PR only says so in the Javadoc of
  `CollectionStore.update`, `CollectionBook.addItem` and `InMemoryCollectionStore.update`. The test ships as its own
  task in a new file (tech-debt note): the task's only test path, `CollectionItemsConcurrencyTest`, is an existing,
  append-only file — as for AUTO-20261201-11 and AUTO-20261209-13. Not taken: parking (the fix is done; only the
  test is missing). Undo: the Javadoc sentences.
- **WR-128, weather display defaults**: until a weather source exists, a person taps one of five presets
  (`WEATHER_PRESETS` in `client/src/weather.ts`): «мороз» −10° with snow, «холодно» 0°, «прохладно» 8°, «тепло» 18°,
  «жарко» 28°; rain and snow are toggles of their own; the default is «прохладно»; the city is `CITY = 'Алматы'`.
  These are display defaults, Aika's to change — what the weather asks of clothes stays the server's (WR-041). Undo:
  the constants in `weather.ts`.
- **WR-128, no weather word for «cloudy»**: the mockup's builder strip says «облачно», but the contract's `Weather`
  has only `rain` and `snow`, so the word is «без осадков» when neither is set (as the task asks). Not taken: a
  cloudiness flag (a contract change). Undo: `weatherWord`.
- **WR-128, `Pressable` in WeatherStrip**: the task asks for `Pressable` when `onPress` is given, so the strip uses it,
  unlike `Button` and `Chip`, which press through `pressProps` (WR-028). Not taken: `pressProps` (against the task's
  text). Undo: swap `Pressable` for `<View {...pressProps(onPress, label)}>` in `WeatherStrip.tsx`.
- **WR-128, the screenshot**: `npm run screenshot -- WR-128 --route '/#/sheet'` shoots only the first screen of the
  catalogue, where the new entry (last in `SHEET`) is not seen; `WR-128.png` is the catalogue entry's own shot from
  `npm run look -- shoot after` instead. Undo: rerun the screenshot command.
- WR-124: how strictly the client reads a collection. It refuses what the contract cannot send (`count` not a whole
  number from 0 up, `preview` longer than 4 or longer than `count`, a blank `id` or `name`), but does not check the
  name's 1–40 length: that is the server's name rule (`ItemCollection.checkedName`) and one rule lives in one place.
  A `preview` shorter than `min(count, 4)` is accepted and drawn as it is (the count text is still the server's).
  Not taken: also checking `preview.length == min(count, 4)` (would blank the whole list over a cosmetic gap).
  Undo: one line each in `parseCollectionSummary` (`client/src/collections.ts`).
- WR-123: a doubt whose `raw` is `null` (the contract allows it) is worded with empty quotes («не разобрать: „“»);
  a seasons value is the Russian season words joined by ", " in the order the server sent them; a doubt the server
  sends for a key that still has a value is shown next to that value, not used to blank it. Not taken: a separate
  sentence for a null `raw` (a fourth wording nobody asked for); hiding the value (a rule in the client). Undo:
  `DOUBT_TEXT` and `valueOf` in `client/src/cardDraft.ts`.
- AUTO-20261209-17: edge trimming of a collection name keeps the Unicode prepended concatenation marks (U+0600–0605,
  U+06DD, U+070F, U+0890–0891, U+08E2, U+110BD, U+110CD) as it keeps emoji tags: they are FORMAT but visible signs
  before digits, so `checkedName("؀123")` comes back unchanged and «۝12» does not clash with «12» (decision on
  closed PR #223, after review round 4). Not taken: merging without it (a regression against `main`); an allow-list
  of named invisible characters (cleaner, but a larger rewrite of the rule). Undo: remove
  `prependedConcatenationMark` from `ItemCollection.trimmable()`; if another visible FORMAT range turns up, replace
  the rule with the allow-list.
- AUTO-20261210-12: an id that is in the archive keeps 404 `UNKNOWN_ITEM` and only its message changes to
  `item <id> is in the archive; restore it first` (`ApiErrors.unknownItem`, from `ItemCatalog.archived()`); an id
  that is nowhere keeps `no item with id <id>`. Not taken: a new error code or a 409 (the contract's enum and the
  client's titles would have to change). A catalogue that cannot change (its `archived()` refuses) counts as having
  no archive. Undo: remove the archive check in `ApiErrors.unknownItem`.
- AUTO-20261210-10: only `POST /items` refuses undeclared keys, with 400 `BAD_REQUEST` naming them in `fields`
  (message `"<key>: not a key of the card (name, type, colour, pattern, fabric, seasons, formality)"`). Not taken:
  keep ignoring them (the contract says the body has no other keys), switching `FAIL_ON_UNKNOWN_PROPERTIES` on for
  every request body (wider: the avatar and outfit bodies the client builds would need checking first), adding `cut`
  to `NewItem` (a contract change, `api/**`, Aika's). How: `@JsonIgnoreProperties(ignoreUnknown = false)` does not
  make Jackson 3 fail (it can only force ignoring), so `NewItem` collects undeclared keys through a `@JsonAnySetter`
  method into a `LinkedHashMap` (order of the body) and the controller refuses them before the card reaches the
  domain. `NewItem` is a class, not a record: a record component holding those keys was itself bound as a JSON key
  (`"others"`) and let it through (review round 1). Undo: turn `NewItem` back into a record of the seven fields,
  remove the check in `add` and the `UnknownKeys` handler.
- WR-129: the task's `expect` says «the label splitting is tested», but its description asks only for tests of
  `numberText`, which splits a count into groups of three («1 234»). Read it as that grouping: the label is
  wrapped by the text layout (`numberOfLines={2}`), not split in code, so there is nothing else to test. Not
  taken: a helper that splits the label into two lines like the mockup's `<br>` — a second rule for line breaks
  the layout already makes. Undo: add such a helper to `client/src/ui/statTile.ts` with its test.
- WR-129: the StatTile number is `lg`, weight 800, as the mockup's `.stat b` (DESIGN.md names body weights
  400/600/700; `WhyItFits` already uses 800 for its mark). Undo: change `fontWeight` in `StatTile.tsx` to '700'.
- WR-130: the selected tab's underline is 2.5 px (`UNDERLINE` in `client/src/ui/CategoryTabs.tsx`), as the task and
  the mockup's `.tabs .on` say; the token block has no such width. It is the tab's own bottom border, drawn above
  the row's `rule` hairline, as the mockup's inset shadow is. Not taken: a new token (DESIGN.md is Aika's). Undo:
  the constant.
- WR-130: the optional count after a tab title is `xs`, weight 600, in the title's colour (the mockups show no
  count on these tabs; «small» in the task). Undo: the `count` style in `CategoryTabs.tsx`.
- WR-130, the screenshot: as for WR-128, `npm run screenshot -- WR-130 --route '/#/sheet'` shoots only the top of
  the catalogue, where the new entry (last in `SHEET`) is not seen; `WR-130.png` is the entry's own shot from
  `npm run look -- shoot after`. Undo: rerun the screenshot command.
- WR-132: «break at the space nearest the middle» alone gives «Сборы в / поездку» and «Сейчас в / стирке», not the
  mockup's «Сборы / в поездку», «Сейчас / в стирке». `splitLabel` therefore never breaks right after a one-letter
  word (Russian typography keeps «в», «с», «и» with the next word) unless every space is such; among the rest the
  nearest to the middle wins, the earlier one on a tie. All four mockup labels then break as drawn. Not taken: the
  bare middle rule with explicit `\n` in every label (each screen would carry the typography). Undo: drop the
  `hanging` preference in `client/src/ui/helperTile.ts`.
- WR-132: an empty or blank tile label throws (a bug in the caller, like a negative counter). The counter pill sits
  10 from the top (`sm` + `xxs`) and `md` from the right, as the mockup's `.count` (top 10 px, right 12 px). The
  icon 30, the min height 88 and the label line height (1.2 × `sm`) are named constants in `HelperTile.tsx`; the
  token block has no such sizes. The press uses `pressProps` as `Chip` does; its spoken label is the label in one
  line plus «, 3» when counted. Undo: the constants / the throw in `helperTile.ts`.
- WR-132, the screenshot: as for WR-128 and WR-130, `WR-132.png` is the catalogue entry's own shot from
  `npm run look -- shoot after` (the plain screenshot shows only the top of the catalogue). Undo: rerun the
  screenshot command.
- WR-131: `NewCard` has no default `minHeight`; it is as tall as its «+» and label unless a screen passes one (the
  mockup's 190 px is the height of the collection cards beside it, which belongs to the wardrobe screen). The card
  has an `sm` inner padding so the label does not touch the dashed border when it wraps (the mockup's `.newc` has
  none, being always 190 px high). Not taken: a 190 default (a screen size inside a component). Undo: a default in
  the props of `client/src/ui/NewCard.tsx`, and drop `padding` there.
- WR-131, the screenshot: as WR-128, `WR-131.png` is the catalogue entry's shot from `npm run look -- shoot after`
  (`component-newcard.png`), since `npm run screenshot -- WR-131 --route '/#/sheet'` shoots only the top of the
  catalogue. Undo: rerun the screenshot command.
- WR-133, the accent type: WR-132 (`HelperTile`) is not merged, so `AccentColour` (the five accent tokens:
  terracotta, sage, mustard, dusty-blue, plum) is declared and exported in `RoundAction.tsx` for HelperTile to import.
  Undo: move the type to HelperTile and import it here.
- WR-133, the screenshot: as WR-131, `WR-133.png` is `component-roundaction.png` from `npm run look -- shoot after`,
  since `npm run screenshot -- WR-133 --route '/#/sheet'` shoots only the top of the catalogue.
- WR-132, merged after WR-133: `HelperAccent` is now an alias of RoundAction's `AccentColour` (one list of the five
  accent tokens, as WR-133 meant). Undo: declare the union in `HelperTile.tsx` again.
- AUTO-20261211-3: a `null` element of `seasons` on `POST /items` is a 400 `BAD_REQUEST` with `fields: ["seasons"]`
  (not dropped; a value the person sent is never lost, intent 01 invariant 5). Not taken: keep dropping it; also
  refusing a season named twice as `ShouldBuyController` does (a set collapses it harmlessly; wider change).
  Undo: remove the null check in `AddItemController.corrections`.
- WR-134: the task moves the move-words table (`MOVE_LABEL`) from `client/src/items.ts` to
  `client/src/ui/statusSwitch.ts`, but `items.ts` is outside the task's paths. Kept one table: `statusSwitch.ts`
  re-exports `MOVE_LABEL` of `items.ts`, and `ItemDetails.tsx` imports it from `statusSwitch.ts`. Not taken: a
  second copy in `statusSwitch.ts` (two tables). Undo / finish: move the declaration into `statusSwitch.ts` and
  drop it from `items.ts` in a task whose paths include it (tech-debt note `2026-12-11-WR-134-1.md`).
- WR-134: the icon is 20 × 20 and an off cell is at opacity .38 (`ICON`, `OFF_OPACITY` in
  `client/src/ui/StatusSwitch.tsx`), as the mockup's `.sw`; the token block has neither. Cells are `chip` radius,
  as the mockup. `ItemDetails` keeps its move buttons (the task changes only its import). Undo: the constants.
- WR-134, the screenshot: as WR-128, `WR-134.png` is the catalogue entry's shot from `npm run look -- shoot after`
  (`component-statusswitch.png`), since `npm run screenshot -- WR-134 --route '/#/sheet'` shoots only the top of
  the catalogue. Undo: rerun the screenshot command.
- WR-136, flat-lay zones: the zones are shares of the canvas (centre) and of its height (side), taken from the home
  mockup's 340 × 182 sheet but moved where the task puts them (the mockup has the trousers upper right; the task says
  BOTTOM lower middle). Layers from the back: outerwear, bottom, dress, top, shoes, accessory, unknown — a top lies
  over the trousers as in a flat lay. A second item of one type steps aside by 30 % of its side (right, then left,
  then further right), clamped inside. Not taken: a fixed pixel offset (does not scale with the canvas). Undo: the
  `ZONES` table in `client/src/ui/flatLay.ts`.
- WR-136, a canvas not yet measured (width or height 0, or not a number) lays out nothing (`[]`) instead of throwing:
  `onLayout` reports the width only after the first render. Undo: one `if` in `flatLay`.
- WR-136, the screenshot: as WR-128 and WR-134, `WR-136.png` is the catalogue entry's shot from
  `npm run look -- shoot after` (`component-outfitcanvas.png`); the route screenshot shows only the top of the
  catalogue. Undo: rerun the screenshot command.
- WR-135, where «+» leads: `routeOfPlace('add')` → `{ name: 'builder' }` (a new outfit), since there is no
  add-an-item screen yet; until `builder` is registered it opens the default route. Not taken: an add-an-item route
  (no screen), a menu of both (a component DESIGN.md lacks). Undo: change one line in `client/src/ui/bottomNav.ts`.
- WR-135, the bar's place: App wraps `Screen` and `BottomNav` in a `paper` View, the bar under the screen at full
  width (outside Screen's padding); the round «+» is announced as «Добавить» to screen readers (the mockup has no
  word for it). The mockup's 84 px height and rounded phone corners are not copied: the bar is `sm` on top and `lg`
  below its words. Undo: App.tsx and BottomNav.tsx only.
- WR-135, the screenshot: as WR-131/WR-133, `WR-135.png` is `component-bottomnav.png` of `npm run look -- shoot after`.
- WR-137, CalendarMonth's today ring: the mockup's `inset 0 0 0 2px terracotta` with the 2 px as `space.xxs` (there is
  no line token of 2); like the mockup, the ring replaces the card shadow on that day. Not taken: a new token (design
  is Aika's). Undo: one style in CalendarMonth.tsx.
- WR-137, which days answer `onDay`: only days of the month; neighbour-month days are not pressable (they show no
  thumb). Not taken: every cell pressable (a press would open a day the month does not show). Undo: one condition.
- WR-137, the screenshot: as WR-135/WR-136, `WR-137.png` is `component-calendarmonth.png` of
  `npm run look -- shoot after` (the route shot of `#/sheet` shows only its top).
- WR-140, a title for `CheckName` `PAIRS`: the task lists ten titles for eleven names and none for `PAIRS`;
  «Пары» (the check looks at pairs of items). Undo: one entry of `CHECK_TITLE` in `client/src/checks.ts`.
- WR-140, the example «3 вещи в стирке» for a `PREFILTER`/`NOT_CLEAN` rejection: the server's `NOT_CLEAN` covers
  wash, repair and trip alike, so the line says «3 вещи — в стирке, в ремонте или в поездке» instead of naming one
  status it cannot know (never guess). Rejection lines are «count — reason» so a verb never has to agree with the
  count. Not taken: «в стирке» (wrong for an item in repair). Undo: `PREFILTER_TEXT` in `checks.ts`.
- WR-140, item names in check lines: `checkText(line, itemsById?)` takes the items map like `whyText` (the line has
  ids only) and adds «: name, name» after the templates about particular items (✗ outcomes), never after ✓ ones.
- WR-140, unknown enum values in an answer: an unknown `CheckName`, `CheckCode`, `missing` type, `OutfitProblem`
  code or `ScoreLine` criterion throws (a body the contract does not allow); a `WhyLine.code` is read as any string,
  because `whyText` (WR-030) already words an unknown code with the server's reason. Not taken: tolerating unknown
  check codes (a `Rejection` has no reason to fall back to).
- WR-140, the weather in a query: with `weather` given, `celsius`, `rain` and `snow` are all sent (`rain=false`
  included); without it none of them. Not taken: dropping `false` flags (the server's default is the same).
- WR-140, an empty result the server gives no reason for (no `missing`, no `rejections`): one line «ни один образ не
  подошёл (проверено: N образов)», so the empty answer is never an empty list.
- AUTO-20261212-1: a collection name that contains a lone (unpaired) UTF-16 surrogate anywhere is refused with
  `IllegalArgumentException` (the REST layer turns it into 400). Not taken: replacing lone surrogates with U+FFFD and
  accepting the name (silently changes what was sent), leaving it as is. Undo: remove the one check in `checkedName`.
- WR-139, the screenshot: as WR-131/WR-133/WR-135, `WR-139.png` is `component-itemstrip.png` of
  `npm run look -- shoot after` (the strip is the last catalogue entry, below the fold of `npm run screenshot`).
- WR-139, the selected thumb: the `ink` outline is an outer 1.5 px ring (`boxShadow`) around the thumb, the width of
  Chip's selected outline; options not taken: a border (shifts the drawing), the inset ring (hidden under the card).
  Faded entries are pressable and their accessibility label is «name, status word». Undo: ItemStrip.tsx only.
- WR-138, the cells: a collage cell holds the `ClothingDrawing` (70% of the cell) on flat `paper`, not an `ItemThumb`:
  the square `ItemThumb` is a `card`-coloured card with a shadow, the mockup's `.coll .g div` is flat `paper` with an
  `svg` at 70%. The cell side is measured from the grid (`onLayout`), so the card follows its column width. Not taken:
  an `ItemThumb` inside each cell (a card in a card) or a new `ItemThumb` look (DESIGN.md is Aika's). Undo:
  CollectionCard.tsx only.
- WR-138, the screenshot: as WR-135, `WR-138.png` is `component-collectioncard.png` of `npm run look -- shoot after`
  (the task's `npm run screenshot -- WR-138 --route '/#/sheet'` shoots only the top of the sheet, without the card).
  The mockup's skirt is drawn as trousers: the contract has no skirt cut and a BOTTOM's drawing is `trousers`.
- WR-138, the collage's cell plan (review round 1): `collageCells(card)` (4 cells: item, «+N» or empty) is a pure
  function exported from `CollectionCard.tsx` itself, between `collage-cells` markers, not a new
  `src/ui/collectionCard.ts` as the reviewer suggested: a new file is outside the task's `paths`, and the merge gate
  refuses it. Node cannot import .tsx, so `collection-card.test.mjs` cuts that block out, transpiles it with
  `typescript` and runs it. Cheap to undo: moving the function to its own `.ts` file is a later task.
- WR-142, the home screen's defaults: the occasion asked for until one is tapped is `defaultOccasion(today)` —
  OFFICE Monday–Friday, WEEKEND Saturday–Sunday (`client/src/home.ts`); a display default, not a wardrobe rule (the
  server still judges the outfit). The weather starts at `DEFAULT_PRESET` without rain; tapping a preset sets its
  temperature and its snow, keeps rain; «дождь» and «снег» toggle on their own. Not taken: remembering the last
  choice (needs storage) or asking EVENING/SPORT by the hour (a guess). Cheap to undo: one function, one state line.
- WR-141, `perWearText` when the price is unknown **and** the item was never worn: «цена не указана» wins over
  «ещё не носили» — the missing price is the thing Aika can fix. Cheap to undo: swap two lines in
  `client/src/wearText.ts`.
- WR-141, the space before «₸» (and nothing else) is a no-break space U+00A0, so the sign never wraps alone onto a
  new line; the digit groups stay U+202F (`numberText`), and «5 раз», «12 дней назад» keep a plain space like
  `countText` of WR-103. Alternative not taken: U+202F before «₸» too (typographically tighter, but differs from the
  plain spaces of the other texts). Cheap to undo: one constant.
- WR-141, the wear client does not check the dates it sends: they go to the server unchanged as the task says, and
  a wrong one comes back as `ApiError` 400 `BAD_REQUEST`. Only the answer's dates are checked (`YYYY-MM-DD`).
- WR-144, saving an outfit = recording it as worn today: «Сохранить» in the builder calls `POST /wear` (`logWear`)
  with the chosen ids and no `on`, so «today» is the server's today, then opens `calendar`. There is no stored
  "outfit" of its own. Not taken: a saved-outfits store (a new contract and storage format — costly). Reversible:
  `save` in `client/src/screens/Builder.tsx`.
- WR-144, the builder's reasons are two `WhyItFits` lists one under the other (the `why` lines, then the ✗ checks),
  not one: `WhyItFits` keys its lines by title, and a `why` line and a check can share one («Сезон»), which in one
  list would be a duplicate React key. Undo: one list once `WhyItFits` keys by index (tech-debt
  `2026-12-12-WR-144-1.md`).
  Undone by AUTO-20261212-10: `WhyItFits` keys its lines by position, and the builder passes `[...why, ...failed]` to
  one `WhyItFits`.
- WR-144, an item id in the route that the wardrobe does not have is dropped (nothing chosen at the start), not sent
  to the server. While a fit request is out, the old reasons are cleared, so stale reasons about removed items are
  never shown. Saving with nothing chosen is sent as is: an empty outfit is the server's 400, shown with its message
  (the client refuses nothing). Undo: `startChosen` in `client/src/builder.ts`, `save` in `Builder.tsx`.
- WR-144, the screenshot: `npm run screenshot -- WR-144 --route '/#/builder/white-shirt'` shoots as soon as the
  screen is there, before the fit answer arrives, so the reasons were missing; the committed `WR-144.png` is the same
  route at 390 × 844, scale 2, shot by Playwright after «Строгость» appeared. The «‹ Назад» quiet `Button` stays as
  WR-126 decided; `ScreenTitle` at its own size wraps «Новый образ» onto two lines in the header row (the mockup
  draws it smaller) — Aika's look to judge.
- WR-143, the status dot of a chip: `Chip` takes only a label and a count, so each status chip of «Где вещи сейчас»
  is a `StatusDot` (no word) followed by the `Chip`, side by side in one row; the mockup draws the dot inside the
  pill. Not taken: a dot inside `Chip` (another look of a DESIGN.md component — Aika's; proposed in
  `docs/backlog/tech-debt/2026-12-12-WR-143-1.md`), chips without the dot (the task asks for the status colour).
  Undo: drop the `StatusDot` beside the chip in `client/src/screens/Wardrobe.tsx`.
- WR-143, the «Все» chip is drawn selected, as in the mockup: the wardrobe screen has no filter of its own, and «Все»
  opens the whole list. The mockup's «изменить» link beside «Подборки» is left out: no screen edits collections yet.
- WR-143, the collections grid measures its width (`onLayout`) and gives each cell half of it less the gap, in
  points: with a `48%` width the 2×2 collage of `CollectionCard` (which measures its own grid) wrapped into one column
  on the web. `statusChips` takes the keys, order and words from `filterChips([])` of `filter.ts`, so they stay in
  one place.
- WR-145, which item of a day's outfit the calendar shows: the **last** event logged that day, and of it the first
  DRESS, else the first TOP, else the first item (`dayThumbs` in `client/src/calendarScreen.ts`). A display choice:
  the dress or top says most about an outfit at 28 px. Not taken: the first event of the day (a later change of
  clothes would be hidden), every item (a cell has room for one drawing). Ids the catalogue lacks are skipped.
- WR-145, a route param that is not a real `YYYY-MM` shows this month by the device clock (as no param does), rather
  than an error; «‹ ›» beside the year are plain text arrows in the mockup's `.weather` style next to `ScreenTitle`
  (it has no slot on the right), not a new component. «1 образ записан», «3 образа записано», «14 образов записано»:
  the verb agrees only with 1 (21, 31 …).
- WR-146, «в стирке с 1 декабря»: `StatusBadge` takes only a status and shows its word, and this task may not change
  it; the card shows the badge and «с 1 декабря» (`sinceText`) beside it in `xs` bold `ink-soft`, and the pair's
  accessibility label is the whole `badgeText`. Not taken: a second badge drawn in the screen (a new look of a
  DESIGN.md component). A tech-debt note proposes a `label` on `StatusBadge`.
- WR-146, the card loads its extras (history, matches, the pair checks) in `ItemDetails` itself, keyed by the item's id
  and status, because the route screen `ItemScreen.tsx` is outside the task's paths; a move still goes through
  `ItemScreen` (`changeStatus`, then the moved item comes back and the extras reload). If they fail, the card shows no
  «since» and no «С чем носить» rather than a guess. `getItem` is added to `api/items.ts` (WR-125's shape) but the
  route screen still finds the item in `GET /items`.
- WR-146, «все N» calls an optional `onOpenBuilder` of `ItemDetails`; `ItemScreen` does not pass it yet (outside the
  paths, and no `builder` route exists), so the link does nothing for now — a tech-debt note records it.
- WR-146, the chips start with a capital letter as in the mockup («Низ», «Джинса»), from the lower-case labels of
  `labels.ts`; a partner line's bold title is the partner's name (the mockup), its text the `whyText` of the chosen
  verdict line. The mockup's small drawing in each partner line is left out: `WhyItFits` has no place for it.
- AUTO-20261212-5, the item card's ✓ partner: the card walks `matches.goes` in order and checks at most the first five
  partners one by one with `checkOutfit([item.id, partner.id])`; the first whose verdict has no problem with code
  `TWO_OF_A_KIND` or `DRESS_WITH_SEPARATES` gives the ✓ line (its COLOUR line, as before); none → no ✓ line.
  `/matches` stays pair-only and «все N» still counts its `goes`. Not taken: filtering `/matches` on the server
  (breaks a pinned test and the contract text «both lists hold the CLEAN items»), the client deciding slots from
  `type` (a rule re-implemented on the client), `GET /items/{id}/outfits` (409 for an item that is not clean).
  Undo: take `matches.goes[0]` again (`goesLine` in `client/src/api/itemCard.ts`).
- WR-149: `Button` has no disabled state, so «Проверить» before the candidate is complete is drawn `quiet` and its
  press does nothing; once every field is chosen it turns `primary`. Not taken: hiding the button (she would not see
  what she is filling in for), a new disabled look (a design change, Aika's). Undo: `kind` in `ShouldBuy.tsx`.
- WR-149: the gap of a FILLS_GAP reason is named by `TYPE_LABEL` of the gap's `slot` (the contract's `Gap` has a
  `slot`, whose values are the item types); a FILLS_GAP with no n-th gap in `fills` shows the server's own text, not
  a guess. Reason lines are plain text lines with dashed rules: `WhyItFits` needs a rule name and ✓/✗ per line, which
  a buy reason does not have. The verdict card is shown below the chips; the route has no link-in for a prefilled
  candidate. Undo: `reasonText` in `client/src/buy.ts`.
- WR-148: the trip screen's temperature chips are display presets, not a rule (what to pack is the server's
  `PackTrip`): «мороз» −15…−5, «холодно» −5…5, «прохладно» 5…15, «тепло» 15…25, «жара» 25…35 °C, sent as `minTemp` /
  `maxTemp` (`TRIP_TEMPS` in `client/src/trip.ts`). Chosen before the first tap: 5 days, «тепло», no laundry
  (`DEFAULT_DAYS`, `DEFAULT_TEMP` in `client/src/screens/Trip.tsx`). Shortages are `ink-soft` text lines
  («Обувь: нужно 2, нашлось 1»), not `WhyItFits`: its lines need a rule name and a reason, not a plain line. Not taken:
  a free number field (the task asks for chips only), the server's English `message` on screen (not Russian).
  Undo: change the table or the two constants.
- WR-147, the periods end today by the device clock (as the calendar) and include it: «30 дней» is today and the 29
  days before it, «90 дней» today and the 89 before; «всё время» sends no `from`. Alternative not taken: today and 30
  whole days before it (31 days). Cheap to undo: `periodRange` in `client/src/wearScreen.ts`.
- WR-147, the period chip is the screen's own state, not a route parameter: changing it does not add a step to «‹».
  The subtitle of «всё время» is «за всё время по 12 декабря». An empty section («Давно не надевала», «Чаще всего»,
  «Цена за носку» with no rows at all) shows a soft «—» so the screen is never blank; a priced cost row whose item the
  catalogue does not know shows its id. Cheap to undo: `client/src/screens/WearStats.tsx`.
- WR-157: how «у тебя уже есть N похожих» reaches the client after adding an item. Chosen: a new read-only
  `GET /items/{id}/similar` → `{known, count, items}` that the client calls right after `POST /items`. Not taken: a
  field in the `POST /items` 201 body — that body is validated against `Item` (`additionalProperties: false`) by
  WR-121's `AddItemApiTest`, and existing tests are never changed. «Similar» is `Similar.to` (WR-068) over the other
  items of the catalogue (archived ones are not owned); an item with an unknown colour, pattern or fabric answers
  `known: false, count: 0`. Cheap to undo: `SimilarController`, `OwnedLike`.
- WR-151: the task and the mockup sheet's `.field` differ in two small things; the task's wording was taken. The
  label is `xs` bold (the sheet: `sm`, 600) and the multiline text is `md` like the one-line field (the sheet: `sm`,
  `min-height` 64 px — the task asks for at least six lines). The `rule` outline is an inset 1.5 px shadow, as Button
  and Chip draw theirs. The length note is `xs` in `ink-faint` (neither the table nor the sheet shows it). Cheap to
  undo: `client/src/ui/TextField.tsx`.
- AUTO-20261212-14: the calendar shows only months whose grid `monthGrid` can draw — `calendarMonth` in
  `client/src/calendarScreen.ts` asks the grid (try/catch on its `RangeError`) instead of repeating its year range, so
  the range has one judge; `#/calendar/9999-12` falls back to this month like any bad param. At the edge «‹» or «›» is
  not drawn (`calendarNeighbour` is `null`); its box stays, transparent, so the year does not move. `dates.ts` is
  unchanged. The fix ships without its test: the task's only test path is an existing, append-only file (as for
  AUTO-20261201-11); checked locally with a throwaway test, and the test comes as its own task (tech-debt note). Not
  taken: a greyed, unpressable arrow (a look DESIGN.md does not have). Undo: `calendarMonth`/`calendarNeighbour` and
  `MonthArrow` in `client/src/screens/Calendar.tsx`.
- AUTO-20261212-10: ships its code change (`WhyItFits` keyed by position, one list in the builder) without a test
  of its own, per the decision on PR #274; the pinning test (`client/test/why-it-fits.test.mjs`) is a separate task
  that depends on this one. Not taken: widening this task's `paths` (the queue is protected). Undo: revert this
  task's PR.
- AUTO-20261213-1: AUTO-20261212-10 changes only `client/src/ui/WhyItFits.tsx` and `client/src/screens/Builder.tsx`;
  its pinning test is this task (`client/test/why-it-fits.test.mjs`: distinct keys for two «Сезон» lines, and one
  `WhyItFits` in the builder with the `why` lines then the failed checks). Not taken: widening AUTO-20261212-10's
  `paths` (`QUEUE.md` is protected), merging it untested, dropping the fix. Undo: revert AUTO-20261212-10 and delete
  `client/test/why-it-fits.test.mjs`.
- WR-150: the measurements and fit notes beside the doll already exist (WR-027, `client/src/avatar/outfit.ts`), so
  per the decision on issue #282 no `ui/MeasureRow.tsx`, `ui/FitNote.tsx` or `ui/fitNotes.ts` is made and
  `screens/Avatar.tsx` and `Sheet.tsx` stay as they are; only `client/test/fit-notes.test.mjs` pins the existing code
  (every contract `FitNote.kind` has Russian text, centimetres only from `mmToCmText`). Wordings stay WR-027's
  («в груди свободно», «по длине коротко»); no `diffText` («на 2 см»): the contract's `FitNote` has no difference.
  The screenshot is of `#/me` (the avatar screen's route; the issue said `#/avatar`, which is not a route). Not
  taken: moving the components to `client/src/ui/`, the task's wordings. Undo: queue the move or the wording change.
- WR-161: the list's count line reuses `subtitle` of `client/src/wardrobe.ts` (the wardrobe screen's «N вещей · без
  ограничений»), not a second helper, and counts every item whatever chip is chosen (as the mockup's «64 вещи»). The
  row thumb size (48) moved to `itemListView.ts` as `ROW_THUMB`, so `ItemList.tsx` holds no pixel number. The
  no-bare-number check of `item-list-view.test.mjs` allows the key `flex` (`flex: 1` is a layout ratio, not a pixel
  size). Not taken: counting only the filtered rows (the title would change with every chip). Undo: pass the
  filtered rows to `countLine`.
- WR-156 (doll try-on tabs): `choose(chosen, item, items)` takes the items as a third argument, so it knows the tab
  of each chosen id (the task wrote `choose(chosen, item)`). Ids in no doll tab (a route that named shoes) stay after
  the tabbed ones; a tap on a tab cannot touch them. A 409 keeps the new choice highlighted in the strip and the last
  good drawing and fit notes, with the server's message in `ink-soft` under the tabs, so the next tap can fix it.
  An answer to an earlier tap that arrives after a later tap is dropped. WR-027 sends no sizes, so every row now
  reads «размер не указан» (not ok) instead of «замечаний нет (размер не указан)» (ok); `fitRows` is unchanged and
  `sizedFitRows` (tryOn.ts) applies it, keeping server notes when there are any. The first tab shown is «Верх».
  Not taken: reverting the choice on 409 (the strip would hide what was refused); a new `choose` signature with
  items in place of ids. Undo: edit `client/src/avatar/tryOn.ts` and `Avatar.tsx`.
- WR-153: what the «Название» field shows for 409 `DUPLICATE_NAME` / 400 `BAD_REQUEST` — the `errors.ts` title, a
  colon, then the server's reason (as `failureText` of `builder.ts` words errors), since «Сервер не понял запрос»
  alone does not say what is wrong with a name. Not taken: the title alone (no reason), the server text alone (not
  Russian). `trimmedName` touches only the plain space U+0020; other whitespace (no-break spaces, tabs) is left for
  the server to judge (`ItemCollection.checkedName`). No `maxLength` on the field: the 40-character limit is the
  server's rule. Back from `collection-new` reloads the collections because `App` keys each screen by route name
  (the wardrobe mounts again), so `Wardrobe.tsx` needed no focus reload. Undo: `client/src/newCollection.ts`.
- WR-153 (fix round 1): a create whose reply lands after `collection-new` is gone (the user tapped «‹ Назад» and
  moved on) is dropped — no `back()`, no state set — via a `useRef` alive flag cleared on unmount and `whileAlive`
  of `newCollection.ts`; otherwise the late `back()` pops whatever route is on top now. Not taken: disabling «‹ Назад»
  while saving (Button has no disabled look in DESIGN.md). The collection is still created on the server and shows
  on the wardrobe's next load. Undo: drop `whileAlive` from `NewCollection.tsx`.
- WR-153 (fix round 2): a successful create leaves with `reset({name: 'wardrobe'})` (`leaveAfterCreate` of
  `newCollection.ts`) instead of `back()`: after a reload or a link on `#/collection-new` the history is that route
  alone, `back()` does nothing at the root and the form stayed frozen after the collection was made. The screen is
  opened only from the wardrobe's NewCard, so from there both end at `[wardrobe]`. Not taken: resetting `saving` and
  staying on the form with a «made» note (needs a look not in DESIGN.md, and a second tap would then get 409).
  «‹ Назад» at the root still does nothing, like on every other screen. Undo: `leaveAfterCreate` back to `back()`.
- AUTO-20261213-5: the screen stores each plan together with the choice it was asked with (`{days, tempKey,
  laundry}`) and renders the plan block, its shortages and «Взять в поездку» only while that choice equals the chips on
  screen; a late answer is stored with its own choice, so it can never appear under other chips. Not taken: clearing the
  plan on every chip tap (flipping back would lose a good plan and cost another call), a title «план на 5 дней, тепло»
  over the plan (a new line of look, Aika's), `latestOnly` tickets (they drop a correct answer when she flips back).
  Undo: render `plan` unconditionally again.
- **AUTO-20261126-2, sheet entries already there**: `ItemThumb`, `ClothingDrawing` and `PaperDoll` were already on
  `SHEET` (added since WR-033) but not as the task describes, so the existing entries are adjusted instead of
  appended again (two entries of one name would collide on their testID): one square thumb (the first), every
  `GARMENT_KINDS` kind in its own item colour (from `COLOUR_LABEL`, UNKNOWN left out), and the doll bare and dressed in
  WHITE / NAVY at height 260. Not taken: a second set of entries under new names (duplicates on the sheet and in the
  look shots). Undo: revert this change to `client/src/screens/Sheet.tsx`.
- AUTO-20261213-7 — `POST /outfits/fit` refuses a body key the contract does not name (`FitRequest` and `Weather`
  have `additionalProperties: false`): 400 `BAD_REQUEST`, message `<key>: not a field of this request; the fields are
  items, occasion, weather` (inside the weather: `weather.<key>: …; the fields are celsius, rain, snow`), `fields:
  [<key>]`. Top-level keys are checked first, then the weather's; within a level the first unknown key in body order
  wins. The body is taken as a `JsonNode`, its key names checked, then read into the records as before (a record's
  `@JsonAnySetter` map lost the body order; no global `FAIL_ON_UNKNOWN_PROPERTIES`); a body that is not an object, or
  whose tree does not read, is still answered by `FitErrors`' unreadable-body message.
  Not taken: ignoring the key, a warning field in the answer. Undo: remove the check.
- WR-155: «Хочу» on the wardrobe screen opens «Нужно ли?» (route `buy`), as decided on 26 November: there is no
  wish list, and a wish is a thing one is thinking of buying. The four round actions live in `ROUND_ACTIONS` of
  `client/src/wardrobe.ts` and `Wardrobe.tsx` renders the row from it. Not taken: a wish-list screen (none exists),
  leaving «Хочу» inert. Undo: render «Хочу» without `onPress` again.
- AUTO-20261130-1: an executor whose Gradle fails in the cloud with "Could not find org.springframework…" (three runs
  on 30 November: WR-054, WR-059, WR-068). Cause: the fast path of `scripts/cloud/setup-env.sh` (the
  `export_env; summary; exit 0` at line 51, taken when JDK 25, Node 24 and `~/.gradle/gradle.properties` exist) leaves
  before the mirror init script is written (lines 126–145). Choice: `scripts/cloud/setup-env.sh` stays as it is until
  Aika (protected); such an executor writes `~/.gradle/init.d/cloud-maven-mirror.gradle` itself by running the
  init-script block of the script (the `mkdir -p "$HOME/.gradle/init.d"` at line 126 and the
  `cat > … <<'GRADLE'` that follows, lines 127–145) in its own shell, then retries; it never commits that file. Not
  taken: an agent change of `scripts/cloud/setup-env.sh` (protected, Aika's), parking the task. Undo: delete this
  bullet once Aika fixes the fast path.
- AUTO-20261129-1: AUTO-20261127-2 changes only `OutfitCheck.java` and `OutfitProblem.java` and does not touch
  `OutfitCheckTest.java`; a repeated item id in an outfit, accessories included, is the existing
  `OutfitProblem.TwoOfAKind` with `a == b` and the reason "X is listed twice"; the test the task's `expect` asks for
  is AUTO-20261128-1 (new file `OutfitCheckDuplicateTest.java`). Not taken: widening the task's `paths`, letting
  tasks append to existing test files (`scripts/backlog/`, protected), dropping the task. Undo: revert the
  AUTO-20261127-2 change and delete `OutfitCheckDuplicateTest.java`.
- AUTO-20261129-2: a task parked only because Gradle could not reach Maven Central (WR-043, WR-059, WR-068,
  WR-070, WR-072; issues #82, #83, #85, #87, #89) is continued from its existing WIP branch by the next executor,
  who runs `verify` and `make test`, fixes what is red and opens the PR; the WIP branch is continued, not redone.
  If Gradle still cannot resolve, it parks again with the error text. Not taken: opening the PR unverified for
  GitHub CI to test, a warm Gradle cache or a mirror in the cloud setup (Aika's), dropping the branches. Undo:
  delete the branch and let the task start fresh.
- AUTO-20261130-2 (issue #109): the server refuses unknown request fields and scalar-to-string coercion (a number or
  boolean where the contract says string, such as an item id `5`) with 400 `Error`, as `api/openapi.yaml` already
  says (`additionalProperties: false`, `items: string[]`); one Jackson customizer in `StrictJson.java` for every
  endpoint. Not taken: loosening the contract (a contract change), Jackson annotations on each request class (the
  same rule in many places). Undo: delete `app/src/main/java/wardrobe/app/web/StrictJson.java`.
- AUTO-20261201-7: the item screen's refusals and lost connection read in Russian by reusing what exists (decision
  on issue #319, option 2): `changeStatus` and `loadItems` go through `request()` of `client/src/api/http.ts` and
  throw its `ApiError` (an answer without the contract's `Error` keeps the old `HTTP <n>` message), and `messageOf`
  shows the existing `errors.ts` title for an `ApiError` whose code the table knows, else the message as is (so an
  unknown code shows the server's message, not `FALLBACK_TITLE`, as the task's `expect` asks). Not taken: a second
  `ApiError` and a second code table in `client/src/errorText.ts` (one rule in one place); the task's new wording
  in `ERROR_TITLES` (`errors.ts` is outside the task's paths); calling every `TypeError` "no network" (a bug's
  `TypeError` would then hide behind it — a rejected fetch is already code `NETWORK`). Undo: revert the task's PR.
- AUTO-20261201-8 (issues #68, #77, #91, #114): a test the merge gate forbids never parks a task. When a task's
  `expect` asks for a test that its `paths` cannot hold (the only test path is an existing file, which `check-paths`
  refuses to change, and a new test file is outside `paths`), the executor does the fix inside `paths`, runs `verify`
  and `make test`, opens the PR, says in the PR body which part of `expect` is not met and why, and writes a
  tech-debt note proposing the missing test as a new file; it never parks for this. Reason: AUTO-20261127-2 was
  parked four times for exactly this (#68, #77, #91, #114), each parking a full executor run, and as `priority: bug`
  it is picked first every time. Not taken: parking (four runs lost on #68, #77, #91, #114); a rule change in
  `scripts/backlog/` (protected, Aika's); dropping the task. Undo: delete this bullet.
- **AUTO-20261214-3, unknown key on the price body** (`PriceController.price`): the body is read as a tree, so
  `StrictJson` never sees it and `{"tenge":100,"currency":"USD"}` was stored as 100 ₸. Choice: the first key in body
  order that is not `tenge` is refused 400 `<key>: not a field of this request; the only field is tenge`, before
  `tenge` is read, like `/outfits/fit` does. Not taken: ignoring it (a foreign-currency price silently read as tenge
  feeds cost-per-wear); reading the body into a record so `StrictJson` applies (loses the endpoint's own `tenge`
  messages and lets a fraction round). Undo: remove the key check.
- **AUTO-20261201-10, decomposed accents in readable ids** (`Slugs.slug`): a combining mark U+0300–U+036F is skipped
  instead of becoming a hyphen, and `и` followed by U+0306 is `й` → `y`; so «йогурт» typed decomposed gives `yogurt`,
  «ёлка» as е + U+0308 gives `elka`, "İstanbul" (lower-cased to i + U+0307) gives `istanbul`, and "cafe" + U+0301
  gives `cafe`. A precomposed latin letter with an accent (`é`, U+00E9) is untouched and still a hyphen (`caf-noir`).
  Not taken: `java.text.Normalizer` (the task rules it out: ArchUnit forbids it in the
  domain); mapping latin accented letters to plain ones (a wider change than asked, changes existing ids). The
  tests could not go into the protected `SlugsTest.java` (AUTO-20261201-8): checked locally, proposed as a new file
  in `docs/backlog/tech-debt/2026-12-14-AUTO-20261201-10-1.md`. Undo: remove the mark skip and the breve case.
- AUTO-20261214-2: an enum value in a request body (an item status, a card's type, colour, pattern, fabric, season or
  formality) is only its name; a number or a digit string (`{"status":1}`, `{"status":"1"}`) is refused 400
  `BAD_REQUEST` instead of being read as the enum's index (`EnumFeature.FAIL_ON_NUMBERS_FOR_ENUMS` plus an Integer
  coercion refusal for `LogicalType.Enum`, in `StrictJson.java`; with that feature Jackson 3 also skips its
  quoted-index path). The AUTO-20261213-7 bullet's "no global `FAIL_ON_UNKNOWN_PROPERTIES`" was overtaken by
  AUTO-20261130-2: the global refusal of unknown keys is the floor for every body, and endpoints that name the key in
  `fields` (`/outfits/fit`, `POST /items`) answer before it. Undo: remove the enum lines from `StrictJson.java`.
- AUTO-20261201-9 (tech-debt note `docs/backlog/tech-debt/2026-11-30-AUTO-20261129-4-1.md`, after AUTO-20261129-4):
  `api/openapi.yaml` stays as it is; the 415 `Error` answer to a body that is not `application/json` is known and
  not yet listed in the contract; adding a shared `components/responses/UnsupportedMediaType` and a `'415'` on every
  operation with a JSON body is a contract task for Aika's queue, as the note describes. Not taken: a contract
  change through intake (intake refuses `api/**`); removing the 415 answer from the server (it replaced Spring's
  default body on purpose, AUTO-20261129-4). Undo: delete this bullet when the contract lists 415.
- **AUTO-20261214-5, an item listed twice in a ✓ line** (follows WR-029): in a ✓ line a pair of the same `ItemId`
  is skipped for the line's code and reasons, unless every pair is such a pair (then the line keeps that pair's
  verdict, `SAME_ITEM` «an item goes with itself» for colour and pattern), so [dress, bag, bag] reads `NEUTRAL` /
  `ONE_PATTERN` instead of `SAME_ITEM`. The line's `items` stay every id as sent. Not taken: dropping duplicates from
  `items` (the line is about every item as sent, WR-029); a new reason code (the contract's `ReasonCode` list would
  change). Undo: remove the skip in `Explain.ruleLine`.
- AUTO-20261129-3: `Suggest` reports `missing` with the anchor in mind. Anchor TOP → the body is top + bottom, so
  only BOTTOM can be missing (a dress in the pool does not count); anchor BOTTOM → only TOP; anchor DRESS → nothing
  for the body; any other anchor (OUTERWEAR, SHOES, ACCESSORY) or none → the old rule (a dress, or a top and a
  bottom). With a TOP/BOTTOM anchor DRESS is never listed as missing, since a dress could not join that outfit.
  Not taken: listing DRESS too (it would suggest buying something the anchor excludes). The test `expect` asks for
  cannot go into the protected `SuggestTest.java` (AUTO-20261201-8, issue #309): checked locally, proposed as a new
  file in `docs/backlog/tech-debt/2026-12-15-AUTO-20261129-3-1.md`. Undo: drop the anchor argument of `missing` in
  `Suggest.java`.
- AUTO-20261202-1: `ContractEnumCopiesTest` leaves out a trailing `null` of an enum list before comparing it with the
  domain enum: in a `type: [string, 'null']` field (`CardDraft`, `CardFields`) the `null` is JSON null, not an enum
  value, and the task's rule ("equals `ItemType.values()`") would otherwise fail on every nullable copy. Only a last
  `null` is dropped; a `null` anywhere else still fails. Undo: remove the trailing-null step in `enumLists`.
- AUTO-20261202-6: A trip's temperature range differs from the weather's, and both stay as they are: a trip is
  −50…50 °C (`Trip.MIN_TEMP`/`MAX_TEMP`, `TripRequest.minTemp`/`maxTemp` in `api/openapi.yaml`), a day's weather is
  −60…60 °C (`Weather.MIN_CELSIUS`/`MAX_CELSIUS`, the weather `celsius` fields and parameters in `api/openapi.yaml`).
  Aligning them is a contract task for Aika's queue (`TripRequest` in `api/openapi.yaml` and `Trip`). Not taken:
  widening `Trip` now (a contract change intake cannot take); narrowing `Weather` (could refuse what the client
  already sends). Undo: delete this bullet when the ranges are aligned.
- **AUTO-20261202-12, season over three or more items** (`SeasonRule`, `Explain`, `OutfitCheck`): the season rule
  stays a pair rule, so a light coat (SPRING, AUTUMN), a linen dress (SUMMER, AUTUMN) and sandals (SPRING, SUMMER)
  get a ✓ SEASON line and no clash, although no one season holds all three (pinned by `SeasonPairwiseTest`). Not
  taken: a whole-outfit season check (needs a new reason code in `api/openapi.yaml`, a contract change intake cannot
  take). Undo: delete `SeasonPairwiseTest` and this bullet.
- **AUTO-20261202-9, fit of outerwear and of the waist of upper garments** (`wardrobe.domain.avatar.Fit`). A coat
  of chest 1100 on a figure of chest 880 was "too loose", and a straight tee "too loose at the waist". Choice:
  OUTERWEAR girth limits (minimum and maximum, every girth) shift up by `Fit.OUTERWEAR_LAYER_EASE = 80` for the
  clothes worn under it; on TOP, DRESS and OUTERWEAR the waist is checked for TOO_TIGHT only (BOTTOM keeps both).
  Not taken: per-type ease tables (more to tune, no data yet); leaving it (ordinary garments get false notes).
  Undo: set the constant to 0 and remove the waist exemption.
- **AUTO-20261204-5, a coat sleeve may be a little longer** (`wardrobe.domain.avatar.Fit`). A 600 mm coat sleeve
  on a 560 mm arm was «рукав длиннее», though a coat sleeve covering the shirt cuff by 2–3 cm is normal. Choice:
  `Fit.OUTERWEAR_SLEEVE_ALLOWANCE = 30` mm added to the long side of the sleeve only, for OUTERWEAR only (a starting
  value for Aika to tune, beside the WR-018 eases). Not taken: leaving it (normal coats get a false note); a wider
  sleeve tolerance for all types (shirt sleeves that really are too long would pass). Undo: set the constant to 0.
- AUTO-20261215-9: a hedged several-word card type (a comma, slash, semicolon, question mark, bracket, `|`, `&`, `+`,
  or a word such as or, and, not, maybe, или, и, не, может) is unknown with an UNREADABLE doubt instead of being read
  by its last word. Not taken: reading the first type word, refusing every several-word value, looking up earlier
  words to detect two kinds. Undo: delete the hedge check in `CardParser.type`.
- **AUTO-20261203-1, adjective forms of pattern and formality words** (extends the WR-013 bullet above): the
  adjective words of `RussianWords` (`однотонный`, `цветочный`, `спортивный`, `повседневный`, `деловой`,
  `официальный`) are read in all four forms (masculine, feminine, neuter, plural), as colours are — a model agrees
  them with «пальто», «джинсы», «футболка». Exact words only; phrases (`в полоску`, `смарт-кэжуал`) unchanged.
  Not taken: the masculine form only (two fields lost on most items); stems or fuzzy matching (guesses).
  Undo: remove the added entries.
- AUTO-20261202-13: White sneakers (SPORT) with a shirt or trousers (BUSINESS) stay a clash: `FormalityRule`
  refuses them as 3 steps apart (at most 1, `FormalityRule.MAX_STEPS`), so `POST /outfits/check` on
  `white-shirt`, `navy-trousers`, `white-sneakers` answers two "formality" clashes (the same for `navy-trousers`
  with `striped-tee`, 2 steps, and the green dress with the sneakers). Choice: keep `FormalityRule` as is. Not
  taken: a softer formality step for SHOES (changes Aika's starting rule and `FormalityRuleTest`); retagging the
  sample sneakers CASUAL (hides the question). Undo: delete this bullet.
- AUTO-20261203-2: a card answered as a Markdown list (`- type: bottom`) or with bold keys (`**Type:** top`) gave
  an empty card with seven MISSING doubts. Choice: before splitting a line, `CardParser.valuesByKey` drops one leading
  list marker (`-`, `*`, `•`, then at least one space); in the key, `*` and `_` at both ends; in the value, `*` and
  `_` at both ends, then trims. Nothing inside a value is stripped; the key must still be exactly one of `KEYS`.
  A marker glued to the key (`-type:`) is not taken as a list marker, as in Markdown. Not taken: leaving it (empty
  cards for a common answer shape). Undo: remove the `LIST_MARKER`/`unemphasised` helper.
- AUTO-20261213-12: an empty key name in a `POST /outfits/fit` body is refused like any unknown key (400
  `BAD_REQUEST`), but worded to keep to the contract (`Error.fields` items have `minLength: 1`): at the top level the
  message is `an empty key is not a field of this request; the fields are items, occasion, weather` and `fields` is
  left out; inside `weather` the message starts `weather: an empty key is not a field of weather; …` and `fields` is
  `["weather"]` (the object holding the key), instead of the odd path `weather.`. Not taken: leaving `fields` out for
  the weather case too (less precise for the client); a new error code (the contract would change). Undo:
  `FitController.UnknownKey.of`.
- AUTO-20261203-3: `color: gray`, `formality: smart casual` and `seasons: autumn, winter, fall` lost the field (MISSING
  or UNREADABLE) over a spelling. Choice: in `CardParser`, a key alias `color` → `colour` (the lines are collected
  under `colour`, so `colour: grey` + `color: gray` is CONFLICTING, as `blue`/`синий` are, WR-014; doubts keep the
  key `colour`), word aliases `gray` → GREY and `fall` → AUTUMN, and in a formality a space or hyphen reads as `_`.
  Not taken: closest match (`greyish`), `/` or `and` as season separators (ambiguous; left unknown). Undo: remove
  `KEY_ALIASES`, `WORD_ALIASES` and `WORD_GAP`.
- AUTO-20261215-13 — Markdown emphasis in a card value is dropped only when one run of `*`/`_` wraps the whole value
  (`name: **Navy jeans**` → `Navy jeans`), the same run at both ends and not inside; otherwise the value stays as
  written (`**Navy** jeans`, `Top *new*`, `snake_`, `**a** and **b**`), so a name is never shown half-stripped. A key
  in emphasis is recognised as a whole at the start of the line (`**key:**`, `**key**:`, `__key__:`), the same run
  on both sides; a key with emphasis on one side only is no longer a key and the line is skipped. Not taken:
  stripping each end independently (garbled names). Undo: restore `EMPHASIS_AT_ENDS` in `CardParser`.
  An intraword `_` (a letter or digit on both sides, never emphasis in CommonMark) does not count as the run
  inside, so `formality: _smart_casual_` still reads SMART_CASUAL (review round 2).
  A value made only of `*`/`_` (`name: **`) is empty, so the field stays unknown with a MISSING doubt as before, and
  spaces may sit between an emphasised key and its colon (`**Type** : bottom`) (review round 3).
- AUTO-20261214-7: an enum name in a request body is read only when exact. Jackson 3.1 trims a name it cannot find
  and looks it up again (`EnumDeserializer._fromString`), with no feature or coercion to turn that off, so
  `StrictJson` wraps every enum reader (`ExactEnumName`, via `modifyEnumDeserializer`) and refuses a string whose
  `trim()` differs from it — `"IN_WASH "`, `" IN_WASH"`, a tab or newline, and a blank `" "` — as an unreadable body
  (400 `BAD_REQUEST`), before anything is applied. It sits next to `FAIL_ON_NUMBERS_FOR_ENUMS` and the Enum coercion
  of AUTO-20261214-2. Not taken: `@JsonCreator` or per-record annotations (domain enums carry no Jackson; one rule in
  one place); a custom deserializer per enum. Enum map keys and query parameters are not touched (query parameters
  are already exact). Undo: remove the module from `StrictJson.strictRequestBodies`.
- AUTO-20261214-7 (PR #329, decision of 2026-12-16): the padded-name tests are not committed in this task, because
  main's `StrictEnumBodyApiTest.java` (AUTO-20261214-2) is protected and a new test file is outside the task's paths
  (as AUTO-20261201-8). They were run locally against this change and are proposed as a new file
  `app/src/test/java/wardrobe/app/StrictEnumNameWhitespaceApiTest.java` in
  `docs/backlog/tech-debt/2026-12-16-AUTO-20261214-7-1.md`. Not taken: a new test path in the task (`QUEUE.md` is
  protected); an exception to the append-only gate (`scripts/backlog/` is Aika's). Undo: revert the task's PR.
- AUTO-20261203-5: `SuggestResult.missing` lists alternatives, not items all needed at once: TOP and/or BOTTOM
  appearing together with DRESS means «верх и низ или платье» (`Suggest.missing`), so
  `"missing":["TOP","DRESS","OUTERWEAR","SHOES"]` reads «верх (к брюкам) или платье, верхняя одежда, обувь». Kept the
  domain's list; a client words TOP/BOTTOM and DRESS together as alternatives. Pinned by
  `SuggestMissingAlternativesTest`. Not taken: changing the contract text of `SuggestResult.missing` now (intake does
  not take `api/openapi.yaml`). Undo: delete the test and this bullet.
- AUTO-20261203-4: every `WeatherCheck` reason that lists items names each as `<name> (<id>)` ("White sneakers
  (white-sneakers) is not winter shoes, …"), like `OccasionCheck`; the verdict's `items` stay ids. Also applied to
  OUTERWEAR_NOT_WANTED, which lists items too. Not taken: name only, ids only. Undo: `names` back to ids.
- AUTO-20261202-11: superseded, no code changed (decision on issue #343, option 3). The client's "was the fit
  checked" rule already lives in one place, `sizedFitRows` (`client/src/avatar/tryOn.ts`, WR-156), which keeps
  «размер не указан» for an unsized row; the wording of a sized row with no notes («по указанным меркам замечаний
  нет», never «сидит») belongs to AUTO-20261214-6. Not taken: a `sized` set in `fitRows` (a second copy of the rule);
  «сидит по размеру» in `sizedFitRows` (the client cannot tell which parts the server measured). Undo: delete this
  bullet and propose the wording in `sizedFitRows` as a new task.
- **AUTO-20261203-6, one combination rule for suggestions** (`MatchConfig.suggest`): the suggestion controllers
  (`SuggestionsController`, `TodayController`) take a `Suggest` bean built from the `CombinationRule` bean, so
  `/outfits/check` and `/outfits/suggestions` judge a pair with the same rule. Not taken: leaving
  `Suggest.standard()` in the controllers (a second copy of the rule that misses any change to the bean). Undo:
  restore the two `Suggest.standard()` fields and drop the `suggest` bean.
- **AUTO-20261203-11, `pull_request_target` runs fail at startup.** Decision (without Aika): the
  `pull_request_target` workflows (`automerge`, `scrub-attribution`) fail at startup (`startup_failure`) since
  2026-12-02 22:59 UTC while `automerge.yml` is unchanged; nothing in the repository changes for it — agent PRs merge
  in the sweeps started by CI on `main` and by the cron, so a passed review can wait hours (PRs #157, #158, #159 on
  2026-12-03); the cause is in repository or account Actions settings and is Aika's to check after the trip. Not
  taken: editing `.github/workflows/automerge.yml` (protected); a new scheduled sweep workflow (protected, Actions
  minutes). Undo: delete this bullet when `pull_request_target` runs start again.
- **AUTO-20261203-9, the combination bean is pinned to the standard set** (`CombinationBeanIsStandardTest`):
  `Explain` (the why lines of `POST /outfits/check`) stays bound to `Combination.standard()`, and a test pins the
  `CombinationRule` bean to the same rule classes in the same order. Not taken: passing the bean into `Explain`
  (needs a `WhyLine.Rule` for a rule it does not know — a contract change). Undo: delete the test and this bullet.
- AUTO-20261204-2: the avatar link (`#/me/<ids>`) names ids the wardrobe lacks — what does the screen say? A pure
  `missingIds(items, param)` in `client/src/avatar/outfit.ts` (ids of the link not among the items, in order, each
  once, empty parts skipped) and one line «Нет в гардеробе: <ids>» in the fit card above the rows (existing
  `styles.note`; draft — вид проверяет Aika). The request to the server is unchanged. Not taken: refusing the whole
  link (one typo would hide the items that exist). Undo: remove the function and the line.
- AUTO-20261204-1: `dress` (`client/src/avatar/api.ts`) calls `request(baseUrl, 'POST', '/avatar/dress', request,
  fetchFn)` of `client/src/api/http.ts` and passes the result to `parseDressed`, so a refusal is the client's one
  `ApiError` with the server's `code`. Not taken: a Russian table inside the avatar. Undo: restore the inline `fetch`.
- AUTO-20261204-3: the card word table (`RussianWords`) also reads the client's own words: «торжественный,
  торжественная, торжественное, торжественные» → `FORMAL` and «джинса» → `DENIM`, so a word copied from the card is
  understood; listed in `docs/cards.md` (it had no Russian table for formality and fabric, so a small one was added
  there). Not taken: changing the client's words (chosen in WR-024); «в цветочек» (AUTO-20261203-1 keeps it unknown).
  Undo: remove the entries, the table rows and this bullet.
- AUTO-20261205-1 — should blue jeans go with a green or red top? Chosen: in `ColourRule` only, a BLUE item of
  fabric DENIM goes with any known colour (code `NEUTRAL`, reason «blue denim goes with any colour»); the branch comes
  after the friends check, so unknown colour, a real neutral, the same colour and friends still answer first. Not
  taken: GREEN/BLUE and RED/BLUE in `FRIENDS` (would also pass a blue cotton shirt with green), denim of any colour,
  changing `AccentRule`. Note: `AccentRule` still counts blue jeans as an accent, so the ranking's
  `AT_MOST_ONE_ACCENT` can disagree with the pair verdict. Undo: remove the denim branch, its test and this bullet.
- AUTO-20261204-4: a why line `UNKNOWN_COLOUR` (`client/src/why.ts`) names the item(s) whose colour the client holds
  as `UNKNOWN` («у вещи «Рубашка»», both → «у обеих вещей»); when it knows none, the text stays «у одной из вещей».
  The mark stays the server's `goes`. Not taken: today's text (the person had to open both cards). Undo: the old
  template.
- AUTO-20261204-6: the last-word rule of garment words (the WR-106 bullet above) is for `type` only. A multi-word
  value of colour, fabric, pattern, formality or seasons ("dark blue", «темно синий», "stretch denim",
  "late autumn") stays unknown with one `UNREADABLE` doubt; pinned by `CardParserLastWordScopeTest`. Not taken: a
  last-word lookup for every key («темно синий» → BLUE would guess a colour, intent 01 invariant 5). Undo: delete
  the test and this bullet.
- AUTO-20261205-2 — two suggestions with the same clothes that differ only in accessories (the same outfit, with a
  belt) spent two of today's three slots. Choice: before `Diversify`, `Suggest.withoutAccessoryTwins` drops a ranked
  candidate whose clothes (`RepeatCheck.clothes`, the one definition of «the same clothes») an earlier one already
  has; the higher-ranked twin is kept, an accessory-only outfit is always kept, dropped twins are not a `Rejection`
  and `candidatesTried` is unchanged. Not taken: folding outfits that differ only in shoes (they are different
  outfits); doing it inside `Diversify` (that limits main pieces, a different rule). Undo: remove the filter call.
- AUTO-20261204-9 (extends the WR-013 bullet): the entries it asked for («джинса» → `DENIM`, «торжественный,
  торжественная, торжественное, торжественные» → `FORMAL`) were already in `RussianWords` from AUTO-20261204-3, so
  the task adds only `ClientLabelsReadBackTest`: every word of the six value tables of `client/src/labels.ts` (except
  `UNKNOWN` and «в цветочек», AUTO-20261203-1) must read back on a card as its constant with no doubt, so the two
  vocabularies cannot drift apart again. Not taken: a second copy of the entries; changing the client's labels.
  Undo: delete the test and this bullet.
- AUTO-20261205-6: a request the container refuses before Spring sees it (`/items/%2F`, `%5C`, `%00`, `%FF`) now
  answers 400 `Error {BAD_REQUEST}` as JSON, written by a host error-report valve that replaces Tomcat's
  (`ApiErrors.ContainerErrorValve`, installed by `ApiErrors.ContainerErrors`). Only a bodiless 400 is rewritten;
  any other container status keeps Tomcat's own (body-less HTML) report, since the task named 400 only and a 500
  is not a `BAD_REQUEST`. The message is fixed text and does not echo the raw path (no escaping to get wrong).
  Encoded slashes stay refused (ids have no `/`). Not taken: a `/error` page routed to a controller (the refused
  request never reaches the context, so it would not run); allowing encoded slashes and validating ids in Spring.
  Undo: delete the two nested classes and this bullet.
- AUTO-20261206-10: a card answer with Russian keys. Russian keys `тип` → type, `цвет` → colour, `узор`, `рисунок` →
  pattern, `ткань`, `материал` → fabric, `сезон`, `сезоны` → seasons, `формальность` → formality, `название` → name,
  lines collected under the English key (so `цвет: белый` and `colour: black` conflict; doubts keep English keys).
  The table is `RussianWords.KEYS`, the only Russian table. Not taken: `стиль` (style or formality — ambiguous), `имя`.
  Undo: remove the key table and its one call in `CardParser.valuesByKey`.
- **AUTO-20261206-9, season phrases**: how to read `seasons: all`, «круглый год», «демисезонный»? A whole-value
  phrase table for seasons, looked up before the comma split — English phrases in `CardParser`, Russian in
  `RussianWords` (the one Russian file; a separate `SEASON_PHRASES` map, not in `WORDS`). All-season phrases give all
  four seasons, «демисезонный» (every form) spring and autumn; a phrase never mixes with other words (`winter, all`
  stays unknown). Not taken: leaving them unknown; new separators. Undo: remove the two phrase tables and this bullet.
- **A card value wrapped in one pair of quotes is read without them (AUTO-20261206-8).** After trimming (and after
  dropping emphasis that wraps the value), `CardParser` drops one pair of quotes that wraps the whole value —
  `"…"`, `'…'`, `«…»`, `“…”`, `„…“` — only when the opening and closing marks are a pair and the inside has no
  further mark of that pair; then trims again. So `name: "White tee"` is `White tee` and `colour: "white"` is WHITE;
  `Пальто "Осень"`, `"Осень" и "Зима"` and a lone `"` stay as written, `""` is a missing value. Not taken: removing
  quotes inside a value; leaving them. Undo: remove the `unquote` helper.
- AUTO-20261204-8: which places may hold a tracked `.png`? Besides `docs/backlog/reports/screens/` and `client/`,
  `client/test/repo-no-photos.test.mjs` also allows `docs/design/proposals/` — rendered client screenshots, the same
  kind as the report screens (decision on parked issue #382). Not taken: moving those screenshots to
  `docs/backlog/reports/screens/` (`docs/design/` is Aika's, links break); deleting them (loses the before/after
  evidence). Undo: remove `docs/design/proposals/` from the test's `PNG_ALLOWED`.
- **AUTO-20261206-12, clothes short by design and the size form** (`wardrobe.domain.avatar.Fit`, beside the WR-018
  eases). With the invented figure, a tee (sleeve 200), running shorts (inseam 120) and a short-sleeved dress
  (sleeve 180) got «рукав короче» / «по длине коротко»: `Fit` cannot tell a design from a misfit, and an absent
  field gives no note. Choice: keep `Fit`; the size form, when it comes, leaves `sleeve` empty for short sleeves and
  `inseam` empty for shorts, skirts and cropped legs (pinned by `FitShortByDesignTest`). Not taken: a percent
  threshold in `Fit` (breaks the pinned `FitTest` boundaries); a new `FitNote` kind (a contract change). Undo: delete
  the test and this bullet.
- AUTO-20261206-11: `fabric: polyester` (and `nylon`, `acrylic`) was UNREADABLE, though a label or a model names the
  fibre, not the class. Choice: six exact words read as `SYNTHETIC` — `polyester`, `acrylic`, `nylon` in
  `CardParser.WORD_ALIASES` (consulted for `Fabric` only by the enum type), `полиэстер`, `акрил`, `нейлон` in
  `RussianWords.WORDS`. Not taken: viscose (semi-synthetic), blends (`cotton, polyester`, `polyester blend`),
  elastane — they stay unknown. Undo: remove the six entries.
- AUTO-20261205-5: superseded by `client/test/fit-notes.test.mjs` (WR-150, #341), which already reads the `FitNote`
  `kind`/`part` enums of `api/openapi.yaml`, holds the same kind→parts map and pins each `noteText` to Russian words.
  Choice (decision on parked issue #387): drop the task, add no `fit-words.test.mjs`. Not taken: a narrow new test
  for "no Latin letter at all"; the task as written (a duplicate test). Undo: propose the narrow test as a new task.
- AUTO-20261205-4 (analyst 2026-12-05): proposals and summary PRs count toward the executor's limit of 3 open
  agent PRs (`decide_executor`, `next` in `scripts/backlog/backlog.py`; `MAX_OPEN_AGENT_PRS = 3`), so while the
  day's proposal PRs wait for a sweep no task starts. For Aika: count only task branches. Re-scoped by the decision
  on PR #386: the analyst's other bullet (intake reads only yesterday's and today's files) is not written, since
  `intake_candidates` already reads every undecided proposal of any day. Undo: delete this bullet.
- AUTO-20261207-1: `PackingList` gains `List<Item> alone` — the packed tops, shoes and outerwear that go with none
  of the packed bottoms by the rule (empty with no bottom). Not taken: changing the packing order. Not shown over
  REST yet (needs a contract change). Undo: remove the component.
- WR-110 (issue #174): `wearable` is in the `Item` schema of `api/openapi.yaml` as an optional boolean that the
  server always sends (`ItemView`, from `item.availableForOutfit()`); `WearableApiTest` pins that every item of
  `GET /items` carries it, so the client may rely on it from this server. It is not `required`, because a required
  `wearable` makes `SuggestionContractTest > goodExamplesValidate()` fail (its `SHIRT` / `TROUSERS` Item examples
  have no `wearable`) and agent PRs may not change an existing test. Not taken: adding
  `app/src/test/java/wardrobe/app/SuggestionContractTest.java` to WR-110's paths, or a task that edits its examples —
  both change an existing test. Undo: add `wearable` to `required` of `Item` and `"wearable": true` to the `SHIRT`
  and `TROUSERS` examples of `SuggestionContractTest` in one commit (Aika's change).
- AUTO-20261207-3 — the task asked to call the new `ItemNotClean(id, name, status)` from both `Suggest.java` and
  `OutfitGenerator.java`. Choice: only `Suggest` uses it (it is the only path REST takes for
  `GET /items/{id}/outfits`, `/suggestions` and `/today`); `OutfitGenerator` keeps the two-argument constructor,
  because the existing `OutfitGeneratorTest > anchorThatIsNotCleanIsRefusedNamingItsStatus` asserts that message
  contains `IN_REPAIR`, and agent PRs may not change an existing test. Not taken: changing that test (protected),
  or parking the whole task (the user-visible message would stay wrong). The words «in the wash / in repair / away
  on a trip» are a small private table in `ItemNotClean` with the same words as `OutfitProblem.NotClean#message()`,
  which builds whole sentences from an `Item` and exposes no per-status words to reuse. Undo: switch
  `OutfitGenerator.java:41` to `new ItemNotClean(a.id(), a.name(), a.status())` and change that test's assertion to
  the name and «in repair» in one commit (Aika's change).
- AUTO-20261207-6 (client `listItems` filter): the task says `status` is «sent once when given» but not what a blank
  one means. Chosen: an empty or blank `status` adds no parameter, like a blank `q` (the contract reads absent, empty
  and blank `status` alike as «every item», so nothing changes on the wire's meaning); a non-blank one is sent as given,
  unchecked (the server answers 400). Not taken: sending `status=` as given (a pointless parameter). Undo: drop the
  `trim() !== ''` test on `status` in `itemsQuery` (`client/src/api/items.ts`).
- AUTO-20261207-2 — a trip slot short of clean items also showed nothing of the items that would suit it once washed
  or mended. Chosen: `PackingList` keeps the suitable-but-not-clean items of every short slot in a component
  `waiting` (catalogue order, the same season test `PackTrip` uses, outerwear against the coldest day); a slot that
  is not short has no key. Not taken: a longer `Shortage.message()` or a new `Shortage` component (pinned in
  `PackTripTest`), packing them (invariant 1). Undo: remove the component.
- AUTO-20261208-1: a query parameter name the route does not declare is refused with 400 `BAD_REQUEST`, message
  `the parameter <name> is not known here; known: <names, comma-separated, or none>`, `fields: [<name>]`
  (`KnownQueryParameters`; known = the handler's `@RequestParam` names plus `SingleQueryValues.REPEATABLE`, listed
  sorted). It runs after `SingleQueryValues`, so a repeated unknown name is still answered «must be given once»;
  `HEAD` follows `GET` (parameters parsed first, so a broken encoding gets the percent-encoding answer on every GET
  route). Not taken: ignoring it (today). Undo: delete `KnownQueryParameters`.
- AUTO-20261208-5, more garment words (extends the WR-114 bullet above): `RussianWords.WORDS` and the «Garment
  words» table of `docs/cards.md` also read tops, tee(s), turtleneck(s), топ(ы), водолазка(-и) → `TOP`; leggings,
  joggers, леггинсы, лосины → `BOTTOM`; blazer(s), puffer(s), parka(s), пиджак(и), жакет(ы), блейзер(ы), пуховик(и),
  шуба(-ы) → `OUTERWEAR`; trainers, heel(s), loafer(s), лоферы, кеды → `SHOES`; tote(s), clutch(es), cap(s),
  beanie(s), glove(s), клатч(и), кепка(-и), перчатки → `ACCESSORY`. A blazer is `OUTERWEAR`, as the sample wardrobe
  files `office-grey-checked-blazer`. `vest` is not added (an undershirt or a sleeveless jacket). Not taken: leaving
  them unknown; blazer as `TOP`. Undo: remove the added entries and table cells.
- AUTO-20261208-3 (without Aika): `ApiErrors.badParameter` builds its message from `e.getRequiredType()` — an enum
  lists its constants in declaration order, anything else is `is not valid` — and adds `fields: [e.getName()]`;
  the status lists (`ApiErrors`, `StatusController`, `StuckController`) come from `ApiErrors.names(ItemStatus.class)`
  with unchanged text. Not taken: leaving the status list. Undo: restore the literal.
- AUTO-20261208-6 (without Aika): the pattern nouns `stripes`, `stripe` (STRIPED), `solid` (PLAIN), `plaid`,
  `check`, `checks`, `checkered`, `chequered` (CHECKED), `polka dot`, `polka dots`, `dots` (DOTTED), `print` and
  «принт» (PRINTED) are read as whole values, beside the English garment words in `RussianWords` (the one word table,
  WR-114); no last-word rule for patterns, so `floral print` and `small checks` stay unknown. Not taken: leaving them
  unknown; closest-word matching. Undo: remove the entries.
- AUTO-20261207-5: superseded, no code changed (decision on issue #412, option 1). It is replaced by the proposal
  «Search and collection names compose decomposed «й» and «ё» through one domain helper»
  (`docs/backlog/proposals/2026-12-18-summary.md`, queued as AUTO-20261219-1), whose paths add the shared helper
  `wardrobe.domain.CyrillicText` and `ItemCollection.java`. Not taken: `java.text.Normalizer` in `ItemQuery` (the
  ArchUnit rule keeps `java.text` out of `domain/`); a second copy of `ItemCollection.composeCyrillic`. Undo: delete
  this bullet and re-queue the task.
- AUTO-20261208-7: a why line `TWO_PATTERNS` (`client/src/why.ts`) whose item the client holds with pattern `UNKNOWN`
  says the pattern is not known and names that item («у вещи «Синее платье» не указан узор, поручиться нельзя»,
  both → «у обеих вещей»), reusing the helper of AUTO-20261204-4; when the client knows no such item, the text stays
  «— два узора спорят». The mark stays the server's `goes`. Not taken: today's text (it claims two patterns nobody
  saw). Undo: the old template.
- AUTO-20261209-4 (decision without Aika): `EditCard` gets `replace(ItemId, Corrections)` for a full replacement of
  the card. It confirms the corrections over `CardDraft.unknown()` instead of over the stored card, so any field the
  body leaves unknown (an `UNKNOWN` colour included) is named by `ConfirmCard`'s `IncompleteCard` (one rule, one
  place); status and cut are kept as in `edit`, through one shared private build step. WR-122's controller
  (`PUT /items/{id}/card`) should call `replace`, not `edit`. Not taken: a check in the controller, changing `edit`,
  or dropping WR-122's expectation. Undo: delete `replace`.
- AUTO-20261208-8: exactly one trailing `.` (after trimming) is stripped from a card value before it is read, for
  every key except `name` (free text, kept as written, `docs/cards.md`), in `CardParser.field`; `seasons` is stripped
  once as a whole (`spring, summer.`). A doubt keeps the value as written (`white..`). Two lines that differ only by
  the stop (`white` / `white.`) still conflict, as values given differently. Not taken: leaving the card unknown;
  stripping any punctuation (`!`, `?` stay doubts — a `?` is the model's own doubt). Undo: remove the strip.
- AUTO-20261209-10: a garment girth (chest, waist, hips) below 300 mm is refused at the REST door
  (`POST /avatar/dress`) with a centimetres hint, by `GarmentSize.requirePlausible()` that `AvatarController` calls;
  lengths (length, sleeve, inseam) are not checked; the check is a domain method the controller calls, not the
  constructor. Not taken: refusing in the constructor (existing tests build 100 mm sizes), a hint without a refusal.
  Undo: remove the call in the controller.
- AUTO-20261209-8: trousers whose size gives an inseam but no length are drawn to that inseam (hem = crotch +
  inseam, clamped to the floor as any hem); length wins when given. Not taken: the ankle for every trouser without
  a length (the doll then shows the opposite of the «по длине длинно» note); deriving a length for the fit check.
  Undo: remove the inseam branch in `Placement.of`.
- AUTO-20261209-9: a garment size key the contract does not know (`{"sleeves": 480}`) is refused in
  `POST /avatar/dress` with 400 `items[i].size.<key>: not a size field; the fields are chest, waist, hips, length,
  sleeve, inseam`, the first unknown key in the request's order, in `AvatarController.size`; before, it was dropped
  and the answer said «no notes» for a sleeve 9 cm short. Not taken: ignoring it; a warning field in the answer.
  Undo: remove the check. `GarmentSize` in `api/openapi.yaml` should get `additionalProperties: false`, by a run
  allowed to edit the contract (not edited here).
- AUTO-20261209-16: `ChangeStatus` records the status change inside the catalogue's `update` step, so under the
  server's catalogue lock the history gets changes in the order they were applied (each `from` is the previous
  `to`). The history adapter (`InMemoryStatusHistory`) cannot throw on a non-null change; if a future one does, the
  `update` contract leaves the item unchanged, so the catalogue never holds an unrecorded change. Lock order is
  catalogue → history; the history never calls the catalogue. Not taken: a second lock in `ChangeStatus` around
  update + record (another lock to keep in step with the catalogue's, and it would serialise changes of all items).
  Undo: move the `history.record` call back after `catalog.update`.
- AUTO-20261209-12: an unknown item's formality in a `STEPS_APART` why line reads «строгость не известна»
  («x1 — строгость не известна, x2 — …») instead of «не известно стиль». Not taken: leaving it. Undo: restore the
  template in `client/src/why.ts`.
- AUTO-20261209-1: done as a duplicate of AUTO-20261205-3 (#385), per the decision on issue #425:
  `client/test/api-http-body.test.mjs` on `main` already has both cases of this task's `expect` and its verify is
  green there, so no code or test changed. Not taken: rewriting the test, a second issue #155 bullet. Undo: remove
  this bullet.
- AUTO-20261220-1 (supersedes AUTO-20261209-11, PR #437): the item details show the cut as a chip in
  `attributeChips` (`client/src/itemCard.ts`), right after the type chip, only when the cut is known (a non-empty
  value other than `UNKNOWN`; a cut the label table lacks is shown as it came); `cut` is optional in the function's
  input so a caller without it gets the chips as before; `describeItem` (`client/src/details.ts`) is not touched.
  Not taken: rendering `describeItem` on the screen (a second way to describe an item), merging #437's dead code,
  deleting `describeItem` now. Undo: remove the chip.
- AUTO-20261209-11: superseded by AUTO-20261220-1 (the cut as a chip in `attributeChips`, PR #446), per the decision
  on PR #437; no code changed, `describeItem` (`client/src/details.ts`) stays as it is. Undo: reopen the task.
- WR-152: the entry to `add` is a quiet `Button` «Добавить вещь» under the home screen's «Недавно добавлены» row, not
  a second link in its `SectionTitle`; the central «+» keeps opening the builder (decided 26 November). Undo: move the
  button.
- WR-152: the `INCOMPLETE_CARD` sentence of `client/src/errors.ts` is «Не заполнено» — it reads both under a field of
  the add screen and as a title elsewhere. Only `INCOMPLETE_CARD` marks fields; a `BAD_REQUEST` with `fields` is shown
  on top with the server's message (the task names only `INCOMPLETE_CARD`). Undo: change the word or the code check
  in `fieldErrors` (`client/src/addItem.ts`).
- WR-152: on the add screen a single-choice chip row cannot be emptied once chosen (tapping the chosen chip keeps
  it); seasons toggle and are kept in the catalogue order. Emptied seasons are sent as `[]` and the server names them.
  The name field's text, once edited, is sent as typed, even blank — the server decides. Not taken: a «не знаю» chip
  (would offer UNKNOWN as a choice, which the task forbids). Undo: allow deselect in `AddItem.tsx`.
- AUTO-20261209-14: superseded by AUTO-20261220-2 (proposal 2 in `docs/backlog/proposals/2026-12-19-summary.md`,
  decision on issue #440, option 1), which does the same work with `CollectionStoreConcurrencyTest.java` in its
  paths; no code changed. The WIP commit 12db591 stays in the history of branch `claude/auto-20261209-14` (reverted
  there) for AUTO-20261220-2 to cherry-pick. Undo: delete this bullet and re-queue the task.
- WR-158: where «У тебя уже есть N похожих вещей» appears after an add. Chosen: on the add screen itself, in
  `ink-soft` right below «Добавить» (the screen scrolls to it), for `NOTE_MS` = 2.5 s, then the new item opens; no
  sentence (0, `known: false`, a failed call) opens it at once. Not taken: a one-time note on the item card's route
  (needs `nav.ts` and `ItemScreen.tsx`, outside the task's paths); the sentence at the top under the title (unseen:
  the screen is scrolled down to «Добавить» when it is tapped). Undo: change `NOTE_MS` or move the `note` line in
  `AddItem.tsx`.
- AUTO-20261210-13: `POST /archive/{id}/restore` for an id that is an active item (a second tap, a stale archive
  screen) — keep 404 `UNKNOWN_ITEM`; when `catalog.find(id)` is present, answer the message
  `item <id> is not in the archive; it is in the wardrobe` instead of "no item with id <id>". Not taken: answering
  200 with the item (it hides that the screen was stale). Undo: remove the check in `ArchiveController.restore`.
- AUTO-20261210-11: contract gaps are gathered in `docs/backlog/reports/contract-gaps.md` for one contract task by
  Aika after the holiday; not taken: proposals that edit `api/openapi.yaml` (the intake refuses them), leaving the gaps
  only in `DECISIONS.md`; undo: delete the report.
- AUTO-20261210-14: a taken collection name is reported as `another collection is already called "<holder's name>"`,
  naming the existing collection by its stored name; not taken: the slug, the spelling asked for; undo: the message
  in `DuplicateCollectionName`.
- AUTO-20261211-5: a tab count is written by `numberText` of `statTile.ts` (through `tabCountText`), «1 234»; not
  taken: leaving raw numbers, moving `numberText` to a new shared file (a rename of WR-129's export); undo: render
  `{count}` again.
- AUTO-20261211-4: `screenshot.mjs` gets `--entry <slug>`, which shoots the element `[data-testid="sheet-<slug>"]`
  (scrolled into view) instead of the viewport; not taken: a full-page shot (the catalogue is long, the entry tiny in
  it), changing every queued task's command (the queue is Aika's); undo: remove the option. The `sheet-` prefix is
  repeated in `screenshot.mjs` instead of imported from `look.mjs`, because `look.mjs` imports `screenshot.mjs`
  (a circular import); undo: move the constant into `screenshot.mjs` and import it in `look.mjs`.
- AUTO-20261211-6: a ✓ SEASON line over more than two items that all share a season says `all are worn in <seasons>`
  (shared seasons in enum order, joined with " and "; `SeasonRule.sharedByAll`); two items, or items sharing only
  pairwise, keep the joined pair reasons; not taken: listing pair reasons (misleading with 3+ items), naming every
  season of every item; undo: drop the SEASON branch in `Explain.ruleLine` (`tickReason`).
- AUTO-20261211-8: an ACCESSORY's formality is judged by `FormalityRule` like any item's, so a CASUAL scarf with
  BUSINESS trousers stays a clash (STEPS_APART) — e.g. `POST /outfits/check` with `office-grey-wool-trousers` and
  `weekend-grey-checked-scarf` says they do not go; a SMART_CASUAL scarf with them goes. This differs on purpose from
  the ranking, where accessories are left out of SAME_FORMALITY (`RankCriterion`, WR-047); pinned by
  `FormalityAccessoryTest`. Not taken: skipping accessories in `FormalityRule` (changes intent 01, invariant 4, so it
  needs an ADR first); undo: write that ADR and add the skip, changing `FormalityAccessoryTest` with it.
