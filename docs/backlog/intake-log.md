# Intake log

Written by `scripts/backlog/backlog.py intake` (GitHub Actions, daily): which proposals entered the queue and why the others wait for Aika.

## 2026-11-26
- accepted: AUTO-20261126-1 ← issue#41#1 «The client reaches the server from an Android emulator by default»
- accepted: AUTO-20261126-2 ← docs/backlog/tech-debt/2026-11-27-WR-033-1.md#1 «Show ItemThumb, ClothingDrawing and PaperDoll on the component sheet»
- accepted: AUTO-20261126-3 ← issue#51#1 «Read the server's error message in one place on the client»
- accepted: AUTO-20261126-4 ← issue#54#1 «Ignore a late answer for an earlier route on the item and avatar screens»
- accepted: AUTO-20261126-5 ← issue#57#1 «Drop a late status-change answer for an earlier item on the item screen»

## 2026-11-27
- accepted: AUTO-20261127-1 ← docs/backlog/proposals/2026-11-27-summary.md#1 «Test that a late status-change answer for an earlier item is dropped on the item screen»
- accepted: AUTO-20261127-2 ← issue#67#1 «Refuse the same accessory listed twice in an outfit»

## 2026-11-28
- accepted: AUTO-20261128-1 ← docs/backlog/proposals/2026-11-28-summary.md#1 «Test that the same accessory listed twice in an outfit is refused»

## 2026-11-29
- accepted: AUTO-20261129-1 ← docs/backlog/proposals/2026-11-29-summary.md#1 «Record that AUTO-20261127-2 ships its fix without a test of its own»
- accepted: AUTO-20261129-2 ← docs/backlog/proposals/2026-11-29-summary.md#2 «Record that a task parked only by Maven Central continues its WIP branch»
- accepted: AUTO-20261129-3 ← issue#100#1 «Make `missing` take the anchor into account in `Suggest`»
- not taken (not a small checkable task; the summary re-proposes it): docs/backlog/tech-debt/2026-11-30-WR-068-1.md#1 «Make setup-env.sh write the Gradle mirror init script even when the toolchain is already installed»: path scripts/cloud/setup-env.sh is protected, visual, or build/test/contract configuration
- not taken (not a small checkable task; the summary re-proposes it): docs/backlog/tech-debt/2026-11-30-WR-059-1.md#1 «Write the cloud Maven mirror init script on the setup script's fast path too»: path scripts/cloud/setup-env.sh is protected, visual, or build/test/contract configuration
- not taken (not a small checkable task; the summary re-proposes it): docs/backlog/tech-debt/2026-11-30-WR-054-1.md#1 «Write the Maven-mirror init script even on setup-env's fast path»: path scripts/cloud/setup-env.sh is protected, visual, or build/test/contract configuration
- accepted: AUTO-20261129-4 ← issue#106#1 «Answer a wrong Content-Type with the contract's Error, not Spring's default body»
- not taken (not a small checkable task; the summary re-proposes it): issue#109#1 «Refuse request bodies the contract forbids: unknown fields and non-string item ids»: description empty or longer than ~1500 tokens

## 2026-11-30
- not taken (not a small checkable task; the summary re-proposes it): docs/backlog/tech-debt/2026-11-30-AUTO-20261129-4-1.md#1 «List the 415 answer of the JSON POST endpoints in the contract»: path api/openapi.yaml is protected, visual, or build/test/contract configuration
- accepted: AUTO-20261130-1 ← docs/backlog/proposals/2026-11-30-summary.md#1 «Record how an executor gets past the cloud Gradle 404 while setup-env.sh skips the mirror»
- accepted: AUTO-20261130-2 ← docs/backlog/proposals/2026-11-30-summary.md#2 «Refuse request bodies the contract forbids: unknown fields and non-string item ids»
- not taken (not a small checkable task; the summary re-proposes it): issue#109#1 «Refuse request bodies the contract forbids: unknown fields and non-string item ids»: description empty or longer than ~1500 tokens; same title as a queued task

## 2026-12-01
- accepted: AUTO-20261201-1 ← docs/backlog/proposals/2026-12-01-analyst.md#1 «Refuse query booleans other than `true` and `false`, as the contract says»
- accepted: AUTO-20261201-2 ← docs/backlog/proposals/2026-12-01-analyst.md#2 «ArchUnit: the app reads "today" only through the `Clock` bean»
- accepted: AUTO-20261201-3 ← docs/backlog/proposals/2026-12-01-analyst.md#3 «ArchUnit: only `StatusConfig` builds a `ChangeStatus` in the app»
- accepted: AUTO-20261201-4 ← docs/backlog/proposals/2026-12-01-analyst.md#4 «Every route a controller serves is in the contract»
- accepted: AUTO-20261201-5 ← docs/backlog/proposals/2026-12-01-analyst.md#5 «No floating point in the domain (intent 01, invariant 6)»
- accepted: AUTO-20261201-6 ← docs/backlog/proposals/2026-12-01-user.md#1 «A refused status change says what is allowed instead»
- accepted: AUTO-20261201-7 ← docs/backlog/proposals/2026-12-01-user.md#2 «The client words server refusals in Russian»
- accepted: AUTO-20261201-8 ← docs/backlog/proposals/2026-12-01-summary.md#1 «Record that a test the merge gate forbids never parks a task»
- accepted: AUTO-20261201-9 ← docs/backlog/proposals/2026-12-01-summary.md#2 «Record that the 415 answer is not yet in the contract»
- accepted: AUTO-20261201-10 ← issue#144#1 «Make readable ids ignore combining accent marks, so decomposed «й», «ё» give the same id»

