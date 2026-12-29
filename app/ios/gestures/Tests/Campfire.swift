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

/// Campfire under a finger: opened on one of the songs run_ios_gestures.sh wrote, with its keyboard's keys found once
/// and then pressed by their places, since asking for an element waits for the app to rest, which no user does.
final class Campfire {

    enum Place: String, CaseIterable {
        case textPane = "Text"
        case visualPane = "Visual"
        case search = "Search"
        case sheet = "Sheet"
    }

    /// The app did not come to where a gesture could be made: a slow machine's doing until the app is shown to be gone or stuck.
    struct NotReady: Error {
        let reason: String
    }

    let app = XCUIApplication(bundleIdentifier: "com.pandulapeter.campfire")
    private let log: URL
    private let crashMarker: URL
    private let draft: URL
    private var place = Place.textPane
    private var keys: [String: CGPoint] = [:]
    private(set) var keyboard = CGRect.zero
    /// Whether XCTest met something it calls a failure since the app was last seen to answer. Nothing but [isAnswering] is
    /// asked of the app until then: each question to one that hangs takes a minute and a half, and a gesture has several.
    var isInDoubt = false
    /// What a gesture in the text may touch: the field, of the Text pane's the part above the keyboard. Asked anew each
    /// time, since the page moves as the keyboard comes and as the text grows.
    var text: CGRect {
        if isInDoubt { return CGRect(x: 16, y: 200, width: 300, height: 40) }
        let field = app.textViews.firstMatch
        if place != .textPane, field.exists { return field.frame }
        let top = app.frame.height * 0.24
        return CGRect(x: 16, y: top, width: app.frame.width - 32, height: max(keyboard.minY - 50 - top, 1))
    }
    private var isOnItsSide = false
    private var portraitWidth = CGFloat(0)

    /// - Parameter data: the app's data container, which a test on the simulator reads as the host's files.
    init(data: String) {
        log = URL(fileURLWithPath: data).appending(path: "Library/Caches/campfire.log")
        crashMarker = URL(fileURLWithPath: data).appending(path: "Library/Caches/campfire.crash")
        draft = URL(fileURLWithPath: data).appending(path: "Library/Application Support/preferences/editor-draft.json")
    }

    func open(_ song: String, at place: Place) throws {
        app.terminate()
        isInDoubt = false
        // A draft or a crash left by the round before would have the app ask about it first.
        [log, crashMarker, draft].forEach { try? FileManager.default.removeItem(at: $0) }
        app.launchArguments = ["-CampfireNoUpdateCheck", "YES"]
        if place != .search {
            app.launchArguments += ["-CampfireOpenLink", "campfire://song/campfire_gestures-\(song)/edit"]
        }
        // Whatever way up the round before was left.
        XCUIDevice.shared.orientation = .portrait
        isOnItsSide = false
        app.launch()
        // A launch that never began is the simulator's; one that failed again is the app's, as [crash] then says.
        if app.state == .notRunning, !FileManager.default.fileExists(atPath: crashMarker.path) {
            app.launch()
        }
        switch place {
        case .textPane, .visualPane:
            try find(app.buttons.matching(identifier: place.rawValue)).tap()
        case .search:
            try find(app.buttons.matching(identifier: "Search in songs")).tap()
        case .sheet:
            try find(app.buttons.matching(NSPredicate(format: "label CONTAINS 'Campfire Gestures'"))).tap()
            try find(app.buttons.matching(NSPredicate(format: "label CONTAINS 'Edit song details'"))).tap()
        }
        portraitWidth = app.frame.width
        self.place = place
        try focus()
    }

    /// Puts the caret in the field, which brings the keyboard up.
    private func focus() throws {
        switch place {
        case .textPane:
            tap(CGPoint(x: app.frame.maxX - 20, y: app.frame.midY))
        case .visualPane:
            let line = try find(app.buttons.matching(NSPredicate(format: "label CONTAINS 'no chord'"))).frame
            tap(CGPoint(x: line.maxX - 4, y: line.maxY - 10))
        case .search, .sheet:
            let field = try find(app.textViews).frame
            tap(CGPoint(x: field.midX, y: field.midY))
        }
        guard app.keyboards.firstMatch.waitForExistence(timeout: 60) else { throw NotReady(reason: "no keyboard came up") }
        rest()
        readKeyboard()
    }

