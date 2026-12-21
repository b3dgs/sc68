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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

/**
 * Test the platform names and the extraction of the natives.
 */
final class NativeLibraryTest
{
    /**
     * Test the folder of each supported system.
     */
    @Test
    void testPlatform()
    {
        assertEquals("linux-x64", NativeLibrary.platform("Linux", "amd64"));
        assertEquals("linux-x64", NativeLibrary.platform("Linux", "x86_64"));
        assertEquals("linux-arm64", NativeLibrary.platform("Linux", "aarch64"));
        assertEquals("macos", NativeLibrary.platform("Mac OS X", "aarch64"));
        assertEquals("macos", NativeLibrary.platform("Mac OS X", "x86_64"));
        assertEquals("windows-x64", NativeLibrary.platform("Windows 11", "amd64"));
        assertEquals("windows-arm64", NativeLibrary.platform("Windows 11", "aarch64"));
        assertEquals("windows-arm64", NativeLibrary.platform("Windows 11", "arm64"));
    }

    /**
     * Test the folder of the 32-bit systems: every name of {@code os.arch} a JVM gives for them.
     */
    @Test
    void testPlatform32()
    {
        for (final String arch : new String[]
        {
            "x86", "i386", "i486", "i586", "i686", "X86"
        })
        {
            assertEquals("windows-x86", NativeLibrary.platform("Windows 10", arch), arch);
            assertEquals("linux-x86", NativeLibrary.platform("Linux", arch), arch);
        }
        for (final String arch : new String[]
        {
            "arm", "arm32", "armv7l", "armhf"
        })
        {
            assertEquals("linux-arm32", NativeLibrary.platform("Linux", arch), arch);
        }
    }

    /**
     * Test systems without natives.
     */
    @Test
    void testPlatformUnsupported()
    {
        assertNull(NativeLibrary.platform("Windows 10", "arm"));
        assertNull(NativeLibrary.platform("Mac OS X", "x86"));
        assertNull(NativeLibrary.platform("Mac OS X", "ppc"));
        assertNull(NativeLibrary.platform("Linux", "riscv64"));
        assertNull(NativeLibrary.platform("Linux", "ppc64le"));
        assertNull(NativeLibrary.platform("FreeBSD", "amd64"));
    }

    /**
     * Test the classifiers of the natives JARs.
     */
    @Test
    void testClassifier()
    {
        assertEquals("linux", NativeLibrary.classifier("linux-x64"));
        assertEquals("linux-x86", NativeLibrary.classifier("linux-x86"));
        assertEquals("linux-arm64", NativeLibrary.classifier("linux-arm64"));
        assertEquals("linux-arm32", NativeLibrary.classifier("linux-arm32"));
        assertEquals("macos", NativeLibrary.classifier("macos"));
        assertEquals("windows", NativeLibrary.classifier("windows-x64"));
        assertEquals("windows-x86", NativeLibrary.classifier("windows-x86"));
        assertEquals("windows-arm64", NativeLibrary.classifier("windows-arm64"));
    }

    /**
     * Test the extraction: written once, kept with the same content, replaced with another content.
     *
     * @param folder The temporary folder.
     * @throws IOException If failure.
     */
    @Test
    void testExtract(@TempDir File folder) throws IOException
    {
        final File target = new File(new File(folder, "natives"), "libsc68.so");
        NativeLibrary.extract(new ByteArrayInputStream(new byte[] {1, 2, 3}), target.getParentFile(), target);
        assertArrayEquals(new byte[] {1, 2, 3}, Files.readAllBytes(target.toPath()));
        NativeLibrary.extract(new ByteArrayInputStream(new byte[] {1, 2, 3}), target.getParentFile(), target);
        assertArrayEquals(new byte[] {1, 2, 3}, Files.readAllBytes(target.toPath()));
        NativeLibrary.extract(new ByteArrayInputStream(new byte[] {4, 5, 6}), target.getParentFile(), target);
        assertArrayEquals(new byte[] {4, 5, 6}, Files.readAllBytes(target.toPath()));
        assertEquals(1, target.getParentFile().list().length);
    }

    /**
     * Test the extraction of Linux and macOS: a new folder for its owner only, the library alone in it, and both
     * deleted once the library is loaded.
     *
     * @throws IOException If failure.
     */
    @Test
    @DisabledOnOs(OS.WINDOWS)
    void testExtractPrivate() throws IOException
    {
        final byte[] library = {1, 2, 3};
        final Path target = NativeLibrary.extractPrivate(new ByteArrayInputStream(library), "libsc68.so");
        final Path other = NativeLibrary.extractPrivate(new ByteArrayInputStream(library), "libsc68.so");
        final Path folder = target.getParent();
        final byte[] written = Files.readAllBytes(target);
        final String[] files = folder.toFile().list();
        final Set<PosixFilePermission> permissions = Files.getPosixFilePermissions(folder);
        NativeLibrary.deletePrivate(target);
        NativeLibrary.deletePrivate(other);

        assertEquals("libsc68.so", target.getFileName().toString());
        assertArrayEquals(library, written);
        assertArrayEquals(new String[] {"libsc68.so"}, files);
        assertEquals(PosixFilePermissions.fromString("rwx------"), permissions);
        assertNotEquals(folder, other.getParent());
        assertFalse(Files.exists(target));
        assertFalse(Files.exists(folder));
        assertFalse(Files.exists(other.getParent()));
        // Nothing left to delete: no failure.
        NativeLibrary.deletePrivate(target);
    }
}
