// CategoryTabs (DESIGN.md): text tabs with an underline in `terracotta` — builder «Все · Верх · Низ · Верхняя · Обувь
// · Аксессуары», doll «Верх · Низ · Платья · Верхняя». The mockup's `.tabs`: a row of `sm` bold titles in `ink-faint`
// with `lg` gaps, the selected one `ink` with a 2.5 px `terracotta` underline, a hairline `rule` under the row. The row
// scrolls sideways when it does not fit. Generic: the screen passes the tabs; which one is selected is
// tabCells' (categoryTabs.ts). Draft — вид проверяет Aika.
import { Pressable, ScrollView, StyleSheet, Text, View } from 'react-native';
import { type Tab, tabCells, tabCountText } from './categoryTabs.ts';
import { tokens } from './tokens.ts';

/** The selected tab's underline, as the mockup's `inset 0 -2.5px 0`; the token block has no such width. */
const UNDERLINE = 2.5;

export function CategoryTabs({ tabs, selected, onSelect }: {
  tabs: Tab[];
  selected: string;
  onSelect: (key: string) => void;
}) {
  const cells = tabCells(tabs, selected);
  const counts = new Map(tabs.map((tab) => [tab.key, tab.count]));
  return (
    <View style={styles.rule}>
      <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={styles.row}>
        {cells.map((cell) => {
          const count = counts.get(cell.key);
          const countText = count === undefined ? undefined : tabCountText(count);
          return (
            <Pressable
              key={cell.key}
              onPress={() => onSelect(cell.key)}
              accessibilityRole="tab"
              accessibilityState={{ selected: cell.selected }}
              accessibilityLabel={countText === undefined ? cell.title : `${cell.title} ${countText}`}
              style={[styles.tab, cell.selected && styles.on]}
            >
              <Text style={[styles.title, cell.selected && styles.titleOn]} numberOfLines={1}>
                {cell.title}
                {countText !== undefined && <Text style={styles.count}> {countText}</Text>}
              </Text>
            </Pressable>
          );
        })}
      </ScrollView>
    </View>
  );
}

const styles = StyleSheet.create({
  rule: { borderBottomWidth: tokens.line.hair, borderBottomColor: tokens.colour.rule },
  row: { flexDirection: 'row', gap: tokens.space.lg, paddingHorizontal: tokens.space.xxs },
  tab: {
    paddingVertical: tokens.space.sm,
    borderBottomWidth: UNDERLINE,
    borderBottomColor: 'transparent',
  },
  on: { borderBottomColor: tokens.colour.terracotta },
  title: { fontSize: tokens.font.size.sm, fontWeight: '700', color: tokens.colour['ink-faint'] },
  titleOn: { color: tokens.colour.ink },
  count: { fontSize: tokens.font.size.xs, fontWeight: '600' },
});