## 2026-12-02
- accepted: AUTO-20261202-1 ← docs/backlog/proposals/2026-12-02-analyst.md#1 «Every copy of an item enum in the contract is the Java enum»
- accepted: AUTO-20261202-2 ← docs/backlog/proposals/2026-12-02-analyst.md#2 «The contract's verdict and answer codes are the Java enums»
- accepted: AUTO-20261202-3 ← docs/backlog/proposals/2026-12-02-analyst.md#3 «The contract's numeric bounds are the domain's constants»
- accepted: AUTO-20261202-4 ← docs/backlog/proposals/2026-12-02-analyst.md#4 «A pair verdict without a reason is refused (intent 01, invariant 8)»
- accepted: AUTO-20261202-5 ← docs/backlog/proposals/2026-12-02-analyst.md#5 «One period rule for the wear log»
- accepted: AUTO-20261202-6 ← docs/backlog/proposals/2026-12-02-analyst.md#6 «Record that a trip's temperature range differs from the weather's»
- accepted: AUTO-20261202-7 ← docs/backlog/proposals/2026-12-02-analyst.md#7 «One "today" for every controller»
- accepted: AUTO-20261201-11 ← issue#153#1 «Make a 2xx body that fails to read an ApiError NETWORK in the client HTTP helper»
- accepted: AUTO-20261202-8 ← docs/backlog/proposals/2026-12-02-user.md#1 «An outfit with an item that is not in the wardrobe says where it is, not "not clean"»
- accepted: AUTO-20261202-9 ← docs/backlog/proposals/2026-12-02-user.md#2 «A coat has room for the clothes under it; a straight top is not "too loose at the waist"»
- accepted: AUTO-20261202-10 ← docs/backlog/proposals/2026-12-02-user.md#3 «A measurement given in centimetres gets a hint, not just "outside the range"»
- accepted: AUTO-20261202-11 ← docs/backlog/proposals/2026-12-02-user.md#4 «An avatar row without fit notes says whether the fit was checked»
- accepted: AUTO-20261202-12 ← docs/backlog/proposals/2026-12-02-user.md#5 «Pin that three items sharing a season pair by pair pass the SEASON line, and record it»
- accepted: AUTO-20261202-13 ← docs/backlog/proposals/2026-12-02-user.md#6 «Record that white sneakers with office trousers stay a clash»
- accepted: AUTO-20261202-14 ← docs/backlog/tech-debt/2026-12-02-WR-105-1.md#1 «Show avatar measurements through units.ts instead of rounding to whole centimetres»

## 2026-12-03
- accepted: AUTO-20261203-1 ← docs/backlog/proposals/2026-12-03-user.md#1 «Read Russian pattern and formality words in every adjective form, as colours are»
- accepted: AUTO-20261203-2 ← docs/backlog/proposals/2026-12-03-user.md#2 «Read a card line with a Markdown list marker or bold key»
- accepted: AUTO-20261203-3 ← docs/backlog/proposals/2026-12-03-user.md#3 «Read American spellings and "smart casual" as the card words»
- accepted: AUTO-20261203-4 ← docs/backlog/proposals/2026-12-03-user.md#4 «Weather reasons name the item, not only its id»
- accepted: AUTO-20261203-5 ← docs/backlog/proposals/2026-12-03-user.md#5 «Pin that `missing` lists the alternatives, a top and bottom or a dress, and record it»
- accepted: AUTO-20261203-6 ← docs/backlog/proposals/2026-12-03-analyst.md#1 «Suggestions and "today" judge pairs with the server's one combination rule bean»
- accepted: AUTO-20261203-7 ← docs/backlog/proposals/2026-12-03-analyst.md#2 «The client's fixture items offer the moves the server's status table allows»
- accepted: AUTO-20261203-8 ← docs/backlog/proposals/2026-12-03-analyst.md#3 «"Neutral" in the colour families is the colour's own neutral flag»
- accepted: AUTO-20261203-9 ← docs/backlog/proposals/2026-12-03-analyst.md#4 «Pin that the server's combination rule bean is the standard set the why lines explain»
- accepted: AUTO-20261203-10 ← docs/backlog/proposals/2026-12-03-analyst.md#5 «The contract's query defaults are the controllers' constants»
- accepted: AUTO-20261203-11 ← docs/backlog/proposals/2026-12-03-summary.md#1 «Record that pull_request_target runs fail at startup and merges wait for the sweep»

## 2026-12-04
- accepted: AUTO-20261204-1 ← docs/backlog/proposals/2026-12-04-user.md#1 «The avatar call throws the client's one ApiError, with the server's code»
- accepted: AUTO-20261204-2 ← docs/backlog/proposals/2026-12-04-user.md#2 «The avatar screen says which items of its link are not in the wardrobe»
- accepted: AUTO-20261204-3 ← docs/backlog/proposals/2026-12-04-user.md#3 «Read the client's own words «торжественный» and «джинса» on a card»
- accepted: AUTO-20261204-4 ← docs/backlog/proposals/2026-12-04-user.md#4 «A why line about an unknown colour names the item»
- accepted: AUTO-20261204-5 ← docs/backlog/proposals/2026-12-04-user.md#5 «A coat sleeve may be a little longer than a shirt sleeve»

