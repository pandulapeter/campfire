/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(ExperimentalTime::class)

package com.pandulapeter.campfire.presentation.ui.screens.settings

import com.pandulapeter.campfire.presentation.resources.settings_sync_shared_links_failed
import com.pandulapeter.campfire.data.model.library.haveSharedCopiesFailed
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.library.havePreferencesFailed
import com.pandulapeter.campfire.data.model.sync.AuthorizationCompletionPage
import com.pandulapeter.campfire.data.model.sync.SyncDeletionDirection
import com.pandulapeter.campfire.data.model.sync.SyncDeletionPolicy
import com.pandulapeter.campfire.data.model.sync.SyncFailureReason
import com.pandulapeter.campfire.data.model.sync.SyncOutcome
import com.pandulapeter.campfire.data.model.sync.SyncProgress
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_cloud
import com.pandulapeter.campfire.presentation.resources.ic_cloud_off
import com.pandulapeter.campfire.presentation.resources.ic_delete
import com.pandulapeter.campfire.presentation.resources.ic_clear
import com.pandulapeter.campfire.presentation.resources.ic_sync
import com.pandulapeter.campfire.presentation.resources.settings_sync_cancel
import com.pandulapeter.campfire.presentation.resources.settings_sync_checking
import com.pandulapeter.campfire.presentation.resources.both_versions_kept
import com.pandulapeter.campfire.presentation.resources.settings_sync_delete_locally
import com.pandulapeter.campfire.presentation.resources.settings_sync_delete_remotely
import com.pandulapeter.campfire.presentation.resources.settings_sync_deletions_pending
import com.pandulapeter.campfire.presentation.resources.settings_sync_description
import com.pandulapeter.campfire.presentation.resources.settings_sync_disconnect
import com.pandulapeter.campfire.presentation.resources.settings_sync_disconnecting
import com.pandulapeter.campfire.presentation.resources.settings_sync_files_did_not_fit
import com.pandulapeter.campfire.presentation.resources.settings_sync_files_failed
import com.pandulapeter.campfire.presentation.resources.settings_sync_preferences_failed
import com.pandulapeter.campfire.presentation.resources.settings_sync_failed_authorization
import com.pandulapeter.campfire.presentation.resources.settings_sync_failed_network
import com.pandulapeter.campfire.presentation.resources.settings_sync_failed_local_full
import com.pandulapeter.campfire.presentation.resources.settings_sync_failed_remote_full
import com.pandulapeter.campfire.presentation.resources.settings_sync_failed_storage
import com.pandulapeter.campfire.presentation.resources.settings_sync_failed_unknown
import com.pandulapeter.campfire.presentation.resources.settings_sync_interrupted
import com.pandulapeter.campfire.presentation.resources.settings_sync_keep_and_download
import com.pandulapeter.campfire.presentation.resources.settings_sync_keep_and_upload
import com.pandulapeter.campfire.presentation.resources.settings_sync_last_synced_days_ago
import com.pandulapeter.campfire.presentation.resources.settings_sync_last_synced_hours_ago
import com.pandulapeter.campfire.presentation.resources.settings_sync_last_synced_minutes_ago
import com.pandulapeter.campfire.presentation.resources.settings_sync_last_synced_moments_ago
import com.pandulapeter.campfire.presentation.resources.settings_sync_last_synced_yesterday
import com.pandulapeter.campfire.presentation.resources.settings_sync_never
import com.pandulapeter.campfire.presentation.resources.settings_sync_now
import com.pandulapeter.campfire.presentation.resources.settings_sync_preparing
import com.pandulapeter.campfire.presentation.resources.settings_sync_progress
import com.pandulapeter.campfire.presentation.resources.settings_sync_remote_deletions_pending
import com.pandulapeter.campfire.presentation.resources.settings_sync_unavailable
import com.pandulapeter.campfire.presentation.ui.components.ActionListItem
import com.pandulapeter.campfire.presentation.ui.components.CampfireListItem
import com.pandulapeter.campfire.presentation.ui.components.Elapsed
import com.pandulapeter.campfire.presentation.localization.pluralTextResource
import com.pandulapeter.campfire.presentation.ui.components.rememberElapsed
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.localization.grouped
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.platform.syncProgressBody
import com.pandulapeter.campfire.presentation.ui.settingsPage.AnimatedSettingsRow
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsMessage
import com.pandulapeter.campfire.presentation.ui.state.PreferencesController
import com.pandulapeter.campfire.presentation.ui.sync.SyncController
import com.pandulapeter.campfire.presentation.ui.sync.connectedAsLabel
import com.pandulapeter.campfire.presentation.ui.sync.stage
import kotlin.time.ExperimentalTime
import kotlin.reflect.KClass
import kotlin.time.Instant
import org.jetbrains.compose.resources.painterResource

