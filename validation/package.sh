#!/usr/bin/env bash
# Makes the submission ZIP from the last commit only: nothing that is not in Git can enter it.
set -Eeuo pipefail
cd "$(dirname "$0")/.."
[[ -z "$(git status --porcelain)" ]] || { echo 'Commit your changes first.'; exit 1; }
out="${1:-..}/AquaWise-submission-$(git rev-parse --short HEAD).zip"
[[ ! -e "$out" ]] || { echo "File exists: $out"; exit 1; }
git archive --format=zip --prefix=AquaWise/ -o "$out" HEAD
echo "$out"
