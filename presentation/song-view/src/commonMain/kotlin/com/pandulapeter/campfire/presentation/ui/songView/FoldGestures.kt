/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import com.pandulapeter.campfire.presentation.ui.components.list.onContextClick
import com.pandulapeter.campfire.presentation.ui.songView.model.FoldToggle

/**
 * What a fold's header ([content]) is pressed by: a click or a tap folds or unfolds it at once, and so does a right
 * click. On song details the header takes the tap for itself, so a tap on it never steps the song (the rest of the song
 * still does); where there is no [toggle] (performance mode, read only mode, the editor's Visual pane) the header takes nothing and a
 * tap on it steps the song as anywhere else.
 *
 * [content] is handed what to put on the header: the gestures above, or nothing where there is no [toggle].
 */
@Composable
internal fun FoldGestures(
    toggle: FoldToggle?,
    content: @Composable (header: Modifier) -> Unit,
) = content(if (toggle == null) Modifier else headerGestures(toggle))

/** A header's click, right click, and screen reader action. */
@Composable
private fun headerGestures(toggle: FoldToggle) = Modifier
    .onContextClick {
        println("Fold: toggled by a right click")
        toggle.onToggled()
    }
    .clickable(role = Role.Button) {
        println("Fold: toggled by a click")
        toggle.onToggled()
    }
