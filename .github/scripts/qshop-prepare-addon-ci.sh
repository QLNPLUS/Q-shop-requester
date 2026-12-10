#!/usr/bin/env bash
# Build one allowlisted QShop add-on against the exact core verified by the previous step.
# This script can only stage a candidate to the current Actions run. No publication.
set -euo pipefail

: "${GITHUB_REPOSITORY:?}" "${GITHUB_EVENT_NAME:?}" "${GITHUB_REF:?}" "${GITHUB_REF_NAME:?}"
: "${GITHUB_SHA:?}" "${GITHUB_WORKFLOW_REF:?}" "${GITHUB_RUN_ID:?}" "${GITHUB_RUN_ATTEMPT:?}"
: "${GITHUB_WORKSPACE:?}" "${GITHUB_OUTPUT:?}" "${RUNNER_TEMP:?}" "${JAVA_HOME:?}"
: "${TARGET:?}" "${PREPARE_WORKFLOW_ID:?}" "${PREPARE_WORKFLOW_PATH:?}" "${QSHOP_PREPARE_SOURCE_SHA:?}"
: "${QSHOP_CORE_JAR:?}" "${QSHOP_CORE_SHA256:?}" "${QSHOP_CORE_SOURCE_SHA:?}"

[[ "$GITHUB_EVENT_NAME" == push && "$PREPARE_WORKFLOW_PATH" == .github/workflows/prepare-release-artifact.yml ]]
[[ "$GITHUB_SHA" =~ ^[0-9a-f]{40}$ && "$QSHOP_CORE_SOURCE_SHA" =~ ^[0-9a-f]{40}$ &&
   "$QSHOP_CORE_SHA256" =~ ^[0-9a-f]{64}$ && "$GITHUB_SHA" == "$QSHOP_PREPARE_SOURCE_SHA" ]]
[[ "$PREPARE_WORKFLOW_ID" =~ ^[1-9][0-9]{0,18}$ && "$GITHUB_RUN_ID" =~ ^[1-9][0-9]{0,18}$ &&
   "$GITHUB_RUN_ATTEMPT" =~ ^[1-9][0-9]{0,18}$ ]]

case "$GITHUB_REPOSITORY" in
  QLNPLUS/Q-shop-sellbox) project=sellbox; property=qshop_jar; tasks=(check build smokeTest) ;;
  QLNPLUS/Q-shop-requester) project=requester; property=qshopJar; tasks=(check build) ;;
  *) echo 'Unsupported add-on repository' >&2; exit 2 ;;
esac
case "$TARGET" in
  forge-1.20.1)
    lane=forge120; java=17; tasks+=(reobfJar)
    jar="qshop-$project-$TARGET-2.1.0.jar"
    ;;
  neoforge-1.21.1)
    lane=neo121; java=21
    jar="qshop-$project-$TARGET-2.1.0.jar"
    if [[ "$project" == sellbox ]]; then jar="qshop_sellbox-$TARGET-2.1.0.jar"; fi
    ;;
  *) echo 'Unsupported add-on target' >&2; exit 2 ;;
esac
branch="release/$project-2.1.0-$lane"
[[ "$GITHUB_REF" == "refs/heads/$branch" && "$GITHUB_REF_NAME" == "$branch" &&
   "$GITHUB_WORKFLOW_REF" == "$GITHUB_REPOSITORY/$PREPARE_WORKFLOW_PATH@$GITHUB_REF" ]]
cd -- "$GITHUB_WORKSPACE"
[[ "$(git rev-parse HEAD)" == "$GITHUB_SHA" && ! -e "build/libs/$jar" && ! -L "build/libs/$jar" ]]
"$JAVA_HOME/bin/java" -XshowSettings:properties -version 2>&1 | grep -Eq "^[[:space:]]*java.specification.version = $java$"

core="qshop-$TARGET-2.3.0.jar"
verify_core() {
  [[ -f "$QSHOP_CORE_JAR" && ! -L "$QSHOP_CORE_JAR" && "${QSHOP_CORE_JAR##*/}" == "$core" ]]
  [[ "$(sha256sum -- "$QSHOP_CORE_JAR" | cut -d' ' -f1)" == "$QSHOP_CORE_SHA256" ]]
}
verify_core
if [[ "$project" == requester && "$lane" == forge120 ]]; then
  [[ ! -e libs/qshop-1.0.jar && ! -L libs/qshop-1.0.jar ]]
fi
bash ./gradlew --no-daemon --console=plain "-Dorg.gradle.java.home=$JAVA_HOME" \
  "-P$property=$QSHOP_CORE_JAR" "${tasks[@]}"
verify_core
if [[ "$project" == requester && "$lane" == forge120 ]]; then
  [[ -f libs/qshop-1.0.jar && ! -L libs/qshop-1.0.jar ]]
  [[ "$(sha256sum -- libs/qshop-1.0.jar | cut -d' ' -f1)" == "$QSHOP_CORE_SHA256" ]]
  for probe in com.qshop.requester.RequesterPickerRulesAcceptance \
               com.qshop.requester.client.RequesterHeaderLayoutAcceptance; do
    "$JAVA_HOME/bin/java" -cp build/classes/java/main:build/classes/java/test "$probe"
  done
fi
[[ -f "build/libs/$jar" && ! -L "build/libs/$jar" && "$(git rev-parse HEAD)" == "$GITHUB_SHA" ]]

private="$(mktemp -d "$RUNNER_TEMP/qshop-addon-pair.XXXXXXXX")"
cp -- "build/libs/$jar" "$QSHOP_CORE_JAR" "$private/"
lock="$private/lock.json"
python3 -B .github/scripts/qshop-release-gate.py describe \
  --project "$project" --target "$TARGET" --source-sha "$GITHUB_SHA" \
  --jar "$private/$jar" --core-source-sha "$QSHOP_CORE_SOURCE_SHA" --core-jar "$private/$core" > "$lock"
digest="$(sha256sum -- "$lock" | cut -d' ' -f1)"
python3 -B .github/scripts/qshop-release-origin.py stage \
  --manifest "$lock" --artifact-dir "$private" --manifest-sha256 "$digest" \
  --project "$project" --target "$TARGET" --repository "$GITHUB_REPOSITORY" \
  --workflow-id "$PREPARE_WORKFLOW_ID" --workflow-path "$PREPARE_WORKFLOW_PATH" \
  --branch "$branch" --head-sha "$GITHUB_SHA" --run-id "$GITHUB_RUN_ID" \
  --run-attempt "$GITHUB_RUN_ATTEMPT" --out "$RUNNER_TEMP/qshop-release-bundle"
printf 'bundle_name=qshop-release-%s-%s-%s-%s\nmanifest_sha256=%s\n' \
  "$project" "$TARGET" "$GITHUB_SHA" "$GITHUB_RUN_ATTEMPT" "$digest" >> "$GITHUB_OUTPUT"
