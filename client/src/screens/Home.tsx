// Route `home` (WR-142): mockup «1 · Главная». Draft — вид проверяет Aika. Top to bottom: the greeting, the
// WeatherStrip (tap it to pick the weather and the occasion), «Образ на сегодня» — the server's outfit of the day
// (GET /outfits/today) on a taped PaperCard with its reasons, «Помощник» tiles, and the recently added items.
// Which outfit fits and why is the server's answer; this screen only asks and shows it (CLAUDE.md: one rule, one
// place). Under the recent items, a quiet «Добавить вещь» opens `add` (WR-152). The small rules of the screen (greeting, default occasion, recent items, «другой») are src/home.ts'.
import { useEffect, useMemo, useState } from 'react';
import { ActivityIndicator, ScrollView, StyleSheet, Text, View } from 'react-native';
import { ApiError } from '../api/http.ts';
import { listItems } from '../api/items.ts';
import { getToday, type SuggestResult } from '../api/outfits.ts';
import { emptyText, OCCASION_LABEL, type Occasion } from '../checks.ts';
import { API_URL } from '../config.ts';
import { isoDate } from '../dates.ts';
import { errorText } from '../errors.ts';
import { countsByStatus } from '../filter.ts';
import { defaultOccasion, greeting, nextIndex, recentItems } from '../home.ts';
import type { Item } from '../items.ts';
import type { ScreenProps } from '../nav.ts';
import { Button } from '../ui/Button.tsx';
import { Chip } from '../ui/Chip.tsx';
import { HelperTile } from '../ui/HelperTile.tsx';
import { ItemThumb } from '../ui/ItemThumb.tsx';
import { OutfitCanvas } from '../ui/OutfitCanvas.tsx';
import { PaperCard } from '../ui/PaperCard.tsx';
import { pressProps } from '../ui/press.ts';
import { ScreenTitle } from '../ui/ScreenTitle.tsx';
import { SectionTitle } from '../ui/SectionTitle.tsx';
import { tokens } from '../ui/tokens.ts';
import { WeatherStrip } from '../ui/WeatherStrip.tsx';
import { type RuleLine, WhyItFits } from '../ui/WhyItFits.tsx';
import { CITY, DEFAULT_PRESET, type Weather, WEATHER_PRESETS } from '../weather.ts';
import { whyText } from '../why.ts';

/** The home mockup's OutfitCanvas height (a drawing size, not a token). */
const CANVAS_HEIGHT = 182;
/** How many recently added items the row shows. */
const RECENT = 5;
/** Side of a recent item's round ItemThumb, as in the mockup's `.thumb` (a drawing size, not a token). */
const THUMB = 58;

const OCCASIONS = Object.keys(OCCASION_LABEL) as Occasion[];

/** Today on the device clock, as the screen needs it: the hour for the greeting and the ISO date. */
function now(): { hour: number; iso: string } {
  const d = new Date();
  return { hour: d.getHours(), iso: isoDate(d.getFullYear(), d.getMonth() + 1, d.getDate()) };
}

const messageOf = (e: unknown): string =>
  e instanceof ApiError ? `${errorText(e).title}: ${errorText(e).detail}` : e instanceof Error ? e.message : String(e);

