/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */

// The Linux MIDI helper (NativeMidi.kt), over ALSA's sequencer, which lists the devices, other programs, and Bluetooth
// alike. An error is ALSA's own, a negated errno.
//
// ALSA is reached through dlopen, with the little it needs declared here, so that the library builds with a bare C compiler
// and loads on a system without ALSA, which then only cannot send.

#include <dlfcn.h>
#include <errno.h>
#include <jni.h>
#include <pthread.h>
#include <stdbool.h>
#include <stdint.h>
#include <stdlib.h>
#include <string.h>

enum { OPEN_OUTPUT = 1, NONBLOCK = 1 };
enum { CAN_READ = 1 << 0, CAN_WRITE = 1 << 1, CAN_SUBSCRIBE_WRITE = 1 << 6, NO_EXPORT = 1 << 7, INACTIVE = 1 << 8 };
enum { TYPE_APPLICATION = 1 << 20 };
enum { SYSTEM_CLIENT = 0, DIRECT_QUEUE = 253, NO_EVENT = 255 };

/** snd_seq_event_t, the same on every architecture as it is what the kernel takes. */
typedef struct {
    uint8_t type, flags, tag, queue;
    uint32_t time[2];
    uint8_t sourceClient, sourcePort, destinationClient, destinationPort;
    uint32_t data[3];
} __attribute__((packed)) Event;

_Static_assert(sizeof(Event) == 28, "An event is as large as ALSA's");

static struct {
    int (*snd_seq_open)(void **, const char *, int, int);
    int (*snd_seq_close)(void *);
    int (*snd_seq_set_client_name)(void *, const char *);
    int (*snd_seq_create_simple_port)(void *, const char *, unsigned int, unsigned int);
    int (*snd_seq_connect_to)(void *, int, int, int);
    int (*snd_seq_event_output_direct)(void *, Event *);
    int (*snd_seq_client_info_malloc)(void **);
    void (*snd_seq_client_info_free)(void *);
    void (*snd_seq_client_info_set_client)(void *, int);
    int (*snd_seq_client_info_get_client)(const void *);
    const char *(*snd_seq_client_info_get_name)(void *);
    int (*snd_seq_query_next_client)(void *, void *);
    int (*snd_seq_get_any_client_info)(void *, int, void *);
    int (*snd_seq_port_info_malloc)(void **);
    void (*snd_seq_port_info_free)(void *);
    void (*snd_seq_port_info_set_client)(void *, int);
    void (*snd_seq_port_info_set_port)(void *, int);
    int (*snd_seq_port_info_get_port)(const void *);
    const char *(*snd_seq_port_info_get_name)(const void *);
    unsigned int (*snd_seq_port_info_get_capability)(const void *);
    int (*snd_seq_query_next_port)(void *, void *);
    int (*snd_seq_get_any_port_info)(void *, int, int, void *);
    int (*snd_midi_event_new)(size_t, void **);
    void (*snd_midi_event_free)(void *);
    long (*snd_midi_event_encode)(void *, const unsigned char *, long, Event *);
} alsa;

static const char *const SYMBOLS[] = {
    "snd_seq_open", "snd_seq_close", "snd_seq_set_client_name", "snd_seq_create_simple_port", "snd_seq_connect_to",
    "snd_seq_event_output_direct", "snd_seq_client_info_malloc", "snd_seq_client_info_free",
    "snd_seq_client_info_set_client", "snd_seq_client_info_get_client", "snd_seq_client_info_get_name",
    "snd_seq_query_next_client", "snd_seq_get_any_client_info", "snd_seq_port_info_malloc", "snd_seq_port_info_free",
    "snd_seq_port_info_set_client", "snd_seq_port_info_set_port", "snd_seq_port_info_get_port",
    "snd_seq_port_info_get_name", "snd_seq_port_info_get_capability", "snd_seq_query_next_port",
    "snd_seq_get_any_port_info", "snd_midi_event_new", "snd_midi_event_free", "snd_midi_event_encode",
};

// loadAlsa fills the table above slot by slot in this order.
_Static_assert(sizeof(alsa) == sizeof(SYMBOLS) / sizeof(SYMBOLS[0]) * sizeof(void *), "Every function has its name");

static pthread_once_t loading = PTHREAD_ONCE_INIT;
static bool isLoaded;

