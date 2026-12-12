// Route `wear` («Носка» of the wardrobe screen): how much was worn in a period, what has not been worn for long, the
// most worn item of each type and the price per wear. Draft — вид проверяет Aika. There is no mockup: built only from
// DESIGN.md components with its tokens, in the manner of the calendar's «Итоги месяца». Every number is the server's;
// the period sent and the rows shown are src/wearScreen.ts, the words src/wearText.ts.
import { useEffect, useState } from 'react';
import { ActivityIndicator, ScrollView, StyleSheet, Text, View } from 'react-native';
import { ApiError } from '../api/http.ts';
import { listItems } from '../api/items.ts';
import {
  type CostPerWear,
  costPerWear,
  type ForgottenItems,
  forgotten,
  listWear,
  type MostWorn,
  mostWorn,
  type WearEvent,
  type WearStats as Stats,
  wearStats,
} from '../api/wear.ts';
import { notWornLabel, outfitsLabel } from '../calendarScreen.ts';
import { API_URL } from '../config.ts';
import { isoDate } from '../dates.ts';
import { errorText } from '../errors.ts';
import type { Item } from '../items.ts';
import { TYPE_LABEL } from '../labels.ts';
import type { ScreenProps } from '../nav.ts';
import { Chip } from '../ui/Chip.tsx';
import { ItemThumb } from '../ui/ItemThumb.tsx';
import { PaperCard } from '../ui/PaperCard.tsx';
import { pressProps } from '../ui/press.ts';
import { ScreenTitle } from '../ui/ScreenTitle.tsx';
import { SectionTitle } from '../ui/SectionTitle.tsx';
import { StatTile } from '../ui/StatTile.tsx';
import { tokens } from '../ui/tokens.ts';
import {
  costRows,
  FORGOTTEN_ROWS,
  forgottenDays,
  type PeriodKey,
  PERIODS,
  periodRange,
  periodText,
  unpricedText,
  wornLabel,
} from '../wearScreen.ts';
import { perWearText, sinceText, timesText } from '../wearText.ts';
import { messageOf } from './loadItems.ts';

/** The server's own message for an `ApiError`, else the error's text. */
const serverMessage = (e: unknown): string => (e instanceof ApiError ? errorText(e).detail : messageOf(e));

/** Today by the device clock, as an ISO day. */
function deviceToday(): string {
  const now = new Date();
  return isoDate(now.getFullYear(), now.getMonth() + 1, now.getDate());
}

type Answers = {
  events: WearEvent[];
  stats: Stats;
  forgotten: ForgottenItems;
  mostWorn: MostWorn;
  cost: CostPerWear;
  items: Item[];
};

