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

import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent.Change
import com.pandulapeter.campfire.chordpro.model.ChordProLine.Lyrics.Formatting
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_bar_more
import com.pandulapeter.campfire.presentation.resources.ic_more
import com.pandulapeter.campfire.presentation.resources.song_editor_format_bold
import com.pandulapeter.campfire.presentation.resources.song_editor_format_italic
import com.pandulapeter.campfire.presentation.resources.song_editor_format_underline
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_chord_color
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_text_color
import com.pandulapeter.campfire.presentation.resources.visual_delete_line
import com.pandulapeter.campfire.presentation.resources.visual_duplicate_line
import com.pandulapeter.campfire.presentation.resources.visual_new_section_here
import com.pandulapeter.campfire.presentation.ui.chordProToolbar.CHORDPRO_COLOR_NAMES
import com.pandulapeter.campfire.presentation.ui.components.CampfireIconButton
import com.pandulapeter.campfire.presentation.ui.components.menu.CampfireMenuItem
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenu
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenuState
import com.pandulapeter.campfire.presentation.ui.components.menu.rememberOverflowMenuState
import org.jetbrains.compose.resources.painterResource

/**
 * More, the last of a line's actions on the Visual pane ([TypedLineActions]): a dropdown of what is wanted less often than
 * the row's own. Bold, Italic, and Underline where the line's words are typed into ([isStyled]: over the words selected,
 * else the whole line), Text color and Chord color (each a popup of the nine colours the quick buttons offer, opened from the
 * same button as its entry is picked), all through [onFormatted]; New section from here (where the line can start one,
 * [onSectionSplit]: the popup of kinds, [LyricSectionKindMenu]), Duplicate line ([onDuplicated]), and Delete line ([onDeleted]). Neither the menus nor
 * their entries take the focus, which would end the line's typing and lose its selection.
 */
@Composable
internal fun LineMoreMenu(
    modifier: Modifier,
    onFormatted: (LineFormat) -> Unit,
    isStyled: Boolean,
    onSectionSplit: ((environment: String, label: String?) -> Unit)?,
    onDuplicated: () -> Unit,
    onDeleted: () -> Unit,
) {
    val kinds = rememberOverflowMenuState()
    val textColors = rememberOverflowMenuState()
    val chordColors = rememberOverflowMenuState()
    val menu = @Composable {
        val item = Modifier.focusProperties { canFocus = false }
        OverflowMenu(
            isFocusable = false,
            button = { open ->
                CampfireIconButton(
                    modifier = modifier,
                    icon = painterResource(Res.drawable.ic_more),
                    label = stringResource(Res.string.backing_bar_more),
                    onClick = open,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(),
                )
            },
        ) { select ->
            if (isStyled) {
                STYLES.forEach { (style, name) ->
                    CampfireMenuItem(modifier = item, text = stringResource(name), onClick = { select { onFormatted(LineFormat.Styled(style)) } })
                }
            }
            CampfireMenuItem(modifier = item, text = stringResource(Res.string.song_editor_insert_text_color), onClick = { select(textColors::open) })
            CampfireMenuItem(modifier = item, text = stringResource(Res.string.song_editor_insert_chord_color), onClick = { select(chordColors::open) })
            if (onSectionSplit != null) {
                CampfireMenuItem(modifier = item, text = stringResource(Res.string.visual_new_section_here), onClick = { select(kinds::open) })
            }
            CampfireMenuItem(modifier = item, text = stringResource(Res.string.visual_duplicate_line), onClick = { select(onDuplicated) })
            CampfireMenuItem(modifier = item, text = stringResource(Res.string.visual_delete_line), onClick = { select(onDeleted) })
        }
    }
    val colored = @Composable {
        LineColorMenu(state = textColors, setting = Change.Setting.TEXT_COLOR, onFormatted = onFormatted) {
            LineColorMenu(state = chordColors, setting = Change.Setting.CHORD_COLOR, onFormatted = onFormatted) { menu() }
        }
    }
    if (onSectionSplit == null) {
        colored()
    } else {
        LyricSectionKindMenu(state = kinds, button = { colored() }, onPicked = onSectionSplit, onChorusRepeated = null, isFocusable = false)
    }
}

/** The popup of the nine colours ([CHORDPRO_COLOR_NAMES]) the line is set in for [setting], opened by another menu's entry over [button]. */
@Composable
private fun LineColorMenu(
    state: OverflowMenuState,
    setting: Change.Setting,
    onFormatted: (LineFormat) -> Unit,
    button: @Composable () -> Unit,
) = OverflowMenu(state = state, isFocusable = false, button = { button() }) { select ->
    val item = Modifier.focusProperties { canFocus = false }
    CHORDPRO_COLOR_NAMES.forEach { (name, color) ->
        CampfireMenuItem(modifier = item, text = stringResource(name), onClick = { select { onFormatted(LineFormat.Colored(setting, color)) } })
    }
}

private val STYLES = listOf(
    Formatting.Style.BOLD to Res.string.song_editor_format_bold,
    Formatting.Style.ITALIC to Res.string.song_editor_format_italic,
    Formatting.Style.UNDERLINE to Res.string.song_editor_format_underline,
)