export function Home({ go }: ScreenProps) {
  const today = useMemo(now, []);
  const [weather, setWeather] = useState<Weather>({ celsius: DEFAULT_PRESET.celsius, rain: false, snow: DEFAULT_PRESET.snow });
  const [occasion, setOccasion] = useState<Occasion>(() => defaultOccasion(today.iso));
  const [picking, setPicking] = useState(false);
  const [items, setItems] = useState<Item[] | null>(null);
  const [result, setResult] = useState<SuggestResult | null>(null);
  const [shown, setShown] = useState(0);
  // Kept apart so that a new outfit question clears only its own old message (the items load once).
  const [itemsError, setItemsError] = useState<string | null>(null);
  const [todayError, setTodayError] = useState<string | null>(null);

  useEffect(() => {
    let live = true;
    listItems(API_URL)
      .then((list) => live && setItems(list))
      .catch((e: unknown) => live && setItemsError(messageOf(e)));
    return () => {
      live = false;
    };
  }, []);

  // A new question (weather or occasion) drops the old answer and the old error; one that arrives late is ignored.
  useEffect(() => {
    let live = true;
    setResult(null);
    setTodayError(null);
    setShown(0);
    getToday(API_URL, { occasion, weather })
      .then((r) => live && setResult(r))
      .catch((e: unknown) => live && setTodayError(messageOf(e)));
    return () => {
      live = false;
    };
  }, [occasion, weather.celsius, weather.rain, weather.snow]);

  const byId = useMemo(() => new Map((items ?? []).map((i) => [i.id, i])), [items]);
  const suggestions = result?.suggestions ?? [];
  const suggestion = suggestions[shown] ?? suggestions[0];
  const why: RuleLine[] = suggestion
    ? suggestion.why.map((line) => {
        const t = whyText(line, new Map([...byId, ...suggestion.items.map((i) => [i.id, i] as const)]));
        return { rule: t.title, fits: line.goes, reason: t.text };
      })
    : [];
  const inWash = items ? countsByStatus(items).IN_WASH : undefined;
  const loaded = items !== null && result !== null;

  return (
    <ScrollView style={styles.root} testID={loaded ? 'screen' : undefined}>
      <ScreenTitle title={greeting(today.hour)} />
      <WeatherStrip date={today.iso} city={CITY} weather={weather} onPress={() => setPicking((p) => !p)} />
      {picking && (
        <View style={styles.chips}>
          {WEATHER_PRESETS.map((p) => (
            <Chip
              key={p.label}
              label={p.label}
              selected={weather.celsius === p.celsius}
              onPress={() => setWeather((w) => ({ celsius: p.celsius, rain: w.rain, snow: p.snow }))}
            />
          ))}
          <Chip label="дождь" selected={weather.rain} onPress={() => setWeather((w) => ({ ...w, rain: !w.rain }))} />
          <Chip label="снег" selected={weather.snow} onPress={() => setWeather((w) => ({ ...w, snow: !w.snow }))} />
          {OCCASIONS.map((o) => (
            <Chip key={o} label={OCCASION_LABEL[o]} selected={occasion === o} onPress={() => setOccasion(o)} />
          ))}
        </View>
      )}

      <SectionTitle
        title="Образ на сегодня"
        link={suggestions.length > 1 ? { label: 'другой', onPress: () => setShown((i) => nextIndex(i, suggestions.length)) } : undefined}
      />
      {todayError !== null && <Text style={styles.error}>{todayError}</Text>}
      <PaperCard tape="left" style={styles.outfit}>
        {result === null && todayError === null && <ActivityIndicator color={tokens.colour['ink-soft']} />}
        {result !== null && suggestion && (
          <>
            <OutfitCanvas
              items={suggestion.items}
              height={CANVAS_HEIGHT}
              onItemPress={(id) => go({ name: 'item', param: id })}
            />
            <View style={styles.why}>
              <WhyItFits lines={why} />
            </View>
          </>
        )}
        {result !== null && !suggestion &&
          emptyText(result).map((line) => (
            <Text key={line} style={styles.empty}>{line}</Text>
          ))}
      </PaperCard>

      <SectionTitle title="Помощник" />
      <View style={styles.tiles}>
        <View style={styles.tile}>
          <HelperTile icon="outfit" accent="terracotta" label="Собрать образ" onPress={() => go({ name: 'builder' })} />
        </View>
        <View style={styles.tile}>
          <HelperTile icon="pairs" accent="sage" label="Что с чем носить" onPress={() => go({ name: 'list' })} />
        </View>
        <View style={styles.tile}>
          <HelperTile icon="suitcase" accent="mustard" label="Сборы в поездку" onPress={() => go({ name: 'trip' })} />
        </View>
        <View style={styles.tile}>
          <HelperTile
            icon="wash"
            accent="dusty-blue"
            label="Сейчас в стирке"
            count={inWash}
            onPress={() => go({ name: 'list', param: 'IN_WASH' })}
          />
        </View>
      </View>

      <SectionTitle title="Недавно добавлены" link={{ label: 'все', onPress: () => go({ name: 'list' }) }} />
      {itemsError !== null && <Text style={styles.error}>{itemsError}</Text>}
      {items === null && itemsError === null && <ActivityIndicator color={tokens.colour['ink-soft']} />}
      {items !== null && (
        <View style={styles.recent}>
          {recentItems(items, RECENT).map((item) => (
            <View key={item.id} {...pressProps(() => go({ name: 'item', param: item.id }), item.name)}>
              <ItemThumb item={item} shape="round" size={THUMB} withStatus />
            </View>
          ))}
        </View>
      )}
      <View style={styles.add}>
        <Button label="Добавить вещь" kind="quiet" onPress={() => go({ name: 'add' })} />
      </View>
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  root: { flex: 1 },
  chips: { flexDirection: 'row', flexWrap: 'wrap', gap: tokens.space.sm, marginTop: tokens.space.sm },
  error: { fontSize: tokens.font.size.sm, color: tokens.colour.terracotta, marginTop: tokens.space.sm },
  outfit: { padding: tokens.space.md },
  why: { marginTop: tokens.space.sm },
  empty: { fontSize: tokens.font.size.sm, color: tokens.colour['ink-soft'], paddingVertical: tokens.space.xs },
  tiles: { flexDirection: 'row', flexWrap: 'wrap', gap: tokens.space.md },
  tile: { flexBasis: '45%', flexGrow: 1 },
  recent: { flexDirection: 'row', flexWrap: 'wrap', gap: tokens.space.md },
  add: { marginTop: tokens.space.md, paddingBottom: tokens.space.lg },
});
