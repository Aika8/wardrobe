// Route `sheet` ('#/sheet'): the component catalogue — every component of the UI kit with its variants, under its
// name (WR-126, ADR-0004). A developer page: no link leads to it. A component task appends one entry to SHEET;
// test/catalogue.test.mjs fails when a component is missing. scripts/look.mjs shoots each entry by its testID.
// Texts and items are invented. Draft — вид проверяет Aika.
import type React from 'react';
import { ScrollView, StyleSheet, Text, View } from 'react-native';
import { FitNote } from '../avatar/FitNote.tsx';
import { MeasureRow } from '../avatar/MeasureRow.tsx';
import { type Item, parseItems } from '../items.ts';
import { COLOUR_LABEL } from '../labels.ts';
import { collectionCard } from '../collections.ts';
import { monthGrid } from '../dates.ts';
import { BottomNav } from '../ui/BottomNav.tsx';
import { CalendarMonth } from '../ui/CalendarMonth.tsx';
import { Button } from '../ui/Button.tsx';
import { CategoryTabs } from '../ui/CategoryTabs.tsx';
import { Chip } from '../ui/Chip.tsx';
import { CollectionCard } from '../ui/CollectionCard.tsx';
import { ClothingDrawing } from '../ui/ClothingDrawing.tsx';
import { GARMENT_KINDS, type GarmentKind } from '../ui/garments.ts';
import { HelperTile } from '../ui/HelperTile.tsx';
import { ItemStrip } from '../ui/ItemStrip.tsx';
import { ItemThumb } from '../ui/ItemThumb.tsx';
import { NewCard } from '../ui/NewCard.tsx';
import { OutfitCanvas } from '../ui/OutfitCanvas.tsx';
import { PaperCard } from '../ui/PaperCard.tsx';
import { PaperDoll } from '../ui/PaperDoll.tsx';
import { RoundAction } from '../ui/RoundAction.tsx';
import { ScreenTitle } from '../ui/ScreenTitle.tsx';
import { SectionTitle } from '../ui/SectionTitle.tsx';
import { StatTile } from '../ui/StatTile.tsx';
import { StatusBadge } from '../ui/StatusBadge.tsx';
import { StatusDot } from '../ui/StatusDot.tsx';
import { StatusSwitch } from '../ui/StatusSwitch.tsx';
import { TextField } from '../ui/TextField.tsx';
import { tokens } from '../ui/tokens.ts';
import { WeatherStrip } from '../ui/WeatherStrip.tsx';
import { WhyItFits } from '../ui/WhyItFits.tsx';
import { CITY } from '../weather.ts';

const nothing = () => {};

const STATUSES = ['CLEAN', 'IN_WASH', 'IN_REPAIR', 'ON_TRIP'] as const;

/** Invented items for the thumbs (the catalogue never loads data). */
const SAMPLE: Pick<Item, 'name' | 'type' | 'colour' | 'status'>[] = [
  { name: 'Рубашка', type: 'TOP', colour: 'WHITE', status: 'CLEAN' },
  { name: 'Брюки', type: 'BOTTOM', colour: 'NAVY', status: 'IN_WASH' },
  { name: 'Платье', type: 'DRESS', colour: 'GREEN', status: 'ON_TRIP' },
  { name: 'Сумка', type: 'ACCESSORY', colour: 'YELLOW', status: 'IN_REPAIR' },
];

/** The item colours a drawing can take (all but UNKNOWN): ClothingDrawing shows each kind in a different one. */
const ITEM_COLOURS = Object.keys(COLOUR_LABEL).filter((c) => c !== 'UNKNOWN');

/** Striped drawings (pattern STRIPED, ADR-0005): light and dark cloth, a top of each cut, and shoes (not striped). */
const STRIPED: [GarmentKind, string][] = [
  ['tee', 'WHITE'],
  ['tee', 'NAVY'],
  ['shirt', 'BLUE'],
  ['knit', 'RED'],
  ['dress', 'YELLOW'],
  ['shoes', 'WHITE'],
];