## 2026-12-05
- accepted: AUTO-20261205-1 ← docs/backlog/proposals/2026-12-05-user.md#1 «Blue jeans go with any colour of top»
- accepted: AUTO-20261205-2 ← docs/backlog/proposals/2026-12-05-user.md#2 «Today's three outfits are not the same clothes with a different accessory»
- accepted: AUTO-20261204-6 ← docs/backlog/proposals/2026-12-04-analyst.md#1 «Pin that the last-word rule of garment words reads `type` only»
- accepted: AUTO-20261204-7 ← docs/backlog/proposals/2026-12-04-analyst.md#2 «Every word of the «Garment words» table reads as its type»
- accepted: AUTO-20261204-8 ← docs/backlog/proposals/2026-12-04-analyst.md#3 «No photo and no key anywhere in the repository, fixtures text only»
- accepted: AUTO-20261204-9 ← docs/backlog/proposals/2026-12-04-analyst.md#4 «Read the words the app shows as card values»
- accepted: AUTO-20261204-10 ← docs/backlog/proposals/2026-12-04-analyst.md#5 «Every `Pattern:` header names an ADR that exists»
- accepted: AUTO-20261205-3 ← docs/backlog/proposals/2026-12-05-analyst.md#1 «Test that a 2xx body that fails to read becomes ApiError NETWORK (re-proposed)»
- accepted: AUTO-20261205-4 ← docs/backlog/proposals/2026-12-05-analyst.md#2 «Record why a proposal can miss the queue and why the executor waits on proposal PRs»
- accepted: AUTO-20261205-5 ← docs/backlog/proposals/2026-12-05-analyst.md#3 «Every fit note the contract allows has Russian words on the avatar screen»
- accepted: AUTO-20261205-6 ← issue#173#1 «Answer container-rejected item ids with the contract's JSON Error, not Tomcat's HTML page»
- not taken (not a small checkable task; the summary re-proposes it): issue#179#1 «Client: Russian titles for NOT_FOUND and METHOD_NOT_ALLOWED»: description empty or longer than ~1500 tokens
- accepted: AUTO-20261205-7 ← issue#180#1 «Answer a query string with invalid percent-encoding with the contract's Error, not Spring Boot's default body»

## 2026-12-06
- accepted: AUTO-20261206-1 ← docs/backlog/proposals/2026-12-06-analyst.md#1 «A new item or collection id never takes a fixed route word such as `orphans`»
- accepted: AUTO-20261206-2 ← docs/backlog/proposals/2026-12-06-analyst.md#2 «Pin how an archived item looks to collections, status changes and trips»
- accepted: AUTO-20261206-3 ← docs/backlog/proposals/2026-12-06-analyst.md#3 «Collection names are compared in one Unicode form»
- accepted: AUTO-20261206-4 ← docs/backlog/proposals/2026-12-06-analyst.md#4 «Client: Russian titles for NOT_FOUND and METHOD_NOT_ALLOWED»
- accepted: AUTO-20261206-5 ← docs/backlog/proposals/2026-12-06-analyst.md#5 «Every error code the server sends is in the contract, and every contract code is sent»
- accepted: AUTO-20261206-6 ← docs/backlog/proposals/2026-12-06-analyst.md#6 «Every HTTP method the contract uses passes the web build's CORS preflight»
- not taken (not a small checkable task; the summary re-proposes it): issue#179#1 «Client: Russian titles for NOT_FOUND and METHOD_NOT_ALLOWED»: description empty or longer than ~1500 tokens; same title as a queued task
- accepted: AUTO-20261206-7 ← docs/backlog/proposals/2026-12-06-user.md#1 «The word "unknown" in a card answer leaves the field unknown with a doubt»
- accepted: AUTO-20261206-8 ← docs/backlog/proposals/2026-12-06-user.md#2 «One pair of quotes around a card value is not part of it»
- accepted: AUTO-20261206-9 ← docs/backlog/proposals/2026-12-06-user.md#3 «Read «all seasons» and «демисезонный» as the seasons they name»
- accepted: AUTO-20261206-10 ← docs/backlog/proposals/2026-12-06-user.md#4 «Read Russian keys of a card answer»
- accepted: AUTO-20261206-11 ← docs/backlog/proposals/2026-12-06-user.md#5 «Read polyester, acrylic and nylon as synthetic fabric»
- accepted: AUTO-20261206-12 ← docs/backlog/proposals/2026-12-06-user.md#6 «Pin that a sleeve or inseam left out of a size gives no fit note, and record it for the size form»
- accepted: AUTO-20261206-13 ← docs/backlog/proposals/2026-12-06-summary.md#1 «Record that wearable is sent always but not required by the schema (WR-110)»

## 2026-12-07
- accepted: AUTO-20261207-1 ← docs/backlog/proposals/2026-12-07-user.md#1 «Name the packed items that go with none of the packed bottoms»
- accepted: AUTO-20261207-2 ← docs/backlog/proposals/2026-12-07-user.md#2 «Keep the suitable items that are not clean with a short trip slot»
- accepted: AUTO-20261207-3 ← docs/backlog/proposals/2026-12-07-user.md#3 «An outfit around an item in the wash names the item and says where it is»
- accepted: AUTO-20261207-4 ← docs/backlog/proposals/2026-12-07-analyst.md#1 «A single-valued query parameter given twice is a 400, not its first value»
- accepted: AUTO-20261207-5 ← docs/backlog/proposals/2026-12-07-analyst.md#2 «Search words find a name written with decomposed «й» or «ё»»
- accepted: AUTO-20261207-6 ← docs/backlog/proposals/2026-12-07-analyst.md#3 «Client: ask the server for a filtered item list»
- accepted: AUTO-20261207-7 ← docs/backlog/proposals/2026-12-07-analyst.md#4 «The contract's `q` length is the controller's `MAX_TEXT`»
- accepted: AUTO-20261207-8 ← issue#193#1 «An error answer to a request that does not accept JSON is its 4xx, not a 500»
- accepted: AUTO-20261207-9 ← issue#194#1 «Name the right body in the 400 for an unreadable body on /cards/parse and /items»

