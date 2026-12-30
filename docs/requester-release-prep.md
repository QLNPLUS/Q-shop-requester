# Requester 2.1.0: staged release validation

This repository's prepared release lanes are Forge 1.20.1 (Java 17) and NeoForge
1.21.1 (Java 21), both targeting CurseForge project 1664971. Requester requires
the same loader's QShop in `[2.3.0,3.0)`; this release candidate was tested with
QShop 2.3.0. Inputs from another Minecraft version or loader are rejected.

## Verify the existing local candidates

Use a clean checkout and an isolated staging directory. Copy the already
tested, exact Requester and QShop production JARs into it; compare source
revisions, byte counts and SHA-256 hashes to the independent build and runtime
receipts. Do not copy sources/dev JARs, compile QShop from a branch name, select
a JAR from an unqualified glob, or silently substitute a new build. This is
a local packaging exercise, not upload authorization.

Example for Forge; use `neoforge-1.21.1` and the corresponding files for NeoForge.
The examples use Bash on Linux; in PowerShell write the generated JSON as UTF-8.

```bash
target=forge-1.20.1
python3 -B .github/scripts/qshop-release-gate.py describe \
  --project requester --target "$target" --source-sha "$REQUESTER_SOURCE_SHA" \
  --jar "$STAGING/qshop-requester-$target-2.1.0.jar" \
  --core-source-sha "$QSHOP_SOURCE_SHA" --core-jar "$STAGING/qshop-$target-2.3.0.jar" \
  > "$REVIEW_DIR/requester.proposed.json"

sha256sum "$REVIEW_DIR/requester.proposed.json"
python3 -B .github/scripts/qshop-release-gate.py verify \
  --manifest "$REVIEW_DIR/requester.proposed.json" \
  --expected-manifest-sha256 "$INDEPENDENT_REVIEWED_MANIFEST_SHA" \
  --artifact-dir "$STAGING" --project requester --target "$target"
```

Keep the exact plain manifest byte hash in an independent review record. Do
not compute an expected hash from a manifest downloaded from the same
untrusted source. The archive ZIP hash, raw lock hash and inner production
JAR hashes are different values.

## Opt-in prepare-only Actions workflow

`.github/workflows/prepare-release-artifact.yml` is present on these local
release branches. Before enabling it, review the exact candidate source and
provide these independently approved **non-secret** values:

- `QSHOP_PREPARE_ENABLED=yes`, `QSHOP_PREPARE_WORKFLOW_PATH=.github/workflows/prepare-release-artifact.yml`,
  and the actual repository `QSHOP_PREPARE_WORKFLOW_ID`.
- Set the corresponding `QSHOP_PREPARE_BRANCH_FORGE120` or
  `QSHOP_PREPARE_BRANCH_NEO121` to its fixed release lane
  (`release/requester-2.1.0-forge120` or `release/requester-2.1.0-neo121`),
  and the matching `QSHOP_PREPARE_SOURCE_SHA_FORGE120` or
  `QSHOP_PREPARE_SOURCE_SHA_NEO121` to the full exact candidate commit.
  All conditions must match the actual push; an unset or unapproved lane
  cannot build.
- Set the matching `QSHOP_APPROVED_CORE_FORGE120` or
  `QSHOP_APPROVED_CORE_NEO121` to an approved JSON record with exactly
  `repository`, `target`, `workflow_path`, `workflow_id`, `head_branch`,
  `head_sha`, `run_id`, `run_attempt`, `artifact_id`, `outer_sha256`,
  `manifest_sha256`, `jar_size` and `jar_sha256`. Numeric IDs, attempt
  and size are integers. The repository, workflow and branch must be
  `QLNPLUS/Q-shop`, `.github/workflows/check-shared-multiversion.yml` and
  `integration/qshop-multiversion-p1`. Digests are raw lowercase hex (no
  `sha256:` prefix). Take these values from the exact real approved attempt
  and independent review record, not from a hypothetical receipt.

