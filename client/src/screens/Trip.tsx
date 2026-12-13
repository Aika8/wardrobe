// Route `trip` (WR-148): «Сборы в поездку» — choose the days, the temperature and whether there is laundry on the
// way, ask the server what to pack (`POST /trips/plan`), take it all on the trip (`POST /trips/departures`), and bring
// back what is on a trip (`POST /trips/returns`). Draft — вид проверяет Aika: there is no mockup; built only from
// DESIGN.md components with its tokens. What to pack, what is short and who may go or come back are the server's
// answers; the words and presets are src/trip.ts', the calls src/api/trips.ts'. Nothing changes status without a tap.
import { useEffect, useState } from 'react';
import { ActivityIndicator, ScrollView, StyleSheet, Text, View } from 'react-native';
import { ApiError } from '../api/http.ts';
import { listItems } from '../api/items.ts';
import { depart, planTrip, returnItems, type TripPlan } from '../api/trips.ts';
import { API_URL } from '../config.ts';
import { errorText } from '../errors.ts';
import type { Item } from '../items.ts';
import type { ScreenProps } from '../nav.ts';
import { itemsCount } from '../plural.ts';
import { daysText, planIds, sameTripChoice, shortageText, slotTitle, TRIP_DAYS, TRIP_TEMPS, type TripChoice } from '../trip.ts';
import { Button } from '../ui/Button.tsx';
import { Chip } from '../ui/Chip.tsx';
import { ItemThumb } from '../ui/ItemThumb.tsx';
import { ScreenTitle } from '../ui/ScreenTitle.tsx';
import { SectionTitle } from '../ui/SectionTitle.tsx';
import { tokens } from '../ui/tokens.ts';
import { messageOf } from './loadItems.ts';

/** The server's own words for an `ApiError` (title and its message), else the error's text. */
const failText = (e: unknown): string => {
  if (!(e instanceof ApiError)) return messageOf(e);
  const t = errorText(e);
  return `${t.title}: ${t.detail}`;
};

/** Choices shown before the first tap (DECISIONS.md, WR-148). */
const DEFAULT_DAYS = 5;
const DEFAULT_TEMP = 'warm';

