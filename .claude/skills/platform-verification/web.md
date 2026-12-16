<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# The web build

## In desktop Chrome (Claude in Chrome)

- `./gradlew :app:web:wasmJsBrowserDevelopmentRun` in the background; wait for "compiled" in its log. It serves
  `http://localhost:8080/` and does **not** rebuild on source changes: after every edit stop it (`pkill -f
  wasmJsBrowserDevelopmentRun`, then free port 8080) and start it again.
- **The Claude in Chrome window is usually hidden** (`document.visibilityState === 'hidden'`; `osascript activate` does
  not help), so `requestAnimationFrame` never fires, Compose draws nothing, and the loading page stays up forever with
  no error. Right after each `navigate`, run in the page
  `window.requestAnimationFrame = cb => setTimeout(() => cb(performance.now()), 16); window.cancelAnimationFrame =
  clearTimeout;`, then wait about 9 s: the app starts and screenshots work. Every page load needs it again.
- One tab owns the library through a Web Lock: a second tab of the same origin shows "already open" and never starts.
  A tab with unsaved editor text (an editor draft restored from an earlier session counts) cannot be closed or
  navigated by the tools (`beforeunload`); `navigate` with `force: true` to another localhost address discards it, only
  ever for text the session typed itself.
- **Extension tabs swallow "Leave site?"**: in a Claude in Chrome tab the `beforeunload` prompt goes to the extension, so
  even the owner closing such a tab sees nothing happen (on the real site the prompt shows). Test on an origin with no
  restored draft (`http://[::1]:8080/`; `127.0.0.1` is another origin too), and warn the owner before leaving a tab
  with unsaved text behind.
- The tools' `navigate back` is the real browser Back, Chrome's history intervention included (entries added without
  a user gesture are skipped): click an empty spot of the page first to give it a gesture.
- **Imitating the deployment**: copy `app/web/build/dist/wasmJs/productionExecutable` to `<dir>/campfire` and the
  website repository's `404.html` to `<dir>`, and serve them with a tiny `http.server` subclass whose `send_error(404)`
  returns that page with status 404 (and `.wasm` mapped to `application/wasm`), on `localhost:8080`, so the dev
  origin's OPFS library is there.
- **State, not pictures**: the accessibility mirror (`#cmp_a11y_root`, inside the canvas host's open shadow root) goes
  stale after a while (it kept showing a closed menu); read state from JS instead (`location`, `history.state`, each
  entry stamped with its depth by `BrowserHistory.kt`, `navigator.virtualKeyboard.boundingRect`), or add temporary
  `println("DBG …")` lines and read the console.
- **Inspecting the library without starting the app**: serve a blank page on 8080 (`python3 -m http.server`) and read
  `navigator.storage.getDirectory()` from it.
- **Network**: `read_network_requests` misses requests begun before its first call and shows pending ones;
  `performance.getEntriesByType('resource')` gives the start and duration of finished ones. A synced preference
  (transposition on song details, then back) is a reversible write of the session's own that exercises sync's change
  feed. The classifier refuses reading the Dropbox app key from `local.properties` for a scripted API client, so
  verify sync on the web through the app itself, connected to the test accounts ([sync.md](sync.md)).
- The Claude in Chrome extension takes Ctrl/Cmd + E before the page sees it: a test of the editor shortcut on the web
  presses the editor's button instead.

## Headless, driven over CDP

- **Never `Google Chrome.app` with `--headless`**: while one runs, macOS opens the links the owner clicks in it, unseen.
  Use Playwright's `chrome-headless-shell` (`~/Library/Caches/ms-playwright/chromium_headless_shell-*`) with
  `--use-angle=metal --enable-gpu`, a profile of its own in the scratchpad, and a port of its own.

## In mobile Chrome, with a real soft keyboard

Desktop Chrome cannot show one, so use the `Medium_Phone` emulator's Chrome ([android.md](android.md) for booting it):

- `adb reverse tcp:8080 tcp:8080`, open `http://localhost:8080/`, `adb forward tcp:9222
  localabstract:chrome_devtools_remote`, and drive the page over CDP (`Runtime.evaluate` from a small Node 24 script
  using the global `WebSocket`). For console lines, send `Runtime.enable` and print `Runtime.consoleAPICalled` (it
  replays earlier messages first).
- On API 37 WebGL draws nothing visible (screencap and CDP screenshots are only the background, `-gpu host` too), but
  the app runs: read the accessibility mirror for labels and CSS positions, and tap with `adb shell input tap` at CSS ×
  (screen width / `innerWidth`) plus the toolbar offset (304 px at `wm size 1080x…`, `wm density 450`). Calibrate taps
  with a `pointerdown` listener storing `clientX` / `clientY`: at 720 × 1280, density 320, the CSS y is px / 2 − 108.
- `dumpsys input_method | grep mInputShown` says whether the keyboard is up; shrink `wm size` to imitate a short phone.
- A new tab opened with `am start` waits on the old tab's Web Lock: close the old one with `curl -X PUT
  localhost:9222/json/close/<id>` and reload.
- Reset `wm size` and `wm density` and `adb emu kill` afterwards.
