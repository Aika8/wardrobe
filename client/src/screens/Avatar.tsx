// Route `me` (param = item ids, comma-separated; none: the first top and bottom): the doll dressed by the server
// (POST /avatar/dress) on the one invented figure (WR-027). Draft — вид проверяет Aika. Layout of the mockup
// «6 · Кукла для примерки»: the doll and the measurements on one card, «Как сидит» with the fit notes below, then
// the doll's CategoryTabs and an ItemStrip to choose what it tries on (WR-156): a tap asks the server again; its 409
// problems are shown and the last good drawing stays.
import { useEffect, useMemo, useState } from 'react';
import { ActivityIndicator, ScrollView, StyleSheet, Text, View } from 'react-native';
import { dress } from '../avatar/api.ts';
import { FitNote } from '../avatar/FitNote.tsx';
import { FittedDoll } from '../avatar/FittedDoll.tsx';
import { MeasureRow } from '../avatar/MeasureRow.tsx';
import { fitRows, INVENTED_FIGURE, measureRows, missingIds, outfitRequest } from '../avatar/outfit.ts';
import { choose, itemsForTab, sizedFitRows, TRY_TABS, type TryTabKey } from '../avatar/tryOn.ts';
import type { DressedAvatar, DressRequest } from '../avatar/types.ts';
import { API_URL } from '../config.ts';
import type { Item } from '../items.ts';
import type { ScreenProps } from '../nav.ts';
import { Button } from '../ui/Button.tsx';
import { CategoryTabs } from '../ui/CategoryTabs.tsx';
import { ItemStrip } from '../ui/ItemStrip.tsx';
import { PaperCard } from '../ui/PaperCard.tsx';
import { ScreenTitle } from '../ui/ScreenTitle.tsx';
import { SectionTitle } from '../ui/SectionTitle.tsx';
import { tokens } from '../ui/tokens.ts';
import { loadItems, messageOf } from './loadItems.ts';

const DOLL_HEIGHT = 360;

export function Avatar({ route, back }: ScreenProps) {
  const [state, setState] = useState<{ items: Item[]; request: DressRequest; answer: DressedAvatar } | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [tab, setTab] = useState<TryTabKey>('TOP');
  // The ids chosen by the last tap while the server has not drawn them (asking, or refused with 409); else null.
  const [picked, setPicked] = useState<string[] | null>(null);
  const [problem, setProblem] = useState<string | null>(null);
  // Which tap is the latest: an answer to an earlier tap that arrives after a later one is dropped.
  const [taps] = useState({ n: 0 });

  useEffect(() => {
    setState(null);
    setError(null);
    setPicked(null);
    setProblem(null);
    taps.n += 1;
    // An answer for an earlier param that arrives after the param changed is dropped (AUTO-20261126-4).
    let live = true;
    loadItems()
      .then(async (items) => {
        const request = outfitRequest(items, route.param);
        return { items, request, answer: await dress(API_URL, request) };
      })
      .then((s) => {
        if (live) setState(s);
      })
      .catch((e: unknown) => {
        if (live) setError(messageOf(e));
      });
    return () => {
      live = false;
    };
  }, [route.param]);

  const colours = useMemo(
    () => Object.fromEntries((state?.items ?? []).map((i) => [i.id, i.colour])),
    [state],
  );

  // Ids the link names that the wardrobe does not have: said once, not dropped in silence (AUTO-20261204-2).
  const missing = useMemo(() => (state === null ? [] : missingIds(state.items, route.param)), [state, route.param]);

  const chosen = picked ?? state?.request.items.map((i) => i.id) ?? [];

  // Same figure, same call as the first drawing (WR-027): no sizes, the chosen items in tab order.
  function tryOn(id: string) {
    if (state === null) return;
    const item = state.items.find((i) => i.id === id);
    if (item === undefined) return;
    const next = choose(chosen, item, state.items);
    const request: DressRequest = { measurements: INVENTED_FIGURE, items: next.map((i) => ({ id: i })) };
    const tap = ++taps.n;
    setPicked(next);
    dress(API_URL, request)
      .then((answer) => {
        if (tap !== taps.n) return;
        setState({ items: state.items, request, answer });
        setPicked(null);
        setProblem(null);
      })
      .catch((e: unknown) => {
        if (tap === taps.n) setProblem(messageOf(e));
      });
  }

  return (
    <ScrollView style={styles.root} testID={state ? 'screen' : undefined}>
      <View style={styles.top}>
        <Button label="‹ Назад" kind="quiet" onPress={back} />
        <Text style={styles.draft}>черновик · вид проверяет Aika</Text>
      </View>
      <ScreenTitle title="Примерка" subtitle="Фигура по меркам, вещи — слоями" />
      {error !== null && <Text style={styles.error}>Не удалось одеть фигуру: {error}</Text>}
      {error === null && state === null && <ActivityIndicator color={tokens.colour['ink-soft']} />}
      {state && (
        <>
          <PaperCard style={styles.dollCard}>
            <FittedDoll answer={state.answer} colours={colours} height={DOLL_HEIGHT} />
            <View style={styles.measures}>
              <Text style={styles.measureTitle}>Мерки</Text>
              {measureRows(INVENTED_FIGURE).map((r, i) => (
                <MeasureRow key={r.label} label={r.label} value={r.value} first={i === 0} />
              ))}
              <Text style={styles.note}>Придуманная фигура.</Text>
            </View>
          </PaperCard>
          <SectionTitle title="Как сидит" />
          <PaperCard style={styles.fitCard}>
            {missing.length > 0 && <Text style={styles.note}>Нет в гардеробе: {missing.join(', ')}</Text>}
            {state.answer.layers.length === 0 && <Text style={styles.note}>Вещей нет — фигура без одежды.</Text>}
            {sizedFitRows(
              fitRows(state.answer.layers, state.items),
              state.answer.layers.map((l) => l.itemId),
              state.request,
            ).map((r) => (
              <FitNote key={r.n} n={r.n} name={r.name} text={r.text} ok={r.ok} />
            ))}
          </PaperCard>
          <View style={styles.tabs}>
            <CategoryTabs tabs={[...TRY_TABS]} selected={tab} onSelect={(key) => setTab(key as TryTabKey)} />
          </View>
          {problem !== null && <Text style={styles.problem}>{problem}</Text>}
          <ItemStrip items={itemsForTab(state.items, tab)} selected={chosen} onItemPress={tryOn} />
        </>
      )}
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  root: { flex: 1 },
  top: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center' },
  draft: { fontSize: tokens.font.size.xs, color: tokens.colour['ink-faint'] },
  error: { marginTop: tokens.space.md, fontSize: tokens.font.size.sm, color: tokens.colour.terracotta },
  dollCard: { flexDirection: 'row', gap: tokens.space.sm, padding: tokens.space.sm },
  measures: { flex: 1, minWidth: 0 },
  measureTitle: { fontSize: tokens.font.size.section, fontWeight: '700', color: tokens.colour.ink },
  note: { fontSize: tokens.font.size.xs, color: tokens.colour['ink-faint'], marginTop: tokens.space.xs },
  tabs: { marginTop: tokens.space.md },
  problem: { marginTop: tokens.space.sm, fontSize: tokens.font.size.sm, color: tokens.colour['ink-soft'] },
  fitCard: { paddingVertical: tokens.space.sm, paddingHorizontal: tokens.space.md },
});
