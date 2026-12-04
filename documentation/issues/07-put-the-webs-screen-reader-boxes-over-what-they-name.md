<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Put the web's screen reader boxes over what they name

**Kind:** accessibility  ·  **Severity:** medium  ·  **Platforms:** web on a computer

## Problem
`ProvideInterfaceScale.kt` draws the interface at 0.85 of the density with `LocalDensity provides Density(density = density.density * interfaceScale, …)`.
Compose's accessibility mirror divides a node's pixels by the node's own density rather than the canvas's, so every box a screen reader or a switch
lands on is displaced and too large, more so towards the bottom right.

## Fix
Scale the mirror back by the interface scale in its shadow root where that scale applies (a `transform: scale(0.85)` with its origin at the top left on
`#cmp_a11y_root > div`), read from the one constant rather than repeated. Build the web app and check the boxes of a few buttons against what is
drawn in headless Chrome, which the runner has. Drop this plan if they cannot be made to agree.
