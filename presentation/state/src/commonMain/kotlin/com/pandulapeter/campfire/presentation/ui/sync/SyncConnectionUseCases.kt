/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.sync

import com.pandulapeter.campfire.domain.api.sync.CancelSyncConnectionUseCase
import com.pandulapeter.campfire.domain.api.sync.ConnectSyncProviderUseCase
import com.pandulapeter.campfire.domain.api.sync.DisconnectSyncProviderUseCase
import com.pandulapeter.campfire.domain.api.sync.DismissLibraryMovedNoticeUseCase
import com.pandulapeter.campfire.domain.api.sync.ForgetSyncConnectionUseCase
import com.pandulapeter.campfire.domain.api.sync.RestoreSyncUseCase
import org.koin.core.annotation.Factory

/**
 * The use cases [SyncController] makes, restores, and ends the connection with, and keeps it despite another device's
 * move, which the view model passes on as one.
 */
@Factory
class SyncConnectionUseCases(
    internal val connectSyncProvider: ConnectSyncProviderUseCase,
    internal val disconnectSyncProvider: DisconnectSyncProviderUseCase,
    internal val cancelSyncConnection: CancelSyncConnectionUseCase,
    internal val forgetSyncConnection: ForgetSyncConnectionUseCase,
    internal val restoreSync: RestoreSyncUseCase,
    internal val dismissLibraryMovedNotice: DismissLibraryMovedNoticeUseCase,
)
