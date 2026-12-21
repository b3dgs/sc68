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

#include "sc68_decoder.h"

#include <sc68/sc68.h>

#include <stdarg.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#if defined(_WIN32)
# include <windows.h>
#else
# include <pthread.h>
#endif

#define RATE_MIN 8000
#define RATE_MAX 96000
#define ERROR_SIZE 256

struct sc68_decoder
{
    sc68_t * sc68;
    int rate;
    int tracks;
    int ended;
    char error[ERROR_SIZE];
};

/* sc68_init is global to the process: it runs once, on the first open, and is never undone. */
static int initialized = 0;
static int init_result = -1;

#if defined(_WIN32)
static INIT_ONCE init_once = INIT_ONCE_STATIC_INIT;
#else
static pthread_mutex_t init_lock = PTHREAD_MUTEX_INITIALIZER;
#endif

/*
 * Messages of sc68 are dropped: a failure is reported through sc68_decoder_error. sc68 calls its handler as a
 * msg68_t (file68_msg.h), so this function has that signature, whatever the loose type of sc68_init_t names.
 */
static void quiet(int category, void * cookie, const char * format, va_list arguments) // NOSONAR: as msg68_t
{
    (void) category;
    (void) cookie;
    (void) format;
    (void) arguments;
}

static void init_sc68(void)
{
    sc68_init_t init;

    memset(&init, 0, sizeof(init));
    init.msg_handler = (sc68_msg_t) quiet;
    init.debug_clr_mask = ~0;
    init.flags.no_load_config = 1;
    init.flags.no_save_config = 1;
    init_result = sc68_init(&init);
    initialized = 1;
}

#if defined(_WIN32)
static BOOL CALLBACK init_callback(PINIT_ONCE once, PVOID parameter, PVOID * context)
{
    (void) once;
    (void) parameter;
    (void) context;
    init_sc68();
    return TRUE;
}
#endif

static int ensure_init(void)
{
#if defined(_WIN32)
    InitOnceExecuteOnce(&init_once, init_callback, NULL, NULL);
#else
    pthread_mutex_lock(&init_lock);
    if (!initialized)
    {
        init_sc68();
    }
    pthread_mutex_unlock(&init_lock);
#endif
    return init_result;
}

/*
 * Writes a formatted message to a buffer of the caller, which may have none (NULL or no size). GCC and Clang,
 * the compilers of every platform built, check the arguments against the format.
 */
#if defined(__GNUC__)
__attribute__((format(printf, 3, 4)))
#endif
static void set_error(char * target, int size, const char * format, ...) // NOSONAR: arguments checked, see above
{
    va_list arguments;

    if (target == NULL || size <= 0)
    {
        return;
    }
    va_start(arguments, format);
    vsnprintf(target, (size_t) size, format, arguments);
    va_end(arguments);
}

/* Gives the reason of the last failure of sc68, never NULL. */
static const char * last_reason(sc68_decoder_t * decoder)
{
    const char * reason = sc68_error(decoder->sc68);

    return reason != NULL ? reason : "unknown reason";
}

static void keep_sc68_error(sc68_decoder_t * decoder, const char * action)
{
    set_error(decoder->error, ERROR_SIZE, "%s: %s", action, last_reason(decoder));
}

