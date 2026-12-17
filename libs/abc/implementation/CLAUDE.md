<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :libs:abc:implementation

abc2svg (Jean-François Moine, LGPL-3.0-or-later) run in an embedded JavaScript engine.

### The script

- `src/jvmSharedMain/resources/abc2svg/`: `abc2svg-1.js`, every module that changes how a tune is drawn (not the
  page modules), and the playback generator alone (`sndgen-1.js`, from `util/sndgen.js`: never `snd-1.js`, whose
  players and note follower assign a global at load), **bundled unmodified**, built from the v1.23.7 tag of the author's repository
  (https://chiselapp.com/user/moinejf/repository/abc2svg; npm and the GitHub mirror are stale) by
  `python3 -I tools/abc2svg/update.py <tag>`, which also regenerates the music glyphs from the tag's font. An update
  then changes the version in `documentation/THIRD_PARTY_SOFTWARE.md` and `abc2svg_notice.txt` by hand.
- **Never bundle or adapt its GPL command line helpers** (cmdline.js, tosvg.js, tohtml.js): `campfire-abc-host.js` is
  our own shim over the core API, evaluated before abc2svg; modules are loaded only by abc2svg's own names.
- **A tune is untrusted** (shared links, imports, pastes): the host replaces each `Abc` instance's `do_begin_end` so a
  `%%beginjs` block, which abc2svg would `eval`, is ignored. On the web that script would run in the page, beside OPFS
  and the sync token. A tune over `MAX_TUNE_LENGTH` characters or `MAX_TUNE_VOICES` voices is never rendered, and a
  rendering of more than `MAX_SYSTEMS` systems is dropped: memory grows with the text, time with the voices times the
  systems, and iOS and the web have no memory limit.
- **A tune abc2svg would never finish is refused in the host**, where abc2svg itself reaches what it cannot finish,
  never by reading the text as abc2svg does (quotes, decorations, fields, blocks, and macros read differently are each
  a tune that hangs the app). The wrapper of each instance's `new_note` refuses a length divided by zero or over
  `CAMPFIRE_MAX_NOTE_LENGTH` units (`C/0`, `C4294967296`; its 32-bit halving loop never ends); every one is reported
  where it stands, and nothing is drawn or heard. The wrapper of `voice_adj` refuses a voice whose symbols loop back
  (an inline key, then a `%%transpose` ending the voice), before abc2svg walks them. Where no hook comes first, the
  host may read the text only generously, refusing more than abc2svg would run: any line naming `%%select`, `%%tune`,
  `%%voice`, `%%chordnames`, or `%%jazzchord` with a regular expression quantifier after it (abc2svg runs their words
  as patterns, which can backtrack for ever). The bundle is never patched for any of this, being bundled unmodified.
- **Every other render is given up after `AbcScriptEngine.TIME_LIMIT_MILLIS`** (a spacer wider than the line behind a
  grace note loops in abc2svg's line breaking, depending on the width, scale, and key), failing as a refusal does, and
  a source given up twice is then refused at once (`AbcEndlessSources`); once may be a slow device's engine starting. Each engine is usable for the next
  tune: QuickJS interrupts and restarts, the web terminates its worker, iOS abandons its thread and context (nothing
  stops JavaScriptCore) and starts new ones. A hook in the host still comes first where it can say where the tune stops.
- The host returns abc2svg's messages after the systems, with the line and column it passes to `errmsg`
  (`AbcMessages.kt` takes the format lines off); an unknown decoration, which it names without a position, is placed on
  every one written. The tune's U+0000 to U+0002, the output's separators, are blanked first, so positions hold.
- `AbcRendererImpl`'s format lines set chord symbols, annotations, and lyrics at the page's text size (16 units;
  abc2svg's 12 and 13 read as small print beside the lyrics), and measure lyrics as sans-serif regular at
  `LYRICS_ROOM` times their size (abc2svg's bold serif ran Inter's words together; regular sans-serif at their own size
  still let long syllables touch). `%%transpose` moves notes, key signatures, and chord symbols; the app renames the
  chords afterwards. **The tune's own page geometry, overall scale, and those three fonts are made comments**
  (`PageFormat.kt`; `%%` or `I:` becomes `% `, so positions hold): an export's `%%pagewidth 21.59cm` and `%%scale 0.83`
  engraved it for a sheet of paper, then shrunk to the column at half a hand-written tune's size, and its own lyrics font
  dropped the lyrics' class. A voice's own scale is relative to the score and kept.
- A tune with a voice in the tab clef (`V:… tab` or `clef=tab`, how notation programs export a guitar's or a bass's
  tablature) also gets `%%strtab`: only that line loads abc2svg's string tablature module, without which the voice is
  engraved as a bass-clef staff of notes with string numbers over them. Its chord symbols get `%%cstabfont` with the
  chord class, at the size that the module's 1.6 times scale draws as the page's chords (it gives them neither).
- **A tab is fretted for the reader in the host** (`AbcTablature`, a `%campfire-tablature` JSON comment in the header):
  the module works frets out from pitches in its `set_stems` hook, and the host's wrapper, installed before abc2svg
  installs the module's, runs in between. It adds the score's transposition (`tr_sco`; abc2svg's `%%transpose` moves only
  what is drawn), counts the voice's own `capo=` once (the module adds it twice), takes the reader's strings where every
  note fits on them by some whole octaves, else the voice's own, and drops a note's string (`!3s!`) where it no longer
  fits. **Only strings of the voice's number**: the staff's lines are drawn before the hook runs. The TAB clef glyphs
  (`tab4` to `tab6`, which seven and eight strings share) are replaced by the strings' names where the staves sharing one
  agree, and deleted before every rendering, since abc2svg keeps them. abc2svg sets a tab's tuplet number on its strings,
  among the frets: the hook leaves it out over a staff with no stems (no rhythm to count) and puts it above one with.
- A percussion map as notation programs export it (`I:percmap ^g g 42 x`, xml2abc's note, shown step, MIDI drum, and
  head) is rewritten into abc2svg's (`I:percmap ^g 42 x`, `I:` or `%%` kept) before rendering (`PercussionMaps.kt`):
  abc2svg reads the third word as the head, names no glyph by it, and draws the notes headless. Its `normal` head is
  dropped, being abc2svg's unnamed default.

### Performing a tune

- `AbcRenderer.perform` runs through the same `campfireRender` call as a rendering, told apart by its first line
  (`%campfire-perform`), so no engine needed a second entry point. The host reads the tune with no `img_out` (nothing
  drawn), empties its tempo symbols (every time is then a position, never seconds), and runs `ToAudio().add` and
  `abc2svg.play_next` at once: a `tgen` past any tune, and `setTimeout`, the walk's only report of a note or rest heard
  (`onnote`), replaced while the synchronous walk runs and put back after it (on the web it is the page's). A tune is
  cut off past `CAMPFIRE_MAX_EVENTS`; `%%MIDI`, `%%playbeats`, chords, and drums are never read (an empty format).
- The bars heard are worked out in Kotlin (`heardBarsOf`): a jump changes the distance between when a symbol is heard
  and where it is written, so each stretch maps the written bar lines into heard time.

### Engines (`AbcScriptEngine`)

- Android and desktop: `io.github.dokar3:quickjs-kt`, one engine for the process on a daemon thread of its own (a
  QuickJS context is used by one thread at a time), started by the first render or by the app's warm-up. It runs under
  a memory limit and the time limit, and is restarted after any failed render (a context that ran out of
  memory fails every later evaluation, or answers `null`), never after a cancellation, which quickjs-kt turns into an
  interruption. Preferred to Rhino for being several times faster, warm and cold.
- **Rhino is the tested fallback** should quickjs-kt stall: `org.mozilla:rhino` 1.9.x (MPL-2.0, its NOTICE adds
  BSD-3; pin 1.9, as 2.0 will likely need Java 17 and break the embedding API), language version ES6 or later (abc2svg
  uses optional chaining), interpreted on Android, compiled on the desktop only with jdk.dynalink in the jlink set. R8
  needs `-dontwarn java.beans.**`, `jdk.dynalink.**`, `javax.lang.model.**` and the names and constructors of
  `org.mozilla.javascript.**` kept, or it crashes at start. A `Context` is bound to its thread; compile the script once.
- iOS: the system's JavaScriptCore, one context on a thread of its own (a context's virtual machine locks itself to
  one thread). Web: a dedicated worker, made from a `blob:` address of text the binary holds, so the offline copy needs
  no file for it; never the page's own thread, which a tune that never finishes would freeze. Both are handed the tune and the modules as values,
  never Kotlin functions; the web catches every script error on the script's side, since one thrown into Kotlin/Wasm is
  no `Exception`. Neither has resources, so the build generates the scripts' text as Kotlin from the very files in
  `jvmSharedMain/resources`.
- The tests run the real engine of each platform (desktopTest, iosSimulatorArm64Test, wasmJsBrowserTest), all in CI.
