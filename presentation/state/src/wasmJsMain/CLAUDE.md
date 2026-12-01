<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :presentation:state — wasmJsMain

## Addresses and history (`ui/navigation`)

- The browser's history is the app's back stack. A dialog, sheet, or menu, the reorder mode, the selection mode, and the
  onboarding each get an entry repeating the address under it; the unsaved changes question gets none (it answers a
  Back). An address naming nothing in the library opens the home screen, resolved behind the launch screen.
- The app decides, the history follows (`pushState`, `replaceState` for settings tabs, setlist paging, and a renamed
  file, or `history.go`). Each entry is stamped with its depth, which is how `popstate` tells where the browser went.
- A `popstate` to a shallower entry is dispatched through a `DirectNavigationEventInput`, like Escape, so modals and the
  unsaved changes question answer first; the history is then reconciled. A Forward to a dialog entry is refused. A
  multi-entry Back is taken one step at a time, two frames apart.
- **Chrome skips entries added without a user gesture**, so:
  - entries just left are gone forward to, never pushed again;
  - a non-General settings tab sits on top of an existing `settings/general` entry (`isSettingsBackToHome`);
  - a deep link's songs entry is skipped by Back until the user touches the page (unavoidable).
- Forward restores the `NavigationState` recorded for the entry, trimmed to what the library still holds and never
  reopening a finished, skipped, or closed onboarding; an address is only used if it is exactly as deep as the entry
  once rooted on the home screen the switches leave (`BrowserRoutes.resolveForward`).
- Read only mode allows no editor: `song/{song}/edit` opens the song (address rewritten), and Forward stops at it.
- The page starts at depth zero however deep it was loaded; earlier entries belong to a gone document and reload the
  app. The launch address goes to `LaunchState.navigateOnLaunch` on first composition, so the launch screen waits.
