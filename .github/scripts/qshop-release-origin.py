#!/usr/bin/env python3
"""Prepare/validate one exact same-repo GitHub Actions release artifact. No network or publication."""
from __future__ import annotations

import argparse
from hashlib import sha256
from hmac import compare_digest
import importlib.util
from importlib.machinery import SourceFileLoader
from io import BytesIO
from pathlib import Path
import re
import stat
import sys
from zipfile import BadZipFile, ZipFile

script = Path(__file__).with_name("qshop-release-gate.py")
loader = SourceFileLoader("qshop_release_gate", str(script))
spec = importlib.util.spec_from_loader(loader.name, loader)
g = importlib.util.module_from_spec(spec)
sys.modules[loader.name] = g
loader.exec_module(g)

REPOSITORIES = {"qshop": "QLNPLUS/Q-shop", "requester": "QLNPLUS/Q-shop-requester",
                "sellbox": "QLNPLUS/Q-shop-sellbox"}
LOCK = "qshop-release-lock.json"
RECEIPT = "qshop-build-origin.json"
LIMIT = 2 * g.JAR_LIMIT + 2 * g.MANIFEST_LIMIT + 8192
WORKFLOW = re.compile(r"\.github/workflows/[A-Za-z0-9][A-Za-z0-9_.-]*\.ya?ml")
BRANCH = re.compile(r"[A-Za-z0-9][A-Za-z0-9_./-]{0,159}")


def pin_context(a: argparse.Namespace) -> dict:
    g.require(REPOSITORIES[a.project] == a.repository, "repository not in the project allowlist")
    g.require(WORKFLOW.fullmatch(a.workflow_path), "invalid pinned workflow file")
    g.require(BRANCH.fullmatch(a.branch) and ".." not in a.branch and "//" not in a.branch, "invalid pinned branch")
    g.require(all(type(x) is int and 0 < x < 10**20 for x in (a.workflow_id, a.run_id, a.run_attempt)),
              "invalid pinned workflow/run/attempt ID")
    return {"schema_version": 1, "repository": a.repository, "workflow_id": a.workflow_id,
            "workflow_path": a.workflow_path, "head_branch": a.branch, "run_id": a.run_id,
            "run_attempt": a.run_attempt, "head_sha": g.hash_pin(a.head_sha, g.HEX40, "head sha"),
            "project": a.project, "target": a.target,
            "manifest_sha256": g.hash_pin(a.manifest_sha256, g.HEX64, "approved manifest sha")}


def manifest_scope(raw: bytes, pin: dict) -> tuple[dict, dict]:
    g.require(compare_digest(sha256(raw).hexdigest(), pin["manifest_sha256"]), "approved raw manifest sha256 mismatch")
    rows = g.validate_manifest(g.decode_json(raw))
    project, target = pin["project"], pin["target"]
    expected = {(project, target), ("qshop", target)}
    g.require(set(rows) == expected, "bundle must contain exactly the selected loader/project and its core")
    chosen = rows[(project, target)]
    g.require(chosen["source_sha"] == pin["head_sha"], "selected artifact source is not exact CI head SHA")
    return rows, {**pin, "selected": chosen}


def _verify_jar(raw: bytes, row: dict) -> None:
    g.require(len(raw) == row["size"] and compare_digest(sha256(raw).hexdigest(), row["sha256"]),
              "inner JAR digest or size mismatch")
    g.validate_jar(raw, row)


def stage(a: argparse.Namespace) -> dict[str, bytes]:
    pin = pin_context(a)
    lock = g.read_file(a.manifest, g.MANIFEST_LIMIT)
    rows, receipt = manifest_scope(lock, pin)
    files = {LOCK: lock, RECEIPT: g.render_json(receipt).encode("utf-8")}
    base = a.artifact_dir.resolve(strict=True)
    for row in rows.values():
        filename = row["filename"]
        raw = g.read_file(base / filename, g.JAR_LIMIT, row["size"])
        _verify_jar(raw, row)
        files[filename] = raw
    return files


def _object(path: Path) -> dict:
    obj = g.decode_json(g.read_file(path, g.MANIFEST_LIMIT))
    g.require(type(obj) is dict, "REST receipt must be an object")
    return obj


def verify_rest(run: dict, artifact: dict, pin: dict, artifact_id: int, expected_name: str, outer_sha: str) -> None:
    g.require(type(artifact_id) is int and 0 < artifact_id < 10**20, "invalid pinned artifact id")
    g.require(re.fullmatch(r"[A-Za-z0-9_.-]{1,128}", expected_name), "invalid pinned artifact name")
    wanted = {"id": pin["run_id"], "run_attempt": pin["run_attempt"], "workflow_id": pin["workflow_id"],
              "path": pin["workflow_path"], "head_sha": pin["head_sha"], "head_branch": pin["head_branch"],
              "event": "push", "status": "completed", "conclusion": "success"}
    g.require(all(type(run.get(k)) is type(v) and run[k] == v for k, v in wanted.items()),
              "GitHub run is not the exact successful prepare attempt")
    repo, head = run.get("repository"), run.get("head_repository")
    g.require(type(repo) is dict and type(head) is dict and
              repo.get("full_name") == head.get("full_name") == pin["repository"] and
              type(repo.get("id")) is int and repo["id"] > 0 and head.get("id") == repo["id"],
              "not the same canonical GitHub repository; reject fork")
    wanted = {"id": artifact_id, "name": expected_name, "expired": False, "digest": f"sha256:{outer_sha}"}
    g.require(all(type(artifact.get(k)) is type(v) and artifact[k] == v for k, v in wanted.items()),
              "artifact identity, expiry or original SHA256 differs")
    linked = artifact.get("workflow_run")
    wanted = {"id": pin["run_id"], "repository_id": repo["id"], "head_repository_id": repo["id"],
              "head_sha": pin["head_sha"], "head_branch": pin["head_branch"]}
    g.require(type(linked) is dict and all(type(linked.get(k)) is type(v) and linked[k] == v for k, v in wanted.items()),
              "artifact not attached to exact approved GitHub run/head")


