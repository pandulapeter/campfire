<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :presentation:music

The music tools every feature shares, drawn on the player's instrument: chord diagrams and their tables (`ui/chords`),
the instrument and tuning pickers (`ui/instrument`, `ui/dialogs/instrument`), scales and their sheet (`ui/scales`,
`ui/dialogs/scales`), the tuner (`ui/tuner`), the metronome's controller and panels (`ui/metronome`), what the scale and
chord sheets play (`ui/phrase`), the Song defaults sheet (`ui/dialogs/songDefaults`), the backing track's arranger and built-in styles (`ui/backing`), and the Preferences
pages (`ui/preferences`), which draw them. The models the preferences hold are state's (`ui/*/model`). Each package's
rules are in its own `CLAUDE.md`.