The prepare job grants repository read scopes. It never invokes CurseForge,
creates a GitHub Release or dispatches the uploader. Its one dependency fetch
step uses the GitHub Actions read token. If the repository token cannot access
the pinned QShop archive, arrange a separately authorized, expiring
`QSHOP_CORE_ACTIONS_READ_TOKEN` with **Actions: read** on that repository only,
never a write token or the CurseForge credential. It is referenced only by the
fetch step; insufficient access stops preparation instead of choosing a fallback.

1. Resolve and verify an independently approved **original** QShop Actions
   artifact for the same loader. Pin QShop's repository, workflow ID and path,
   branch, head commit, exact successful run/attempt, artifact ID, outer ZIP
   SHA-256, raw QShop JAR byte count/SHA-256 and embedded `2.3.0`. Download the
   official original ZIP, and reject unexpected files, contents, or metadata.
   Do not build a replacement core or use latest/by-name discovery. There is
   no GitHub Release or CurseForge credential in this step.
2. Set `QSHOP_JAR` to the verified absolute raw QShop JAR path. On the exact
   trusted Requester prepare revision use Java 17 and
   `bash ./gradlew --no-daemon "-PqshopJar=$QSHOP_JAR" check build reobfJar` for
   Forge, or Java 21 and
   `bash ./gradlew --no-daemon "-PqshopJar=$QSHOP_JAR" check build` for NeoForge.
   Use a fresh worktree: ForgeGradle stages the core as `libs/qshop-1.0.jar`;
   confirm its SHA-256 equals the input. Reject extras in the output and
   verify the exact candidate's artifact integrity and acceptance before
   approval, rather than assuming a same-version rebuild is equivalent.
3. Place exactly the accepted Requester JAR and its pinned QShop JAR in
   `ARTIFACT_DIR`, set `PROJECT=requester`, derive `TARGET` from a fixed
   allowlist, and run `describe` and `verify` as above with the actual producer
   commit `GITHUB_SHA`. After successful validation, stage the flat candidate
   via `.github/scripts/qshop-release-origin.py stage`: pass `--manifest`,
   `--artifact-dir`, the reviewed `--manifest-sha256`, `--project requester`,
   `--target`, `--repository QLNPLUS/Q-shop-requester`, trusted numeric
   `--workflow-id` and exact `--workflow-path`, `--branch "$GITHUB_REF_NAME"`,
   `--head-sha "$GITHUB_SHA"`, `--run-id "$GITHUB_RUN_ID"` and
   `--run-attempt "$GITHUB_RUN_ATTEMPT"`, and a new private `--out` directory.
   The helper creates the exact raw lock, origin receipt and two native JARs.
4. On the **prepare** job only, archive this directory with pinned official
   `actions/upload-artifact` using
   `qshop-release-requester-TARGET-HEAD_SHA-RUN_ATTEMPT`, with overwrite
   disabled. Record the resulting exact original envelope ID and ZIP digest.
   A locally generated receipt or recompressed ZIP is never proof of an actual
   Actions attempt.

## Separate manual verification and protected publication

The checked-in template has no push or `release.published` trigger. Only a
default-branch manual dispatch can invoke the verify job; the default mode
is **verify** and uses only the built-in read-only Actions token. It requires
the independently set producer workflow path/ID and per-platform branch
allowlist, plus the exact run, attempt, archive ID, source SHA, original ZIP
SHA-256 and raw lock SHA-256 for the candidate. Missing settings fail closed.
There is no fallback to a fresher build, and no GitHub Release creation.

Actual upload is a separate protected operation for **one** exact verified
Requester JAR, never its core dependency. When authorized in the future,
configure required reviewers and a default-branch restriction on the
`curseforge-publish` environment, plus the environment-only enable variable
and unique credential named in the workflow. Approve the entire printed
`APPROVE CF` line. The job re-verifies the same exact bytes after approval
and does not build. Publish the compatible QShop dependency first; the
CurseForge dependency relationship is project-level, while the native
Requester loader metadata enforces the 2.3.0 version floor.

These are **local preparation branches**. The producer and replacement
uploader are checked in locally but not deployed or run. No Actions
artifact, default-branch policy, environment, secret, tag, release, dispatch
or upload has been activated. Do not use the still-deployed old automatic
workflow when moving to this gate.
