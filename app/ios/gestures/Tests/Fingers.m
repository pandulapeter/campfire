/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */

#import "Fingers.h"

// XCTest's own classes under XCUICoordinate, in none of its headers.
@interface XCPointerEventPath : NSObject
- (instancetype)initForTouchAtPoint:(CGPoint)point offset:(double)seconds;
- (void)moveToPoint:(CGPoint)point atOffset:(double)seconds;
- (void)liftUpAtOffset:(double)seconds;
@end

@interface XCSynthesizedEventRecord : NSObject
- (instancetype)initWithName:(NSString *)name interfaceOrientation:(long long)orientation;
- (void)addPointerEventPath:(XCPointerEventPath *)path;
@end

@protocol CampfireEventSynthesizer
- (void)synthesizeEvent:(XCSynthesizedEventRecord *)event completion:(void (^)(BOOL, NSError *))completion;
@end

@interface XCUIDevice (Fingers)
- (id<CampfireEventSynthesizer>)eventSynthesizer;
@end

static CGPoint pointOf(NSArray<NSNumber *> *step) {
    return CGPointMake(step[0].doubleValue, step[1].doubleValue);
}

BOOL moveFingers(NSArray<NSArray<NSArray<NSNumber *> *> *> *fingers) {
    XCSynthesizedEventRecord *event = [[NSClassFromString(@"XCSynthesizedEventRecord") alloc] initWithName:@"fingers"
                                                                                      interfaceOrientation:UIInterfaceOrientationPortrait];
    for (NSArray<NSArray<NSNumber *> *> *steps in fingers) {
        XCPointerEventPath *path = [[NSClassFromString(@"XCPointerEventPath") alloc] initForTouchAtPoint:pointOf(steps.firstObject)
                                                                                                  offset:steps.firstObject[2].doubleValue];
        for (NSArray<NSNumber *> *step in [steps subarrayWithRange:NSMakeRange(1, steps.count - 1)]) {
            [path moveToPoint:pointOf(step) atOffset:step[2].doubleValue];
        }
        [path liftUpAtOffset:steps.lastObject[2].doubleValue + 0.02];
        [event addPointerEventPath:path];
    }
    dispatch_semaphore_t done = dispatch_semaphore_create(0);
    __block BOOL performed = NO;
    [[XCUIDevice.sharedDevice eventSynthesizer] synthesizeEvent:event completion:^(BOOL succeeded, NSError *error) {
        performed = succeeded && error == nil;
        dispatch_semaphore_signal(done);
    }];
    return dispatch_semaphore_wait(done, dispatch_time(DISPATCH_TIME_NOW, 20 * NSEC_PER_SEC)) == 0 && performed;
}
