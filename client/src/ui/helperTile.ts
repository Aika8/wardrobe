// HelperTile's text (pure): the label in two lines and the counter pill's text. Mockup «Главная»: «Собрать / образ»,
// «Что с чем / носить», «Сборы / в поездку», «Сейчас / в стирке» with «3». An explicit line break in the label wins;
// otherwise the break goes at the space nearest the middle, but never right after a one-letter word («в», «с», «и»:
// Russian typography keeps such a word with the next one), unless every space is such. A counter is a whole number
// not below zero; anything else is a bug in the caller and throws.

/** Counts above this show as «99+». */
export const COUNTER_MAX = 99;

function words(text: string): string[] {
  return text.trim().split(/\s+/).filter((w) => w.length > 0);
}

/** The label as one or two lines. */
export function splitLabel(label: string): string[] {
  const newline = label.indexOf('\n');
  if (newline >= 0) {
    const lines = [words(label.slice(0, newline)).join(' '), words(label.slice(newline + 1)).join(' ')];
    const kept = lines.filter((l) => l.length > 0);
    if (kept.length === 0) throw new RangeError('a tile label is not empty');
    return kept;
  }
  const all = words(label);
  if (all.length === 0) throw new RangeError('a tile label is not empty');
  if (all.length === 1) return all;
  const total = all.join(' ').length;
  let best: { at: number; off: number; hanging: boolean } | undefined;
  let first = 0;
  for (let at = 1; at < all.length; at++) {
    first += (at > 1 ? 1 : 0) + all[at - 1]!.length;
    const off = Math.abs(first - (total - first - 1));
    const hanging = all[at - 1]!.length === 1;
    const better =
      best === undefined || (best.hanging && !hanging) || (best.hanging === hanging && off < best.off);
    if (better) best = { at, off, hanging };
  }
  const at = best!.at;
  return [all.slice(0, at).join(' '), all.slice(at).join(' ')];
}

/** The counter pill's text, or null for no pill (no count, or zero). */
export function counterText(n: number | undefined): string | null {
  if (n === undefined) return null;
  if (!Number.isInteger(n)) throw new RangeError(`a counter is a whole number, got ${n}`);
  if (n < 0) throw new RangeError(`a counter is not negative, got ${n}`);
  if (n === 0) return null;
  return n > COUNTER_MAX ? `${COUNTER_MAX}+` : String(n);
}
