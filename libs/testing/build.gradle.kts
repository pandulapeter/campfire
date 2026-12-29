/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
// What the tests of modules in every layer share: the comparisons of a run's time against another run in the same test, and
// the difficult names and texts.
// Never a dependency of main code; it depends on the standard library alone.
plugins {
    id("campfire-library")
}
