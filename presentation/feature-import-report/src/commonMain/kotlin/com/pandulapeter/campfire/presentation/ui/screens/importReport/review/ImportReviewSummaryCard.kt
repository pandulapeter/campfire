/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.importReport.review

import com.pandulapeter.campfire.presentation.resources.import_newer_version
import com.pandulapeter.campfire.presentation.ui.components.WholeWordText
import com.pandulapeter.campfire.presentation.ui.screens.importReport.ReportNote
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.pluralTextResource
import com.pandulapeter.campfire.presentation.localization.grouped
import com.pandulapeter.campfire.presentation.localization.plainTextResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.import_files_not_read
import com.pandulapeter.campfire.presentation.resources.import_oversized
import com.pandulapeter.campfire.presentation.resources.import_review_already_there
import com.pandulapeter.campfire.presentation.resources.import_review_left_out_count
import com.pandulapeter.campfire.presentation.resources.import_review_name_taken_counts
import com.pandulapeter.campfire.presentation.resources.import_review_skipped
import com.pandulapeter.campfire.presentation.resources.import_review_summary_counts
import com.pandulapeter.campfire.presentation.resources.import_review_summary_counts_with_styles
import com.pandulapeter.campfire.presentation.resources.import_unopened_archives
import com.pandulapeter.campfire.presentation.resources.import_protected_documents
import com.pandulapeter.campfire.presentation.resources.import_sheet_music_documents
import com.pandulapeter.campfire.presentation.resources.import_unreadable_documents
import com.pandulapeter.campfire.presentation.ui.state.importing.ImportReviewSummary
import com.pandulapeter.campfire.presentation.ui.state.importing.hasEntriesToChoose
import org.jetbrains.compose.resources.PluralStringResource

/**
 * What Import will do with the ticks as they stand, at the top of the review: how many songs and setlists (and styles,
 * where the files hold any) it writes and how the names already taken are treated, then what it leaves alone and what
 * it cannot import. Which lines it has is the review's alone: one the ticks move is there, at zero too, wherever the
 * review has something it counts, so that a box ticked under the card never moves (`ImportReviewSummary.hasNameTaken`);
 * one they cannot move is left out at zero.
 * A count changing crossfades, and a line a joining batch brings or takes away unfolds or folds.
 */
@Composable
internal fun ImportReviewSummaryCard(
    modifier: Modifier = Modifier,
    summary: ImportReviewSummary,
) = Card(
    modifier = modifier,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
    ) {
        SummaryText(
            if (summary.hasStyles) {
                plainTextResource(
                    Res.string.import_review_summary_counts_with_styles,
                    summary.songCount.grouped(),
                    summary.setlistCount.grouped(),
                    summary.styleCount.grouped(),
                )
            } else {
                plainTextResource(Res.string.import_review_summary_counts, summary.songCount.grouped(), summary.setlistCount.grouped())
            },
        )
        SummaryLine(isVisible = summary.hasNameTaken) {
            SummaryText(plainTextResource(Res.string.import_review_name_taken_counts, summary.replacedCount.grouped(), summary.numberedCount.grouped()))
        }
        SummaryLine(isVisible = summary.alreadyThereCount > 0) {
            SummaryText(pluralTextResource(Res.plurals.import_review_already_there, summary.alreadyThereCount, summary.alreadyThereCount.grouped()))
        }
        SummaryLine(isVisible = summary.hasEntriesToChoose) {
            SummaryText(plainTextResource(Res.string.import_review_left_out_count, summary.leftOutCount.grouped()))
        }
        SummaryNote(Res.plurals.import_review_skipped, summary.skippedCount)
        SummaryNote(Res.plurals.import_newer_version, summary.newerVersionCount)
        SummaryNote(Res.plurals.import_oversized, summary.oversizedCount)
        SummaryNote(Res.plurals.import_unreadable_documents, summary.unreadableCount)
        SummaryNote(Res.plurals.import_protected_documents, summary.protectedCount)
        SummaryNote(Res.plurals.import_sheet_music_documents, summary.sheetMusicCount)
        SummaryNote(Res.plurals.import_unopened_archives, summary.unopenedCount)
        SummaryNote(Res.plurals.import_files_not_read, summary.notReadCount)
    }
}

/** A line under the first, its gap above it folding away with it so that nothing jumps once it is gone. */
@Composable
private fun SummaryLine(
    isVisible: Boolean,
    topPadding: Dp = 4.dp,
    content: @Composable () -> Unit,
) = AnimatedVisibility(
    visible = isVisible,
    enter = fadeIn() + expandVertically(),
    exit = fadeOut() + shrinkVertically(),
) {
    Box(modifier = Modifier.padding(top = topPadding)) { content() }
}

@Composable
private fun SummaryText(text: String) = AnimatedContent(
    targetState = text,
    transitionSpec = { fadeIn() togetherWith fadeOut() },
) {
    WholeWordText(text = it, style = MaterialTheme.typography.bodyLarge)
}

@Composable
private fun SummaryNote(text: PluralStringResource, count: Int) = SummaryLine(isVisible = count > 0, topPadding = 8.dp) {
    ReportNote(text = pluralTextResource(text, count, count.grouped()))
}
