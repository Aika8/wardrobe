// StatusSwitch (DESIGN.md): four-way control of an item's status; only the moves the server allows are active.
// The mockup's `.sw`: a `paper-deep` track, radius `card`, four equal cells with an icon over an `xs` bold word; the
// current cell raised (`card`, shadow, `ink`), the others `ink-soft`, the ones the server does not allow faded.
// Each icon is in its status colour, always next to the word (colour alone is never enough). Which cell is which is
// switchCells' (statusSwitch.ts). Draft — вид проверяет Aika.
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { SvgXml } from 'react-native-svg';
import type { ItemStatus } from '../items.ts';
import { iconXml } from './icons.ts';
import { statusColour } from './status.ts';
import { switchCells } from './statusSwitch.ts';
import { tokens } from './tokens.ts';

/** The mockup's `.sw div svg`: 20 × 20. */
const ICON = 20;
/** The mockup's `.sw .off`: a move the server does not allow is drawn at this opacity. */
const OFF_OPACITY = 0.38;

export function StatusSwitch({ status, next, onMove, busy = false }: {
  status: ItemStatus;
  next: readonly ItemStatus[];
  onMove: (status: ItemStatus) => void;
  busy?: boolean;
}) {
  return (
    <View style={styles.track} accessibilityRole="radiogroup">
      {switchCells(status, next).map((cell) => {
        const content = (
          <>
            <SvgXml xml={iconXml(cell.icon, statusColour(cell.status))} width={ICON} height={ICON} />
            <Text style={[styles.word, cell.state === 'current' && styles.wordCurrent]} numberOfLines={1}>
              {cell.label}
            </Text>
          </>
        );
        if (cell.state === 'move') {
          return (
            <Pressable
              key={cell.status}
              disabled={busy}
              onPress={() => { if (!busy) onMove(cell.status); }}
              accessibilityRole="button"
              accessibilityLabel={cell.label}
              accessibilityState={{ disabled: busy }}
              style={styles.cell}
            >
              {content}
            </Pressable>
          );
        }
        return (
          <View
            key={cell.status}
            accessibilityLabel={cell.label}
            accessibilityState={cell.state === 'current' ? { selected: true } : { disabled: true }}
            style={[styles.cell, cell.state === 'current' && styles.current, cell.state === 'off' && styles.off]}
          >
            {content}
          </View>
        );
      })}
    </View>
  );
}

const styles = StyleSheet.create({
  track: {
    flexDirection: 'row',
    backgroundColor: tokens.colour['paper-deep'],
    borderRadius: tokens.radius.card,
    padding: tokens.space.xs,
    gap: tokens.space.xs,
  },
  cell: {
    flex: 1,
    alignItems: 'center',
    gap: tokens.space.xs,
    borderRadius: tokens.radius.chip,
    paddingVertical: tokens.space.sm,
    paddingHorizontal: tokens.space.xxs,
  },
  current: { backgroundColor: tokens.colour.card, boxShadow: tokens.shadow.card },
  off: { opacity: OFF_OPACITY },
  word: { fontSize: tokens.font.size.xs, fontWeight: '700', color: tokens.colour['ink-soft'], textAlign: 'center' },
  wordCurrent: { color: tokens.colour.ink },
});
