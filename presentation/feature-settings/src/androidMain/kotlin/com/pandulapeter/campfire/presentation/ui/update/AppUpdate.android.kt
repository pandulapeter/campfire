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

import android.app.Activity
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallException
import com.google.android.play.core.install.InstallState
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallErrorCode
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability

/**
 * Play's in-app updates, driven from the composition rather than from the activity.
 *
 * Everything this needs from Android - the activity to start the flow over, the launcher its result comes back to,
 * the lifecycle the checks are timed by - a composable can ask for itself, which is why this lives here next to the
 * shared UI instead of in `:app:android`. It is the same arrangement as the file picker and the notification
 * permission: the shell only provides what the shared UI genuinely cannot reach.
 *
 * A build the Play Store did not install answers every check with an error, so nothing of this shows up in a debug
 * APK, in a sideloaded release, or on a device without Play. The flow can only be exercised from a Play track.
 */
@Composable
internal actual fun rememberAppUpdateController(isAppOnScreen: Boolean): AppUpdateController {
    val activity = LocalActivity.current as? ComponentActivity ?: return NoAppUpdates
    // Kept outside the controller so that a rotation does not undo them: the activity, and with it everything
    // remembered against it, is recreated, while a "later" the user already gave should still stand, an
    // immediate flow they already backed out of should not open itself again, and what Play last said should be
    // on screen from the first frame rather than a few hundred milliseconds later - long enough for a rotation to
    // uncover an app the blocking screen was keeping the user out of. A required update the user chose to wait out
    // offline stays waited out the same way, whatever Play answers the recreated activity while still offline.
    val isPostponed = rememberSaveable { mutableStateOf(false) }
    val hasStartedImmediateFlow = rememberSaveable { mutableStateOf(false) }
    val lastKnownState = rememberSaveable { mutableStateOf(AppUpdateState.NotAvailable) }
    val isWaitingForConnection = rememberSaveable { mutableStateOf(false) }
    val controller = remember(activity) {
        AndroidAppUpdateController(
            activity = activity,
            isPostponed = isPostponed,
            hasStartedImmediateFlow = hasStartedImmediateFlow,
            lastKnownState = lastKnownState,
            isWaitingForConnection = isWaitingForConnection,
        )
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        controller.onUpdateFlowResult(isSuccessful = result.resultCode == Activity.RESULT_OK)
    }
    SideEffect { controller.attachLauncher(launcher) }
    // Play answers with what it knows at the moment it is asked, and what it knows mostly changes while the app is
    // not the thing on screen: an immediate update the user walked out of is still in progress, and a flexible
    // download that finished in the background has nothing else to announce itself with.
    // A cold start's first resume comes while the splash is still up, where binding to Play's service can start the
    // Play Store's own process alongside this one's start; that check is made as the app appears instead. An activity
    // recreated in a running process has the app on screen from its first frame, so its resume checks at once, which
    // is what picks up a flexible download that was in progress.
    val isAppOnScreenNow by rememberUpdatedState(isAppOnScreen)
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { if (isAppOnScreenNow) controller.checkForUpdate() }
    var hasMadeFirstCheck by remember { mutableStateOf(isAppOnScreen) }
    LaunchedEffect(isAppOnScreen) {
        if (isAppOnScreen && !hasMadeFirstCheck) {
            hasMadeFirstCheck = true
            controller.checkForUpdate()
        }
    }
    // Watched from here rather than from the controller's creation, because a remembered value whose composition is
    // abandoned never reaches onDispose, and its network callback would never be unregistered.
    DisposableEffect(controller) {
        controller.startWatchingNetwork()
        onDispose(controller::release)
    }
    return controller
}

