import { test } from 'node:test';
import assert from 'node:assert/strict';
import { defaultApiUrl } from '../src/apiUrl.ts';

test('with no EXPO_PUBLIC_API_URL, Android reaches the host through the emulator address', () => {
  assert.equal(defaultApiUrl('android', undefined), 'http://10.0.2.2:8080');
});

test('with no EXPO_PUBLIC_API_URL, every other platform uses localhost', () => {
  for (const os of ['ios', 'web', 'windows', 'macos']) {
    assert.equal(defaultApiUrl(os, undefined), 'http://localhost:8080', os);
  }
});

test('a set EXPO_PUBLIC_API_URL always wins', () => {
  for (const os of ['android', 'ios', 'web']) {
    assert.equal(defaultApiUrl(os, 'http://192.168.1.5:9000'), 'http://192.168.1.5:9000', os);
  }
});

test('an empty EXPO_PUBLIC_API_URL counts as not set', () => {
  assert.equal(defaultApiUrl('android', ''), 'http://10.0.2.2:8080');
  assert.equal(defaultApiUrl('ios', ''), 'http://localhost:8080');
});
