// Return addresses an OAuth client may register (src/oauth-redirect.ts).
import assert from 'node:assert/strict';
import { test } from 'node:test';
import { ANDROID_REDIRECT, allowedRedirect, redirectLabel } from '../src/oauth-redirect.js';

test('accepts https, local http and the Android app', () => {
  for (const u of ['https://claude.ai/api/mcp/auth_callback', 'http://localhost:33418/callback', 'http://127.0.0.1:9/cb', ANDROID_REDIRECT]) {
    assert.equal(allowedRedirect(u), true, u);
  }
});

test('refuses plain http elsewhere, fragments and other custom schemes', () => {
  for (const u of ['http://example.com/cb', 'https://x.test/cb#frag', 'com.example.evil:/oauth/callback', 'com.encondata.harbormaster:/other', 'com.encondata.harbormaster://oauth/callback', 'javascript:alert(1)', 'not a url']) {
    assert.equal(allowedRedirect(u), false, u);
  }
});

test('names the Android app, else the host', () => {
  assert.equal(redirectLabel(ANDROID_REDIRECT), 'the Harbor Master Android app');
  assert.equal(redirectLabel('https://claude.ai/api/mcp/auth_callback'), 'claude.ai');
});

test('the code can be added to the Android return address', () => {
  const url = new URL(ANDROID_REDIRECT);
  url.searchParams.set('code', 'abc');
  url.searchParams.set('state', 's');
  assert.equal(url.toString(), `${ANDROID_REDIRECT}?code=abc&state=s`);
});
