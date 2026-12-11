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
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

/**
 * Test the platform names of the natives.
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
        assertEquals("linux-arm64", NativeLibrary.platform("Linux", "aarch64"));
        assertEquals("macos", NativeLibrary.platform("Mac OS X", "aarch64"));
        assertEquals("macos", NativeLibrary.platform("Mac OS X", "x86_64"));
        assertEquals("windows-x64", NativeLibrary.platform("Windows 11", "amd64"));
        assertEquals("windows-arm64", NativeLibrary.platform("Windows 11", "aarch64"));
    }

    /**
     * Test systems without natives.
     */
    @Test
    void testPlatformUnsupported()
    {
        assertNull(NativeLibrary.platform("Linux", "x86"));
        assertNull(NativeLibrary.platform("Windows 10", "x86"));
        assertNull(NativeLibrary.platform("FreeBSD", "amd64"));
    }

    /**
     * Test the classifiers of the natives JARs.
     */
    @Test
    void testClassifier()
    {
        assertEquals("linux", NativeLibrary.classifier("linux-x64"));
        assertEquals("linux-arm64", NativeLibrary.classifier("linux-arm64"));
        assertEquals("macos", NativeLibrary.classifier("macos"));
        assertEquals("windows", NativeLibrary.classifier("windows-x64"));
        assertEquals("windows-arm64", NativeLibrary.classifier("windows-arm64"));
    }
}
