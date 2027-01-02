<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# :presentation — ui/theme

Independent preferences: `themeColor` (palette), `accentColor` (second accent), `backgroundWarmth` (sepia), and `uiMode` (light/dark half).

## Sepia (`BackgroundWarmth.kt`)

- One transform of every palette (how, in the file's KDocs). **No warmth step changes any WCAG contrast** of the scheme,
  second accent included (tested pair by pair): out-of-gamut colors lose chroma, never lightness.
- `mapColors` must name every `ColorScheme` role: a `desktopTest` finds roles by reflection, so a role a Material update
  adds fails the build until handled.

## Theme changes

- A change cross fades every role from what is on screen with one progress value (interruptions continue from what's
  visible), stepped in `THEME_FADE_STEPS` rather than per frame: the scheme and the second accent are static composition
  locals, so every value recomposes the whole app.
- The first change of a launch (correcting the system's guess once preferences arrive) **snaps**: the launch screen
  covers the app, and a fade would recompose everything every frame of startup. Only the launch screen's background and
  mark fade (`LaunchScreenColors`, read while drawing), and those snap too under `isStartupScreenHeldUntilAppReady`.
- Schemes are constants, so "no change" is an identity check (the warmed pair is remembered to keep it so).
  `CampfireTheme` tells its content whether its scheme is final from the schemes, not the animation (not started yet in
  the frame preferences arrive); this keeps the launch screen up until colors settle.

## Palettes

- `themeColorOptions()` is the one ordered list read by both the color choice and `colorSchemePair()`; a color the
  device can't honor is left out of it.
- The default palette: purple primary tinting every neutral, orange as tertiary and **second accent**. Material has no
  role for it, so `ColorSchemePair` carries `lightSecondAccent` / `darkSecondAccent` (the primary in every other
  palette until `accentColor` names one), provided as `LocalSecondAccentColor`, faded on the same progress. It draws what is played (chords, a row's
  key, the app bar's key chip) and the titles of sections (the lists' sticky `SectionHeader`s, `SettingsSectionTitle`),
  so that a picked accent shows on the settings screen at once; every control uses the primary.
- **Campfire and System take no accent of the user's**: one is the app's look, the other the wallpaper's, so the choice is not shown. Beside every
  other color any accent can be picked, close hues included: every pair is legible (tested), and at worst looks like one
  color. A fixed set, never a free color picker, is what keeps that true. The app icon follows `themeColor` alone.
- One gradient in the interface, the app's own disc (and ring) in the color choice; everything else is flat. The
  onboarding shows a picked accent on a song line's chords, never by recoloring its mark.
- `MaterialColorSchemes.kt`: seeds run through Material's tonal spot mapping and pasted in; a new color is a seed.
- Dynamic color is Android 12+ only (no "System" swatch elsewhere). From Android 14 it reads role colors, which Samsung
  leaves at the framework's blue while recoloring the palette; where the role primary is far from the palette's tone 40,
  the actual maps the palettes itself.

## Interface scale

`ProvideInterfaceScale` scales `LocalDensity` by 0.85 where `isDesktopPlatform` (so the web follows its input, not its
platform), 1 on touch. Not a setting. Window size classes follow it; song text size multiplies on top; the launch screen
is excluded (it hands over from platform startup screens at their size); the desktop window minimum accounts for it.
The window's size is read through `interfaceWindowSize` or `sizeIn` (`ui/components/WindowSize.kt`), never
`containerDpSize`, whose dp are the platform's, but for the song dock's side panel in pages (`SongDockState`).

## Icons

Directional icons carry `android:autoMirrored` (Compose honors it on every platform) exactly where Material mirrors its
own counterpart (its AutoMirrored icons), so the tag, checklist, and playlist remove icons stay as drawn.

## Fonts

**Bundled on every platform**: Inter for the interface, JetBrains Mono (no-ligatures) for tabs and the editor, so a song
looks and breaks the same on a phone, a computer, and paper. Subset to Latin, Greek, and Cyrillic; Inter's ♭ ♮ ♯,
JetBrains Mono's ♮, and both's ⌘ are drawn in by `tools/fonts/symbols.py`, and Hebrew (Noto Sans Hebrew) and Arabic
(Vazirmatn, made for Persian) merged in, in each file's own weight, by `tools/fonts/script_faces.py`; both are rerun, in
that order, on any new subset. Anything else falls back to system fonts (on the web Skia's Roboto, then fonts Compose
downloads from Google), so a string uses no visible character the bundled files lack; a new one is drawn in there.

- **A script is merged in, never bundled beside**: Skia asks the platform's fonts before any registered face, so a file
  of its own is drawn only where the system has none. Another script is a row of `SCRIPTS`, a run, and its license
  credited.
- **The files keep Inter's and JetBrains Mono's line metrics**: a script's own would make every Latin line taller.
- The type scale is read before the first frame except on the web, whose actual returns null until all three weights are
  fetched, and after five seconds falls back to Material's, since a failed fetch is never reported. **The app lays out no
  text until then** (`areFontsIn`): no line is laid out twice, and no ♭ is asked of Google.
- `LocalMonospaceFontFamily` is provided by the theme so the web fetches it at launch.
- `app/web`'s `index.html` preloads them **by their path in the distribution**: renaming one means renaming it there.

- **The web registers both fonts as each other's fallback at launch** (`ProvideFallbackFonts`), since Compose asks Google
  for whatever no registered font has. **One resolver, the window's, draws the whole
  app**: Compose registers what it downloads there alone, and text of another would ask for it without end. Widths and
  layouts kept by a component are keyed on `LocalFallbackFontGeneration`, which a download moves.

## The app icon

- Follows the theme color wherever the platform allows: Android launcher (`activity-alias` per color), iOS alternate
  icon, web favicon, a running Linux app's window icon. Not Windows (the Store package draws the taskbar) or the Mac
  Dock (a runtime icon is flat, without the system's clear, tinted, or dark styles). `isAppIconThemed` turns it off.
- Every packaged icon is the diagonal gradient of the app's purple and orange. Android's launcher and Play icons are
  drawn as they are; every other is the hand-drawn orange one in `tools/icons/sources`, recolored by
  `tools/icons/generate_theme_icons.py` (outputs committed).
