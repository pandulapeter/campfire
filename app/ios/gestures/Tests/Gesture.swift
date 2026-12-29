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

/// What the keyboard of iOS and its text gestures do to a text field, which a test drawing the app without them never
/// meets: a crash there ends the app from inside UIKit, where nothing of Campfire's can catch it.
struct Gesture {
    let name: String
    let act: (Campfire, inout Dice) -> Void

    static let all = [
        spaceBar,
        Gesture(name: "all of it selected, cut, and pasted, with Backspace past nothing between") { app, _ in
            app.press([CGPoint(x: app.text.midX, y: app.text.midY)], hold: 0.7)
            guard app.choose("Select All"), app.choose("Cut") else { return }
            app.key("delete").map { app.press([$0], hold: 1) }
            app.type("a")
            app.rest()
            app.press([CGPoint(x: app.text.midX, y: app.text.midY)], hold: 0.7)
            app.choose("Paste")
        },
        Gesture(name: "a letter held for its accents") { app, _ in
            guard let letter = app.key("e") else { return }
            app.press([letter, CGPoint(x: letter.x + 60, y: letter.y - 50)], hold: 0.8)
        },
        Gesture(name: "a word and its suggestion") { app, dice in
            app.type("hous")
            app.rest()
            app.tap(CGPoint(x: app.keyboard.width * dice.fraction(), y: app.keyboard.minY - 20))
        },
        Gesture(name: "two spaces") { app, _ in app.type("so  ") },
        Gesture(name: "a word swiped over the keys") { app, _ in
            app.press("house".compactMap { app.key(String($0)) }, hold: 0.03, step: 0.15)
        },
        Gesture(name: "a tap in the text") { app, dice in app.tap(dice.point(in: app.text), times: 1) },
        Gesture(name: "a double tap, then a letter") { app, dice in
            app.tap(dice.point(in: app.text), times: 2)
            app.rest()
            app.type("x")
        },
        Gesture(name: "a triple tap, and the selection's end dragged") { app, dice in
            let point = dice.point(in: app.text)
            app.tap(point, times: 3)
            app.rest()
            app.press([CGPoint(x: point.x, y: point.y + 12), dice.point(in: app.text), dice.point(in: app.text)], hold: 0.05)
        },
        Gesture(name: "the loupe over the edges") { app, dice in
            app.press([dice.point(in: app.text), CGPoint(x: 5, y: app.text.midY), CGPoint(x: app.text.maxX, y: app.keyboard.maxY - 60)], hold: 0.7)
        },
        Gesture(name: "Backspace held") { app, _ in app.key("delete").map { app.press([$0], hold: 1.5) } },
        Gesture(name: "three fingers to undo and to redo") { app, _ in
            let start = CGPoint(x: app.text.midX - 60, y: app.text.midY)
            for distance in [-100, -100, 100] as [CGFloat] {
                let fingers = [0, 55, 110].map { offset in [CGPoint(x: start.x + offset, y: start.y), CGPoint(x: start.x + offset + distance, y: start.y)] }
                app.move(fingers.map { [(point: $0[0], time: 0), (point: $0[1], time: 0.2)] })
            }
        },
        Gesture(name: "turned while a word is typed") { app, _ in
            app.type("ab")
            app.turn(onItsSide: true)
            app.type("cd")
            app.turn(onItsSide: false)
        },
        Gesture(name: "left and back while a word is typed") { app, _ in
            app.type("ab")
            app.leaveAndReturn()
            app.type("cd")
        },
    ]

    static let spaceBar = Gesture(name: "the space bar held and dragged") { app, dice in
        guard let bar = app.key("space") else { return }
        let whole = CGRect(x: 2, y: app.text.minY, width: app.keyboard.width - 4, height: app.keyboard.maxY - app.text.minY)
        app.press([bar] + (0..<3).map { _ in dice.point(in: whole) }, hold: 0.7)
    }
}

/// The same throws for the same seed (SplitMix64), on every machine.
struct Dice {
    private var state: UInt64

    init(seed: UInt64) {
        state = seed
    }

    mutating func fraction() -> CGFloat {
        state &+= 0x9E37_79B9_7F4A_7C15
        var mixed = state
        mixed = (mixed ^ (mixed >> 30)) &* 0xBF58_476D_1CE4_E5B9
        mixed = (mixed ^ (mixed >> 27)) &* 0x94D0_49BB_1331_11EB
        return CGFloat((mixed ^ (mixed >> 31)) >> 11) / CGFloat(1 << 53)
    }

    mutating func pick<T>(_ list: [T]) -> T { list[min(Int(fraction() * CGFloat(list.count)), list.count - 1)] }

    mutating func point(in area: CGRect) -> CGPoint {
        CGPoint(x: area.minX + area.width * fraction(), y: area.minY + area.height * fraction())
    }
}
