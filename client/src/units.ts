// Centimetres for people, millimetres inside. The server speaks integer millimetres (intent 01, invariant 6);
// screens show and accept centimetres with at most one decimal digit («165,5»). String and integer arithmetic
// only: no fractional numbers are ever produced, so nothing is rounded behind a person's back. Pure, tested with
// `node --test`.

/** The largest length a person may type: 3000 mm = 300 cm. */
export const MAX_MM = 3000;

const MINUS = '−';

function checkMm(mm: number): void {
  if (!Number.isSafeInteger(mm)) {
    throw new RangeError(`a length is a whole number of millimetres, got ${mm}`);
  }
}

/** Absolute millimetres as centimetre text: 1650 → «165», 1655 → «165,5», 5 → «0,5». */
function absCmText(mm: number): string {
  const digits = String(Math.abs(mm)).padStart(2, '0');
  const whole = digits.slice(0, -1);
  const tenth = digits.slice(-1);
  return tenth === '0' ? whole : `${whole},${tenth}`;
}

/**
 * Millimetres as centimetres for a screen: 1650 → «165», 1655 → «165,5», 5 → «0,5», −20 → «−2» (a minus sign, for
 * differences). Decimal comma, no trailing «,0». Throws for a non-integer `mm`.
 */
export function mmToCmText(mm: number): string {
  checkMm(mm);
  const text = absCmText(mm);
  return mm < 0 ? `${MINUS}${text}` : text;
}

const CM_TEXT = /^(\d+)(?:[.,](\d))?(?:\s*(?:см|cm))?$/iu;

/**
 * What a person typed in centimetres → integer millimetres, or `null` when it is not a length we accept.
 * Accepts «165», «165,5», «165.5», surrounding spaces and an optional «см» / «cm» suffix. Refuses an empty string,
 * letters, two separators, more than one decimal digit («165,55» — we do not round what a person typed), a
 * negative value, and anything above 3000 mm.
 */
export function cmTextToMm(text: string): number | null {
  const match = CM_TEXT.exec(text.trim());
  if (match === null) return null;
  const whole = (match[1] ?? '').replace(/^0+(?=\d)/, '');
  if (whole.length > String(MAX_MM).length) return null;
  const mm = Number(whole) * 10 + Number(match[2] ?? '0');
  return mm > MAX_MM ? null : mm;
}

/** A difference for fit notes, by absolute value: 20 → «на 2 см», −5 → «на 0,5 см». Throws for a non-integer. */
export function diffText(mm: number): string {
  checkMm(mm);
  return `на ${absCmText(mm)} см`;
}
