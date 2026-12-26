/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.convert

import kotlin.test.Test
import kotlin.test.assertEquals

class PageTitleWitnessTest {

    private fun settled(title: String, artist: String? = null, pageTitle: String? = null, names: List<String> = emptyList()) =
        PageTitle(title, artist).witnessed(pageTitle, names).let { it.title to it.artist }

    @Test
    fun `a heading running the artist into the title is cut where the page’s own title sets the two apart`() {
        assertEquals("Riverlight" to "The Invented Band", settled("Riverlight The Invented Band", pageTitle = "Riverlight - The Invented Band - chords"))
        assertEquals("Riverlight" to "The Invented Band", settled("Riverlight by The Invented Band", pageTitle = "Riverlight Chords by The Invented Band"))
        listOf("Riverlight (Official Video) - The Invented Band", "The Invented Band - Riverlight (1984)").forEach {
            assertEquals("Riverlight" to "The Invented Band", settled("RIVERLIGHT THE INVENTED BAND", pageTitle = it), it)
        }
        assertEquals("Riverlight The Invented Band" to null, settled("Riverlight The Invented Band", pageTitle = "Riverlight (Live) - The Invented Band"))
        assertEquals("Riverlight The Invented Band" to null, settled("Riverlight The Invented Band", pageTitle = "Riverlight The Invented Band | Songs"))
        assertEquals("Hey Bo Riverman" to "Bo Riverman", settled("Hey Bo Riverman", artist = "Bo Riverman", pageTitle = "Hey Bo Riverman Chords by Bo Riverman"))
    }

    @Test
    fun `a name in brackets after the title is the artist where a line of the page holds it alone`() {
        assertEquals("Riverlight" to "The Invented Band", settled("Riverlight (The Invented Band)", names = listOf("Home", "The Invented Band")))
        assertEquals("Riverlight" to "The Invented Band", settled("Riverlight (The Invented Band)", names = listOf("Interpret: The Invented Band")))
        assertEquals("Riverlight (Take Me Down)" to null, settled("Riverlight (Take Me Down)", names = listOf("Home")))
        assertEquals("Riverlight (Ukulele)" to null, settled("Riverlight (Ukulele)", names = listOf("Ukulele")))
        assertEquals("Riverlight (Easy)" to null, settled("Riverlight (Easy)", names = listOf("Difficulty: Easy")))
        assertEquals("Riverlight (Reprise)" to "Dana Levi", settled("Riverlight (Reprise)", artist = "Dana Levi", names = listOf("Reprise")))
        assertEquals("Riverlight (Capo 2)" to null, settled("Riverlight (Capo 2)", names = listOf("Capo: 2", "Capo 2")))
        assertEquals("Riverlight" to "Riverman", settled("Riverlight (Riverman)", names = listOf("Riverman")))
        assertEquals("Riverlight (Live)" to null, settled("Riverlight (Live)", names = listOf("Live")))
    }

    @Test
    fun `two names with a comma between them are told apart where the page credits the one to the other`() {
        assertEquals("Riverlight" to "Dana Levi", settled("Riverlight, Dana Levi", names = listOf("Ecco gli accordi di Riverlight di Dana Levi.")))
        assertEquals("Riverlight" to "Dana Levi", settled("Dana Levi, Riverlight", names = listOf("The chords of Riverlight by Dana Levi")))
        assertEquals("Lantern, little lantern" to null, settled("Lantern, little lantern", names = listOf("Lantern", "Little lantern")))
        assertEquals("Casa Lucia" to null, settled("Casa Lucia", names = listOf("Casa de Lucia")))
    }

    @Test
    fun `a known artist behind a title is cut from it where the page shows the title alone`() {
        assertEquals("Riverlight" to "Dana Levi", settled("Riverlight Dana Levi", artist = "Dana Levi", names = listOf("Riverlight")))
        assertEquals("Riverlight Dana Levi" to "Dana Levi", settled("Riverlight Dana Levi", artist = "Dana Levi", names = listOf("Dana Levi")))
        assertEquals("Hello Dana" to "Dana", settled("Hello Dana", artist = "Dana", names = listOf("Dana")))
    }

