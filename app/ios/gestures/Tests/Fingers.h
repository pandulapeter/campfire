/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */

#import <XCTest/XCTest.h>

/// Moves fingers over the screen, each an array of [x, y, seconds] steps in portrait points: down at the first, up after
/// the last; returns whether they moved. XCUICoordinate knows one finger, moving to one place, and waits for the app to
/// rest between two touches.
BOOL moveFingers(NSArray<NSArray<NSArray<NSNumber *> *> *> *_Nonnull fingers);
