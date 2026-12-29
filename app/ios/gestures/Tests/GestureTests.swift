/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */

import XCTest

/// Drives the app run_ios_gestures.sh found on the simulator: every gesture in both panes of the editor, then a minute
/// of them drawn by lot in every kind of field. Only a crash or a hang of the app fails it: whatever else keeps a gesture
/// from being made (a slow start, a menu without the entry) is the machine's or iOS's, and is said as a warning.
final class GestureTests: XCTestCase {

    /// Compose's own crashes that wait for its fix, by their tickets: the exception, and the place in Compose it is thrown
    /// under. One met by lot is said, never a failure; an entry goes with the update of Compose that has its fix.
    private static let knownCrashes = [
        // The space bar held with the caret at the end of a line the field draws shorter than it holds, as the Visual pane's
        // does: every time, so that pane goes without the gesture.
        (ticket: "CMP-11358", exception: "IllegalArgumentException", place: "beginFloatingCursor"),
        // The keyboard changing a word by itself while Compose answers a touch: rarely, by timing.
        (ticket: "CMP-10674", exception: "ConcurrentModificationException", place: "FlushCoroutineDispatcher"),
        // The same, where Compose runs a finished task again before it notices.
        (ticket: "CMP-10674", exception: "CoroutinesInternalError", place: "TextInputConnection.edit"),
    ]
    /// Begins every failure of the app's, which run_ios_gestures.sh looks for too.
    private static let verdict = "The release build "
    private static let songs = ["words", "break", "empty", "hebrew"]

    private let environment = ProcessInfo.processInfo.environment
    private lazy var campfire = Campfire(data: environment["CAMPFIRE_DATA"] ?? "")
    /// What was done since the app was started.
    private var done: [String] = []

    /// The app crashed or hangs, which is recorded, and nothing after it says more.
    private struct Ended: Error {}

    override func record(_ issue: XCTIssue) {
        if issue.compactDescription.contains(Self.verdict) {
            super.record(issue)
        } else {
            campfire.isInDoubt = true
            print("Not the app's fault as far as known: \(issue.compactDescription.split(separator: "\n").first ?? "")")
        }
    }

    func testEveryGesture() {
        var dice = Dice(seed: 1)
        // One ends in a line break, and cutting all of a text leaves an empty one; the lot plays the other songs and fields.
        for (song, place) in [("break", Campfire.Place.textPane), ("words", .visualPane)] {
            try? play(song, at: place, gestures(at: place), until: Date(timeIntervalSinceNow: 180), with: &dice)
        }
    }

    func testGesturesByLot() {
        let seed = environment["CAMPFIRE_SEED"].flatMap(UInt64.init) ?? UInt64.random(in: 1...999_999)
        print("Gestures by lot, seed \(seed) (CAMPFIRE_SEED=\(seed) draws them again).")
        var dice = Dice(seed: seed)
        let end = Date(timeIntervalSinceNow: environment["CAMPFIRE_SECONDS"].flatMap(Double.init) ?? 60)
        while Date() < end {
            let place = dice.pick(Campfire.Place.allCases)
            let song = dice.pick(place == .textPane ? Self.songs : ["words"])
            let drawn = (0..<12).map { _ in dice.pick(gestures(at: place)) }
            guard (try? play(song, at: place, drawn, until: end, with: &dice)) != nil else { return }
        }
    }

    /// Makes the gestures one after the other in a song newly opened, for as long as there is time, and one at least, which it
    /// says: run_ios_gestures.sh fails where a pane of the editor had none.
    private func play(_ song: String, at place: Campfire.Place, _ gestures: [Gesture], until end: Date, with dice: inout Dice) throws {
        guard try open(song, at: place) else { return }
        let before = campfire.typedText
        campfire.type("zq")
        for _ in 0..<20 where campfire.typedText == before { campfire.rest() }
        guard campfire.typedText != before else {
            _ = try isFine()
            print("::warning::No gestures in \(done[0]): the keys do not reach its field.")
            return
        }
        for (index, gesture) in gestures.enumerated() where index == 0 || Date() < end {
            // A gesture before may have pressed something that takes the keyboard away. An app that hangs shows none either, and
            // opening it anew would hide that.
            if !campfire.app.keyboards.firstMatch.exists {
                _ = try isFine()
                if try !open(song, at: place) { return }
            }
            done.append(gesture.name)
            gesture.act(campfire, &dice)
            campfire.rest(0.2)
            if index == 0 { print("Gestures made in \(place.rawValue).") }
            if try !isFine(), try !open(song, at: place) { return }
        }
    }

    private func gestures(at place: Campfire.Place) -> [Gesture] {
        place != .visualPane || environment["CAMPFIRE_KNOWN_CRASHES"] == "YES" ? Gesture.all : Gesture.all.filter { $0.name != Gesture.spaceBar.name }
    }

    /// Opens the song anew; false where the app is there, but not ready for a gesture.
    private func open(_ song: String, at place: Campfire.Place) throws -> Bool {
        done = ["\(place.rawValue) on \(song)"]
        do {
            try campfire.open(song, at: place)
            return try isFine()
        } catch let notReady as Campfire.NotReady {
            campfire.isInDoubt = true
            if try isFine() {
                print("::warning::No gestures in \(done[0]): \(notReady.reason).")
                keepWhatShows()
            }
            return false
        }
    }

    /// What was on the screen instead of the control looked for, in the log and as a picture kept though the test passes.
    private func keepWhatShows() {
        print("Shown instead: \(campfire.app.debugDescription)")
        let picture = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
        picture.lifetime = .keepAlways
        add(picture)
    }

    /// Records a crash or a hang and ends the test; false after a known crash, which leaves no app to go on with.
    private func isFine() throws -> Bool {
        let sequence = done.joined(separator: ", ")
        if let crash = campfire.crash {
            if environment["CAMPFIRE_KNOWN_CRASHES"] != "YES", let ticket = Self.ticket(of: crash) {
                print("::warning::Known crash \(ticket) after: \(sequence)")
                campfire.forgetCrash()
                return false
            }
            XCTFail("\(Self.verdict)crashed after: \(sequence)\n\(crash)")
            throw Ended()
        }
        if campfire.isInDoubt {
            guard campfire.isAnswering else {
                XCTFail("\(Self.verdict)stopped answering after: \(sequence)")
                throw Ended()
            }
            campfire.isInDoubt = false
        }
        return true
    }

    /// The ticket of [crash], or nil where it is not known: one of Campfire's own runs under the same places of Compose, but
    /// has Campfire's code above them.
    private static func ticket(of crash: String) -> String? {
        knownCrashes.first { known in
            guard crash.contains(known.exception), let place = crash.range(of: known.place) else { return false }
            return !crash[..<place.lowerBound].contains("com.pandulapeter")
        }?.ticket
    }
}
