#!/bin/bash
#
# Builds and tests the native library for the running system, then copies it to <output folder>.
#
# Usage: scripts/build-native.sh <output folder> [extra CMake arguments...]
#
# Used by CI on every desktop system (inside a manylinux_2_28 container on Linux, so that the library
# needs glibc 2.28 or later only), and usable as is on a developer machine.

set -euo pipefail

if [ $# -lt 1 ]; then
  echo "usage: $0 <output folder> [CMake arguments...]" >&2
  exit 2
fi

OUT="$1"
shift
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
BUILD="${ROOT}/build"

cmake -S "${ROOT}" -B "${BUILD}" -DCMAKE_BUILD_TYPE=Release "$@"
cmake --build "${BUILD}" --parallel
# ctest --test-dir needs CMake 3.20: the test runs from the build folder, for CMake 3.16.
(cd "${BUILD}" && ctest --output-on-failure)

mkdir -p "${OUT}"
for f in libsc68.so libsc68.dylib sc68.dll; do
  if [ -f "${BUILD}/${f}" ]; then
    cp "${BUILD}/${f}" "${OUT}/"
    echo "Built ${OUT}/${f}"
  fi
done
