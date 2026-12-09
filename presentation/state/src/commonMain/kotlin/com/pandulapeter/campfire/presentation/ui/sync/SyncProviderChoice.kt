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

import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.settings_sync_connect_dropbox
import com.pandulapeter.campfire.presentation.resources.settings_sync_connect_google_drive
import com.pandulapeter.campfire.presentation.resources.settings_sync_connected_as
import com.pandulapeter.campfire.presentation.resources.settings_sync_connected_as_google_drive
import com.pandulapeter.campfire.presentation.resources.settings_sync_disconnect_confirmation
import com.pandulapeter.campfire.presentation.resources.settings_sync_disconnect_confirmation_failed
import com.pandulapeter.campfire.presentation.resources.settings_sync_disconnect_confirmation_failed_google_drive
import com.pandulapeter.campfire.presentation.resources.settings_sync_disconnect_confirmation_google_drive
import org.jetbrains.compose.resources.StringResource

/**
 * The one of a sentence's twins that names [provider]. Most languages inflect a service's name inside a sentence (Polish
 * "na Dysku Google"), so each service has a sentence of its own rather than a `%1$s`. Dropbox's is every other
 * provider's too, null included: a build knows no third, and a test's stand-in reads as the one the build always had.
 */
fun providerString(
    provider: SyncProviderId?,
    dropbox: StringResource,
    googleDrive: StringResource,
) = if (provider == SyncProviderId.GOOGLE_DRIVE) googleDrive else dropbox

/**
 * The sentence for what is offered before any service is picked: the one naming both where the build offers two, so that
 * nothing says or implies one of them is the way, else the twin naming the build's one.
 */
fun offeredProvidersString(
    providers: List<SyncProviderId>,
    dropbox: StringResource,
    googleDrive: StringResource,
    any: StringResource,
) = if (providers.size > 1) any else providerString(providers.firstOrNull(), dropbox, googleDrive)

/** "Connect Dropbox", "Connect Google Drive": the service's name in full, as Google's branding rules want it. */
val SyncProviderId.connectLabel get() = providerString(this, Res.string.settings_sync_connect_dropbox, Res.string.settings_sync_connect_google_drive)

/** "Connected to Dropbox as …": the account connected, always with its service, whether the build offers one or two. */
val SyncProviderId.connectedAsLabel
    get() = providerString(this, Res.string.settings_sync_connected_as, Res.string.settings_sync_connected_as_google_drive)

/** The Disconnect confirmation's text, naming the account's service as the connected row does. */
val SyncProviderId.disconnectConfirmation
    get() = providerString(this, Res.string.settings_sync_disconnect_confirmation, Res.string.settings_sync_disconnect_confirmation_google_drive)

/** The Disconnect confirmation's text for a failed connection, which knows its service but not the account's name. */
val SyncProviderId.failedDisconnectConfirmation
    get() = providerString(
        this,
        Res.string.settings_sync_disconnect_confirmation_failed,
        Res.string.settings_sync_disconnect_confirmation_failed_google_drive,
    )

/**
 * The services a Connect button is offered for in this state, in the build's order (Dropbox, then Google Drive): every
 * one [offered] while nothing is stored, a first connection that failed included, and only a failed connection's own
 * while its credentials are still stored, since another's would replace them (Disconnect forgets them first). None while
 * connecting or connected.
 */
fun SyncState.providersToConnect(offered: List<SyncProviderId>) = when (this) {
    SyncState.Disconnected -> offered
    is SyncState.ConnectionFailed -> if (isStored) listOf(providerId) else offered
    is SyncState.Connecting, is SyncState.Connected -> emptyList()
}
