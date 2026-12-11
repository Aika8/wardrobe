// WeatherStrip (DESIGN.md): date · city · temperature · a word for the weather — «Чт, 3 декабря · Алматы · −4° снег»
// (mockups: home and builder). Bold date and temperature, small faint dots between. Draft — вид проверяет Aika.
import { Pressable, StyleSheet, Text, View } from 'react-native';
import { dayTitle } from '../dates.ts';
import { temperatureText, type Weather, weatherWord } from '../weather.ts';
import { tokens } from './tokens.ts';

export function WeatherStrip({ date, city, weather, onPress }: {
  date: string;
  city: string;
  weather: Weather;
  onPress?: () => void;
}) {
  const day = dayTitle(date);
  const temperature = temperatureText(weather.celsius);
  const word = weatherWord(weather);
  const label = `${day}, ${city}, ${temperature} ${word}`;
  const line = (
    <View style={styles.row}>
      <Text style={styles.bold}>{day}</Text>
      <View style={styles.dot} />
      <Text style={styles.text}>{city}</Text>
      <View style={styles.dot} />
      <Text style={styles.text}>
        <Text style={styles.bold}>{temperature}</Text> {word}
      </Text>
    </View>
  );
  if (!onPress) return <View accessible accessibilityLabel={label}>{line}</View>;
  return (
    <Pressable onPress={onPress} accessibilityRole="button" accessibilityLabel={label}>
      {line}
    </Pressable>
  );
}

/** The mockup's dot is 4 px across: the `xs` space token. */
const DOT = tokens.space.xs;

const styles = StyleSheet.create({
  row: { flexDirection: 'row', alignItems: 'center', flexWrap: 'wrap', gap: tokens.space.sm },
  text: { fontSize: tokens.font.size.sm, fontWeight: '600', color: tokens.colour['ink-soft'] },
  bold: { fontSize: tokens.font.size.sm, fontWeight: '700', color: tokens.colour.ink },
  dot: { width: DOT, height: DOT, borderRadius: tokens.radius.pill, backgroundColor: tokens.colour['ink-faint'] },
});
