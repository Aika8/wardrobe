// TextField's length note (pure): nothing until the text reaches 90 % of its limit, then «9 500 / 10 000» — how
// much is typed of how much fits. Numbers are grouped by numberText of StatTile (one grouping, WR-129). The length
// is counted the way TextInput's maxLength counts it (UTF-16 code units). No limit → no note.
import { numberText } from './statTile.ts';

/** The note appears from this share of the limit on: 9 tenths (compared in whole numbers, no floating point). */
const NOTE_FROM_TENTHS = 9;

export function lengthNote(value: string, max?: number): string | null {
  if (max === undefined) return null;
  const length = value.length;
  if (length * 10 < max * NOTE_FROM_TENTHS) return null;
  return `${numberText(length)} / ${numberText(max)}`;
}