## 2026-12-08
- accepted: AUTO-20261208-1 ← docs/backlog/proposals/2026-12-08-analyst.md#1 «Refuse a query parameter the route does not declare»
- accepted: AUTO-20261208-2 ← docs/backlog/proposals/2026-12-08-analyst.md#2 «Every route's query parameters are the contract's, name for name»
- accepted: AUTO-20261208-3 ← docs/backlog/proposals/2026-12-08-analyst.md#3 «The global 400 for a mistyped query value names that parameter's own values»
- accepted: AUTO-20261208-4 ← docs/backlog/proposals/2026-12-08-analyst.md#4 «No Russian card word reads as an `UNKNOWN` constant»
- accepted: AUTO-20261208-5 ← docs/backlog/proposals/2026-12-08-user.md#1 «Read the garment words a model uses for ordinary items»
- accepted: AUTO-20261208-6 ← docs/backlog/proposals/2026-12-08-user.md#2 «Read the pattern nouns a model uses: stripes, solid, plaid, polka dot»
- accepted: AUTO-20261208-7 ← docs/backlog/proposals/2026-12-08-user.md#3 «A why line about two patterns says when one pattern is not known»
- accepted: AUTO-20261208-8 ← docs/backlog/proposals/2026-12-08-user.md#4 «One trailing full stop on a card value is not part of it»

## 2026-12-09
- accepted: AUTO-20261209-1 ← docs/backlog/proposals/2026-12-02-summary.md#1 «Test that a 2xx body that fails to read becomes ApiError NETWORK»
- accepted: AUTO-20261209-2 ← issue#205#1 «A malformed body to POST /cards/parse is answered with a message about the card answer, not about item status»
- accepted: AUTO-20261209-3 ← issue#210#1 «Make a read-modify-write of one item atomic in the catalogue (status change vs card edit)»
- accepted: AUTO-20261209-4 ← docs/backlog/proposals/2026-12-09-analyst.md#2 «A full-card edit refuses a field sent as UNKNOWN, in the domain»
- accepted: AUTO-20261209-5 ← docs/backlog/proposals/2026-12-09-analyst.md#3 «The combination rules never read an item's cut»
- accepted: AUTO-20261209-6 ← docs/backlog/proposals/2026-12-09-analyst.md#4 «An item keeps its cut through a status change, archive and restore over HTTP»
- accepted: AUTO-20261209-7 ← docs/backlog/proposals/2026-12-09-analyst.md#5 «The token check also reads the client's .ts files»
- not taken (not a small checkable task; the summary re-proposes it): docs/backlog/proposals/2026-12-09-analyst.md#1 «An archived item is not wearable and offers no status moves»: path api/openapi.yaml is protected, visual, or build/test/contract configuration
- accepted: AUTO-20261209-8 ← docs/backlog/proposals/2026-12-09-user.md#1 «Draw trousers down to the inseam their size gives»
- accepted: AUTO-20261209-9 ← docs/backlog/proposals/2026-12-09-user.md#2 «Refuse a garment size key the contract does not know»
- accepted: AUTO-20261209-10 ← docs/backlog/proposals/2026-12-09-user.md#3 «A garment girth given in centimetres is refused with a hint»
- accepted: AUTO-20261209-11 ← docs/backlog/proposals/2026-12-09-user.md#4 «Show the cut on the item details when it is known»
- accepted: AUTO-20261209-12 ← docs/backlog/proposals/2026-12-09-user.md#5 «A why line about strictness does not say «не известно стиль»»
- accepted: AUTO-20261209-13 ← issue#219#1 «Refuse collection names that are only invisible or control characters»
- accepted: AUTO-20261209-14 ← docs/backlog/tech-debt/2026-12-09-WR-119-1.md#1 «Give CollectionBook a list of every collection's view»
- accepted: AUTO-20261209-15 ← docs/backlog/tech-debt/2026-12-09-WR-119-2.md#1 «Make creating a collection atomic, so two concurrent creates cannot overwrite each other»
- accepted: AUTO-20261209-16 ← docs/backlog/tech-debt/2026-12-09-AUTO-20261209-3-1.md#1 «Record a status change in the history in the same order the catalogue applied it»
- accepted: AUTO-20261209-17 ← issue#222#1 «Collection names that differ only by a leading/trailing format character do not clash»
- accepted: AUTO-20261209-18 ← docs/backlog/tech-debt/2026-12-09-AUTO-20261209-15-1.md#1 «Make renaming a collection atomic, so a concurrent create or rename cannot take the same name»

