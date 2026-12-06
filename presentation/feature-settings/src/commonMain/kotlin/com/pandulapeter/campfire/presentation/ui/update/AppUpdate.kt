/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.update

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable

/**
 * What the store the app came from has to say about a newer build of it.
 *
 * Only the Android build ever leaves [NotAvailable]: Play is the one store of the four with an API for this. The other
 * builds learn of a newer version from the update check (`UpdateChecker`), which asks the website rather than a store,
 * and the web build is a page that switches to a new build by itself.
 */
internal enum class AppUpdateState {

    /** Nothing to offer, which includes an update the store is happy to install on its own schedule. */
    NotAvailable,

    /** A newer build is worth mentioning, and the user may say no to it. */
    Optional,

    /** A newer build the app insists on; see [AppUpdateGate], which stops the app being usable until it is there. */
    Required,

    /** An accepted optional update is being fetched in the background, which the store reports on its own. */
    Downloading,

    /** The update is on the device and needs the app to restart before it is the one running. */
    ReadyToInstall,
}

/**
 * The little a screen needs in order to act on an [AppUpdateState]: what it is, and the three answers to it.
 *
 * There is no way to ask for a check. The platform that has updates at all knows better than the UI when to look -
 * an update accepted but never finished, and a download that completed while the app was away, are both things only
 * the store can announce - so the implementation drives its own checks from the lifecycle.
 */
@Stable
internal interface AppUpdateController {

    val state: AppUpdateState

    /** Hands the user over to the store, in the way [state] calls for. */
    fun startUpdate()

    /**
     * Starts a [AppUpdateState.Required] update without having been asked to, which is done once: after that the
     * blocking screen's own button is what starts it again, so that cancelling the store's flow cannot turn into a
     * loop of the app reopening it the moment the user is back. Called by [AppUpdateGate] as it puts that screen
     * up, which is not necessarily when the update was found - see there for what it waits for.
     */
    fun startRequiredUpdateOnce()

    /** Answers "later": nothing more is said about this update for as long as the app stays open. */
    fun postponeUpdate()

    /**
     * Whether the user may get past a [AppUpdateState.Required] update for now, which is only while the device has
     * no validated network: there is no way to download the update then, and the library should not be out of reach
     * for it. Online there is no way past the update at all, since the priority that makes it required is kept for
     * builds that damage the library. False once the update is being waited out, and when it is not required.
     */
    val canContinueOffline: Boolean

    /**
     * Lifts a required update while [canContinueOffline] says it may be, until a connection returns and the store
     * answers again, or the app is closed. Does nothing otherwise.
     */
    fun continueOffline()

    /** Restarts the app into the update that has already been downloaded. */
    fun installUpdate()

    /**
     * Whether the store's last check answered with an error, which Play does for every build it did not install (debug,
     * sideloaded): only then does the update check's own prompt show on Android (`isUpdatePromptAllowed`). False where
     * there is no store to ask.
     */
    val hasStoreCheckFailed: Boolean

    /**
     * Leaves the app, which is what back means on the screen a [AppUpdateState.Required] update puts in the way:
     * the app is still composed behind it, so a back gesture allowed through would navigate one the user cannot see.
     */
    fun closeApp()
}

/** The whole of the answer on the three platforms with no store to ask. */
internal object NoAppUpdates : AppUpdateController {

    override val state = AppUpdateState.NotAvailable

    override fun startUpdate() = Unit

    override fun startRequiredUpdateOnce() = Unit

    override fun postponeUpdate() = Unit

    override val canContinueOffline = false

    override fun continueOffline() = Unit

    override fun installUpdate() = Unit

    override val hasStoreCheckFailed = false

    override fun closeApp() = Unit
}

/**
 * Provides the controller [AppUpdateGate] renders, tied to the composition it is called from: the Android one
 * registers an activity result launcher and watches the lifecycle, neither of which outlives the screen.
 *
 * @param isAppOnScreen Whether the launch screen has given way to the app. The store is not asked anything while the
 *   launch screen is up; the first check is made as the app appears.
 */
@Composable
internal expect fun rememberAppUpdateController(isAppOnScreen: Boolean): AppUpdateController
