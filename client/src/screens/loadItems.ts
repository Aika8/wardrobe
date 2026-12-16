// `GET /items`, sorted for the list: the one load both the list and the item screen use (moved from App.tsx).
import { requestKeepingHttpLine } from '../api.ts';
import { ApiError } from '../api/http.ts';
import { API_URL } from '../config.ts';
import { FALLBACK_TITLE, errorText } from '../errors.ts';
import { type Item, parseItems, sortForList } from '../items.ts';

export function loadItems(): Promise<Item[]> {
  return requestKeepingHttpLine(API_URL, 'GET', '/items').then((body) => sortForList(parseItems(body)));
}

/**
 * What a screen says about a failed call: the Russian title of `errors.ts` for an `ApiError` whose code it knows
 * (a lost connection is code `NETWORK`), else the error's own message as is.
 */
export const messageOf = (e: unknown): string => {
  if (e instanceof ApiError) {
    const { title } = errorText(e);
    return title === FALLBACK_TITLE ? e.message : title;
  }
  return e instanceof Error ? e.message : String(e);
};
