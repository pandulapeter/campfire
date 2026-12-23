/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.deletion

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.deletion.RecentlyDeleted
import com.pandulapeter.campfire.presentation.localization.grouped
import com.pandulapeter.campfire.presentation.localization.joinIsolated
import com.pandulapeter.campfire.presentation.localization.pluralTextResource
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.delete
import com.pandulapeter.campfire.presentation.resources.ic_delete
import com.pandulapeter.campfire.presentation.resources.ic_undo
import com.pandulapeter.campfire.presentation.resources.recently_deleted
import com.pandulapeter.campfire.presentation.resources.recently_deleted_delete_all
import com.pandulapeter.campfire.presentation.resources.recently_deleted_note
import com.pandulapeter.campfire.presentation.resources.recently_deleted_restore
import com.pandulapeter.campfire.presentation.resources.recently_deleted_setlist
import com.pandulapeter.campfire.presentation.resources.recently_deleted_song
import com.pandulapeter.campfire.presentation.resources.setlists_countdown_days_ago
import com.pandulapeter.campfire.presentation.resources.setlists_countdown_today
import com.pandulapeter.campfire.presentation.resources.setlists_countdown_yesterday
import com.pandulapeter.campfire.presentation.ui.components.ActionListItem
import com.pandulapeter.campfire.presentation.ui.components.CampfireIconButton
import com.pandulapeter.campfire.presentation.ui.components.CampfireListItem
import com.pandulapeter.campfire.presentation.ui.components.RelativeDay
import com.pandulapeter.campfire.presentation.ui.components.RemoveButton
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import com.pandulapeter.campfire.presentation.ui.components.list.listItemAnimation
import com.pandulapeter.campfire.presentation.ui.components.relativeDay
import com.pandulapeter.campfire.presentation.ui.components.rememberToday
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.CampfireBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor
import com.pandulapeter.campfire.presentation.ui.state.deletion.RecentlyDeletedController
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.painterResource
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/** What was deleted on this device in the last 30 days, the latest first. The sheet goes with the last of them. */
@Composable
fun RecentlyDeletedSheet(
    controller: RecentlyDeletedController,
    showDialog: (DialogType) -> Unit,
    onDismiss: () -> Unit,
) = CampfireBottomSheet(
    title = stringResource(Res.string.recently_deleted),
    onDismiss = onDismiss,
) { contentPadding ->
    val items by controller.items.collectAsStateWithLifecycle()
    val restoringIds by controller.restoringIds.collectAsStateWithLifecycle()
    var hasShownEntries by remember { mutableStateOf(false) }
    LaunchedEffect(items.entries.isEmpty()) { if (items.entries.isNotEmpty()) hasShownEntries = true else if (hasShownEntries) close() }
    val listState = rememberLazyListState()
    LazyColumn(
        modifier = Modifier
            .weight(1f, fill = false)
            .fillMaxWidth()
            .fadingTopEdge(listState, sheetContainerColor()),
        state = listState,
        contentPadding = contentPadding,
    ) {
        item(key = "note") {
            Text(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                text = stringResource(Res.string.recently_deleted_note),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        items(items.entries, key = { it.id }) { entry ->
            RecentlyDeletedItem(
                modifier = listItemAnimation(listState),
                entry = entry,
                isEnabled = entry.id !in restoringIds,
                onRestore = { controller.restore(entry) },
                onDelete = { showDialog(DialogType.ForgetDeleted(id = entry.id, title = entry.title)) },
            )
        }
        if (items.entries.isNotEmpty()) {
            item(key = "delete_all") {
                ActionListItem(
                    modifier = listItemAnimation(listState),
                    title = stringResource(Res.string.recently_deleted_delete_all),
                    icon = painterResource(Res.drawable.ic_delete),
                    isEnabled = restoringIds.isEmpty(),
                    isEmphasized = false,
                    onClick = { showDialog(DialogType.ForgetDeleted(id = null, title = "")) },
                )
            }
        }
    }
}

/** One deletion, what it was and when, with its two ways out of the list. */
@Composable
private fun RecentlyDeletedItem(
    modifier: Modifier = Modifier,
    entry: RecentlyDeleted,
    isEnabled: Boolean,
    onRestore: () -> Unit,
    onDelete: () -> Unit,
) = Row(
    modifier = modifier,
    verticalAlignment = Alignment.CenterVertically,
) {
    CampfireListItem(
        modifier = Modifier.weight(1f),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = { Text(entry.title) },
        supportingContent = { Text(entry.descriptionParts().joinIsolated(" · ")) },
    )
    CampfireIconButton(
        icon = painterResource(Res.drawable.ic_undo),
        label = stringResource(Res.string.recently_deleted_restore),
        enabled = isEnabled,
        onClick = onRestore,
    )
    RemoveButton(
        modifier = Modifier.padding(end = 4.dp),
        label = stringResource(Res.string.delete),
        enabled = isEnabled,
        onClick = onDelete,
    )
}

@Composable
private fun RecentlyDeleted.descriptionParts() = when (this) {
    is RecentlyDeleted.Song -> listOf(stringResource(Res.string.recently_deleted_song), artist)
    is RecentlyDeleted.Setlist -> listOf(stringResource(Res.string.recently_deleted_setlist))
}.filter { it.isNotBlank() } + deletedDayText(deletedAt)

/** A day ahead of today's, which a clock set back since makes possible, is today's too. */
@OptIn(ExperimentalTime::class)
@Composable
private fun deletedDayText(deletedAt: Long): String {
    val today by rememberToday()
    val date = remember(deletedAt) { Instant.fromEpochMilliseconds(deletedAt).toLocalDateTime(TimeZone.currentSystemDefault()).date }
    return when (val day = relativeDay(date = date, today = today)) {
        RelativeDay.Yesterday -> stringResource(Res.string.setlists_countdown_yesterday)
        is RelativeDay.DaysAgo -> pluralTextResource(Res.plurals.setlists_countdown_days_ago, day.days, day.days.grouped())
        else -> stringResource(Res.string.setlists_countdown_today)
    }
}
