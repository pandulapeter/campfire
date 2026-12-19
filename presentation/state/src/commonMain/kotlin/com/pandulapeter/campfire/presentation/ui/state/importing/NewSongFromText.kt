/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.importing

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.data.model.importing.ImportPlan
import com.pandulapeter.campfire.presentation.ui.messages.Message

/**
 * The one song a plan comes to, where it is nothing but that song: no setlist with it, nothing left out, and no style the
 * library does not already hold as it is, since its preview or the song opened lists nothing else that Import would write.
 */
internal val ImportPlan.loneSong: ImportPlan.SongEntry?
    get() = songs.singleOrNull()?.takeIf {
        setlists.isEmpty() && skippedFiles.isEmpty() && hasNoStyleToWrite
    }

/** Whether every style the plan brings is one the library already holds as it is, so none of them is written. */
internal val ImportPlan.hasNoStyleToWrite get() = styles.all { it.status == ImportPlan.Status.IDENTICAL }

/**
 * The new song the plan of a pasted, dropped or shared text opens the editor on, or null where the plan is one song the
 * library already holds, which is opened rather than made again, or anything but one song, which is the import it would
 * be as a file. A song whose name is taken is a new song all the same: its first Save numbers the name.
 */
internal fun ImportPlan.newSongOf(): ImportPlan.SongEntry? = loneSong?.takeIf { it.status != ImportPlan.Status.IDENTICAL }

/** What says how the text of a new song the editor was opened on was read; null for one made of pictures, which was not. */
internal fun ImportPlan.SongEntry.newSongMessage(): Message? = if (isPictureSong) null else Message.NewSongFromText(
    isConverted = isConverted,
    hasChords = ChordProParser.summarize(text).hasChords,
    hasNotation = ChordProParser.parse(text).blocks.any { block -> block is ChordProBlock.Section && block.lines.any { it is ChordProLine.Verbatim } },
)
