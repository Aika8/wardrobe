// The trip packing screen's own small words and choices (WR-148). Pure — no React. What to pack and what is short is
// the server's `PackTrip` (POST /trips/plan); the presets here are only the choices the screen offers to ask with.
import type { TripPlan, TripShortage } from './api/trips.ts';
import { TYPE_LABEL } from './labels.ts';
import { countText, type PluralForms } from './plural.ts';

/** Trip lengths offered as chips, in days. */
export const TRIP_DAYS: readonly number[] = [2, 3, 5, 7, 10, 14];

const DAY_FORMS: PluralForms = ['день', 'дня', 'дней'];

/** «2 дня», «5 дней» — a trip length chip. */
export function daysText(n: number): string {
  return countText(n, DAY_FORMS);
}

/** A temperature preset: a word and the whole degrees Celsius it asks the server with (display only, not a rule). */
export type TripTemp = { key: string; label: string; minTemp: number; maxTemp: number };

/** Temperature presets offered as chips (DECISIONS.md, WR-148). */
export const TRIP_TEMPS: readonly TripTemp[] = [
  { key: 'frost', label: 'мороз', minTemp: -15, maxTemp: -5 },
  { key: 'cold', label: 'холодно', minTemp: -5, maxTemp: 5 },
  { key: 'cool', label: 'прохладно', minTemp: 5, maxTemp: 15 },
  { key: 'warm', label: 'тепло', minTemp: 15, maxTemp: 25 },
  { key: 'hot', label: 'жара', minTemp: 25, maxTemp: 35 },
];

/** The word of an item type with a capital first letter: «Обувь», «Верхняя одежда». */
export function typeTitle(type: keyof typeof TYPE_LABEL): string {
  const word = TYPE_LABEL[type];
  return word.charAt(0).toUpperCase() + word.slice(1);
}

/** «Обувь: нужно 2, нашлось 1» — the server's numbers, the type's Russian word. */
export function shortageText(s: Pick<TripShortage, 'type' | 'needed' | 'found'>): string {
  return `${typeTitle(s.type)}: нужно ${s.needed}, нашлось ${s.found}`;
}

/** The title of a plan slot: «Верх · нужно 3». */
export function slotTitle(s: { type: keyof typeof TYPE_LABEL; needed: number }): string {
  return `${typeTitle(s.type)} · нужно ${s.needed}`;
}

/** Every item id of the plan's slots, in slot order, each once (an item in two slots is taken once). */
export function planIds(plan: Pick<TripPlan, 'slots'>): string[] {
  const seen = new Set<string>();
  for (const slot of plan.slots) for (const item of slot.items) seen.add(item.id);
  return [...seen];
}

/** The chips a plan was asked with: days, the temperature preset's key, and whether there is laundry on the way. */
export type TripChoice = { days: number; tempKey: string; laundry: boolean };

/** True when two choices are the same on all three chips — a plan is shown and taken only under its own choice. */
export function sameTripChoice(a: TripChoice, b: TripChoice): boolean {
  return a.days === b.days && a.tempKey === b.tempKey && a.laundry === b.laundry;
}
