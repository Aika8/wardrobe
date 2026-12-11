// Weather words for screens (WR-128): «−4° снег». Pure, no React. What the weather asks of clothes is the server's
// rule (WR-041, POST /weather/needs); this file only writes the weather out and holds the display defaults
// (presets, city) a person taps until a weather source exists — Aika's to change (DECISIONS.md, WR-128).

/** The contract's `Weather` (api/openapi.yaml, WR-049): whole degrees Celsius, rain, snow. */
export type Weather = { celsius: number; rain: boolean; snow: boolean };

/** The city in the WeatherStrip until the app knows where Aika is. */
export const CITY = 'Алматы';

/** «−4°» with a real minus sign (U+2212), «0°», «12°». */
export function temperatureText(celsius: number): string {
  if (!Number.isSafeInteger(celsius)) throw new RangeError(`not whole degrees: ${celsius}`);
  return celsius < 0 ? `−${-celsius}°` : `${celsius}°`;
}

/** «снег» / «дождь» / «без осадков»; snow wins over rain. */
export function weatherWord(w: Weather): string {
  if (w.snow) return 'снег';
  if (w.rain) return 'дождь';
  return 'без осадков';
}

export type WeatherPreset = { label: string; celsius: number; snow: boolean };

/** Five temperatures a person taps until a weather source exists; rain and snow are toggles of their own. */
export const WEATHER_PRESETS: readonly WeatherPreset[] = [
  { label: 'мороз', celsius: -10, snow: true },
  { label: 'холодно', celsius: 0, snow: false },
  { label: 'прохладно', celsius: 8, snow: false },
  { label: 'тепло', celsius: 18, snow: false },
  { label: 'жарко', celsius: 28, snow: false },
];

export const DEFAULT_PRESET: WeatherPreset = WEATHER_PRESETS[2]!;

/** The weather of a preset, without rain unless asked. */
export function presetWeather(p: WeatherPreset, rain = false): Weather {
  return { celsius: p.celsius, rain, snow: p.snow };
}