static void loadAlsa(void) {
    void *library = dlopen("libasound.so.2", RTLD_NOW | RTLD_LOCAL);
    if (library == NULL) return;
    for (size_t index = 0; index < sizeof(SYMBOLS) / sizeof(SYMBOLS[0]); index++) {
        void *symbol = dlsym(library, SYMBOLS[index]);
        if (symbol == NULL) return;
        memcpy((void **) &alsa + index, &symbol, sizeof(symbol));
    }
    isLoaded = true;
}

/** A client of the sequencer's, made for one listing or one sound: nothing of Campfire is left in the system between them. */
static int openSequencer(void **sequencer) {
    pthread_once(&loading, loadAlsa);
    if (!isLoaded) return -ELIBACC;
    int status = alsa.snd_seq_open(sequencer, "default", OPEN_OUTPUT, NONBLOCK);
    if (status < 0) return status;
    alsa.snd_seq_set_client_name(*sequencer, "Campfire");
    return 0;
}

static bool isOutput(const void *port) {
    unsigned int capability = alsa.snd_seq_port_info_get_capability(port);
    unsigned int needed = CAN_WRITE | CAN_SUBSCRIBE_WRITE;
    return (capability & needed) == needed && (capability & (NO_EXPORT | INACTIVE)) == 0;
}

/**
 * The device's name and its port's, or the port's alone where that says the device already. Java decodes it: a name is cut
 * at 63 bytes, in the middle of a character if need be, which NewStringUTF must not be given.
 */
static jstring javaNameOf(JNIEnv *env, void *client, const void *port) {
    const char *clientName = alsa.snd_seq_client_info_get_name(client);
    const char *portName = alsa.snd_seq_port_info_get_name(port);
    size_t clientLength = strlen(clientName), portLength = strlen(portName);
    bool isPortEnough = strncmp(portName, clientName, clientLength) == 0;
    size_t prefix = isPortEnough ? 0 : clientLength + 1;
    jbyteArray bytes = (*env)->NewByteArray(env, (jsize) (prefix + portLength));
    if (bytes == NULL) return NULL;
    if (!isPortEnough) {
        (*env)->SetByteArrayRegion(env, bytes, 0, (jsize) clientLength, (const jbyte *) clientName);
        (*env)->SetByteArrayRegion(env, bytes, (jsize) clientLength, 1, (const jbyte *) " ");
    }
    (*env)->SetByteArrayRegion(env, bytes, (jsize) prefix, (jsize) portLength, (const jbyte *) portName);
    jclass string = (*env)->FindClass(env, "java/lang/String");
    jmethodID decode = (*env)->GetMethodID(env, string, "<init>", "([BLjava/lang/String;)V");
    jstring charset = (*env)->NewStringUTF(env, "UTF-8");
    jstring name = (*env)->NewObject(env, string, decode, bytes, charset);
    (*env)->DeleteLocalRef(env, charset);
    (*env)->DeleteLocalRef(env, string);
    (*env)->DeleteLocalRef(env, bytes);
    return name;
}

static jint handleOf(int client, int port) { return client << 8 | port; }

JNIEXPORT jint JNICALL Java_com_pandulapeter_campfire_midi_implementation_NativeMidi_list(
    JNIEnv *env, jclass class, jintArray handles, jintArray uniqueIds, jobjectArray names, jintArray error) {
    void *sequencer, *client = NULL, *port = NULL;
    jint status = openSequencer(&sequencer);
    if (status < 0) {
        (*env)->SetIntArrayRegion(env, error, 0, 1, &status);
        return 0;
    }
    jsize capacity = (*env)->GetArrayLength(env, handles), count = 0;
    if (alsa.snd_seq_client_info_malloc(&client) == 0 && alsa.snd_seq_port_info_malloc(&port) == 0) {
        alsa.snd_seq_client_info_set_client(client, -1);
        while (alsa.snd_seq_query_next_client(sequencer, client) >= 0) {
            int clientId = alsa.snd_seq_client_info_get_client(client);
            if (clientId == SYSTEM_CLIENT) continue;
            alsa.snd_seq_port_info_set_client(port, clientId);
            alsa.snd_seq_port_info_set_port(port, -1);
            while (count < capacity && alsa.snd_seq_query_next_port(sequencer, port) >= 0) {
                if (!isOutput(port)) continue;
                jstring name = javaNameOf(env, client, port);
                if (name == NULL) break;
                jint handle = handleOf(clientId, alsa.snd_seq_port_info_get_port(port));
                (*env)->SetIntArrayRegion(env, handles, count, 1, &handle);
                (*env)->SetObjectArrayElement(env, names, count, name);
                (*env)->DeleteLocalRef(env, name);
                count++;
            }
        }
    }
    if (port != NULL) alsa.snd_seq_port_info_free(port);
    if (client != NULL) alsa.snd_seq_client_info_free(client);
    alsa.snd_seq_close(sequencer);
    return count;
}

