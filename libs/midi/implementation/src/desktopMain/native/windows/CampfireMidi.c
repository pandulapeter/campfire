/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */

// The Windows MIDI helper (NativeMidi.kt), over WinMM. An error is WinMM's own MMRESULT.

#include <windows.h>
#include <mmsystem.h>
#include <jni.h>
#include <stdint.h>
#include <wchar.h>

JNIEXPORT jint JNICALL Java_com_pandulapeter_campfire_midi_implementation_NativeMidi_list(
    JNIEnv *env, jclass class, jintArray handles, jintArray uniqueIds, jobjectArray names, jintArray error) {
    jsize capacity = (*env)->GetArrayLength(env, handles);
    UINT devices = midiOutGetNumDevs();
    jsize count = 0;
    // Counted from 0, so the MIDI Mapper (-1) is not among them.
    for (UINT device = 0; device < devices && count < capacity; device++) {
        MIDIOUTCAPSW capabilities;
        // One unplugged since they were counted.
        if (midiOutGetDevCapsW(device, &capabilities, sizeof(capabilities)) != MMSYSERR_NOERROR) continue;
        jstring name = (*env)->NewString(env, (const jchar *) capabilities.szPname, (jsize) wcslen(capabilities.szPname));
        if (name == NULL) return 0;
        jint handle = (jint) device;
        (*env)->SetIntArrayRegion(env, handles, count, 1, &handle);
        (*env)->SetObjectArrayElement(env, names, count, name);
        (*env)->DeleteLocalRef(env, name);
        count++;
    }
    return count;
}

static BOOL isNamed(JNIEnv *env, UINT device, jstring name) {
    MIDIOUTCAPSW capabilities;
    if (midiOutGetDevCapsW(device, &capabilities, sizeof(capabilities)) != MMSYSERR_NOERROR) return FALSE;
    size_t length = wcslen(capabilities.szPname);
    if (length != (size_t) (*env)->GetStringLength(env, name)) return FALSE;
    const jchar *characters = (*env)->GetStringChars(env, name, NULL);
    BOOL isSame = characters != NULL && wmemcmp(capabilities.szPname, (const wchar_t *) characters, length) == 0;
    if (characters != NULL) (*env)->ReleaseStringChars(env, name, characters);
    return isSame;
}

JNIEXPORT jlong JNICALL Java_com_pandulapeter_campfire_midi_implementation_NativeMidi_open(
    JNIEnv *env, jclass class, jint handle, jstring name, jintArray error) {
    HMIDIOUT output = NULL;
    jint status = isNamed(env, (UINT) handle, name)
        ? (jint) midiOutOpen(&output, (UINT) handle, 0, 0, CALLBACK_NULL)
        : (jint) MMSYSERR_BADDEVICEID;
    (*env)->SetIntArrayRegion(env, error, 0, 1, &status);
    return status == MMSYSERR_NOERROR ? (jlong) (intptr_t) output : 0;
}

JNIEXPORT jint JNICALL Java_com_pandulapeter_campfire_midi_implementation_NativeMidi_send(
    JNIEnv *env, jclass class, jlong opened, jbyteArray message) {
    jsize length = (*env)->GetArrayLength(env, message);
    // System exclusive messages take a call of their own (midiOutLongMsg), which nothing the app sends needs.
    if (length > 3) return MMSYSERR_NOTSUPPORTED;
    jbyte bytes[3] = {0, 0, 0};
    (*env)->GetByteArrayRegion(env, message, 0, length, bytes);
    DWORD packed = (DWORD) (BYTE) bytes[0] | (DWORD) (BYTE) bytes[1] << 8 | (DWORD) (BYTE) bytes[2] << 16;
    return (jint) midiOutShortMsg((HMIDIOUT) (intptr_t) opened, packed);
}

// Never midiOutReset before it, which would silence the notes held on the device.
JNIEXPORT void JNICALL Java_com_pandulapeter_campfire_midi_implementation_NativeMidi_close(JNIEnv *env, jclass class, jlong opened) {
    midiOutClose((HMIDIOUT) (intptr_t) opened);
}