export function Trip({ back }: ScreenProps) {
  const [items, setItems] = useState<Item[] | null>(null);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [days, setDays] = useState(DEFAULT_DAYS);
  const [tempKey, setTempKey] = useState(DEFAULT_TEMP);
  const [laundry, setLaundry] = useState(false);
  // The last plan with the choice it was asked with; it is shown and taken only while the chips equal that choice
  // (DECISIONS.md, AUTO-20261213-5), so a late answer or a chip tap never puts it under other chips.
  const [plan, setPlan] = useState<{ choice: TripChoice; plan: TripPlan } | null>(null);
  const [busy, setBusy] = useState(false);
  const [note, setNote] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const reload = () =>
    listItems(API_URL)
      .then((all) => {
        setItems(all);
        setLoadError(null);
      })
      .catch((e: unknown) => setLoadError(failText(e)));

  useEffect(() => {
    void reload();
  }, []);

  /** Runs one call; a failure shows its words, a success its note. */
  const run = (call: () => Promise<string | null>) => {
    if (busy) return;
    setBusy(true);
    setError(null);
    setNote(null);
    call()
      .then((n) => setNote(n))
      .catch((e: unknown) => setError(failText(e)))
      .finally(() => setBusy(false));
  };

  const current: TripChoice = { days, tempKey, laundry };

  const ask = () => {
    const choice = current;
    return run(async () => {
      const temp = TRIP_TEMPS.find((t) => t.key === choice.tempKey) ?? TRIP_TEMPS[0]!;
      const answer = await planTrip(API_URL, { days: choice.days, minTemp: temp.minTemp, maxTemp: temp.maxTemp, laundry: choice.laundry });
      setPlan({ choice, plan: answer });
      return null;
    });
  };

  const take = (p: TripPlan) =>
    run(async () => {
      const gone = await depart(API_URL, planIds(p));
      setPlan(null);
      await reload();
      return `${itemsCount(gone.length)} в поездке`;
    });

  const away = (items ?? []).filter((i) => i.status === 'ON_TRIP');
  const bring = (status: 'CLEAN' | 'IN_WASH') =>
    run(async () => {
      const returned = await returnItems(API_URL, away.map((i) => ({ id: i.id, status })));
      await reload();
      return `${itemsCount(returned.length)} ${status === 'CLEAN' ? 'снова в шкафу' : 'в стирке'}`;
    });

  const shown = plan !== null && sameTripChoice(plan.choice, current) ? plan.plan : null;
  const ids = shown ? planIds(shown) : [];

  return (
    <ScrollView style={styles.root} contentContainerStyle={styles.content} testID={items !== null || loadError !== null ? 'screen' : undefined}>
      <View style={styles.header}>
        <Button label="‹ Назад" kind="quiet" onPress={back} />
        <View style={styles.title}>
          <ScreenTitle title="Сборы в поездку" />
        </View>
      </View>

      <SectionTitle title="Сколько дней" />
      <View style={styles.chips}>
        {TRIP_DAYS.map((d) => (
          <Chip key={d} label={daysText(d)} selected={d === days} onPress={() => setDays(d)} />
        ))}
      </View>

      <SectionTitle title="Какая погода" />
      <View style={styles.chips}>
        {TRIP_TEMPS.map((t) => (
          <Chip key={t.key} label={t.label} selected={t.key === tempKey} onPress={() => setTempKey(t.key)} />
        ))}
      </View>

      <SectionTitle title="В дороге" />
      <View style={styles.chips}>
        <Chip label="есть стирка" selected={laundry} onPress={() => setLaundry(!laundry)} />
      </View>

      <View style={styles.action}>
        <Button label="Собрать" onPress={ask} />
      </View>

      {busy && <ActivityIndicator style={styles.action} />}
      {error !== null && <Text style={styles.error}>{error}</Text>}
      {note !== null && <Text style={styles.note}>{note}</Text>}

      {shown !== null && (
        <View>
          {shown.slots.map((slot) => (
            <View key={slot.type}>
              <SectionTitle title={slotTitle(slot)} />
              <ScrollView horizontal contentContainerStyle={styles.row}>
                {slot.items.map((item) => (
                  <ItemThumb key={item.id} item={item} />
                ))}
              </ScrollView>
            </View>
          ))}
          {shown.shortages.length > 0 && (
            <View style={styles.action}>
              {shown.shortages.map((s) => (
                <Text key={s.type} style={styles.short}>
                  {shortageText(s)}
                </Text>
              ))}
            </View>
          )}
          {ids.length > 0 ? (
            <View style={styles.action}>
              <Button label="Взять в поездку" onPress={() => take(shown)} />
            </View>
          ) : (
            <Text style={styles.short}>Чистых вещей для этой поездки нет</Text>
          )}
        </View>
      )}

      <SectionTitle title="Вернуться" />
      {loadError !== null && <Text style={styles.error}>{`Не удалось загрузить вещи: ${loadError}`}</Text>}
      {items === null && loadError === null && <ActivityIndicator />}
      {items !== null && away.length === 0 && <Text style={styles.short}>Сейчас ничего не в поездке</Text>}
      {away.length > 0 && (
        <View>
          <ScrollView horizontal contentContainerStyle={styles.row}>
            {away.map((item) => (
              <ItemThumb key={item.id} item={item} withStatus />
            ))}
          </ScrollView>
          <View style={styles.buttons}>
            <Button label="Всё чистое" kind="quiet" onPress={() => bring('CLEAN')} />
            <Button label="Всё в стирку" kind="quiet" onPress={() => bring('IN_WASH')} />
          </View>
        </View>
      )}
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  root: { flex: 1 },
  content: { paddingBottom: tokens.space.lg },
  header: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', gap: tokens.space.sm },
  title: { flex: 1 },
  chips: { flexDirection: 'row', flexWrap: 'wrap', gap: tokens.space.sm },
  row: { flexDirection: 'row', gap: tokens.space.sm, paddingVertical: tokens.space.xs },
  action: { marginTop: tokens.space.md },
  buttons: { flexDirection: 'row', gap: tokens.space.sm, marginTop: tokens.space.sm },
  short: { fontSize: tokens.font.size.sm, color: tokens.colour['ink-soft'], paddingVertical: tokens.space.xs },
  note: { marginTop: tokens.space.sm, fontSize: tokens.font.size.md, fontWeight: '700', color: tokens.colour.ink },
  error: { marginTop: tokens.space.sm, fontSize: tokens.font.size.sm, color: tokens.colour.terracotta },
});
