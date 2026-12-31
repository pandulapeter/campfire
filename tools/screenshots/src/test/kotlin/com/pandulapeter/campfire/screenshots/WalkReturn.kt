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

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.lifecycle.viewModelScope
import com.pandulapeter.campfire.presentation.ui.CampfireViewModel
import com.pandulapeter.campfire.presentation.ui.dialogs.savedDialogOf
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

/**
 * Has the system end the app in the background and the user go back to it from Recents, and fails where that is not what they
 * left: the screen, the unsaved text of its editor, the form sheet over it, and, on a main list as it is browsed, the rows
 * in sight, the list swiped up first, as one that comes back at its top says nothing where it was left there. Where a list
 * stood is among what the screens save, so without that it is to be at its top. An import on screen ends with the process,
 * which leaves the screen under it.
 *
 * @param areScreensSaved See [AppTestScope.kill].
 */
@OptIn(ExperimentalTestApi::class)
internal fun AppTestScope.returnFromRecents(areScreensSaved: Boolean) {
    // The editor reports what was typed a moment after its field shows it, and a write under way closes its form or opens an
    // editor as it ends, which may be between what is read here and what the app saves of itself.
    waitForIdle()
    waitUntil(timeoutMillis = WRITE_TIMEOUT_MILLIS) { !viewModel.isWriting() }
    waitForIdle()
    val left = viewModel.navigator.backStack.toList()
    val stack = left.filterNot { it == CampfireDestination.ImportReport || it is CampfireDestination.SongDetails && it.importPreview != null }
    val sheet = savedDialogOf(viewModel.dialogHost.openDialogs.value)
    if (browsedRows() != null) {
        onNode(hasScrollToIndexAction()).performTouchInput { swipeUp(startY = height * 0.8f, endY = height * 0.4f, durationMillis = SWIPE_MILLIS) }
        waitForIdle()
    }
    val rows = browsedRows()
    val typed = unsavedText()
    kill(isReturnedTo = true, areScreensSaved = areScreensSaved)
    waitUntil(timeoutMillis = WRITE_TIMEOUT_MILLIS) { viewModel.savedDialogRestorer.isSettled.value }
    waitForIdle()
    val restoredStack = viewModel.navigator.backStack.toList()
    check(restoredStack == stack) { "The app was left on $stack, and came back from Recents on $restoredStack" }
    if (stack != left) return
    val restoredText = unsavedText()
    check(restoredText == typed) { "The editor was left with the unsaved text $typed, and came back from Recents with $restoredText" }
    val restoredSheet = savedDialogOf(viewModel.dialogHost.openDialogs.value)
    check(restoredSheet == sheet) { "The app was left with the sheet $sheet, and came back from Recents with $restoredSheet" }
    if (rows == null) return
    val restoredRows = browsedRows()
    if (!areScreensSaved) {
        val scrolled = onNode(hasScrollToIndexAction()).fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()
        check(scrolled == 0f) { "The list started anew scrolled by $scrolled, at $restoredRows, after a return from Recents without what the screens saved" }
        return
    }
    check(restoredRows == rows) { "The list was left at $rows, and came back from Recents at $restoredRows" }
}

/** Whether anything the user asked to have written, the editor's text included, is not written yet. */
internal fun CampfireViewModel.isWriting(): Boolean {
    val writes = viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) { messageSink.awaitWrites() }
    return !writes.isCompleted.also { writes.cancel() } || editorSession.currentSaveJob?.isActive == true
}

/** What the editor on top holds that its file does not, null where nothing. */
private fun AppTestScope.unsavedText() = viewModel.editorSession.editorDraft.value
    ?.takeIf { viewModel.navigator.backStack.lastOrNull() is CampfireDestination.SongEditor && viewModel.editorSession.hasUnsavedEditorText() }

/**
 * What a main list has in sight and how far down each is, null where no such list is on top or a mode that ends with the
 * process (a selection, rearranging a setlist) or a search has changed it.
 */
@OptIn(ExperimentalTestApi::class)
private fun AppTestScope.browsedRows(): List<Pair<String, Float>>? {
    val isList = viewModel.navigator.backStack.lastOrNull().let { it == CampfireDestination.Songs || it == CampfireDestination.Setlists }
    val isBrowsed = viewModel.dialogHost.visibleDialog.value == null && viewModel.songSelection.selectedSongFileNames == null &&
        viewModel.setlistsController.reorderingSetlistFileName == null &&
        !viewModel.songListState.songsSearch.isOpen.value && !viewModel.setlistsController.setlistsSearch.isOpen.value
    if (!isList || !isBrowsed) return null
    // The list may keep a row it was scrolled past composed above its top, where none of it is seen.
    return onAllNodes(hasClickAction() and hasAnyAncestor(hasScrollToIndexAction())).fetchSemanticsNodes()
        .filterNot { it.boundsInRoot.isEmpty }
        .map { it.walkName() to it.positionInRoot.y }
}

private const val SWIPE_MILLIS = 500L
