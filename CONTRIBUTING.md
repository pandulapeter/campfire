<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Contributing to Campfire

The best way to help is to [open an issue](https://github.com/pandulapeter/campfire/issues). Bug reports, ideas, and
questions are all welcome, and none of them need any code.

## Reporting a bug

Say what you did, what you expected, and what happened instead, along with your platform and the version of the app. A
screenshot helps, and if the problem is with one song or file, so does a short example that shows it.

## Suggesting a feature

Describe the problem you run into while playing rather than only the solution you have in mind. The
[roadmap](documentation/ROADMAP.md) lists what is already planned.

## Sending code

Campfire is mostly a one-person project, and I prefer issues to pull requests. If you would still like to write the code
yourself, **please open an issue first and wait for a reply**. Many product decisions are already settled, and I may
decline a change that doesn't fit them, however well it is made.

Once we have agreed on the change:

- Run `git config core.hooksPath .githooks` once after cloning, so that the project's checks run before each commit.
- Keep the pull request to that one change, and add or update tests for the logic it touches.
- Run `./gradlew desktopTest` before opening it. A fresh clone builds without any keys or accounts.
- Follow the style of the code around yours. The `CLAUDE.md` files explain the architecture and the rules of each area.

I commit straight to `main`, and often, so your branch may fall behind and a failing check may not be your fault. Don't
worry about either: I'll help sort it out, and I may make the final adjustments myself.

Contributions are licensed under the [Mozilla Public License 2.0](LICENSE), like the rest of the project.