## 2026-12-10
- not taken (not a small checkable task; the summary re-proposes it): docs/backlog/tech-debt/2026-12-09-WR-121-1.md#1 «Answer DuplicateItem as 409 instead of 500»: path api/openapi.yaml is protected, visual, or build/test/contract configuration
- accepted: AUTO-20261210-1 ← docs/backlog/tech-debt/2026-12-09-AUTO-20261209-13-1.md#1 «Test that collection names of only invisible or control characters are refused»
- accepted: AUTO-20261210-2 ← docs/backlog/proposals/2026-12-09-summary.md#1 «An archived item is sent as not wearable and with no status moves»
- accepted: AUTO-20261210-3 ← docs/backlog/proposals/2026-12-09-summary.md#2 «Answer DuplicateItem after the id retries as 409, not 500»
- accepted: AUTO-20261210-4 ← docs/backlog/tech-debt/2026-12-10-AUTO-20261209-18-1.md#1 «Make adding and removing an item of a collection atomic, so two concurrent changes cannot lose one»
- accepted: AUTO-20261210-5 ← issue#229#1 «Keep a deleted collection deleted when an add or remove of an item races the delete»
- accepted: AUTO-20261210-6 ← docs/backlog/tech-debt/2026-12-10-AUTO-20261210-5-1.md#1 «Test that a deleted collection stays deleted while items are added and removed»
- accepted: AUTO-20261210-7 ← docs/backlog/proposals/2026-12-10-analyst.md#1 «GET /collections never answers 404 when a collection is deleted while the list is built»
- accepted: AUTO-20261210-8 ← docs/backlog/proposals/2026-12-10-analyst.md#2 «A collection change is answered from the collection it changed, not from a second read»
- accepted: AUTO-20261210-9 ← docs/backlog/proposals/2026-12-10-analyst.md#3 «Test that no domain exception reaches the client as a 500»
- accepted: AUTO-20261210-10 ← docs/backlog/proposals/2026-12-10-analyst.md#4 «POST /items refuses a key the NewItem card does not declare»
- accepted: AUTO-20261210-11 ← docs/backlog/proposals/2026-12-10-analyst.md#5 «Collect the answers the server sends that the contract does not list, in one report for Aika»
- accepted: AUTO-20261210-12 ← docs/backlog/proposals/2026-12-10-user.md#1 «Say an archived item is in the archive, not that it does not exist»
- accepted: AUTO-20261210-13 ← docs/backlog/proposals/2026-12-10-user.md#2 «Say a restored id is already in the wardrobe, not that it does not exist»
- accepted: AUTO-20261210-14 ← docs/backlog/proposals/2026-12-10-user.md#3 «Name the existing collection by its own name when a new name is taken»
- accepted: AUTO-20261210-15 ← docs/backlog/proposals/2026-12-10-user.md#4 «Refuse an item name longer than 80 characters»

## 2026-12-11
- not taken (not a small checkable task; the summary re-proposes it): issue#246#1 «A collection name with an unpaired surrogate is accepted»: description empty or longer than ~1500 tokens
- accepted: AUTO-20261211-1 ← issue#249#1 «Trim no-break spaces at the edges of a collection name»
- accepted: AUTO-20261211-2 ← docs/backlog/proposals/2026-12-11-analyst.md#1 «Client: Russian titles for DUPLICATE_NAME, UNKNOWN_COLLECTION and INCOMPLETE_CARD»
- accepted: AUTO-20261211-3 ← docs/backlog/proposals/2026-12-11-analyst.md#2 «POST /items refuses a null inside seasons instead of dropping it»
- accepted: AUTO-20261211-4 ← docs/backlog/proposals/2026-12-11-analyst.md#3 «Screenshot one catalogue entry with --entry»
- accepted: AUTO-20261211-5 ← docs/backlog/proposals/2026-12-11-analyst.md#4 «CategoryTabs writes a tab's count like StatTile, «1 234»»
- accepted: AUTO-20261211-6 ← docs/backlog/proposals/2026-12-11-user.md#1 «The SEASON tick of an outfit names the season every item shares»
- accepted: AUTO-20261211-7 ← docs/backlog/proposals/2026-12-11-user.md#2 «StatTile's label agrees with its number»
- accepted: AUTO-20261211-8 ← docs/backlog/proposals/2026-12-11-user.md#3 «Pin that a casual scarf with office clothes stays a formality clash, and record it»
- accepted: AUTO-20261211-9 ← docs/backlog/tech-debt/2026-12-11-WR-134-1.md#1 «Move the move-words table into statusSwitch.ts»

## 2026-12-12
- accepted: AUTO-20261212-1 ← docs/backlog/proposals/2026-12-11-summary.md#1 «Refuse a collection name that holds a lone UTF-16 surrogate»
- accepted: AUTO-20261212-2 ← issue#269#1 «Resolve unknown routes in App's go/reset, so the history never holds an unregistered route»
- not taken (not a small checkable task; the summary re-proposes it): docs/backlog/tech-debt/2026-12-12-WR-143-1.md#1 «Let Chip show a status dot inside the pill, as the mockup «2 · Шкаф» does»: path docs/design/DESIGN.md is protected, visual, or build/test/contract configuration
- accepted: AUTO-20261212-3 ← docs/backlog/tech-debt/2026-12-12-WR-146-2.md#1 «Wire the item card's «все N» to the outfit builder and load the item by GET /items/{id}»
- accepted: AUTO-20261212-4 ← docs/backlog/tech-debt/2026-12-12-WR-146-3.md#1 «Remove or reuse describeItem now that the item card shows chips»
- not taken (not a small checkable task; the summary re-proposes it): docs/backlog/tech-debt/2026-12-12-WR-146-1.md#1 «Let StatusBadge carry «с 1 декабря» inside the pill, as the mockup «5 · Карточка вещи» does»: path docs/design/DESIGN.md is protected, visual, or build/test/contract configuration
- accepted: AUTO-20261212-5 ← docs/backlog/proposals/2026-12-12-analyst.md#1 «The item card's ✓ partner is one the server lets you wear with the item»
- accepted: AUTO-20261212-6 ← docs/backlog/proposals/2026-12-12-analyst.md#2 «The item card keeps «since» when one partner check fails»
- accepted: AUTO-20261212-7 ← docs/backlog/proposals/2026-12-12-analyst.md#3 «The avatar's default outfit prefers what the server calls wearable»
- accepted: AUTO-20261212-8 ← docs/backlog/proposals/2026-12-12-analyst.md#4 «The outfit of the day also says why it suits the occasion and the weather (вид проверяет Aika)»
- accepted: AUTO-20261212-9 ← docs/backlog/proposals/2026-12-12-analyst.md#5 «Home says the weather is a guess until it is chosen (вид проверяет Aika)»
- accepted: AUTO-20261212-10 ← docs/backlog/tech-debt/2026-12-12-WR-144-1.md#1 «Key WhyItFits lines by position, not by rule title»
- accepted: AUTO-20261212-11 ← docs/backlog/proposals/2026-12-12-user.md#1 «A T-shirt's short sleeve is not "рукав короче"»
- accepted: AUTO-20261212-12 ← docs/backlog/proposals/2026-12-12-user.md#2 «Draft an ADR for Aika: a knit top over a shirt is one outfit»
- accepted: AUTO-20261212-13 ← docs/backlog/proposals/2026-12-12-user.md#3 «The garment word of a card answer also names the cut (domain only)»
- accepted: AUTO-20261212-14 ← issue#276#1 «Calendar: do not crash on the last months of year 9999»
- accepted: AUTO-20261212-15 ← issue#280#1 «Keep one device-today helper for the client screens»

