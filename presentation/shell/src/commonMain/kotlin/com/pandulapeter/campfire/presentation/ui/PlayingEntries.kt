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

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.navigation3.runtime.EntryProviderScope
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.screens.backing.BackingScreen
import com.pandulapeter.campfire.presentation.ui.screens.chords.ChordsScreen
import com.pandulapeter.campfire.presentation.ui.screens.metronome.MetronomeScreen
import com.pandulapeter.campfire.presentation.ui.screens.scales.ScalesScreen
import com.pandulapeter.campfire.presentation.ui.screens.tuner.TunerScreen
import com.pandulapeter.campfire.presentation.ui.settingsPage.PageWidthLayout

/**
 * The entries of the main screens played along with: the Backing screen, a main screen of its own, then the tools, the
 * ones the chrome can group behind its Tools item ([toolScreen] frames each with the buttons that switch between them),
 * in the order the Tools item lists them.
 *
 * What changes with the window ([settingsLayout], [contentPadding]) arrives as states read inside the entries. Built
 * here, outside the composition, an entry's content is a new lambda each time that nothing tracks, and Navigation 3 goes
 * on composing the one it first had: a value it captured would stay as it was when the screen was opened, the insets of
 * the orientation before a rotation among them, while [toolScreen] around it is recomposed with the new ones.
 */
internal fun EntryProviderScope<CampfireDestination>.playingEntries(
    viewModel: CampfireViewModel,
    metadata: Map<String, Any>,
    settingsLayout: State<PageWidthLayout>,
    contentPadding: State<PaddingValues>,
    topLevelScreen: @Composable (@Composable () -> Unit) -> Unit,
    toolScreen: @Composable (@Composable () -> Unit) -> Unit,
) {
    entry<CampfireDestination.Backing>(metadata = metadata, clazzContentKey = { it.contentKey }) {
        topLevelScreen {
            BackingScreen(
                holders = viewModel.backingHolders(),
                scrollPosition = viewModel.navigator.backingScrollPosition,
                contentPadding = contentPadding.value,
            )
        }
    }
    entry<CampfireDestination.Metronome>(metadata = metadata, clazzContentKey = { it.contentKey }) {
        topLevelScreen {
            toolScreen {
                MetronomeScreen(
                    holders = viewModel.metronomeHolders(),
                    layout = settingsLayout.value,
                    scrollPosition = viewModel.navigator.metronomeScrollPosition,
                    contentPadding = contentPadding.value,
                )
            }
        }
    }
    entry<CampfireDestination.Tuner>(metadata = metadata, clazzContentKey = { it.contentKey }) {
        topLevelScreen {
            toolScreen {
                TunerScreen(
                    holders = viewModel.tunerHolders(),
                    layout = settingsLayout.value,
                    scrollPosition = viewModel.navigator.tunerScrollPosition,
                    contentPadding = contentPadding.value,
                )
            }
        }
    }
    entry<CampfireDestination.Chords>(metadata = metadata, clazzContentKey = { it.contentKey }) {
        topLevelScreen {
            toolScreen {
                ChordsScreen(
                    holders = viewModel.chordsHolders(),
                    contentPadding = contentPadding.value,
                )
            }
        }
    }
    entry<CampfireDestination.Scales>(metadata = metadata, clazzContentKey = { it.contentKey }) {
        topLevelScreen {
            toolScreen {
                ScalesScreen(
                    holders = viewModel.scalesHolders(),
                    contentPadding = contentPadding.value,
                )
            }
        }
    }
}
