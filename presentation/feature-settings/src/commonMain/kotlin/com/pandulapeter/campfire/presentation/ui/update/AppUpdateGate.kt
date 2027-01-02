/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.update

import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.app_update_available
import com.pandulapeter.campfire.presentation.resources.app_update_available_hint
import com.pandulapeter.campfire.presentation.resources.app_update_continue_offline
import com.pandulapeter.campfire.presentation.resources.app_update_downloaded
import com.pandulapeter.campfire.presentation.resources.app_update_downloaded_hint
import com.pandulapeter.campfire.presentation.resources.app_update_later
import com.pandulapeter.campfire.presentation.resources.app_update_new_version
import com.pandulapeter.campfire.presentation.resources.app_update_new_version_hint
import com.pandulapeter.campfire.presentation.resources.app_update_new_version_hint_microsoft_store
import com.pandulapeter.campfire.presentation.resources.app_update_required
import com.pandulapeter.campfire.presentation.resources.app_update_required_hint
import com.pandulapeter.campfire.presentation.resources.app_update_restart
import com.pandulapeter.campfire.presentation.resources.app_update_update
import com.pandulapeter.campfire.presentation.resources.ic_update
import com.pandulapeter.campfire.presentation.ui.components.DialogText
import com.pandulapeter.campfire.presentation.ui.components.EmptyState
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsOverlay
import com.pandulapeter.campfire.presentation.ui.components.menu.LocalIsCoveredByRequiredUpdate
import com.pandulapeter.campfire.presentation.ui.components.DialogTitle
import com.pandulapeter.campfire.presentation.ui.platform.appBuild
import com.pandulapeter.campfire.presentation.ui.platform.updatePageUrl
import org.jetbrains.compose.resources.painterResource
import kotlinx.coroutines.flow.StateFlow

/**
 * Wraps the app in whatever the store has to say about a newer build of it, which only Play ever says (see
 * `AppUpdateState`), and in the update check's own prompt where the store has nothing to say (`isUpdatePromptAllowed`).
 *
 * The blocking screen is drawn *over* the app rather than in place of it, so that the app behind it is never torn
 * down and rebuilt: a required update is answered by leaving for the Play Store and coming back, and the library
 * the user was looking at should still be where they left it if the update turns out not to install.
 *
 * The controller says what the store has to offer and the gate decides when to act on it. Nothing that ends the
 * process is put in the user's way while the editor holds text that has not been written: the blocking screen, the
 * immediate flow it starts and the Restart offer all wait until that text has been saved or let go of, and Restart
 * waits for a sync run and an import as well, which a required update does not - one it cuts off is reported as
 * interrupted the ordinary way. The blocking screen goes when the update stops being required, which offline includes the user
 * choosing to continue without it, and one that comes back waits for unsaved text again.
 */
