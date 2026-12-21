/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.importReport.finished

import com.pandulapeter.campfire.presentation.ui.components.SearchableText
import com.pandulapeter.campfire.presentation.ui.components.nameStyle
import com.pandulapeter.campfire.presentation.ui.components.CampfireIconButton
import com.pandulapeter.campfire.presentation.ui.components.CampfireListItem
import com.pandulapeter.campfire.presentation.ui.components.WarningCard
import com.pandulapeter.campfire.presentation.ui.screens.importReport.ImportFeatureWarning
import com.pandulapeter.campfire.presentation.ui.screens.importReport.ItemWidth
import com.pandulapeter.campfire.presentation.ui.screens.importReport.text
import com.pandulapeter.campfire.presentation.ui.screens.importReport.ReportNote
import com.pandulapeter.campfire.presentation.ui.screens.importReport.SectionTitle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.importing.ImportResult
import com.pandulapeter.campfire.presentation.localization.pluralTextResource
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.joinIsolated
import com.pandulapeter.campfire.presentation.localization.grouped
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.error_storage_full
import com.pandulapeter.campfire.presentation.resources.ic_edit
import com.pandulapeter.campfire.presentation.resources.import_files_empty
import com.pandulapeter.campfire.presentation.resources.import_report_clean
import com.pandulapeter.campfire.presentation.resources.import_report_converted
import com.pandulapeter.campfire.presentation.resources.import_report_edit
import com.pandulapeter.campfire.presentation.resources.import_report_left_out
import com.pandulapeter.campfire.presentation.resources.import_status_duplicates
import com.pandulapeter.campfire.presentation.resources.import_status_failed
import com.pandulapeter.campfire.presentation.resources.import_status_files_left_out
import com.pandulapeter.campfire.presentation.resources.import_review_attachments_left_out
import com.pandulapeter.campfire.presentation.resources.import_review_images_left_out
import com.pandulapeter.campfire.presentation.resources.import_status_oversized
import com.pandulapeter.campfire.presentation.resources.import_status_partial
import com.pandulapeter.campfire.presentation.resources.import_result_styles
import com.pandulapeter.campfire.presentation.resources.import_status_setlists
import com.pandulapeter.campfire.presentation.resources.import_status_skipped
import com.pandulapeter.campfire.presentation.resources.import_status_left_out
import com.pandulapeter.campfire.presentation.resources.import_status_songs
import com.pandulapeter.campfire.presentation.resources.import_status_unknown_failure
import com.pandulapeter.campfire.presentation.resources.import_status_unprocessed
import com.pandulapeter.campfire.presentation.resources.import_status_not_read
import com.pandulapeter.campfire.presentation.resources.import_status_unopened
import com.pandulapeter.campfire.presentation.resources.import_status_unreadable
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.painterResource