    @Test
    fun `the page’s words and a version are cut from a title the page also shows without them`() {
        assertEquals("Riverlight" to "Dana Levi", settled("Riverlight Intermediate", artist = "Dana Levi", pageTitle = "Riverlight - Dana Levi"))
        assertEquals("Riverlight Live" to "Dana Levi", settled("Riverlight Live", artist = "Dana Levi", pageTitle = "Riverlight Live - Dana Levi"))
        assertEquals("Riverlight (Live)" to "Dana Levi", settled("Riverlight (Live)", artist = "Dana Levi", pageTitle = "Riverlight - Dana Levi"))
        assertEquals("Riverlight - Live" to "Dana Levi", settled("Riverlight - Live", artist = "Dana Levi", pageTitle = "Riverlight - Dana Levi"))
        assertEquals("Riverlight" to null, settled("tekst Riverlight", names = listOf("Riverlight")))
        assertEquals("Text for a Lantern" to null, settled("Text for a Lantern", names = listOf("Home")))
    }

    @Test
    fun `a film before a title goes where the page names the title without it`() {
        assertEquals("Riverlight" to "Dana Levi", settled("Shorelines 2 - Riverlight", artist = "Dana Levi", names = listOf("Song: Riverlight")))
        assertEquals("Shorelines 2 - Riverlight" to null, settled("Shorelines 2 - Riverlight", names = listOf("Song: Riverlight")))
    }

    @Test
    fun `what a page runs on behind an artist is cut where the page names the artist without it`() {
        listOf("Dana Levi · 1973 country song", "Dana Levi (album “Shorelines”)", "Dana Levi + listen online", "Dana Levi MoreSongs", "Dana Levi - Shorelines").forEach {
            assertEquals("Riverlight" to "Dana Levi", settled("Riverlight", artist = it, names = listOf("Dana Levi")), it)
            assertEquals("Riverlight" to it, settled("Riverlight", artist = it), it)
        }
        assertEquals("Riverlight" to "Dana + The Millers", settled("Riverlight", artist = "Dana + The Millers", names = listOf("Dana", "Dana + The Millers")))
    }

    @Test
    fun `the words crediting an artist go where the page’s own title sets the name apart without them`() {
        assertEquals("Riverlight" to "Dana Levi", settled("Riverlight", artist = "de Dana Levi", pageTitle = "Riverlight - Dana Levi | Letra", names = listOf("de Dana Levi")))
        assertEquals("Riverlight" to "Dana Levi", settled("Riverlight", artist = "Versión de Dana Levi", pageTitle = "Riverlight - Dana Levi"))
        assertEquals("Riverlight" to "Dana de Levi", settled("Riverlight", artist = "Dana de Levi", pageTitle = "Riverlight - Dana de Levi"))
        assertEquals("Riverlight" to "Dana Levi", settled("Riverlight", artist = "Dana Levi", pageTitle = "Riverlight - Levi"))
    }

    @Test
    fun `the side of a heading that opens with the page’s kind is the title`() {
        assertEquals("Riverlight" to "Dana Levi", settled("Dana Levi", artist = "Versuri Riverlight", names = listOf("Riverlight")))
        assertEquals("Calling Home" to "Lyrics Borne", settled("Calling Home", artist = "Lyrics Borne", names = listOf("Calling Home")))
    }

    @Test
    fun `an instrument or a year in brackets goes from the title of a web page and stays in a sheet of the user’s own`() {
        listOf("Riverlight (Bass)", "Riverlight (1984)").forEach {
            assertEquals("Riverlight" to "Dana Levi", settled(it, artist = "Dana Levi", pageTitle = "Songbook"), it)
            assertEquals(it to "Dana Levi", settled(it, artist = "Dana Levi"), it)
        }
    }