/** The home mockup's outfit of the day (invented items): coat, shirt, trousers, shoes, scarf. */
const OUTFIT = [
  { id: 'coat', name: 'Пальто', type: 'OUTERWEAR', colour: 'BEIGE' },
  { id: 'shirt', name: 'Рубашка', type: 'TOP', colour: 'WHITE' },
  { id: 'trousers', name: 'Брюки', type: 'BOTTOM', colour: 'NAVY' },
  { id: 'shoes', name: 'Ботинки', type: 'SHOES', colour: 'BROWN' },
  { id: 'scarf', name: 'Шарф', type: 'ACCESSORY', colour: 'RED' },
];

/** The builder mockup's strip (invented items): shirt, trousers in the wash, a dress in repair, a skirt. */
const STRIP: Item[] = parseItems([
  { id: 'shirt', name: 'Рубашка', type: 'TOP', cut: 'SHIRT', colour: 'WHITE', pattern: 'PLAIN', fabric: 'COTTON',
    seasons: ['SPRING'], formality: 'CASUAL', status: 'CLEAN', wearable: true },
  { id: 'trousers', name: 'Брюки', type: 'BOTTOM', colour: 'NAVY', pattern: 'PLAIN', fabric: 'WOOL',
    seasons: ['WINTER'], formality: 'BUSINESS', status: 'IN_WASH', wearable: false },
  { id: 'jeans', name: 'Джинсы', type: 'BOTTOM', colour: 'BLUE', pattern: 'PLAIN', fabric: 'DENIM',
    seasons: ['AUTUMN'], formality: 'CASUAL', status: 'IN_REPAIR', wearable: false },
  { id: 'skirt', name: 'Юбка', type: 'BOTTOM', colour: 'PINK', pattern: 'PLAIN', fabric: 'SILK',
    seasons: ['SUMMER'], formality: 'CASUAL', status: 'CLEAN', wearable: true },
  { id: 'jumper', name: 'Джемпер', type: 'TOP', cut: 'KNIT', colour: 'GREEN', pattern: 'STRIPED', fabric: 'KNIT',
    seasons: ['WINTER'], formality: 'CASUAL', status: 'CLEAN', wearable: true },
]);
/** An invented item of a sample collection (only what a thumb draws matters). */
const collItem = (id: string, type: string, colour: string, cut = 'UNKNOWN'): Item => ({
  id, name: id, type, colour, cut, pattern: 'PLAIN', fabric: 'COTTON', seasons: ['SUMMER'], formality: 'CASUAL',
  status: 'CLEAN', next: [], wearable: true,
});

/** The wardrobe mockup's three collections (invented items), as `collectionCard` lays them out: «+14», «+20», «+5». */
const COLLECTIONS = [
  { id: 'office', name: 'Офис', count: 17, preview: [
    collItem('Рубашка', 'TOP', 'WHITE', 'SHIRT'), collItem('Брюки', 'BOTTOM', 'NAVY'),
    collItem('Пальто', 'OUTERWEAR', 'BEIGE'), collItem('Ботинки', 'SHOES', 'BROWN'),
  ] },
  { id: 'weekend', name: 'Выходные', count: 23, preview: [
    collItem('Свитер', 'TOP', 'GREEN', 'KNIT'), collItem('Джинсы', 'BOTTOM', 'BLUE'),
    collItem('Кеды', 'SHOES', 'WHITE'), collItem('Футболка', 'TOP', 'GREY', 'TEE'),
  ] },
  { id: 'summer', name: 'Лето', count: 8, preview: [
    collItem('Платье', 'DRESS', 'PURPLE'), collItem('Сумка', 'ACCESSORY', 'YELLOW'),
    collItem('Юбка', 'BOTTOM', 'RED'), collItem('Сандалии', 'SHOES', 'BEIGE'),
  ] },
].map(collectionCard);

