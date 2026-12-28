# sc68

[![Build](https://img.shields.io/github/actions/workflow/status/b3dgs/sc68/build.yml?branch=main&label=build&logo=github)](https://github.com/b3dgs/sc68/actions/workflows/build.yml?query=branch%3Amain)
[![Version](https://img.shields.io/badge/dynamic/xml?url=https%3A%2F%2Fraw.githubusercontent.com%2Fb3dgs%2Fsc68%2Fmain%2Fpom.xml&query=%2F*%5Blocal-name%28%29%3D%27project%27%5D%2F*%5Blocal-name%28%29%3D%27version%27%5D&label=version&color=yellow)](https://github.com/b3dgs/sc68/releases)
[![Java](https://img.shields.io/badge/Java-21%2B-orange?logo=openjdk&logoColor=white)](#use)
[![Platforms](https://img.shields.io/badge/platforms-Windows%20%7C%20Linux%20%7C%20macOS%20%7C%20Android-blue)](#use)
[![License](https://img.shields.io/github/license/b3dgs/sc68)](LICENSE)

[![Quality gate](https://img.shields.io/sonar/quality_gate/b3dgs_sc68?server=https%3A%2F%2Fsonarcloud.io&logo=sonarqubecloud)](https://sonarcloud.io/summary/overall?id=b3dgs_sc68)
[![Coverage](https://img.shields.io/sonar/coverage/b3dgs_sc68?server=https%3A%2F%2Fsonarcloud.io&logo=sonarqubecloud)](https://sonarcloud.io/component_measures?id=b3dgs_sc68&metric=coverage)
[![Tests](https://img.shields.io/sonar/tests/b3dgs_sc68?server=https%3A%2F%2Fsonarcloud.io&logo=sonarqubecloud)](https://sonarcloud.io/component_measures?id=b3dgs_sc68&metric=tests)

A small decoder of [sc68](https://sourceforge.net/projects/sc68/) music (Atari ST and Amiga music replayed by
a 68000 emulator) to 16-bit stereo PCM, for Java on desktop and Android. It holds:

- the strict minimum of the sc68 C sources (emulator, Paula/YM chips, file loader), pinned at one revision;
- a C decoder API without any audio output ([`native/include/sc68_decoder.h`](native/include/sc68_decoder.h));
- its JNI binding, the Java class `com.b3dgs.sc68.Sc68`;
- the build of the native library for Linux (x64, x86, arm64, arm32), macOS (universal), Windows (x64, x86, arm64)
  and Android (arm64-v8a, armeabi-v7a, x86_64), published to Maven Central.

It reads `.sc68` and `.sndh` files, packed with ICE or gzip or not. It plays nothing itself: the caller sends the
PCM to its own audio output. [LionEngine](https://github.com/b3dgs/lionengine) uses it through its
`lionengine-audio-codec-sc68` module, which also plays Sonic Arranger modules.

## Use

Maven coordinates: `com.b3dgs:sc68` (Java 21 or later), plus the native library of each target platform:

| Platform | Classifier |
|---|---|
| Linux x64 (glibc 2.28 or later) | `natives-linux` |
| Linux x86 (glibc 2.28 or later) | `natives-linux-x86` |
| Linux arm64 (glibc 2.28 or later) | `natives-linux-arm64` |
| Linux arm32 (ARMv7 hard-float, glibc 2.31 or later) | `natives-linux-arm32` |
| macOS 11 or later (x64 and arm64) | `natives-macos` |
| Windows x64 | `natives-windows` |
| Windows x86 | `natives-windows-x86` |
| Windows arm64 | `natives-windows-arm64` |
| Android (API 26 or later) | `android`, type `aar` (holds the Java classes too) |

The Windows x64 and x86 libraries link to `msvcrt.dll`, present on every Windows. Windows arm64 has no toolchain
for `msvcrt.dll`: its library is built with the `CLANGARM64` environment of MSYS2 and links to the Universal C
Runtime (UCRT), part of every Windows on ARM64. zlib is linked statically into every Windows library; elsewhere the
library needs only the C runtime and zlib.

```xml
<dependency>
    <groupId>com.b3dgs</groupId>
    <artifactId>sc68</artifactId>
    <version>3.0.0</version>
</dependency>
<dependency>
    <groupId>com.b3dgs</groupId>
    <artifactId>sc68</artifactId>
    <version>3.0.0</version>
    <classifier>natives-linux</classifier>
    <scope>runtime</scope>
</dependency>
```

```groovy
// Android (Gradle)
implementation 'com.b3dgs:sc68:3.0.0:android@aar'
```

On desktop the library comes from the natives JAR. On Linux and macOS it is written to a new folder of
`${java.io.tmpdir}` that only the user can read, loaded, then deleted: that folder may be shared between users, and a
folder of a known name could be prepared by another one. On Windows, where the temporary folder is the one of the user
and a loaded library cannot be deleted, it is written once to `${java.io.tmpdir}/b3dgs-sc68-<version>-<platform>/` and
kept. The system property `com.b3dgs.sc68.library` gives the path of a library to load instead. On Android the AAR puts
it in the APK and `System.loadLibrary` loads it.

```java
byte[] data = Files.readAllBytes(Path.of("music.sc68"));
try (Sc68 music = Sc68.open(data, 44100))
{
    music.play(1, Sc68.LOOP_DEFAULT);          // tracks are 1 to getTracks()
    short[] pcm = new short[1024 * Sc68.CHANNELS];
    int frames;
    while ((frames = music.read(pcm, 0, 1024)) > 0)
    {
        // pcm holds frames * 2 samples, interleaved left and right
    }
}
```

- `open` reads the whole file from memory; the rate is 8000 to 96000 Hz.
- `play(track, loops)`: `LOOP_DEFAULT` uses the loop count of the file, `LOOP_FOREVER` never ends, a positive
  value plays that many times. The default track is already playing after `open`.
- `read` returns fewer frames than asked only at the end of the track, then 0. It throws `IOException` on an
  emulation error.
- `getLength(track)` gives the length in milliseconds of one play, 0 when unknown.
- An instance is not thread safe; distinct instances can decode in parallel.

The C API is the same (`sc68_decoder_open`, `_play`, `_read`, `_close`, ...) for use without Java.

## Build

Needs CMake 3.16, a C99 compiler, zlib and a JDK (for `jni.h`); Maven 3.9 and JDK 21 or later for the Java part.

```sh
scripts/build-native.sh natives/linux-x64                      # build/libsc68.so, runs the C test
mvn -B verify                                                   # Java tests on build/libsc68.so
```

- Options: `-DSC68_JNI=OFF` (C library only), `-DSC68_STATIC_ZLIB=ON` (link zlib statically),
  `-DSC68_TESTS=OFF`.
- Android: add `-DCMAKE_TOOLCHAIN_FILE=$NDK/build/cmake/android.toolchain.cmake -DANDROID_ABI=<abi>
  -DANDROID_PLATFORM=android-26`.
- On macOS use `mvn -B verify -Pmacos`, on Windows `-Pwindows`, or give `-Dsc68.library=<path>`.
- `mvn -B package -Pnatives -Dnatives.dir=<folder>` packages the natives JARs, the AAR and the native sources
  from `<folder>/linux-x64/`, `linux-x86/`, `linux-arm64/`, `linux-arm32/`, `macos/`, `windows-x64/`,
  `windows-x86/`, `windows-arm64/` and `android/<abi>/`, as CI lays them out.

## Update sc68

The sources under [`third_party/sc68`](third_party/sc68) are a whitelist of the sc68 Subversion repository at the
revision in [`third_party/sc68/REVISION`](third_party/sc68/REVISION), unchanged, plus the generated
`libsc68/sc68/trap68.h`. To move to another revision (needs `svn`, autotools and a C compiler):

```sh
scripts/import-sc68.sh <revision>
```

Then build, run both test suites, and add a new source file to `CMakeLists.txt` if the build needs one.

## Quality

[`.github/workflows/sonar.yml`](.github/workflows/sonar.yml) builds the library, runs both test suites and sends the
Java binding, the C API and the decoder to [SonarCloud](https://sonarcloud.io/project/overview?id=b3dgs_sc68)
(settings in [`sonar-project.properties`](sonar-project.properties)). The imported code under `third_party/` is
excluded. Coverage comes from JaCoCo (`mvn -B verify -Pcoverage`, Java) and gcov through gcovr (C and C++, from the
C test and the Java tests running on a library built with `--coverage`). It needs the `SONAR_TOKEN` secret of the
b3dgs organization; without it the analysis is skipped. The SonarCloud project must not use "Automatic Analysis",
which does not read C and C++.

## Release

CI builds every platform on each push and pull request, and runs the C test on each desktop platform:

| Job | Platforms | How |
|---|---|---|
| `linux` | `linux-x64`, `linux-x86`, `linux-arm64`, `linux-arm32` | in the manylinux containers `manylinux_2_28_x86_64`, `_i686`, `_aarch64` and `manylinux_2_31_armv7l` (under QEMU on an x64 runner) |
| `macos` | `macos` | universal library, macOS 11 or later |
| `windows` | `windows-x64`, `windows-x86`, `windows-arm64` | MSYS2 `MINGW64`, `MINGW32` and `CLANGARM64` (on the `windows-11-arm` runner); the Java tests also run on a JDK 21 of the same architecture |
| `android` | `arm64-v8a`, `armeabi-v7a`, `x86_64` | NDK, API 26 |
| `package` | all | Java tests on the Linux x64 library, natives JARs, AAR, publishing |

A push to `main` publishes a snapshot, a tag `vX.Y.Z` publishes that release, both to Maven Central and signed, with
the natives of every platform above. The secrets, shared by the b3dgs organization, are `MAVEN_USERNAME` and
`MAVEN_PASSWORD` (a Central Portal token), `GPG_B64` (the signing key) and `GPG_PASSPHRASE`. Without them CI only
builds.

## License

GPL-3.0-or-later, as sc68 (Benjamin Gerard and its other authors, see
[`third_party/sc68/AUTHORS`](third_party/sc68/AUTHORS)). A program that links this library is a combined work
under the GPL.
