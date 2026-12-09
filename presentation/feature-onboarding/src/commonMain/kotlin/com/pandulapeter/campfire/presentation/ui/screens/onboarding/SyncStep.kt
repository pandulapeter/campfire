/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.sync.AuthorizationCompletionPage
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.cancel
import com.pandulapeter.campfire.presentation.resources.ic_check
import com.pandulapeter.campfire.presentation.resources.onboarding_sync_message
import com.pandulapeter.campfire.presentation.resources.onboarding_sync_message_any
import com.pandulapeter.campfire.presentation.resources.onboarding_sync_message_google_drive
import com.pandulapeter.campfire.presentation.resources.onboarding_sync_title
import com.pandulapeter.campfire.presentation.resources.settings_sync_connecting
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.ui.sync.ConnectSyncProviderButton
import com.pandulapeter.campfire.presentation.ui.sync.connectedAsLabel
import com.pandulapeter.campfire.presentation.ui.sync.connectionFailedMessage
import com.pandulapeter.campfire.presentation.ui.sync.offeredProvidersString
import com.pandulapeter.campfire.presentation.ui.sync.providersToConnect
import com.pandulapeter.campfire.presentation.ui.sync.rememberAuthorizationCompletionPage
import com.pandulapeter.campfire.presentation.ui.sync.stage
import org.jetbrains.compose.resources.painterResource

/**
 * The offer to connect a cloud folder, one button per service the build offers ([syncProviders], named alike, so that
 * none reads as the way to sync), which is the one thing in the app a newcomer would never find by using it: sync stays
 * off and silent until somebody connects a folder. The page goes through the same three stages the settings screen's
 * sync section does - the invitation (with the reason a connection failed under it), the wait for the consent page
 * with its way out, and the account once it is connected - crossfading between them, and leaves everything that comes
 * after a connection (a run's progress, its questions, disconnecting) to that section. Connecting is never required:
 * the bar under the page goes on either way, and the welcome page has already said that Settings holds every answer.
 */
@Composable
internal fun SyncStep(
    modifier: Modifier = Modifier,
    markModifier: Modifier,
    syncState: SyncState,
    isCompact: Boolean,
    syncProviders: List<SyncProviderId>,
    onConnect: (SyncProviderId, AuthorizationCompletionPage) -> Unit,
    onCancel: () -> Unit,
) = OnboardingPage(
    modifier = modifier,
    markModifier = markModifier,
    title = stringResource(Res.string.onboarding_sync_title),
    message = stringResource(
        offeredProvidersString(
            providers = syncProviders,
            dropbox = Res.string.onboarding_sync_message,
            googleDrive = Res.string.onboarding_sync_message_google_drive,
            any = Res.string.onboarding_sync_message_any,
        ),
    ),
    isCompact = isCompact,
) {
    val completionPage = rememberAuthorizationCompletionPage()
    AnimatedContent(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        targetState = syncState,
        contentKey = { it.stage },
        transitionSpec = { fadeIn() togetherWith fadeOut() using SizeTransform(clip = false) },
        contentAlignment = Alignment.TopCenter,
    ) { state ->
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (state) {
                SyncState.Disconnected, is SyncState.ConnectionFailed -> DisconnectedContent(
                    providers = state.providersToConnect(syncProviders),
                    failure = state as? SyncState.ConnectionFailed,
                    onConnect = { provider -> onConnect(provider, completionPage) },
                )

                is SyncState.Connecting -> ConnectingContent(
                    providers = syncProviders,
                    connectingProvider = state.providerId,
                    onCancel = onCancel,
                )
                is SyncState.Connected -> ConnectedContent(providerId = state.account.providerId, accountName = state.account.displayName)
            }
        }
    }
}

/**
 * A failed connection whose credentials are still stored offers only its own service; Settings is where they are
 * forgotten to pick the other one. A first connection that failed stored nothing, and offers every service again.
 */
@Composable
private fun DisconnectedContent(
    providers: List<SyncProviderId>,
    failure: SyncState.ConnectionFailed?,
    onConnect: (SyncProviderId) -> Unit,
) {
    providers.forEach { provider -> ConnectSyncProviderButton(provider = provider, onClick = { onConnect(provider) }) }
    failure?.let {
        Text(
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            text = stringResource(it.reason.connectionFailedMessage(it.providerId)),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * The wait for the consent page, which the app cannot see: every platform tries to notice a browser closed without an
 * answer, but this must never be a state that only a restart leaves, so Cancel is always there. Every service keeps a
 * slot at least a button tall where its Connect was, the one being connected saying so and the others' Connect disabled,
 * so that Cancel comes under all of them: the second click of a double click on any Connect lands on nothing that takes
 * a click, never on the Cancel that would give the connection up as soon as it started.
 */
@Composable
private fun ConnectingContent(
    providers: List<SyncProviderId>,
    connectingProvider: SyncProviderId,
    onCancel: () -> Unit,
) {
    providers.forEach { provider ->
        if (provider == connectingProvider) {
            Column(
                modifier = Modifier.heightIn(min = ButtonDefaults.MinHeight),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
            ) {
                Text(
                    text = stringResource(Res.string.settings_sync_connecting),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(0.6f))
            }
        } else {
            ConnectSyncProviderButton(provider = provider, isEnabled = false, onClick = {})
        }
    }
    OutlinedButton(onClick = onCancel) { Text(stringResource(Res.string.cancel)) }
}

@Composable
private fun ConnectedContent(
    providerId: SyncProviderId,
    accountName: String,
) = Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.secondaryContainer,
) {
    Row(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            painter = painterResource(Res.drawable.ic_check),
            contentDescription = null,
        )
        Text(
            text = textResource(providerId.connectedAsLabel, accountName),
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}
