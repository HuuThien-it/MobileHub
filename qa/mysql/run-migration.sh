#!/usr/bin/env bash
set -euo pipefail
source qa/mysql/guard.sh
mkdir -p qa-evidence
[[ "$1" == manual || "$1" == hibernate ]]
# Only immutable reviewed base and candidate. No team DB and no shared git branch edits.
git worktree add --detach "$RUNNER_TEMP/mobilehub-legacy" 3d3b11a20ec00d483034290002d3766d2cf4c73a
(cd "$RUNNER_TEMP/mobilehub-legacy"; bash ./mvnw -B -DskipTests clean package) 2>&1 | tee qa-evidence/baseline-build.log
bash ./mvnw -B -DskipTests clean package 2>&1 | tee qa-evidence/candidate-build.log
python3 qa/mysql/migration.py "$1" "$RUNNER_TEMP/mobilehub-legacy/target/mobilehub-0.1.0-SNAPSHOT.jar" "target/mobilehub-0.1.0-SNAPSHOT.jar" 2>&1 | tee qa-evidence/migration.log
