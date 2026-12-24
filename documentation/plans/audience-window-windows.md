<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# The audience's window on Windows

The window beside the app's that shows a song to an audience was tried with real windows on a Mac, and CI tests it on
Linux under Xvfb. On Windows it has never been run. This is for a session on a Windows machine, best with two monitors of
different scaling. Read `presentation/feature-audience/CLAUDE.md` and `app/desktop/CLAUDE.md` first; the code is
`AudienceWindow.kt`, `WindowSwitching.kt`, and `AudienceScreens.kt` in `app/desktop`.

## What differs from the Mac

- Filling a screen is not the system's full screen but a frameless window as large as the screen (`CoveredScreen`), since
  AWT's exclusive one throws when its monitor is unplugged. Entering and leaving it replaces the window with another.
- Alt+Tab and the taskbar list windows, not apps, so the app adds no key of its own. The way back in the app is the
  audience pill's "Bring to front" and picking the same target again (`ComposeWindow.raise`).
- Every key pressed over the audience's window is handed to the app's (`PassKeysToApp`). Only Escape, and on macOS Cmd+W
  and Cmd+`, are kept.

## To find out, the likeliest faults first

Each is a suspicion from reading the code, not an observed fault.

1. **Alt+F4 over the audience's window** closes it, and never the app: the key is handed to the app's window, which may be
   the one Windows then closes. Cmd+W is kept for this on the Mac; Alt+F4 is not.
2. **Alt itself**: Alt+Tab away from the audience's window hands the app an Alt pressed whose release it may never hear.
   The next key must not be read as Alt + that key, nor a tap of Alt open a window menu that takes the keys from a pedal.
3. **Alt+Tab and the taskbar** list both windows, each by its own title, in both of the audience's forms, and reach the one
   filling a screen from another program in front. The taskbar stays behind that window while the app, or another program
   on the other monitor, has the focus.
4. **"Bring to front"** raises the window from behind others and out of the taskbar, rather than only flashing its button.
5. **Win+D, Win+M, and Win+Shift+arrow** on a filled screen: the window is put back over its screen every second
   (`CoveredScreen`), which must not fight a minimize nor a move the user asked for.
6. **Monitors of different scaling**: the window covers all of the picked one, with no strip left, does not flicker as the
   check each second compares its bounds, and has a sensible size once it leaves the filled screen.
7. **The monitor unplugged, or its resolution changed**, while it is filled: the presentation ends with its message, or
   the window follows.

## How

- Extend `AudienceWindowTest` (`:app:desktop:audienceWindowTest`, which opens real windows and takes the focus) wherever a
  fault can be shown by it. Then see whether it runs in `test-windows` in `.github/workflows/tests.yml`, whose hosted
  runners have a desktop, so that this does not depend on somebody trying it by hand.
- Isolate the library with `APPDATA` and `LOCALAPPDATA`, not `user.home`: the `platform-verification` skill's
  `desktop.md`.
- Fix what is found where its cause is, and keep the rule that the window is the system's to manage: never kept on top,
  never made unable to take the focus.

Done when each of the seven is seen to work or fixed; then this file and its roadmap entry go.
