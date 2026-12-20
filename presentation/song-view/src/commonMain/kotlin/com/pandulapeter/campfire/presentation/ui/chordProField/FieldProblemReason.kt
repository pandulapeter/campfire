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
import com.pandulapeter.campfire.chordpro.edit.ChordProProblem
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.field_problem_bar_off_resolution
import com.pandulapeter.campfire.presentation.resources.field_problem_count_with_text
import com.pandulapeter.campfire.presentation.resources.field_problem_grid_shape_without_cells
import com.pandulapeter.campfire.presentation.resources.field_problem_line_outside_style
import com.pandulapeter.campfire.presentation.resources.field_problem_meter_not_filled
import com.pandulapeter.campfire.presentation.resources.field_problem_needs_newer_version
import com.pandulapeter.campfire.presentation.resources.field_problem_notation
import com.pandulapeter.campfire.presentation.resources.field_problem_plain_tab_repeat
import com.pandulapeter.campfire.presentation.resources.field_problem_repeat_left_open
import com.pandulapeter.campfire.presentation.resources.field_problem_repeat_without_start
import com.pandulapeter.campfire.presentation.resources.field_problem_reserved_grid_label
import com.pandulapeter.campfire.presentation.resources.field_problem_reserved_style_label
import com.pandulapeter.campfire.presentation.resources.field_problem_shadowed_grid
import com.pandulapeter.campfire.presentation.resources.field_problem_shadowed_style
import com.pandulapeter.campfire.presentation.resources.field_problem_stray_attribute
import com.pandulapeter.campfire.presentation.resources.field_problem_sung_chords_unmatched
import com.pandulapeter.campfire.presentation.resources.field_problem_tab_without_bar_lines
import com.pandulapeter.campfire.presentation.resources.field_problem_unclosed_quote
import com.pandulapeter.campfire.presentation.resources.field_problem_uneven_bar
import com.pandulapeter.campfire.presentation.resources.field_problem_uneven_tab_bar_lines
import com.pandulapeter.campfire.presentation.resources.field_problem_unknown_grid
import com.pandulapeter.campfire.presentation.resources.field_problem_unknown_style
import com.pandulapeter.campfire.presentation.resources.field_problem_unknown_instrument
import com.pandulapeter.campfire.presentation.resources.field_problem_unknown_tune_instrument
import com.pandulapeter.campfire.presentation.resources.field_problem_unnamed_tab_strings
import com.pandulapeter.campfire.presentation.resources.field_problem_unreadable_cell
import com.pandulapeter.campfire.presentation.resources.field_problem_unreadable_meter
import com.pandulapeter.campfire.presentation.resources.field_problem_unreadable_step
import com.pandulapeter.campfire.presentation.resources.field_problem_unreadable_tab_bar
import com.pandulapeter.campfire.presentation.resources.field_problem_unreadable_track
import com.pandulapeter.campfire.presentation.resources.field_problem_unsettled_tab_tuning

/** Why a stretch of the field is drawn in the error colour, worded for a musician; the notation engine's in its own words. */
@Composable
internal fun FieldProblem.Reason.text() = when (this) {
    is FieldProblem.Reason.Notation -> textResource(Res.string.field_problem_notation, message)
    is FieldProblem.Reason.ChordPro -> stringResource(
        when (kind) {
            ChordProProblem.Kind.UNKNOWN_INSTRUMENT -> Res.string.field_problem_unknown_instrument
            ChordProProblem.Kind.UNKNOWN_TUNE_INSTRUMENT -> Res.string.field_problem_unknown_tune_instrument
            ChordProProblem.Kind.UNREADABLE_STEP -> Res.string.field_problem_unreadable_step
            ChordProProblem.Kind.BAR_OFF_RESOLUTION -> Res.string.field_problem_bar_off_resolution
            ChordProProblem.Kind.METER_NOT_FILLED -> Res.string.field_problem_meter_not_filled
            ChordProProblem.Kind.NEEDS_NEWER_VERSION -> Res.string.field_problem_needs_newer_version
            ChordProProblem.Kind.UNREADABLE_METER -> Res.string.field_problem_unreadable_meter
            ChordProProblem.Kind.UNREADABLE_TRACK -> Res.string.field_problem_unreadable_track
            ChordProProblem.Kind.LINE_OUTSIDE_STYLE -> Res.string.field_problem_line_outside_style
            ChordProProblem.Kind.UNREADABLE_CELL -> Res.string.field_problem_unreadable_cell
            ChordProProblem.Kind.REPEAT_LEFT_OPEN -> Res.string.field_problem_repeat_left_open
            ChordProProblem.Kind.REPEAT_WITHOUT_START -> Res.string.field_problem_repeat_without_start
            ChordProProblem.Kind.COUNT_WITH_TEXT -> Res.string.field_problem_count_with_text
            ChordProProblem.Kind.STRAY_ATTRIBUTE -> Res.string.field_problem_stray_attribute
            ChordProProblem.Kind.UNCLOSED_QUOTE -> Res.string.field_problem_unclosed_quote
            ChordProProblem.Kind.GRID_SHAPE_WITHOUT_CELLS -> Res.string.field_problem_grid_shape_without_cells
            ChordProProblem.Kind.UNEVEN_BAR -> Res.string.field_problem_uneven_bar
            ChordProProblem.Kind.SUNG_CHORDS_UNMATCHED -> Res.string.field_problem_sung_chords_unmatched
            ChordProProblem.Kind.RESERVED_GRID_LABEL -> Res.string.field_problem_reserved_grid_label
            ChordProProblem.Kind.RESERVED_STYLE_LABEL -> Res.string.field_problem_reserved_style_label
            ChordProProblem.Kind.UNKNOWN_GRID -> Res.string.field_problem_unknown_grid
            ChordProProblem.Kind.SHADOWED_GRID -> Res.string.field_problem_shadowed_grid
            ChordProProblem.Kind.UNKNOWN_STYLE -> Res.string.field_problem_unknown_style
            ChordProProblem.Kind.SHADOWED_STYLE -> Res.string.field_problem_shadowed_style
            ChordProProblem.Kind.UNREADABLE_TAB_BAR -> Res.string.field_problem_unreadable_tab_bar
            ChordProProblem.Kind.TAB_WITHOUT_BAR_LINES -> Res.string.field_problem_tab_without_bar_lines
            ChordProProblem.Kind.UNEVEN_TAB_BAR_LINES -> Res.string.field_problem_uneven_tab_bar_lines
            ChordProProblem.Kind.UNNAMED_TAB_STRINGS -> Res.string.field_problem_unnamed_tab_strings
            ChordProProblem.Kind.UNSETTLED_TAB_TUNING -> Res.string.field_problem_unsettled_tab_tuning
            ChordProProblem.Kind.PLAIN_TAB_REPEAT -> Res.string.field_problem_plain_tab_repeat
        },
    )
}
