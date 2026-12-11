/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.chordpro.grid.GridSection
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingStyles
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.stylePicker.StylePickerSheet

/**
 * The style picker of a [section] (its sheet's Style pill): the song's style first, the default, which takes the
 * section's own style away, then every style of its meter, a copy of the one picked written for the section alone
 * ([BackingSession.pickForSection]). No New style: a section starts one from the style part, once it plays another.
 */
@Composable
internal fun SectionStylePicker(
    section: GridSection,
    reading: BackingDraftReading,
    styles: BackingStyles,
    session: BackingSession,
    onDismiss: () -> Unit,
) {
    val choices by styles.choices.collectAsStateWithLifecycle()
    val styleName = section.styleName?.takeUnless { it == reading.style?.name }
    StylePickerSheet(
        choices = choices,
        style = styleName?.let { name -> reading.styles.firstOrNull { it.name == name } },
        origin = session.draft.originOf(styleName),
        timeSignature = reading.timeSignatureOf(section.environment),
        normalizeForSearch = styles.normalizeForSearch,
        onPicked = { choice, tab -> session.pickForSection(section.environment, choice, tab) },
        onNewStyle = null,
        libraryStyles = styles,
        isSongsStylePicked = styleName == null,
        onSongsStylePicked = { session.pickForSection(section.environment, choice = null, tab = null) },
        onDismiss = onDismiss,
    )
}
