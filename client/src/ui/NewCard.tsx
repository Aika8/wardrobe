// NewCard (DESIGN.md): a dashed card with «+» and a label — mockup «Шкаф»: «+ Новая подборка» beside the collection
// cards. As the mockup's `.newc`: a 1.5 dashed border in `ink-faint`, radius `card`, no fill and no shadow; «+» in
// size `title` above the label in `sm` bold `ink-soft`, centred. Without `onPress` it is a plain View (no pressed
// state); with it, a Pressable. Draft — вид проверяет Aika.
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { tokens } from './tokens.ts';

/** The mockup's dashed border is 1.5 px wide (`line.dashed` in the tokens: "1.5 dashed rule"). */
const DASHED_WIDTH = 1.5;

export function NewCard({ label, onPress, minHeight }: { label: string; onPress?: () => void; minHeight?: number }) {
  const box = [styles.card, minHeight === undefined ? null : { minHeight }];
  const inside = (
    <>
      <Text style={styles.plus}>+</Text>
      <Text style={styles.label}>{label}</Text>
    </>
  );
  if (!onPress) return <View style={box} accessible accessibilityLabel={label}>{inside}</View>;
  return (
    <Pressable style={box} onPress={onPress} accessibilityRole="button" accessibilityLabel={label}>
      {inside}
    </Pressable>
  );
}

const styles = StyleSheet.create({
  card: {
    borderWidth: DASHED_WIDTH,
    borderStyle: 'dashed',
    borderColor: tokens.colour['ink-faint'],
    borderRadius: tokens.radius.card,
    alignItems: 'center',
    justifyContent: 'center',
    gap: tokens.space.xs,
    padding: tokens.space.sm,
  },
  plus: {
    fontSize: tokens.font.size.title,
    lineHeight: tokens.font.size.title,
    fontWeight: '700',
    color: tokens.colour['ink-soft'],
  },
  label: {
    fontSize: tokens.font.size.sm,
    fontWeight: '700',
    color: tokens.colour['ink-soft'],
    textAlign: 'center',
  },
});
