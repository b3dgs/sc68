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

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Arrays;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Finds and loads the native library of the decoder, once per class loader.
 */
final class NativeLibrary
{
    /** System property naming the library file to load instead of the bundled one. */
    static final String PROPERTY_PATH = "com.b3dgs.sc68.library";
    /** Folder of the natives in the natives JARs. */
    static final String RESOURCE_FOLDER = "/com/b3dgs/sc68/natives/";
    /** Name of the library. */
    static final String NAME = "sc68";

    private static final Logger LOGGER = Logger.getLogger(NativeLibrary.class.getName());
    private static final String LINUX = "linux";
    private static final String WINDOWS = "windows";
    private static final String X64 = "x64";
    private static final String X86 = "x86";
    private static final String ARM64 = "arm64";
    private static final String ARM32 = "arm32";
    /** Permissions of the folder the library is written to on Linux and macOS. */
    private static final String OWNER_ONLY = "rwx------";
    private static final int BUFFER_SIZE = 65536;
    private static final Object LOCK = new Object();
    private static boolean loaded;

    /**
     * Loads the library, once.
     *
     * @throws UnsatisfiedLinkError if no library matches the running system.
     */
    static void load()
    {
        synchronized (LOCK)
        {
            if (loaded)
            {
                return;
            }
            final String path = System.getProperty(PROPERTY_PATH);
            if (path != null && !path.isEmpty())
            {
                System.load(new File(path).getAbsolutePath());
            }
            else if (isAndroid())
            {
                System.loadLibrary(NAME);
            }
            else
            {
                loadBundled();
            }
            loaded = true;
        }
    }

    /**
     * Gives the folder of the natives of a system in the natives JARs.
     *
     * @param os The value of {@code os.name}.
     * @param arch The value of {@code os.arch}.
     * @return The folder name ({@code linux-x64}, {@code linux-x86}, {@code linux-arm64}, {@code linux-arm32},
     *         {@code macos}, {@code windows-x64}, {@code windows-x86}, {@code windows-arm64}), or <code>null</code>
     *         for a system without natives.
     */
    static String platform(String os, String arch)
    {
        final String system = os.toLowerCase(Locale.ROOT);
        final String cpu = architecture(arch.toLowerCase(Locale.ROOT));
        final String folder;
        if (cpu == null)
        {
            folder = null;
        }
        else if (system.startsWith("mac") || system.startsWith("darwin"))
        {
            folder = X64.equals(cpu) || ARM64.equals(cpu) ? "macos" : null;
        }
        else if (system.startsWith(LINUX))
        {
            folder = LINUX + "-" + cpu;
        }
        else if (system.startsWith(WINDOWS))
        {
            folder = ARM32.equals(cpu) ? null : WINDOWS + "-" + cpu;
        }
        else
        {
            folder = null;
        }
        return folder;
    }

    /**
     * Gives the architecture name of the natives folders.
     *
     * @param cpu The value of {@code os.arch}, in lower case.
     * @return The architecture ({@code x64}, {@code x86}, {@code arm64}, {@code arm32}), or <code>null</code> for an
     *         architecture without natives.
     */
    private static String architecture(String cpu)
    {
        return switch (cpu)
        {
            case "amd64", "x86_64" -> X64;
            case X86, "i386", "i486", "i586", "i686" -> X86;
            case "aarch64", ARM64 -> ARM64;
            case "arm", ARM32, "armv7l", "armhf" -> ARM32;
            default -> null;
        };
    }

    private static boolean isAndroid()
    {
        return "Dalvik".equals(System.getProperty("java.vm.name"));
    }

    private static void loadBundled()
    {
        final String platform = platform(System.getProperty("os.name", ""), System.getProperty("os.arch", ""));
        if (platform == null)
        {
            throw new UnsatisfiedLinkError("sc68: no native library for " + System.getProperty("os.name") + " "
                                           + System.getProperty("os.arch"));
        }
        final String file = System.mapLibraryName(NAME);
        final String resource = RESOURCE_FOLDER + platform + "/" + file;
        try (InputStream input = NativeLibrary.class.getResourceAsStream(resource))
        {
            if (input == null)
            {
                throw new UnsatisfiedLinkError("sc68: " + resource + " not on the class path, add the natives JAR "
                                               + "of " + platform + " (classifier natives-" + classifier(platform)
                                               + ")");
            }
            if (platform.startsWith(WINDOWS))
            {
                // The temporary folder of Windows is the one of the user, and a loaded library cannot be deleted
                // there: the library is written once per version, and kept.
                final File folder = new File(System.getProperty("java.io.tmpdir"),
                                             "b3dgs-sc68-" + version() + "-" + platform);
                final File target = new File(folder, file);
                extract(input, folder, target);
                System.load(target.getAbsolutePath());
            }
            else
            {
                final Path target = extractPrivate(input, file);
                try
                {
                    System.load(target.toString());
                }
                finally
                {
                    deletePrivate(target);
                }
            }
        }
        catch (final IOException exception)
        {
            final UnsatisfiedLinkError error = new UnsatisfiedLinkError("sc68: cannot extract " + resource);
            error.initCause(exception);
            throw error;
        }
    }