/**
 * The rows of the sync section of the settings screen: one paragraph saying what it does, then either an invitation to
 * connect or the account that is connected, what the last run did, and the two things one can do about it.
 *
 * The three stages cross fade, the section resizing under them, and the rows that come and go within a stage expand and
 * shrink, so that connecting, disconnecting and a run starting move the section rather than swapping it in a single
 * frame. The stage is what is animated between and not the state, which changes with every file a run moves.
 */
@Composable
internal fun ColumnScope.SyncSettings(
    syncController: SyncController,
    preferencesController: PreferencesController,
    showDialog: (DialogType) -> Unit,
    onConnectSyncProvider: (SyncProviderId, AuthorizationCompletionPage) -> Unit,
    syncState: SyncState,
) {
    if (syncController.syncProviders.isEmpty()) {
        SettingsMessage(text = stringResource(Res.string.settings_sync_unavailable))
        return
    }
    SettingsMessage(text = stringResource(Res.string.settings_sync_description))
    // A disconnect can wait on the network for seconds after its confirmation closed, the account still shown: the status
    // line says so, and the rows that act on the account take no clicks meanwhile, rather than doing nothing.
    val isDisconnecting by syncController.isDisconnecting.collectAsStateWithLifecycle()
    AnimatedContent(
        targetState = syncState,
        contentKey = { it.stage },
        transitionSpec = { fadeIn() togetherWith fadeOut() using SizeTransform(clip = false) },
    ) { state ->
        Column {
            when (state) {
                SyncState.Disconnected, is SyncState.ConnectionFailed -> DisconnectedSyncSettings(
                    syncProviders = syncController.syncProviders,
                    isSwitchOffered = syncController.isMoveOffered,
                    onConnectSyncProvider = onConnectSyncProvider,
                    isDisconnecting = isDisconnecting,
                    onDisconnect = { providerId -> showDialog(DialogType.DisconnectSync(accountName = null, providerId = providerId)) },
                    syncState = state,
                )
                is SyncState.Connecting -> ConnectingSyncSettings(
                    syncProviders = syncController.syncProviders,
                    connectingProvider = state.providerId,
                    onCancel = syncController::cancelSyncConnection,
                )
                is SyncState.Connected -> ConnectedSyncSettings(
                    syncController = syncController,
                    preferencesController = preferencesController,
                    showDialog = showDialog,
                    syncState = state,
                    isDisconnecting = isDisconnecting,
                )
            }
        }
    }
}

