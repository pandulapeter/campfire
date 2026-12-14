/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProToolbar

import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_named_section
import com.pandulapeter.campfire.presentation.ui.sections.SectionKind
import com.pandulapeter.campfire.presentation.ui.sections.SectionPickerSheet

/**
 * What Named section opens: the shared section picker on Verse, the kind picked written as its environment and the name
 * typed as its label (`{start_of_verse: label="Verse 2, quiet"}`), where any other section button writes.
 */
@Composable
internal fun NamedSectionSheet(
    onInsert: (EditorInsertion) -> Unit,
    onDismiss: () -> Unit,
) {
    val title = stringResource(Res.string.song_editor_insert_named_section)
    SectionPickerSheet(
        title = title,
        kind = SectionKind.VERSE,
        name = "",
        isNameFocused = false,
        isKindTheName = false,
        onPicked = { kind, name ->
            val picked = kind ?: SectionKind.VERSE
            println("Editor: section inserted: ${picked.environment}, ${if (name == null) "unnamed" else "named"}")
            onInsert(EditorInsertion.songSection(label = title, name = picked.environment, sectionLabel = name))
        },
        onDismiss = onDismiss,
    )
}
