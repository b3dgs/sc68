#!/bin/bash
#
# Runs inside a manylinux container: manylinux_2_28 (AlmaLinux 8, glibc 2.28: x86_64, i686, aarch64, dnf) or
# manylinux_2_31 (Ubuntu 20.04, glibc 2.31: armv7l, apt). Installs the zlib headers, and a JDK for jni.h unless
# JAVA_HOME names one, then builds with build-native.sh and prints the newest glibc symbol version the library needs.
#
# jni.h and jni_md.h are the same for every Linux architecture: CI mounts the JDK of the runner and gives its path in
# JAVA_HOME, so that no JDK runs or gets installed in an emulated container.
#
# Usage (from the repository root, CI): docker run --rm -v "$PWD:/w" -w /w [-v <JDK>:/jdk:ro -e JAVA_HOME=/jdk]
#                                        <manylinux image> scripts/build-linux-container.sh <output folder>

set -euo pipefail

if command -v dnf > /dev/null; then
  packages=(zlib-devel)
  [ -n "${JAVA_HOME:-}" ] || packages+=(java-17-openjdk-devel)
  dnf install -y -q "${packages[@]}" > /dev/null
else
  packages=(zlib1g-dev)
  [ -n "${JAVA_HOME:-}" ] || packages+=(openjdk-17-jdk-headless)
  export DEBIAN_FRONTEND=noninteractive
  apt-get update -qq > /dev/null
  apt-get install -y -qq --no-install-recommends "${packages[@]}" > /dev/null
fi
if [ -z "${JAVA_HOME:-}" ]; then
  JAVA_HOME="$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")"
fi
export JAVA_HOME

"$(dirname "$0")/build-native.sh" "$1"
# The newest glibc symbol version the library needs.
objdump -T "$1/libsc68.so" | grep -o 'GLIBC_[0-9.]*' | sort -V | tail -1