@Composable
private fun ColumnScope.ConnectedSyncSettings(
    syncController: SyncController,
    preferencesController: PreferencesController,
    showDialog: (DialogType) -> Unit,
    syncState: SyncState.Connected,
    isDisconnecting: Boolean,
) {
    CampfireListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = { Text(textResource(syncState.account.providerId.connectedAsLabel, syncState.account.displayName)) },
        supportingContent = {
            AnimatedContent(
                targetState = syncState.takeUnless { isDisconnecting },
                contentKey = { it?.statusKey },
                transitionSpec = { fadeIn() togetherWith fadeOut() using SizeTransform(clip = false) },
            ) { state ->
                Text(state?.statusText() ?: stringResource(Res.string.settings_sync_disconnecting))
            }
        },
    )
    LibraryMovedSettings(notice = syncState.libraryMovedNotice, onKeepSyncing = syncController::dismissLibraryMovedNotice)
    AnimatedSettingsRow(value = (syncState.lastOutcome as? SyncOutcome.DeletionsNeedConfirmation)?.direction) { direction ->
        Column {
            when (direction) {
                SyncDeletionDirection.LOCAL -> {
                    ActionListItem(
                        title = stringResource(Res.string.settings_sync_delete_locally),
                        icon = painterResource(Res.drawable.ic_delete),
                        isEnabled = !isDisconnecting,
                        onClick = { syncController.synchronizeLibrary(SyncDeletionPolicy.DELETE_LOCALLY) },
                    )
                    ActionListItem(
                        title = stringResource(Res.string.settings_sync_keep_and_upload),
                        icon = painterResource(Res.drawable.ic_cloud),
                        isEnabled = !isDisconnecting,
                        onClick = { syncController.synchronizeLibrary(SyncDeletionPolicy.KEEP_AND_UPLOAD) },
                    )
                }

                SyncDeletionDirection.REMOTE -> {
                    ActionListItem(
                        title = stringResource(Res.string.settings_sync_delete_remotely),
                        icon = painterResource(Res.drawable.ic_delete),
                        isEnabled = !isDisconnecting,
                        onClick = { syncController.synchronizeLibrary(SyncDeletionPolicy.DELETE_REMOTELY) },
                    )
                    ActionListItem(
                        title = stringResource(Res.string.settings_sync_keep_and_download),
                        icon = painterResource(Res.drawable.ic_cloud),
                        isEnabled = !isDisconnecting,
                        onClick = { syncController.synchronizeLibrary(SyncDeletionPolicy.KEEP_AND_DOWNLOAD) },
                    )
                }
            }
        }
    }
    // Never swapped for "Stop syncing" in its own place: the second tap of a double tap lands on whatever the first
    // one put under the finger, and a run would be stopped the moment it started, or started again the moment it
    // stopped. The rows that come and go with a run are the questions above it, which collapse, and Stop syncing under
    // it, which expands away from it.
    ActionListItem(
        title = stringResource(Res.string.settings_sync_now),
        icon = painterResource(Res.drawable.ic_sync),
        isEnabled = !syncState.isSyncing && !isDisconnecting,
        isEmphasized = false,
        onClick = { syncController.synchronizeLibrary() },
    )
    AnimatedSettingsRow(value = syncState.progress) {
        ActionListItem(
            title = stringResource(Res.string.settings_sync_cancel),
            icon = painterResource(Res.drawable.ic_clear),
            isEmphasized = false,
            onClick = syncController::cancelSynchronization,
        )
    }
    PreferenceSyncListItem(preferencesController = preferencesController, isEnabled = !isDisconnecting, onClick = { showDialog(DialogType.PreferenceSync) })
    ActionListItem(
        title = stringResource(Res.string.settings_sync_disconnect),
        icon = painterResource(Res.drawable.ic_cloud_off),
        isEnabled = !isDisconnecting,
        isEmphasized = false,
        onClick = { showDialog(DialogType.DisconnectSync(accountName = syncState.account.displayName, providerId = syncState.account.providerId)) },
    )
}

/**
 * What [statusText] says, short of its words: a clean finish and no run yet both say when the last one finished, so they
 * share a key, and the words of the time since change on their own as it passes, as a run's counts do as it moves files.
 * The line moves only when a run starts, starts counting, or ends, or when what it reports turns into something else to
 * read.
 */
private val SyncState.Connected.statusKey: Pair<KClass<*>?, Any?>
    get() = progress?.let { SyncProgress::class to (it.isPreparing to it.isChecking) } ?: (outcomeKey to lastSyncedAt)

private val SyncState.Connected.outcomeKey: KClass<out SyncOutcome>?
    get() = when (val outcome = lastOutcome) {
        null -> null
        is SyncOutcome.Success -> outcome.takeIf {
            it.summary.failed.isNotEmpty() || it.summary.conflicts.isNotEmpty() || it.summary.havePreferencesFailed ||
                it.summary.haveSharedCopiesFailed
        }?.let { SyncOutcome.Success::class }
        else -> outcome::class
    }

/**
 * The one line under the account name: what is happening now, or what the last run ended in. A failure stays there
 * until something replaces it, rather than going past in a snackbar the user may not have been looking at. A run's
 * progress takes this line rather than a row of its own, so a run starting resizes nothing above Sync now; how far it
 * has got is already drawn by `WorkProgressBar` along the top of the window.
 */
