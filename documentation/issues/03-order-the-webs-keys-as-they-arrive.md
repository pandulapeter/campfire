<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Keep the web editor's keys in the order they were pressed when a frame is long

**Kind:** bug  ·  **Severity:** medium  ·  **Platforms:** web: Chrome (A, B, C), Safari (A and C; B was
not probed there), Firefox shows neither A nor C
**Files:** `app/web/src/wasmJsMain/resources/index.html` (the `campfire-text-input` script and the comment above it),
`app/web/tests/text-input.test.cjs`, `.github/scripts/run_web_flows.mjs` (the editor flow), `app/web/CLAUDE.md` (its
`campfire-text-input` bullet)
**Challenged:** amended — all three faults were reproduced and all three fixes kept; B also leaves a Backspace Compose
would drop for its time to its `beforeinput`, C's flag is spent by the next edit, the tests are spelled out, and what
stays unfixed is named.

Three faults of one script, fixed in one commit each, in this order. The probe ran the shipped script, and the script
fixed as below, over a small copy of Compose 1.13.0's `DomInputStrategy.kt` and `NativeInputEventsProcessor.kt` (a
contenteditable in a shadow root, events collected and run in a frame) in headless Chromium 160, Firefox 162, and
WebKit 27.2. The app itself was not run, so the flow's new steps below are still seen to fail before the fix.

## Problem

**A. A Backspace can overtake the letter typed before it.** Compose runs a frame's events by time:
`collectedEvents.sortBy { it.timeStamp.toInt() }`. A `keydown` carries the time the key was pressed, a `beforeinput` the
time it was dispatched. A letter is applied from its `beforeinput`; since `8eca2fca7e` Backspace is applied from its
`keydown` (`answer(event, 'key', 'Backspace key')`), as Compose always took Enter, Delete, and the arrows.

Measured in Chromium, `x` and Backspace 80 ms apart in a 300 ms busy loop, in the order dispatched:

| event | `timeStamp` | dispatched |
|---|---|---|
| `keydown` x | 194.2 | 459.0 |
| `beforeinput` x | 459.5 | 460.3 |
| `keydown` Backspace | 277.0 | 465.7 |

Over `ab` this leaves `ax`; `x`, Enter leaves `ab⏎x`; `x`, Left, `y` leaves `axyb`. Ten of ten bursts of x, Backspace, y
came out wrong in Chromium and in WebKit. WebKit needs no busy loop: its times are whole milliseconds, and a key stamped
1 ms before the letter's `beforeinput` is enough. Firefox passed, its synthetic keys being stamped as they are
dispatched, so nothing is claimed of real ones there.

**B. A Backspace after a composition is lost in a frame longer than 50 ms.** Compose drops every key of a batch that holds
a `compositionend`, however long the batch; the script stands in for that with a fixed time:

```js
var COMPOSITION_FRAME = 50;
if (event.key === 'Backspace' && Math.abs(event.timeStamp - compositionEnd) < COMPOSITION_FRAME) {
```

Past it, Backspace is made a key, which Compose drops, and its `beforeinput` is emptied: nothing is deleted. In Chromium
the `compositionend` was stamped 4118.9 and the Backspace dispatched right after it 3968.6, so `日本` stayed whole.
Compose also drops a key of a *later* batch stamped before the last `compositionend` (`timestamp <
lastCompositionEndTimestamp`, unless it is 0), which is lost the same way once it is over 50 ms before.

**C. A letter typed over Select All leaves the final line break.** Over `one⏎`, with everything selected, Chromium and
WebKit give the range 0–3 (Firefox 0–4), and the script keeps it: `if (typed && range.collapsed) return [];`, with
`pastFinalBreak` answering null for a selection. The text becomes `x⏎`.

## Fix

**A.** Stamp a key of Compose's input with the time it is dispatched, so that a batch runs in the order the browser sent
it. A key Compose drops as the one that ended a composition (Safari sends it after the `compositionend`, under an earlier
time) keeps its own:

```js
// in keydown, first
var endedComposition = event.timeStamp !== 0 && event.timeStamp < compositionEnd;
// after keyDown is set (null for another element's key and one being composed)
if (keyDown && !endedComposition) answer(event, 'timeStamp', win.performance.now());
```

