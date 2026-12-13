// Route `calendar` (param `YYYY-MM`, default this month by the device clock): «Календарь образов» — a day holds the
// thumb of that day's outfit, then «Итоги месяца». Draft — вид проверяет Aika. Layout of the mockup «4 · Календарь
// образов»; built only from DESIGN.md components with its tokens. Every count is the server's (`GET /wear`,
// `GET /stats/wear` for the month); what each day and tile shows is src/calendarScreen.ts.
import { useEffect, useState } from 'react';
import { ActivityIndicator, ScrollView, StyleSheet, Text, View } from 'react-native';
import { ApiError } from '../api/http.ts';
import { listItems } from '../api/items.ts';
import { type ItemWear, listWear, type WearEvent, wearStats } from '../api/wear.ts';
import {
  dayThumbs,
  idleUnwearable,
  monthPeriod,
  monthTotals,
  notWornLabel,
  outfitsLabel,
  parseYearMonth,
  shiftMonth,
  type YearMonth,
  yearMonthText,
} from '../calendarScreen.ts';
import { API_URL } from '../config.ts';
import { isoDate, monthGrid, monthTitle } from '../dates.ts';
import { errorText } from '../errors.ts';
import type { Item } from '../items.ts';
import type { ScreenProps } from '../nav.ts';
import { CalendarMonth } from '../ui/CalendarMonth.tsx';
import { ClothingDrawing } from '../ui/ClothingDrawing.tsx';
import { garmentKind } from '../ui/garments.ts';
import { ItemThumb } from '../ui/ItemThumb.tsx';
import { PaperCard } from '../ui/PaperCard.tsx';
import { pressProps } from '../ui/press.ts';
import { ScreenTitle } from '../ui/ScreenTitle.tsx';
import { SectionTitle } from '../ui/SectionTitle.tsx';
import { StatTile } from '../ui/StatTile.tsx';
import { StatusBadge } from '../ui/StatusBadge.tsx';
import { statusWord } from '../ui/status.ts';
import { tokens } from '../ui/tokens.ts';
import { messageOf } from './loadItems.ts';

/** The server's own message for an `ApiError`, else the error's text. */
const serverMessage = (e: unknown): string => (e instanceof ApiError ? errorText(e).detail : messageOf(e));

/** Today by the device clock, as an ISO day. */
function deviceToday(): string {
  const now = new Date();
  return isoDate(now.getFullYear(), now.getMonth() + 1, now.getDate());
}

/** Side of the drawing in the «чаще всего» tile (a drawing size, not a token). */
const MOST_WORN_DRAWING = 30;

type Month = { events: WearEvent[]; stats: ItemWear[]; items: Item[] };

export function Calendar({ route, go }: ScreenProps) {
  const today = deviceToday();
  const shown: YearMonth = parseYearMonth(route.param) ?? { y: Number(today.slice(0, 4)), m: Number(today.slice(5, 7)) };
  const key = yearMonthText(shown);
  const [data, setData] = useState<{ key: string; month: Month } | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let live = true;
    setError(null);
    const period = monthPeriod(shown);
    Promise.all([listWear(API_URL, period), wearStats(API_URL, period), listItems(API_URL)])
      .then(([events, stats, items]) => live && setData({ key, month: { events, stats: stats.items, items } }))
      .catch((e: unknown) => live && setError(serverMessage(e)));
    return () => {
      live = false;
    };
    // `shown` is derived from `key`.
  }, [key]);

  const month = data !== null && data.key === key ? data.month : null;
  const thumbs = month ? dayThumbs(month.events, new Map(month.items.map((i) => [i.id, i]))) : {};
  const totals = month ? monthTotals(month.events, month.stats) : null;
  const idle = month ? idleUnwearable(month.stats) : null;
  const mostWornKind = totals?.mostWorn ? garmentKind(totals.mostWorn.type, totals.mostWorn.cut) : null;

  return (
    <ScrollView style={styles.root} testID={month ? 'screen' : undefined}>
      <View style={styles.header}>
        <ScreenTitle title={monthTitle(shown.y, shown.m)} />
        <View style={styles.year}>
          <View style={styles.arrowBox} {...pressProps(() => go({ name: 'calendar', param: shiftMonth(key, -1) }), 'Предыдущий месяц')}>
            <Text style={styles.arrow}>‹</Text>
          </View>
          <Text style={styles.yearText}>{shown.y}</Text>
          <View style={styles.arrowBox} {...pressProps(() => go({ name: 'calendar', param: shiftMonth(key, 1) }), 'Следующий месяц')}>
            <Text style={styles.arrow}>›</Text>
          </View>
        </View>
      </View>

      <View style={styles.grid}>
        <CalendarMonth weeks={monthGrid(shown.y, shown.m)} thumbs={thumbs} today={today} />
      </View>

      <SectionTitle title="Итоги месяца" />
      {error !== null && <Text style={styles.error}>Не удалось загрузить носку: {error}</Text>}
      {error === null && totals === null && <ActivityIndicator color={tokens.colour['ink-soft']} />}
      {totals && (
        <View style={styles.tiles}>
          <View style={styles.tile}>
            <StatTile value={totals.outfits} label={outfitsLabel(totals.outfits)} />
          </View>
          <View style={styles.tile}>
            <StatTile
              value={
                totals.mostWorn && mostWornKind ? (
                  <ClothingDrawing
                    kind={mostWornKind}
                    colour={totals.mostWorn.colour}
                    size={MOST_WORN_DRAWING}
                    striped={totals.mostWorn.pattern === 'STRIPED'}
                  />
                ) : (
                  '—'
                )
              }
              label={`чаще всего: ${totals.mostWorn ? totals.mostWorn.name : '—'}`}
            />
          </View>
          <View style={styles.tile}>
            <StatTile value={totals.notWorn} label={notWornLabel(totals.notWorn)} />
          </View>
        </View>
      )}
      {idle && (
        <PaperCard style={styles.idle}>
          <ItemThumb item={idle} withStatus />
          <View style={styles.idleText}>
            <Text style={styles.idleLine}>
              <Text style={styles.idleName}>{idle.name}</Text> ни разу за месяц — сейчас {statusWord(idle.status)}
            </Text>
            <StatusBadge status={idle.status} />
          </View>
        </PaperCard>
      )}
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  root: { flex: 1 },
  header: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'baseline' },
  // The mockup's `.weather` beside the title: `sm`, `ink-soft`, semibold, `space.sm` apart.
  year: { flexDirection: 'row', alignItems: 'center', gap: tokens.space.sm },
  yearText: { fontSize: tokens.font.size.sm, fontWeight: '600', color: tokens.colour['ink-soft'] },
  arrow: {
    fontSize: tokens.font.size.sm,
    fontWeight: '600',
    color: tokens.colour['ink-soft'],
  },
  arrowBox: { paddingHorizontal: tokens.space.xs },
  grid: { marginTop: tokens.space.sm },
  error: { fontSize: tokens.font.size.sm, color: tokens.colour.terracotta, marginBottom: tokens.space.md },
  tiles: { flexDirection: 'row', gap: tokens.space.sm },
  tile: { flex: 1 },
  idle: { marginTop: tokens.space.md, flexDirection: 'row', alignItems: 'center', gap: tokens.space.md },
  idleText: { flex: 1, gap: tokens.space.xs },
  idleLine: { fontSize: tokens.font.size.sm, color: tokens.colour.ink },
  idleName: { fontWeight: '700' },
});
