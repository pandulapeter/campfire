/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */

// The macOS MIDI helper (NativeMidi.kt), over CoreMIDI. An error is CoreMIDI's own OSStatus.

#include <CoreFoundation/CoreFoundation.h>
#include <CoreMIDI/CoreMIDI.h>
#include <jni.h>
#include <pthread.h>
#include <stdbool.h>
#include <stdlib.h>

// paramErr, whose header is Carbon’s.
static const OSStatus PARAMETER_ERROR = -50;

static pthread_mutex_t lock = PTHREAD_MUTEX_INITIALIZER;
static pthread_cond_t answered = PTHREAD_COND_INITIALIZER;
static bool isRunning, isAnswered;
static OSStatus clientStatus;
static MIDIPortRef outputPort;

// CoreMIDI tells a client of a device connected later through the run loop of the thread that made it, and lists it only
// once it has: so the client is made on a thread of its own, whose loop runs for as long as the process does. The thread is
// never attached to the virtual machine, which would otherwise wait for it at exit.
static void *runClient(void *unused) {
    MIDIClientRef client = 0;
    MIDIPortRef port = 0;
    OSStatus status = MIDIClientCreate(CFSTR("Campfire"), NULL, NULL, &client);
    if (status == noErr) status = MIDIOutputPortCreate(client, CFSTR("Campfire"), &port);
    if (status != noErr && client != 0) MIDIClientDispose(client);
    pthread_mutex_lock(&lock);
    clientStatus = status;
    outputPort = port;
    isAnswered = true;
    // A client that could not be made is tried again by the next call.
    isRunning = status == noErr;
    pthread_cond_broadcast(&answered);
    pthread_mutex_unlock(&lock);
    if (status != noErr) return NULL;
    // A loop with nothing in it returns at once.
    CFRunLoopSourceContext context = {0};
    CFRunLoopAddSource(CFRunLoopGetCurrent(), CFRunLoopSourceCreate(NULL, 0, &context), kCFRunLoopDefaultMode);
    for (;;) CFRunLoopRun();
}

/** Waits for the client, for good where the system's MIDI server does not answer. */
static OSStatus prepareClient(MIDIPortRef *port) {
    pthread_mutex_lock(&lock);
    if (!isRunning) {
        pthread_t thread;
        isRunning = true;
        isAnswered = false;
        if (pthread_create(&thread, NULL, runClient, NULL) == 0) {
            pthread_detach(thread);
        } else {
            isRunning = false;
            isAnswered = true;
            clientStatus = kMIDIUnknownError;
        }
    }
    while (!isAnswered) pthread_cond_wait(&answered, &lock);
    OSStatus status = clientStatus;
    *port = outputPort;
    pthread_mutex_unlock(&lock);
    return status;
}

/** Whether [endpoint] can be sent to: MIDISend itself accepts one whose device is gone, and says nothing. */
static OSStatus statusOf(MIDIEndpointRef endpoint) {
    SInt32 uniqueId, isOffline;
    OSStatus status = MIDIObjectGetIntegerProperty(endpoint, kMIDIPropertyUniqueID, &uniqueId);
    // What CoreMIDI says of an endpoint that is gone, its reference being good for nothing any more.
    if (status == PARAMETER_ERROR) return kMIDIObjectNotFound;
    if (status != noErr) return status;
    // A device its driver remembers keeps its endpoints while it is unplugged. Virtual ones have no such property.
    if (MIDIObjectGetIntegerProperty(endpoint, kMIDIPropertyOffline, &isOffline) == noErr && isOffline) return kMIDIObjectNotFound;
    return noErr;
}

/** As UTF-16, which both sides hold: NewStringUTF takes the virtual machine's modified UTF-8. */
static jstring javaNameOf(JNIEnv *env, MIDIEndpointRef endpoint) {
    CFStringRef name = NULL;
    if (MIDIObjectGetStringProperty(endpoint, kMIDIPropertyDisplayName, &name) != noErr || name == NULL) return NULL;
    CFIndex length = CFStringGetLength(name);
    UniChar *characters = malloc((size_t) (length > 0 ? length : 1) * sizeof(UniChar));
    CFStringGetCharacters(name, CFRangeMake(0, length), characters);
    CFRelease(name);
    jstring result = (*env)->NewString(env, characters, (jsize) length);
    free(characters);
    return result;
}

