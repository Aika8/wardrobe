// OutfitCanvas (DESIGN.md): a ruled paper sheet where an outfit's items lie as a flat lay (home, builder).
// Draft — вид проверяет Aika. Where each drawing lies comes only from flatLay (positions are not tokens); everything
// else is a token: `paper` with `rule` hairlines every `xl`, radius `chip`. Each item is its ClothingDrawing (cut, else
// type; ADR-0005) in its colour; a type the contract does not know keeps its place but draws nothing (nothing is
// guessed). The canvas shows the items it is given; whether they go together is the server's answer (WhyItFits).
import { useState } from 'react';
import { type LayoutChangeEvent, StyleSheet, Text, View } from 'react-native';
import type { Item } from '../items.ts';
import { ClothingDrawing } from './ClothingDrawing.tsx';
import { flatLay } from './flatLay.ts';
import { garmentKind } from './garments.ts';
import { pressProps } from './press.ts';
import { tokens } from './tokens.ts';

type CanvasItem = Pick<Item, 'id' | 'name' | 'type' | 'colour'> & Partial<Pick<Item, 'cut' | 'pattern'>>;

export function OutfitCanvas({
  items,
  height,
  onItemPress,
}: {
  items: CanvasItem[];
  /** Height of the sheet in points (a drawing size, not a token: the mockups use 182 on home, 250 in the builder). */
  height: number;
  onItemPress?: (id: string) => void;
}) {
  const [width, setWidth] = useState(0);
  const onLayout = (e: LayoutChangeEvent) => setWidth(Math.floor(e.nativeEvent.layout.width));
  const byId = new Map(items.map((item) => [item.id, item]));
  const laid = flatLay(items, width, height);
  const rules = Math.floor(height / tokens.space.xl);

  return (
    <View style={[styles.sheet, { height }]} onLayout={onLayout}>
      {Array.from({ length: rules }, (_, i) => (
        <View key={`rule-${i}`} style={[styles.rule, { top: (i + 1) * tokens.space.xl - tokens.line.hair }]} />
      ))}
      {items.length === 0 && (
        <View style={styles.empty}>
          <Text style={styles.emptyText}>Пока пусто</Text>
        </View>
      )}
      {laid.map((box) => {
        const item = byId.get(box.id)!;
        const kind = garmentKind(item.type, item.cut);
        const press = onItemPress ? () => onItemPress(item.id) : undefined;
        return (
          <View
            key={box.id}
            style={[styles.item, { left: box.x, top: box.y, width: box.size, height: box.size, zIndex: box.z }]}
            accessible
            accessibilityLabel={item.name}
            {...pressProps(press, item.name)}
          >
            {kind && (
              <ClothingDrawing kind={kind} colour={item.colour} size={box.size} striped={item.pattern === 'STRIPED'} />
            )}
          </View>
        );
      })}
    </View>
  );
}

const styles = StyleSheet.create({
  sheet: {
    position: 'relative',
    overflow: 'hidden',
    backgroundColor: tokens.colour.paper,
    borderRadius: tokens.radius.chip,
  },
  rule: {
    position: 'absolute',
    left: 0,
    right: 0,
    height: tokens.line.hair,
    backgroundColor: tokens.colour.rule,
  },
  empty: { position: 'absolute', top: 0, right: 0, bottom: 0, left: 0, alignItems: 'center', justifyContent: 'center' },
  emptyText: { fontSize: tokens.font.size.sm, color: tokens.colour['ink-faint'] },
  item: { position: 'absolute' },
});
