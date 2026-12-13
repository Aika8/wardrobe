// Naming a new collection (WR-153), pure. The client only tidies the spaces of what was typed; whether a name is
// valid or taken is the server's (`CollectionBook`, WR-107), and its refusal is shown under the field.
import { ApiError } from './api/http.ts';
import { errorText } from './errors.ts';

/**
 * `text` without its outer spaces and with every inner run of spaces made one space. Only the plain space (U+0020)
 * counts — other whitespace is left as typed for the server to judge.
 */
export function trimmedName(text: string): string {
  return text.replace(/ +/g, ' ').replace(/^ | $/g, '');
}

/** Codes that are about the name itself: their sentence goes under the field. */
const NAME_CODES: readonly string[] = ['DUPLICATE_NAME', 'BAD_REQUEST'];

/**
 * The sentence under the «Название» field for a failed create: a taken name (409 `DUPLICATE_NAME`) or a refused one
 * (400 `BAD_REQUEST`), worded by `errors.ts` — its title, then the server's own reason. Any other failure (no
 * network, a server error, something not an `ApiError`) is not about the name → `null`; the screen shows it on top.
 */
export function nameError(e: unknown): string | null {
  if (!(e instanceof ApiError) || !NAME_CODES.includes(e.code)) return null;
  const t = errorText(e);
  return `${t.title}: ${t.detail}`;
}

/**
 * `act`, but only while `alive()` holds when it is called. A create's reply may land after the screen is gone (the
 * user tapped «‹ Назад» and moved on); acting then would pop someone else's route (`back` works on the history as it
 * is now) or set the state of an unmounted screen, so the late reply is dropped.
 */
export function whileAlive<A extends unknown[]>(alive: () => boolean, act: (...args: A) => void): (...args: A) => void {
  return (...args: A) => {
    if (alive()) act(...args);
  };
}

/** Where a successful create leaves to: the wardrobe, the only screen that opens `collection-new` (its NewCard). */
export const AFTER_CREATE = { name: 'wardrobe' } as const;

/**
 * Leave `collection-new` after a successful create: a tab switch to the wardrobe, not `back()`. Reached from the
 * wardrobe the two end the same (`[wardrobe]`); but after a reload or a link on `#/collection-new` the history is that
 * route alone, `back()` does nothing there, and the form would stay frozen after the collection was made.
 */
export function leaveAfterCreate(nav: { reset(r: { name: string }): void }): void {
  nav.reset({ ...AFTER_CREATE });
}
