/*
 * Copyright (C) 2013-2026 Byron 3D Games Studio (www.b3dgs.com) Pierre-Alexandre (contact@b3dgs.com)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */

/*
 * JNI binding of sc68_decoder.h for the class com.b3dgs.sc68.Sc68. The handle of a decoder is a
 * Java long; the Java class checks it is open before every call.
 */

#include "sc68_decoder.h"

#include <jni.h>

#include <stdlib.h>

#define ERROR_SIZE 256
#define CHUNK_FRAMES 1024

static void throw_java(JNIEnv * env, const char * type, const char * message)
{
    jclass cls = (*env)->FindClass(env, type);

    if (cls != NULL)
    {
        (*env)->ThrowNew(env, cls, message);
    }
}

static sc68_decoder_t * from(jlong handle)
{
    return (sc68_decoder_t *) (intptr_t) handle;
}

JNIEXPORT jlong JNICALL Java_com_b3dgs_sc68_Sc68_nativeOpen(JNIEnv * env, jclass cls, jbyteArray data, jint rate)
{
    char error[ERROR_SIZE];
    jsize size;
    jbyte * bytes;
    sc68_decoder_t * decoder;

    (void) cls;
    size = (*env)->GetArrayLength(env, data);
    bytes = (*env)->GetByteArrayElements(env, data, NULL);
    if (bytes == NULL)
    {
        return 0;
    }
    error[0] = '\0';
    decoder = sc68_decoder_open(bytes, (int) size, (int) rate, error, ERROR_SIZE);
    (*env)->ReleaseByteArrayElements(env, data, bytes, JNI_ABORT);
    if (decoder == NULL)
    {
        throw_java(env, "java/io/IOException", error);
        return 0;
    }
    return (jlong) (intptr_t) decoder;
}

JNIEXPORT jint JNICALL Java_com_b3dgs_sc68_Sc68_nativeTracks(JNIEnv * env, jclass cls, jlong handle)
{
    (void) env;
    (void) cls;
    return sc68_decoder_tracks(from(handle));
}

JNIEXPORT jint JNICALL Java_com_b3dgs_sc68_Sc68_nativeRate(JNIEnv * env, jclass cls, jlong handle)
{
    (void) env;
    (void) cls;
    return sc68_decoder_rate(from(handle));
}

JNIEXPORT void JNICALL Java_com_b3dgs_sc68_Sc68_nativePlay(JNIEnv * env, jclass cls, jlong handle, jint track,
                                                           jint loops)
{
    (void) cls;
    if (sc68_decoder_play(from(handle), (int) track, (int) loops) != 0)
    {
        throw_java(env, "java/io/IOException", sc68_decoder_error(from(handle)));
    }
}

JNIEXPORT jint JNICALL Java_com_b3dgs_sc68_Sc68_nativeRead(JNIEnv * env, jclass cls, jlong handle, jshortArray target,
                                                           jint offset, jint frames)
{
    int16_t buffer[CHUNK_FRAMES * SC68_DECODER_CHANNELS];
    jint done = 0;

    (void) cls;
    while (done < frames)
    {
        int wanted = frames - done < CHUNK_FRAMES ? frames - done : CHUNK_FRAMES;
        int read = sc68_decoder_read(from(handle), buffer, wanted);

        if (read < 0)
        {
            throw_java(env, "java/io/IOException", sc68_decoder_error(from(handle)));
            return -1;
        }
        if (read > 0)
        {
            (*env)->SetShortArrayRegion(env, target, offset + done * SC68_DECODER_CHANNELS,
                                        read * SC68_DECODER_CHANNELS, (const jshort *) buffer);
            done += read;
        }
        if (read < wanted)
        {
            break;
        }
    }
    return done;
}

JNIEXPORT jint JNICALL Java_com_b3dgs_sc68_Sc68_nativeLength(JNIEnv * env, jclass cls, jlong handle, jint track)
{
    (void) env;
    (void) cls;
    return sc68_decoder_length(from(handle), (int) track);
}

JNIEXPORT void JNICALL Java_com_b3dgs_sc68_Sc68_nativeClose(JNIEnv * env, jclass cls, jlong handle)
{
    (void) env;
    (void) cls;
    sc68_decoder_close(from(handle));
}

JNIEXPORT jstring JNICALL Java_com_b3dgs_sc68_Sc68_nativeVersion(JNIEnv * env, jclass cls)
{
    (void) cls;
    return (*env)->NewStringUTF(env, sc68_decoder_version());
}
