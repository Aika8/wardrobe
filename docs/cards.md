# Item cards from a model answer

Version 1 makes no model calls (intent 01). A vision model **would** look at a photo of an item and answer with a
card; here we fix the format we will ask for and keep saved, invented answers as text fixtures in
`domain/src/test/resources/cards/`. The parser tasks (WR-012, WR-013, WR-014) test against them.

## The format we ask the model for

One `key: value` per line, these seven keys, in this order:

| Key | Value | Domain type |
|---|---|---|
| `type` | one of `top, bottom, dress, outerwear, shoes, accessory` | `ItemType` |
| `colour` | one of `black, white, grey, navy, beige, brown, red, pink, orange, yellow, green, blue, purple` | `Colour` |
| `pattern` | one of `plain, striped, checked, floral, dotted, printed` | `Pattern` |
| `fabric` | one of `cotton, linen, wool, silk, denim, leather, knit, synthetic` | `Fabric` |
| `seasons` | one or more of `winter, spring, summer, autumn`, comma-separated | `Season` |
| `formality` | one of `sport, casual, smart_casual, business, formal` | `Formality` |
| `name` | a short free-text name of the item | text |

Values are the English enum words; keys and values are case-insensitive and whitespace around them is trimmed.
A `seasons` value that is wholly one season phrase reads as the seasons it names (AUTO-20261206-9): `all`,
`all seasons`, `all-season`, `year-round`, `круглый год`, `все сезоны` and `всесезонный` (every form) are all four
seasons, `демисезонный` (every form) is spring and autumn; a phrase mixed with other words (`winter, all`) stays unknown.
The name is free text and is kept as written (trimmed), in any language.
The fibres `polyester`, `acrylic`, `nylon` (`полиэстер`, `акрил`, `нейлон`) read as fabric `synthetic`; viscose and
blends (`cotton, polyester`, `polyester blend`) stay unknown (AUTO-20261206-11).

## What real answers look like around it

A model does not always answer in the format. The fixtures cover what we expect to meet:

- the clean format, with any letter case and extra spaces;
- the card wrapped in a Markdown code fence, with a sentence before and after it;
- values in Russian («синий», «хлопок», «зима, весна») instead of the English words;
- keys in Russian (`тип`, `цвет`, `узор`/`рисунок`, `ткань`/`материал`, `сезон`/`сезоны`, `формальность`, `название`), read as the English key (`цвет` and `colour` in one answer conflict); `стиль` and `имя` are not keys (AUTO-20261206-10);
- a key left out (no `fabric` line);
- a garbled value (`colour: blueish ?`) — not a word of the list in either language;
- one key given twice with different values;
- keys we did not ask for (`brand: …`, `size: …`, `confidence: …`) — ignored;
- a value in quotes, `name: "White tee"` — the quotes are dropped;
- each line written as a sentence, `colour: white.` — one trailing full stop is dropped from every value but `name`, which is kept as written; `white..`, a lone `.` and `white!` stay unknown (AUTO-20261208-8);
- an empty answer.

The Russian words the app itself shows on a card (`client/src/labels.ts`) are read too, so a word copied from a
card back into an answer is understood (AUTO-20261204-3):

| Words (Russian) | Reads as |
|---|---|
| `торжественный`, `торжественная`, `торжественное`, `торжественные` (as well as `официальный` in every form) | formality `FORMAL` |
| `джинса` (as well as `деним`) | fabric `DENIM` |

American spellings are the same words, not guesses: the key `color` is `colour` (so `colour: grey` and
`color: gray` on two lines conflict), `gray` is `GREY`, `fall` is `AUTUMN`, and a formality may use a space or a
hyphen for `_` (`smart casual`, `Smart-casual`); a near word (`greyish`) or seasons joined by `/` stay unknown.

The pattern nouns a model often writes instead of the adjective are read as the pattern they name, as a whole
value only: `stripes`, `stripe` → `STRIPED`; `solid` → `PLAIN`; `plaid`, `check`, `checks`, `checkered`, `chequered` →
`CHECKED`; `polka dot`, `polka dots`, `dots` → `DOTTED`; `print`, `принт` → `PRINTED` — while `floral print`,
`small checks` and `полоски` stay unknown (AUTO-20261208-6).

A value the answer lacks, garbles, or gives twice differently stays **unknown** — never guessed and never "the first
one wins" (intent 01, invariant 5).

## The `.expected` files

Each fixture `NN-short-name.txt` has a sibling `NN-short-name.expected`: the card a correct parser produces. Exactly
seven lines, one `key: value` per key, in the order of the table above, keys in lower case:

- `colour`, `pattern`, `fabric`: the enum word in upper case, or `UNKNOWN`;
- `type`, `formality`: the enum word in upper case (`SMART_CASUAL`), or `?` when unknown (these enums have no
  `UNKNOWN`);
- `seasons`: the enum words in upper case in enum order (`WINTER,SPRING,SUMMER,AUTUMN`), joined by a comma with no
  space; `?` when unknown;
- `name`: the name as written, trimmed; `?` when unknown. A name may be the word "Unknown" if the model wrote that.

Files are UTF-8, end with a newline; the empty answer is an empty file.

## The fixtures

These files are append-only once merged: add new ones, never change these.

