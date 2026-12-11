// BottomNav's model (pure; DESIGN.md `BottomNav`, mockups «Главная», «Шкаф», «Календарь»): the five places of the
// bar, which one a route lights up, and where a place leads. A switch between places is a `reset` (src/nav.ts).
import { MAIN_ROUTES, type Route } from '../nav.ts';
import type { IconName } from './icons.ts';

export type PlaceKey = 'home' | 'wardrobe' | 'add' | 'calendar' | 'me';
/** A place of the bar; the middle one (`add`) has no word, only the raised round «+». */
export type Place = { key: PlaceKey; title: string | null; icon: IconName };

export const PLACES: readonly Place[] = [
  { key: 'home', title: 'Главная', icon: 'home' },
  { key: 'wardrobe', title: 'Шкаф', icon: 'wardrobe' },
  { key: 'add', title: null, icon: 'plus' },
  { key: 'calendar', title: 'Календарь', icon: 'calendar' },
  { key: 'me', title: 'Я', icon: 'me' },
];

/** The place a route lights up: a main route is its own place; any other route (an item, the sheet) → `null`. */
export function placeOf(route: Route): PlaceKey | null {
  return MAIN_ROUTES.includes(route.name) ? (route.name as PlaceKey) : null;
}

/**
 * The route a place opens. The four main places open their route; `add` opens a new outfit (`builder`) — there is no
 * add-an-item screen yet (DECISIONS.md, WR-135; reversible).
 */
export function routeOfPlace(key: PlaceKey): Route {
  return key === 'add' ? { name: 'builder' } : { name: key };
}

/** The bar is shown on the main routes only. */
export function showsBar(route: Route): boolean {
  return placeOf(route) !== null;
}
