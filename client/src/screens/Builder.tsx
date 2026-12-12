// Route `builder` (WR-144, mockup «3 · Конструктор образа»), optional param = an item chosen at the start.
// Draft — вид проверяет Aika. The screen collects ids and shows the server's answer (`POST /outfits/fit`): it never
// decides whether items go together, and any item may be chosen — a dirty or doubled one is the server's ✗.
// «Сохранить» records the outfit as worn today (`POST /wear`, DECISIONS.md) and opens the calendar.
import { useEffect, useState } from 'react';
import { ActivityIndicator, ScrollView, StyleSheet, Text, View } from 'react-native';
import { fitOutfit, type FitAnswer } from '../api/outfits.ts';
import { logWear } from '../api/wear.ts';
import {
  chosenItems,
  failureText,
  fitLines,
  fitRequest,
  latest,
  NOTHING_CHOSEN,
  type Seq,
  startChosen,
  todayIso,
  toggle,
} from '../builder.ts';
import { API_URL } from '../config.ts';
import type { Item } from '../items.ts';
import type { ScreenProps } from '../nav.ts';
import { itemsInTab, TABS, tabCounts, type TabKey } from '../tabs.ts';
import { Button } from '../ui/Button.tsx';
import { CategoryTabs } from '../ui/CategoryTabs.tsx';
import { Chip } from '../ui/Chip.tsx';
import { ItemStrip } from '../ui/ItemStrip.tsx';
import { OutfitCanvas } from '../ui/OutfitCanvas.tsx';
import { PaperCard } from '../ui/PaperCard.tsx';
import { ScreenTitle } from '../ui/ScreenTitle.tsx';
import { tokens } from '../ui/tokens.ts';
import { WeatherStrip } from '../ui/WeatherStrip.tsx';
import { WhyItFits } from '../ui/WhyItFits.tsx';
import { CITY, DEFAULT_PRESET, type Weather, WEATHER_PRESETS } from '../weather.ts';
import { loadItems, messageOf } from './loadItems.ts';

/** The canvas height of the builder mockup (a drawing size, not a token). */
const CANVAS_HEIGHT = 250;

export function Builder({ route, back, reset }: ScreenProps) {
  const [items, setItems] = useState<Item[] | undefined>(undefined);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [chosen, setChosen] = useState<string[]>([]);
  const [tab, setTab] = useState<TabKey>('ALL');
  const [preset, setPreset] = useState(DEFAULT_PRESET.label);
  const [weather, setWeather] = useState<Weather>({ celsius: DEFAULT_PRESET.celsius, rain: false, snow: DEFAULT_PRESET.snow });
  const [picking, setPicking] = useState(false);
  const [answer, setAnswer] = useState<FitAnswer | null>(null);
  const [fitError, setFitError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);
  const [saveError, setSaveError] = useState<string | null>(null);
  // The fit requests sent; a mutable holder kept in state, not useRef (see DECISIONS.md, AUTO-20261126-5).
  const [seq] = useState<Seq>({ n: 0 });
  const [today] = useState(() => todayIso(new Date()));

  useEffect(() => {
    let live = true;
    loadItems()
      .then((all) => {
        if (!live) return;
        setItems(all);
        setChosen(startChosen(route.param, all));
      })
      .catch((e: unknown) => {
        if (live) setLoadError(messageOf(e));
      });
    return () => {
      live = false;
    };
  }, [route.param]);

  // After each change of the outfit or the weather: ask the server; only the newest reply is shown.
  useEffect(() => {
    const isLatest = latest(seq);
    setAnswer(null);
    setFitError(null);
    const req = fitRequest(chosen, weather);
    if (req === null) return;
    fitOutfit(API_URL, req)
      .then((a) => {
        if (isLatest()) setAnswer(a);
      })
      .catch((e: unknown) => {
        if (isLatest()) setFitError(failureText(e));
      });
  }, [chosen, weather]);

  const save = () => {
    if (saving) return;
    setSaving(true);
    setSaveError(null);
    logWear(API_URL, chosen)
      .then(() => reset({ name: 'calendar' }))
      .catch((e: unknown) => {
        setSaveError(failureText(e));
        setSaving(false);
      });
  };

  if (loadError !== null) {
    return (
      <View style={styles.root}>
        <Button label="‹ Назад" kind="quiet" onPress={back} />
        <Text style={styles.error}>{`Не удалось загрузить вещи: ${loadError}`}</Text>
      </View>
    );
  }
  if (items === undefined) return <ActivityIndicator color={tokens.colour['ink-soft']} />;

  const lines = answer === null ? null : fitLines(answer, items);
  const counts = tabCounts(items);
  return (
    <View style={styles.root} testID="screen">
      <ScrollView contentContainerStyle={styles.content}>
        <View style={styles.header}>
          <Button label="‹ Назад" kind="quiet" onPress={back} />
          <View style={styles.title}>
            <ScreenTitle title="Новый образ" />
          </View>
          <Button label="Сохранить" onPress={save} />
        </View>
        {saveError !== null && <Text style={styles.error}>{saveError}</Text>}
        <WeatherStrip date={today} city={CITY} weather={weather} onPress={() => setPicking(!picking)} />
        {picking && (
          <View style={styles.chips}>
            {WEATHER_PRESETS.map((p) => (
              <Chip
                key={p.label}
                label={p.label}
                selected={p.label === preset}
                onPress={() => {
                  setPreset(p.label);
                  setWeather({ celsius: p.celsius, rain: weather.rain, snow: p.snow });
                }}
              />
            ))}
            <Chip label="дождь" selected={weather.rain} onPress={() => setWeather({ ...weather, rain: !weather.rain })} />
            <Chip label="снег" selected={weather.snow} onPress={() => setWeather({ ...weather, snow: !weather.snow })} />
          </View>
        )}
        <PaperCard tape="right" style={styles.card}>
          <OutfitCanvas
            items={chosenItems(chosen, items)}
            height={CANVAS_HEIGHT}
            onItemPress={(id) => setChosen(toggle(chosen, id))}
          />
          <View style={styles.why}>
            {chosen.length === 0 && <Text style={styles.hint}>{NOTHING_CHOSEN}</Text>}
            {fitError !== null && <Text style={styles.error}>{fitError}</Text>}
            {lines !== null && <WhyItFits lines={lines.why} />}
            {lines !== null && lines.failed.length > 0 && <WhyItFits lines={lines.failed} />}
          </View>
        </PaperCard>
        <View style={styles.tabs}>
          <CategoryTabs
            tabs={TABS.map((t) => ({ key: t.key, title: t.title, count: counts[t.key] }))}
            selected={tab}
            onSelect={(key) => setTab(key as TabKey)}
          />
        </View>
        <ItemStrip items={itemsInTab(items, tab)} selected={chosen} onItemPress={(id) => setChosen(toggle(chosen, id))} />
      </ScrollView>
    </View>
  );
}

const styles = StyleSheet.create({
  root: { flex: 1 },
  content: { paddingBottom: tokens.space.lg },
  header: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', gap: tokens.space.sm },
  title: { flex: 1 },
  chips: { flexDirection: 'row', flexWrap: 'wrap', gap: tokens.space.sm, marginTop: tokens.space.sm },
  card: { marginTop: tokens.space.sm, padding: tokens.space.sm },
  why: { marginTop: tokens.space.sm },
  tabs: { marginTop: tokens.space.md },
  hint: { fontSize: tokens.font.size.sm, color: tokens.colour['ink-faint'] },
  error: { marginTop: tokens.space.sm, fontSize: tokens.font.size.sm, color: tokens.colour.terracotta },
});
