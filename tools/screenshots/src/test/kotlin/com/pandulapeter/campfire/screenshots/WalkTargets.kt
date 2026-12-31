/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.screenshots

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.performTextInput
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.presentation.localization.AppLocale
import com.pandulapeter.campfire.presentation.localization.LocalizedStrings
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.log_dialog_copy_address
import com.pandulapeter.campfire.presentation.resources.page_link_paste
import com.pandulapeter.campfire.presentation.resources.settings_share_app
import com.pandulapeter.campfire.presentation.resources.song_details_auto_scroll_play
import com.pandulapeter.campfire.presentation.resources.songs_paste_from_clipboard
import com.pandulapeter.campfire.presentation.resources.tuner_open_settings
import com.pandulapeter.campfire.presentation.resources.tuner_open_sound_settings
import com.pandulapeter.campfire.presentation.resources.visual_paste_lyrics
import org.jetbrains.compose.resources.StringResource

/**
 * The controls the random walk never presses, as their labels read in every language the walk may switch to:
 * - reading the clipboard (Paste a song, a page link's Paste, Paste lyrics) answers off the test's clock, so that a seed
 *   would not take the same path twice;
 * - writing it (sharing the app where nothing can share, copying the log's address) asks AWT's system clipboard, which a
 *   headless JVM refuses;
 * - the tuner's way to the system's settings runs `open` or `rundll32` for real on a Mac or Windows;
 * - a song scrolling by itself awaits a frame forever, so the test never becomes idle again (`AutoScrollTest` drives it).
 *
 * One missed here is a harness failure, fixed here, never in the app.
 */
internal fun avoidedLabels(): Set<String> {
    val resources = listOf(
        Res.string.songs_paste_from_clipboard,
        Res.string.page_link_paste,
        Res.string.visual_paste_lyrics,
        Res.string.settings_share_app,
        Res.string.log_dialog_copy_address,
        Res.string.tuner_open_settings,
        Res.string.tuner_open_sound_settings,
        Res.string.song_details_auto_scroll_play,
    )
    return labelsOf(resources)
}

/** [resources] as they read in every language the walk may switch to. */
internal fun labelsOf(resources: List<StringResource>) = AppLanguage.entries.filter { it != AppLanguage.SYSTEM_DEFAULT }.flatMapTo(mutableSetOf()) { language ->
    val locale = AppLocale.findByCode(language.id)
    resources.map { LocalizedStrings.get(it, locale) }
}

/**
 * What the walk may press on the screen as it is, in the semantics tree's order so that a seed picks the same node on
 * the same screen: an enabled control that clicks or takes text, labelled by none of [avoided] and naming none of
 * [avoidedNames] (an attachment is opened by the system's own app), whose centre is in the window and above the keyboard
 * (a pager builds its next page out of sight, and a finger there would press the keyboard). Where dialogs or popups
 * hold some, only the topmost one's: a finger elsewhere reaches its scrim. Where none does (a tooltip), the screen's.
 */
internal fun AppTestScope.walkTargets(avoided: Set<String>, avoidedNames: Set<String>, extra: SemanticsMatcher? = null): List<SemanticsNode> {
    val pressable = SemanticsMatcher("pressable") { node ->
        (SemanticsActions.OnClick in node.config || SemanticsActions.SetText in node.config) &&
            SemanticsProperties.Disabled !in node.config &&
            node.labels().none { label -> label in avoided || avoidedNames.any { label.contains(it) } } &&
            isReachable(node)
    }.let { if (extra == null) it else it and extra }
    val inLayer = onAllNodes(pressable and hasAnyAncestor(isDialog() or isPopup())).fetchSemanticsNodes()
    return inLayer.ofTopLayer().ifEmpty { onAllNodes(pressable).fetchSemanticsNodes() }
}

/**
 * The field that what is typed goes into, on a keyboard or on the screen's, null where none does. Each dialog and popup keeps a
 * focus of its own, so a field stays focused under the sheet opened over it, which has the keys from then on, a field of its own
 * focused or not.
 */
