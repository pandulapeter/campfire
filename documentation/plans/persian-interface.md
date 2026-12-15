<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: the app in Persian

**Status:** the groundwork is done: the Arabic script's font (Vazirmatn, in `ScriptFaces.kt`, credited), Persian's
plural rule, and the App Stores' lack of Persian listings (`UNLISTED` in `store_listings.py`). `language.py preflight
fa` passes. What is left is the `add-language` skill's run for **Persian**, with the choices below, in an unattended
CI job or a session.

## Names and choices

| Name | Value |
|---|---|
| Code, English name, enum entry, key suffix | `fa`, `Persian`, `PERSIAN`, `persian` |
| Own name, strings object | `فارسی`, `StringsFa` |
| Direction | `RIGHT_TO_LEFT` |
| Play, Partner Center locales | `fa`, `fa` (`STORE_LOCALES`: `fa`, `fa-IR` and `fa`, `fa-ir`) |
| App Store, Mac App Store | none: no `LOCALES` entry and no listing file |

- **Address:** the polite plural («شما»), which Persian software uses; the familiar «تو» of the other languages reads
  rude.
- **Spelling:** standard written Persian, never colloquial. The zero-width non-joiner where the spelling asks for one
  («می‌شود», «آهنگ‌ها»), Persian «ی» and «ک» (never Arabic «ي» and «ك»), and Persian punctuation («، ؛ ؟» and «»).
- **After a number the noun is singular** («۵ آهنگ»), so most `one` and `other` items read alike. `one` also reads 0,
  so a `one` item always shows its count.
- **Digits stay as the code supplies them**; a digit typed in the text itself is Western too, so one sentence never
  mixes both.
- **Music terms** are the ones Persian musicians use: آکورد (chord), گام (scale and key), کاپو (capo), تمپو (tempo),
  کوک (tuning), تیونر (tuner), مترونوم (metronome), فرت (fret), تبلچر (tab), میزان (time signature). Chord names stay
  Latin.

## Steps, a commit each

1. **The skill's steps 3 to 7**: the wiring, iOS included (`project.pbxproj`, the plists, and the `.lproj` folders are
   text edits; `plutil` is missing on Linux, so check the plists with Python's `plistlib` and the project by its
   counts in `wiring`), the strings, the web loading screen, the Android widgets' texts, and the docs' language lists.
   The app does not build between the wiring and the strings, so they are one commit. `strings fa` has no `ERROR`, and
   `wiring fa Persian` prints `OK`.
2. **The store listings**: `google-play/fa.md`, `microsoft-store/fa.md`, and `screenshot-texts/fa.md`, and the
   language lists in every other file. They are in the same commit as step 1 if a check asks for them there.
3. **Section headings** (the skill's step 9, its first part).
4. **Persian pages' details**, each with its test in `:libs:chord-sheet`:
   - A heading such as «آکورد آهنگ … از …» ("chords of the song … by …") gives the title and the artist, as the Hebrew
     one does (`ChordSheetTitles.kindFirst`).
   - The labels «گام» (key), «ریتم» and «میزان» (meter), «تمپو» (tempo), «ترانه‌سرا» (lyricist), and «آهنگساز»
     (composer), the value often on the next line, and keys named in Persian («لا مینور»).
5. **Look at it**: render the songs list, song details, the editor, and Settings in Persian offscreen at phone width,
   and shorten what is cut off.

In an unattended job without subagents, translate the chunks yourself, one after another, the glossary decided first.

## Left out of the CI run

- **The page corpus** (the skill's step 9, its second part) is done, and the retrain is
  [page-model-persian-retrain.md](page-model-persian-retrain.md): never train, and never touch `lines.py` or
  `LineRules.kt`.
- **The website** (the skill's step 8) is another repository, which a session on the owner's Mac updates before the
  release.
- **The release's checklist** (the skill's step 10) is the owner's.
