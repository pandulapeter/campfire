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

**Status (2026-12-18):** waiting for Compose. The owner's ruling: no further workaround. A larger one was tried on a
branch and deleted (below); the script the page already has stays as it is until Compose makes it needless.

## Upstream

All of it is a regression of Compose Multiplatform 1.13.0, the newest stable release (2026-12-01), on which 6.0.0
already shipped; 1.12.2 is fine. Three reports hold it, each with a project that reproduces it, and JetBrains has
reproduced the first two:

- **CMP-11260** ("Open", Major): text typed after Enter lands before the line break, Backspace takes a letter instead
  of the break, and, as its symptoms 3 and 4, letters typed within a long frame change places, which is this roadmap
  item. The owner's comment of 2026-12-16 adds WebKit and the long frame of a 2,000-line field at an ordinary typing speed.
- **CMP-11268**: Cmd+Backspace leaves the deleted text; confirmed as a regression by JetBrains.
- **CMP-11238**: Select All and Backspace; the owner's comment of 2026-12-16 gives a script that reproduces it each time.

None has a fix version, and the notes of 1.14.0-alpha01 (2026-12-17) name no fix to the web's text input.

## What ships meanwhile

The page's `campfire-text-input` script (`app/web/CLAUDE.md`) covers what every user would meet: the line break,
Backspace, Cmd+Backspace. What it leaves, as tried on 2026-12-18 on Windows:

- CMP-11260's symptom 3: seen once in eighteen runs of the web flows on a loaded machine.
- In Chrome 159, a letter typed over a selected line (Shift+Home) left a letter of it, in one run of
  `type_in_a_browser.mjs`; not traced to one of the three reports. Firefox 162 passed every step.
- On the Android emulator's Chrome 124, drawn in software, "hello world" typed on Gboard came out as "hello orldw".
- Safari and an iPhone are untried: `node .github/scripts/type_in_a_browser.mjs <distribution> safari` on a Mac
  (`safaridriver --enable` once), and its `serve` for the iOS simulator's Safari.

## The workaround that was dropped

It had Compose read each event at once, by an override of `requestAnimationFrame` inside the field's own listeners, so
that Compose wrote before the browser acted. Everything the browser then did by itself happened a second time unless
the script kept it from it, one case after another: arrow keys moved the caret two places and Delete took a second
letter until a rule was added, and words typed on Gboard, which composes and cannot be kept from the browser, came out
scrambled from the first ("hello" as "hlole"), worse than without it. Not to be tried again.

## When a Compose release names one of the reports

Build the web distribution without the page's scripts `campfire-text-input` and `campfire-selection-guard`, and run
`run_web_flows.mjs` and `type_in_a_browser.mjs` (Chrome, Firefox, Safari) against it. What passes without a script is
that script's end, with its tests (`app/web/tests`, `WebTextInputOrderTest`) and its bullet in `app/web/CLAUDE.md`. The
built page is not a copy of the source, so a script is taken out of the built `index.html` for the try, with no
rebuild.
