/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui

import androidx.lifecycle.viewModelScope
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.launch.LinkRefusal
import com.pandulapeter.campfire.presentation.ui.launch.linkLossOf
import com.pandulapeter.campfire.presentation.ui.navigation.AppLinks
import com.pandulapeter.campfire.presentation.ui.navigation.BrowserRoutes
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.platform.ClipboardTextReader
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield

/**
 * Opens what an app link names ([AppLinks]), a launcher shortcut's or a home screen widget's among them: the place its
 * web address opens ([BrowserRoutes.resolve]), else the nearest place to a song or a setlist the library no longer holds
 * ([BrowserRoutes.fallbackPathsOf]), a setlist renamed since the link was written found by [renamedSetlists]. A setlist's own
 * address brings it into sight on the setlists screen ([BrowserRoutes.setlistToRevealOf]). New song and Paste a song
 * ([BrowserRoutes.LinkAction]) then do what the songs screen's New button and Paste from clipboard do, once the app is on
 * screen, and only where those are offered; a paste reads the clipboard with [clipboard], which asks the system as the
 * button does.
 *
 * Whatever is on screen gives way. Where that would lose something ([LinkRefusal]) the reader is asked first, and the link
 * is opened anew once they let go of it ([accepted] is what they have so far), so that it finds the library as their answer
 * left it. The dialogs open close themselves ([DialogHost.closeAll]), a sheet sliding away first, as the screens they were
 * opened over have gone; New song over its own sheet already open keeps it.
 */
internal fun CampfireViewModel.openAppLink(
    link: String,
    clipboard: ClipboardTextReader,
    renamedSetlists: suspend () -> Map<String, String> = { emptyMap() },
    accepted: Set<LinkRefusal> = emptySet(),
) {
    val path = AppLinks.pathOf(link) ?: return
    val action = BrowserRoutes.LinkAction.of(path)
    // The first segment alone, which names a screen: the rest may name a song.
    println("App link opened: ${action?.name ?: path.substringBefore('/').ifEmpty { "home" }}")
    viewModelScope.launch {
        val isOnSetlists = navigator.backStack.lastOrNull() == CampfireDestination.Setlists
        var revealedSetlist: String? = null
        val refusal = launchState.navigateToLink(
            loss = {
                val isFormKept = action == BrowserRoutes.LinkAction.NEW_SONG && dialogHost.visibleDialog.value == DialogType.NewSong
                linkLossOf(
                    report = importReportState.importReport.value,
                    hasUnsavedForm = dialogHost.overlayState.hasUnsavedForm && !isFormKept,
                    accepted = accepted,
                )
            },
        ) { songs, setlists, isPerformanceModeEnabled ->
            val current = navigator.navigationState
            fun resolve(path: String) = BrowserRoutes
                .resolve(path = path, songs = songs, setlists = setlists, current = current, isPerformanceModeEnabled = isPerformanceModeEnabled)
                ?.also { revealedSetlist = BrowserRoutes.setlistToRevealOf(path = path, setlists = setlists) }
            resolve(path) ?: run {
                println("App link names nothing in the library")
                BrowserRoutes.fallbackPathsOf(path = path, renamedSetlists = renamedSetlists()).firstNotNullOfOrNull(::resolve)
            }
        }
        if (refusal != null) {
            println("App link not followed: ${refusal.name.lowercase()}")
            return@launch askToLeaveForLink(refusal) { openAppLink(link, clipboard, renamedSetlists, accepted + refusal) }
        }
        val openDialog = dialogHost.visibleDialog.value
        val isNewSongOpen = action == BrowserRoutes.LinkAction.NEW_SONG && openDialog == DialogType.NewSong
        if (openDialog != null && !isNewSongOpen) {
            println("App link closes the dialogs open")
            dialogHost.closeAll()
        }
        revealedSetlist?.let { fileName ->
            if (navigator.backStack.lastOrNull() == CampfireDestination.Setlists) setlistsController.revealSetlist(fileName, isAnimated = isOnSetlists)
        }
        if (action == null || isNewSongOpen) return@launch
        launchState.isAppOnScreen.first { it }
        // Once the sheet has slid away: New song and Paste a song are offered over no dialog. Resumed from inside the
        // host's change, so the change is let finish first, its listeners seeing the sheet go before anything opens.
        if (openDialog != null) {
            dialogHost.visibleDialog.first { it == null }
            yield()
        }
        when (action) {
            BrowserRoutes.LinkAction.NEW_SONG -> {
                val isOffered = navigator.backStack.lastOrNull() == CampfireDestination.Songs && dialogHost.visibleDialog.value == null &&
                    !preferencesController.isPerformanceModeEnabled.value && !songSelection.isSongSelecting
                if (isOffered) dialogHost.showDialog(DialogType.NewSong) else println("App link's new song not offered here")
            }

            BrowserRoutes.LinkAction.PASTE_SONG -> if (pastedSongController.isNewSongPasteAvailable) {
                pastedSongController.newSongFromClipboard(clipboard)
            } else {
                println("App link's paste not offered here")
            }
        }
    }
}

/**
 * Asks before what [refusal] names is lost to an app link, once the app is on screen, and has the link followed ([follow])
 * when the reader lets go of it. A first run's onboarding is finished before anything else, so over that nothing is asked.
 */
private suspend fun CampfireViewModel.askToLeaveForLink(refusal: LinkRefusal, follow: () -> Unit) {
    if (refusal == LinkRefusal.ONBOARDING || refusal == LinkRefusal.NOWHERE) return
    launchState.isAppOnScreen.first { it }
    if (refusal == LinkRefusal.UNSAVED_EDITOR_TEXT) {
        appExitController.requestToLeaveEditor(follow)
    } else {
        dialogHost.showDialog(DialogType.LeaveForLink(isImport = refusal == LinkRefusal.IMPORT, onConfirmed = follow))
    }
}
