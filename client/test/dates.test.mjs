import { test } from 'node:test';
import assert from 'node:assert/strict';
import {
  WEEKDAYS_SHORT, addDays, dayMonth, dayTitle, daysInMonth, isoDate, monthGrid, monthTitle, parseIso, weekday,
} from '../src/dates.ts';
import {
  CITY, DEFAULT_PRESET, WEATHER_PRESETS, presetWeather, temperatureText, weatherWord,
} from '../src/weather.ts';

const DAY_MS = 86_400_000;
const isoOf = (ms) => new Date(ms).toISOString().slice(0, 10);

test('every day of 2000–2040: weekday, addDays and isoDate agree with Date.UTC', () => {
  const end = Date.UTC(2040, 11, 31);
  let previous = null;
  let count = 0;
  for (let ms = Date.UTC(2000, 0, 1); ms <= end; ms += DAY_MS) {
    const d = new Date(ms);
    const iso = isoOf(ms);
    assert.equal(isoDate(d.getUTCFullYear(), d.getUTCMonth() + 1, d.getUTCDate()), iso);
    assert.deepEqual(parseIso(iso), { y: d.getUTCFullYear(), m: d.getUTCMonth() + 1, d: d.getUTCDate() });
    assert.equal(weekday(iso), (d.getUTCDay() + 6) % 7, iso);
    assert.equal(addDays(iso, 1), isoOf(ms + DAY_MS), iso);
    assert.equal(addDays(iso, -1), isoOf(ms - DAY_MS), iso);
    assert.equal(addDays(iso, 400), isoOf(ms + 400 * DAY_MS), iso);
    if (previous) assert.equal(addDays(previous, 1), iso);
    previous = iso;
    count++;
  }
  assert.equal(count, 14976);
  assert.equal(addDays('2000-01-01', 14975), '2040-12-31');
});

test('days in month and leap years', () => {
  for (let y = 2000; y <= 2040; y++) {
    for (let m = 1; m <= 12; m++) {
      assert.equal(daysInMonth(y, m), new Date(Date.UTC(y, m, 0)).getUTCDate(), `${y}-${m}`);
    }
  }
  assert.equal(daysInMonth(2000, 2), 29);
  assert.equal(daysInMonth(2024, 2), 29);
  assert.equal(daysInMonth(2026, 2), 28);
  assert.equal(daysInMonth(2100, 2), 28);
  assert.equal(addDays('2024-02-28', 1), '2024-02-29');
  assert.equal(addDays('2026-02-28', 1), '2026-03-01');
});

test('monthGrid(2026, 12) starts on Monday 30 November and has 5 whole weeks', () => {
  const weeks = monthGrid(2026, 12);
  assert.equal(weeks.length, 5);
  assert.deepEqual(weeks[0][0], { iso: '2026-11-30', day: 30, inMonth: false });
  assert.deepEqual(weeks[0][1], { iso: '2026-12-01', day: 1, inMonth: true });
  assert.deepEqual(weeks[4][6], { iso: '2027-01-03', day: 3, inMonth: false });
  for (const week of weeks) assert.equal(week.length, 7);
  assert.equal(weeks.flat().filter((d) => d.inMonth).length, 31);
});

test('monthGrid of every month 2000–2040: whole weeks from Monday, each day of the month once, in order', () => {
  for (let y = 2000; y <= 2040; y++) {
    for (let m = 1; m <= 12; m++) {
      const days = monthGrid(y, m).flat();
      assert.equal(days.length % 7, 0);
      assert.equal(weekday(days[0].iso), 0);
      const inMonth = days.filter((d) => d.inMonth).map((d) => d.day);
      assert.deepEqual(inMonth, Array.from({ length: daysInMonth(y, m) }, (_, i) => i + 1));
      for (let i = 1; i < days.length; i++) assert.equal(days[i].iso, addDays(days[i - 1].iso, 1));
    }
  }
  // February 2027 starts on a Monday and fits four weeks exactly.
  assert.equal(monthGrid(2027, 2).length, 4);
});

