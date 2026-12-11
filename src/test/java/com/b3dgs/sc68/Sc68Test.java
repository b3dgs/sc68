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
package com.b3dgs.sc68;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

import org.junit.jupiter.api.Test;

/**
 * Test the decoder through the native library on tone.sc68 (tools/make-test-tone.py): a square wave of about 259 Hz
 * on the left Amiga channel, track 1 of 2 s, track 2 of 1 s.
 * <p>
 * The library is the one named by the system property {@value NativeLibrary#PROPERTY_PATH}, set by the build to the
 * library of the CMake build ({@code build/}).
 * </p>
 */
final class Sc68Test
{
    private static final int RATE = 44100;
    private static final int CHUNK = 1000;

    private static byte[] tone() throws IOException
    {
        try (InputStream input = Sc68Test.class.getResourceAsStream("tone.sc68");
             ByteArrayOutputStream output = new ByteArrayOutputStream())
        {
            final byte[] buffer = new byte[4096];
            int read;
            while ((read = input.read(buffer)) >= 0)
            {
                output.write(buffer, 0, read);
            }
            return output.toByteArray();
        }
    }

    /** Counts the frames of the current track and the sign changes of its left channel, in [frames, changes]. */
    private static int[] decodeAll(Sc68 music) throws IOException
    {
        final short[] buffer = new short[CHUNK * Sc68.CHANNELS];
        int frames = 0;
        int changes = 0;
        int previous = 0;
        while (true)
        {
            final int read = music.read(buffer, 0, CHUNK);
            for (int i = 0; i < read; i++)
            {
                final int sign = Integer.signum(buffer[i * Sc68.CHANNELS]);
                if (sign != 0 && previous != 0 && sign != previous)
                {
                    changes++;
                }
                if (sign != 0)
                {
                    previous = sign;
                }
            }
            frames += read;
            if (read < CHUNK)
            {
                return new int[]
                {
                    frames, changes
                };
            }
        }
    }

    /**
     * Test the tracks, their length and their frames.
     *
     * @throws IOException If error.
     */
    @Test
    void testDecode() throws IOException
    {
        try (Sc68 music = Sc68.open(tone(), RATE))
        {
            assertEquals(2, music.getTracks());
            assertEquals(RATE, music.getRate());
            assertEquals(2000, music.getLength(1));
            assertEquals(1000, music.getLength(2));

            final int[] first = decodeAll(music);
            assertEquals(RATE * 2.0, first[0], RATE / 50.0);
            assertTrue(first[1] >= 2 * 2 * 240 && first[1] <= 2 * 2 * 280, "sign changes " + first[1]);
            assertEquals(0, music.read(new short[2], 0, 1));

            music.play(2, Sc68.LOOP_DEFAULT);
            assertEquals(RATE, decodeAll(music)[0], RATE / 50.0);

            music.play(1, 2);
            assertEquals(RATE * 4.0, decodeAll(music)[0], RATE / 25.0);
        }
    }

    /**
     * Test the refused arguments and the closed state.
     *
     * @throws IOException If error.
     */
    @Test
    void testRefused() throws IOException
    {
        assertThrows(IOException.class, () -> Sc68.open(new byte[16], RATE));
        assertThrows(IllegalArgumentException.class, () -> Sc68.open(tone(), 100));

        final Sc68 music = Sc68.open(tone(), RATE);
        assertThrows(IllegalArgumentException.class, () -> music.play(0, Sc68.LOOP_DEFAULT));
        assertThrows(IllegalArgumentException.class, () -> music.play(3, Sc68.LOOP_DEFAULT));
        assertThrows(IllegalArgumentException.class, () -> music.play(1, -2));
        assertThrows(IndexOutOfBoundsException.class, () -> music.read(new short[4], 2, 2));
        music.close();
        music.close();
        assertTrue(music.isClosed());
        assertThrows(IllegalStateException.class, music::getTracks);
    }

    /**
     * Test the version text.
     */
    @Test
    void testVersion()
    {
        assertTrue(Sc68.getVersion().startsWith("sc68-decoder "), Sc68.getVersion());
    }
}