## 2026-12-13
- accepted: AUTO-20261213-1 ← docs/backlog/proposals/2026-12-12-summary.md#1 «Test that WhyItFits keys lines by position and the builder shows one list»
- accepted: AUTO-20261213-2 ← docs/backlog/proposals/2026-12-12-summary.md#2 «Chip draws the status dot inside the pill (вид проверяет Aika)»
- accepted: AUTO-20261213-3 ← docs/backlog/proposals/2026-12-12-summary.md#3 «StatusBadge says «с 1 декабря» inside the pill (вид проверяет Aika)»
- accepted: AUTO-20261213-4 ← docs/backlog/tech-debt/2026-12-13-AUTO-20261212-14-1.md#1 «Test that the calendar shows only months its grid can draw»
- accepted: AUTO-20261213-5 ← docs/backlog/proposals/2026-12-13-analyst.md#1 «The trip screen shows and takes a plan only for the choices it was asked with»
- accepted: AUTO-20261213-6 ← docs/backlog/proposals/2026-12-13-analyst.md#2 «The wardrobe screen's status chips draw their dot through Chip's own status prop»
- accepted: AUTO-20261213-7 ← docs/backlog/proposals/2026-12-13-user.md#1 «Refuse a body key that `POST /outfits/fit` does not know»
- accepted: AUTO-20261213-8 ← docs/backlog/proposals/2026-12-13-user.md#2 «Refuse a query parameter that today's outfits and the suggestions do not know»
- accepted: AUTO-20261213-9 ← docs/backlog/proposals/2026-12-13-user.md#3 «List the recently worn items on the FRESH line of the repeat check»
- accepted: AUTO-20261213-10 ← docs/backlog/proposals/2026-12-13-user.md#4 «Say «на днях в таком сочетании не надевала», not «давно не надевали»»
- accepted: AUTO-20261213-11 ← docs/backlog/proposals/2026-12-13-user.md#5 «Refuse a body key that `POST /trips/plan` does not know»
- accepted: AUTO-20261213-12 ← issue#301#1 «Name an empty body key on `POST /outfits/fit` without an empty `fields` entry»

## 2026-12-14
- not taken (not a small checkable task; the summary re-proposes it): issue#312#1 «Contract: add additionalProperties: false to DressRequest and DressItem»: path api/openapi.yaml is protected, visual, or build/test/contract configuration
- accepted: AUTO-20261214-1 ← issue#317#1 «ArchUnit: the ChangeStatus rule also catches a `ChangeStatus::new` method reference»
- accepted: AUTO-20261214-2 ← docs/backlog/proposals/2026-12-14-analyst.md#1 «Refuse an item status or card value sent as a number or a digit string»
- accepted: AUTO-20261214-3 ← docs/backlog/proposals/2026-12-14-analyst.md#2 «Refuse a key the price body does not know»
- accepted: AUTO-20261214-4 ← docs/backlog/proposals/2026-12-14-analyst.md#3 «Refuse a measurement key the avatar does not know»
- accepted: AUTO-20261214-5 ← docs/backlog/proposals/2026-12-14-user.md#1 «A ticked why line does not open with an item compared with itself»
- accepted: AUTO-20261214-6 ← docs/backlog/proposals/2026-12-14-user.md#2 «The avatar never says a garment fits where the server measured nothing»
- accepted: AUTO-20261214-7 ← issue#328#1 «Refuse an enum name in a request body that has leading or trailing whitespace»

## 2026-12-15
- accepted: AUTO-20261215-1 ← docs/backlog/proposals/2026-12-14-summary.md#1 «Pin that /avatar/dress refuses an unknown key the contract does not forbid yet»
- accepted: AUTO-20261215-2 ← docs/backlog/tech-debt/2026-12-14-AUTO-20261201-10-1.md#1 «Add tests for slugs of names typed with decomposed accent marks»
- accepted: AUTO-20261215-3 ← docs/backlog/tech-debt/2026-12-15-AUTO-20261129-3-1.md#1 «Add tests for anchor-aware missing types in Suggest»
- accepted: AUTO-20261215-4 ← docs/backlog/proposals/2026-12-15-analyst.md#1 «A coat without a size is drawn with room for the clothes under it (вид проверяет Aika)»
- accepted: AUTO-20261215-5 ← docs/backlog/proposals/2026-12-15-analyst.md#2 «The contract's check names, check codes and occasions are the domain's»
- accepted: AUTO-20261215-6 ← docs/backlog/proposals/2026-12-15-analyst.md#3 «ArchUnit: only `Today` turns the clock into a day»
- accepted: AUTO-20261215-7 ← docs/backlog/proposals/2026-12-15-analyst.md#4 «Say «Вещь сейчас не в шкафу», not «не чистая», when the server refuses an item that is away»
- accepted: AUTO-20261215-8 ← docs/backlog/proposals/2026-12-15-analyst.md#5 «One wording of a failed call for every screen»
- accepted: AUTO-20261215-9 ← docs/backlog/proposals/2026-12-15-user.md#1 «A hedged card type stays unknown instead of being read by its last word»
- accepted: AUTO-20261215-10 ← docs/backlog/proposals/2026-12-15-user.md#2 «Count «days since last worn» to today when the period asked ends after today»
- accepted: AUTO-20261215-11 ← docs/backlog/proposals/2026-12-15-user.md#3 «Logging the same outfit twice on one day keeps one event»
- accepted: AUTO-20261215-12 ← docs/backlog/proposals/2026-12-15-user.md#4 «Read a singular `season:` key as `seasons`»
- accepted: AUTO-20261215-13 ← issue#351#1 «Strip a value's Markdown emphasis only when it wraps the whole value»

