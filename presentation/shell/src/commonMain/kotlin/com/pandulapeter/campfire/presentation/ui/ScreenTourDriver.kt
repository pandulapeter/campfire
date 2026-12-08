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

import androidx.compose.runtime.withFrameNanos
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.presentation.ui.components.menu.MenuTour
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenuState
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.state.importing.ImportReport
import kotlinx.coroutines.CancellationException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * Walks [viewModel] through [screenTourStops] the way [ScreenTour] says, through the navigator and the dialog host
 * rather than by pressing anything, so that the tour is the same in every build and on every platform. Waits are
 * counted in frames and bounded in time, never a fixed time: a stop appeared once it has been on top, with no
 * transition running, for a few frames in a row.
 */
internal class ScreenTourDriver(
    private val viewModel: CampfireViewModel,
    private val menuTour: MenuTour,
    private val recreate: suspend () -> Unit,
) {
    private val navigator get() = viewModel.navigator
    private val dialogHost get() = viewModel.dialogHost
    private var menuCount = 0

    suspend fun run(): ScreenTourResult {
        println("Screen tour started.")
        val dialogs = mutableListOf<DialogType>()
        var stopName = "the start"
        val failure = try {
            await("the library", LIBRARY_TIMEOUT) {
                !viewModel.libraryState.isLoading.value && viewModel.launchState.hasShownApp && !viewModel.importController.isImporting.value &&
                    viewModel.libraryState.allSongs.value.isNotEmpty() && viewModel.libraryState.setlists.value.isNotEmpty()
            }
            val song = viewModel.libraryState.allSongs.value.minBy { it.fileName }
            val setlist = viewModel.libraryState.setlists.value.minBy { it.fileName }
            val stops = screenTourStops(song = song, setlist = setlist)
            val untoured = untouredDestinations(stops.flatMap { it.stack })
            if (untoured.isNotEmpty()) throw ScreenTourFailure("$untoured left out of screenTourStops")
            stops.forEach { stop ->
                stopName = stop.name.orEmpty()
                visit(stop)
                stop.dialog?.let(dialogs::add)
            }
            leave()
            null
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            "$stopName: ${exception.message ?: exception::class.simpleName}"
        }
        println(if (failure == null) "Screen tour passed: every screen, ${dialogs.size} dialogs, and $menuCount menus." else "Screen tour failed at $failure")
        return ScreenTourResult(failure = failure, dialogs = dialogs)
    }

    private suspend fun visit(stop: ScreenTourStop) {
        closeDialogs()
        if (CampfireDestination.ImportReport in stop.stack) awaitImportUnderReview()
        val home = navigator.backStack.first()
        val stack = listOf(home) + stop.stack.filter { it != home }
        if (navigator.backStack.toList() != stack) {
            navigator.updateBackStack {
                clear()
                addAll(stack)
            }
        }
        val top = stack.last()
        awaitOnTop(top)
        if (top is CampfireDestination.EditBacking) {
            // A song with chords but no grid opens Edit backing under Chart from chords, a sheet counted as an overlay,
            // which would keep every menu of the screen under it counted as open; the tour answers it as a dismissal.
            await("Chart from chords offered or not") { viewModel.songBacking.edited.value != null }
            viewModel.songBacking.skipChart()
            await("Chart from chords dismissed") { !dialogHost.overlayState.isAnyMenuOpen }
        }
        val dialog = stop.dialog
        if (dialog == null) {
            val cover = CampfireDestination.SongDetails(songFileNames = viewModel.libraryState.allSongs.value.map { it.fileName }, setlistFileName = null, initialIndex = 0)
            navigator.updateBackStack { add(cover) }
            awaitOnTop(cover)
            navigator.popBackStack()
            awaitOnTop(top)
            recreate()
            awaitOnTop(top)
            openMenus(menuTour.menusSince(0))
        } else {
            val menusBefore = menuTour.count
            dialogHost.setVisibleDialog(dialog)
            awaitOpen(dialog)
            openMenus(menuTour.menusSince(menusBefore))
            recreate()
            awaitOpen(dialog)
        }
    }

    /**
     * Opens each of [menus] and waits for it to be drawn before closing it, since what a menu's popup gets wrong (an
     * unbounded measurement) fails only once it is measured. A stop's own menus only: a dialog's, not the screen's under it.
     */
    private suspend fun openMenus(menus: List<OverflowMenuState>) = menus.forEach { menu ->
        menuCount++
        menu.open()
        await("a menu") { dialogHost.overlayState.isAnyMenuOpen }
        menu.dismiss()
        await("a closed menu") { !dialogHost.overlayState.isAnyMenuOpen }
    }

    /** What an import does up to its review, which writes nothing before Import is pressed, for the stops over it. */
    private suspend fun awaitImportUnderReview() {
        if (viewModel.importReportState.report !is ImportReport.Review) {
            // The import's screen waits for what is in its way (the onboarding a stop before left on the stack).
            goHome()
            viewModel.importController.importFiles(screenTourImport.map { (name, text) -> ImportedFile(name = name, bytes = text.encodeToByteArray()) })
        }
        await("the import's review") {
            viewModel.importReportState.report is ImportReport.Review && navigator.backStack.lastOrNull() == CampfireDestination.ImportReport
        }
    }

    /** The tour leaves the app on its home screen, with the import it reviewed dropped. */
    private suspend fun leave() {
        closeDialogs()
        goHome()
    }

    private suspend fun goHome() {
        val home = navigator.backStack.first()
        navigator.updateBackStack {
            clear()
            add(home)
        }
        awaitOnTop(home)
    }

    private suspend fun closeDialogs() {
        dialogHost.setVisibleDialog(null)
        await("no dialog") { dialogHost.openDialogs.value.isEmpty() }
    }

    private suspend fun awaitOnTop(destination: CampfireDestination) = await(destination::class.simpleName.orEmpty()) {
        navigator.backStack.lastOrNull()?.contentKey == destination.contentKey && !navigator.isNavigationTransitionRunning
    }

    /** Compared by kind, since a sheet may update itself in place (a form's draft). */
    private suspend fun awaitOpen(dialog: DialogType) = await(dialog::class.simpleName.orEmpty()) {
        dialogHost.openDialogs.value.lastOrNull()?.let { it::class == dialog::class } == true
    }

    private suspend fun await(what: String, timeout: Duration = STEP_TIMEOUT, condition: () -> Boolean) {
        val start = TimeSource.Monotonic.markNow()
        var settledFrames = 0
        while (settledFrames < SETTLED_FRAMES) {
            if (start.elapsedNow() > timeout) throw ScreenTourFailure("$what did not appear in $timeout")
            withFrameNanos { }
            settledFrames = if (condition()) settledFrames + 1 else 0
        }
    }
}

private class ScreenTourFailure(message: String) : Exception(message)

private const val SETTLED_FRAMES = 3
private val STEP_TIMEOUT = 20.seconds
private val LIBRARY_TIMEOUT = 2.minutes
