// Pure logic of the outfit builder (WR-144, mockup «3 · Конструктор образа»; ADR-0002: no React here, tested with
// `node --test`). The builder only collects ids and asks the server: whether the chosen items go together and are
// complete is `POST /outfits/fit` (WR-140), worded by `whyText` (WR-031) and `checkText` (WR-140). Nothing here
// refuses an item: a dirty or doubled one is the server's ✗ (one rule in one place).
import { ApiError } from './api/http.ts';
import type { FitAnswer } from './api/outfits.ts';
import { checkText } from './checks.ts';
import { isoDate } from './dates.ts';
import { errorText } from './errors.ts';
import type { Item } from './items.ts';
import type { Weather } from './weather.ts';
import { whyText } from './why.ts';

/** One line of `WhyItFits` (the component's `RuleLine`). */
export type FitLine = { rule: string; fits: boolean; reason: string };

/** The line shown under the canvas while nothing is chosen. */
export const NOTHING_CHOSEN = 'Выберите вещи снизу';

/** `chosen` with `id` added at the end, or removed when it is there; order kept, an id at most once; input unchanged. */
export function toggle(chosen: readonly string[], id: string): string[] {
  const unique = chosen.filter((c, i) => chosen.indexOf(c) === i);
  return unique.includes(id) ? unique.filter((c) => c !== id) : [...unique, id];
}

/** The ids chosen at the start: the route's item when the wardrobe has it, else none (an unknown id is dropped). */
export function startChosen(param: string | undefined, items: readonly Item[]): string[] {
  return param !== undefined && items.some((i) => i.id === param) ? [param] : [];
}

/** The body of `POST /outfits/fit` for these ids and weather; `null` when nothing is chosen (no request then). */
export function fitRequest(
  chosen: readonly string[],
  weather: Weather,
): { items: string[]; weather: Weather } | null {
  if (chosen.length === 0) return null;
  return { items: [...chosen], weather: { celsius: weather.celsius, rain: weather.rain, snow: weather.snow } };
}

/** A counter of requests sent; one per screen, kept between renders. */
export type Seq = { n: number };

/**
 * "The newest reply wins": call when sending a request; the returned check says whether this request is still the
 * latest one sent through `seq` (a reply for an older request that arrives late is ignored).
 */
export function latest(seq: Seq): () => boolean {
  seq.n += 1;
  const mine = seq.n;
  return () => seq.n === mine;
}

/** The chosen items in chosen order, for the canvas; an id the client does not know is left out. */
export function chosenItems(chosen: readonly string[], items: readonly Item[]): Item[] {
  const byId = new Map(items.map((i) => [i.id, i]));
  return chosen.flatMap((id) => {
    const item = byId.get(id);
    return item === undefined ? [] : [item];
  });
}

/**
 * The lines of `WhyItFits` for a fit answer: first every `why` line worded by `whyText`, then the checks that say ✗
 * worded by `checkText`. The marks are the server's `goes`; nothing is decided here.
 */
export function fitLines(answer: FitAnswer, items: readonly Item[]): { why: FitLine[]; failed: FitLine[] } {
  const byId = new Map(items.map((i) => [i.id, i]));
  const why = answer.why.map((line) => {
    const t = whyText(line, byId);
    return { rule: t.title, fits: line.goes, reason: t.text };
  });
  const failed = answer.checks
    .filter((line) => !line.goes)
    .map((line) => {
      const t = checkText(line, byId);
      return { rule: t.title, fits: false, reason: t.text };
    });
  return { why, failed };
}

/** Today's ISO date by the device clock (the day the WeatherStrip names). */
export function todayIso(now: Date): string {
  return isoDate(now.getFullYear(), now.getMonth() + 1, now.getDate());
}

/** What a failed call shows: the Russian title by code and the server's own message; any other error, its message. */
export function failureText(e: unknown): string {
  if (e instanceof ApiError) {
    const t = errorText(e);
    return `${t.title}: ${t.detail}`;
  }
  return e instanceof Error ? e.message : String(e);
}
