// HelperTile (DESIGN.md): square tile — drawn icon, two-line label, optional counter. Mockup «Главная»: «Собрать
// образ», «Что с чем носить», «Сборы в поездку», «Сейчас в стирке» with «3». The mockup's `.tile`: a card (`card`
// fill, radius `card`, shadow, padding `md`), at least 88 high, the 30 × 30 icon in the accent colour on top and the
// `sm` bold label at the bottom; the counter `.count` is a small `dusty-blue` pill with `card`-coloured text in the
// top right corner. Where the label breaks and what the pill says is helperTile.ts'. Draft — вид проверяет Aika.
import { StyleSheet, Text, View } from 'react-native';
import { SvgXml } from 'react-native-svg';
import { counterText, splitLabel } from './helperTile.ts';
import { type IconName, iconXml } from './icons.ts';
import { PaperCard } from './PaperCard.tsx';
import { pressProps } from './press.ts';
import { type AccentColour } from './RoundAction.tsx';
import { tokens } from './tokens.ts';

/** The five accent tokens; declared once, in RoundAction.tsx (WR-133). */
export type HelperAccent = AccentColour;

/** The mockup's `.tile svg` and `.tile` sizes in points; the token block has no such sizes. */
const ICON = 30;
const MIN_HEIGHT = 88;
/** The mockup's `.tile span` line height (1.2 of `sm`). */
const LINE_HEIGHT = Math.round(tokens.font.size.sm * 1.2);

export function HelperTile({ icon, accent, label, count, onPress }: {
  icon: IconName;
  accent: HelperAccent;
  label: string;
  count?: number;
  onPress?: () => void;
}) {
  const lines = splitLabel(label);
  const counter = counterText(count);
  const spoken = counter === null ? lines.join(' ') : `${lines.join(' ')}, ${counter}`;
  return (
    <View {...pressProps(onPress, spoken)}>
      <PaperCard style={styles.tile}>
        <SvgXml xml={iconXml(icon, tokens.colour[accent])} width={ICON} height={ICON} />
        <Text style={styles.label} numberOfLines={2}>{lines.join('\n')}</Text>
        {counter !== null && (
          <View style={styles.count}>
            <Text style={styles.countText}>{counter}</Text>
          </View>
        )}
      </PaperCard>
    </View>
  );
}

const styles = StyleSheet.create({
  tile: { minHeight: MIN_HEIGHT, justifyContent: 'space-between', gap: tokens.space.sm },
  label: { fontSize: tokens.font.size.sm, fontWeight: '700', lineHeight: LINE_HEIGHT, color: tokens.colour.ink },
  count: {
    position: 'absolute',
    top: tokens.space.sm + tokens.space.xxs,
    right: tokens.space.md,
    backgroundColor: tokens.colour['dusty-blue'],
    borderRadius: tokens.radius.pill,
    paddingVertical: tokens.space.xxs,
    paddingHorizontal: tokens.space.sm,
  },
  countText: { fontSize: tokens.font.size.xs, fontWeight: '800', color: tokens.colour.card },
});
