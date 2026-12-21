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

import java.io.IOException;
import java.util.Objects;

/**
 * An SC68 or SNDH music decoded to 16-bit signed stereo PCM, interleaved left then right.
 * <p>
 * A music is opened from the bytes of its file with {@link #open(byte[], int)}, which selects its default track.
 * {@link #play(int, int)} selects a track; {@link #read(short[], int, int)} then gives its frames until its end. The
 * decoder opens no sound device: the caller plays the PCM.
 * </p>
 * <p>
 * One instance is used by one thread at a time; different instances may be used by different threads. An instance
 * holds native memory until {@link #close()}.
 * </p>
 * <p>
 * The native library is loaded on the first {@link #open(byte[], int)}, see {@link #load()}.
 * </p>
 *
 * @since 3.0.0
 */
public final class Sc68 implements AutoCloseable
{
    /** Interleaved channels of a frame: left then right. */
    public static final int CHANNELS = 2;
    /** Loop count that plays a track the number of times its file states. */
    public static final int LOOP_DEFAULT = 0;
    /** Loop count that plays a track forever. */
    public static final int LOOP_FOREVER = -1;
    /** Lowest output rate in Hz. */
    public static final int RATE_MIN = 8000;
    /** Highest output rate in Hz. */
    public static final int RATE_MAX = 96000;

    /**
     * Loads the native library, once. Called by {@link #open(byte[], int)}; calling it first only moves the loading
     * earlier.
     * <p>
     * Where the library comes from, in this order: the file named by the system property
     * {@value NativeLibrary#PROPERTY_PATH}; on Android, the library {@code sc68} of the application (from the AAR);
     * else the natives JAR of the running system on the class path, written to the temporary directory: to a new folder
     * of the user alone on Linux and macOS, deleted once the library is loaded, and once to a folder named after the
     * version on Windows.
     * </p>
     *
     * @throws UnsatisfiedLinkError if no library matches the running system.
     */
    public static void load()
    {
        NativeLibrary.load();
    }

    /**
     * Gives the version of the native library and of the sc68 revision it is built from.
     *
     * @return the version text.
     * @throws UnsatisfiedLinkError if the native library cannot be loaded.
     */
    public static String getVersion()
    {
        load();
        return nativeVersion();
    }

    /**
     * Opens a music and selects its default track, played the number of times its file states.
     *
     * @param data The bytes of an SC68 or SNDH file, gzip or ICE packed accepted (copied, must not be
     *            <code>null</code>).
     * @param rate The output rate in Hz, from {@link #RATE_MIN} to {@link #RATE_MAX}.
     * @return The open music.
     * @throws IOException If the data is not a music sc68 can play.
     * @throws IllegalArgumentException If the rate is out of range.
     * @throws UnsatisfiedLinkError If the native library cannot be loaded.
     */
    public static Sc68 open(byte[] data, int rate) throws IOException
    {
        Objects.requireNonNull(data, "data");
        if (rate < RATE_MIN || rate > RATE_MAX)
        {
            throw new IllegalArgumentException("rate " + rate + " out of [" + RATE_MIN + ", " + RATE_MAX + "]");
        }
        load();
        return new Sc68(nativeOpen(data, rate));
    }

    private static native long nativeOpen(byte[] data, int rate) throws IOException;

    private static native int nativeTracks(long handle);

    private static native int nativeRate(long handle);

    private static native void nativePlay(long handle, int track, int loops) throws IOException;

    private static native int nativeRead(long handle, short[] target, int offset, int frames) throws IOException;

    private static native int nativeLength(long handle, int track);

    private static native void nativeClose(long handle);

    private static native String nativeVersion();

    /** Native decoder, 0 once closed. */
    private long handle;

    private Sc68(long handle)
    {
        this.handle = handle;
    }

    /**
     * Gives the number of tracks.
     *
     * @return The number of tracks, from 1.
     * @throws IllegalStateException If closed.
     */
    public int getTracks()
    {
        return nativeTracks(check());
    }

    /**
     * Gives the output rate.
     *
     * @return The rate in Hz.
     * @throws IllegalStateException If closed.
     */
    public int getRate()
    {
        return nativeRate(check());
    }

    /**
     * Gives the length of one loop of a track, as its file states it.
     *
     * @param track The track, from 1 to {@link #getTracks()}.
     * @return The length in milliseconds, 0 when the file does not state it.
     * @throws IllegalStateException If closed.
     */
    public int getLength(int track)
    {
        return nativeLength(check(), track);
    }

    /**
     * Starts a track from its beginning; reading then gives this track only, and ends with it.
     *
     * @param track The track, from 1 to {@link #getTracks()}.
     * @param loops The number of times to play it, from 1, or {@link #LOOP_DEFAULT} or {@link #LOOP_FOREVER}.
     * @throws IOException If sc68 cannot start the track.
     * @throws IllegalArgumentException If the track or the loop count is out of range.
     * @throws IllegalStateException If closed.
     */
    public void play(int track, int loops) throws IOException
    {
        final long current = check();
        final int tracks = nativeTracks(current);
        if (track < 1 || track > tracks)
        {
            throw new IllegalArgumentException("track " + track + " out of [1, " + tracks + "]");
        }
        if (loops < LOOP_FOREVER)
        {
            throw new IllegalArgumentException("loops " + loops + " below " + LOOP_FOREVER);
        }
        nativePlay(current, track, loops);
    }

    /**
     * Decodes the next frames of the current track.
     *
     * @param target The target, {@link #CHANNELS} samples per frame, interleaved (must not be <code>null</code>).
     * @param offset The first sample written in the target.
     * @param frames The number of frames wanted.
     * @return The number of frames written: fewer than wanted only at the end of the track, 0 after it.
     * @throws IOException If the emulation fails.
     * @throws IndexOutOfBoundsException If the frames do not fit in the target from the offset.
     * @throws IllegalStateException If closed.
     */
    public int read(short[] target, int offset, int frames) throws IOException
    {
        Objects.requireNonNull(target, "target");
        if (offset < 0 || frames < 0 || offset > target.length || frames > (target.length - offset) / CHANNELS)
        {
            throw new IndexOutOfBoundsException("offset " + offset + ", frames " + frames + ", length "
                                                + target.length);
        }
        return nativeRead(check(), target, offset, frames);
    }

    /**
     * Tells if this music is closed.
     *
     * @return <code>true</code> once {@link #close()} has been called.
     */
    public boolean isClosed()
    {
        return handle == 0L;
    }

    /**
     * Releases the native decoder. Closing again does nothing.
     */
    @Override
    public void close()
    {
        if (handle != 0L)
        {
            nativeClose(handle);
            handle = 0L;
        }
    }

    private long check()
    {
        if (handle == 0L)
        {
            throw new IllegalStateException("closed");
        }
        return handle;
    }
}
