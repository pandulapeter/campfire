<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Count a web page line's columns as the line is built, and find each chord's whole name once, in the page reading script

**Challenged:** amended — probed with `PageText.js` and a copy carrying steps 1–4 in headless Chrome. Steps 1–4 keep the
output (the mark line, the Thai line, both timing pages), but the second timing page stays quadratic after them
(about 3.5× a doubling: 0.5 s, 1.7 s, 6.1 s at 1,024, 2,048, 4,096 chords), because the glued-chord loop inserts each
space while later names' `isDrawnApart` and `chordBox` read layout, so every insertion costs a relayout: step 5 added
(collect, then insert), which brought it to about 0.7 s at 2,048. The behaviour test's markup is widened so that its
`D` tells the running column apart too (in the plan's markup only `Am` did, `D` being pushed to the same column by the
gap after `G`). The copies' check now diffs the whole function, since the plan's range held none of the edited code
but `clustersOf`. The first timing page keeps some superlinear growth after every step (ratio about 270 at 2,048
against the bound of 512); its sizing note says so.

**Kind:** performance  ·  **Severity:** low  ·  **Platforms:** Android, iOS, macOS, Windows, Linux (pages from links), iOS
share extension (pages shared from Safari)
**Files:**
`data/source/remote/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/data/source/remote/implementation/page/PageSnapshotScript.kt`,
`app/ios/iosApp/ShareExtension/PageText.js`,
`data/source/remote/implementation/src/wasmJsTest/kotlin/com/pandulapeter/campfire/data/source/remote/implementation/page/PageSnapshotScriptTest.kt`,
`data/source/remote/implementation/src/wasmJsTest/kotlin/com/pandulapeter/campfire/data/source/remote/implementation/page/TimeInProportion.kt` (new)

Lane W. Plan 09 (lane I) changes `clusterWidth`'s `none` pattern in the same two script files; whichever lands second
rebases over the other (different lines, no overlap in meaning).

## Problem

`PAGE_SNAPSHOT_SCRIPT` (the page read on every native platform) and its hand copy `PageText.js` (Safari's share
preprocessing; `app/ios/CLAUDE.md` and `data/source/remote/implementation/CLAUDE.md`: it "holds them all as one function",
the same steps) do three things per chord whose cost grows with every chord before it.

1. **Columns.** Splitting a line of inline chords into a chord row and its words
   (`PageSnapshotScript.kt` around line 411, `PageText.js` around line 364):

   ```js
   line.split(/[]([^]*)/).forEach((part, index) => {
       if (index % 2 === 0) { words += part; return; }
       const name = part.trim();
       if (!name) return;
       placed.push({at: words.length, name: name});
       const column = columnOf(words);
       chords = chords.padEnd(chords.length && chords.length >= column ? chords.length + 1 : column) + name;
   });
   ```

   `columnOf(words)` segments the whole line so far, and `clustersOf` builds a **new** `Intl.Segmenter` on each call:

   ```js
   function clustersOf(text) {
       if (typeof Intl !== 'undefined' && Intl.Segmenter) {
           return Array.from(new Intl.Segmenter(undefined, {granularity: 'grapheme'}).segment(text), (part) => part.segment);
       }
       …
   ```

   A line of length L with n chords costs O(n·L) segmentation: quadratic for a long line of chords over every syllable
   (a page that sets a song as one paragraph, a chord row of a whole verse). `clusterWidth` also builds its two regular
   expressions on every call.

2. **`wholeChord`** (around line 245 / 198), called for every name (`new Set(names.map(wholeChord))`) and in
   `isChordRun`:

   ```js
   while (at.parentElement && isInline(at.parentElement) && chordBox(at.parentElement) && names.filter((name) => at.parentElement.contains(name)).length === 1) at = at.parentElement;
   ```

   Where a name's inline parent is itself a whole chord (a name set in two elements, `<span class="chord"><b>G</b><i>7</i></span>`,
   as `PageSnapshotScriptTest`'s third test builds), every step filters all names with a DOM `contains`: O(names²) over
   the page, and `isChordRun` repeats it for up to 64 neighbours of each name. (The stacked pattern's absolutely
   positioned box computes as a block, so `isInline` stops that walk before the filter.)

3. **The glued-chord loop** (around line 344 / 297):

   ```js
   for (const name of new Set(names.map(wholeChord))) {
       if (inRow(name) || placed.some((other) => name.contains(other) || other.contains(name))) continue;
   ```

   `placed.some` scans every raised and stacked chord for each name: O(names × placed).

All of it runs inside the 20 s read budget, so a long page reads slower or reaches the budget with a worse look; no
crash and no wrong output.

