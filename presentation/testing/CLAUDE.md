<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :presentation:testing

What the tests of several `:presentation` modules share: stand-ins for use cases and fixtures, each in the package of
what it stands in for. Every `:presentation` module's `commonTest` depends on it (`campfire-presentation`); no main
source set does. A helper used by one module's tests stays in that module's test sources.