    /**
     * Gives the classifier of the natives JAR of a platform.
     *
     * @param platform The platform folder.
     * @return The classifier suffix.
     */
    static String classifier(String platform)
    {
        if ("linux-x64".equals(platform))
        {
            return LINUX;
        }
        if ("windows-x64".equals(platform))
        {
            return WINDOWS;
        }
        return platform;
    }

    /**
     * Writes the library to a new folder that only this user can read and write, for Linux and macOS, whose
     * temporary folder may be shared between users: a folder of a known name could be created first by another
     * user, who would then replace the library between its writing and its loading.
     *
     * @param input The library.
     * @param file The file name of the library.
     * @return The library file, alone in its folder: to delete with {@link #deletePrivate(Path)}.
     * @throws IOException If the folder or the file cannot be written.
     */
    static Path extractPrivate(InputStream input, String file) throws IOException
    {
        final Set<PosixFilePermission> ownerOnly = PosixFilePermissions.fromString(OWNER_ONLY);
        final Path folder = Files.createTempDirectory("b3dgs-" + NAME + "-",
                                                      PosixFilePermissions.asFileAttribute(ownerOnly));
        final Path target = folder.resolve(file).toAbsolutePath();
        try
        {
            Files.copy(input, target);
        }
        catch (final IOException exception)
        {
            deletePrivate(target);
            throw exception;
        }
        return target;
    }

    /**
     * Deletes a library written by {@link #extractPrivate(InputStream, String)} and its folder: a library of Linux
     * or macOS stays loaded without its file. A file that cannot be deleted stays in its folder, out of reach of
     * the other users.
     *
     * @param target The library file.
     */
    static void deletePrivate(Path target)
    {
        try
        {
            Files.deleteIfExists(target);
            final Path folder = target.getParent();
            if (folder != null)
            {
                Files.deleteIfExists(folder);
            }
        }
        catch (final IOException exception)
        {
            LOGGER.log(Level.FINE, "Unable to delete the extracted library", exception);
        }
    }

    /**
     * Writes the library once per version: a file already extracted with the same content is kept (a snapshot rebuilt
     * under the same version replaces it). The library is written to a temporary file of the same folder, then
     * renamed, so a reader never loads a file being written.
     */
    static void extract(InputStream input, File folder, File target) throws IOException
    {
        final byte[] bytes = readAll(input);
        if (sameContent(target, bytes))
        {
            return;
        }
        if (!folder.isDirectory() && !folder.mkdirs() && !folder.isDirectory())
        {
            throw new IOException("cannot create " + folder);
        }
        final File temporary = File.createTempFile(NAME, ".tmp", folder);
        try (OutputStream output = new FileOutputStream(temporary))
        {
            output.write(bytes);
        }
        try
        {
            Files.move(temporary.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE,
                       StandardCopyOption.REPLACE_EXISTING);
        }
        catch (final IOException exception)
        {
            // Another process may have written the same file meanwhile, or loaded it: it is kept.
            Files.deleteIfExists(temporary.toPath());
            if (!sameContent(target, bytes))
            {
                throw new IOException("cannot write " + target, exception);
            }
        }
    }

    private static boolean sameContent(File target, byte[] bytes) throws IOException
    {
        if (!target.isFile() || target.length() != bytes.length)
        {
            return false;
        }
        try (InputStream input = new FileInputStream(target))
        {
            return Arrays.equals(readAll(input), bytes);
        }
    }

    private static byte[] readAll(InputStream input) throws IOException
    {
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        final byte[] buffer = new byte[BUFFER_SIZE];
        int read;
        while ((read = input.read(buffer)) >= 0)
        {
            output.write(buffer, 0, read);
        }
        return output.toByteArray();
    }

    /**
     * Gives the version of this binding, from the properties written by the build.
     *
     * @return The version, {@code dev} when unknown.
     */
    static String version()
    {
        try (InputStream input = NativeLibrary.class.getResourceAsStream("sc68.properties"))
        {
            if (input != null)
            {
                final Properties properties = new Properties();
                properties.load(input);
                final String version = properties.getProperty("version");
                if (version != null && !version.isEmpty() && !version.startsWith("$"))
                {
                    return version;
                }
            }
        }
        catch (final IOException exception)
        {
            LOGGER.log(Level.FINE, "Unable to read the version", exception);
            return "dev";
        }
        return "dev";
    }

    private NativeLibrary()
    {
        throw new AssertionError();
    }
}