internal fun AppTestScope.typedField(): SemanticsNode? {
    val layers = onAllNodes(isRoot()).fetchSemanticsNodes().map { it.id }
    val topDialog = onAllNodes(isDialog()).fetchSemanticsNodes().maxOfOrNull { layers.indexOf(it.rootId()) } ?: 0
    return focusedFields().filter { layers.indexOf(it.rootId()) >= topDialog }.ofTopLayer().singleOrNull()
}

/**
 * Types [text] at once where the platform's keyboard is attached, and fails where a field under [typedField] takes it instead. That
 * field may refuse the text, being full or for numbers only, and a covered one may change with it, being about the same song.
 */
internal fun AppTestScope.typeIntoField(text: String) {
    val field = checkNotNull(typedField()) { "No field is typed into." }
    val before = focusedFields().associate { it.id to it.text() }
    if (inputMethod.options == null) {
        // Compose attaches no keyboard to a field whose covering sheet had one and closed, until it is focused again.
        onNode(nodeWithId(field.id)).performTextInput(text)
    } else {
        runOnIdle { inputMethod.type(committed = text) }
        waitForIdle()
    }
    val after = onAllNodes(hasSetTextAction()).fetchSemanticsNodes().associate { it.id to it.text() }
    val hasTaken = field.id !in after || after[field.id] != before[field.id]
    val others = before.keys.filter { it != field.id && it in after && after[it] != before[it] }
    check(hasTaken || others.isEmpty()) { "What was typed into ${field.walkName()} went into another field with the focus, which now has ${others.map { after[it] }}." }
}

private fun AppTestScope.focusedFields() = onAllNodes(hasSetTextAction() and isFocused()).fetchSemanticsNodes()

private fun SemanticsNode.text() = config.getOrNull(SemanticsProperties.EditableText)?.text

/** Those of the layer opened last, whose nodes are listed after those of the layers it covers. */
private fun List<SemanticsNode>.ofTopLayer() = lastOrNull()?.rootId()?.let { top -> filter { it.rootId() == top } }.orEmpty()

private fun SemanticsNode.rootId(): Int = generateSequence(this) { it.parent }.last().id

/** The controls that scroll whose centre is in the window, a dialog's or a popup's first, as [walkTargets] picks. */
internal fun AppTestScope.scrollTargets(): List<SemanticsNode> {
    val scrolls = SemanticsMatcher("scrolls") { SemanticsActions.ScrollBy in it.config && isReachable(it) }
    val inLayer = onAllNodes(scrolls and hasAnyAncestor(isDialog() or isPopup())).fetchSemanticsNodes()
    return inLayer.ofTopLayer().ifEmpty { onAllNodes(scrolls).fetchSemanticsNodes() }
}

/** The node whose [SemanticsNode.id] is [id], for pressing what was picked, or finding that it has gone. */
internal fun nodeWithId(id: Int) = SemanticsMatcher("node $id") { it.id == id }

/** Everything [node] is read out as: its text, its content description, and its click's label. */
internal fun SemanticsNode.labels(): List<String> = listOfNotNull(
    config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text },
    config.getOrNull(SemanticsProperties.EditableText)?.text,
    config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(" "),
    config.getOrNull(SemanticsActions.OnClick)?.label,
)

/** How the walk's trail names [node]: what it reads as, and its role where it has one. */
internal fun SemanticsNode.walkName(): String {
    val label = labels().firstOrNull { it.isNotBlank() }?.replace('\n', ' ')?.take(MAX_LABEL_LENGTH)
    val role = config.getOrNull(SemanticsProperties.Role)
    return listOfNotNull(label?.let { "\"$it\"" }, role?.let { "($it)" }).joinToString(" ").ifEmpty { "a node without a label" }
}

private fun AppTestScope.isReachable(node: SemanticsNode): Boolean {
    // What a list has scrolled out of its view has no bounds left, and would be pressed in the window's corner.
    val bounds = node.boundsInWindow
    if (bounds.isEmpty) return false
    val center = bounds.center
    val bottom = windowSize.height - keyboardHeight.value
    return center.x >= 0 && center.y >= 0 && center.x < windowSize.width && center.y < bottom
}

private const val MAX_LABEL_LENGTH = 40
