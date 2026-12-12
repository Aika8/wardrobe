// CalendarMonth (DESIGN.md): a month grid where a day holds the thumb of that day's outfit — mockup «Календарь
// образов», `.cal`. Draft — вид проверяет Aika. The weeks come from the caller (monthGrid, WR-128) and what each cell
// shows from cellModels; this component does no date arithmetic. A header row «Пн … Вс» (`xs`, extra bold,
// `ink-faint`); day cells with aspect .78, `card` fill, radius `chip`, shadow, the day number top centre (`xs` bold
// `ink-soft`); a day outside the month is transparent with `ink-faint`; today has an inset ring in `terracotta`; a
// day's item is a small ClothingDrawing (cut, else type; ADR-0005) at the bottom of the cell. A type the contract does
// not know draws nothing (nothing is guessed).
import { StyleSheet, Text, View } from 'react-native';
import { type GridDay, WEEKDAYS_SHORT } from '../dates.ts';
import type { Item } from '../items.ts';
import { cellModels } from './calendarMonth.ts';
import { ClothingDrawing } from './ClothingDrawing.tsx';
import { garmentKind } from './garments.ts';
import { pressProps } from './press.ts';
import { tokens } from './tokens.ts';

type Thumb = Pick<Item, 'name' | 'type' | 'colour'> & Partial<Pick<Item, 'cut' | 'pattern'>>;

/** Side of a day's drawing in points (a drawing size, not a token: the mockup's 28 px). */
const THUMB = 28;
/** A day cell's width to height (the mockup's `aspect-ratio: .78`). */
const CELL_ASPECT = 0.78;

export function CalendarMonth({
  weeks,
  thumbs,
  today,
  onDay,
}: {
  weeks: readonly (readonly GridDay[])[];
  thumbs: Readonly<Record<string, Thumb>>;
  today: string;
  onDay?: (iso: string) => void;
}) {
  const rows = cellModels(weeks, thumbs, today);
  return (
    <View style={styles.grid}>
      <View style={styles.row}>
        {WEEKDAYS_SHORT.map((name) => (
          <Text key={name} style={styles.head}>{name}</Text>
        ))}
      </View>
      {rows.map((row) => (
        <View key={row[0]!.iso} style={styles.row}>
          {row.map((cell) => {
            const kind = cell.item ? garmentKind(cell.item.type, cell.item.cut) : null;
            const press = onDay && cell.kind !== 'out' ? () => onDay(cell.iso) : undefined;
            const label = cell.item ? `${cell.day}, ${cell.item.name}` : String(cell.day);
            return (
              <View
                key={cell.iso}
                style={[styles.cell, cell.kind === 'out' && styles.out, cell.kind === 'today' && styles.today]}
                testID={`cal-${cell.iso}`}
                {...pressProps(press, label)}
              >
                <Text style={[styles.day, cell.kind === 'out' && styles.dayOut]}>{cell.day}</Text>
                {cell.item && kind && (
                  <View style={styles.thumb}>
                    <ClothingDrawing
                      kind={kind}
                      colour={cell.item.colour}
                      size={THUMB}
                      striped={cell.item.pattern === 'STRIPED'}
                    />
                  </View>
                )}
              </View>
            );
          })}
        </View>
      ))}
    </View>
  );
}

const styles = StyleSheet.create({
  grid: { gap: tokens.space.xs },
  row: { flexDirection: 'row', gap: tokens.space.xs },
  head: {
    flex: 1,
    textAlign: 'center',
    fontSize: tokens.font.size.xs,
    fontWeight: '800',
    color: tokens.colour['ink-faint'],
    paddingBottom: tokens.space.xxs,
  },
  cell: {
    flex: 1,
    aspectRatio: CELL_ASPECT,
    position: 'relative',
    alignItems: 'center',
    backgroundColor: tokens.colour.card,
    borderRadius: tokens.radius.chip,
    boxShadow: tokens.shadow.card,
    paddingTop: tokens.space.xxs,
  },
  out: { backgroundColor: 'transparent', boxShadow: 'none' },
  // The mockup's `inset 0 0 0 2px`: the ring is `space.xxs` (2) wide.
  today: { boxShadow: `inset 0 0 0 ${tokens.space.xxs}px ${tokens.colour.terracotta}` },
  day: { fontSize: tokens.font.size.xs, fontWeight: '700', color: tokens.colour['ink-soft'] },
  dayOut: { color: tokens.colour['ink-faint'] },
  thumb: { position: 'absolute', bottom: 3, left: 0, right: 0, alignItems: 'center' },
});