/** Sizes of the sample drawings in points (drawing sizes, not tokens: DESIGN.md). */
const DRAWING = 56;
const DOLL = 260;
/** Width of a sample StatTile: a third of the mockup's month summary (its catalogue cell is 96 px). */
const TILE = 96;
/** A NewCard beside the collection cards: the mockup's `.newc` is 190 px high in a two-column grid. */
const NEW_CARD = 150;
const NEW_CARD_HEIGHT = 190;
/** Width of a sample CollectionCard: one of the two columns of the mockup's `.coll` grid. */
const COLLECTION = 150;
/** Width of a sample HelperTile: one of the two columns of the mockup's home tiles. */
const HELPER = 150;
/** The home mockup's OutfitCanvas: 340 × 182 px; the empty one is lower. */
const CANVAS = 340;
const CANVAS_HEIGHT = 182;
const CANVAS_EMPTY_HEIGHT = 96;

/** December 2026 for CalendarMonth: three invented outfits, one of them on a day of the next month (not shown). */
const CALENDAR_WEEKS = monthGrid(2026, 12);
const CALENDAR_THUMBS = {
  '2026-12-01': { name: 'Свитер', type: 'TOP', cut: 'KNIT', colour: 'GREEN' },
  '2026-12-04': { name: 'Платье', type: 'DRESS', colour: 'PURPLE', pattern: 'STRIPED' },
  '2026-12-09': { name: 'Пальто', type: 'OUTERWEAR', colour: 'BEIGE' },
  '2027-01-02': { name: 'Шарф', type: 'ACCESSORY', colour: 'RED' },
};
/** The mockup's calendar is a full phone width less the gutters. */
const CALENDAR = 358;

/** An entry's name as a testID part; scripts/look.mjs shoots each entry by it ('PaperCard + Tape' → 'papercard-tape'). */
export function entrySlug(name: string): string {
  return name.toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-+|-+$/g, '');
}

const BUILDER_TABS = [
  { key: 'all', title: 'Все' },
  { key: 'top', title: 'Верх' },
  { key: 'bottom', title: 'Низ' },
  { key: 'outer', title: 'Верхняя' },
  { key: 'shoes', title: 'Обувь' },
  { key: 'accessories', title: 'Аксессуары' },
];

