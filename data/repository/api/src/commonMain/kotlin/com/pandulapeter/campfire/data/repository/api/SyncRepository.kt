/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.repository.api

import com.pandulapeter.campfire.data.model.sync.SyncDeletionPolicy
import com.pandulapeter.campfire.data.model.sync.SyncOutcome
import com.pandulapeter.campfire.data.model.sync.SyncProgress
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.data.model.sync.AuthorizationCompletionPage
import kotlinx.coroutines.flow.Flow

/**
 * Keeping the library in step with a cloud service the user connected.
 *
 * Unlike the other repositories this one has no cached list to hand out: what it holds is a state machine, and the
 * library itself keeps living in the song and setlist repositories. A run writes files behind their backs, so this
 * repository hands them the files it changed (`SongRepository.refresh`, `SetlistRepository.refresh`) while it runs and
 * whichever way it ends.
 */
interface SyncRepository {

    val syncState: Flow<SyncState>

    /** The services this build can connect to. Empty when the build was not given the credentials for any. */
    val availableProviders: List<SyncProviderId>

    /**
     * Reads the stored credentials and finishes an authorization that was started before the app was last closed,
     * which is the ordinary case on the web: consent happens on another page, and the app starts again afterwards.
     *
     * May be called more than once in a process - on Android every new activity's ViewModel does. Only a call that
     * finds no connection in [syncState] reads anything; a later one answers from the state and never touches a run
     * that is going.
     *
     * @param onReturnedFromAuthorization Called when this start up turns out to be the answer to a consent page the app
     *   had been sent away to, before the token exchange begins and with the state already saying
     *   [SyncState.Connecting]. That happens on the web, where the app stops existing while the user is on that page,
     *   and on Android when the process was killed behind the browser - it is what lets the UI put them back where
     *   they pressed the button, at once rather than after an exchange a bad network can stretch past a minute. Called
     *   whatever the service went on to say: an authorization that failed is exactly the case where the user most
     *   needs to see the screen that says so. Called on the caller's coroutine, at most once.
     *   It is told whether the authorization was started from a connection that worked, which one that connects nothing
     *   goes back to.
     */
    suspend fun restore(onReturnedFromAuthorization: (isReconnect: Boolean) -> Unit): RestoreResult

    /**
     * What start up found.
     *
     * @param isConnected Whether the app ended up connected, which is what tells the caller a first run is worth
     *   starting.
     * @param wasInterrupted Whether the last run is one the user stopped ([cancelSynchronization]) in this process, which
     *   only a call answering from [syncState] can find. The caller must not start a run then: a run the user has just
     *   stopped does not start again on its own. False for a run the process never came back from (killed, swiped
     *   away, crashed), whoever asked for it: the run the caller starts takes it up again, asking before deletions as
     *   any [synchronize] does, so a device is never left syncing nothing until someone presses Sync now.
     */
    data class RestoreResult(
        val isConnected: Boolean,
        val wasInterrupted: Boolean,
    )

    /**
     * Opens the service's consent page and connects if the user agrees. Returns whether it is now connected.
     *
     * @param completionPage What the page the browser lands on after consent should say. It is the one piece of
     *   Campfire's own text that lives outside the app, so it is handed down from the UI rather than written in the
     *   data layer, which has no access to the translations or to the language the user picked.
     */
    suspend fun connect(providerId: SyncProviderId, completionPage: AuthorizationCompletionPage): Boolean

    /**
     * Gives up on an authorization that is waiting: forgets what was written down for it and leaves
     * [SyncState.Connecting]. Does nothing in any other state.
     *
     * Cancelling the caller's own [connect] does the same on its way out, and is still how the platform's half of
     * the wait is ended - the sheet on iOS, the desktop's socket. This is for the [connect] that is no longer there
     * to be cancelled: on the web it returns as soon as the page starts to navigate away, and a page the browser
     * then hands back as it was left (Back out of the consent page, a navigation that was stopped) is still
     * connecting with nothing going on behind it. A caller that does have a [connect] running cancels it and waits
     * for it first.
     */
    suspend fun cancelConnection()

    /**
     * Forgets the account, stops syncing, and tells the service. Nothing in the library or in the cloud folder is touched,
     * but for a move: with [isMoving] the note that this library moved to another service is left in the folder first, for
     * the devices still syncing with it ([SyncState.Connected.libraryMovedNotice]), within a few seconds. The disconnect
     * goes ahead whether or not the note could be left, and the answer says which: false only for a move whose note could
     * not be left.
     */
    suspend fun disconnect(isMoving: Boolean = false): Boolean

