/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_content_paste
import com.pandulapeter.campfire.presentation.resources.paste_clipboard_empty
import com.pandulapeter.campfire.presentation.resources.visual_paste_lyrics
import com.pandulapeter.campfire.presentation.ui.chart.SectionAction
import com.pandulapeter.campfire.presentation.ui.platform.ClipboardText
import com.pandulapeter.campfire.presentation.ui.platform.rememberClipboardTextReader
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsMessage
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource

/**
 * Paste lyrics, under a song's empty section while the song has no line at all: the words copied from a web page or a
 * message put into the song as a paste into its line would be ([onPasted]), for a player who has the words and not yet
 * the chords. The clipboard is read only at the press, as the app reads it elsewhere, since on iOS and the web reading
 * it can ask first; an empty clipboard or a refusal is said under the button.
 */
@Composable
internal fun PasteLyricsButton(onPasted: (String) -> Unit) = Column(modifier = Modifier.padding(top = 8.dp)) {
    val reader = rememberClipboardTextReader()
    val scope = rememberCoroutineScope()
    var notice by remember { mutableStateOf<StringResource?>(null) }
    var shownNotice by remember { mutableStateOf<StringResource?>(null) }
    SectionAction(
        icon = Res.drawable.ic_content_paste,
        label = Res.string.visual_paste_lyrics,
        onClick = {
            scope.launch {
                when (val clipboard = reader.read()) {
                    is ClipboardText.Text -> {
                        notice = null
                        onPasted(clipboard.value)
                    }
                    ClipboardText.None -> {
                        println("Visual lyrics not pasted: nothing to paste")
                        notice = Res.string.paste_clipboard_empty
                    }
                    is ClipboardText.Refused -> {
                        println("Visual lyrics not pasted: refused")
                        notice = clipboard.message
                    }
                }
                notice?.let { shownNotice = it }
            }
        },
    )
    // The last notice is kept while it slides away, so its text does not go first.
    AnimatedVisibility(visible = notice != null) {
        shownNotice?.let { SettingsMessage(text = stringResource(it), isAnnounced = true) }
    }
}
