// Which return addresses an OAuth client may register, and how the consent page names them.

/**
 * The Harbor Master Android app's return address: a private-use URI scheme named after the app's
 * package (RFC 8252 section 7.1). Only this one is accepted, not custom schemes in general.
 */
export const ANDROID_REDIRECT = 'com.encondata.harbormaster:/oauth/callback';

/** https anywhere, plain http only back to this machine (Claude Code's local callback), and the Android app. */
export function allowedRedirect(u: string) {
  if (u === ANDROID_REDIRECT) return true;
  try {
    const url = new URL(u);
    if (url.hash) return false;
    if (url.protocol === 'https:') return true;
    return url.protocol === 'http:' && ['localhost', '127.0.0.1', '[::1]'].includes(url.hostname);
  } catch {
    return false;
  }
}

/** What the consent page and audit log call a return address: its host, or the app it opens. */
export function redirectLabel(u: string) {
  if (u === ANDROID_REDIRECT) return 'the Harbor Master Android app';
  return new URL(u).host;
}