export function WearStats({ back }: ScreenProps) {
  const today = deviceToday();
  const [period, setPeriod] = useState<PeriodKey>('30');
  const [data, setData] = useState<{ period: PeriodKey; answers: Answers } | null>(null);
  const [error, setError] = useState<string | null>(null);
  const range = periodRange(period, today);

  useEffect(() => {
    let live = true;
    setError(null);
    Promise.all([
      listWear(API_URL, range),
      wearStats(API_URL, range),
      forgotten(API_URL, { days: forgottenDays(period), to: range.to }),
      mostWorn(API_URL, range),
      costPerWear(API_URL, { to: range.to }),
      listItems(API_URL),
    ])
      .then(
        ([events, stats, forgottenAnswer, mostWornAnswer, cost, items]) =>
          live &&
          setData({ period, answers: { events, stats, forgotten: forgottenAnswer, mostWorn: mostWornAnswer, cost, items } }),
      )
      .catch((e: unknown) => live && setError(serverMessage(e)));
    return () => {
      live = false;
    };
    // `range` is derived from `period` and today.
  }, [period, today]);

  const a = data !== null && data.period === period ? data.answers : null;
  const names = new Map((a?.items ?? []).map((i) => [i.id, i.name]));
  const worn = a ? a.stats.items.filter((s) => s.timesWorn > 0).length : 0;
  const notWorn = a ? a.stats.items.length - worn : 0;
  const cost = a ? costRows(a.cost) : null;

  return (
    <ScrollView style={styles.root} testID={a ? 'screen' : undefined}>
      <View style={styles.backBox} {...pressProps(back, 'Назад')}>
        <Text style={styles.back}>‹</Text>
      </View>
      <ScreenTitle title="Носка" subtitle={periodText(range)} />
      <View style={styles.chips}>
        {PERIODS.map((p) => (
          <Chip key={p.key} label={p.label} selected={p.key === period} onPress={() => setPeriod(p.key)} />
        ))}
      </View>

      {error !== null && <Text style={styles.error}>Не удалось загрузить носку: {error}</Text>}
      {error === null && a === null && <ActivityIndicator color={tokens.colour['ink-soft']} />}
      {a && cost && (
        <>
          <View style={styles.tiles}>
            <View style={styles.tile}>
              <StatTile value={a.events.length} label={outfitsLabel(a.events.length)} />
            </View>
            <View style={styles.tile}>
              <StatTile value={worn} label={wornLabel(worn)} />
            </View>
            <View style={styles.tile}>
              <StatTile value={notWorn} label={notWornLabel(notWorn)} />
            </View>
          </View>
          {a.events.length === 0 && <Text style={styles.note}>Пока ничего не записано</Text>}

          <SectionTitle title="Давно не надевала" />
          {a.forgotten.items.length === 0 && <Text style={styles.note}>—</Text>}
          {a.forgotten.items.slice(0, FORGOTTEN_ROWS).map((f) => (
            <PaperCard key={f.item.id} style={styles.row}>
              <ItemThumb item={f.item} withStatus />
              <View style={styles.rowText}>
                <Text style={styles.name}>{f.item.name}</Text>
                <Text style={styles.soft}>{sinceText(f.daysSinceLastWorn)}</Text>
              </View>
            </PaperCard>
          ))}

          <SectionTitle title="Чаще всего" />
          {a.mostWorn.types.length === 0 && <Text style={styles.note}>—</Text>}
          {a.mostWorn.types.map((t) => (
            <PaperCard key={t.type} style={styles.row}>
              <Text style={styles.soft}>{TYPE_LABEL[t.type]}</Text>
              <Text style={[styles.name, styles.rowText]}>{t.item.item.name}</Text>
              <Text style={styles.soft}>{timesText(t.item.timesWorn)}</Text>
            </PaperCard>
          ))}

          <SectionTitle title="Цена за носку" />
          {cost.rows.length === 0 && cost.unpriced === 0 && <Text style={styles.note}>—</Text>}
          {cost.rows.map((r) => (
            <PaperCard key={r.itemId} style={styles.row}>
              <Text style={[styles.name, styles.rowText]}>{names.get(r.itemId) ?? r.itemId}</Text>
              <Text style={styles.soft}>{perWearText(r)}</Text>
            </PaperCard>
          ))}
          {cost.unpriced > 0 && <Text style={styles.note}>{unpricedText(cost.unpriced)}</Text>}
        </>
      )}
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  root: { flex: 1 },
  backBox: { alignSelf: 'flex-start', paddingHorizontal: tokens.space.xs, marginBottom: tokens.space.xs },
  // As the calendar's month arrows: `sm`, `ink-soft`, semibold.
  back: { fontSize: tokens.font.size.sm, fontWeight: '600', color: tokens.colour['ink-soft'] },
  chips: { flexDirection: 'row', flexWrap: 'wrap', gap: tokens.space.sm, marginTop: tokens.space.md, marginBottom: tokens.space.md },
  error: { fontSize: tokens.font.size.sm, color: tokens.colour.terracotta, marginBottom: tokens.space.md },
  tiles: { flexDirection: 'row', gap: tokens.space.sm },
  tile: { flex: 1 },
  note: { marginTop: tokens.space.sm, fontSize: tokens.font.size.sm, color: tokens.colour['ink-soft'] },
  row: { marginBottom: tokens.space.sm, flexDirection: 'row', alignItems: 'center', gap: tokens.space.md },
  rowText: { flex: 1, gap: tokens.space.xs },
  name: { fontSize: tokens.font.size.sm, fontWeight: '700', color: tokens.colour.ink },
  soft: { fontSize: tokens.font.size.sm, color: tokens.colour['ink-soft'] },
});