static bool isNamed(JNIEnv *env, void *sequencer, int clientId, int portId, jstring name) {
    void *client = NULL, *port = NULL;
    bool isSame = false;
    if (alsa.snd_seq_client_info_malloc(&client) == 0 && alsa.snd_seq_port_info_malloc(&port) == 0 &&
        alsa.snd_seq_get_any_client_info(sequencer, clientId, client) == 0 &&
        alsa.snd_seq_get_any_port_info(sequencer, clientId, portId, port) == 0 && isOutput(port)) {
        jstring found = javaNameOf(env, client, port);
        if (found != NULL) {
            jclass string = (*env)->GetObjectClass(env, found);
            isSame = (*env)->CallBooleanMethod(env, found, (*env)->GetMethodID(env, string, "equals", "(Ljava/lang/Object;)Z"), name) &&
                !(*env)->ExceptionCheck(env);
        }
    }
    if (port != NULL) alsa.snd_seq_port_info_free(port);
    if (client != NULL) alsa.snd_seq_client_info_free(client);
    return isSame;
}

typedef struct {
    void *sequencer;
    int source;
    uint8_t client, port;
} Output;

// A device's port is open only while something is connected to it, which is also how another program's hold on it shows.
JNIEXPORT jlong JNICALL Java_com_pandulapeter_campfire_midi_implementation_NativeMidi_open(
    JNIEnv *env, jclass class, jint handle, jstring name, jintArray error) {
    void *sequencer;
    Output *output = NULL;
    int client = handle >> 8, port = handle & 0xFF, source = 0;
    jint status = openSequencer(&sequencer);
    if (status == 0) {
        if (!isNamed(env, sequencer, client, port, name)) status = -ENODEV;
        if (status == 0) {
            source = alsa.snd_seq_create_simple_port(sequencer, "Campfire", CAN_READ | NO_EXPORT, TYPE_APPLICATION);
            status = source < 0 ? source : alsa.snd_seq_connect_to(sequencer, source, client, port);
        }
        if (status == 0 && (output = malloc(sizeof(Output))) == NULL) status = -ENOMEM;
        if (status == 0) {
            *output = (Output) {.sequencer = sequencer, .source = source, .client = (uint8_t) client, .port = (uint8_t) port};
        } else {
            alsa.snd_seq_close(sequencer);
        }
    }
    (*env)->SetIntArrayRegion(env, error, 0, 1, &status);
    return (jlong) (intptr_t) output;
}

JNIEXPORT jint JNICALL Java_com_pandulapeter_campfire_midi_implementation_NativeMidi_send(
    JNIEnv *env, jclass class, jlong opened, jbyteArray message) {
    Output *output = (Output *) (intptr_t) opened;
    jsize length = (*env)->GetArrayLength(env, message);
    void *encoder;
    int status = alsa.snd_midi_event_new((size_t) length, &encoder);
    if (status < 0) return status;
    Event event = {.type = NO_EVENT};
    jbyte *bytes = (*env)->GetByteArrayElements(env, message, NULL);
    long encoded = alsa.snd_midi_event_encode(encoder, (const unsigned char *) bytes, length, &event);
    if (encoded != length || event.type == NO_EVENT) {
        status = -EINVAL;
    } else {
        // To the very port, never to whoever is connected: that is nobody once the device is gone, and no error.
        event.queue = DIRECT_QUEUE;
        event.sourcePort = (uint8_t) output->source;
        event.destinationClient = output->client;
        event.destinationPort = output->port;
        status = alsa.snd_seq_event_output_direct(output->sequencer, &event);
    }
    (*env)->ReleaseByteArrayElements(env, message, bytes, JNI_ABORT);
    alsa.snd_midi_event_free(encoder);
    return status < 0 ? status : 0;
}

// The system hands a device what is still on its way before it lets go of it.
JNIEXPORT void JNICALL Java_com_pandulapeter_campfire_midi_implementation_NativeMidi_close(JNIEnv *env, jclass class, jlong opened) {
    Output *output = (Output *) (intptr_t) opened;
    alsa.snd_seq_close(output->sequencer);
    free(output);
}