export const SHEET: { name: string; render: () => React.JSX.Element }[] = [
  { name: 'ScreenTitle', render: () => <ScreenTitle title="Мой гардероб" subtitle="24 вещи, 3 в стирке" /> },
  { name: 'SectionTitle', render: () => <SectionTitle title="Сегодня" link={{ label: 'все', onPress: nothing }} /> },
  { name: 'PaperCard', render: () => <PaperCard><Text>Карточка на бумаге</Text></PaperCard> },
  { name: 'PaperCard + Tape', render: () => <PaperCard tape="left"><Text>С полоской скотча</Text></PaperCard> },
  { name: 'PaperCard + Tape right', render: () => <PaperCard tape="right"><Text>Скотч справа</Text></PaperCard> },
  {
    name: 'Chip',
    render: () => (
      <View style={styles.row}>
        <Chip label="Все" count={24} selected onPress={nothing} />
        <Chip label="В стирке" count={3} onPress={nothing} />
      </View>
    ),
  },
  {
    name: 'StatusBadge',
    render: () => (
      <View style={styles.row}>
        {STATUSES.map((s) => <StatusBadge key={s} status={s} />)}
      </View>
    ),
  },
  {
    name: 'StatusDot',
    render: () => (
      <View style={styles.row}>
        {STATUSES.map((s) => <StatusDot key={s} status={s} />)}
        <StatusDot status="IN_REPAIR" withWord={false} />
      </View>
    ),
  },
  {
    name: 'ItemThumb',
    render: () => (
      <View style={styles.row}>
        {SAMPLE.map((item, i) => (
          <ItemThumb key={item.name} item={item} shape={i === 0 ? 'square' : 'round'} withStatus={i > 1} />
        ))}
      </View>
    ),
  },
  {
    name: 'ClothingDrawing',
    render: () => (
      <View style={styles.row}>
        {GARMENT_KINDS.map((kind, i) => (
          <ClothingDrawing key={kind} kind={kind} colour={ITEM_COLOURS[i % ITEM_COLOURS.length]!} size={DRAWING} />
        ))}
      </View>
    ),
  },
  {
    name: 'Button',
    render: () => (
      <View style={styles.row}>
        <Button label="Надеть" onPress={nothing} />
        <Button label="Позже" kind="quiet" onPress={nothing} />
      </View>
    ),
  },
  {
    name: 'WhyItFits',
    render: () => (
      <WhyItFits
        lines={[
          { rule: 'Цвет', fits: true, reason: 'светлый верх к тёмному низу' },
          { rule: 'Сезон', fits: false, reason: 'шерсть не для лета' },
        ]}
      />
    ),
  },
  {
    name: 'MeasureRow',
    render: () => (
      <PaperCard>
        <MeasureRow label="Рост" value="168 см" first />
        <MeasureRow label="Обхват груди" value="88 см" />
      </PaperCard>
    ),
  },
  {
    name: 'FitNote',
    render: () => (
      <PaperCard>
        <FitNote n={1} name="Рубашка" text="сидит" ok />
        <FitNote n={2} name="Брюки" text="длиннее на 2 см" ok={false} />
      </PaperCard>
    ),
  },
  {
    name: 'PaperDoll',
    render: () => (
      <View style={styles.row}>
        <PaperDoll height={DOLL} />
        <PaperDoll height={DOLL} clothes={{ shirt: 'WHITE', trousers: 'NAVY' }} />
      </View>
    ),
  },
  {
    name: 'ClothingDrawing striped',
    render: () => (
      <View style={styles.row}>
        {STRIPED.map(([kind, colour]) => (
          <ClothingDrawing key={`${kind}-${colour}`} kind={kind} colour={colour} size={DRAWING} striped />
        ))}
      </View>
    ),
  },
  {
    name: 'WeatherStrip',
    render: () => (
      <View style={styles.column}>
        <WeatherStrip date="2026-12-03" city={CITY} weather={{ celsius: -4, rain: false, snow: true }} />
        <WeatherStrip date="2026-12-04" city={CITY} weather={{ celsius: 12, rain: true, snow: false }} onPress={nothing} />
      </View>
    ),
  },
  {
    name: 'StatTile',
    render: () => (
      <View style={styles.row}>
        <View style={{ width: TILE }}>
          <StatTile value={14} label={['образ записан', 'образа записано', 'образов записано']} />
        </View>
        <View style={{ width: TILE }}>
          <StatTile value={1234} label={['вещь не надевалась', 'вещи не надевались', 'вещей не надевались']} />
        </View>
        <View style={{ width: TILE }}><StatTile value="лён" label="любимая ткань" /></View>
      </View>
    ),
  },
  {
    name: 'CategoryTabs',
    render: () => <CategoryTabs tabs={BUILDER_TABS} selected="top" onSelect={nothing} />,
  },
  {
    name: 'CollectionCard',
    render: () => (
      <View style={styles.row}>
        {COLLECTIONS.map((c) => (
          <View key={c.id} style={{ width: COLLECTION }}><CollectionCard card={c} onPress={nothing} /></View>
        ))}
      </View>
    ),
  },
  {
    name: 'NewCard',
    render: () => (
      <View style={styles.row}>
        <View style={{ width: NEW_CARD }}><NewCard label="Новая подборка" minHeight={NEW_CARD_HEIGHT} onPress={nothing} /></View>
        <View style={{ width: NEW_CARD }}><NewCard label="Новая вещь" /></View>
      </View>
    ),
  },
  {
    name: 'RoundAction',
    render: () => (
      <View style={styles.row}>
        <RoundAction icon="wear" accent="plum" label="Носка" onPress={nothing} />
        <RoundAction icon="want" accent="terracotta" label="Хочу" onPress={nothing} />
        <RoundAction icon="trip" accent="mustard" label="Поездка" onPress={nothing} />
        <RoundAction icon="shouldBuy" accent="sage" label="Нужно ли?" />
      </View>
    ),
  },
  {
    name: 'HelperTile',
    render: () => (
      <View style={styles.row}>
        <View style={{ width: HELPER }}><HelperTile icon="outfit" accent="terracotta" label="Собрать образ" onPress={nothing} /></View>
        <View style={{ width: HELPER }}><HelperTile icon="pairs" accent="sage" label="Что с чем носить" onPress={nothing} /></View>
        <View style={{ width: HELPER }}><HelperTile icon="suitcase" accent="mustard" label="Сборы в поездку" onPress={nothing} /></View>
        <View style={{ width: HELPER }}><HelperTile icon="wash" accent="dusty-blue" label="Сейчас в стирке" count={3} onPress={nothing} /></View>
      </View>
    ),
  },
  {
    name: 'StatusSwitch',
    render: () => (
      <View style={styles.column}>
        <StatusSwitch status="IN_WASH" next={['CLEAN', 'IN_REPAIR']} onMove={nothing} />
        <StatusSwitch status="CLEAN" next={['IN_WASH', 'IN_REPAIR', 'ON_TRIP']} onMove={nothing} />
        <StatusSwitch status="ON_TRIP" next={['CLEAN', 'IN_WASH']} onMove={nothing} busy />
      </View>
    ),
  },
  {
    name: 'OutfitCanvas',
    render: () => (
      <View style={styles.column}>
        <View style={{ width: CANVAS }}><OutfitCanvas items={OUTFIT} height={CANVAS_HEIGHT} onItemPress={nothing} /></View>
        <View style={{ width: CANVAS }}><OutfitCanvas items={[]} height={CANVAS_EMPTY_HEIGHT} /></View>
      </View>
    ),
  },
  {
    name: 'BottomNav',
    render: () => (
      <View style={styles.raised}>
        <BottomNav active="wardrobe" onPlace={nothing} />
      </View>
    ),
  },
  {
    name: 'CalendarMonth',
    render: () => (
      <View style={{ width: CALENDAR }}>
        <CalendarMonth weeks={CALENDAR_WEEKS} thumbs={CALENDAR_THUMBS} today="2026-12-11" onDay={nothing} />
      </View>
    ),
  },
  {
    name: 'ItemStrip',
    render: () => <ItemStrip items={STRIP} selected={['shirt']} onItemPress={nothing} />,
  },
  {
    name: 'TextField',
    render: () => (
      <View style={styles.column}>
        <TextField label="Название" value="Голубые джинсы" onChange={nothing} />
        <TextField
          label="Ответ модели"
          value=""
          onChange={nothing}
          placeholder="Вставь сохранённый ответ…"
          error="Не вижу тип вещи — выбери его"
          multiline
        />
      </View>
    ),
  },
];

export function Sheet(_props: unknown) {
  return (
    <View style={styles.root} testID="screen">
      <ScrollView contentContainerStyle={styles.content}>
        <ScreenTitle title="Компоненты" />
        {SHEET.map((entry) => (
          <View key={entry.name} style={styles.entry} testID={`sheet-${entrySlug(entry.name)}`}>
            <Text style={styles.name}>{entry.name}</Text>
            {entry.render()}
          </View>
        ))}
      </ScrollView>
    </View>
  );
}

const styles = StyleSheet.create({
  root: { flex: 1 },
  content: { paddingBottom: tokens.space.xl },
  entry: { marginTop: tokens.space.lg },
  name: { fontSize: tokens.font.size.xs, color: tokens.colour['ink-soft'], marginBottom: tokens.space.sm },
  row: { flexDirection: 'row', flexWrap: 'wrap', alignItems: 'center', gap: tokens.space.sm },
  column: { gap: tokens.space.sm },
  // Room above BottomNav for its raised round «+».
  raised: { paddingTop: tokens.space.xl },
});
