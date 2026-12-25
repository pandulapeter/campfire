<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Plan: the translations read on the screens they are drawn on

**Status:** in progress. Every language is read on its screens and corrected; a second reading follows the last changes to
the screens. Written against the code on 2026-12-24 (180b08aa95).

The app's strings, the store listings, and the website were corrected in all 15 languages on 2026-12-22, read as text. No
native speaker has read them. What text alone does not show is left: a word right in the dictionary and wrong on its
button, a label cut or wrapped badly, two names for one thing on one screen, and a sentence put together from parts. So
is what was written since: 6.3.0's strings, the listings rewritten on 2026-12-23, and the website's new guides.

## Rules

- **Not a second rewrite.** A string is changed for a mistake one can name: wrong, unclear, inconsistent, cut, or nothing
  a native speaker would say. A matter of taste stays as it is.
- The glossary, form of address, and constraints are the `add-language` skill's, and strings follow the `code-style`
  skill. A term changed is changed everywhere: strings, listings, the share extension, the web loading page, website.
- An English string found unclear or wrong is fixed in every language in the same commit.

## Steps

1. **Render** every screen and dialog in each language at phone width, and at a font scale of 2.0 too, with the offscreen
   renderer (`tools/screenshots`): `ScreenTour` already reaches every dialog. The code for this is temporary and not
   committed. One render at a time on the Mac.
2. **Read**, an agent a language: the renders beside `strings.xml` in English and in the language, then the strings no
   render shows, with the code that uses them. It lists findings with the key, the screen, the fault, and a proposal.
3. **Challenge**: a second agent, briefed as a native-speaking musician, tries to refute every proposal. Only what it
   accepts is changed. The two disagreeing leaves the string alone.
4. **Listings and website**: the same two readers over what changed since 2026-12-22 (`git log` of
   `documentation/store-listings` and of the website's `i18n`), checked against the app's own words. A listing keeps its
   length limits. Website commits land on its own `main`, unpushed.
5. **Render again** the screens that changed, looking for text cut or wrapped. The strings check of the `add-language`
   skill passes for every language. A commit per language.

What a layout does wrong in any language (a label with no room to wrap) is fixed in the layout, not by a shorter word.

Finished when every language has landed: the roadmap entry and this file then go in the last commit, and the report names
the few strings per language most worth a native speaker's look.