@Composable
private fun SyncState.Connected.statusText(): String = when (val current = progress) {
    null -> when (val outcome = lastOutcome) {
        SyncOutcome.Interrupted -> stringResource(Res.string.settings_sync_interrupted)
        is SyncOutcome.DeletionsNeedConfirmation -> pluralTextResource(
            when (outcome.direction) {
                SyncDeletionDirection.LOCAL -> Res.plurals.settings_sync_deletions_pending
                SyncDeletionDirection.REMOTE -> Res.plurals.settings_sync_remote_deletions_pending
            },
            outcome.count,
            outcome.count.grouped(),
            outcome.total.grouped(),
        )
        is SyncOutcome.Failure -> stringResource(
            when (outcome.reason) {
                SyncFailureReason.NETWORK -> Res.string.settings_sync_failed_network
                SyncFailureReason.AUTHORIZATION -> Res.string.settings_sync_failed_authorization
                SyncFailureReason.STORAGE -> Res.string.settings_sync_failed_storage
                SyncFailureReason.REMOTE_STORAGE_FULL -> Res.string.settings_sync_failed_remote_full
                SyncFailureReason.LOCAL_STORAGE_FULL -> Res.string.settings_sync_failed_local_full
                SyncFailureReason.UNKNOWN -> Res.string.settings_sync_failed_unknown
            }
        )

        // What a successful run moved is not something the user has to be told: the library is simply the same on
        // both sides now. What it could not move is, and so is a file that now exists twice; with neither, the one
        // thing only the app knows is that the run did finish, and when.
        is SyncOutcome.Success -> listOfNotNull(
            if (outcome.summary.isLocalStorageFull) stringResource(Res.string.settings_sync_files_did_not_fit) else null,
            outcome.summary.failed.takeIf { it.isNotEmpty() }?.let { failed ->
                pluralTextResource(
                    Res.plurals.settings_sync_files_failed,
                    failed.size,
                    failed.size.grouped(),
                    failed.take(MAXIMUM_NAMED_FILES).joinToString(),
                )
            },
            if (outcome.summary.havePreferencesFailed) stringResource(Res.string.settings_sync_preferences_failed) else null,
            if (outcome.summary.haveSharedCopiesFailed) stringResource(Res.string.settings_sync_shared_links_failed) else null,
            // Capped like the failures: a first run on a device edited on both sides can keep hundreds of copies, and
            // this line is not the place to list them.
            outcome.summary.conflicts.takeIf { it.isNotEmpty() }?.let { conflicts ->
                pluralTextResource(
                    Res.plurals.both_versions_kept,
                    conflicts.size,
                    conflicts.size.grouped(),
                    conflicts.take(MAXIMUM_NAMED_FILES).joinToString(),
                )
            },
        ).ifEmpty { listOf(lastSyncedText(lastSyncedAt)) }.joinToString(separator = "\n")

        null -> lastSyncedText(lastSyncedAt)
    }

    else -> current.text()
}

@Composable
private fun SyncProgress.text() = syncProgressBody(
    progress = this,
    preparingBody = stringResource(Res.string.settings_sync_preparing),
    progressBodyFormat = stringResource(Res.string.settings_sync_progress),
    checkingBodyFormat = stringResource(Res.string.settings_sync_checking),
)

/**
 * How long ago the last run finished, in the words anybody would use ("15 minutes ago", "Yesterday") rather than as a
 * timestamp to be subtracted from the clock in one's head. It changes the moment it would stop being true for as long
 * as the screen is open ([rememberElapsed]), so it never says "moments ago" about a run from before lunch.
 */
@Composable
private fun lastSyncedText(lastSyncedAt: Long?): String {
    if (lastSyncedAt == null) return stringResource(Res.string.settings_sync_never)
    val sinceLastSync by rememberElapsed(Instant.fromEpochMilliseconds(lastSyncedAt))
    return when (val elapsed = sinceLastSync) {
        Elapsed.Moments -> stringResource(Res.string.settings_sync_last_synced_moments_ago)
        is Elapsed.Minutes -> pluralTextResource(Res.plurals.settings_sync_last_synced_minutes_ago, elapsed.minutes, elapsed.minutes.grouped())
        is Elapsed.Hours -> pluralTextResource(Res.plurals.settings_sync_last_synced_hours_ago, elapsed.hours, elapsed.hours.grouped())
        Elapsed.Yesterday -> stringResource(Res.string.settings_sync_last_synced_yesterday)
        is Elapsed.Days -> pluralTextResource(Res.plurals.settings_sync_last_synced_days_ago, elapsed.days, elapsed.days.grouped())
    }
}

/**
 * A full disk fails every file of a run, and a first run on a device edited on both sides can keep a copy of every song;
 * the line under the account is not the place for all their names.
 */
private const val MAXIMUM_NAMED_FILES = 3