## Fix

The same edits in both files, so the copies stay identical in these functions (check with the `diff` in Tests).

1. **A running column.** Keep the column of the words read so far and the last cluster, and segment only that cluster
   with each new part, since a part may begin with a mark that joins the cluster before it (a chord set between a
   consonant and its vowel sign): summing `columnOf(part)` alone would count that mark as a lone mark, one column, where
   the whole line gives it none.

   ```js
   let words = '';
   let wordsColumn = 0;   // columnOf(words)
   let lastCluster = '';  // words' last cluster, which the next part may extend
   const append = (part) => {
       if (!part) return;
       const clusters = clustersOf(lastCluster + part);
       wordsColumn -= lastCluster ? clusterWidth(lastCluster) : 0;
       for (const cluster of clusters) wordsColumn += clusterWidth(cluster);
       lastCluster = clusters.length ? clusters[clusters.length - 1] : '';
       words += part;
   };
   ```

   with `words += part` replaced by `append(part)` and `const column = columnOf(words)` by `const column = wordsColumn`.
   Grapheme segmentation never moves a boundary before the last cluster when text is appended (a regional-indicator pair
   is the one case that reaches back, and it reaches only into the last cluster), so this equals `columnOf(words)`
   exactly, for `Intl.Segmenter` and for the fallback alike.

2. **One segmenter.** Build it once, at the top of the script's function, beside the other helpers:

   ```js
   const segmenter = typeof Intl !== 'undefined' && Intl.Segmenter ? new Intl.Segmenter(undefined, {granularity: 'grapheme'}) : null;
   ```

   and use it in `clustersOf`. `clustersOf` and `clusterWidth` are function declarations at the end of the script
   (hoisted); a `const` used by them must be initialized before the first call, so declare it at the start of the outer
   function (in `PageText.js`, of `readPage`), not after the `return`. Hoist `clusterWidth`'s `wide` and `none` patterns
   the same way.

3. **`wholeChord` by counts.** After the names are collected (the `querySelectorAll('*')` loop), count once how many
   names each ancestor holds:

   ```js
   const namesIn = new Map();
   for (const name of names) for (let at = name.parentElement; at; at = at.parentElement) namesIn.set(at, (namesIn.get(at) || 0) + 1);
   ```

   and test `namesIn.get(at.parentElement) === 1` instead of the `names.filter(…).length === 1`. `wholeChord` is only
   called after that loop (in `isChordRun` and the glued-chord loop), and the sentinels inserted later are text nodes,
   which change no element's containment; say so in a comment, and memoize `wholeChord` in a `Map` too (it is called
   for the same element from several `isChordRun` walks).

4. **`placed` by ancestry.** Before the glued-chord loop, a `Set` of the placed elements and one of all their ancestors:
   `name.contains(other)` for some placed `other` is "name is in the ancestors set or the placed set"; `other.contains(name)`
   is "some ancestor-or-self of name is in the placed set", a walk up from `name`. O(depth) a name.

5. **Spaces after the loop.** In the glued-chord loop, push each name that gets a space onto an array and insert the
   spaces after the loop, not inside it. Inserting inside the loop dirties layout, and the next name's `isDrawnApart`
   (`getBoundingClientRect`, `getComputedStyle`) and `chordBox` force it again, a relayout per chord. The decisions do
   not change: a space after an earlier name affects only a later name's backward walk in `isChordRun`, which then
   walks over that earlier name and its own backward run, which the earlier name's `isChordRun` already found to be
   chords (up to the same 64 steps). Say so in a comment.

Keep the comments' voice (each says why). `PageDrawnLinesScript.kt` calls `clustersOf` and `clusterWidth` and is written
into the same script, so it gets the shared segmenter for free; check it still reads only through those two functions.

## Tests

`PageSnapshotScriptTest` (`wasmJsTest`) runs the real script over HTML laid out by headless Chrome
(`./gradlew :data:source:remote:implementation:wasmJsBrowserTest`). Nothing runs `PageText.js`; it is kept in step by hand.

1. **Behaviour unchanged, the mark case included.** Before changing the script, add a test of chords raised inline (the
   line-splitting path; a stacked chord goes through the stacked rows instead), one set between a consonant and its
   combining vowel sign, then more after it: with the style
   `.line { display: block; padding-top: 1.2em; } .up { position: relative; top: -1.2em; }`, the line
   `<span class="line"><span class="up">C</span>क<span class="up">G</span>ुल <span class="up">D</span>घर <span class="up">Am</span>तुम</span>`.
   Run it on the unchanged script and paste the chord row and lyric it gives as the expected text (the whole-line count
   is the reference); it must pass unchanged after the fix. A running sum of `columnOf(part)` alone would move `D` and
   `Am` one column right, which this test catches. If the unchanged script does not split this line into a chord row
   (check the output), raise the chords another way the script reads as inline (a `<sup>`, or the same relative box with `vertical-align`) and say which in the report; the same markup serves the first timing test below.

