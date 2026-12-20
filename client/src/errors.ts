// What a screen says when a call fails: a Russian title chosen by the error's code, and the server's own message as
// the detail. The client never re-words the reason of a rule (CLAUDE.md: one rule lives in one place, the server).

import type { ApiError } from './api/http.ts';

/** A failed call as a person reads it. */
export interface ErrorText {
  title: string;
  detail: string;
}

/**
 * One Russian title per error code. Server codes come from the `Error` schema of `api/openapi.yaml`; the rest are
 * made by the client itself (`client/src/api/http.ts`). A code not here gets `FALLBACK_TITLE`.
 */
export const ERROR_TITLES: Readonly<Record<string, string>> = {
  UNKNOWN_ITEM: 'Такой вещи нет',
  ILLEGAL_STATUS_CHANGE: 'Так статус поменять нельзя',
  IMPOSSIBLE_OUTFIT: 'Такой образ не собрать',
  BAD_REQUEST: 'Сервер не понял запрос',
  ITEM_NOT_CLEAN: 'Вещь сейчас не чистая',
  DUPLICATE_NAME: 'Такое название уже есть',
  INCOMPLETE_CARD: 'Не заполнено',
  // Client-only codes: the server never sends these.
  NETWORK: 'Нет связи с сервером',
  BAD_JSON: 'Сервер ответил непонятно',
};

/** Codes the client makes itself; they are not in the contract. `HTTP_<status>` codes are client-only too. */
export const CLIENT_ONLY_CODES: readonly string[] = ['NETWORK', 'BAD_JSON'];

/** The title for a code no table entry knows — so a code added to the server later never breaks a screen. */
export const FALLBACK_TITLE = 'Что-то пошло не так';

/** `e` as a title (by code) and a detail (the server's message as is, then the wrong fields when it named any). */
export function errorText(e: ApiError): ErrorText {
  const title = Object.hasOwn(ERROR_TITLES, e.code) ? (ERROR_TITLES[e.code] as string) : FALLBACK_TITLE;
  const detail = e.fields.length > 0 ? `${e.message} (поля: ${e.fields.join(', ')})` : e.message;
  return { title, detail };
}
