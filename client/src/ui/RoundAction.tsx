// RoundAction (DESIGN.md): a round button with a drawn icon and a word under it — mockup «Шкаф»: «Носка», «Хочу»,
// «Поездка», «Нужно ли?». As the mockup's `.ract`: a 56 px circle in `card` with the shadow, the icon (ICONS, 26 px)
// in the accent colour; the word under it `xs` bold `ink`, centred, 76 wide. Without `onPress` it is a plain View
// and the word is `ink-faint` (a place that has no screen yet). Draft — вид проверяет Aika.
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { SvgXml } from 'react-native-svg';
import { type IconName, iconXml } from './icons.ts';
import { tokens } from './tokens.ts';

/** The accent colours of the tokens an icon may be drawn in (DESIGN.md: «at most one accent per control»). */
export type AccentColour = 'terracotta' | 'sage' | 'mustard' | 'dusty-blue' | 'plum';

/** Sizes of the mockup's `.ract`: circle 56, icon 26, column 76 (drawing sizes, not tokens). */
const CIRCLE = 56;
const ICON = 26;
const WIDTH = 76;

export function RoundAction({
  icon,
  accent,
  label,
  onPress,
}: {
  icon: IconName;
  accent: AccentColour;
  label: string;
  onPress?: () => void;
}) {
  const inside = (
    <>
      <View style={styles.circle}>
        <SvgXml xml={iconXml(icon, tokens.colour[accent])} width={ICON} height={ICON} />
      </View>
      <Text style={[styles.label, onPress ? null : styles.idle]}>{label}</Text>
    </>
  );
  if (!onPress) return <View style={styles.action} accessible accessibilityLabel={label}>{inside}</View>;
  return (
    <Pressable style={styles.action} onPress={onPress} accessibilityRole="button" accessibilityLabel={label}>
      {inside}
    </Pressable>
  );
}

const styles = StyleSheet.create({
  action: { width: WIDTH, alignItems: 'center', gap: tokens.space.xs },
  circle: {
    width: CIRCLE,
    height: CIRCLE,
    borderRadius: tokens.radius.pill,
    backgroundColor: tokens.colour.card,
    boxShadow: tokens.shadow.card,
    alignItems: 'center',
    justifyContent: 'center',
  },
  label: {
    fontSize: tokens.font.size.xs,
    fontWeight: '700',
    color: tokens.colour.ink,
    textAlign: 'center',
  },
  idle: { color: tokens.colour['ink-faint'] },
});
