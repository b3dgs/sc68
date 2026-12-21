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
 * Native test of the decoder on tone.sc68 (tools/make-test-tone.py): a square wave of about
 * 259 Hz on the left Amiga channel, track 1 of 2 s, track 2 of 1 s.
 *
 * Usage: sc68_decoder_test <path of tone.sc68>
 */

#include "sc68_decoder.h"

#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#define RATE 44100
#define CHUNK 1000

static int failures = 0;

#define CHECK(condition, ...)                                                                                          \
    do                                                                                                                 \
    {                                                                                                                  \
        if (!(condition))                                                                                              \
        {                                                                                                              \
            fprintf(stderr, "FAIL line %d: ", __LINE__);                                                               \
            fprintf(stderr, __VA_ARGS__);                                                                              \
            fprintf(stderr, "\n");                                                                                     \
            failures++;                                                                                                \
        }                                                                                                              \
    } while (0)

static unsigned char * load(const char * path, int * size)
{
    FILE * file = fopen(path, "rb");
    unsigned char * data;
    long length;

    if (file == NULL)
    {
        return NULL;
    }
    fseek(file, 0, SEEK_END);
    length = ftell(file);
    fseek(file, 0, SEEK_SET);
    data = (unsigned char *) malloc((size_t) length);
    if (data != NULL && fread(data, 1, (size_t) length, file) != (size_t) length)
    {
        free(data);
        data = NULL;
    }
    fclose(file);
    *size = (int) length;
    return data;
}

/* Decodes the current track to its end; gives the frames and the sign changes of the left channel. */
static int decode_all(sc68_decoder_t * decoder, int * crossings, long * energy)
{
    int16_t buffer[CHUNK * SC68_DECODER_CHANNELS];
    int total = 0;
    int previous = 0;

    *crossings = 0;
    *energy = 0;
    for (;;)
    {
        int i;
        int read = sc68_decoder_read(decoder, buffer, CHUNK);

        if (read < 0)
        {
            fprintf(stderr, "read error: %s\n", sc68_decoder_error(decoder));
            return -1;
        }
        for (i = 0; i < read; i++)
        {
            int left = buffer[i * SC68_DECODER_CHANNELS];
            int sign = left > 0 ? 1 : (left < 0 ? -1 : 0);

            if (sign != 0 && previous != 0 && sign != previous)
            {
                (*crossings)++;
            }
            if (sign != 0)
            {
                previous = sign;
            }
            *energy += left < 0 ? -left : left;
        }
        total += read;
        if (read < CHUNK)
        {
            return total;
        }
    }
}

int main(int argc, char ** argv)
{
    char error[256];
    unsigned char * data;
    int size = 0;
    int crossings;
    long energy;
    int frames;
    int16_t frame[SC68_DECODER_CHANNELS];
    sc68_decoder_t * decoder;

    if (argc != 2)
    {
        fprintf(stderr, "usage: %s <tone.sc68>\n", argv[0]);
        return 2;
    }
    data = load(argv[1], &size);
    if (data == NULL)
    {
        fprintf(stderr, "cannot read %s\n", argv[1]);
        return 2;
    }

    printf("%s\n", sc68_decoder_version());

    /* Refused input. */
    CHECK(sc68_decoder_open(data, 16, RATE, error, sizeof(error)) == NULL, "16 bytes accepted");
    CHECK(sc68_decoder_open(data, size, 100, error, sizeof(error)) == NULL, "rate 100 accepted");
    CHECK(strlen(error) > 0, "no error message");

    decoder = sc68_decoder_open(data, size, RATE, error, sizeof(error));
    free(data);
    CHECK(decoder != NULL, "open: %s", error);
    if (decoder == NULL)
    {
        return 1;
    }
    CHECK(sc68_decoder_tracks(decoder) == 2, "tracks %d", sc68_decoder_tracks(decoder));
    CHECK(sc68_decoder_rate(decoder) == RATE, "rate %d", sc68_decoder_rate(decoder));
    CHECK(sc68_decoder_length(decoder, 1) == 2000, "length 1: %d", sc68_decoder_length(decoder, 1));
    CHECK(sc68_decoder_length(decoder, 2) == 1000, "length 2: %d", sc68_decoder_length(decoder, 2));

    /* Track 1 (default): 2 s of a tone of about 259 Hz, then the end. */
    frames = decode_all(decoder, &crossings, &energy);
    CHECK(frames >= RATE * 2 - RATE / 50 && frames <= RATE * 2 + RATE / 50, "track 1 frames %d", frames);
    CHECK(crossings >= 2 * 2 * 240 && crossings <= 2 * 2 * 280, "track 1 sign changes %d", crossings);
    CHECK(energy > 0, "track 1 silent");
    CHECK(sc68_decoder_read(decoder, frame, 1) == 0, "read after the end");

    /* Track 2: 1 s. */
    CHECK(sc68_decoder_play(decoder, 2, SC68_DECODER_LOOP_DEFAULT) == 0, "play 2: %s", sc68_decoder_error(decoder));
    frames = decode_all(decoder, &crossings, &energy);
    CHECK(frames >= RATE - RATE / 50 && frames <= RATE + RATE / 50, "track 2 frames %d", frames);

    /* Track 1 again, played twice. */
    CHECK(sc68_decoder_play(decoder, 1, 2) == 0, "play 1 twice: %s", sc68_decoder_error(decoder));
    frames = decode_all(decoder, &crossings, &energy);
    CHECK(frames >= RATE * 4 - RATE / 25 && frames <= RATE * 4 + RATE / 25, "track 1 twice frames %d", frames);

    /* Refused tracks. */
    CHECK(sc68_decoder_play(decoder, 0, 0) != 0, "track 0 accepted");
    CHECK(sc68_decoder_play(decoder, 3, 0) != 0, "track 3 accepted");

    sc68_decoder_close(decoder);
    sc68_decoder_close(NULL);

    if (failures == 0)
    {
        printf("sc68_decoder_test: OK\n");
        return 0;
    }
    printf("sc68_decoder_test: %d failure(s)\n", failures);
    return 1;
}
