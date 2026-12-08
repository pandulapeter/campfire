/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.screenshots

import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.di.disconnectedSyncDefinitions
import com.pandulapeter.campfire.di.disconnectedSyncDefinitionsOffering
import com.pandulapeter.campfire.di.offlineCoverArtDefinitions
import com.pandulapeter.campfire.di.offlineDefinitions

/** What the UI tests start the app with on top of `Fakes.kt`'s, in place of what would reach outside. */
internal val testFakes = offlineCoverArtDefinitions

/**
 * Sync as a device that never connected sees it, for the tests of what is offered before connecting, in place of
 * `Fakes.kt`'s connected account. Connecting opens no browser and connects nothing, so the invitation stays.
 */
internal val disconnectedSyncFakes = disconnectedSyncDefinitions

/** Every service a build can offer, in its order, for a test of the choice between them. */
internal val bothSyncProviders = listOf(SyncProviderId.DROPBOX, SyncProviderId.GOOGLE_DRIVE)

/** [disconnectedSyncFakes] in a build offering both services. */
internal val disconnectedSyncFakesOfferingBoth = disconnectedSyncDefinitionsOffering(bothSyncProviders)

/**
 * Everything else that would reach outside, for a test that may open any of it: the random walk and the screen tour. Not
 * part of [testFakes], since `runAppTest` lets a test open a song details lookup for real.
 */
internal val offlineFakes = offlineDefinitions
