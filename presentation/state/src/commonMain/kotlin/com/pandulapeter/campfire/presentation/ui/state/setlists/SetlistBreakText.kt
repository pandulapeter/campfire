/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.setlists

import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.chordpro.ChordProDuration
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.presentation.localization.joinIsolated
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.setlists_break

/** What [setlistBreak] is called, a plain break where the user gave it no name, and how long it lasts. */
@Composable
fun setlistBreakText(setlistBreak: Setlist.Break) = setlistBreakText(setlistBreak, unnamed = stringResource(Res.string.setlists_break))

/** [setlistBreakText] with the word for a break nobody named ([unnamed]) read beforehand. */
fun setlistBreakText(setlistBreak: Setlist.Break, unnamed: String) =
    listOfNotNull(setlistBreak.title.ifBlank { unnamed }, setlistBreak.length?.let(ChordProDuration::format)).joinIsolated(" · ")