sc68_decoder_t * sc68_decoder_open(const void * data, int size, int rate, char * error, int error_size)
{
    sc68_decoder_t * decoder;
    sc68_create_t create;
    int tracks;

    if (data == NULL || size <= 0)
    {
        set_error(error, error_size, "no data");
        return NULL;
    }
    if (rate < RATE_MIN || rate > RATE_MAX)
    {
        set_error(error, error_size, "rate %d out of [%d, %d]", rate, RATE_MIN, RATE_MAX);
        return NULL;
    }
    if (ensure_init() != 0)
    {
        set_error(error, error_size, "sc68 initialization failed");
        return NULL;
    }

    decoder = (sc68_decoder_t *) calloc(1, sizeof(sc68_decoder_t));
    if (decoder == NULL)
    {
        set_error(error, error_size, "out of memory");
        return NULL;
    }

    memset(&create, 0, sizeof(create));
    create.sampling_rate = (unsigned int) rate;
    create.name = "decoder";
    decoder->sc68 = sc68_create(&create);
    if (decoder->sc68 == NULL)
    {
        set_error(error, error_size, "sc68 instance creation failed");
        free(decoder);
        return NULL;
    }
    if (sc68_load_mem(decoder->sc68, data, size) != 0)
    {
        set_error(error, error_size, "not a readable sc68 or sndh file: %s", last_reason(decoder));
        sc68_decoder_close(decoder);
        return NULL;
    }
    tracks = sc68_cntl(decoder->sc68, SC68_GET_TRACKS);
    if (tracks < 1)
    {
        set_error(error, error_size, "no track");
        sc68_decoder_close(decoder);
        return NULL;
    }
    decoder->tracks = tracks;
    decoder->rate = sc68_cntl(decoder->sc68, SC68_GET_SPR);
    if (decoder->rate <= 0)
    {
        decoder->rate = rate;
    }
    if (sc68_decoder_play(decoder, sc68_cntl(decoder->sc68, SC68_GET_DEFTRK), SC68_DECODER_LOOP_DEFAULT) != 0)
    {
        set_error(error, error_size, "%s", decoder->error);
        sc68_decoder_close(decoder);
        return NULL;
    }
    return decoder;
}

int sc68_decoder_tracks(const sc68_decoder_t * decoder)
{
    return decoder != NULL ? decoder->tracks : 0;
}

int sc68_decoder_rate(const sc68_decoder_t * decoder)
{
    return decoder != NULL ? decoder->rate : 0;
}

int sc68_decoder_play(sc68_decoder_t * decoder, int track, int loops)
{
    if (decoder == NULL)
    {
        return -1;
    }
    if (track < 1 || track > decoder->tracks)
    {
        set_error(decoder->error, ERROR_SIZE, "track %d out of [1, %d]", track, decoder->tracks);
        return -1;
    }
    if (loops < SC68_DECODER_LOOP_FOREVER)
    {
        set_error(decoder->error, ERROR_SIZE, "loops %d below %d", loops, SC68_DECODER_LOOP_FOREVER);
        return -1;
    }
    if (sc68_play(decoder->sc68, track, loops) != 0)
    {
        keep_sc68_error(decoder, "play");
        return -1;
    }
    /* Applies the track change now, so that the first read gives the first frames of the track. */
    if (sc68_process(decoder->sc68, NULL, NULL) == SC68_ERROR)
    {
        keep_sc68_error(decoder, "track start");
        return -1;
    }
    decoder->ended = 0;
    return 0;
}

int sc68_decoder_read(sc68_decoder_t * decoder, int16_t * out, int frames)
{
    int done = 0;

    if (decoder == NULL || out == NULL || frames < 0)
    {
        return -1;
    }
    while (done < frames && !decoder->ended)
    {
        int n = frames - done;
        int status = sc68_process(decoder->sc68, out + (size_t) done * SC68_DECODER_CHANNELS, &n);

        if (status == SC68_ERROR)
        {
            keep_sc68_error(decoder, "decode");
            return -1;
        }
        done += n;
        /* SC68_CHANGE: sc68 moves to the next track at the end of this one. The decoder plays one
           track: both end it. */
        if (status & (SC68_END | SC68_CHANGE))
        {
            decoder->ended = 1;
        }
        else if (n == 0)
        {
            set_error(decoder->error, ERROR_SIZE, "decode: no progress");
            return -1;
        }
    }
    return done;
}

int sc68_decoder_length(const sc68_decoder_t * decoder, int track)
{
    int length;

    if (decoder == NULL || track < 1 || track > decoder->tracks)
    {
        return 0;
    }
    length = sc68_cntl(decoder->sc68, SC68_GET_TRKLEN, track);
    return length > 0 ? length : 0;
}

const char * sc68_decoder_error(const sc68_decoder_t * decoder)
{
    if (decoder == NULL)
    {
        return "no decoder";
    }
    return decoder->error;
}

void sc68_decoder_close(sc68_decoder_t * decoder)
{
    if (decoder == NULL)
    {
        return;
    }
    if (decoder->sc68 != NULL)
    {
        sc68_close(decoder->sc68);
        sc68_destroy(decoder->sc68);
    }
    free(decoder);
}

const char * sc68_decoder_version(void)
{
    return "sc68-decoder " SC68_DECODER_VERSION " (sc68 r" SC68_REVISION_TEXT ")";
}