## 2026-12-16
- accepted: AUTO-20261216-1 ← issue#356#1 «Read a key or value wrapped in mirrored mixed emphasis (`**_x_**`, `_**x**_`)»
- accepted: AUTO-20261216-2 ← issue#357#1 «Leave seasons unknown with a doubt when the seasons value has no season word»
- accepted: AUTO-20261216-3 ← docs/backlog/tech-debt/2026-12-16-AUTO-20261214-7-1.md#1 «Add committed tests for refusing a padded enum name in a request body»
- accepted: AUTO-20261216-4 ← docs/backlog/tech-debt/2026-12-16-AUTO-20261213-12-1.md#1 «Test that POST /outfits/fit refuses an empty body key within the contract»
- accepted: AUTO-20261216-5 ← docs/backlog/proposals/2026-12-16-analyst.md#1 «Every reason about an unknown colour names the item as `<name> (<id>)`, written in one place»
- accepted: AUTO-20261216-6 ← docs/backlog/proposals/2026-12-16-analyst.md#2 «ArchUnit: only `MatchConfig` builds the combination rules the server judges with»
- accepted: AUTO-20261216-7 ← docs/backlog/proposals/2026-12-16-analyst.md#3 «Read a card line with a numbered list marker (`1. type: skirt`)»
- accepted: AUTO-20261216-8 ← docs/backlog/proposals/2026-12-16-analyst.md#4 «Test that the garment words and fixture lists of `docs/cards.md` are what the parser reads»
- not taken (not a small checkable task; the summary re-proposes it): issue#367#1 «Make app:test re-run when the client fixture file changes»: path app/build.gradle is protected, visual, or build/test/contract configuration
- accepted: AUTO-20261216-9 ← docs/backlog/proposals/2026-12-16-user.md#1 «A sized garment that fits says «по меркам замечаний нет», not «размер не указан»»
- accepted: AUTO-20261216-10 ← docs/backlog/proposals/2026-12-16-user.md#2 «A dress is not «в бёдрах свободно»: its hips are checked for too tight only»
- accepted: AUTO-20261216-11 ← docs/backlog/proposals/2026-12-16-user.md#3 «A temperature chip keeps the «снег» toggle the person set, while it is at or below zero»
- accepted: AUTO-20261216-12 ← docs/backlog/proposals/2026-12-16-user.md#4 «The item details say «не указаны» for an item with no seasons, not an empty value»
- accepted: AUTO-20261216-13 ← docs/backlog/tech-debt/2026-12-16-AUTO-20261203-11-1.md#1 «Make the oversized form body test independent of when the server closes the socket»

## 2026-12-17
- accepted: AUTO-20261217-1 ← docs/backlog/proposals/2026-12-16-summary.md#1 «Record that app:test does not track the client fixture file and how to re-run it»
- accepted: AUTO-20261217-2 ← docs/backlog/proposals/2026-12-17-analyst.md#1 «Blue denim is not an accent colour, as it is neutral for the pair rule»
- accepted: AUTO-20261217-3 ← docs/backlog/proposals/2026-12-17-analyst.md#2 «The why line does not call blue jeans «нейтральный цвет»»
- accepted: AUTO-20261217-4 ← docs/backlog/proposals/2026-12-17-user.md#1 «Read `navy blue` as the colour NAVY»
- accepted: AUTO-20261217-5 ← docs/backlog/proposals/2026-12-17-user.md#2 «Read a fabric value marked `100%` as that fabric»
- accepted: AUTO-20261217-6 ← docs/backlog/proposals/2026-12-17-user.md#3 «Read the key `material` as `fabric`»

## 2026-12-18
- accepted: AUTO-20261218-1 ← docs/backlog/proposals/2026-12-18-analyst.md#1 «No tracked png in the client outside `client/assets/`, and no raw camera, AVIF or video file anywhere»
- accepted: AUTO-20261218-2 ← docs/backlog/proposals/2026-12-18-analyst.md#2 «Read a season phrase written with a space or a hyphen alike, and «круглый год»'s near phrases»
- accepted: AUTO-20261218-3 ← docs/backlog/proposals/2026-12-18-analyst.md#3 «Test that the Russian keys, season phrases and fibres listed in `docs/cards.md` are what the parser reads»
- accepted: AUTO-20261218-4 ← docs/backlog/proposals/2026-12-18-analyst.md#4 «Read the Russian keys `сезонность` as `seasons` and `состав` as `fabric`»
- accepted: AUTO-20261218-5 ← docs/backlog/proposals/2026-12-18-analyst.md#5 «Drop curly single quotes around a card value, and emphasis inside the quotes»
- accepted: AUTO-20261218-6 ← docs/backlog/tech-debt/2026-12-18-AUTO-20261207-3-1.md#1 «Let ItemNotClean and OutfitProblem.NotClean share one table of where an item is»
- accepted: AUTO-20261218-7 ← docs/backlog/proposals/2026-12-18-user.md#2 «The empty outfit of the day says «для повода», not «нет чистой обуви» when the shoes are clean»
- accepted: AUTO-20261218-8 ← docs/backlog/proposals/2026-12-18-user.md#3 «A status body with an unknown key names that key»
- accepted: AUTO-20261218-9 ← docs/backlog/proposals/2026-12-18-user.md#4 «A missing parameter of today's outfit says what to send»
- accepted: AUTO-20261218-10 ← docs/backlog/proposals/2026-12-18-user.md#5 «A trip return refused for its status names the item and the statuses as words»
- accepted: AUTO-20261218-11 ← docs/backlog/proposals/2026-12-18-user.md#6 «A score line names a patterned item by name, not by its slug»
- not taken (not a small checkable task; the summary re-proposes it): docs/backlog/proposals/2026-12-18-user.md#1 «SPORT asks for one sports item and EVENING for one formal item»: path api/openapi.yaml is protected, visual, or build/test/contract configuration

