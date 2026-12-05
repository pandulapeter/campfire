/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performSemanticsAction
import com.pandulapeter.campfire.screenshots.AppTestScope
import org.jetbrains.compose.resources.StringResource
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import javax.imageio.ImageIO

/** The name the library keeps [bytes] under: 16 hex digits of its SHA-256 and its extension. */
internal fun libraryName(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }.take(16) + ".png"

/** Selects the entry of the Image button's menu called [source], once the menu is up. */
@OptIn(ExperimentalTestApi::class)
internal fun AppTestScope.pickFrom(source: StringResource) {
    val entry = hasText(string(source)) and hasClickAction()
    waitUntil(timeoutMillis = EDITOR_TIMEOUT_MILLIS) { onAllNodes(entry).fetchSemanticsNodes().isNotEmpty() }
    onNode(entry).performSemanticsAction(SemanticsActions.OnClick)
}

/** The editor's text, empty while there is no editor yet. */
internal fun AppTestScope.fieldText() = onAllNodes(hasSetTextAction()).fetchSemanticsNodes().firstOrNull()
    ?.config?.let { if (SemanticsProperties.EditableText in it) it[SemanticsProperties.EditableText].text else null }.orEmpty()

/** A small PNG of a few colours, as a photo of a chart would be. */
internal fun png(blue: Int = 90) = ByteArrayOutputStream().also { output ->
    val image = BufferedImage(120, 80, BufferedImage.TYPE_INT_RGB)
    for (y in 0 until 80) for (x in 0 until 120) image.setRGB(x, y, Color(x * 2, y * 3, blue).rgb)
    ImageIO.write(image, "png", output)
}.toByteArray()

internal const val EDITOR_TIMEOUT_MILLIS = 10_000L
