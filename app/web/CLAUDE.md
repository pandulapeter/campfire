<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :app:web

Kotlin/Wasm entry point (`wasmJs` browser target only); the webpack output is named `campfire.js`.

## Storage

- The library is in the **Origin Private File System**: per origin and per browser, deleted with the site's data.
  Needs a secure context (`https` or `localhost`); a distribution opened from `file://` starts and then reads nothing.
  Storage is evictable, so persistence is asked for at start and reported in Settings, not insisted on.
- **One tab owns the library**: the page takes the `campfire-library` Web Lock (held by a never-settling promise) before
  loading `campfire.js`, so OPFS never changes behind a running app's cached repositories. A starting page waits
  two seconds for it, since the browser releases a reloaded page's lock late; then a second tab gets a localized
  "already open" page whose Retry asks again in place (keeping an OAuth answer in the address). A page restored from
  the back/forward cache reclaims the lock in `pageshow` and reloads if another tab holds it or another page launched
  the app meanwhile (`campfire-library-claim` in local storage).
- A Kotlin lambda can't enter a `js(...)` block, so callbacks come back as promises.
- `opfs-writer.js` is the worker `OpfsFileStorage` writes through where there is no `createWritable()`. It grows the
  file first, so a quota refusal comes before any overwrite. **Journaled** (`.campfire-tmp`, then a `.campfire-commit`
  marker, then written in place), so a terminated worker leaves the file old or new; new files are created by the
  worker after the marker, never by the page, so a cut-short first write leaves no empty song. An unrecoverable file is
  only logged, since failing would lock the user out of the library. An export's stream and an import's staged copy are
  not journaled: nothing reads either before it is done, and a staged copy that fails is removed whole.

