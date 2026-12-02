<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: releasing Slovak, Ukrainian, and Dutch

**Status:** the app, the store listings, and the website are translated (on `main`, and the website's `main`, not yet
pushed). What is left is the owner's: the steps no script can do, around the release that ships the three languages.

| Language | Code | Title (Play, App Store, Partner Center) | Store codes (Play, App Store Connect, Partner Center) |
|---|---|---|---|
| Slovak | `sk` | Campfire: Spevník a akordy | `sk`, `sk`, `sk` |
| Ukrainian | `uk` | Campfire: Пісенник і акорди | `uk`, `uk`, `uk` |
| Dutch | `nl` | Campfire: Songboek & Akkoorden | `nl-NL`, `nl-NL`, `nl` |

## Before the release

1. **Push the website** (`git push` in the `CampfireWebsite` repository; it holds the Slovak, Ukrainian, and Dutch
   pages, the Cyrillic font cuts, and the corrected Settings → Library → Shared links path). It has to be live first:
   App Store Connect takes each localization's privacy policy, support, and marketing URL from the website's page in
   that language only where it answers (else the English one), and the release's website screenshots skip a language
   the site lacks.
2. **Reserve the three titles in Partner Center** (the app's Product management → Manage app names): the release
   writes a Microsoft listing's title only once it is reserved.
3. **Check the titles are free** as App Store names and Play titles: a name another app holds fails the Apple run
   before it submits.
4. **Have a native speaker look over each language** where the translators were unsure:
   - Slovak: the informal "ty"; the note names (Cis, Eis, "bé"); the Continuous layout "Plynulé"; Tooltips "Popisky".
   - Ukrainian: Settings «Параметри» and Preferences «Налаштування» (swapped so Settings fits the navigation bar);
     Tools «Засоби»; the dock «Панель»; Continuous «Суцільний»; the Japanese scale names in Cyrillic; the iOS setting
     named in the paste message («Вставлення з інших програм»).
   - Dutch: "nummer" for a song and "Songboek" in the title; "Tools" and "Tuner" kept in English; chord shapes
     "grepen"; As written "Origineel" (the longer form did not fit); the coined scale names.
   - The store descriptions trimmed to stay under 4,000 characters (English, Czech, German, Spanish, French,
     Hungarian, Italian, Polish, Romanian, and Slovak): a few words each, worth a glance in each language.

## The release description

5. Keep `<!-- screenshots: true -->` (a new language turns it on; Partner Center takes no listing without screenshots,
   and the release stops on `screenshots: false` or a store's `listings: false`).
6. Check the `whats-new sk`, `whats-new uk`, and `whats-new nl` blocks are there (prepare-release writes them).
7. To hold the Apple builds back and submit everything together, add:

   ```
   <!-- app-store submit: false -->
   <!-- mac-app-store submit: false -->
   ```

   The versions are then prepared in App Store Connect (build, What's New, listing text, screenshots) and left
   unsubmitted. `<!-- play-store submit: false -->` leaves Play a draft too. The Microsoft Store has no such switch: it
   is always submitted, its new listings with it.

## After the release, by hand

8. **Play Console**: the Chromebook screenshots of `sk`, `uk`, and `nl` (the screenshots artifact's `store/` folder;
   Play's API has no type for them).
9. **App Store Connect**: the product page header and the search results image of each of the three languages (not in
   its API), then check each new localization (name, subtitle, the `/sk/`, `/uk/`, and `/nl/` privacy policy,
   support, and marketing URLs, screenshots), and submit the iOS and the macOS version (each its own submission) if
   they were held back.
10. **Play and Partner Center**: look over each new listing's title, text, and images.
11. **Answer** whatever App Review or Partner Center certification asks.

Once the release is out and every step is done, this plan and its roadmap line are deleted.