| Fixture | What it shows |
|---|---|
| `01-clean-wool-coat.txt` | clean answer, lower case |
| `02-clean-striped-top.txt` | clean answer, keys and values capitalised |
| `03-clean-linen-trousers.txt` | clean answer, extra spaces around keys and values, no space after a colon, seasons out of order |
| `04-fenced-silk-dress.txt` | card inside a Markdown code fence, a sentence before and after |
| `05-russian-cotton-shirt.txt` | Russian values for colour, fabric and seasons; a Russian name |
| `06-missing-fabric-sneakers.txt` | no `fabric` line → `fabric: UNKNOWN` |
| `07-garbled-colour-scarf.txt` | `colour: blueish ?` → `colour: UNKNOWN` |
| `08-doubled-colour-skirt.txt` | `colour` twice (red, then pink) → `colour: UNKNOWN` |
| `09-extra-keys-knit-sweater.txt` | extra keys `brand` (an invented word), `size`, `confidence` — ignored |
| `10-empty-answer.txt` | empty answer → every field unknown |
| `11-russian-neuter-coat.txt` | Russian values agreed with a neuter noun (`бежевое`, `однотонное`, `повседневное`) |
| `12-markdown-list-jeans.txt` | every line a Markdown list item (`- type: bottom`) — the marker is dropped, the card reads clean |

## Garment words

A real model names the garment ("skirt", "hoodie", «ботинки») rather than the enum word. The `type` value is read
with this table as well as with the enum words and the Russian words of WR-013 (WR-106; the parser follows it from
WR-114). Matching is the same as for every other value: exact words after trimming and lower-casing (and «ё» read
as «е»); a word in no table stays unknown — never the closest match.

| Words (English, singular and plural) | Words (Russian, singular and plural) | `ItemType` |
|---|---|---|
| shirt, shirts, blouse, blouses, t-shirt, t-shirts, sweater, sweaters, jumper, jumpers, hoodie, hoodies, cardigan, cardigans, tops, tee, tees, turtleneck, turtlenecks | рубашка, рубашки, блузка, блузки, футболка, футболки, свитер, свитера, джемпер, джемперы, худи, кардиган, кардиганы, топ, топы, водолазка, водолазки | `TOP` |
| trousers, jeans, skirt, skirts, shorts, leggings, joggers | брюки, джинсы, юбка, юбки, шорты, леггинсы, лосины | `BOTTOM` |
| dress, dresses | платье, платья | `DRESS` |
| coat, coats, jacket, jackets, trench, trenches, raincoat, raincoats, blazer, blazers, puffer, puffers, parka, parkas | пальто, куртка, куртки, тренч, тренчи, плащ, плащи, пиджак, пиджаки, жакет, жакеты, блейзер, блейзеры, пуховик, пуховики, шуба, шубы | `OUTERWEAR` |
| shoe, shoes, boot, boots, sneaker, sneakers, sandal, sandals, trainers, heel, heels, loafer, loafers | туфля, туфли, ботинок, ботинки, кроссовка, кроссовки, кроссовок, сапог, сапоги, лоферы, кеды | `SHOES` |
| bag, bags, scarf, scarves, belt, belts, hat, hats, tote, totes, clutch, clutches, cap, caps, beanie, beanies, glove, gloves | сумка, сумки, шарф, шарфы, ремень, ремни, шапка, шапки, клатч, клатчи, кепка, кепки, перчатки | `ACCESSORY` |

Words with one form only (jeans, trousers, shorts, брюки, джинсы, шорты, худи, пальто) are listed once. Some words of
AUTO-20261208-5 are listed in the plural only (leggings, joggers, trainers, леггинсы, лосины, лоферы, кеды, перчатки):
a singular not in the table stays unknown. A blazer («пиджак», «жакет», «блейзер») is `OUTERWEAR`; `vest` is in no row
(an undershirt or a sleeveless jacket) and stays unknown. «платье» is
already in WR-013's Russian table (→ `DRESS`); it is repeated here only to keep the table whole — one word, one reading.

**Ambiguous words stay unknown** (`type: ?`), because one word may mean one item or two (a top and a bottom):
jumpsuit, jumpsuits, overalls, set, sets, комбинезон, комбинезоны, костюм, костюмы. The parser does not guess
between them; it reports the raw value as a doubt.

**Several words: the last word decides.** The whole value is looked up first (so «верхняя одежда» of WR-013 still
reads as one phrase). If it is in no table and has more than one word, only its last word is looked up, in the same
tables: "ankle boots" → boots → `SHOES`, "trench coat" → coat → `OUTERWEAR`, "denim jumpsuit" → jumpsuit → unknown,
«кожаные ботинки» → ботинки → `SHOES`. The earlier words are never looked up, and a last word in no table or in the
ambiguous list leaves `type` unknown. A value that hedges — a
comma, slash, semicolon, question mark or bracket, or a word such as or, and, not, maybe, или, и, не, может — is not
read by its last word: `type` stays unknown with a doubt.

## Fixtures of garment words

In `domain/src/test/resources/card-kinds/` (WR-106), kept apart from `cards/` so the tests of WR-012..014 do not
read answers their parser was not built for. Same format and rules as above; append-only once merged. Every key
except `type` uses English enum words, so the garment word is the only new vocabulary.

| Fixture | What it shows |
|---|---|
| `01-skirt.txt` | `type: skirt` → `BOTTOM` |
| `02-russian-hoodie.txt` | `type: худи` (Russian, one form) → `TOP` |
| `03-ankle-boots.txt` | `type: ankle boots` — two words, the last word decides → `SHOES` |
| `04-scarf.txt` | `type: scarf` → `ACCESSORY` |
| `05-cardigan.txt` | `type: Cardigan` (capitalised) → `TOP` |
| `06-jumpsuit.txt` | `type: jumpsuit` — ambiguous → `type: ?` |
| `07-trench-coat.txt` | `type: Trench` (capitalised) → `OUTERWEAR` |
| `08-russian-jeans.txt` | `type: джинсы` (Russian, plural only) → `BOTTOM` |
| `09-plural-sneakers.txt` | `type: sneakers` (English plural) → `SHOES` |
| `10-russian-suit.txt` | `type: костюм` — ambiguous → `type: ?` |
