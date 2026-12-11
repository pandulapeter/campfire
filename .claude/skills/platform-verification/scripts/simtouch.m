/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */

// simtouch: sends touches to a booted iOS Simulator device by UDID through SimulatorKit's own Indigo HID
// path (the one DeviceHub / Simulator.app and idb use), so no window needs to be in front and nothing
// can leak to other apps. Coordinates are in points of the device's portrait screen.
//
//   simtouch <udid> tap x y
//   simtouch <udid> longpress x y [ms=1000]
//   simtouch <udid> swipe x1 y1 x2 y2 [ms=300]
//   simtouch <udid> pinch x y r1 r2 [ms=600]          (two fingers around x y, r points from it)
//   simtouch <udid> drag x1 y1 x2 y2 holdMs moveMs      (press, hold, then move: reorder handles)
//
// A touch starting within 6 pt of a screen border is flagged as an edge touch (left, right, top,
// bottom), which system edge gestures need (home indicator swipe, Safari back swipe).
//
// Build: xcrun clang -fobjc-arc -framework Foundation -framework CoreGraphics -o simtouch simtouch.m
#import <Foundation/Foundation.h>
#import <CoreGraphics/CoreGraphics.h>
#import <dlfcn.h>
#import <objc/message.h>

// SimulatorKit: IndigoHIDMessageForMouseNSEvent(point, secondPoint, target, NSEventType, edge, screenSize).
// The points are divided by the size into 0..1 ratios. Returns a calloc'd message, or NULL for a drag
// event sent less than ~16 ms after the previous one. Edge: 0 none, 1 left, 2 right, 3 bottom, 4 top.
typedef void *(*MouseMessageFn)(CGPoint *p0, CGPoint *p1, uint32_t target, NSInteger eventType, NSInteger edge, CGSize size);

enum { DOWN = 1 /* NSEventTypeLeftMouseDown */, UP = 2 /* LeftMouseUp */, MOVE = 6 /* LeftMouseDragged */ };
static const uint32_t TOUCH_TARGET = 0x32; // the digitizer, as in idb

static MouseMessageFn gMessage;
static id gClient;
static CGSize gSize;
static NSInteger gEdge;
static dispatch_queue_t gQueue;

static void die(NSString *s) {
    fprintf(stderr, "simtouch: %s\n", s.UTF8String);
    exit(1);
}

static CGPoint gSecond;
static BOOL gHasSecond;

static void send(CGPoint p, NSInteger type) {
    void *msg = gMessage(&p, gHasSecond ? &gSecond : NULL, TOUCH_TARGET, type, gEdge, gSize);
    if (!msg) return;
    dispatch_semaphore_t done = dispatch_semaphore_create(0);
    __block NSError *error = nil;
    ((void (*)(id, SEL, void *, BOOL, dispatch_queue_t, void (^)(NSError *)))objc_msgSend)(
        gClient, sel_registerName("sendWithMessage:freeWhenDone:completionQueue:completion:"), msg, YES, gQueue,
        ^(NSError *e) { error = e; dispatch_semaphore_signal(done); });
    dispatch_semaphore_wait(done, DISPATCH_TIME_FOREVER);
    if (error) die([NSString stringWithFormat:@"send failed: %@", error]);
}

static void sleepMs(double ms) { if (ms > 0) usleep((useconds_t)(ms * 1000)); }

static void move(CGPoint from, CGPoint to, double ms) {
    int steps = MAX(1, (int)(ms / 20)); // 50 Hz, above the builder's 16 ms drag throttle
    for (int i = 1; i <= steps; i++) {
        sleepMs(20);
        double t = (double)i / steps;
        send(CGPointMake(from.x + (to.x - from.x) * t, from.y + (to.y - from.y) * t), MOVE);
    }
    sleepMs(20);
}

static NSString *developerDir(void) {
    const char *env = getenv("DEVELOPER_DIR");
    if (env) return @(env);
    FILE *f = popen("/usr/bin/xcode-select -p", "r");
    char buf[1024] = {0};
    if (f) { fgets(buf, sizeof buf, f); pclose(f); }
    NSString *dir = [@(buf) stringByTrimmingCharactersInSet:NSCharacterSet.whitespaceAndNewlineCharacterSet];
    return dir.length ? dir : @"/Applications/Xcode.app/Contents/Developer";
}

static void loadFrameworks(NSString *devDir) {
    if (!dlopen("/Library/Developer/PrivateFrameworks/CoreSimulator.framework/CoreSimulator", RTLD_NOW))
        die([NSString stringWithFormat:@"cannot load CoreSimulator: %s", dlerror()]);
    NSArray *candidates = @[
        @"../SharedFrameworks/SimulatorKit.framework/SimulatorKit",          // Xcode 26/27
        @"Library/PrivateFrameworks/SimulatorKit.framework/SimulatorKit",    // older Xcodes
    ];
    void *handle = NULL;
    for (NSString *rel in candidates)
        if ((handle = dlopen([devDir stringByAppendingPathComponent:rel].stringByStandardizingPath.UTF8String, RTLD_NOW))) break;
    if (!handle) die(@"cannot find SimulatorKit.framework next to the developer dir");
    gMessage = (MouseMessageFn)dlsym(handle, "IndigoHIDMessageForMouseNSEvent");
    if (!gMessage) die(@"IndigoHIDMessageForMouseNSEvent not found in SimulatorKit");
}

