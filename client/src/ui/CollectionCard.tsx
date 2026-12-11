// CollectionCard (DESIGN.md): a 2×2 collage of a collection's items, «+N», its name and count — mockup «Шкаф»:
// «Офис · 17 вещей · +14». It only draws `collectionCard(c)` of src/collections.ts (WR-124): which items are thumbs,
// the «+N» and the count text are decided there, never here. As the mockup's `.coll`: a PaperCard with padding `sm`;
// square cells in `paper`, radius `chip`, gap `xs`, the drawing 70% of a cell; «+N» `sm` extra bold `ink-soft`; the
// name `sm` bold, the count `xs` `ink-soft`. A cell holds the ClothingDrawing itself, not an ItemThumb: the square
// ItemThumb is a `card`-coloured card with a shadow, the mockup's cell is flat `paper`. Draft — вид проверяет Aika.
import { useState } from 'react';
import { type LayoutChangeEvent, Pressable, StyleSheet, Text, View } from 'react-native';
import type { CollectionCardView } from '../collections.ts';
import type { Item } from '../items.ts';
import { ClothingDrawing } from './ClothingDrawing.tsx';
import { garmentKind } from './garments.ts';
import { PaperCard } from './PaperCard.tsx';
import { tokens } from './tokens.ts';

/** The collage has 4 cells, two to a row. */
const CELLS = 4;
/** Share of a cell the drawing takes, as in the mockup (`.coll .g svg { width: 70% }`). */
const DRAWING_SHARE = 0.7;

function Cell({ item, more, side }: { item?: Item; more?: string; side: number }) {
  const kind = item ? garmentKind(item.type, item.cut) : null;
  return (
    <View style={[styles.cell, { width: side, height: side }]} accessible={item !== undefined} accessibilityLabel={item?.name}>
      {item && kind && (
        <ClothingDrawing
          kind={kind}
          colour={item.colour}
          size={Math.round(side * DRAWING_SHARE)}
          striped={item.pattern === 'STRIPED'}
        />
      )}
      {more !== undefined && <Text style={styles.more}>{more}</Text>}
    </View>
  );
}

export function CollectionCard({ card, onPress }: { card: CollectionCardView; onPress?: () => void }) {
  // A cell is square and half the grid wide (less the gap); its side is measured from the grid, so the cells and
  // their drawings follow the card's width. Until the first layout the cells have no size.
  const [side, setSide] = useState(0);
  const onGridLayout = (e: LayoutChangeEvent) => {
    const next = Math.floor((e.nativeEvent.layout.width - tokens.space.xs) / 2);
    if (next !== side) setSide(next);
  };
  const cells = Array.from({ length: CELLS }, (_, i) => {
    const thumb = card.thumbs[i];
    if (thumb) return <Cell key={thumb.id} item={thumb} side={side} />;
    if (i === CELLS - 1 && card.more !== null) return <Cell key="more" more={card.more} side={side} />;
    return <Cell key={`empty-${i}`} side={side} />;
  });
  const inside = (
    <PaperCard style={styles.card}>
      <View style={styles.grid} onLayout={onGridLayout}>{cells}</View>
      <Text style={styles.name}>{card.name}</Text>
      <Text style={styles.count}>{card.countText}</Text>
    </PaperCard>
  );
  const label = `${card.name}, ${card.countText}`;
  if (!onPress) return <View accessible accessibilityLabel={label}>{inside}</View>;
  return (
    <Pressable onPress={onPress} accessibilityRole="button" accessibilityLabel={label}>
      {inside}
    </Pressable>
  );
}

const styles = StyleSheet.create({
  card: { padding: tokens.space.sm },
  grid: {
    flexDirection: 'row',
    flexWrap: 'wrap',
    gap: tokens.space.xs,
    marginBottom: tokens.space.sm,
  },
  cell: {
    borderRadius: tokens.radius.chip,
    backgroundColor: tokens.colour.paper,
    alignItems: 'center',
    justifyContent: 'center',
  },
  more: { fontSize: tokens.font.size.sm, fontWeight: '800', color: tokens.colour['ink-soft'] },
  name: { fontSize: tokens.font.size.sm, fontWeight: '700', color: tokens.colour.ink },
  count: { fontSize: tokens.font.size.xs, fontWeight: '600', color: tokens.colour['ink-soft'] },
});
