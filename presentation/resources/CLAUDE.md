<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :presentation:resources

The strings of every language, the fonts, the drawables, and the files (`composeResources`, every platform's), with the
`localization` package that reads them in the app's language. One module for all of them, `Res` public
(`com.pandulapeter.campfire.presentation.resources`, the package the web page preloads the fonts by), so translations,
the `add-language` skill, and the string checks see one set; every other `:presentation` module reads it.

- `localization/ApplyLanguagePreference.kt` maps the preference to `AppLocale` (a system code through `:libs:chordpro`'s
  `LanguageCodes`, Android's `iw` being `he`) and sets `currentLanguage` as it is composed, not in an effect, so the
  first frame is already in the language and its direction.
- **The layout direction is the app language's** (`AppLanguage.layoutDirection`), never the system's: `CampfireApp`
  provides `LocalLayoutDirection` once, from `currentLanguage`. The shells provide none.
- The `com.hyperether.localization` plugin's `generateTranslateFile` declares only the resources folder *path* as input,
  so this module's `build.gradle.kts` registers the `strings.xml` files too; without that, new strings render as "???"
  until a clean build. A new `values-xx` folder needs a clean build to regenerate `AppLocale` (the rest: the
  `add-language` skill).
- Plurals go through `pluralTextResource` because the plugin's own selector knows no language's rule
  (`localization/PluralRules.kt` holds CLDR's; every `AppLocale` needs a row, a test says so).
- Counts are grouped by `localization/NumberGrouping.kt`'s table (CLDR's group symbol and minimum grouping digits, Latin
  digits in every language, U+00A0 for every space: JetBrains Mono has no narrow one), never a platform formatter;
  musical and physical values, sizes, and the widgets' countdown stay plain.
- Isolation marks (`TextIsolation.kt`) draw as nothing but are characters, so a text that is written, printed, or typed
  into a field takes the `plain…` variant, and the PDF's text layer drops them.
- A right-to-left language's own strings isolate a number with a Latin unit (`&#x2066;%1$s BPM&#x2069;`), which its line
  would otherwise lay out apart; a test says so for Hebrew.
