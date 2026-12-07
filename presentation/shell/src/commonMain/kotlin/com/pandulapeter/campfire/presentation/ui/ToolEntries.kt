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
import androidx.navigation3.runtime.EntryProviderScope
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.screens.backing.BackingScreen
import com.pandulapeter.campfire.presentation.ui.screens.chords.ChordsScreen
import com.pandulapeter.campfire.presentation.ui.screens.metronome.MetronomeScreen
import com.pandulapeter.campfire.presentation.ui.screens.scales.ScalesScreen
import com.pandulapeter.campfire.presentation.ui.screens.tuner.TunerScreen
import com.pandulapeter.campfire.presentation.ui.settingsPage.PageWidthLayout

/**
 * The entries of the tools, the main screens the chrome can group behind its Tools item ([toolScreen] frames each with
 * the buttons that switch between them), in the order the Tools item lists them.
 */
internal fun EntryProviderScope<CampfireDestination>.toolEntries(
    viewModel: CampfireViewModel,
    metadata: Map<String, Any>,
    settingsLayout: PageWidthLayout,
    contentPadding: PaddingValues,
    topLevelScreen: @Composable (@Composable () -> Unit) -> Unit,
    toolScreen: @Composable (@Composable () -> Unit) -> Unit,
) {
    entry<CampfireDestination.Metronome>(metadata = metadata, clazzContentKey = { it.contentKey }) {
        topLevelScreen {
            toolScreen {
                MetronomeScreen(
                    holders = viewModel.metronomeHolders(),
                    layout = settingsLayout,
                    scrollPosition = viewModel.navigator.metronomeScrollPosition,
                    contentPadding = contentPadding,
                )
            }
        }
    }
    entry<CampfireDestination.Backing>(metadata = metadata, clazzContentKey = { it.contentKey }) {
        topLevelScreen {
            toolScreen {
                BackingScreen(
                    holders = viewModel.backingHolders(),
                    scrollPosition = viewModel.navigator.backingScrollPosition,
                    contentPadding = contentPadding,
                )
            }
        }
    }
    entry<CampfireDestination.Tuner>(metadata = metadata, clazzContentKey = { it.contentKey }) {
        topLevelScreen {
            toolScreen {
                TunerScreen(
                    holders = viewModel.tunerHolders(),
                    layout = settingsLayout,
                    scrollPosition = viewModel.navigator.tunerScrollPosition,
                    contentPadding = contentPadding,
                )
            }
        }
    }
    entry<CampfireDestination.Chords>(metadata = metadata, clazzContentKey = { it.contentKey }) {
        topLevelScreen {
            toolScreen {
                ChordsScreen(
                    holders = viewModel.chordsHolders(),
                    contentPadding = contentPadding,
                )
            }
        }
    }
    entry<CampfireDestination.Scales>(metadata = metadata, clazzContentKey = { it.contentKey }) {
        topLevelScreen {
            toolScreen {
                ScalesScreen(
                    holders = viewModel.scalesHolders(),
                    contentPadding = contentPadding,
                )
            }
        }
    }
}
