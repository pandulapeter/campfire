/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation.connection

/**
 * What [SyncConnectionManager.restore] found: whether a connection is restored, and whether the last run is one the user
 * stopped in this process, which the caller leaves stopped. The repository answers it as its own `RestoreResult`.
 */
internal data class RestoredConnection(
    val isConnected: Boolean,
    val wasInterrupted: Boolean,
)
