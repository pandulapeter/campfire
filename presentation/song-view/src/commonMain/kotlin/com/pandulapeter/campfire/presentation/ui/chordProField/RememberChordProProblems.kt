/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProField

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * The problems of the backing lines and grids in [settledText] ([FieldProblems.readChordPro]), read off the main thread
 * once per version, as snapshot state for the field's output transformation: [settledText] is the text after typing
 * rests (the Backing draft's `settled`), so a half-typed line is not marked while it is typed. The last problems stay
 * until the next version's are read, carried over to the field's newer text by [FieldProblems.problemsIn]; null before
 * the first read.
 */
@Composable
fun rememberChordProProblems(settledText: String): () -> FieldProblems? {
    var problems by remember { mutableStateOf<FieldProblems?>(null) }
    LaunchedEffect(settledText) { problems = FieldProblems.readChordPro(settledText, tabPlayer = null) }
    return remember { { problems } }
}
