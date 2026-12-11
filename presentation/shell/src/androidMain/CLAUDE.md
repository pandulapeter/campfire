<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# :presentation:shell — androidMain

- `SystemKeyboardShortcutsEffect` hands the activity the shortcuts for Meta + / as `KeyboardShortcutGroup`s, in the
  app's language, whenever they or the features they depend on change.
- **Pictures picked for a view model that is gone** (process death, or any Activity destroyed outside a configuration
  change, which clears it: "Don't keep activities" on every trip to the picker) have launchers of their own and never
  join the import: `OrphanedPicturesEffect` puts them into the editor where it tops the restored back stack (its Image
  button is the picture picker there), or into the missing picture whose Add image picked them, which the view model's
  saved state names while its picker is up (`PendingMissingImagePick`), if the song on top still names it; else lets
  them go with a log line.
- **An attachment picked so** is read at once (its grant ends with the Activity) and, once the saved sheet's
  restoration has settled (`SavedDialogRestorer.isSettled`), `OrphanedAttachmentsEffect` adds it to the reopened
  Attachments sheet, else to the editor on top; anywhere else, and in read only mode, it is let go with a message asking
  for it again.
- **Drops** (from another app in split screen, a desktop window, or the taskbar): URIs are read under
  `requestDragAndDropPermissions`, asked while the drop is answered and released after the read; text items are a pasted
  song. A drag's description can't tell a text file from a text, so a `text/plain`-only drag starts only where
  `isNewSongDropAvailable`.
