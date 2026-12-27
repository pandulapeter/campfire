/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.importing

import androidx.compose.runtime.mutableStateListOf
import com.pandulapeter.campfire.chordpro.convert.PageTitle
import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.importing.StatedSong
import com.pandulapeter.campfire.data.model.share.SharedLink
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.paste_refused_web
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.platform.ClipboardText
import com.pandulapeter.campfire.presentation.ui.platform.SharedTextPayload
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class PastedSongControllerTest {

    private val backStack = mutableStateListOf<CampfireDestination>(CampfireDestination.Songs)
    private val isPerformanceModeEnabled = MutableStateFlow(false)
    private val queued = mutableListOf<Pair<List<ImportedFile>, Boolean>>()
    private val pages = mutableListOf<String>()
    private var isPageLoadingSupported = true
    private var pageLoadingSupportChecks = 0

    /** Off unless a test turns it on, so the tests of what a link is without it read as they did before pages were read. */
    private var isPageLoadingEnabled = false
    private val suggestions = mutableListOf<PageTitle?>()
    private val links = mutableListOf<SharedLink>()
    private val heldBySender = mutableListOf<Boolean>()
    private val importSettled = CompletableDeferred<Unit>()
    private lateinit var messageSink: MessageSink
    private lateinit var dialogHost: DialogHost

    private fun TestScope.controller(): PastedSongController {
        messageSink = MessageSink(backgroundScope)
        dialogHost = DialogHost(backgroundScope)
        return PastedSongController(
            scope = backgroundScope,
            messageSink = messageSink,
            dialogHost = dialogHost,
            backStack = backStack,
            isPerformanceModeEnabled = isPerformanceModeEnabled,
            enqueueImport = { request ->
                when (val source = request.source) {
                    is ImportSource.Files -> queued += source.files to request.isNewSongFromText
                    is ImportSource.Page -> pages += source.url
                    else -> error("Not a source a text becomes: $source")
                }
                suggestions += request.suggestion
                heldBySender += request.isHeldBySender
                importSettled
            },
            importSharedLink = { link, isHeldBySender ->
                links += link
                heldBySender += isHeldBySender
                importSettled
            },
            canLoadPages = {
                pageLoadingSupportChecks++
                isPageLoadingSupported
            },
            isPageLoadingEnabled = { isPageLoadingEnabled },
        )
    }

    private val messages get() = messageSink.messageQueue.value.map { it.value }

    @Test
    fun `a chord sheet is queued as a new song from a page named by its first line that is not chords`() = runTest {
        controller().newSongFromText("Am  C\nHello")
        val (files, isNewSongFromText) = queued.single()
        val file = files.single()
        assertEquals("hello.txt", file.name)
        assertEquals("Am  C\nHello", file.bytes.decodeToString())
        assertTrue(isNewSongFromText)
        assertTrue(file.isPageText)
    }

    @Test
    fun `an ABC tune is queued as a new song as a chord sheet is`() = runTest {
        val tune = "X:1\nT:Lantern Reel\nK:G\n\"G\"GABc|"
        controller().newSongFromText(tune)
        val (files, isNewSongFromText) = queued.single()
        assertEquals(tune, files.single().bytes.decodeToString())
        assertTrue(isNewSongFromText)
    }

    @Test
    fun `blank text - links alone and an oversized text are answered without an import`() = runTest {
        val controller = controller()
        controller.newSongFromText("  \n ")
        controller.newSongFromText("https://example.com/a\nhttps://example.com/b")
        controller.newSongFromText("a".repeat(ImportLimits.MAX_TEXT_FILE_SIZE.toInt() + 1))
        assertEquals(listOf(Message.ClipboardEmpty, Message.PastedOnlyLinks, Message.PastedTextTooLarge), messages)
        assertTrue(queued.isEmpty())
    }

    @Test
    fun `in read only mode a text is still a new song`() = runTest {
        isPerformanceModeEnabled.value = true
        controller().newSongFromText("Am  C\nHello")
        assertTrue(queued.single().second)
    }

    @Test
    fun `one shared text is a new song named by the share’s subject`() = runTest {
        controller().importSharedText(SharedTextPayload(texts = listOf("", "Am  C\nHello"), subject = "Page title"))
        val (files, isNewSongFromText) = queued.single()
        assertEquals("page_title.txt", files.single().name)
        assertTrue(isNewSongFromText)
    }

    @Test
    fun `the songs a shared page states go with its one text`() = runTest {
        val songs = listOf(StatedSong("Riverlight", "Dana Levi"))
        controller().importSharedText(SharedTextPayload(texts = listOf("Am  C\nHello"), subject = "Riverlight", statedSongs = songs))
        assertEquals(songs, queued.single().first.single().statedSongs)
    }

    @Test
    fun `a share’s subject is queued as the suggestion`() = runTest {
        val controller = controller()
        val subject = "Riverlight Chords by The Invented Band @ Ultimate-Guitar.Com"
        controller.importSharedText(SharedTextPayload(texts = listOf("Am  C\nHello"), subject = subject))
        controller.newSongFromText("Am  C\nHello")
        assertEquals(listOf(PageTitle(title = "Riverlight", artist = "The Invented Band"), null), suggestions)
    }

    @Test
    fun `several shared texts are one ordinary import of a file each`() = runTest {
        controller().importSharedText(SharedTextPayload(texts = listOf("Am\nOne", "C\nTwo"), subject = null))
        val (files, isNewSongFromText) = queued.single()
        assertEquals(listOf("one.txt", "two.txt"), files.map { it.name })
        assertFalse(isNewSongFromText)
        assertTrue(files.none { it.isPageText })
    }

    @Test
    fun `a shared page address names the switch that is off and several addresses are answered as links`() = runTest {
        val controller = controller()
        controller.importSharedText(SharedTextPayload(texts = listOf("https://example.com/song"), subject = "A page"))
        controller.importSharedText(SharedTextPayload(texts = listOf("https://example.com/a", "\nhttps://example.com/b"), subject = null))
        assertEquals(listOf(Message.PageLinksSwitchedOff, Message.SharedLinkNotImported), messages)
        assertTrue(queued.isEmpty())
    }

    @Test
    fun `a page title beside its address names the switch that is off - shared or pasted`() = runTest {
        val controller = controller()
        controller.importSharedText(SharedTextPayload(texts = listOf("Wonderwall – Oasis\nhttps://example.com/w"), subject = null))
        controller.newSongFromText("Wonderwall – Oasis\nhttps://example.com/w")
        assertEquals(listOf(Message.PageLinksSwitchedOff, Message.PageLinksSwitchedOff), messages)
        assertTrue(queued.isEmpty())
    }

    @Test
    fun `a share answered with a sentence has settled at once`() = runTest {
        val settled = controller().importSharedText(SharedTextPayload(texts = listOf("https://example.com/song"), subject = null))
        assertTrue(settled.isCompleted)
    }

    @Test
    fun `a share of one song settles when its import does`() = runTest {
        val settled = controller().importSharedText(SharedTextPayload(texts = listOf("Am  C\nHello"), subject = null))
        assertSame(importSettled, settled)
    }

    @Test
    fun `a share its sender still holds is queued as held whatever it becomes`() = runTest {
        isPageLoadingEnabled = true
        val controller = controller()
        listOf(
            listOf("Am  C\nHello"),
            listOf("Am\nOne", "C\nTwo"),
            listOf("https://example.com/song"),
            listOf("campfire://s/2.site.setlist.christmas.Christmas"),
            listOf(" "),
        ).forEach { controller.importSharedText(SharedTextPayload(texts = it, subject = null), isHeldBySender = true) }
        assertEquals(List(5) { true }, heldBySender)
        controller.newSongFromText("Am  C\nHello")
        assertFalse(heldBySender.last())
    }

    @Test
    fun `an empty share still reaches the import which reports it as skipped`() = runTest {
        controller().importSharedText(SharedTextPayload(texts = listOf(" "), subject = null))
        assertTrue(queued.single().first.single().bytes.decodeToString().isBlank())
        assertTrue(messages.isEmpty())
    }

    @Test
    fun `the clipboard’s answers each become what they say`() = runTest {
        val controller = controller()
        controller.newSongFromClipboard { ClipboardText.None }
        controller.newSongFromClipboard { ClipboardText.Refused(Res.string.paste_refused_web) }
        controller.newSongFromClipboard { error("The clipboard is busy.") }
        controller.newSongFromClipboard { ClipboardText.Text("Am  C\nHello") }
        runCurrent()
        assertEquals(listOf(Message.ClipboardEmpty, Message.ClipboardRefused(Res.string.paste_refused_web), Message.ClipboardEmpty), messages)
        assertEquals(1, queued.size)
    }

    @Test
    fun `a paste while an earlier import has not settled is queued behind it`() = runTest {
        val controller = controller()
        controller.importSharedText(SharedTextPayload(texts = listOf("first.cho", "second.cho"), subject = null))
        controller.newSongFromClipboard { ClipboardText.Text("Am  C\nHello") }
        runCurrent()
        assertFalse(importSettled.isCompleted)
        assertEquals(listOf(false, true), queued.map { it.second })
        assertTrue(messages.isEmpty())
    }

    @Test
    fun `a paste is answered only on the song list with nothing over it - outside read only mode`() = runTest {
        val controller = controller()
        assertTrue(controller.isNewSongPasteAvailable)
        dialogHost.showDialog(DialogType.NewSong)
        assertFalse(controller.isNewSongPasteAvailable)
        dialogHost.dismissDialog()
        backStack += CampfireDestination.Setlists
        assertFalse(controller.isNewSongPasteAvailable)
        backStack.removeAt(backStack.lastIndex)
        isPerformanceModeEnabled.value = true
        assertFalse(controller.isNewSongPasteAvailable)
    }

    @Test
    fun `the paste key is left to a field that is typed into`() = runTest {
        val controller = controller()
        assertTrue(controller.isNewSongPasteKeyAvailable)
        dialogHost.overlayState.onTextInputStarted()
        assertFalse(controller.isNewSongPasteKeyAvailable)
        assertTrue(controller.isNewSongPasteAvailable)
        dialogHost.overlayState.onTextInputEnded()
        assertTrue(controller.isNewSongPasteKeyAvailable)
    }

    @Test
    fun `a dropped text is answered only on the song list with nothing over it - in read only mode too`() = runTest {
        val controller = controller()
        isPerformanceModeEnabled.value = true
        assertTrue(controller.isNewSongDropAvailable)
        dialogHost.showDialog(DialogType.NewSong)
        assertFalse(controller.isNewSongDropAvailable)
        dialogHost.dismissDialog()
        backStack += CampfireDestination.Setlists
        assertFalse(controller.isNewSongDropAvailable)
    }

    @Test
    fun `a pasted or shared Campfire link is imported as the link not as a song`() = runTest {
        val controller = controller()
        controller.newSongFromText(" $LINK\n")
        controller.importSharedText(SharedTextPayload(texts = listOf(LINK), subject = "Riverlight"))
        assertEquals(2, links.size)
        assertTrue(links.all { it is SharedLink.Readable && it.title == "Riverlight" })
        assertTrue(queued.isEmpty())
        assertTrue(messages.isEmpty())
    }

    @Test
    fun `a shared Campfire link is imported under its own title - whatever page title the share carries`() = runTest {
        controller().importSharedText(SharedTextPayload(texts = listOf(LINK), subject = "Some page title"))
        assertTrue(links.single().let { it is SharedLink.Readable && it.title == "Riverlight" })
        assertTrue(queued.isEmpty())
        assertTrue(messages.isEmpty())
    }

    @Test
    fun `a Campfire link beside other words is text as any other address is`() = runTest {
        val controller = controller()
        controller.newSongFromText("Listen to this: $LINK")
        controller.importSharedText(SharedTextPayload(texts = listOf("Riverlight\n$LINK"), subject = null))
        assertTrue(links.isEmpty())
        assertEquals(listOf(Message.SharedLinkNotImported), messages)
        assertEquals(1, queued.size)
    }

    @Test
    fun `a pasted or shared page address is read where pages from links is on`() = runTest {
        isPageLoadingEnabled = true
        val controller = controller()
        controller.newSongFromText("https://example.com/song")
        controller.importSharedText(SharedTextPayload(texts = listOf("Check out Riverlight on Example Chords: https://example.com/riverlight."), subject = "Riverlight Chords by The Invented Band"))
        assertEquals(listOf("https://example.com/song", "https://example.com/riverlight"), pages)
        assertEquals(listOf(null, PageTitle(title = "Riverlight", artist = "The Invented Band")), suggestions)
        assertTrue(queued.isEmpty())
        assertTrue(messages.isEmpty())
    }

    @Test
    fun `a chord sheet with its source address after it is cropped as text rather than read as a page`() = runTest {
        isPageLoadingEnabled = true
        controller().importSharedText(SharedTextPayload(texts = listOf("Am  C\nHello\nG  F\nThere\nAm\nOnce more\nhttps://example.com/song"), subject = null))
        assertTrue(pages.isEmpty())
        assertTrue(queued.single().first.single().isPageText)
    }

    @Test
    fun `a Campfire link is never read as a page`() = runTest {
        isPageLoadingEnabled = true
        val controller = controller()
        controller.newSongFromText(LINK)
        controller.newSongFromText("Listen to this: $LINK")
        assertEquals(1, links.size)
        assertTrue(pages.isEmpty())
    }

    @Test
    fun `whether pages can be read is asked only once a page address is pasted`() = runTest {
        val controller = controller()
        assertEquals(0, pageLoadingSupportChecks)
        controller.newSongFromText("https://example.com/song")
        assertTrue(pageLoadingSupportChecks > 0)
    }

    @Test
    fun `where no page can be read a page address opens the steps for copying it from the browser`() = runTest {
        isPageLoadingSupported = false
        isPageLoadingEnabled = true
        val controller = controller()
        controller.newSongFromText("https://example.com/song")
        assertEquals(DialogType.PageLink("https://example.com/song"), dialogHost.visibleDialog.value)
        dialogHost.dismissDialog()
        controller.importSharedText(SharedTextPayload(texts = listOf("Check this out: https://example.com/other"), subject = null))
        assertEquals(DialogType.PageLink("https://example.com/other"), dialogHost.visibleDialog.value)
        assertTrue(messages.isEmpty())
        assertTrue(pages.isEmpty())
        assertTrue(queued.isEmpty())
    }

    @Test
    fun `a page copied in the browser becomes a new song once what asked for it is put away`() = runTest {
        val controller = controller()
        var accepted = 0
        controller.newSongFromCopiedPage({ ClipboardText.Text("Menu\nAm  C\nHello") }) { accepted++ }
        runCurrent()
        assertEquals(1, accepted)
        val (files, isNewSongFromText) = queued.single()
        assertTrue(isNewSongFromText)
        assertTrue(files.single().isPageText)
    }

    @Test
    fun `a clipboard still holding the address keeps the copy steps up and says to copy the page`() = runTest {
        val controller = controller()
        var accepted = 0
        controller.newSongFromCopiedPage({ ClipboardText.Text("https://example.com/song") }) { accepted++ }
        controller.newSongFromCopiedPage({ ClipboardText.None }) { accepted++ }
        runCurrent()
        assertEquals(0, accepted)
        assertEquals(listOf(Message.PageNotCopiedYet, Message.ClipboardEmpty), messages)
        assertTrue(queued.isEmpty())
        assertTrue(pages.isEmpty())
    }
}

private const val LINK = "https://campfire-songbook.com/s/#1.song.abcdefghijklmnop.fileid.rlkey.Riverlight"
