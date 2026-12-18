<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: typing in long songs on the web

**Status (2026-12-18):** parked, and left out of 6.1.0, which ships `main`'s script as 6.0.0 did. The fix is on the
branch `web-typing-after-6.1.0`, rebased on `main` and pushed, its Gradle checks deferred (`.githooks/verify --branch`
before landing). The owner does not want a larger workaround to maintain, so the branch lands only if upstream stays
silent and the fault proves common; until then the work is to know what `main` does in Safari and to get it fixed in
Compose.

## Upstream

All of it is a regression of Compose Multiplatform 1.13.0, the newest stable release (2026-12-01), on which 6.0.0
already shipped; 1.12.2 is fine. Three reports hold it, each with a project that reproduces it, and JetBrains has
reproduced the first two:

- **CMP-11260** ("Open", Major): text typed after Enter lands before the line break, Backspace takes a letter instead
  of the break, and, as its symptoms 3 and 4, letters typed within a long frame change places, which is this roadmap
  item. The owner's comment of 2026-12-16 adds WebKit and the long frame of a 2,000-line field at an ordinary typing speed.
- **CMP-11268**: Cmd+Backspace leaves the deleted text; confirmed as a regression by JetBrains.
- **CMP-11238**: Select All and Backspace; the owner's comment of 2026-12-16 gives a script that reproduces it each time.

None has a fix version, and the notes of 1.14.0-alpha01 (2026-12-17) name no fix to the web's text input, so no update
fixes it today. `main`'s script covers what every user would meet (the line break, Backspace, Cmd+Backspace); what it
leaves is CMP-11260's symptom 3, seen once in eighteen runs of the web flows on a loaded machine, and a letter typed
over a selected line leaving a letter of it in Chrome, not yet traced to one of the three. On a Compose update that
names any of them, run the web flows and `.github/scripts/type_in_a_browser.mjs` against a build without the scripts
`campfire-text-input` and `campfire-selection-guard`, and remove what is no longer needed.

## What the branch does

Compose 1.13 keeps a web text field in a hidden editable element that the browser and Compose both write, and reads the
browser's events a frame late; in a frame longer than a letter, letters change places. `main`'s `campfire-text-input`
script (`app/web/src/wasmJsMain/resources/index.html`) corrects what Compose reads off the events. The branch replaces
it: Compose reads each event at once (an override of `requestAnimationFrame` inside the field's own listeners), so it
writes before the browser acts, and everything the browser would then do a second time has to be kept from it. That is
the weak point: every browser default the script does not know of acts twice. `app/web/CLAUDE.md` holds the rules.

## What was found on 2026-12-18 (Windows; Chrome 159, Firefox 162, Android Chrome 124 with Gboard)

- **Fixed on the branch**: as it stood, every arrow key moved the caret two places, Shift+Home lost its selection, and
  Delete left the element a letter short of Compose's text, in Chrome and Firefox alike. No test pressed those keys. A
  key that types nothing and that Compose has answered by writing is now kept from the browser, and the web flows press
  arrows at a person's pace (they fail without the fix).
- **Fixed on the branch**: an edit the browser cannot be kept from (`cancelable` false) is read a frame late, as on
  `main`; `getComposedRanges` is asked for in both of its forms inside a `try`.
- **Open, and it blocks landing**: on the Android emulator's Chrome, words typed on Gboard into the demo song's text
  come out scrambled from the first word ("hello" as "hlole", then "hlo oldrwle" for "hello world"). `main`'s script
  on the same emulator typed "hello" right and misplaced one letter of the next word ("hello orldw"). Gboard types by
  composition (`insertCompositionText`, key 229), which the script cannot keep from the browser. The emulator draws in
  software, so its frames are long: this is the case the fix is for, and it is worse there than `main`.
- Passing with the branch: the Node tests (78), `WebTextInputOrderTest`, `run_web_flows.mjs` three times, and
  `type_in_a_browser.mjs` three times each in Chrome and Firefox (12 steps over a song of 2,000 lines). With `main`'s
  script the same run passes in Firefox and fails four steps in Chrome, from a letter typed over a selected line
  leaving one letter of it.

## On the Mac

The script that types is on `main`, with the arrow keys in the web flows; only the larger workaround is on the branch.
What 6.1.0 does in Safari is the first block run on `main`; the branch is checked out only to take it up again.

The production build takes 20 to 35 minutes; a change to the script alone needs no rebuild (below).

```
./gradlew :app:web:wasmJsBrowserDistribution
safaridriver --enable        # once, asks for the password
node .github/scripts/type_in_a_browser.mjs app/web/build/dist/wasmJs/productionExecutable safari
```

It prints one line per step and goes on after a failure; the failing line holds the end of the text the app has. A
failure is judged against `main`'s script in the same build, which also tries a script edit without a rebuild (the
built page is not a copy of the source, so only the script block is swapped; name the worktree's file instead of
`main:` for an edit):

```
cp -R app/web/build/dist/wasmJs/productionExecutable /tmp/dist-main
git show main:app/web/src/wasmJsMain/resources/index.html > /tmp/page.html
node -e 'const fs=require("fs"),re=/<script id="campfire-text-input"[^>]*>[\s\S]*?<\/script>/,d="/tmp/dist-main/index.html";fs.writeFileSync(d,fs.readFileSync(d,"utf8").replace(re,()=>fs.readFileSync("/tmp/page.html","utf8").match(re)[0]))'
node .github/scripts/type_in_a_browser.mjs /tmp/dist-main safari
```

For an iPhone, `node .github/scripts/type_in_a_browser.mjs <distribution> serve` serves the build at
`http://localhost:8089/app/`, which the iOS simulator's Safari opens (a real phone on the network cannot: the library
needs a secure address). With the on-screen keyboard (I/O, Keyboard, uncheck Connect Hardware Keyboard), in a song's
editor on Text, each of these is typed at the end of the text and again in the middle of a line, and the text read back:

- two words and a full stop, at a normal pace and as fast as the keys take it;
- a word mistyped and corrected by the suggestion bar, and one corrected by itself on the space;
- Backspace held down over two words; Return on the last line, then a word on the new, empty last line;
- a chord, `[Am]`: the app closes the bracket itself, and the `]` typed lands on it;
- the caret moved by a press elsewhere and by a drag on the space bar, then a word typed;
- a word dictated; a word in a second keyboard that composes (Japanese or Korean).

With a hardware keyboard in Safari on the Mac, beyond what the script presses: Ctrl+A, Ctrl+E, Ctrl+F, and Ctrl+B move
the caret once each (the browser moves it for a key Compose does not bind, and a selection change is kept from Compose
for half a second after a key it answered with nothing), and a dead key (Option+E, then E) types one accented letter.

## Deciding

First on the Mac: the run on `main` in Safari, which says what 6.1.0 does there. The branch's own runs, the comparison
against `main`'s script, and the iPhone list matter only if the branch is taken up again. If Safari or the iPhone scramble
words with the branch as Gboard does, the approach is the defect, not its cases: delete the branch. If only Gboard does, look at
what a composition's steps do once Compose reads them at once (`isComposedUnanswered`, the held selection changes)
before anything else. Either way the web publishes by itself (`publish-web.yml` by hand), so nothing waits for a store.
