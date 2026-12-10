#!/usr/bin/env bash
# Verify an exact original preparation archive. Never upload or build.
set -euo pipefail

: "${GH_TOKEN:?Require the built-in read-only Actions token}"
: "${GITHUB_REPOSITORY:?Require GitHub Actions repository}"
: "${RUNNER_TEMP:?Require private runner temp root}"
: "${GITHUB_OUTPUT:?Require the Actions output file}"
: "${SOURCE_SHA:?}"
: "${RUN_ID:?}"
: "${RUN_ATTEMPT:?}"
: "${ARTIFACT_ID:?}"
: "${OUTER_SHA:?}"
: "${MANIFEST_SHA:?}"
: "${TARGET:?}"
: "${PREPARE_WORKFLOW_ID:?}"
: "${PREPARE_WORKFLOW_PATH:?}"

case "$GITHUB_REPOSITORY" in
  QLNPLUS/Q-shop) project=qshop; project_id=1654563 ;;
  QLNPLUS/Q-shop-requester) project=requester; project_id=1664971 ;;
  QLNPLUS/Q-shop-sellbox) project=sellbox; project_id=1664977 ;;
  *) echo 'Not an approved repository'; exit 2 ;;
esac
case "$TARGET" in
  forge-1.20.1)  loader=forge;    minecraft=1.20.1; java=17; version_type=release; branch="${PREPARE_BRANCH_FORGE120:?}" ;;
  neoforge-1.21.1) loader=neoforge; minecraft=1.21.1; java=21; version_type=release; branch="${PREPARE_BRANCH_NEO121:?}" ;;
  neoforge-26.1.2) loader=neoforge; minecraft=26.1.2; java=25; version_type=release; branch="${PREPARE_BRANCH_NEO126:?}"; [[ "$project" == qshop ]] ;;
  fabric-1.20.1) loader=fabric;  minecraft=1.20.1; java=17; version_type=alpha; branch="${PREPARE_BRANCH_FABRIC120:?}"; [[ "$project" == qshop ]] ;;
  *) echo 'Not an approved loader'; exit 2 ;;
esac
[[ "$SOURCE_SHA" =~ ^[0-9a-f]{40}$ && "$OUTER_SHA" =~ ^[0-9a-f]{64}$ && "$MANIFEST_SHA" =~ ^[0-9a-f]{64}$ ]]
[[ "$RUN_ID" =~ ^[1-9][0-9]{0,18}$ && "$RUN_ATTEMPT" =~ ^[1-9][0-9]{0,18}$ &&
   "$ARTIFACT_ID" =~ ^[1-9][0-9]{0,18}$ && "$PREPARE_WORKFLOW_ID" =~ ^[1-9][0-9]{0,18}$ ]]
