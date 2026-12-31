<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Campfire, for coding agents

The project's instructions are its `CLAUDE.md` files, whichever agent you are. Claude Code loads them, and what they lead
to, by itself; any other agent does it by hand:

1. **Before the first edit**, run `git config core.hooksPath .githooks`, then read `CLAUDE.md` whole, the
   `.claude/working-style.md` it imports, and `CONTRIBUTING.md`, which goes before both unless the user is the owner.
2. **Before changing code in a folder**, read every `CLAUDE.md` from that folder up to the root.
3. **A skill is a file to read and follow**: `.claude/skills/<name>/SKILL.md`. Read `code-style` before writing any
   source; the first lines of the others say when they apply. `commit-messages` is for the owner's
   own sessions; `CONTRIBUTING.md` suggests a style to everyone else.
4. **Before each commit**, stage your files by name and run `.githooks/verify`. It takes minutes, so allow it the time.
   Fix what it or a git hook refuses, never pass `--no-verify`.
