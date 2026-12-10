#!/usr/bin/env bash
# Read-only exact dependency retrieval. Never build QShop or choose a fallback.
set -euo pipefail
: "${TARGET:?}"
: "${CORE_PIN:?}"
: "${GH_TOKEN:?}"
: "${GITHUB_WORKSPACE:?}"
: "${RUNNER_TEMP:?}"
: "${GITHUB_ENV:?}"

case "$TARGET" in forge-1.20.1|neoforge-1.21.1) ;; *) exit 2 ;; esac
scripts="$GITHUB_WORKSPACE/.github/scripts"
private="$(mktemp -d "$RUNNER_TEMP/qshop-approved-core.XXXXXXXX")"
repo='QLNPLUS/Q-shop'

# Decode strict data; no build inputs may become commands or URLs.
python3 -B - "$scripts/qshop-release-gate.py" > "$private/pins" <<'PY'
import importlib.util
import os
import re
import sys

spec = importlib.util.spec_from_file_location("release_gate", sys.argv[1])
g = importlib.util.module_from_spec(spec)
sys.modules[spec.name] = g
spec.loader.exec_module(g)

def require(value, label):
    if not value:
        sys.exit("Invalid approved core provenance: " + label)

raw = os.environ["CORE_PIN"].encode("utf-8")
require(0 < len(raw) <= 8192, "size")
p = g.decode_json(raw)
keys = {"repository", "target", "workflow_path", "workflow_id", "head_branch",
        "head_sha", "run_id", "run_attempt", "artifact_id", "outer_sha256",
        "manifest_sha256", "jar_size", "jar_sha256"}
require(type(p) is dict and set(p) == keys, "schema")
require(p["repository"] == "QLNPLUS/Q-shop" and p["target"] == os.environ["TARGET"], "repo/loader")
require(p["workflow_path"] == ".github/workflows/check-shared-multiversion.yml", "workflow path")
require(p["head_branch"] == "integration/qshop-multiversion-p1", "branch")
for key in ("workflow_id", "run_id", "run_attempt", "artifact_id"):
    require(type(p[key]) is int and 0 < p[key] < 10**19, key)
require(type(p["jar_size"]) is int and 0 < p["jar_size"] <= g.JAR_LIMIT, "jar_size")
for key, length in (("head_sha", 40), ("outer_sha256", 64), ("manifest_sha256", 64), ("jar_sha256", 64)):
    require(type(p[key]) is str and re.fullmatch("[0-9a-f]{%d}" % length, p[key]), key)
for key in ("workflow_path", "workflow_id", "head_branch", "head_sha", "run_id",
            "run_attempt", "artifact_id", "outer_sha256", "manifest_sha256",
            "jar_size", "jar_sha256"):
    print(p[key])
PY
mapfile -t pin < "$private/pins"
[[ "${#pin[@]}" == 11 ]]
artifact_name="qshop-release-qshop-$TARGET-${pin[3]}-${pin[5]}"
gh api --hostname github.com "repos/$repo/actions/runs/${pin[4]}/attempts/${pin[5]}" > "$private/run.json"
gh api --hostname github.com "repos/$repo/actions/artifacts/${pin[6]}" > "$private/artifact.json"
gh api --hostname github.com "repos/$repo/actions/artifacts/${pin[6]}/zip" > "$private/original.zip"

python3 -B "$scripts/qshop-release-origin.py" extract \
  --zip "$private/original.zip" --run-json "$private/run.json" \
  --artifact-json "$private/artifact.json" --artifact-id "${pin[6]}" \
  --artifact-name "$artifact_name" --expected-outer-sha256 "${pin[7]}" \
  --manifest-sha256 "${pin[8]}" --project qshop --target "$TARGET" \
  --repository "$repo" --workflow-id "${pin[1]}" --workflow-path "${pin[0]}" \
  --branch "${pin[2]}" --head-sha "${pin[3]}" --run-id "${pin[4]}" \
  --run-attempt "${pin[5]}" --out "$private/verified"

j="$private/verified/qshop-$TARGET-2.3.0.jar"
[[ -f "$j" && ! -L "$j" && "$(wc -c < "$j")" == "${pin[9]}" ]]
[[ "$(sha256sum "$j" | cut -d' ' -f1)" == "${pin[10]}" ]]
# These are validated ASCII scalars and a fixed literal path.
[[ "$j" =~ ^[-/._A-Za-z0-9]+$ ]]
{
  printf 'QSHOP_CORE_JAR=%s\n' "$j"
  printf 'QSHOP_CORE_SHA256=%s\n' "${pin[10]}"
  printf 'QSHOP_CORE_SOURCE_SHA=%s\n' "${pin[3]}"
} >> "$GITHUB_ENV"
