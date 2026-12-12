// ItemStrip (DESIGN.md): a horizontal row of ItemThumbs; items that cannot be worn are faded with their status word
// (mockup «Конструктор образа», `.strip .it.away`). Which items are faded is the server's word (`wearable`, see
// itemStrip.ts). Faded items stay pressable: the server says ✗ when an outfit holds them. Draft — вид проверяет Aika.
import { ScrollView, StyleSheet, Text, View } from 'react-native';
import type { Item } from '../items.ts';
import { ItemThumb } from './ItemThumb.tsx';
import { stripEntries } from './itemStrip.ts';
import { pressProps } from './press.ts';
import { tokens } from './tokens.ts';

/** Width of a column, as in the mockup (`.strip .it { width: 64px }`): a drawing size, not a token. */
const COLUMN = 64;
/** The faded entry's opacity, as in the mockup (`.strip .it.away { opacity: .45 }`). */
const FADED = 0.45;

export function ItemStrip({ items, selected = [], onItemPress }: {
  items: readonly Item[];
  selected?: readonly string[];
  onItemPress?: (id: string) => void;
}) {
  return (
    <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={styles.strip}>
      {stripEntries(items).map((e) => {
        const isSelected = selected.includes(e.id);
        return (
          <View
            key={e.id}
            style={[styles.column, e.faded && styles.faded]}
            accessibilityState={{ selected: isSelected }}
            {...pressProps(onItemPress && (() => onItemPress(e.id)), `${e.item.name}, ${e.caption}`)}
          >
            <View style={[styles.thumb, isSelected && styles.selected]}>
              <ItemThumb item={e.item} shape="square" size={COLUMN} />
            </View>
            <Text style={styles.caption} numberOfLines={1} ellipsizeMode="tail">{e.caption}</Text>
          </View>
        );
      })}
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  strip: {
    gap: tokens.space.sm,
    paddingTop: tokens.space.md,
    paddingHorizontal: tokens.space.xxs,
    paddingBottom: tokens.space.xs,
  },
  column: { width: COLUMN, alignItems: 'center', gap: tokens.space.xs },
  faded: { opacity: FADED },
  thumb: { borderRadius: tokens.radius.chip },
  selected: { boxShadow: `0 0 0 1.5px ${tokens.colour.ink}` },
  caption: {
    width: COLUMN,
    textAlign: 'center',
    fontSize: tokens.font.size.xs,
    fontWeight: '700',
    color: tokens.colour['ink-soft'],
  },
});
