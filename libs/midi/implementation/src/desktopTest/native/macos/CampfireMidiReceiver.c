/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */

// A virtual MIDI destination for the tests (VirtualDestination.kt), whose bytes are read back in the order they arrive.

#include <CoreMIDI/CoreMIDI.h>
#include <jni.h>
#include <unistd.h>

static int bytes[2];

static void receive(const MIDIPacketList *packets, void *unused, void *unusedSource) {
    const MIDIPacket *packet = &packets->packet[0];
    for (UInt32 index = 0; index < packets->numPackets; index++) {
        if (write(bytes[1], packet->data, packet->length) < 0) return;
        packet = MIDIPacketNext(packet);
    }
}

JNIEXPORT jint JNICALL Java_com_pandulapeter_campfire_midi_implementation_VirtualDestination_create(JNIEnv *env, jclass class, jstring name) {
    MIDIClientRef client;
    MIDIEndpointRef destination;
    if (pipe(bytes) != 0) return -1;
    OSStatus status = MIDIClientCreate(CFSTR("Campfire test"), NULL, NULL, &client);
    if (status != noErr) return status;
    const jchar *characters = (*env)->GetStringChars(env, name, NULL);
    CFStringRef destinationName = CFStringCreateWithCharacters(NULL, characters, (*env)->GetStringLength(env, name));
    (*env)->ReleaseStringChars(env, name, characters);
    status = MIDIDestinationCreate(client, destinationName, receive, NULL, &destination);
    CFRelease(destinationName);
    return status;
}

JNIEXPORT jint JNICALL Java_com_pandulapeter_campfire_midi_implementation_VirtualDestination_read(JNIEnv *env, jclass class) {
    unsigned char byte;
    return read(bytes[0], &byte, 1) == 1 ? byte : -1;
}
