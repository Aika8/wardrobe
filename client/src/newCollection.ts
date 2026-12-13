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
