<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :presentation:state

The app's state and what every feature shares of it: the holders the view model builds (`ui/state`: the library,
songs, setlists, the editor session, the import), the back stack (`ui/navigation`), the dialog host and its shared
sheets (`ui/dialogs` and its `sheet`, `forms`, `pickers`, and `labels`), messages, the launch, the font scale,
overrides (`ui/playing`), the section kinds and their picker (`ui/sections`, shared by the editor and the Backing
screen), a song's info and pictures, rendering, sync, sharing, the first run, tab reading, and the music models
the preferences hold (`ui/instrument/model`, `ui/chords/model`, `ui/tuner/model`, `ui/scales/model`). Each package's
rules are in its own `CLAUDE.md`; the text and document imports are `ui/state/importing`'s.

- `PresentationStateModule` (`ui/state/Module.kt`) scans the whole `ui` tree of this module: its definitions (the
  renderer, the use case bundles, `ImportWork`, `PageCropperImpl`) sit in several packages.
- **One module on purpose**: its dialogs, back stack, and holders import each other both ways (the dialog host names
  the destinations, the holders open dialogs, a song's info is a dialog's and a holder's), so splitting it would cut
  cycles rather than make the code easier to read. A package that stops being part of such a cycle may leave.
- A test that drives code of a module above this one (a song view, a feature) sits in that module, in its own package.