    @Test
    fun `a link run onto the title is left out as the page’s own title goes without it`() =
        assertEquals("Er hält die Laterne in der Hand" to null, settled("Er hält die Laterne in der HandBearbeiten", pageTitle = "Liederbuch/ Er hält die Laterne in der Hand – Example, Sammlung freier Bücher"))

    @Test
    fun `two names joined by a dash are the song first where it is sung or the page’s title names it alone`() {
        fun ordered(heading: String, pageTitle: String? = null, song: String = "[G]Swing along", text: String = heading) =
            heading.split(" - ").let { (first, second) -> PageTitle(second, first) }.ordered(text, pageTitle, song).let { it.title to it.artist }
        assertEquals("Lanterns on the Hill" to "Dana Levi", ordered("Lanterns on the Hill - Dana Levi", song = "{title: x}\n[G]Lantern[C]s on the hill, swing"))
        assertEquals("Lanterns on the Hill" to "Dana Levi", ordered("Lanterns on the Hill - Dana Levi", pageTitle = "Lanterns on the Hill - lyrics and chords"))
        assertEquals("Riverlight" to "The Invented Band", ordered("The Invented Band - Riverlight", pageTitle = "The Invented Band - Riverlight"))
        assertEquals("Lanterns on the Hill" to "Dana Levi", ordered("Lanterns on the Hill - Dana Levi", song = "[G]Lanterns on the [C]hill\nSwing along"))
        assertEquals("Lanterns on the Hill" to "Dana Levi", ordered("Lanterns on the Hill - Dana Levi", song = "[b] [A]\nLanterns on the hill\n[A] [D]\nSwing along"))
        assertEquals("Lanterns on the Hill" to "Dana Levi", ordered("Lanterns on the Hill - Dana Levi", song = "Lanterns on the hill\nSwing along\n\nLanterns on the hill\nGo out"))
        // A page titled by the artist, a title cut short, and a link kept with the song tell nothing.
        assertEquals("Riverlight" to "Dana Levi", ordered("Dana Levi - Riverlight", pageTitle = "Dana Levi - Riverl…"))
        assertEquals("Riverlight" to "Dana Levi", ordered("Dana Levi - Riverlight", song = "Dana Levi\n[G]Swing along"))
        assertEquals("Riverlight" to "Dana Levi", ordered("Dana Levi - Riverlight", song = "[G]Swing [C]along\nDana Levi"))
        assertEquals("Riverlight" to "Dana Levi", ordered("Dana Levi - Riverlight", song = "Dana Levi\n\n[G]Swing along\n\n[G]Dana [C]Levi"))
        assertEquals("Riverlight" to "Lanterns", ordered("Lanterns - Riverlight", song = "Lanterns on the hill"))
        assertEquals("Riverlight" to "The Lanterns", ordered("The Lanterns - Riverlight", song = "Swing the lanterns", text = "The Lanterns - Riverlight\nArtist: The Lanterns"))
    }

    @Test
    fun `a title in capitals is spelled as the page’s own title spells it`() {
        assertEquals("Riverlight’s End" to "The Invented Band", settled("RIVERLIGHT’S END", artist = "THE INVENTED BAND", pageTitle = "The Invented Band: Riverlight’s End").let { it.first to it.second })
        assertEquals("RIVERLIGHT" to null, settled("RIVERLIGHT", pageTitle = "riverlight chords"))
        assertEquals("ABCD" to null, settled("ABCD", pageTitle = "ABCD Chords"))
        assertEquals("RIVERLIGHT" to null, settled("RIVERLIGHT"))
    }

    @Test
    fun `a link’s word glued to the title is left off`() {
        assertEquals("Der Laternenweg" to null, settled("Der LaternenwegBearbeiten", pageTitle = "Liederbuch/ Der Laternenweg – Wikibooks"))
    }
}
