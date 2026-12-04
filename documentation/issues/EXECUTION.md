<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# How to carry these plans out

Take the plans in numeric order. Read the nearest `CLAUDE.md` before changing code; the product rules there are settled, and
behaviour they describe is not a bug.

A **hunt** or a **regression read** has no fix written down. For it, instead of the skill's one commit per plan:

- A finding counts only once a test fails because of it (a unit test, or a UI test in `tools/screenshots`), written before the fix.
  No test, no fix: note it in the report. No speculative hardening, no refactoring, and no change of taste.
- Each finding is one commit with its test. The last commit of the plan removes its file, also where nothing was found.
- A finding that needs a decision from the owner, a device, an account, or iOS is not fixed: list it in the report.
- Report what was read and found solid in a line each, so that nobody reads it again.
- Stop a hunt once two areas in a row give nothing, and go on to the next plan.

A fix that changes a class other code builds on (the preferences, the startup, `FileStorage`) is checked against every caller, and
at a second start of the app as well as the first: the review's own first-run fix broke the second.
