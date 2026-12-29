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
/// of them drawn by lot in every kind of field.
final class GestureTests: XCTestCase {

    /// Compose's own crashes that wait for its fix, by their tickets: the exception, and the place in Compose it is thrown
    /// under. One met by lot is said, never a failure; an entry goes with the update of Compose that has its fix.
    private static let knownCrashes = [
        // The space bar held with the caret at the end of a line the field draws shorter than it holds, as the Visual pane's
        // does: every time, so that pane goes without the gesture.
        (ticket: "CMP-11358", exception: "IllegalArgumentException", place: "beginFloatingCursor"),
        // The keyboard changing a word by itself while Compose answers a touch: rarely, by timing.
        (ticket: "CMP-10674", exception: "ConcurrentModificationException", place: "FlushCoroutineDispatcher"),
    ]
    private static let songs = ["words", "break", "empty", "hebrew"]

    private let environment = ProcessInfo.processInfo.environment
    private lazy var campfire = Campfire(data: environment["CAMPFIRE_DATA"] ?? "")
    private var round = (song: "words", place: Campfire.Place.textPane)
    /// What was done since the app was started.
    private var done: [String] = []

    override func setUp() {
        continueAfterFailure = false
    }

    func testEveryGesture() {
        var dice = Dice(seed: 1)
        // One ends in a line break, and cutting all of a text leaves an empty one; the lot plays the other songs and fields.
        for (song, place) in [("break", Campfire.Place.textPane), ("words", .visualPane)] {
            open(song, at: place)
            let before = campfire.typedText
            campfire.type("zq")
            let arrived = expectation(for: NSPredicate { [campfire] _, _ in campfire.typedText != before }, evaluatedWith: nil)
            XCTAssertEqual(XCTWaiter().wait(for: [arrived], timeout: 20), .completed, "The keys do not reach the field of \(place.rawValue)")
            gestures(at: place).forEach { perform($0, with: &dice) }
        }
    }

    func testGesturesByLot() {
        let seed = environment["CAMPFIRE_SEED"].flatMap(UInt64.init) ?? UInt64.random(in: 1...999_999)
        print("Gestures by lot, seed \(seed) (CAMPFIRE_SEED=\(seed) draws them again).")
        var dice = Dice(seed: seed)
        let end = Date(timeIntervalSinceNow: environment["CAMPFIRE_SECONDS"].flatMap(Double.init) ?? 60)
        while Date() < end {
            let place = dice.pick(Campfire.Place.allCases)
            open(dice.pick(place == .textPane ? Self.songs : ["words"]), at: place)
            for _ in 0..<12 where Date() < end {
                perform(dice.pick(gestures(at: place)), with: &dice)
            }
        }
    }

    private func gestures(at place: Campfire.Place) -> [Gesture] {
        place != .visualPane || environment["CAMPFIRE_KNOWN_CRASHES"] == "YES" ? Gesture.all : Gesture.all.filter { $0.name != Gesture.spaceBar.name }
    }

    private func open(_ song: String, at place: Campfire.Place) {
        campfire.open(song, at: place)
        round = (song, place)
        done = ["\(place.rawValue) on \(song)"]
    }

    /// Makes the gesture and fails where the app did not outlive it, but for a known crash.
    private func perform(_ gesture: Gesture, with dice: inout Dice) {
        // A gesture before may have pressed something that takes the keyboard away, as a tap in the Visual pane does.
        if !campfire.app.keyboards.firstMatch.exists {
            open(round.song, at: round.place)
        }
        done.append(gesture.name)
        gesture.act(campfire, &dice)
        campfire.rest(0.2)
        guard let crash = campfire.crash else { return }
        let sequence = done.joined(separator: ", ")
        if environment["CAMPFIRE_KNOWN_CRASHES"] != "YES", let ticket = Self.ticket(of: crash) {
            print("::warning::Known crash \(ticket) after: \(sequence)")
            open(round.song, at: round.place)
        } else {
            XCTFail("The app crashed after: \(sequence)\n\(crash)")
        }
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