[[ "$PREPARE_WORKFLOW_PATH" =~ ^\.github/workflows/[A-Za-z0-9][A-Za-z0-9_.-]*\.ya?ml$ ]]
[[ "$branch" =~ ^[A-Za-z0-9][A-Za-z0-9_./-]{0,159}$ &&
   "$branch" != *..* && "$branch" != *//* ]]

private="$(mktemp -d "$RUNNER_TEMP/qshop-release-verify.XXXXXXXX")"
name="qshop-release-$project-$TARGET-$SOURCE_SHA-$RUN_ATTEMPT"
gh api --hostname github.com "repos/$GITHUB_REPOSITORY/actions/runs/$RUN_ID/attempts/$RUN_ATTEMPT" > "$private/run.json"
gh api --hostname github.com "repos/$GITHUB_REPOSITORY/actions/artifacts/$ARTIFACT_ID" > "$private/artifact.json"
# The original REST ZIP bytes, not a recompressed local bundle.
gh api --hostname github.com "repos/$GITHUB_REPOSITORY/actions/artifacts/$ARTIFACT_ID/zip" > "$private/original.zip"
scripts="$GITHUB_WORKSPACE/.github/scripts"
python3 -B "$scripts/qshop-release-origin.py" extract \
  --zip "$private/original.zip" --run-json "$private/run.json" \
  --artifact-json "$private/artifact.json" --artifact-id "$ARTIFACT_ID" \
  --artifact-name "$name" --expected-outer-sha256 "$OUTER_SHA" \
  --manifest-sha256 "$MANIFEST_SHA" --project "$project" --target "$TARGET" \
  --repository "$GITHUB_REPOSITORY" --workflow-id "$PREPARE_WORKFLOW_ID" \
  --workflow-path "$PREPARE_WORKFLOW_PATH" --branch "$branch" \
  --head-sha "$SOURCE_SHA" --run-id "$RUN_ID" --run-attempt "$RUN_ATTEMPT" --out "$private/verified"

python3 -B "$scripts/qshop-release-gate.py" verify \
  --manifest "$private/verified/qshop-release-lock.json" --expected-manifest-sha256 "$MANIFEST_SHA" \
  --artifact-dir "$private/verified" --project "$project" --target "$TARGET" > "$private/selected.json"

# Read text from the exact source commit, not a checkout of arbitrary scripts.
gh api --hostname github.com -H 'Accept: application/vnd.github.raw+json' \
  "repos/$GITHUB_REPOSITORY/contents/CHANGELOG.md?ref=$SOURCE_SHA" > "$private/source-changelog.md"
python3 -B - "$private" "$project" "$TARGET" "$project_id" "$loader" "$minecraft" "$java" "$version_type" <<'PY'
import json
import os
from pathlib import Path
import re
import sys
p = Path(sys.argv[1])
project, target, project_id, loader, minecraft, java, kind = sys.argv[2:]
proof = json.loads((p / "selected.json").read_text("utf-8"))
row = proof["selected"]
approval = f"APPROVE CF {project} {target} {row['version']} {row['sha256']} {proof['manifest_sha256']}"
if os.environ.get("REQUIRE_EXACT_APPROVAL") == "yes":
    if (os.environ.get("QSHOP_UPLOAD_ENABLED") != "yes" or
            os.environ.get("REQUESTED_APPROVAL") != approval):
        sys.exit("Protected environment or exact approval gate failed")
raw = (p / "source-changelog.md").read_bytes()
if not (0 < len(raw) <= 512 * 1024):
    sys.exit("Missing/oversize pinned changelog")
src = raw.decode("utf-8-sig")
section = re.split(r"(?m)(?=^##[ \t]+)", src)
version = re.escape(row["version"])
def matching(v):
    return [s for s in section if re.match(rf"^##[ \t]+(?:\[{v}\]|{v})(?=[ \t\r\n(-]|$)", s)]
sections = matching(version)
if not sections and target == "fabric-1.20.1":
    # Core uses a single shared stable changelog heading with the exact Alpha
    # version explicitly named in the body; never guess another version.
    sections = [s for s in matching(re.escape(row["version"].split("-alpha.", 1)[0]))
                if re.search(rf"(?<![0-9A-Za-z.+-]){version}(?![0-9A-Za-z.+-])", s)]
if (len(sections) != 1 or not re.search(r"[A-Za-z]", sections[0].split("\n", 1)[-1]) or
        not re.search(r"[\u3400-\u9fff]", sections[0])):
    sys.exit("Missing/ambiguous bilingual changelog for the selected version")
changelog = p / "release-changelog.md"
with changelog.open("x", encoding="utf-8", newline="\n") as f:
    f.write("## " + row["version"] + "\n" + sections[0].split("\n", 1)[-1].rstrip() + "\n")
# Only static metadata or the gate-returned exact regular path crosses this boundary.
# Kira mc-publish treats 'files' as a glob: reject metacharacters even in the parent path.
def literal_path(value):
    if not re.fullmatch(r"[-/._A-Za-z0-9]+", value):
        sys.exit("Nonliteral uploader path")
    return value
artifact_path = literal_path(proof["artifact_path"])
if Path(artifact_path).name != row["filename"]:
    sys.exit("Gate path/basename mismatch")
deps = "1654563(required)" if project != "qshop" else (
    "306612(required)" if target == "fabric-1.20.1" else "")
output = {
    "approval": approval, "artifact_path": artifact_path, "artifact_name": row["filename"][:-4],
    "artifact_version": row["version"], "project_id": project_id, "loader": loader,
    "minecraft": minecraft, "java": java, "version_type": kind, "dependencies": deps,
    "changelog_file": literal_path(str(changelog)),
}
with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as f:
    for key, value in output.items():
        if any(ord(c) < 32 or ord(c) == 127 for c in value):
            sys.exit("Unsafe Actions step output")
        print(f"{key}={value}", file=f)
if os.environ.get("GITHUB_STEP_SUMMARY"):
    with open(os.environ["GITHUB_STEP_SUMMARY"], "a", encoding="utf-8") as f:
        print(f"Exact candidate validated: {row['filename']}", file=f)
        print(f"\nConfidence check for a separately approved upload:\n\n    {approval}", file=f)
PY
