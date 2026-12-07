import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { ApiError } from '../src/api/http.ts';
import { CLIENT_ONLY_CODES, ERROR_TITLES, FALLBACK_TITLE, errorText } from '../src/errors.ts';

/** The `code` enum of the contract's `Error` schema, read as text (no YAML parser in the client). */
function contractErrorCodes() {
  const yaml = readFileSync(new URL('../../api/openapi.yaml', import.meta.url), 'utf8');
  const schema = yaml.match(/^ {4}Error:\n((?: {6,}.*\n)+)/m);
  assert.ok(schema, 'the contract has an Error schema');
  const codeLine = schema[1].match(/^ {8}code:.*enum:\s*\[([^\]]*)\]/m);
  assert.ok(codeLine, 'the Error schema has a code enum');
  return codeLine[1].split(',').map((s) => s.trim()).filter((s) => s !== '');
}

const isClientOnly = (code) => CLIENT_ONLY_CODES.includes(code) || code.startsWith('HTTP_');

test('every server code in the table is in the contract (no stale code)', () => {
  const contract = contractErrorCodes();
  assert.ok(contract.length > 0);
  for (const code of Object.keys(ERROR_TITLES).filter((c) => !isClientOnly(c))) {
    assert.ok(contract.includes(code), `${code} is not in the Error code enum of api/openapi.yaml`);
  }
});

test('client-only codes are not in the contract', () => {
  const contract = contractErrorCodes();
  for (const code of CLIENT_ONLY_CODES) assert.ok(!contract.includes(code), code);
});

test('the named codes get their Russian titles and the server message as is', () => {
  const cases = {
    UNKNOWN_ITEM: 'Такой вещи нет',
    ILLEGAL_STATUS_CHANGE: 'Так статус поменять нельзя',
    BAD_REQUEST: 'Сервер не понял запрос',
    NETWORK: 'Нет связи с сервером',
  };
  for (const [code, title] of Object.entries(cases)) {
    const message = `message for ${code}`;
    assert.deepEqual(errorText(new ApiError(409, code, message)), { title, detail: message });
  }
});

test('an unknown code falls back to a general title and the server message', () => {
  assert.deepEqual(errorText(new ApiError(409, 'SOMETHING_NEW', 'A new rule said no')), {
    title: FALLBACK_TITLE,
    detail: 'A new rule said no',
  });
  assert.equal(errorText(new ApiError(500, 'HTTP_500', 'The server answered HTTP 500')).title, FALLBACK_TITLE);
});

test('a code that is an Object property name is still unknown', () => {
  assert.equal(errorText(new ApiError(400, 'toString', 'x')).title, FALLBACK_TITLE);
  assert.equal(errorText(new ApiError(400, '__proto__', 'x')).title, FALLBACK_TITLE);
});

test('fields, when present, are listed in the detail after the message', () => {
  const { title, detail } = errorText(new ApiError(400, 'BAD_REQUEST', 'Bad body', ['name', 'sizeMm']));
  assert.equal(title, 'Сервер не понял запрос');
  assert.ok(detail.startsWith('Bad body'));
  const tail = detail.slice('Bad body'.length);
  assert.ok(tail.indexOf('name') >= 0 && tail.indexOf('name') < tail.indexOf('sizeMm'), detail);
});

test('no fields → the detail is exactly the message', () => {
  assert.equal(errorText(new ApiError(404, 'UNKNOWN_ITEM', 'No item "x"', [])).detail, 'No item "x"');
});
