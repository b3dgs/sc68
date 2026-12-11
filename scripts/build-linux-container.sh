#!/bin/bash
#
# Runs inside a manylinux_2_28 container (AlmaLinux 8, glibc 2.28): installs the zlib headers and a
# JDK for jni.h, then builds with build-native.sh.
#
# Usage (from the repository root, CI): docker run --rm -v "$PWD:/w" -w /w <manylinux image>
#                                        scripts/build-linux-container.sh <output folder>

set -euo pipefail

dnf install -y -q zlib-devel java-17-openjdk-devel > /dev/null
JAVA_HOME="$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")"
export JAVA_HOME

"$(dirname "$0")/build-native.sh" "$1"
# The newest glibc symbol version the library needs.
objdump -T "$1/libsc68.so" | grep -o 'GLIBC_[0-9.]*' | sort -V | tail -1
