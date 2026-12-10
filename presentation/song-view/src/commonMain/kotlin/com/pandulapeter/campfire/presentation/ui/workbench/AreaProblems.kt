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

import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftAreas
import com.pandulapeter.campfire.presentation.ui.chordProField.FieldProblems

/**
 * [problems], found in the settled draft, as they stand in its [area]: those the area holds, at their places in its text,
 * which the field then carries over to what is typed since ([FieldProblems.problemsIn]).
 */
internal fun areaProblemsOf(problems: FieldProblems, area: BackingDraftAreas.Area): FieldProblems {
    val areas = BackingDraftAreas.split(problems.text)
    return FieldProblems(
        text = areas.textOf(area),
        problems = problems.problems.mapNotNull { problem -> areas.rangeIn(area, problem.range)?.let { problem.copy(range = it) } },
    )
}
