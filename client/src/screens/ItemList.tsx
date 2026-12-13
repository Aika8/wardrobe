// The item list screen (route `list`, param = status filter, e.g. '#/list/IN_WASH'). Draft — вид проверяет Aika.
// Logic lives in src/items.ts and src/filter.ts. Built from the UI kit and tokens only (ADR-0004 pilot): each item is
// a PaperCard row with its ItemThumb, its name and its StatusDot (colour and word, DESIGN.md).
import { useEffect, useState } from 'react';
import { ActivityIndicator, FlatList, StyleSheet, Text, View } from 'react-native';
import { FILTER_STATUSES, filterByStatus, filterChips, type StatusFilter } from '../filter.ts';
import type { Item } from '../items.ts';
import type { ScreenProps } from '../nav.ts';
import { Chip } from '../ui/Chip.tsx';
import { chipStatus } from '../ui/chipStatus.ts';
import { ItemThumb } from '../ui/ItemThumb.tsx';
import { PaperCard } from '../ui/PaperCard.tsx';
import { pressProps } from '../ui/press.ts';
import { ScreenTitle } from '../ui/ScreenTitle.tsx';
import { StatusDot } from '../ui/StatusDot.tsx';
import { tokens } from '../ui/tokens.ts';
import { loadItems, messageOf } from './loadItems.ts';

/** The route's param as a filter: a known status, else «Все». */
function filterOf(param: string | undefined): StatusFilter {
  return FILTER_STATUSES.find((s) => s === param) ?? 'ALL';
}

export function ItemList({ route, go, reset }: ScreenProps) {
  const [items, setItems] = useState<Item[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const filter = filterOf(route.param);

  useEffect(() => {
    loadItems()
      .then(setItems)
      .catch((e: unknown) => setError(messageOf(e)));
  }, []);

  const setFilter = (key: StatusFilter) => reset(key === 'ALL' ? { name: 'list' } : { name: 'list', param: key });

  return (
    <View style={styles.root} testID={items ? 'screen' : undefined}>
      <ScreenTitle title="Гардероб" />
      {error && <Text style={styles.error}>Не удалось загрузить вещи: {error}</Text>}
      {!error && !items && <ActivityIndicator color={tokens.colour['ink-soft']} />}
      {items && (
        <View style={styles.chips}>
          {filterChips(items).map((c) => (
            <Chip
              key={c.key}
              label={c.label}
              count={c.count}
              status={chipStatus(c.key)}
              selected={c.key === filter}
              onPress={() => setFilter(c.key)}
            />
          ))}
        </View>
      )}
      {items && (
        <FlatList
          data={filterByStatus(items, filter)}
          keyExtractor={(i) => i.id}
          renderItem={({ item }) => (
            <View style={styles.press} {...pressProps(() => go({ name: 'item', param: item.id }), item.name)}>
              <PaperCard style={styles.row}>
                <ItemThumb item={item} size={THUMB} />
                <Text style={styles.name} numberOfLines={2}>{item.name}</Text>
                <StatusDot status={item.status} />
              </PaperCard>
            </View>
          )}
        />
      )}
    </View>
  );
}

/** Side of a row's ItemThumb in points (a drawing size, not a token: DESIGN.md). */
const THUMB = 48;

const styles = StyleSheet.create({
  root: { flex: 1 },
  error: { fontSize: tokens.font.size.sm, color: tokens.colour.terracotta },
  chips: { flexDirection: 'row', flexWrap: 'wrap', gap: tokens.space.sm, marginBottom: tokens.space.md },
  press: { marginBottom: tokens.space.sm },
  row: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: tokens.space.md,
    paddingVertical: tokens.space.sm,
    paddingHorizontal: tokens.space.md,
  },
  name: { flex: 1, fontSize: tokens.font.size.md, fontWeight: '600', color: tokens.colour.ink },
});