    /// Finds the keys anew, once the keyboard is another or the screen has turned.
    func readKeyboard() {
        keys = [:]
        guard !isInDoubt, let shown = try? app.keyboards.firstMatch.snapshot() else {
            isInDoubt = true
            keyboard = .zero
            return
        }
        keyboard = shown.frame
        func read(_ element: XCUIElementSnapshot) {
            if element.elementType == .key || element.elementType == .button {
                let center = CGPoint(x: element.frame.midX, y: element.frame.midY)
                keys[element.label.lowercased()] = center
                keys[element.identifier.lowercased()] = center
            }
            element.children.forEach(read)
        }
        read(shown)
    }

    func key(_ name: String) -> CGPoint? { keys[name] }

    /// The words of the text field first on the screen, the one the gestures type in.
    var typedText: String { app.textViews.firstMatch.value as? String ?? "" }

    /// Why the app is gone, or nil while it runs. An exception nobody caught is in its log a moment before the process ends.
    var crash: String? {
        if FileManager.default.fileExists(atPath: crashMarker.path) {
            let text = (try? String(contentsOf: log, encoding: .utf8)) ?? ""
            let exception = text.range(of: "Uncaught exception").map { text[$0.lowerBound...] } ?? "An exception missing from the log."
            return exception.split(separator: "\n").prefix(40).joined(separator: "\n")
        }
        return app.state == .notRunning ? "The process ended with no exception of its own." : nil
    }

    /// So that nothing after the test takes a crash it knows for a new one.
    func forgetCrash() {
        try? FileManager.default.removeItem(at: crashMarker)
    }

    /// Whether the app still answers, which its main thread has to: asked for two minutes, more than a slow machine takes.
    var isAnswering: Bool {
        let end = Date(timeIntervalSinceNow: 120)
        repeat {
            if (try? app.snapshot()) != nil { return true }
            rest(1)
        } while Date() < end
        return false
    }

    /// Presses an entry of the menu over the text; returns whether it had it.
    @discardableResult
    func choose(_ entry: String) -> Bool {
        rest()
        if isInDoubt { return false }
        let found = app.menuItems[entry].firstMatch
        guard found.exists || found.waitForExistence(timeout: 3) else {
            print("The menu has no \(entry).")
            return false
        }
        found.tap()
        rest()
        return true
    }

    func turn(onItsSide: Bool) {
        guard isOnItsSide != onItsSide else { return }
        XCUIDevice.shared.orientation = onItsSide ? .landscapeLeft : .portrait
        isOnItsSide = onItsSide
        rest()
        readKeyboard()
    }

    func leaveAndReturn() {
        XCUIDevice.shared.press(.home)
        _ = app.wait(for: .runningBackground, timeout: 5)
        app.activate()
        rest()
    }

    /// The time the system takes to answer a gesture: what it shows then (a menu, a loupe, a selection) nothing can be asked
    /// for, and the next gesture is to land on it, as a user's would.
    func rest(_ seconds: Double = 0.5) {
        Thread.sleep(forTimeInterval: seconds)
    }

    /// One finger: down at the first point, held there, then over the others, each reached in [step] seconds.
    func press(_ points: [CGPoint], hold: Double, step: Double = 0.2) {
        var steps = [(points[0], 0.0), (points[0], hold)]
        for (from, to) in zip(points, points.dropFirst()) {
            let start = steps.last!.1
            steps += (1...8).map { part in
                let done = CGFloat(part) / 8
                return (CGPoint(x: from.x + (to.x - from.x) * done, y: from.y + (to.y - from.y) * done), start + step * Double(done))
            }
        }
        move([steps + [(points.last!, steps.last!.1 + 0.1)]])
    }

    func tap(_ point: CGPoint, times: Int = 1) {
        move((0..<times).map { [(point, Double($0) * 0.14), (point, Double($0) * 0.14 + 0.05)] })
    }

    func type(_ word: String) {
        let places = word.compactMap { key($0 == " " ? "space" : String($0)) }
        guard !places.isEmpty else { return }
        move(places.enumerated().map { index, place in [(place, Double(index) * 0.1), (place, Double(index) * 0.1 + 0.05)] })
    }

    func move(_ fingers: [[(point: CGPoint, time: Double)]]) {
        let steps = fingers.map { finger in
            finger.map { step -> [NSNumber] in
                // The device is turned to the left, so the screen's top is its long right edge, seen upright.
                let upright = isOnItsSide ? CGPoint(x: portraitWidth - step.point.y, y: step.point.x) : step.point
                return [NSNumber(value: upright.x), NSNumber(value: upright.y), NSNumber(value: step.time)]
            }
        }
        if !moveFingers(steps) { print("XCTest did not make a gesture.") }
    }

    private func find(_ query: XCUIElementQuery) throws -> XCUIElement {
        let element = query.firstMatch
        guard element.waitForExistence(timeout: 60) else { throw NotReady(reason: "a control on the way there did not show") }
        return element
    }
}
