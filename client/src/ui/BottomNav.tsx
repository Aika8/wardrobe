// BottomNav (DESIGN.md): the bar of the main screens — Главная · Шкаф · (+) · Календарь · Я (mockups «Главная»,
// «Шкаф», «Календарь»). As the mockup's `.nav`: a `card` bar with a `rule` hairline on top, five equal columns, icon
// 24 + word `xs` bold in `ink-faint`, the active place in `ink`; the middle place is a 56 px `terracotta` circle
// raised by `xl`, with a `paper` ring and the `plus` icon in `on-accent`. The places are src/ui/bottomNav.ts.
// Draft — вид проверяет Aika.
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { SvgXml } from 'react-native-svg';
import { PLACES, type PlaceKey } from './bottomNav.ts';
import { iconXml } from './icons.ts';
import { tokens } from './tokens.ts';

/** Sizes of the mockup's `.nav` (drawing sizes, not tokens): icon 24, the round «+» 56 with a 26 icon. */
const ICON = 24;
const ADD = 56;
const ADD_ICON = 26;
/** The mockup's shadow of the round «+»: `terracotta` at 40 % opacity (0x66), derived from the token. */
const ADD_SHADOW = `0 6px 14px ${tokens.colour.terracotta}66`;

export function BottomNav({ active, onPlace }: { active: PlaceKey | null; onPlace: (key: PlaceKey) => void }) {
  return (
    <View style={styles.bar} accessibilityRole="tablist">
      {PLACES.map((place) => {
        const on = place.key === active;
        const colour = on ? tokens.colour.ink : tokens.colour['ink-faint'];
        if (place.title === null) {
          return (
            <Pressable
              key={place.key}
              style={styles.place}
              onPress={() => onPlace(place.key)}
              accessibilityRole="button"
              accessibilityLabel="Добавить"
            >
              <View style={styles.add}>
                <SvgXml xml={iconXml(place.icon, tokens.colour['on-accent'])} width={ADD_ICON} height={ADD_ICON} />
              </View>
            </Pressable>
          );
        }
        return (
          <Pressable
            key={place.key}
            style={styles.place}
            onPress={() => onPlace(place.key)}
            accessibilityRole="tab"
            accessibilityState={{ selected: on }}
            accessibilityLabel={place.title}
          >
            <SvgXml xml={iconXml(place.icon, colour)} width={ICON} height={ICON} />
            <Text style={[styles.word, { color: colour }]}>{place.title}</Text>
          </Pressable>
        );
      })}
    </View>
  );
}

const styles = StyleSheet.create({
  bar: {
    flexDirection: 'row',
    alignItems: 'flex-start',
    backgroundColor: tokens.colour.card,
    borderTopWidth: tokens.line.hair,
    borderTopColor: tokens.colour.rule,
    paddingTop: tokens.space.sm,
    paddingBottom: tokens.space.lg,
  },
  place: { flex: 1, alignItems: 'center', gap: tokens.space.xxs },
  word: { fontSize: tokens.font.size.xs, fontWeight: '700' },
  add: {
    width: ADD,
    height: ADD,
    borderRadius: tokens.radius.pill,
    backgroundColor: tokens.colour.terracotta,
    marginTop: -tokens.space.xl,
    borderWidth: tokens.space.xs,
    borderColor: tokens.colour.paper,
    boxShadow: ADD_SHADOW,
    alignItems: 'center',
    justifyContent: 'center',
  },
});
