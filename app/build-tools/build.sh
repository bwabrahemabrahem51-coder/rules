#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
if [ "$#" -eq 0 ]; then
    set -- testDebugUnitTest lintDebug assembleDebug assembleRelease
fi
exec ./gradlew "$@"