static bool isNamed(JNIEnv *env, MIDIEndpointRef endpoint, jstring name) {
    CFStringRef found = NULL;
    if (MIDIObjectGetStringProperty(endpoint, kMIDIPropertyDisplayName, &found) != noErr || found == NULL) return false;
    const jchar *characters = (*env)->GetStringChars(env, name, NULL);
    CFStringRef expected = CFStringCreateWithCharacters(NULL, characters, (*env)->GetStringLength(env, name));
    (*env)->ReleaseStringChars(env, name, characters);
    bool isSame = CFEqual(found, expected);
    CFRelease(expected);
    CFRelease(found);
    return isSame;
}

JNIEXPORT jint JNICALL Java_com_pandulapeter_campfire_midi_implementation_NativeMidi_list(
    JNIEnv *env, jclass class, jintArray handles, jintArray uniqueIds, jobjectArray names, jintArray error) {
    MIDIPortRef port;
    OSStatus status = prepareClient(&port);
    if (status != noErr) {
        (*env)->SetIntArrayRegion(env, error, 0, 1, (jint *) &status);
        return 0;
    }
    jsize capacity = (*env)->GetArrayLength(env, handles);
    ItemCount destinations = MIDIGetNumberOfDestinations();
    jsize count = 0;
    for (ItemCount index = 0; index < destinations && count < capacity; index++) {
        MIDIEndpointRef endpoint = MIDIGetDestination(index);
        if (endpoint == 0 || statusOf(endpoint) != noErr) continue;
        jstring name = javaNameOf(env, endpoint);
        if (name == NULL) continue;
        SInt32 uniqueId = 0;
        MIDIEntityRef entity = 0;
        // Another program's endpoint, which belongs to no device, gets a new ID each time that program starts.
        if (MIDIEndpointGetEntity(endpoint, &entity) == noErr && entity != 0) {
            MIDIObjectGetIntegerProperty(endpoint, kMIDIPropertyUniqueID, &uniqueId);
        }
        jint handle = (jint) endpoint, identity = uniqueId;
        (*env)->SetIntArrayRegion(env, handles, count, 1, &handle);
        (*env)->SetIntArrayRegion(env, uniqueIds, count, 1, &identity);
        (*env)->SetObjectArrayElement(env, names, count, name);
        (*env)->DeleteLocalRef(env, name);
        count++;
    }
    return count;
}

// One port sends to every endpoint, so opening one only checks that it is there: the endpoint is the port handed back.
JNIEXPORT jlong JNICALL Java_com_pandulapeter_campfire_midi_implementation_NativeMidi_open(
    JNIEnv *env, jclass class, jint handle, jstring name, jintArray error) {
    MIDIPortRef port;
    OSStatus status = prepareClient(&port);
    MIDIEndpointRef endpoint = (MIDIEndpointRef) handle;
    if (status == noErr) status = statusOf(endpoint);
    if (status == noErr && !isNamed(env, endpoint, name)) status = kMIDIObjectNotFound;
    (*env)->SetIntArrayRegion(env, error, 0, 1, (jint *) &status);
    return status == noErr ? (jlong) endpoint : 0;
}

JNIEXPORT jint JNICALL Java_com_pandulapeter_campfire_midi_implementation_NativeMidi_send(
    JNIEnv *env, jclass class, jlong opened, jbyteArray message) {
    MIDIPortRef port;
    OSStatus status = prepareClient(&port);
    MIDIEndpointRef endpoint = (MIDIEndpointRef) opened;
    if (status == noErr) status = statusOf(endpoint);
    if (status != noErr) return status;
    jsize length = (*env)->GetArrayLength(env, message);
    size_t size = sizeof(MIDIPacketList) + (size_t) length;
    MIDIPacketList *packets = malloc(size);
    jbyte *bytes = (*env)->GetByteArrayElements(env, message, NULL);
    MIDIPacket *packet = MIDIPacketListAdd(packets, size, MIDIPacketListInit(packets), 0, (ByteCount) length, (const Byte *) bytes);
    (*env)->ReleaseByteArrayElements(env, message, bytes, JNI_ABORT);
    status = packet == NULL ? kMIDIMessageSendErr : MIDISend(port, endpoint, packets);
    free(packets);
    return status;
}

JNIEXPORT void JNICALL Java_com_pandulapeter_campfire_midi_implementation_NativeMidi_close(JNIEnv *env, jclass class, jlong opened) {}