- **The screen tour** (`ScreenTourStart.kt`, `ScreenTour`) is composed instead of the app when
  `globalThis.campfireScreenTour` is true, which only `start_web_release_build.mjs` sets (through DevTools, before the
  page's scripts); a page cannot end itself, so the script reads the tour's console line.

- **The audience's window** is this page at `?display=<language>`, opened by `AudienceWindowEffect.kt`: it never asks for
  the library's lock, opens the storage, or registers the worker, all of them the app's page's, and starts no dependency
  graph; what it draws comes over the `campfire-audience` channel. The window keeps its opener (unlike a song's links) so
  that the keys pressed in it, a pedal's, are handed to the app.

## `index.html`

- The loading screen's progress bar is **determinate** (the binaries are tens of MB): without a kept build, an inline
  script wraps `fetch` and counts `.wasm` bodies on a clone of each response — **the response itself must stay
  untouched**, since its URL and HTTP cache entry let `instantiateStreaming` compile while downloading and let Chromium
  cache the compiled code. It counts only what arrived, and an update and the reload it ends in are one bar
  (`campfire-update-progress` in session storage, read once). 30 s without progress only offers Retry: a slow device may
  still be compiling, so nothing is stopped. Its texts follow `navigator.language`, and a language's block may set `dir`
  on the page.
- `isBrowserSupported` validates two tiny modules (Wasm GC and the legacy exception handling this Kotlin emits). **If
  the compiler moves to try_table, update the probe and the named browser versions** — check `campfire.wasm` after a
  Kotlin upgrade.
- `canDraw` then asks for a WebGL 2 context (released at once): without one, Compose writes its own line into `#app` and
  returns without an error, so the loading screen would cover it forever. A browser recent enough but without WebGL 2
  (hardware acceleration off, an old phone's blocklisted GPU) gets its own `cannotDraw` texts, not the versions ones.
  The browser versions named must stay in step with the probes.
- `canStore` last asks for OPFS, before the library is claimed: a browser refusing it (Firefox's private windows, blocked
  site data) gets its own `cannotStore` texts, since the app would call the library unreadable, or never start.
- Compose empties the element it gets, so it gets `#app` and the loading screen is a sibling. `CampfireApp` waits two
  frames before `onAppReady` (`withFrameNanos` resumes while its own frame is still being assembled).
- **`campfire-selection-guard` holds `Selection.setBaseAndExtent` to the node's length** (tested): Compose's web text
  input hands a field's value to its hidden element late, after the browser applied a newer edit there (a multi-line
  insert splits the node, a deletion shortens it), and a selection past the node's end threw inside Compose, stopping the
  whole app with the typed text lost (Compose Multiplatform 1.13; remove once upstream stops applying stale values).
- **`campfire-text-input` changes Compose's hidden input element and what Compose reads off key and `beforeinput`
  events** (tested, and in the built site by `run_web_flows.mjs`'s editor flow, Chrome only; `type_in_a_browser.mjs`
  types in Firefox and Safari too, by hand, before a change to the script and on a Compose update): Compose 1.13 applies
  typing, composed text, and Backspace at the browser's target range, which Chrome and Safari put before a final line
  break the caret stands after and which is stale while Compose still writes an older value, and it ignored
  Cmd+Backspace (CMP-11260, CMP-11268, CMP-11238). A text ending in a line break is given one
  more in the element: correcting the range alone would leave the browser composing on the line above, and a `<br>` has it
  type into a second text node, whose offsets Compose takes for the whole text's. A letter typed at a caret carries no range (Compose's caret); a keyboard's
  Backspace (one with a `code`) goes to Compose as a key, as Enter and Delete do, its `beforeinput` carrying no edit but
  not prevented (the browser's own deletion keeps the element's caret with Compose's). A key is stamped with the time it
  is dispatched: Compose sorts a frame's events by time, and a key's own is when it was pressed, before the letter typed
  ahead of it. A Backspace Compose would drop, in the frame of a `compositionend` or stamped before it, is left to its
  `beforeinput`. Remove it with the guard once Compose edits at its own caret.
  **It grows no further** (the owner's ruling, 2026-12-18): what it leaves, letters changing places within a long frame,
  waits for Compose. Having Compose read each event at once, by an override of `requestAnimationFrame`, was tried and
  dropped: Compose then writes before the browser acts, so each thing the browser does by itself happens twice until a
  case is added for it (arrows, Delete), and a phone keyboard's composition, which cannot be kept from the browser, came
  out scrambled. **On a Compose update naming one of the three reports**, take both scripts out of a built `index.html`
  and run the web flows and `type_in_a_browser.mjs` against it: a script it passes without is removed, with its tests.
- **A lost graphics context starts the page again** (`GraphicsLossEffect`, then `campfireRestart` in index.html): Compose
  draws on the one WebGL context it made and never makes another (CMP-10898; remove once it does). What only the page
  holds is written first, the library stays claimed until the reload, a hidden page waits until it is in front, and one
  that loses its graphics again within a minute says so with a Retry instead of going round.
- **`campfire-keyboard-scroll` takes back Safari's scroll to a focused field only once the keyboard has shrunk the page**
  (tested): where a keyboard lies over the page instead, that scroll is all that shows the field.
- **`campfire-resource-cache` lets Compose go on without its own cache** (tested) where the browser refuses a write, so
  that the app starts with the storage full; the kept app's cache still hears of every refusal.
- **`campfire-pen-hover` keeps a hovering pen's moves from Compose** (tested), which takes them for a pressed finger's
  that is never lifted (Compose Multiplatform 1.13; remove once it tells them apart).
- `#app` has `touch-action: none`, overriding Compose's `pan-x pan-y`, so the browser never takes a drag still inside
  Compose's touch slop. Set on the container because the canvas is in Compose's shadow root.

### Addresses

- **The page is only ever loaded as its folder.** Screen addresses (`…/app/song/…`, `BrowserRoutes`) aren't files:
  GitHub Pages serves the site's `404.html` (in the `campfire-website` repository), which redirects to
  `…/app/?/song/…`; `webpack.config.d/routes.js` does the same on the dev server. The first script writes the folder
  into a `<base>` and restores the address. **The `<base>` is load bearing**: every relative URL would otherwise resolve
  against the deep address. A host with an SPA fallback breaks this.
- CI's start check (`.github/scripts/start_web_release_build.mjs`) loads the production build in headless Chrome in
  that `?/` form at the address of every screen Android's check opens by app link, failing on an uncaught error, a
  console error, an exception printed, or a page that never draws; a renamed demo song is renamed there too.
- Links open with `noopener,noreferrer`: a song's link is third-party, `window.open` hands over `window.opener`, GitHub
  Pages sends no COOP, and the referrer would name the song file.

### Versioned files

- Every file but the page is requested as `?v=<content hash>`: GitHub Pages caches for 10 minutes by address (not
  configurable) and replaces files one by one, so fixed names could mix builds. A head script wraps `fetch` (only inside
  the page's folder) and exposes `window.campfireVersioned`, through which every other file is named. An address
  already carrying `v` is left alone (another build's file being kept). No versions on the dev server.
- Bundled fonts are preloaded `as="fetch"` with `crossorigin` so Compose's own `fetch()` matches (`as="font"` downloads
  twice). They are named by distribution path (`composeResources/<package>/font/…`): rename there too. The loading
  screen is set in Inter through `FontFace`s at the same versioned addresses, so the page and the app hand over in one
  font.
- `favicon-<color>.png`: every icon, the default too, is named by color, because browsers cache favicons by address —
  a redrawn set needs new names.
- **No web app manifest, deliberately**: the web build is a page; installable platforms get native builds.

## Offline copy

One Cache Storage cache, `campfire-web-app`, holds every file of a build under its versioned address and the page under
the folder's address. Once the page holds the Web Lock (so one tab writes the cache) it registers `service-worker.js`
and fetches `build.json` (`no-store`; `navigator.onLine` is not trusted), waiting 3 s, or until 0.8 s into the launch
when the kept build is whole. A late answer naming another build is noted (`campfire-update-waiting`) so the next
launch waits the full 3 s. Another build is downloaded and the page reloads once per build id per tab; no answer, or a
failed update, starts the kept build. Downloads give up after 15 s without data **of any file** (one may be queued
behind the binaries), never on a total time; such a silence is retried once, at once, a broken connection or a 429/5xx
twice, anything else is final, and a failure lets the files on their way finish.

- **The first ask of each UTC day per browser profile goes to `daily/build.json`** (`deploymentPath`, the same file
  under an address of its own, written beside `build.json`), so the website's request counts tell browsers from
  launches; the day is stored (`campfire-daily-day` in local storage) once that ask gets any answer, an error's too.
  Nothing else differs, and the Settings → Features "Update check" switch is not shown here: this check is how the web
  build updates itself. Only a page whose origin is exactly `https://campfire-songbook.com` asks it, so the development
  server, a test's local server (`start_web_release_build.mjs`), or a copy hosted elsewhere is never counted.
- **Storing the page last is the commit**: a kept build = kept page + every file its map names, so an interrupted update
  leaves the previous build whole.
- Each file is checked against its full SHA-256, fetched with `cache: 'no-cache'` (Pages ignores the query string, so a
  stale CDN copy must not land under the new address), and stored with only its `Content-Type` (`application/wasm` for
  binaries, so they stream-compile). Entries the running build doesn't name are deleted only if the kept page is the
  running one, and never those of an update that failed in this launch, which the next attempt reuses.
- `service-worker.js` decides nothing (kept page or network; nothing outside the folder), which is why `skipWaiting()` +
  `clients.claim()` is safe. Update detection depends on its routes: a screen address is redirected to the `?/` form;
  `build.json`, `daily/build.json`, and the worker itself always come from the network; any other GET inside the folder
  is answered from its exact cache entry, else the network.
- **Two rules outlive any release**: the cache layout is a contract with every page ever kept (a new layout takes a new
  cache name); the worker's address is permanent, registered with `updateViaCache: 'none'`. Fix a broken kept page by
  publishing a worker that sends navigations to the network; remove offline support by publishing one that deletes the
  cache and unregisters — never by deleting the file.

## Build (`FinishWebDistribution`)

- Fills `index.html`'s build token with the build id and every file's size and SHA-256; the page is written from
  source, so the task is idempotent.
- `campfire.web.precompress` is **off**: GitHub Pages doesn't serve precompressed files (it gzips on the fly).
- `settings.gradle.kts` uses `RepositoriesMode.PREFER_SETTINGS`, since the Kotlin/Wasm tooling adds the Node.js, Yarn,
  and Binaryen repositories to the root project.

## Sync, files, and shared links in

- The sync answer lands on the songs address (where it reopens: `ui/sync/CLAUDE.md`); history handling leaves the query
  string alone until the authenticator has read it.
- No file associations or "open with" (browsers only offer them to installed apps): files come through a hidden
  `<input type="file">` or a drop.
- Shared links lead to `/app/#<payload>`; no scheme is registered (only `web+` schemes can be). **The fragment is taken
  before anything rewrites the address** (the app's first history write, the sync return): `sharedLinkPayload` checks
  only its shape, then the payload joins the `campfire-shared-links` list in session storage and leaves the address by
  `replaceState`. A fragment changed under a running page is taken the same way, before the app's own `popstate`
  listener stamps the entry. An entry leaves the list only once handed to the import, so a reload neither loses nor
  repeats one.
- **A second tab** offers its links on the `campfire-shared-links` `BroadcastChannel` from the "already open" page; the
  page holding the library adds them to its own list and answers, and only then does the second tab drop them. With no
  answer in 2 s they stay for Retry.
