<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# Linux, in a Lima VM

The owner's Mac has a Lima VM, `campfire-linux` (Ubuntu 24.04, aarch64, `vz`), usually stopped: `limactl start
campfire-linux`, `limactl shell campfire-linux`, and stop it again when done. A machine without it needs one created
with OpenJDK 21, Xvfb, xdotool, openbox, build-essential, `libwebkit2gtk-4.1-0`, xclip, and ImageMagick installed.

- Get the repository in with a `git bundle` of HEAD cloned to `~/campfire-check` in the VM.
- Run `./gradlew :app:desktop:run` under Xvfb and openbox with `XDG_DATA_HOME` pointed at a scratch folder; put links
  on the clipboard with xclip and press Ctrl+V on the songs list; take screenshots with ImageMagick's `import`.
- The web view helper needs no WebKitGTK development headers (it is loaded with `dlopen`), only the runtime.
- It covers WebKitGTK 4.1 on arm64 only, with no real XDG desktop session.
