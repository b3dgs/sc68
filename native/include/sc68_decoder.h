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
 * Decoder of sc68 music: turns an SC68 or SNDH file held in memory into 16-bit signed stereo PCM.
 *
 * The decoder opens no sound device: the caller reads the PCM and plays it. Each decoder is an
 * independent handle; one handle is used by one thread at a time. Different handles may be used
 * by different threads.
 */

#ifndef SC68_DECODER_H_
#define SC68_DECODER_H_

#include <stdint.h>

#if defined(_WIN32)
# define SC68_DECODER_API __declspec(dllexport)
#elif defined(__GNUC__)
# define SC68_DECODER_API __attribute__((visibility("default")))
#else
# define SC68_DECODER_API
#endif

#ifdef __cplusplus
extern "C" {
#endif

/** Number of interleaved channels of the PCM: left then right. */
#define SC68_DECODER_CHANNELS 2

/** Loop count that plays a track forever. */
#define SC68_DECODER_LOOP_FOREVER -1

/** Loop count that plays a track the number of times its file asks for. */
#define SC68_DECODER_LOOP_DEFAULT 0

/** An open music. */
typedef struct sc68_decoder sc68_decoder_t;

/**
 * Opens a music from memory and selects its default track.
 *
 * The data is copied: the caller may free it after the call.
 *
 * @param data the bytes of an SC68 or SNDH file (gzip and ICE packed files accepted).
 * @param size the number of bytes.
 * @param rate the output rate in Hz (8000 to 96000).
 * @param error a buffer receiving the reason of a failure, may be NULL.
 * @param error_size the size of error in bytes.
 * @return the decoder, NULL on failure.
 */
SC68_DECODER_API sc68_decoder_t * sc68_decoder_open(const void * data, int size, int rate, char * error,
                                                    int error_size);

/**
 * Gives the number of tracks of the music.
 *
 * @param decoder the decoder.
 * @return the number of tracks, from 1.
 */
SC68_DECODER_API int sc68_decoder_tracks(const sc68_decoder_t * decoder);

/**
 * Gives the output rate.
 *
 * @param decoder the decoder.
 * @return the rate in Hz.
 */
SC68_DECODER_API int sc68_decoder_rate(const sc68_decoder_t * decoder);

/**
 * Starts a track from its beginning. Reading then gives this track only, and ends with it.
 *
 * @param decoder the decoder.
 * @param track the track, from 1 to the number of tracks.
 * @param loops the number of times to play it, SC68_DECODER_LOOP_DEFAULT or SC68_DECODER_LOOP_FOREVER.
 * @return 0 on success, -1 on failure (see sc68_decoder_error).
 */
SC68_DECODER_API int sc68_decoder_play(sc68_decoder_t * decoder, int track, int loops);

/**
 * Decodes the next frames of the current track.
 *
 * @param decoder the decoder.
 * @param out the target, frames * SC68_DECODER_CHANNELS samples.
 * @param frames the number of frames wanted.
 * @return the number of frames written, less than frames only at the end of the track (0 after it), -1
 *         on failure (see sc68_decoder_error).
 */
SC68_DECODER_API int sc68_decoder_read(sc68_decoder_t * decoder, int16_t * out, int frames);

/**
 * Gives the length of a track as its file states it.
 *
 * @param decoder the decoder.
 * @param track the track, from 1 to the number of tracks.
 * @return the length in milliseconds for one loop, 0 when unknown or infinite.
 */
SC68_DECODER_API int sc68_decoder_length(const sc68_decoder_t * decoder, int track);

/**
 * Gives the reason of the last failure.
 *
 * @param decoder the decoder.
 * @return the message, never NULL.
 */
SC68_DECODER_API const char * sc68_decoder_error(const sc68_decoder_t * decoder);

/**
 * Releases a decoder. NULL is ignored.
 *
 * @param decoder the decoder.
 */
SC68_DECODER_API void sc68_decoder_close(sc68_decoder_t * decoder);

/**
 * Gives the version of the decoder library and of sc68.
 *
 * @return the version text.
 */
SC68_DECODER_API const char * sc68_decoder_version(void);

#ifdef __cplusplus
}
#endif

#endif /* SC68_DECODER_H_ */
