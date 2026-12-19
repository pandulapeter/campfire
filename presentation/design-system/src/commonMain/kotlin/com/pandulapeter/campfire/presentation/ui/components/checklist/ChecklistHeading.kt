/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.checklist

import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.presentation.localization.joinIsolated
import com.pandulapeter.campfire.presentation.localization.grouped
import com.pandulapeter.campfire.presentation.localization.plainTextResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.checklist_hidden
import com.pandulapeter.campfire.presentation.resources.checklist_selected

/**
 * What heads the ticked items of a list, the same wherever several can be ticked: how many there are and, while a search
 * or a filter keeps some of them off the list ([hiddenCountOf]), how many of them that is, since what is done to the
 * selection is done to those too.
 */
@Composable
fun checklistHeading(checkedCount: Int, hiddenCount: Int): String {
    val checked = plainTextResource(Res.string.checklist_selected, checkedCount.grouped())
    return if (hiddenCount == 0) checked else listOf(checked, plainTextResource(Res.string.checklist_hidden, hiddenCount.grouped())).joinIsolated(" · ")
}

/** How many of [checkedKeys] are the [key] of none of [items], the ones listed. */
fun <T> hiddenCountOf(checkedKeys: Set<String>, items: Iterable<T>, key: (T) -> String): Int =
    if (checkedKeys.isEmpty()) 0 else checkedKeys.size - items.mapNotNullTo(hashSetOf()) { item -> key(item).takeIf { it in checkedKeys } }.size
