/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.backing

import com.pandulapeter.campfire.chordpro.backing.BackingStyle

/**
 * One opening of the time signature sheet, which its picks share: each refits the [styles] the sheet opened on (every
 * groove of the draft, the song's and the sections'), so that browsing meters cuts no step, and all of them are one undo
 * step, this opening (compared by identity) being their merge.
 */
internal class TimeSignatureSheetOpening(val styles: List<BackingStyle>)