/** What the import came to in one sentence, above the files it is about. */
internal fun LazyListScope.finishedHeader(
    result: ImportResult?,
    warning: ImportFeatureWarning?,
) {
    item(key = "summary", contentType = "text") {
        val isError = result == null || result.isFailed
        Column(
            modifier = ItemWidth.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            warning?.let { WarningCard(text = it.text()) }
            if (result?.failure == ImportResult.Failure.NO_SPACE) {
                Text(
                    text = stringResource(Res.string.error_storage_full),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Text(
                text = stringResource(
                    when {
                        result == null -> Res.string.import_status_unknown_failure
                        result.isFailed -> Res.string.import_status_partial
                        result.isClean -> Res.string.import_report_clean
                        else -> Res.string.import_report_left_out
                    },
                ),
                style = MaterialTheme.typography.bodyLarge,
                color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

private val ImportResult.isClean
    get() = skippedFiles.isEmpty() && leftOutFileNames.isEmpty() && songsWithFilesLeftOut.isEmpty()

/**
 * Every section with a heading and a count, and its files under it. A song the library holds opens in a pager over
 * the songs of its section; one that was converted from another format says so, and opens in the editor from its own
 * button outside performance mode, since a conversion is a best attempt worth checking. With the songs switched off
 * there is nowhere to open one, and [onOpenSong] is null.
 */
internal fun LazyListScope.sections(
    sections: List<ImportReportSection>,
    isFiltered: Boolean,
    isPerformanceModeEnabled: Boolean,
    onOpenSong: ((songFileNames: List<String>, index: Int) -> Unit)?,
    onEditSong: (String) -> Unit,
) {
    if (isFiltered && sections.isEmpty()) {
        item(key = "empty", contentType = "text") {
            ReportNote(
                modifier = ItemWidth.animateItem().padding(horizontal = 16.dp, vertical = 16.dp),
                text = stringResource(Res.string.import_files_empty),
            )
        }
    }
    sections.forEach { section ->
        item(key = "header_${section.kind}", contentType = "header") {
            SectionTitle(
                modifier = ItemWidth.animateItem().padding(top = 8.dp),
                text = pluralTextResource(section.kind.label, section.rows.size, section.rows.size.grouped()),
            )
        }
        val songFileNames = section.rows.filter { it.isSong }.map { it.fileName }.distinct()
        items(
            items = section.rows,
            key = { row -> "${section.kind}_${row.key}" },
            contentType = { "row" },
        ) { row ->
            ImportReportRowItem(
                modifier = ItemWidth.animateItem(),
                row = row,
                canEdit = row.isConverted && row.isSong && !isPerformanceModeEnabled && onOpenSong != null,
                onClick = if (row.isSong && onOpenSong != null) {
                    { onOpenSong(songFileNames, songFileNames.indexOf(row.fileName).coerceAtLeast(0)) }
                } else {
                    null
                },
                onEdit = { onEditSong(row.fileName) },
            )
        }
    }
}

@Composable
private fun ImportReportRowItem(
    modifier: Modifier = Modifier,
    row: ImportReportRow,
    canEdit: Boolean,
    onClick: (() -> Unit)?,
    onEdit: () -> Unit,
) = CampfireListItem(
    modifier = modifier,
    onClick = onClick,
    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    headlineContent = {
        SearchableText(
            text = row.title ?: row.fileName,
            style = nameStyle(row.title ?: row.fileName),
            maxLines = 1,
            overflow = if (row.title == null) TextOverflow.MiddleEllipsis else TextOverflow.Ellipsis,
        )
    },
    supportingContent = listOfNotNull(
        row.subtitle,
        if (row.isConverted) stringResource(Res.string.import_report_converted) else null,
        row.leftOutPictureCount.takeIf { it > 0 }?.let { count -> pluralTextResource(Res.plurals.import_review_images_left_out, count, count.grouped()) },
        row.leftOutAttachmentCount.takeIf { it > 0 }?.let { count ->
            pluralTextResource(Res.plurals.import_review_attachments_left_out, count, count.grouped())
        },
    ).takeIf { it.isNotEmpty() }?.let { lines ->
        {
            SearchableText(
                text = lines.joinIsolated(" · "),
                searched = row.subtitle.orEmpty(),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    },
    trailingContent = if (canEdit) {
        {
            CampfireIconButton(
                icon = painterResource(Res.drawable.ic_edit),
                label = stringResource(Res.string.import_report_edit),
                onClick = onEdit,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        null
    },
)

private val ImportReportSection.Kind.label: PluralStringResource
    get() = when (this) {
        ImportReportSection.Kind.FAILED -> Res.plurals.import_status_failed
        ImportReportSection.Kind.UNPROCESSED -> Res.plurals.import_status_unprocessed
        ImportReportSection.Kind.LEFT_OUT -> Res.plurals.import_status_left_out
        ImportReportSection.Kind.SKIPPED -> Res.plurals.import_status_skipped
        ImportReportSection.Kind.OVERSIZED -> Res.plurals.import_status_oversized
        ImportReportSection.Kind.UNREADABLE -> Res.plurals.import_status_unreadable
        ImportReportSection.Kind.UNOPENED -> Res.plurals.import_status_unopened
        ImportReportSection.Kind.NOT_READ -> Res.plurals.import_status_not_read
        ImportReportSection.Kind.FILES_LEFT_OUT -> Res.plurals.import_status_files_left_out
        ImportReportSection.Kind.SONGS -> Res.plurals.import_status_songs
        ImportReportSection.Kind.SETLISTS -> Res.plurals.import_status_setlists
        ImportReportSection.Kind.STYLES -> Res.plurals.import_result_styles
        ImportReportSection.Kind.DUPLICATES -> Res.plurals.import_status_duplicates
    }