static id findDevice(NSString *devDir, NSString *udid) {
    NSError *error = nil;
    id context = ((id (*)(id, SEL, NSString *, NSError **))objc_msgSend)(NSClassFromString(@"SimServiceContext"),
        sel_registerName("sharedServiceContextForDeveloperDir:error:"), devDir, &error);
    if (!context) die([NSString stringWithFormat:@"no service context: %@", error]);
    id set = ((id (*)(id, SEL, NSError **))objc_msgSend)(context, sel_registerName("defaultDeviceSetWithError:"), &error);
    if (!set) die([NSString stringWithFormat:@"no device set: %@", error]);
    for (id device in [set valueForKey:@"devices"])
        if ([[[device valueForKey:@"UDID"] UUIDString] caseInsensitiveCompare:udid] == NSOrderedSame) return device;
    die([NSString stringWithFormat:@"no device %@", udid]);
    return nil;
}

static NSInteger edgeOf(CGPoint p) {
    const double margin = 6;
    if (p.x <= margin) return 1;
    if (p.x >= gSize.width - margin) return 2;
    if (p.y >= gSize.height - margin) return 3;
    if (p.y <= margin) return 4;
    return 0;
}

int main(int argc, const char **argv) {
    @autoreleasepool {
        if (argc < 5) die(@"usage: simtouch <udid> tap x y | longpress x y [ms] | swipe x1 y1 x2 y2 [ms] | drag x1 y1 x2 y2 holdMs moveMs");
        NSString *devDir = developerDir();
        loadFrameworks(devDir);
        id device = findDevice(devDir, @(argv[1]));
        if ([[device valueForKey:@"state"] integerValue] != 3) die(@"device is not booted");

        id type = [device valueForKey:@"deviceType"];
        CGSize pixels = [[type valueForKey:@"mainScreenSize"] sizeValue];
        double scale = [[type valueForKey:@"mainScreenScale"] doubleValue];
        gSize = CGSizeMake(pixels.width / scale, pixels.height / scale);

        NSError *error = nil;
        gQueue = dispatch_queue_create("simtouch", DISPATCH_QUEUE_SERIAL);
        gClient = ((id (*)(id, SEL, id, NSError **))objc_msgSend)(
            [NSClassFromString(@"_TtC12SimulatorKit24SimDeviceLegacyHIDClient") alloc],
            sel_registerName("initWithDevice:error:"), device, &error);
        if (!gClient) die([NSString stringWithFormat:@"no HID client: %@", error]);

        NSString *cmd = @(argv[2]);
        double a[6] = {0};
        for (int i = 3; i < argc && i < 9; i++) a[i - 3] = atof(argv[i]);
        int n = argc - 3;
        CGPoint p0 = CGPointMake(a[0], a[1]);
        gEdge = edgeOf(p0);

        if ([cmd isEqualToString:@"tap"]) {
            send(p0, DOWN); sleepMs(50); send(p0, UP);
        } else if ([cmd isEqualToString:@"longpress"]) {
            send(p0, DOWN); sleepMs(n >= 3 ? a[2] : 1000); send(p0, UP);
        } else if ([cmd isEqualToString:@"swipe"] && n >= 4) {
            CGPoint p1 = CGPointMake(a[2], a[3]);
            send(p0, DOWN); move(p0, p1, n >= 5 ? a[4] : 300); send(p1, UP);
        } else if ([cmd isEqualToString:@"drag"] && n >= 6) {
            CGPoint p1 = CGPointMake(a[2], a[3]);
            send(p0, DOWN); sleepMs(a[4]); move(p0, p1, a[5]); sleepMs(100); send(p1, UP);
        } else if ([cmd isEqualToString:@"pinch"] && n >= 4) {
            // Two fingers side by side around x y, from r1 to r2 points away from it.
            double ms = n >= 5 ? a[4] : 600;
            int steps = MAX(1, (int)(ms / 20));
            gHasSecond = YES;
            gEdge = 0;
            for (int i = 0; i <= steps + 1; i++) {
                double r = a[2] + (a[3] - a[2]) * MIN(1.0, (double)i / steps);
                gSecond = CGPointMake(a[0] + r, a[1]);
                send(CGPointMake(a[0] - r, a[1]), i == 0 ? DOWN : i > steps ? UP : MOVE);
                sleepMs(20);
            }
        } else {
            die(@"unknown command or missing arguments");
        }
    }
    return 0;
}
