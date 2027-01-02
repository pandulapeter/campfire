/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.preferences

import com.pandulapeter.campfire.data.model.follow.FollowedLink
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.tagKey

/**
 * Everything the user chose on this device, written as one document. What the devices of one cloud folder share of it is what
 * [preferenceSync] picks by [PreferenceCategory], the per-song values, [chordVoicings], [tagColors], and [midiDevices]. Every map keyed by a song's file name is listed
 * in [withSongRenamed] and [withoutSongOverrides], so that a new one is added there and a renamed or deleted song never
 * leaves an override behind for the next song written under its name.
 */
data class UserPreferences(
    /**
     * Read only mode, for the app while it is being played from rather than worked in: everything that would change
     * a song, a setlist or the way either is read is taken out of the UI, so that nothing can be edited, exported,
     * deleted or transposed by a tap that was meant to turn a page. It reaches every screen but the settings one,
     * which is where the mode is switched back off and therefore keeps working.
     */
    val isPerformanceModeEnabled: Boolean,
    /** Whether the setlists screen also shows archived setlists ([Setlist.isArchived]). Off by default, the point of archiving one. */
    val shouldShowArchivedSetlists: Boolean,
    /**
     * Whether songs are shown with their chords and everything that only matters to whoever plays them: the key, the
     * transposition and the capo. Off, the app is a lyrics sheet for a singer.
     */
    val areChordsEnabled: Boolean,
    /** Whether song details writes the chords into the lyrics, in brackets, rather than over them. Only while [areChordsEnabled]. */
    val areChordsShownInline: Boolean = false,
    /**
     * Whether the app has songs at all: their tab, every way into one, and with them the setlists, which are lists of
     * songs. Off, the app is a metronome, a tuner, and a chord and scale reference; the library stays as it is and keeps
     * travelling through imports, exports and sync runs.
     */
    val areSongsEnabled: Boolean = true,
    /** Whether a long songs list starts with a few of its songs drawn at random. */
    val isRandomPicksEnabled: Boolean = true,
    /** Whether keeping [isRandomPicksEnabled] was asked under the picks (or the switch flipped): asked only once. */
    val isRandomPicksQuestionAnswered: Boolean = false,
    /**
     * The last draw of the random picks, so that a launch within the hour shows the ones the last run showed. Never
     * exported or synced: two devices of one library pick on their own.
     */
    val randomPicksSeed: RandomPicksSeed? = null,
    /**
     * Whether the app has setlists at all: their tab and every way of putting a song into one. Off, the files stay in
     * the library and keep travelling through imports, exports and sync runs; they are only out of sight.
     */
    val areSetlistsEnabled: Boolean,
    /**
     * Whether the app has a metronome: its tab, the song details screen's click and panel, and the tempo and time
     * signature wherever a song is read. The Song defaults sheet leaves them out too; the file keeps them.
     */
    val isMetronomeEnabled: Boolean,
    /**
     * Whether the app has a tuner: its tab, and the song details screen's way to it. Off, nothing in the app can ask for
     * the microphone; [tunerSettings] stays as it was.
     */
    val isTunerEnabled: Boolean = true,
    /** Multiplies song details' text size: [DEFAULT_FONT_SCALE] by default, never outside [MIN_FONT_SCALE] to [MAX_FONT_SCALE]. */
    val fontScale: Float,
    /** How far apart a song's lines are read, in [LineSpacing]'s steps from its own spacing, 0. */
    val lineSpacing: Int = 0,
    /** How much further from their words a song's chords are read, in [ChordDistance]'s steps. */
    val chordDistance: Int = 0,
    val sortingMode: SortingMode,
    val setlistSortingMode: SetlistSortingMode,
    val uiMode: UiMode,
    val themeColor: ThemeColor,
    /**
     * The color of the chords, the keys, and the titles in lists and settings, null for [themeColor] itself, whichever
     * that is. Kept but not drawn while [themeColor] is [ThemeColor.CAMPFIRE] or [ThemeColor.SYSTEM] ([takesAccent]).
     */
    val accentColor: ThemeColor? = null,
    /**
     * How far the backgrounds, the surfaces and the text on them are turned towards the warm brown of old paper, from
     * none at all to [MAX_BACKGROUND_WARMTH], in whichever palette [themeColor] picks, the light theme dimmed a little
     * with it. No contrast ratio of the palette changes with it.
     */
    val backgroundWarmth: Int = 0,
    /**
     * Whether the app icon is in [themeColor] wherever the platform lets the app change it, rather than the app's own
     * icon of [ThemeColor.CAMPFIRE] whatever the theme is.
     */
    val isAppIconThemed: Boolean,
    /**
     * Whether a control drawn as an icon alone names what it does in a tooltip, shown once a mouse has rested on it or a
     * finger has held it.
     */
    val areTooltipsEnabled: Boolean = true,
    /**
     * Whether the songs' cover images are shown. Off, nothing is fetched or drawn, which is also what keeps the app from
     * asking any host a song's `{meta: cover …}` names for anything.
     */
    val isCoverArtEnabled: Boolean,
    /**
     * Whether the Edit song details form offers to look the song up in MusicBrainz and the iTunes Search API. Off, the button is
     * gone and nothing is ever asked of either catalogue for a song's details; the cover search is [isCoverArtEnabled]'s.
     */
    val isSongDetailsLookupEnabled: Boolean = true,
    /**
     * Whether an import downloads the pictures its songs name by a web address (`{image: src=https://…}`) as its review
     * opens, so that they are written with the songs as library files. Off, no host a song file names is asked for
     * anything by an import; the editor's From a link and a missing picture's Download, which the user presses, stay.
     */
    val isPictureLinkDownloadEnabled: Boolean = true,
    /**
     * Whether a page shared or pasted as its address alone is read once on the device (an offscreen web view, on the
     * platforms that have one) and its song taken from it. Off, such an address is answered with a sentence, as it is
     * where no page can be read.
     */
    val isPageLinkLoadingEnabled: Boolean = true,
    /** Whether the app asks the website once a day for the newest version of its platform. Off, nothing is asked. */
    val isUpdateCheckEnabled: Boolean = true,
    /**
     * Whether songs show and take attachments (the About the song sheet's group, the editor's Attach button). Off only
     * hides them; the files a song names are still kept, synced, exported, and imported.
     */
    val isAttachmentsEnabled: Boolean = true,
    /** Whether the strokes drawn on songs are shown and can be drawn. Off, they only stay in the songs' files. */
    val areDrawingsEnabled: Boolean = true,
    /** Whether a song can be shown on a second screen, large and for an audience, as the player pages through it. */
    val isAudienceScreenEnabled: Boolean = true,
    /** How the audience screen looks and what it leaves out, only while [isAudienceScreenEnabled]. */
    val audienceSettings: AudienceSettings = AudienceSettings(),
    /** How the song details screen lays a song out. */
    val songLayout: SongLayout = SongLayout.AUTOMATIC,
    /** How a song laid out in [SongLayout.PAGES] is turned. */
    val pageTurn: PageTurn = PageTurn.COLUMN,
    /**
     * Whether a step past the end of a song in a setlist first only names the next one, and only the step after it goes
     * there, so that one pedal press too many never puts the next song on screen mid-song.
     */
    val shouldConfirmNextSong: Boolean = true,
    /**
     * Whether a song laid out in [SongLayout.CONTINUOUS] that is scrolling by itself goes on scrolling as a setlist moves
     * on to the next song, and at its end waits for that rather than stopping, so a set is played through without a
     * press on the play button between songs. It never moves on by itself.
     */
    val shouldAutoScrollThroughSetlist: Boolean = true,
    /**
     * Whether a song laid out in [SongLayout.CONTINUOUS] that starts scrolling by itself from its top first holds still
     * while the lines above the reading line are played, so that nothing moves before it is read and an intro is waited
     * out.
     */
    val isAutoScrollLeadInEnabled: Boolean = true,
    /**
     * Whether the sections a song gives no name of their own are numbered by their kind where it has several of one
     * ("Verse 1", "Verse 2"), the way the files of a library were once written by hand. Off, they are headed by the
     * plain name of their kind.
     */
    val shouldNumberSections: Boolean,
    /**
     * Whether a song's sections, tabs, and grids can be folded away to their heads on the song details screen. Off, every
     * one is shown whole and offers no fold, the folds saved per song kept for when it is back on.
     */
    val areFoldButtonsShown: Boolean = true,
    /** Whether song details marks each chord's change with a line through its words. Only while the chords are over them. */
    val areChordChangeLinesShown: Boolean = false,
    /** Whether a song's chords are drawn on a rounded background in their colour, over the lyrics and among them alike. */
    val areChordBackgroundsShown: Boolean = false,
    /** Whether every song's lyrics are drawn in bold, for reading from a distance. Display only, never written to a song. */
    val areLyricsBold: Boolean = false,
    val language: AppLanguage,
    val chordSpelling: ChordSpelling, // How the chords of a song are written when it is displayed.
    /**
     * Whether a song opens with the diagrams of its chords, in a section of their own after the controls of how it is
     * played. Only while [areChordsEnabled]: with the chords gone there is nothing to finger. The Chords tab is
     * [isChordLibraryEnabled]'s.
     */
    val areChordDiagramsEnabled: Boolean = true,
    /** Whether each chord diagram, a song's or a scale sheet's, also names the step of the key its chord stands on (`V7` beside `G7`). */
    val areChordDegreesEnabled: Boolean = false,
    /** How a song's chords are named under a capo. */
    val chordNames: ChordNames = ChordNames.SHAPES,
    /** Whether [chordNames] was picked in Preferences or confirmed in the question the first capoed song asks. */
    val isChordNamesChosen: Boolean = false,
    /**
     * Whether a capo a setlist or this device puts on a song keeps it in its key, changing only the shapes fingered, rather
     * than raising the pitch. The file's own `{capo}` still says what pitch the song is written for. It is how
     * one player reads a capo, so a setlist's capo can mean either on two devices.
     */
    val capoKeepsKey: Boolean = false,
    /**
     * Whether the app has a chord library: the Chords tab, and the chords a scale sheet lists. It follows neither
     * [areChordsEnabled] nor [areChordDiagramsEnabled], which are about how a song is read.
     */
    val isChordLibraryEnabled: Boolean = true,
    /**
     * Whether the app has a scale library: the Scales tab, the scale sheet, and the scales a chord sheet suggests. It
     * follows neither chord switch, since a violinist with no chords still plays scales.
     */
    val areScalesEnabled: Boolean = true,
    /**
     * Whether a song opens with the scales it can be played over, in a section of its own after its chords, and a chord's
     * sheet ends in the scales for that chord. Only while [areScalesEnabled], as [areChordDiagramsEnabled] is only while
     * [areChordsEnabled].
     */
    val areScaleSuggestionsEnabled: Boolean = true,
    /**
     * Whether song details' dock holds the song's click: its tempo chip, the Tempo sheet it opens, and the M and T keys
     * there. Off only takes them off the song's screen; the Metronome tab is [isMetronomeEnabled]'s.
     */
    val isDockMetronomeEnabled: Boolean = true,
    /** Whether the app has backing tracks (the Backing screen, a grid's play button, the editor's Visual pane, the mixer); off only hides. */
    val areBackingTracksEnabled: Boolean = true,
    /** The backing's volume and mute per instrument kind. Never exported or synced, and never in a file: one device's mix. */
    val backingMixer: BackingMixer = BackingMixer(),
    /** The bars a backing started from silence is counted in with, see [BackingCountIn]. */
    val backingCountInBars: Int = BackingCountIn.DEFAULT_BARS,
    /** Whether the song editor opens on Visual rather than Text, whichever was last picked, Visual until then. Never exported or synced. */
    val isEditorVisualShown: Boolean = true,
    /**
     * Whether song details' dock holds a way to the tuner (its tuner pill, or its tuner button). Off, the tuner is still
     * reached from the song's menu and the Playing sheet; the Tuner tab is [isTunerEnabled]'s.
     */
    val isDockTunerEnabled: Boolean = true,
    /**
     * The instrument in the player's hands: what the chord diagrams are drawn for, what the tuner listens for, and what
     * decides whether a capo is read as a transposition ([Instrument.KEYBOARD]).
     */
    val instrument: Instrument = Instrument.GUITAR,
    /**
     * The tuning picked for each instrument, by [Instrument.id] to the tuning's id (the tuner's ids, `guitar_drop_d`,
     * `ukulele_baritone`), with no entry for standard tuning. One per instrument, so that a player who keeps the guitar
     * in drop D and the ukulele in baritone tuning switches between them without picking again. An id this version does not know, or one of another instrument, is kept as it is and read as
     * standard tuning.
     */
    val tunings: Map<String, String> = emptyMap(),
    /**
     * The fret the Chords and the Scales tabs are capoed at, one for both, within `Song.CAPO_RANGE`: what they name stays
     * what sounds, and the shapes and the neck are the ones played above it. Never a song's, whose capo is its own (see
     * [capos]), and kept on the device, since it is the capo on one player's neck.
     */
    val toolCapo: Int = 0,
    /**
     * Whether the scale sheet writes the note names in the dots of its neck rather than the degrees, flipped from the
     * sheet's header wherever it is opened. Kept on the device.
     */
    val areScaleNoteNamesShown: Boolean = false,
    /**
     * The shape the player has chosen for a chord, by the instrument's id and then by the chord's id (its notes, the
     * same for every spelling of it), the value the shape as `ChordVoicings.write` writes it. One choice per chord for
     * the whole library, since which F somebody plays is a habit of their hands rather than a reading of one song; a
     * song's own `{define}` still wins in that song. Never exported, but synced, like [transpositions]. An instrument
     * this version does not know is kept as it is, for the version that does.
     */
    val chordVoicings: Map<String, Map<String, String>> = emptyMap(),
    /**
     * Song file name to semitones, for songs opened from the library rather than from a setlist. Never exported, but
     * synced: with [tempos] and [capos] it is what every device connected to one cloud folder shares through its
     * `preferences.json`, since it is how the band plays the song rather than how one reader reads it.
     */
    val transpositions: Map<String, Int>,
    /**
     * Song file name to beats per minute, for songs opened from the library rather than from a setlist: the twin of
     * [transpositions], and like it never exported but synced. A song opened from a setlist reads its entry's
     * `Setlist.Entry.tempo` instead, never this.
     */
    val tempos: Map<String, Int> = emptyMap(),
    /**
     * Song file name to the fret it is capoed at, for songs opened from the library rather than from a setlist: the
     * third of these, read and written exactly as [tempos] is. A song opened from a setlist reads its entry's
     * `Setlist.Entry.capo` instead, never this.
     */
    val capos: Map<String, Int> = emptyMap(),
    /**
     * Song file name to how fast it scrolls by itself, in percent of its own pace ([SongLayout.AUTO_SCROLL_SPEED_RANGE]),
     * no entry being 100. One per song wherever it is opened from; never exported, but synced, like [tempos].
     */
    val autoScrollSpeeds: Map<String, Int> = emptyMap(),
    /**
     * Song file name to the accents tapped on its metronome panel, by time signature as written ("7/8") and then one
     * `BeatLevel` id per beat, so that a song whose bar is 3+3+2 keeps it while every other song in 8/8 is clicked as
     * [MetronomeSettings.beatLevels] says. A signature a song has none for, or a list whose length is not its number of
     * beats, falls back on those. One per song wherever it is opened from, since the accents are the song's bar rather
     * than one set's reading of it; never exported, but synced, like [tempos].
     */
    val beatLevels: Map<String, Map<String, List<String>>> = emptyMap(),
    /** The [MidiDevice]s by an id generated here, which every device of a cloud folder sees. */
    val midiDevices: Map<String, MidiDevice> = emptyMap(),
    /** Where each of [midiDevices] is on this installation, by the same id; one with no output here sends nothing. Never synced. */
    val midiOutputs: Map<String, MidiDeviceOutput> = emptyMap(),
    /** Song file name to the numbers picking its sound ([MidiDevice.Kind]), by the device's id; synced, like [tempos]. */
    val midiNumbers: Map<String, Map<String, List<Int?>>> = emptyMap(),
    /**
     * Song file name to the sections (the tabs and grids inside them, and the Chords and Scales sections) the reader has
     * folded away on the song details screen, as the opaque keys that screen names them by. One set per song, wherever
     * the song is opened from: unlike a transposition, which the band plays the song in, how much of it one reader keeps
     * open is their own business, so it is never written into a setlist, exported or synced.
     */
    val foldedSections: Map<String, Set<String>>,
    /**
     * How the tags selected in the song filter combine. The selection itself is not a preference and is never
     * stored — it lives in the presentation layer for as long as the app runs — but which of the two readings the
     * user prefers is a standing choice, like the sorting mode.
     */
    val tagMatchMode: MatchMode,
    /** How the languages selected in the song filter combine, a standing choice of its own like [tagMatchMode]. */
    val languageMatchMode: MatchMode,
    /**
     * The order the library's tags are offered in, by the song filter and by the dialog that puts them on a song alike:
     * one standing choice, since both are the same list looked at from two places.
     */
    val tagSortingMode: LabelSortingMode,
    /** The order the library's languages are offered in, a standing choice of its own like [tagSortingMode]. */
    val languageSortingMode: LabelSortingMode,
    /**
     * The color the user gave a tag, by its [tagKey] and then the color's id, which `:presentation` reads into its
     * palette (an id it does not know, a later version's, is drawn as no color and kept as it is). A tag left at the
     * default has no entry. One color per tag for the whole library, never exported but synced, like [chordVoicings].
     *
     * Nothing is ever dropped from it when the last song loses a tag: a tag only exists while a song carries it, so
     * the library not holding one is as often a moment (the editor between two saves, a sync run halfway done, a library
     * not read yet) as a decision, and a tag that comes back gets its color back.
     */
    val tagColors: Map<String, String> = emptyMap(),
    val printSettings: PrintSettings = PrintSettings(),
    val metronomeSettings: MetronomeSettings = MetronomeSettings(),
    val tunerSettings: TunerSettings = TunerSettings(),
    /** Versions already introduced here, including the first installed version whose introduction is skipped. */
    val seenWhatsNewVersions: Set<String> = emptySet(),
    /**
     * Whether this installation's onboarding is still owed: set by the first run, cleared only once the onboarding has
     * been finished or skipped, so an app ended in the middle of it opens it again. Its default is false so that an
     * installation from before the onboarding existed is never sent through it. Never exported or synced: it is about
     * this device.
     */
    val isOnboardingPending: Boolean = false,
    /**
     * The content hash of every demo file this device planted, as it was written, keyed by its library path
     * (`songs/<file name>`, `setlists/<file name>`: the folder is `SyncCollection.id`). Sync takes the cloud folder's version
     * of a file that still has exactly that content instead of keeping both, see `SyncRepository`. Never exported or synced.
     */
    val demoLibraryContentHashes: Map<String, String> = emptyMap(),
    /**
     * The library files the imports of each shared link on this device wrote under the names it asked for, by the
     * link's file id (`SharedLink.Readable.importKey`: bare for Dropbox, `gdrive:<id>` for Google Drive, `site:<name>` for
     * the website), as library paths (`songs/<file name>`, `setlists/<file name>`). A later import of the same link starts those names on Replace. Keyed
     * by the file id rather than the share id, since every part of a link is text the link carries and only the file id
     * decides which bytes it serves. Never exported or synced.
     */
    val sharedLinkImports: Map<String, List<String>> = emptyMap(),
    /** The shared links followed, in that order, see `FollowedRepository`. Never exported; sync shares the links alone, in a document of their own. */
    val followedLinks: List<FollowedLink> = emptyList(),
    /** The keys of the links this device and the cloud folder both held when sync last settled them, empty where it never did. */
    val settledFollowedKeys: Set<String> = emptySet(),
    /** The songs opened on this device, counted until the request to spread the word is settled. Never exported or synced. */
    val songOpens: SongOpens = SongOpens(),
    /** Whether the request to spread the word has appeared on this device, which it does once. Never exported or synced. */
    val isSpreadTheWordShown: Boolean = false,
    /** Whether the songs screen's December card offering the Christmas setlist was closed on this device, which is for good. Never exported or synced. */
    val isChristmasCardDismissed: Boolean = false,
    /** Whether a click was ever started on the Metronome tab on this device, after which its play button's halo is gone. Never exported or synced. */
    val isMetronomePlayed: Boolean = false,
    /** [isMetronomePlayed] for the Backing screen and its backing. Never exported or synced. */
    val isBackingPlayed: Boolean = false,
    /** [isMetronomePlayed] for song details' play button of a song's backing, pressed once. Never exported or synced. */
    val isSongBackingPlayed: Boolean = false,
    /** Whether song details' card offering a backing made from a song's chords was closed on this device, which is for good and for every song. Never exported or synced. */
    val isBackingOfferDismissed: Boolean = false,
    /** What the update check remembers on this device, see [UpdateCheck]. Never exported or synced. */
    val updateCheck: UpdateCheck = UpdateCheck(),
    val isImportUnfinished: Boolean = false,
    val preferenceSync: PreferenceSync = PreferenceSync(),
) {

    companion object {
        /** The text size a song opens at, and the one a stored size that is not a size falls back on. */
        const val DEFAULT_FONT_SCALE = 1f

        /** How small a song is ever read, its section headers and chords with it: smaller lyrics fit more than anybody reads. */
        const val MIN_FONT_SCALE = 0.8f
        const val MAX_FONT_SCALE = 2.5f

        /** The warmest [backgroundWarmth], full sepia; the steps below it are what the settings slider stops at. */
        const val MAX_BACKGROUND_WARMTH = 4
    }

    /**
     * Which set of colors the app is painted in, each with a light and a dark scheme for [UiMode] to pick from.
     *
     * [CAMPFIRE] is the app's own, the purple and orange of its icon. Its id once stood for the gray, so [GRAY] has
     * another and must not be given that one back.
     *
     * [SYSTEM] is derived from the wallpaper and only exists on Android 12 and above, so it is offered only there;
     * anywhere else it falls back to [CAMPFIRE]. Every app icon is generated from the hand-drawn [ORANGE] one.
     */
    enum class ThemeColor(val id: String) {
        CAMPFIRE("campfire"),
        SYSTEM("system"),
        RED("red"),
        ORANGE("orange"),
        YELLOW("yellow"),
        GREEN("green"),
        TEAL("teal"),
        BLUE("blue"),
        PURPLE("purple"),
        PINK("pink"),
        GRAY("gray"),
    }

    /**
     * How a chord is written for the reader, and never in a file: the library, and everything that is synced or
     * exported, stays in [Notation.STANDARD]. The editor shows its text in [notation] too, and writes it back in the
     * standard one.
     *
     * They are one value because the viewer needs them as one: it re-parses a song whenever the spelling changes, and
     * two separate flags would mean two things to keep in step at every call site.
     */
    data class ChordSpelling(
        val accidentals: Accidentals,
        /**
         * Applied after the accidentals, on the result they produce. A numbering ([Notation.isNumbering]) ignores them
         * for the steps it writes, which are always `b2 b3 #4 b6 b7`, and they still spell the key it names in letters.
         */
        val notation: Notation,
    ) {

        companion object {
            val Default = ChordSpelling(accidentals = Accidentals.ORIGINAL, notation = Notation.STANDARD)
        }
    }

    /**
     * The names the chords are written with. [GERMAN] writes the note [STANDARD] calls `B` as `H`, and its `Bb` as `B`,
     * which is what a reader in Central Europe or Scandinavia grew up with, and [LATIN] names the notes `Do Re Mi Fa Sol
     * La Si`, as Southern Europe and Latin America do. [NASHVILLE] and [ROMAN] count the chords from the song's key
     * instead (`1 4 5 6-`, `I IV V vi`), the way session players and worship teams read a chart, and [SARGAM] names
     * them by the swaras of the key (`Sa Ma Pa Dham`), the way Indian musicians sing them, `Sa` being the key's note.
     */
    enum class Notation(val id: String) {
        STANDARD("standard"),
        GERMAN("german"),
        LATIN("latin"),
        NASHVILLE("nashville"),
        ROMAN("roman"),
        SARGAM("sargam"),
        ;

        /**
         * Whether the chords are counted from the song's key rather than named, a song that names none counted from the
         * key its chords suggest. Such a notation is only ever shown: every text that is typed stays in letters, since a
         * number means nothing until the key it counts from is written — so the editor's field is in [STANDARD] under one.
         */
        val isNumbering get() = this == NASHVILLE || this == ROMAN || this == SARGAM

        /** The notation a text is typed in where this is the one read in, see [isNumbering]. */
        val forTyping get() = if (isNumbering) STANDARD else this
    }

    /**
     * The spelling of the black keys the viewer writes: [ORIGINAL] leaves it to the song (its key, or its chords'
     * accidentals); the other two hold for every song, transposed or not, for a reader who always reads the same one.
     */
    enum class Accidentals(val id: String) {
        ORIGINAL("original"),
        FLATS("flats"),
        SHARPS("sharps"),
    }

    /**
     * The instrument in the player's hands. Each id is the id of the instrument's standard tuning in `:libs:tuner:api`'s
     * `InstrumentTuning`, and for the five `:libs:chordpro` has shapes for (the guitar, the ukulele, the mandolin, the banjo,
     * and the keyboard) the id of its `ChordInstrument` too, which this module does not see. A guitar or a bass with more
     * strings is an instrument of its own, since a tuning of one is never a tuning of the other; [KEYBOARD] and [OTHER]
     * have no strings to tune. [GUITAR_TWELVE_STRING] is the exception: its six courses are the six strings of the
     * [GUITAR], fingered and tuned alike, so it shares the guitar's tunings and chord shapes, under ids of the guitar's
     * own, and only the tuner hears it differently. Its id is the one id here that names no tuning.
     */
    enum class Instrument(val id: String) {
        GUITAR("guitar"),
        GUITAR_SEVEN_STRING("guitar_seven_string"),
        GUITAR_EIGHT_STRING("guitar_eight_string"),
        GUITAR_TWELVE_STRING("guitar_twelve_string"),
        BASS("bass"),
        BASS_FIVE_STRING("bass_five_string"),
        UKULELE("ukulele"),
        BANJO("banjo"),
        MANDOLIN("mandolin"),
        VIOLIN("violin"),
        KEYBOARD("keyboard"),
        OTHER("other"),
        ;

        companion object {
            fun fromId(id: String) = entries.firstOrNull { it.id == id }
        }
    }
}
