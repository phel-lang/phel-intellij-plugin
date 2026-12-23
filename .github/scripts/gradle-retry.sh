#!/usr/bin/env bash
#
# Runs Gradle, retrying only transient network failures while it fetches the platform, a dependency or
# the Plugin Verifier's IDEs, e.g.
#
#   Could not resolve idea:idea:2025.3
#   Read timed out / Connection reset / Premature end of Content-Length
#
# Everything else (a real test or compile error) fails immediately, so genuine breakage is never masked.
# A wrong IDE coordinate still fails: it exhausts the attempts, so it is only slowed.

set -uo pipefail

MAX_ATTEMPTS="${GRADLE_RETRY_ATTEMPTS:-5}"
NETWORK_SIGNATURE='Could not resolve idea:idea|Read timed out|Connection (reset|timed out)|Premature end of Content-Length|Could not (GET|HEAD|transfer)|Gateway Time-?out|(502|503|504) '

log="$(mktemp)"
trap 'rm -f "$log"' EXIT

for attempt in $(seq 1 "$MAX_ATTEMPTS"); do
    if [ "$attempt" -gt 1 ]; then
        echo "::group::Gradle attempt ${attempt}/${MAX_ATTEMPTS}"
    fi

    ./gradlew "$@" 2>&1 | tee "$log"
    status="${PIPESTATUS[0]}"

    if [ "$attempt" -gt 1 ]; then
        echo "::endgroup::"
    fi

    if [ "$status" -eq 0 ]; then
        exit 0
    fi

    if ! grep -qE "$NETWORK_SIGNATURE" "$log"; then
        echo "::error::Gradle failed for a reason unrelated to a known transient CI flake. Not retrying."
        exit "$status"
    fi

    if [ "$attempt" -eq "$MAX_ATTEMPTS" ]; then
        break
    fi

    echo "::warning::Attempt ${attempt}/${MAX_ATTEMPTS} hit a transient network/resolution failure."
    # Network wobbles benefit from a short pause.
    sleep $((attempt * 5))
done

echo "::error::Still failing with a transient signature after ${MAX_ATTEMPTS} attempts."
exit 1
