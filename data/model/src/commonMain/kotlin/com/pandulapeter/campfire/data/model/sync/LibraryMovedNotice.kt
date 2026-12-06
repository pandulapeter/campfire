/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.sync

/**
 * A note another device left in the cloud folder as it disconnected to move the library to another service, so that
 * this device, still syncing with the old folder, says so instead of drifting apart from it unnoticed.
 *
 * @param id Random, new for every move: what dismissing the notice remembers, so that a later move shows again.
 * @param movedAt Milliseconds since the epoch on the moving device's clock, for showing the day only. Nothing is decided
 *   by it, since devices' clocks disagree.
 */
data class LibraryMovedNotice(
    val id: String,
    val movedAt: Long,
)