    /**
     * Stops showing [SyncState.Connected.libraryMovedNotice] on this device for as long as the connection lasts: the user
     * moved back, or this device stays on purpose. Remembered by the note's id, so a later move shows again.
     */
    suspend fun dismissLibraryMovedNotice()

    /**
     * Forgets the credentials, the unfinished authorization and the index this device has stored, and makes no
     * request while doing it. For a fresh installation that finds a previous one's credentials still in the
     * platform's store - the iOS Keychain outlives an uninstall - where connecting is not something the user of
     * this installation has done. [disconnect] is the other one: that is the user disconnecting, and it tells the
     * service so.
     */
    suspend fun forgetStoredConnection()

    /**
     * Starts a run, if nothing is connected there is nothing to start, and if one is already going this does
     * nothing - so pressing the button twice cannot start two runs over the same files. Returns whether it started
     * one: false where a run is already going, which the request then does not survive, its [deletionPolicy]
     * included.
     *
     * Deliberately not suspend: a run outlives whoever asked for it, and what it is doing and how it ended arrive
     * through [syncState]. That is also what lets it carry on while the app is in the background on Android, where
     * the screen that started it may be gone.
     *
     * @param deletionPolicy What happens to files found gone from one side. [SyncDeletionPolicy.ASK] stops a run that
     *   would delete most of the library on this device or in the cloud folder and reports
     *   [SyncOutcome.DeletionsNeedConfirmation]; the other four are the answers to that question, two per direction.
     */
    fun synchronize(deletionPolicy: SyncDeletionPolicy = SyncDeletionPolicy.ASK): Boolean

    /**
     * Asks for a run that nobody pressed a button for: the one every change the app makes to a song or setlist file asks
     * for on its own. It starts a second after the last such request rather than after the first, so that a burst of
     * edits - a few tags toggled, an import of a hundred files - is carried by one run. A request made while a run is
     * going is honoured after that run, which may have read the library before the change. Ignored while nothing is
     * connected.
     *
     * Only these runs wait; the one a launch starts goes through [synchronize], like the button's. A run [synchronize]
     * starts makes the one waiting unnecessary and takes its place, and [cancelSynchronization] drops it along with the
     * run it stops, since a run the user has just stopped must not start again on its own a few seconds later.
     */
    fun scheduleSynchronization()

    /**
     * Starts a run nobody pressed a button for, for the app coming back to the front, where the cloud folder may have
     * moved on while it was away. Does nothing while nothing is connected, while a run is going, after a run that was
     * stopped or cut short, which is reported rather than repeated, as at a launch, or while a question about deletions
     * waits for its answer.
     */
    fun synchronizeOnReturn()

    /**
     * Watches the cloud folder for other devices' changes until cancelled, and asks for a run
     * ([scheduleSynchronization]) when one arrives. For while the app is in front only: the service holds one request
     * open at a time, which costs nearly nothing while nothing changes, but it is still a connection kept up, and a
     * phone in the background has no use for it. Watches only from where a completed run left the folder, and nothing
     * while a provider offers no feed of changes.
     */
    suspend fun watchRemoteChanges()

    /**
     * Starts the run [scheduleSynchronization] is waiting to start without waiting any longer, and does nothing when
     * none is. For the moment the app stops being the one in front: a phone keeps a run alive in the background only
     * once the app has told the platform about it, which it can only do while it is still in front, and on iOS a
     * suspended app would not get to start it at all.
     *
     * The run is started before this returns, and so is [syncState]'s progress, which is also what it returns: the
     * progress of the run that is going once it has returned, whether it started now or was already going, and null
     * when none is. A caller on its way out of the front has no frame left to wait for the state to arrive in - the
     * platform has to be told there and then. A run asked for while another one is going still follows that one.
     */
    fun startScheduledSynchronization(): SyncProgress?

    /** Stops a run where it is. What has already moved stays moved, and the next run picks up from there. */
    fun cancelSynchronization()

    /**
     * Stops a run like [cancelSynchronization], for the platform ending the time it gave the app in the background (iOS's
     * background task expiring, Android's foreground service timeout), which the user did not ask for: the run ends with
     * no outcome rather than [com.pandulapeter.campfire.data.model.sync.SyncOutcome.Interrupted], and [synchronizeOnReturn]
     * takes it up again.
     */
    fun cancelSynchronizationBySystem()
}
