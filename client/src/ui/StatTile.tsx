// StatTile (DESIGN.md): number + label on a card — mockup «Календарь образов», «Итоги месяца»: «14 / образов
// записано», a drawing / «чаще всего: тёмные брюки». The mockup's `.stat`: card colour, radius `card`, shadow, small
// padding, centred; the number big and bold, the label `xs` in `ink-soft`, at most two lines. A number goes through
// numberText («1 234»); a node (a ClothingDrawing a screen passes) is shown as is. The label is a string or three
// forms (one, few, many): with a number value the form agrees with it (statLabel), with a node the `many` form.
// Draft — вид проверяет Aika.
import type { ReactNode } from 'react';
import { StyleSheet, Text, View } from 'react-native';
import { PaperCard } from './PaperCard.tsx';
import type { PluralForms } from '../plural.ts';
import { numberText, statLabel } from './statTile.ts';
import { tokens } from './tokens.ts';

export function StatTile({ value, label }: { value: string | number | ReactNode; label: string | PluralForms }) {
  const shown = typeof value === 'number' ? numberText(value) : value;
  const words =
    typeof value === 'number' ? statLabel(value, label) : typeof label === 'string' ? label : label[2];
  return (
    <PaperCard style={styles.card}>
      <View style={styles.value}>
        {typeof shown === 'string' ? <Text style={styles.number}>{shown}</Text> : shown}
      </View>
      <Text style={styles.label} numberOfLines={2}>{words}</Text>
    </PaperCard>
  );
}

const styles = StyleSheet.create({
  card: { padding: tokens.space.sm, alignItems: 'center' },
  value: { alignItems: 'center', justifyContent: 'center' },
  number: { fontSize: tokens.font.size.lg, fontWeight: '800', color: tokens.colour.ink, textAlign: 'center' },
  label: {
    fontSize: tokens.font.size.xs,
    fontWeight: '700',
    color: tokens.colour['ink-soft'],
    textAlign: 'center',
  },
});
