# Harbor Master for Android

A native Android app (Kotlin, Jetpack Compose) for Harbor Master. It talks to the same REST API as
the web app, so a server needs nothing new beyond accepting the app's sign-in return address.

## What it does

- **Projects**: the projects you're a member of, and the whole wiki.
- **Board**: one column per page (swipe or tap the column tabs), cards in column order, search,
  pick another board. Tap a card to open it; long-press to move it to another column; **+** adds
  a card to the column you're looking at.
- **Card**: column (tap to move), priority, area, assignee, due date, estimate, tags, the board's
  own fields, description, the request it came from, attachments (open in the browser), comments
  (read and add), history. **Edit** changes title, description, priority, area, due date, estimate
  and tags; only the fields you changed are sent.
- **Requests**: filter by status, search, vote, open one to read and comment, submit a new one.
  Triage (accept, decline, mark duplicate) stays on the web.
- **Wiki**: browse folders and read pages (markdown, tables, images), search every page you can
  see. Each project's tab opens that project's folder. Editing stays on the web.
- **Summary**: each board's parity score and cards per column and per area, the latest update,
  recent activity.
- **Updates**: the weekly progress updates, newest first; **+** writes a new one (this week by
  default).
- **Live updates**: while a project is open the app listens to the project's change feed (the one
  the web board uses), so a change made in the browser or by Claude shows up without refreshing.
  Pull down on any list to refresh by hand.
- Light theme by default; **Account → Dark theme** turns dark on.

Permissions are the server's: buttons for things you can't do (add cards, move them, comment,
vote, write updates) are hidden, and the server refuses them anyway.

## Sign-in

The app uses Harbor Master's own OAuth 2.1 server, the one the Claude connector uses
(`api/src/routes/oauth.ts`):

1. You enter the server's address. On first use the app registers itself with the server
   (dynamic client registration, as a public client) and remembers the client id for that address.
2. The server's `/oauth/authorize` page opens in a Custom Tab. You sign in there (password,
   HackSpaceLabs or Google, whatever the server offers) and allow **Harbor Master for Android**. The
   app never sees a password.
3. The server sends you back to `com.encondata.harbormaster:/oauth/callback` with a code, which the
   app exchanges with PKCE (S256) for an access token (1 hour) and a refresh token (90 days, rotated
   on each use).

The server accepts that one custom-scheme return address and no other (`api/src/oauth-redirect.ts`).
The connection shows up under **Account → Claude** on the web like any connector, its changes are
audited under your name, and **Sign out** in the app revokes it on the server. Tokens are stored
encrypted with an Android Keystore key.

## Layout

| Path | What |
|---|---|
| `HarborApp.kt`, `MainActivity.kt` | The process-wide `TokenStore` and `Api`; the activity hosts Compose and receives the sign-in return address. |
| `AppViewModel.kt` | The screen stack (Back pops it), sign-in, sign-out, theme. |
| `auth/OAuth.kt` | Registration, PKCE, code exchange, refresh, revoke. |
| `auth/TokenStore.kt` | Session (Keystore AES-GCM), last server, client id per server, theme. |
| `data/Api.kt` | OkHttp + kotlinx.serialization client for the REST routes the app uses; refreshes the token before it expires and once more after a 401. |
| `data/Models.kt` | The API's JSON (same shapes as `web/src/api.ts`). |
| `data/Events.kt` | The project's Server-Sent Events feed, reconnecting with backoff. |
| `ui/` | Compose screens: `board/`, `requests/`, `wiki/`, `summary/` (summary and updates), `project/` (the tabbed project screen); `Common.kt` has the loader, markdown (Markwon) and small widgets; `Mark.kt` draws the HSL Suite H. |

## Build

Needs the Android SDK and a JDK; Android Studio's own JDK works:

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
./gradlew :app:assembleDebug     # app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:installDebug      # onto a connected phone or emulator
```

Debug builds allow plain `http://` and start at `http://localhost:8090`. To use a local stack
(`docker compose up` in the repo root) from an emulator or a USB phone, forward the port first:

```bash
adb reverse tcp:8090 tcp:8090
```

Release builds only accept `https://` addresses. The release build isn't signed yet; set up a
signing config before handing out an APK or publishing to Play.