@Composable
fun AppUpdateGate(
    modifier: Modifier = Modifier,
    isAppOnScreenFlow: StateFlow<Boolean>,
    hasUnsavedEditorChangesFlow: StateFlow<Boolean>,
    visibleDialogFlow: StateFlow<Any?>,
    isOnboardingOpen: () -> Boolean,
    isSyncingFlow: StateFlow<Boolean>,
    queuedImportCountFlow: StateFlow<Int>,
    metronomePlaybackFlow: StateFlow<MetronomePlayback>,
    updateChecker: UpdateChecker,
    openUrl: (String) -> Unit,
    content: @Composable () -> Unit,
) {
    val isAppOnScreen by isAppOnScreenFlow.collectAsStateWithLifecycle()
    val controller = rememberAppUpdateController(isAppOnScreen = isAppOnScreen)
    CheckForUpdateInForeground(isAppOnScreen = isAppOnScreen, updateChecker = updateChecker)
    val state = controller.state
    val hasUnsavedEditorChanges by hasUnsavedEditorChangesFlow.collectAsStateWithLifecycle()
    val visibleDialog by visibleDialogFlow.collectAsStateWithLifecycle()
    val isSyncing by isSyncingFlow.collectAsStateWithLifecycle()
    val queuedImportCount by queuedImportCountFlow.collectAsStateWithLifecycle()
    // A restart in the middle of a song being played along to cuts the click off, so it waits like it waits for a run.
    val isMetronomePlaying = metronomePlaybackFlow.collectAsStateWithLifecycle().value is MetronomePlayback.Playing
    // A required update ends with the process being replaced, and the screen it puts up leaves no way back to
    // the app, so neither is allowed near an editor holding text that has not been written: both wait until it
    // has been saved or let go of. While the update stays required the screen stays up - the text can only become
    // unsaved behind it by the file changing underneath an editor nobody typed into - and a rotation must not uncover
    // the app. Once it stops being required (continued offline) the flag goes with it, so that a screen coming back
    // waits for the editor again rather than appearing over text typed in the meantime.
    var isRequiredUpdateInTheWay by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state, hasUnsavedEditorChanges) {
        if (state != AppUpdateState.Required) isRequiredUpdateInTheWay = false
        if (state == AppUpdateState.Required && !hasUnsavedEditorChanges) isRequiredUpdateInTheWay = true
    }
    val isRequiredScreenVisible = isRequiredUpdateInTheWay && state == AppUpdateState.Required
    // Started without asking as the screen goes up, which the controller only does once: after that the
    // screen's own button is what starts it again.
    LaunchedEffect(isRequiredScreenVisible) {
        if (isRequiredScreenVisible) controller.startRequiredUpdateOnce()
    }
    Box(modifier = modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalIsCoveredByRequiredUpdate provides isRequiredScreenVisible, LocalUpdateChecker provides updateChecker) {
            content()
        }
        AnimatedVisibility(
            visible = isRequiredScreenVisible,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            AppUpdateRequiredScreen(
                onUpdate = controller::startUpdate,
                // Continuing offline is what hides the screen, and it stops being possible in the same frame: the
                // button is kept through the fade out, or the centred content would slide while it leaves.
                // continueOffline does nothing once it is no longer possible.
                onContinueOffline = if (controller.canContinueOffline || !isRequiredScreenVisible) controller::continueOffline else null,
                onClose = controller::closeApp,
            )
        }
    }
    when (state) {
        AppUpdateState.Optional -> AppUpdateDialog(
            title = stringResource(Res.string.app_update_available),
            text = stringResource(Res.string.app_update_available_hint),
            confirmLabel = stringResource(Res.string.app_update_update),
            onConfirm = controller::startUpdate,
            onDismiss = controller::postponeUpdate,
        )

        // Restarting is the app ending itself, so it is not offered over text that would go with it, nor over a
        // sync run or an import it would cut off. The offer is still there when the text is saved or the run has finished.
        AppUpdateState.ReadyToInstall -> if (
            isRestartOffered(
                hasUnsavedEditorChanges = hasUnsavedEditorChanges,
                isSyncing = isSyncing,
                queuedImportCount = queuedImportCount,
                isMetronomePlaying = isMetronomePlaying,
            )
        ) {
            AppUpdateDialog(
                title = stringResource(Res.string.app_update_downloaded),
                text = stringResource(Res.string.app_update_downloaded_hint),
                confirmLabel = stringResource(Res.string.app_update_restart),
                onConfirm = controller::installUpdate,
                onDismiss = controller::postponeUpdate,
            )
        }

        // The update check's own prompt, where the store has nothing to say: once the app is on screen, alone, and over
        // no editor holding unsaved text.
        AppUpdateState.NotAvailable -> if (
            isNewVersionPromptShown(
                isAppOnScreen = isAppOnScreen,
                isDialogShown = visibleDialog != null,
                isOnboardingOpen = isOnboardingOpen(),
                hasUnsavedEditorChanges = hasUnsavedEditorChanges,
                isAllowed = isUpdatePromptAllowed(appBuild, controller.hasStoreCheckFailed),
            )
        ) {
            NewVersionPrompt(updateChecker = updateChecker, openUrl = openUrl)
        }

        // A download in progress is the store's own business to report, and it does so in the notification drawer.
        AppUpdateState.Required, AppUpdateState.Downloading -> Unit
    }
}

