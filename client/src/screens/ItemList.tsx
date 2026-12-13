// The item list screen (route `list`, param = status filter, e.g. '#/list/IN_WASH'). Draft — вид проверяет Aika.
// Logic lives in ./itemListView.ts (rows, count line), src/items.ts and src/filter.ts. Built from DESIGN.md
// components and tokens only: ScreenTitle «Мой шкаф» with the count line, the chip row, and a PaperCard row per item
// with its ItemThumb, its name and its StatusBadge.
import { useEffect, useState } from 'react';
import { ActivityIndicator, FlatList, StyleSheet, Text, View } from 'react-native';
import { filterChips, type StatusFilter } from '../filter.ts';
import type { Item } from '../items.ts';
import type { ScreenProps } from '../nav.ts';
import { Chip } from '../ui/Chip.tsx';
import { chipStatus } from '../ui/chipStatus.ts';
import { ItemThumb } from '../ui/ItemThumb.tsx';
import { PaperCard } from '../ui/PaperCard.tsx';
import { pressProps } from '../ui/press.ts';
import { ScreenTitle } from '../ui/ScreenTitle.tsx';
import { StatusBadge } from '../ui/StatusBadge.tsx';
import { tokens } from '../ui/tokens.ts';
import { countLine, filterOf, itemRows, LIST_TITLE, ROW_THUMB } from './itemListView.ts';
import { loadItems, messageOf } from './loadItems.ts';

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
      <ScreenTitle title={LIST_TITLE} subtitle={items ? countLine(items) : undefined} />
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
          data={itemRows(items, filter)}
          keyExtractor={(r) => r.id}
          renderItem={({ item: row }) => (
            <View style={styles.press} {...pressProps(() => go({ name: 'item', param: row.id }), row.label)}>
              <PaperCard style={styles.row}>
                <ItemThumb item={row.item} size={ROW_THUMB} />
                <Text style={styles.name} numberOfLines={2}>{row.name}</Text>
                <StatusBadge status={row.status} />
              </PaperCard>
            </View>
          )}
        />
      )}
    </View>
  );
}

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