test('titles: weekdays, the genitive after a day, the nominative as a title', () => {
  assert.deepEqual([...WEEKDAYS_SHORT], ['Пн', 'Вт', 'Ср', 'Чт', 'Пт', 'Сб', 'Вс']);
  assert.equal(dayTitle('2026-12-03'), 'Чт, 3 декабря');
  assert.equal(dayTitle('2026-12-04'), 'Пт, 4 декабря');
  assert.equal(dayMonth('2026-12-01'), '1 декабря');
  const genitive = ['января', 'февраля', 'марта', 'апреля', 'мая', 'июня',
    'июля', 'августа', 'сентября', 'октября', 'ноября', 'декабря'];
  const nominative = ['Январь', 'Февраль', 'Март', 'Апрель', 'Май', 'Июнь',
    'Июль', 'Август', 'Сентябрь', 'Октябрь', 'Ноябрь', 'Декабрь'];
  for (let m = 1; m <= 12; m++) {
    assert.equal(dayMonth(isoDate(2026, m, 15)), `15 ${genitive[m - 1]}`);
    assert.equal(monthTitle(2026, m), nominative[m - 1]);
  }
});

test('bad ISO strings and impossible days throw', () => {
  for (const bad of ['', '2026-1-03', '2026-13-01', '2026-00-10', '2026-02-29', '2026-04-31', '2026-12-00',
    '2026-12-03T00:00', ' 2026-12-03', '26-12-03', '2026/12/03', 'abcd-ef-gh', null, undefined, 20261203]) {
    assert.throws(() => parseIso(bad), RangeError, String(bad));
    assert.throws(() => weekday(bad), RangeError, String(bad));
  }
  assert.throws(() => isoDate(2026, 2, 29), RangeError);
  assert.throws(() => isoDate(2026, 0, 1), RangeError);
  assert.throws(() => monthTitle(2026, 13), RangeError);
  assert.throws(() => addDays('2026-12-03', 0.5), RangeError);
});

test('dates.ts uses neither Intl, toLocale* nor Date', async () => {
  const { readFileSync } = await import('node:fs');
  const source = readFileSync(new URL('../src/dates.ts', import.meta.url), 'utf8').replace(/\/\/.*$/gm, '');
  for (const banned of ['Intl', 'toLocale', 'new Date', 'Date.']) assert.ok(!source.includes(banned), banned);
});

test('temperature text uses a real minus sign', () => {
  assert.equal(temperatureText(-4), '−4°');
  assert.equal(temperatureText(0), '0°');
  assert.equal(temperatureText(12), '12°');
  assert.equal(temperatureText(-60), '−60°');
  assert.ok(!temperatureText(-4).includes('-'));
  assert.throws(() => temperatureText(1.5), RangeError);
});

test('weather word: snow wins over rain', () => {
  assert.equal(weatherWord({ celsius: -4, rain: false, snow: true }), 'снег');
  assert.equal(weatherWord({ celsius: 1, rain: true, snow: true }), 'снег');
  assert.equal(weatherWord({ celsius: 12, rain: true, snow: false }), 'дождь');
  assert.equal(weatherWord({ celsius: 20, rain: false, snow: false }), 'без осадков');
});

test('the preset table, its default and the city', () => {
  assert.deepEqual(WEATHER_PRESETS.map((p) => [p.label, p.celsius, p.snow]), [
    ['мороз', -10, true], ['холодно', 0, false], ['прохладно', 8, false], ['тепло', 18, false], ['жарко', 28, false],
  ]);
  assert.equal(DEFAULT_PRESET.label, 'прохладно');
  assert.deepEqual(presetWeather(DEFAULT_PRESET), { celsius: 8, rain: false, snow: false });
  assert.deepEqual(presetWeather(WEATHER_PRESETS[1], true), { celsius: 0, rain: true, snow: false });
  assert.equal(CITY, 'Алматы');
});