2. **Time in proportion.** Copy `libs/chord-sheet/src/commonTest/.../convert/TimeInProportion.kt` into this module's
   `wasmJsTest` as `page/TimeInProportion.kt` (test sources are not shared between modules; its KDoc names the other
   copies, add this one there) and add two tests, one per shape that grows:

   ```kotlin
   @Test
   fun `a line of many raised chords is read in time in proportion to their number`() {
       // Chords raised inline over their syllables, as Polish and Czech songbooks set them: the columns and the glued-chord loop.
       fun page(chords: Int) = "<style>.line { display: block; padding-top: 1.2em; } .up { position: relative; top: -1.2em; }</style>" +
           "<div><span class=\"line\">" + (0 until chords).joinToString("") { "<span class=\"up\">C</span>la " } + "</span></div>"
       assertTakesTimeInProportion(wholeSize = 2_048, inputOf = ::page) { snapshotTextOf(it) }
   }

   @Test
   fun `a long row of chords set in two elements each is read in time in proportion to their number`() {
       // The third test's boxes drawn apart, each name in two elements: wholeChord's walk and isChordRun.
       fun page(chords: Int) = "<style>.intro .chord { display: inline-block; margin-right: 1em; }</style><div class=\"intro\">" +
           (0 until chords).joinToString("") { "<span class=\"chord\"><b>G</b><i>7</i></span>" } + "</div><div>Hello world</div>"
       assertTakesTimeInProportion(wholeSize = 2_048, inputOf = ::page) { snapshotTextOf(it) }
   }
   ```

   First confirm on the unchanged script that the first page is read as a chord row over `la la …` (assert a short
   input's text once, as `ChordSheetChordPlacementTest`'s timing test does) and that each test **fails** there; then that
   both pass after the fix. Probed (best of several runs, headless Chrome, a laptop): unchanged, the first page takes a
   ratio of about 700 at 2,048 against 32 and the second about 720; after steps 1–5 about 270 and 80. The first page
   still grows faster than linearly after every step (about 4× from 512 to 1,024 chords), so its margin under 512 is
   less than two: time its steps as below, and if the leftover is another write inside a loop of layout reads (the
   inline chords' sentinel and lift loop is the likely one), batch it as step 5 does; otherwise keep its timing test
   only if it passes ten local runs in a row. 4,096 chords read faster than 2,048 in that probe (the line takes another
   path), so do not size it past 2,048. Size `wholeSize` so that the fixed script reads the whole input in about a second in headless
   Chrome (2,048 is the starting point; keep it a multiple of 64). If a fixed test still fails, find which step grows
   (time each with `performance.now()` in a scratch copy): a step this plan does not name is a finding for the report,
   fixed here only if it is as small as these; otherwise keep the behaviour test, drop that timing test, and give both
   measurements in the report. Never a fixed time bound.

3. **The copies.** After editing both files, compare the whole function:
   `diff <(sed -n '/^(() => {/,/^\$PAGE_DRAWN/p' data/source/remote/implementation/src/commonMain/kotlin/com/pandulapeter/campfire/data/source/remote/implementation/page/PageSnapshotScript.kt | sed 1d) <(sed -n '/^function readPage/,$p' app/ios/iosApp/ShareExtension/PageText.js | sed 1d) | head -12`
   prints, today and after the change alike, only the two `return` lines (`JSON.stringify(…)` and `location.href`
   against a plain object and `document.location.href`) and then the start of the constants `PageText.js` writes in
   (`$PAGE_LINE_MARKS_SCRIPT` against `function marksOf`). Any other hunk is a copy out of step. The segmenter, the
   counts, the ancestry sets, and the running column all sit in this range; the narrower `columnOf`…`decodeReferences`
   range holds only `clustersOf` and `clusterWidth`. A `const` the hoisted functions read must be declared at the top of
   `readPage` (and of the arrow function), before any call; nothing runs `PageText.js` in a test, so a temporal dead
   zone error there would show only in Safari's share sheet. `PageText.js` is a bundled resource of the share extension, so no build checks it; run
   `./gradlew :data:source:remote:implementation:wasmJsBrowserTest :data:source:remote:implementation:desktopTest`.