## 2026-12-19
- accepted: AUTO-20261219-1 ← docs/backlog/proposals/2026-12-18-summary.md#1 «Search and collection names compose decomposed «й» and «ё» through one domain helper»
- accepted: AUTO-20261219-2 ← docs/backlog/proposals/2026-12-18-summary.md#2 «SPORT asks for one sports item and EVENING for one formal item, with the existing codes»
- accepted: AUTO-20261219-3 ← docs/backlog/tech-debt/2026-12-19-AUTO-20261209-7-1.md#1 «Make the oversized-form-body test robust to the server closing the connection early»
- accepted: AUTO-20261219-4 ← docs/backlog/proposals/2026-12-19-analyst.md#1 «Drop a card value's trailing full stop outside quotes or emphasis too, and before repeated values are compared»
- accepted: AUTO-20261219-5 ← docs/backlog/proposals/2026-12-19-analyst.md#2 «The reason about an unknown pattern names the item as `<name> (<id>)`»
- accepted: AUTO-20261219-6 ← docs/backlog/proposals/2026-12-19-analyst.md#3 «Test that a brand line in a text fixture holds only an invented word»
- accepted: AUTO-20261219-7 ← issue#434#1 «A garment length or sleeve near the int limit overflows the hem to a negative y»
- accepted: AUTO-20261219-8 ← docs/backlog/proposals/2026-12-19-user.md#1 «Read more everyday tops and bottoms as garment words»
- accepted: AUTO-20261219-9 ← docs/backlog/proposals/2026-12-19-user.md#2 «Read more everyday shoes, outerwear and accessories as garment words»
- not taken (not a small checkable task; the summary re-proposes it): docs/backlog/proposals/2026-12-19-user.md#3 «Say that an avatar size is the garment's own measurement, not a shop's body chart»: path api/openapi.yaml is protected, visual, or build/test/contract configuration
- not taken (not a small checkable task; the summary re-proposes it): issue#438#1 «Contract: GarmentSize girths say minimum 1, the server refuses below 300 mm»: path api/openapi.yaml is protected, visual, or build/test/contract configuration; description empty or longer than ~1500 tokens
- not taken (not a small checkable task; the summary re-proposes it): issue#442#1 «The item card names a T-shirt «Верх»: the cut is not among its chips (and `describeItem` is used by no screen)»: description empty or longer than ~1500 tokens

## 2026-12-20
- accepted: AUTO-20261220-1 ← docs/backlog/proposals/2026-12-19-summary.md#1 «The item details show the cut as a chip after the type, when it is known»
- accepted: AUTO-20261220-2 ← docs/backlog/proposals/2026-12-19-summary.md#2 «Drop CollectionStore from CollectionsController, list collections through CollectionBook.all()»
- accepted: AUTO-20261220-3 ← docs/backlog/proposals/2026-12-19-summary.md#3 «A garment size is the garment's own measurement: say it in the javadoc and pin it with a test»
- accepted: AUTO-20261220-4 ← docs/backlog/proposals/2026-12-20-analyst.md#1 «Test that a domain exception handled only by a scoped handler is raised only inside that scope»
- accepted: AUTO-20261220-5 ← docs/backlog/proposals/2026-12-20-analyst.md#2 «Say why «+» still opens the builder now that the add-item screen exists»
- accepted: AUTO-20261220-6 ← docs/backlog/proposals/2026-12-20-analyst.md#3 «The wardrobe's «Где вещи сейчас» chips draw their status dot through `Chip status` (вид проверяет Aika)»
- accepted: AUTO-20261220-7 ← docs/backlog/proposals/2026-12-20-analyst.md#4 «Draft an ADR for Aika naming Strategy and Composite for the combination rules»
- accepted: AUTO-20261220-8 ← docs/backlog/proposals/2026-12-20-user.md#1 «The builder says when a clashing pair is only the first one»
- accepted: AUTO-20261220-9 ← docs/backlog/proposals/2026-12-20-user.md#2 «The add-item field speaks as Aika's mockup does: «Вставь сохранённый ответ…»»
- accepted: AUTO-20261220-10 ← docs/backlog/proposals/2026-12-20-user.md#3 «The add-item screen says what answer to paste»
- accepted: AUTO-20261220-11 ← docs/backlog/proposals/2026-12-20-user.md#4 «The name row of the add-item draft has one title, not two»

## 2026-12-21
- accepted: AUTO-20261221-1 ← docs/backlog/proposals/2026-12-20-summary.md#1 «Edit and add both answer 400 for an item name over 80 characters»
- accepted: AUTO-20261221-2 ← docs/backlog/proposals/2026-12-20-summary.md#2 «Client: «Это название уже занято» and «Такой подборки нет», «Не заполнено» stays»
- accepted: AUTO-20261221-3 ← issue#471#1 «Let the screenshot script accept AUTO-YYYYMMDD-N task ids»