/**
 * Asks [updateChecker] to check as the app comes on screen and whenever it returns to the foreground, so that an app
 * left open across midnight (UTC) still checks the next day; whether a request is owed is the checker's to decide.
 */
@Composable
private fun CheckForUpdateInForeground(isAppOnScreen: Boolean, updateChecker: UpdateChecker) {
    // In the composition rather than an effect, so that it is in place before either check below can run; turning the
    // check off is idempotent, so composing again does no harm.
    if (isLaunchMarkedWithoutUpdateCheck()) updateChecker.turnOffForThisRun()
    val isAppOnScreenNow by rememberUpdatedState(isAppOnScreen)
    LifecycleEventEffect(Lifecycle.Event.ON_START) { if (isAppOnScreenNow) updateChecker.check() }
    LaunchedEffect(isAppOnScreen) { if (isAppOnScreen) updateChecker.check() }
}

/**
 * The update check's prompt for a newer version, in the flexible update's dialog: Update opens the store's page, Later
 * rests the version for three days, and a tap outside only puts it away until the next launch, being as likely an
 * accident.
 */
@Composable
private fun NewVersionPrompt(updateChecker: UpdateChecker, openUrl: (String) -> Unit) {
    val version = updateChecker.offeredVersion.collectAsStateWithLifecycle().value ?: return
    val url = updatePageUrl(appBuild) ?: return
    AppUpdateDialog(
        title = stringResource(Res.string.app_update_new_version, version),
        text = stringResource(
            if (isClosingBeforeUpdateAsked(appBuild)) Res.string.app_update_new_version_hint_microsoft_store else Res.string.app_update_new_version_hint,
        ),
        confirmLabel = stringResource(Res.string.app_update_update),
        onConfirm = {
            updateChecker.onUpdateOpened()
            openUrl(url)
        },
        onDismiss = updateChecker::dismiss,
        onDismissRequest = updateChecker::hideForThisRun,
    )
}

/**
 * Opaque and edge to edge, because it has to cover an app the user must not be able to go on using, chrome included.
 *
 * `Surface` is what does the covering rather than a `Box` with a background: a non-interactive one swallows every
 * pointer event that reaches it, which is the only thing standing between a tap and the app still composed behind
 * it. The back gesture is the other way through and is taken here, composed after the app so that this handler is
 * the one the dispatcher reaches first. It closes the app rather than doing nothing: back on a screen with nothing
 * behind it means leaving, and letting it through instead would navigate an app the user cannot see.
 */
@Composable
private fun AppUpdateRequiredScreen(
    modifier: Modifier = Modifier,
    onUpdate: () -> Unit,
    onContinueOffline: (() -> Unit)?,
    onClose: () -> Unit,
) = Surface(
    modifier = modifier.fillMaxSize(),
    color = MaterialTheme.colorScheme.background,
) {
    NavigationBackHandler(
        state = rememberNavigationEventState(currentInfo = NavigationEventInfo.None),
        onBackCompleted = onClose,
    )
    Box(
        modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center,
    ) {
        EmptyState(
            icon = painterResource(Res.drawable.ic_update),
            title = stringResource(Res.string.app_update_required),
            hint = stringResource(Res.string.app_update_required_hint),
            actions = requiredUpdateActions(
                updateLabel = stringResource(Res.string.app_update_update),
                continueOfflineLabel = stringResource(Res.string.app_update_continue_offline),
                onUpdate = onUpdate,
                onContinueOffline = onContinueOffline,
            ),
        )
    }
}

/**
 * Dismissible on purpose, in every way a dialog can be: an update offered is still an update the user may say no to.
 * A tap outside, back, or Escape is [onDismissRequest], the same as Later unless the caller tells an accident apart.
 * It is none of the view model's dialogs, so it counts itself as an overlay, which is what leaves Escape to it.
 */
@Composable
private fun AppUpdateDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    onDismissRequest: () -> Unit = onDismiss,
) {
    CountAsOverlay()
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { DialogTitle(title) },
        text = { DialogText(text) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.app_update_later)) }
        },
    )
}
