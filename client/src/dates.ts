// Dates for screens, in Russian («Чт, 3 декабря», «Декабрь») (WR-128). Pure and integer-only: ISO `YYYY-MM-DD`
// strings in and out, no `Date`, no `Intl`, no `toLocale*` — their time zones and locale data differ between the
// phone runtime and the web, and a calendar day must not move with them. Tested against `Date.UTC` for 2000–2040.

/** Short weekday names, Monday first (index = `weekday(iso)`). */
export const WEEKDAYS_SHORT = ['Пн', 'Вт', 'Ср', 'Чт', 'Пт', 'Сб', 'Вс'] as const;

/** Month names as a title («Декабрь»), January first. */
export const MONTHS_NOMINATIVE = [
  'Январь', 'Февраль', 'Март', 'Апрель', 'Май', 'Июнь',
  'Июль', 'Август', 'Сентябрь', 'Октябрь', 'Ноябрь', 'Декабрь',
] as const;

/** Month names after a day number («3 декабря»), January first. */
export const MONTHS_GENITIVE = [
  'января', 'февраля', 'марта', 'апреля', 'мая', 'июня',
  'июля', 'августа', 'сентября', 'октября', 'ноября', 'декабря',
] as const;

export type DateParts = { y: number; m: number; d: number };

/** One day of a month grid: its date, its day number, and whether it belongs to the month shown. */
export type GridDay = { iso: string; day: number; inMonth: boolean };

const MIN_YEAR = 1;
const MAX_YEAR = 9999;

function checkYearMonth(y: number, m: number): void {
  if (!Number.isInteger(y) || y < MIN_YEAR || y > MAX_YEAR) throw new RangeError(`year out of range: ${y}`);
  if (!Number.isInteger(m) || m < 1 || m > 12) throw new RangeError(`month out of range: ${m}`);
}

export function isLeapYear(y: number): boolean {
  return (y % 4 === 0 && y % 100 !== 0) || y % 400 === 0;
}

/** Days in month `m` (1–12) of year `y`. */
export function daysInMonth(y: number, m: number): number {
  checkYearMonth(y, m);
  if (m === 2) return isLeapYear(y) ? 29 : 28;
  return m === 4 || m === 6 || m === 9 || m === 11 ? 30 : 31;
}

function pad(n: number, width: number): string {
  return String(n).padStart(width, '0');
}

/** The ISO string of a day (month 1–12); throws on a day that does not exist. */
export function isoDate(y: number, m: number, d: number): string {
  checkYearMonth(y, m);
  if (!Number.isInteger(d) || d < 1 || d > daysInMonth(y, m)) throw new RangeError(`day out of range: ${y}-${m}-${d}`);
  return `${pad(y, 4)}-${pad(m, 2)}-${pad(d, 2)}`;
}

const ISO = /^(\d{4})-(\d{2})-(\d{2})$/;

/** Strict parse of `YYYY-MM-DD`; throws on anything else, including days that do not exist («2026-02-30»). */
export function parseIso(s: string): DateParts {
  const match = typeof s === 'string' ? ISO.exec(s) : null;
  if (!match) throw new RangeError(`not an ISO date: ${String(s)}`);
  const y = Number(match[1]);
  const m = Number(match[2]);
  const d = Number(match[3]);
  isoDate(y, m, d);
  return { y, m, d };
}

// Days since 1970-01-01 of a civil date and back (Howard Hinnant's algorithms, integer arithmetic only).
function daysFromCivil({ y, m, d }: DateParts): number {
  const yy = m <= 2 ? y - 1 : y;
  const era = Math.floor(yy / 400);
  const yoe = yy - era * 400;
  const mp = (m + 9) % 12;
  const doy = Math.floor((153 * mp + 2) / 5) + d - 1;
  const doe = yoe * 365 + Math.floor(yoe / 4) - Math.floor(yoe / 100) + doy;
  return era * 146097 + doe - 719468;
}

function civilFromDays(z: number): DateParts {
  const zz = z + 719468;
  const era = Math.floor(zz / 146097);
  const doe = zz - era * 146097;
  const yoe = Math.floor((doe - Math.floor(doe / 1460) + Math.floor(doe / 36524) - Math.floor(doe / 146096)) / 365);
  const doy = doe - (365 * yoe + Math.floor(yoe / 4) - Math.floor(yoe / 100));
  const mp = Math.floor((5 * doy + 2) / 153);
  const d = doy - Math.floor((153 * mp + 2) / 5) + 1;
  const m = mp < 10 ? mp + 3 : mp - 9;
  return { y: yoe + era * 400 + (m <= 2 ? 1 : 0), m, d };
}

/** Day of the week, 0 = Monday … 6 = Sunday. */
export function weekday(iso: string): number {
  const days = daysFromCivil(parseIso(iso));
  // 1970-01-01 was a Thursday (3).
  return (((days + 3) % 7) + 7) % 7;
}

/** The day `n` days after `iso` (before it when `n` is negative). */
export function addDays(iso: string, n: number): string {
  if (!Number.isSafeInteger(n)) throw new RangeError(`not a whole number of days: ${n}`);
  const { y, m, d } = civilFromDays(daysFromCivil(parseIso(iso)) + n);
  return isoDate(y, m, d);
}

/** «Чт, 3 декабря». */
export function dayTitle(iso: string): string {
  return `${WEEKDAYS_SHORT[weekday(iso)]}, ${dayMonth(iso)}`;
}

/** «1 декабря». */
export function dayMonth(iso: string): string {
  const { m, d } = parseIso(iso);
  return `${d} ${MONTHS_GENITIVE[m - 1]}`;
}

/** «Декабрь». */
export function monthTitle(y: number, m: number): string {
  checkYearMonth(y, m);
  return MONTHS_NOMINATIVE[m - 1]!;
}

/** The weeks of a month, Monday first, padded with the neighbour months' days to whole weeks. */
export function monthGrid(y: number, m: number): GridDay[][] {
  const first = isoDate(y, m, 1);
  const last = isoDate(y, m, daysInMonth(y, m));
  const start = addDays(first, -weekday(first));
  const end = addDays(last, 6 - weekday(last));
  const weeks: GridDay[][] = [];
  for (let day = start; ; day = addDays(day, 1)) {
    const parts = parseIso(day);
    if (weekday(day) === 0) weeks.push([]);
    weeks[weeks.length - 1]!.push({ iso: day, day: parts.d, inMonth: parts.y === y && parts.m === m });
    if (day === end) break;
  }
  return weeks;
}
