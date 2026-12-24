/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
// The one owner of iOS's audio session, which the metronome's and the tuner's iOS source sets share. Its rules are common
// code, so that every platform's run tests them; nothing but iosMain calls them.
plugins {
    id("campfire-library")
    id("campfire-koin")
}
