/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */

// A virtual MIDI output for the tests (VirtualDestination.kt), whose bytes are read back in the order they arrive. It asks the
// kernel itself, over the sequencer's device and not through ALSA's library, so that our own use of that is not checked by itself.

#include <errno.h>
#include <fcntl.h>
#include <jni.h>
#include <sound/asequencer.h>
#include <string.h>
#include <sys/ioctl.h>
#include <unistd.h>

static int sequencer;
static unsigned char bytes[3];
static int length, next;

JNIEXPORT jint JNICALL Java_com_pandulapeter_campfire_midi_implementation_VirtualDestination_create(JNIEnv *env, jclass class, jstring name) {
    struct snd_seq_client_info client = {0};
    struct snd_seq_port_info port = {0};
    sequencer = open("/dev/snd/seq", O_RDWR);
    if (sequencer < 0 || ioctl(sequencer, SNDRV_SEQ_IOCTL_CLIENT_ID, &client.client) < 0) return -errno;
    if (ioctl(sequencer, SNDRV_SEQ_IOCTL_GET_CLIENT_INFO, &client) < 0) return -errno;
    const char *characters = (*env)->GetStringUTFChars(env, name, NULL);
    strncpy(client.name, characters, sizeof(client.name) - 1);
    strncpy(port.name, characters, sizeof(port.name) - 1);
    (*env)->ReleaseStringUTFChars(env, name, characters);
    port.addr.client = client.client;
    port.capability = SNDRV_SEQ_PORT_CAP_WRITE | SNDRV_SEQ_PORT_CAP_SUBS_WRITE;
    port.type = SNDRV_SEQ_PORT_TYPE_MIDI_GENERIC | SNDRV_SEQ_PORT_TYPE_APPLICATION;
    if (ioctl(sequencer, SNDRV_SEQ_IOCTL_SET_CLIENT_INFO, &client) < 0) return -errno;
    return ioctl(sequencer, SNDRV_SEQ_IOCTL_CREATE_PORT, &port) < 0 ? -errno : 0;
}

JNIEXPORT jint JNICALL Java_com_pandulapeter_campfire_midi_implementation_VirtualDestination_read(JNIEnv *env, jclass class) {
    while (next == length) {
        struct snd_seq_event event;
        if (read(sequencer, &event, sizeof(event)) != sizeof(event)) return -1;
        next = length = 0;
        if (event.type == SNDRV_SEQ_EVENT_CONTROLLER) {
            bytes[length++] = (unsigned char) (0xB0 | event.data.control.channel);
            bytes[length++] = (unsigned char) event.data.control.param;
            bytes[length++] = (unsigned char) event.data.control.value;
        } else if (event.type == SNDRV_SEQ_EVENT_PGMCHANGE) {
            bytes[length++] = (unsigned char) (0xC0 | event.data.control.channel);
            bytes[length++] = (unsigned char) event.data.control.value;
        }
    }
    return bytes[next++];
}