@Stable
private class AndroidAppUpdateController(
    private val activity: ComponentActivity,
    isPostponed: MutableState<Boolean>,
    hasStartedImmediateFlow: MutableState<Boolean>,
    lastKnownState: MutableState<AppUpdateState>,
    isWaitingForConnection: MutableState<Boolean>,
) : AppUpdateController {

    private val appUpdateManager = AppUpdateManagerFactory.create(activity.applicationContext)
    private val installStateListener = InstallStateUpdatedListener(::onInstallStateChanged)
    private var isPostponed by isPostponed
    private var availableUpdate: AppUpdateInfo? = null
    private var launcher: ActivityResultLauncher<IntentSenderRequest>? = null
    private var isListenerRegistered = false
    private var hasStartedImmediateFlow by hasStartedImmediateFlow
    private var isWaitingForConnection by isWaitingForConnection
    private val networkWatcher = DefaultNetworkWatcher(
        context = activity.applicationContext,
        onBecameOnline = { if (this.isWaitingForConnection) checkForUpdate() },
    )

    /**
     * Play's answer to a check is not tied to the activity that asked: it can arrive after this controller has left
     * the composition, when the launcher it holds is no longer registered and launching it throws.
     */
    private var isReleased = false

    /**
     * What Play said, which every decision in here reads; [state] is only what the gate is shown of it. Starts from
     * what the controller of the previous activity knew, which Play corrects with the first answer. A download is the
     * exception: it draws nothing, and the first answer is what registers a listener for its end.
     */
    private var realState by lastKnownState

    override val state get() = visibleAppUpdateState(realState, isWaitingForConnection)

    override var hasStoreCheckFailed by mutableStateOf(false)
        private set

    override val canContinueOffline get() = realState == AppUpdateState.Required && !isWaitingForConnection && !networkWatcher.isOnline

    init {
        if (realState == AppUpdateState.Downloading) realState = AppUpdateState.NotAvailable
    }

    /** Only a composition can register one, so the launcher arrives after the controller rather than with it. */
    fun attachLauncher(launcher: ActivityResultLauncher<IntentSenderRequest>) {
        this.launcher = launcher
    }

    fun checkForUpdate() {
        appUpdateManager.appUpdateInfo
            .addOnSuccessListener(::onAppUpdateInfoReceived)
            // A failed check is the normal answer for a build Play did not install, and there is nothing the user
            // could do about a real failure either; such a build hears of a newer version from the update check's own
            // prompt instead, which hasStoreCheckFailed lets show - but only for a failure saying Play cannot update
            // this installation at all, since a passing one (no connection, Play busy) comes on a build Play does
            // update, whose own dialog would offer the same version. A state carried over from the previous activity
            // is only believed until Play has been asked, though, and one it has not confirmed is not left standing -
            // above all not a blocking screen whose button needs Play's answer.
            .addOnFailureListener { exception ->
                if (isReleased) return@addOnFailureListener
                val failure = playCheckFailureOf(exception)
                println("Play update check: failed ($failure)")
                if (isPlayUnableToUpdate(failure)) hasStoreCheckFailed = true
                if (availableUpdate == null) realState = AppUpdateState.NotAvailable
            }
    }

    fun onUpdateFlowResult(isSuccessful: Boolean) {
        // Backing out of the Play sheet is the user declining the download, and only the flexible flow can be
        // declined - an immediate one is re-offered by the next check, which does not ask whether it was postponed.
        // The state is not asked whether it is a download: a sheet that was open while the activity was recreated
        // answers to a controller that has not heard from Play yet.
        if (!isSuccessful && realState != AppUpdateState.Required) {
            unregisterInstallListener()
            postponeUpdate()
        }
    }

    fun startWatchingNetwork() = networkWatcher.start()

    fun release() {
        isReleased = true
        launcher = null
        networkWatcher.stop()
        unregisterInstallListener()
    }

    override fun startUpdate() {
        val appUpdateInfo = availableUpdate ?: return
        val launcher = launcher ?: return
        isPostponed = false
        when (realState) {
            AppUpdateState.Required -> {
                hasStartedImmediateFlow = true
                // The blocking screen stays whatever happens here, and its button is the way to try again.
                if (!launchUpdateFlow(appUpdateInfo, launcher, AppUpdateType.IMMEDIATE)) checkForUpdate()
            }

            AppUpdateState.Optional -> {
                registerInstallListener()
                // Said before Play is asked, so that the hint is gone by the time its sheet is over the app.
                realState = AppUpdateState.Downloading
                if (!launchUpdateFlow(appUpdateInfo, launcher, AppUpdateType.FLEXIBLE)) {
                    unregisterInstallListener()
                    realState = AppUpdateState.NotAvailable
                    checkForUpdate()
                }
            }

            else -> Unit
        }
    }

    /**
     * Whether Play took the flow. An [AppUpdateInfo] starts one flow and no more, and the launcher belongs to a
     * composition that may be gone, so this can throw as well as refuse; either way the answer in hand is spent,
     * and the caller asks for a new one.
     */
    private fun launchUpdateFlow(
        appUpdateInfo: AppUpdateInfo,
        launcher: ActivityResultLauncher<IntentSenderRequest>,
        @AppUpdateType updateType: Int,
    ) = try {
        appUpdateManager.startUpdateFlowForResult(appUpdateInfo, launcher, AppUpdateOptions.newBuilder(updateType).build())
    } catch (exception: Exception) {
        false
    }

    override fun startRequiredUpdateOnce() {
        if (realState == AppUpdateState.Required && !hasStartedImmediateFlow) startUpdate()
    }

    override fun postponeUpdate() {
        isPostponed = true
        realState = AppUpdateState.NotAvailable
    }

    override fun continueOffline() {
        if (canContinueOffline) isWaitingForConnection = true
    }

    override fun installUpdate() {
        appUpdateManager.completeUpdate()
    }

    override fun closeApp() {
        activity.finish()
    }

    private fun onAppUpdateInfoReceived(appUpdateInfo: AppUpdateInfo) {
        if (isReleased) return
        availableUpdate = appUpdateInfo
        hasStoreCheckFailed = false
        // Play can answer offline from what it knows on the device, which must not put the blocking screen back
        // before a connection could have changed anything; an answer given online decides again.
        isWaitingForConnection = isStillWaitingForConnection(isWaitingForConnection, isOnline = networkWatcher.isOnline)
        val newState = appUpdateInfo.toAppUpdateState()
        // Play takes a moment to notice a download it has just been asked for, and the check that runs as its sheet
        // closes can still be answered with the offer. The offer has been taken, so it is not made again.
        if (realState == AppUpdateState.Downloading && newState == AppUpdateState.Optional) return
        realState = newState
        // A download this controller did not start - one that was going when the activity was recreated - has
        // nobody listening for its end yet.
        if (newState == AppUpdateState.Downloading) registerInstallListener()
    }

    private fun onInstallStateChanged(installState: InstallState) {
        when (installState.installStatus()) {
            InstallStatus.DOWNLOADING -> realState = AppUpdateState.Downloading

            InstallStatus.DOWNLOADED -> {
                unregisterInstallListener()
                realState = AppUpdateState.ReadyToInstall
            }

            InstallStatus.CANCELED, InstallStatus.FAILED -> {
                unregisterInstallListener()
                realState = AppUpdateState.NotAvailable
            }

            else -> Unit
        }
    }

    /** Play's failure in the terms of [isPlayUnableToUpdate], which holds the policy. */
    private fun playCheckFailureOf(exception: Exception) = when ((exception as? InstallException)?.errorCode) {
        InstallErrorCode.ERROR_APP_NOT_OWNED -> PlayCheckFailure.APP_NOT_OWNED
        InstallErrorCode.ERROR_API_NOT_AVAILABLE, InstallErrorCode.ERROR_PLAY_STORE_NOT_FOUND -> PlayCheckFailure.PLAY_NOT_AVAILABLE
        InstallErrorCode.ERROR_INSTALL_UNAVAILABLE -> PlayCheckFailure.INSTALL_UNAVAILABLE
        else -> PlayCheckFailure.OTHER
    }

    /** Play's answer in the terms of [playUpdateStateOf], which holds the policy. */
    private fun AppUpdateInfo.toAppUpdateState() = playUpdateStateOf(
        priority = updatePriority(),
        isUpdateAvailable = updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE,
        isUpdateInProgress = updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS,
        installStatus = when (installStatus()) {
            InstallStatus.PENDING -> PlayInstallStatus.PENDING
            InstallStatus.DOWNLOADING -> PlayInstallStatus.DOWNLOADING
            InstallStatus.DOWNLOADED -> PlayInstallStatus.DOWNLOADED
            else -> PlayInstallStatus.OTHER
        },
        isPostponed = isPostponed,
        isFlexibleAllowed = isUpdateTypeAllowed(AppUpdateType.FLEXIBLE),
        isImmediateAllowed = isUpdateTypeAllowed(AppUpdateType.IMMEDIATE),
    )

    private fun registerInstallListener() {
        if (isListenerRegistered) return
        isListenerRegistered = true
        appUpdateManager.registerListener(installStateListener)
    }

    private fun unregisterInstallListener() {
        if (!isListenerRegistered) return
        isListenerRegistered = false
        appUpdateManager.unregisterListener(installStateListener)
    }
}
