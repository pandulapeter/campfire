<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :presentation:foundation — desktopMain

- Links go through `java.awt.Desktop`, falling back to `open`, `rundll32`, or `xdg-open` where AWT has no desktop or
  `browse` fails. On macOS and Windows anything but a web page (the microphone and sound settings pages) always uses the
  system command, since `browse` hands every address to the default browser. The same opener is the
  `DesktopSystemBrowser` the sync authorizer uses. The Microsoft Store build and the macOS build alone open a store
  listing in the store's app, never trusting the scheme blindly: on Windows its registration is asked first, and a
  launch still pending after the bound (Windows' "Pick an app" dialog) opens the https page as well.
- File picker: a name typed without extension gets the offered one back, unless a file already has that name.