- Compose reads the property defined on the event, and no one else does: in its web sources only
  `NativeInputEventsProcessor` reads a key's `timeStamp`; double clicks and velocity read pointer events', and Campfire
  reads none.
- Equal milliseconds are safe: the `keydown` is collected before its `beforeinput`, and Kotlin's `sortBy` is stable. No
  burst came out wrong with the fix, in any of the three browsers.
- iOS's 0 becomes a real time. Compose excepts 0 only from the composition check, which a key stamped now passes, and a
  0 sorted every key before the frame's letters.
- Shortcuts, repeats, and keys held across frames are only ordered. Stamping the `beforeinput` with its key's time instead
  was rejected: it misses edits with no key, and iOS's 0.

**B.** Replace the constant with the batch itself, and leave to its `beforeinput` every Backspace Compose would drop:

```js
var compositionFrame = false;
win.addEventListener('compositionend', function (event) {
    compositionEnd = event.timeStamp;
    compositionFrame = true;
    win.requestAnimationFrame(function () { compositionFrame = false; });
}, true);
// in keydown
if (event.key === 'Backspace' && (compositionFrame || endedComposition)) { keyDown = null; return; }
```

The flag alone is not enough: A keeps the time of a key that ended a composition, so in a later frame Compose would drop
that Backspace. Compose's checkpoint is a `requestAnimationFrame` asked for by the batch's first event. Both callbacks ran
in the same frame in all three browsers (a synthetic `compositionend`), the script's first when the `compositionend` opens the batch (its listener is the
window's, capturing). No key is dispatched between two callbacks of a frame, so their order does not matter.

**C.** Remember that Compose last put a selection into the element, and answer no range for a letter typed over it:

```js
var selected = false;           // in setBaseAndExtent, once caret is set: selected = !caret;
// in beforeinput, once the event is known to be Compose's input's, before the isComposing return
var replacesSelection = selected;
selected = false;
// in getTargetRanges
if (typed && (range.collapsed || replacesSelection)) return [];
```

The first edit must spend the flag, a composed one too: Compose writes its new caret only after the frame, and Korean
typed over a selection (`ㅎ`, then `호` replacing it at 0–1) would otherwise lose the second edit's range. A letter over a
range while Compose has a caret keeps the browser's range, as the Korean case tested now needs. Suggestions and
autocorrect have no key of their own, so they are not `typed` and stay as they are.

**Left as they are, deliberately:** Select All and a letter in the *same* frame over a text with a final break (Compose's
selection is not in the element yet: `x⏎`), and a Backspace followed by the start of a composition in the same frame
(Compose drops that batch's keys, Enter too). Both were wrong before, and fixing them means rewriting events already
collected.

Bring the comment above the script, the one on `COMPOSITION_FRAME`, and the `CLAUDE.md` bullet up to date (a line each).

## Tests

`text-input.test.cjs`: give the stand-in window `performance.now` and a `requestAnimationFrame` whose callbacks the test
runs (`page.frame()`), and let a test read a key's `timeStamp`. The shipped tests pass over the fixed script but for
"Backspace in the frame a composition ended in", which needs a `page.frame()` before its Backspace at 1100. New cases:

- A: Enter at 1100 and at 0 read as now; a key at 900 after a `compositionend` at 1000 keeps 900; another element's key
  keeps its own.
- B: a Backspace 150 ms after the `compositionend`, before the frame, is left to its `beforeinput`; one stamped before it
  is too, after the frame.
- C: a letter over Compose's selection carries no range; `ㅎ` then `호` (0–1) over a selection, with no caret put in
  between, keeps 0–1 for the second.

The editor flow of `run_web_flows.mjs` (Chrome only), each step first seen to fail on the unfixed build:

- A: start a 300 ms busy loop without awaiting it, then send `x` and Backspace 80 ms apart without awaiting either (what
  `press` does, awaiting each key, hides the fault); the field's ending is unchanged.
- C: last in the flow, in the song reopened in the editor and never saved: Enter at the end of the text, Select All (`a`
  with Cmd on a Mac, Ctrl elsewhere, and `commands: ['selectAll']`), a pause of a few frames, `x`; the field's whole text
  is `x` (`waitForFieldEnding` alone would not tell).

How to serve and drive the web build is in the `platform-verification` skill (`web.md`), in its own headless browser,
never the owner's.