def unpack(raw: bytes, pin: dict) -> dict[str, bytes]:
    try:
        with ZipFile(BytesIO(raw)) as z:
            info = {}
            folded = set()
            for member in z.infolist():
                name = member.filename
                kind = stat.S_IFMT(member.external_attr >> 16) if member.create_system == 3 else 0
                g.require(re.fullmatch(r"[A-Za-z0-9_.-]{1,150}", name) and name == member.orig_filename and
                          name not in (".", "..") and name.casefold() not in folded and
                          kind in (0, stat.S_IFREG) and not member.is_dir() and not (member.flag_bits & 1) and
                          0 < member.file_size <= g.JAR_LIMIT,
                          "unsafe or duplicate original ZIP member")
                info[name] = member
                folded.add(name.casefold())
            g.require(3 <= len(info) <= 4 and {LOCK, RECEIPT} <= set(info) and
                      info[LOCK].file_size <= g.MANIFEST_LIMIT and info[RECEIPT].file_size <= g.MANIFEST_LIMIT,
                      "unexpected original ZIP layout")
            lock = z.read(info[LOCK])
            rows, receipt = manifest_scope(lock, pin)
            g.require(set(info) == {LOCK, RECEIPT} | {row["filename"] for row in rows.values()},
                      "original ZIP has unexpected paths")
            origin = z.read(info[RECEIPT])
            g.require(origin == g.render_json(receipt).encode("utf-8"),
                      "original ZIP has wrong embedded build-attempt receipt")
            files = {LOCK: lock, RECEIPT: origin}
            for row in rows.values():
                item = info[row["filename"]]
                g.require(item.file_size == row["size"], "original ZIP has wrong JAR expanded size")
                package = z.read(item)
                _verify_jar(package, row)
                files[row["filename"]] = package
            return files
    except (BadZipFile, EOFError, RuntimeError, NotImplementedError, g.ZlibError) as exc:
        raise g.GateError(f"invalid original ZIP: {exc}") from None


def extract(a: argparse.Namespace) -> dict[str, bytes]:
    pin = pin_context(a)
    outer_sha = g.hash_pin(a.expected_outer_sha256, g.HEX64, "approved original ZIP sha256")
    verify_rest(_object(a.run_json), _object(a.artifact_json), pin, a.artifact_id, a.artifact_name, outer_sha)
    raw = g.read_file(a.zip, LIMIT)
    g.require(compare_digest(sha256(raw).hexdigest(), outer_sha), "downloaded original ZIP SHA256 differs")
    return unpack(raw, pin)


def write_new(destination: Path, validated: dict[str, bytes]) -> None:
    # Caller supplies a private staging parent; no pre-existing child is overwritten.
    destination.mkdir(mode=0o700, parents=False, exist_ok=False)
    for name, raw in validated.items():
        with (destination / name).open("xb") as stream:
            stream.write(raw)


def main(argv=None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    mode = parser.add_subparsers(dest="mode", required=True)
    p = mode.add_parser("stage", help="Create flat files for upload-artifact (not a publisher)")
    p.add_argument("--manifest", type=Path, required=True)
    p.add_argument("--artifact-dir", type=Path, required=True)
    x = mode.add_parser("extract", help="Verify original CI ZIP/REST metadata, then copy exact bytes")
    x.add_argument("--zip", type=Path, required=True)
    x.add_argument("--run-json", type=Path, required=True)
    x.add_argument("--artifact-json", type=Path, required=True)
    x.add_argument("--artifact-id", type=int, required=True)
    x.add_argument("--artifact-name", required=True)
    x.add_argument("--expected-outer-sha256", required=True)
    for command in (p, x):
        command.add_argument("--manifest-sha256", required=True)
        command.add_argument("--project", choices=g.PROJECTS, required=True)
        command.add_argument("--target", choices=g.TARGETS, required=True)
        command.add_argument("--repository", required=True)
        command.add_argument("--workflow-id", type=int, required=True)
        command.add_argument("--workflow-path", required=True)
        command.add_argument("--branch", required=True)
        command.add_argument("--head-sha", required=True)
        command.add_argument("--run-id", type=int, required=True)
        command.add_argument("--run-attempt", type=int, required=True)
        command.add_argument("--out", type=Path, required=True)
    a = parser.parse_args(argv)
    try:
        names = stage(a) if a.mode == "stage" else extract(a)
        write_new(a.out, names)
        sys.stdout.write(g.render_json({"ok": True, "files_written": sorted(names), "published": False}))
        return 0
    except (g.GateError, OSError, UnicodeError) as exc:
        sys.stderr.write(g.render_json({"ok": False, "error": str(exc)}))
        return 2


if __name__ == "__main__":
    sys.exit(main())
