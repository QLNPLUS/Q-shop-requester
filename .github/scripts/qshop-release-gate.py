#!/usr/bin/env python3
"""Offline QShop 2.3 release artifact contract. Python >= 3.11; does not publish."""
from __future__ import annotations

import argparse
from dataclasses import dataclass
from hashlib import sha256
from hmac import compare_digest
from io import BytesIO
import json
import os
from pathlib import Path
import re
import stat
import sys
import tomllib
from zipfile import BadZipFile, ZipFile
from zlib import error as ZlibError


class GateError(ValueError):
    """A deliberate release-gate refusal."""


@dataclass(frozen=True)
class Target:
    minecraft: str
    loader: str
    java_major: int
    metadata: str
    minecraft_range: str
    loader_range: str
    java_fml_range: str | None


TARGETS = {
    "forge-1.20.1": Target("1.20.1", "forge", 61, "META-INF/mods.toml",
                           "[1.20.1,1.21)", "[47,)", "[47,)"),
    "neoforge-1.21.1": Target("1.21.1", "neoforge", 65, "META-INF/neoforge.mods.toml",
                              "[1.21.1]", "[21.1.248,)", "[1,)"),
    "neoforge-26.1.2": Target("26.1.2", "neoforge", 69, "META-INF/neoforge.mods.toml",
                              "[26.1.2]", "[26.1.2.107,)", "[1,)"),
    "fabric-1.20.1": Target("1.20.1", "fabric", 61, "fabric.mod.json",
                            "1.20.1", ">=0.16.14", None),
}
PROJECTS = {"qshop": "qshop", "requester": "qshop_requester", "sellbox": "qshop_sellbox"}
ADDON_TARGETS = ("forge-1.20.1", "neoforge-1.21.1")
PAIR_VERSION = "2.3.0"
ADDON_CORE_RANGES = {"requester": "[2.3.0,3.0)", "sellbox": "[2.0.0,3.0)"}
ROW_FIELDS = {"project", "target", "version", "source_sha", "filename", "size", "sha256"}
MANIFEST_LIMIT = 128 * 1024
JAR_LIMIT = 128 * 1024 * 1024
MEMBER_LIMIT = 64 * 1024 * 1024
TOTAL_EXPANDED_LIMIT = 256 * 1024 * 1024
METADATA_LIMIT = 128 * 1024
HEX40 = re.compile("[0-9a-f]{40}")
HEX64 = re.compile("[0-9a-f]{64}")
PART = r"(?:0|[1-9][0-9]{0,8})"
STABLE = re.compile(rf"{PART}\.{PART}\.{PART}")
ALPHA = re.compile(rf"{PART}\.{PART}\.{PART}-alpha\.[1-9][0-9]{{0,8}}")
DESCRIPTORS = {item.metadata for item in TARGETS.values()}
MF_NAME = "META-INF/MANIFEST.MF"


def require(condition: object, reason: str) -> None:
    if not condition:
        raise GateError(reason)


def _json_pairs(pairs: list[tuple[str, object]]) -> dict:
    out = {}
    for key, value in pairs:
        require(key not in out, f"duplicate JSON key: {key!r}")
        out[key] = value
    return out


def _no_nonfinite(value: str) -> None:
    raise GateError(f"invalid JSON constant: {value!r}")


def decode_json(raw: bytes) -> object:
    try:
        return json.loads(raw.decode("utf-8"), object_pairs_hook=_json_pairs, parse_constant=_no_nonfinite)
    except (UnicodeError, json.JSONDecodeError, RecursionError) as exc:
        raise GateError(f"invalid UTF-8 JSON: {exc}") from None


def render_json(value: object) -> str:
    return json.dumps(value, sort_keys=True, ensure_ascii=True, indent=2) + "\n"


def hash_pin(value: object, pattern: re.Pattern, label: str) -> str:
    require(isinstance(value, str) and pattern.fullmatch(value) and value.strip("0"),
            f"{label} must be nonzero canonical lowercase hexadecimal")
    return value


def regular_path(path: Path) -> os.stat_result:
    before = path.lstat()
    attrs = getattr(before, "st_file_attributes", 0)
    require(stat.S_ISREG(before.st_mode) and not (attrs & getattr(stat, "FILE_ATTRIBUTE_REPARSE_POINT", 0x400)),
            f"not a regular, non-reparse file: {path.name!r}")
    return before


def read_file(path: Path, limit: int, expected_size: int | None = None) -> bytes:
    before = regular_path(path)
    require(0 < before.st_size <= limit, f"empty/oversize file: {path.name!r}")
    if expected_size is not None:
        require(before.st_size == expected_size, f"size mismatch: {path.name!r}")
    flags = os.O_RDONLY | getattr(os, "O_BINARY", 0) | getattr(os, "O_NOFOLLOW", 0)
    with os.fdopen(os.open(path, flags), "rb") as stream:
        started = os.fstat(stream.fileno())
        require(stat.S_ISREG(started.st_mode) and os.path.samestat(before, started) and
                started.st_size == before.st_size, f"file changed before read: {path.name!r}")
        data = stream.read(limit + 1)
        current = os.fstat(stream.fileno())
    after = regular_path(path)
    require(len(data) == before.st_size and os.path.samestat(started, current) and
            os.path.samestat(current, after) and current.st_size == before.st_size and
            current.st_mtime_ns == before.st_mtime_ns == after.st_mtime_ns,
            f"file changed during read: {path.name!r}")
    return data


def version_for(project: str, target: str, value: object) -> str:
    is_fabric = target == "fabric-1.20.1"
    rule = ALPHA if is_fabric else STABLE
    require(isinstance(value, str) and rule.fullmatch(value),
            "Fabric requires an explicit alpha version" if is_fabric else "invalid stable version")
    if project == "qshop" and not is_fabric:
        require(tuple(map(int, value.split("."))) >= (2, 3, 0),
                "stable QShop release must be 2.3.0 or newer (2.2.0 cannot pass)")
    return value


def artifact_prefix(project: str, target: str) -> str:
    require(isinstance(project, str) and project in PROJECTS, "unknown project")
    require(isinstance(target, str) and target in TARGETS, "unknown target")
    require(project == "qshop" or target in ADDON_TARGETS, "add-on target outside the release allowlist")
    if project == "qshop":
        return f"qshop-{target}-"
    if project == "sellbox" and target == "neoforge-1.21.1":
        return f"qshop_sellbox-{target}-"
    return f"qshop-{project}-{target}-"


def row_key(row: dict) -> tuple[str, str]:
    return row["project"], row["target"]


def validate_row(row: object, *, nested: bool = False) -> dict:
    require(type(row) is dict, "artifact row must be an object")
    project, target = row.get("project"), row.get("target")
    prefix = artifact_prefix(project, target)
    addon = project != "qshop"
    require(set(row) == (ROW_FIELDS | ({"core"} if addon else set())), "unexpected/missing artifact row fields")
    require(not nested or not addon, "paired core must be a QShop row")
    version = version_for(project, target, row["version"])
    require(row["filename"] == f"{prefix}{version}.jar", "not the exact production artifact basename")
    require(type(row["size"]) is int and 0 < row["size"] <= JAR_LIMIT, "invalid artifact size")
    hash_pin(row["source_sha"], HEX40, "source_sha")
    hash_pin(row["sha256"], HEX64, "artifact sha256")
    if addon:
        core = validate_row(row["core"], nested=True)
        require((core["target"], core["version"]) == (target, PAIR_VERSION),
                f"paired core must be same target, QShop {PAIR_VERSION}")
    return row


def validate_manifest(body: object) -> dict[tuple[str, str], dict]:
    require(type(body) is dict and set(body) == {"schema_version", "artifacts"}, "unexpected/missing manifest fields")
    require(type(body["schema_version"]) is int and body["schema_version"] == 1, "unsupported schema_version")
    artifacts = body["artifacts"]
    require(type(artifacts) is list and 1 <= len(artifacts) <= len(TARGETS) + 2 * len(ADDON_TARGETS),
            "invalid number of artifacts")
    rows = {}
    filenames = set()
    for item in artifacts:
        row = validate_row(item)
        key = row_key(row)
        require(key not in rows, f"duplicate project/target: {key[0]} / {key[1]}")
        name = row["filename"].casefold()
        require(name not in filenames, "duplicate artifact filename")
        rows[key] = row
        filenames.add(name)
    for row in rows.values():
        if row["project"] != "qshop":
            require(rows.get(("qshop", row["target"])) == row["core"],
                    "paired core must exactly equal the approved top-level QShop row")
    return rows

def _normal_range(value: object) -> str | None:
    return value.replace(" ", "").replace("\t", "") if isinstance(value, str) else None


def _main_manifest_version(raw: bytes) -> str | None:
    if not raw:
        return None
    try:
        lines = raw.decode("utf-8").splitlines()
    except UnicodeError as exc:
        raise GateError(f"invalid META-INF/MANIFEST.MF: {exc}") from None
    unfolded = []
    for line in lines:
        if not line:
            break
        if line.startswith(" "):
            require(unfolded, "orphan manifest continuation")
            unfolded[-1] += line[1:]
        else:
            unfolded.append(line)
    seen = []
    for line in unfolded:
        key, sep, value = line.partition(": ")
        require(sep, "malformed manifest header")
        if key.lower() == "implementation-version":
            seen.append(value)
    require(len(seen) <= 1, "duplicate Implementation-Version")
    return seen[0] if seen else None


def _dependency(rows: dict, name: str, loader: str, expected: str) -> None:
    dep = rows.get(name)
    require(type(dep) is dict and dep.get("side") == "BOTH", f"missing BOTH dependency: {name}")
    if loader == "forge":
        require(dep.get("mandatory") is True and "type" not in dep, f"dependency is not required: {name}")
    else:
        require(dep.get("type") == "required" and "mandatory" not in dep, f"dependency is not required: {name}")
    require(_normal_range(dep.get("versionRange")) == expected, f"wrong {name} dependency range; expected {expected}")


def _native(archive: ZipFile, row: dict, target: Target, mod_id: str, names: set[str]) -> None:
    def get_file(name: str) -> bytes:
        require(name in names and archive.getinfo(name).file_size <= METADATA_LIMIT,
                f"missing/oversize native metadata: {name}")
        return archive.read(name)

    require(DESCRIPTORS.intersection(names) == {target.metadata}, "wrong or mixed loader metadata descriptors")
    if target.loader == "fabric":
        data = decode_json(get_file(target.metadata))
        require(type(data) is dict and type(data.get("schemaVersion")) is int and data["schemaVersion"] == 1,
                "wrong Fabric metadata schema")
        require((data.get("id"), data.get("version"), data.get("environment")) == (mod_id, row["version"], "*"),
                "wrong Fabric mod id, embedded version or environment")
        deps = data.get("depends")
        require(type(deps) is dict, "missing Fabric depends table")
        expected = {"fabricloader": target.loader_range, "minecraft": target.minecraft,
                    "java": ">=17", "fabric-api": ">=0.92.12"}
        require(all(deps.get(k) == v for k, v in expected.items()), "wrong Fabric loader/Minecraft/Java/API range")
        return

    try:
        data = tomllib.loads(get_file(target.metadata).decode("utf-8"))
    except (UnicodeError, tomllib.TOMLDecodeError) as exc:
        raise GateError(f"invalid TOML: {exc}") from None
    require(data.get("modLoader") == "javafml" and
            _normal_range(data.get("loaderVersion")) == target.java_fml_range, "wrong JavaFML loader/range")
    mods = data.get("mods")
    require(type(mods) is list and len(mods) == 1 and type(mods[0]) is dict and mods[0].get("modId") == mod_id,
            "wrong/multiple native mod ids")
    native_version = mods[0].get("version")
    embedded_version = _main_manifest_version(get_file(MF_NAME)) if MF_NAME in names else None
    if native_version == "${file.jarVersion}":
        require(target.loader == "forge" and embedded_version == row["version"],
                "wrong/missing manifest Implementation-Version for Forge placeholder")
    else:
        require(native_version == row["version"] and embedded_version in (None, row["version"]),
                "wrong embedded TOML/manifest version")
    dep_table = data.get("dependencies")
    require(type(dep_table) is dict and type(dep_table.get(mod_id)) is list, "missing native dependency table")
    deps = {}
    for entry in dep_table[mod_id]:
        require(type(entry) is dict and isinstance(entry.get("modId"), str), "invalid native dependency")
        name = entry["modId"]
        require(name not in deps, f"duplicate native dependency: {name}")
        deps[name] = entry
    _dependency(deps, "minecraft", target.loader, target.minecraft_range)
    native_range = "[47.0,48)" if target.loader == "forge" and row["project"] != "qshop" else target.loader_range
    _dependency(deps, target.loader, target.loader, native_range)
    if row["project"] in ADDON_CORE_RANGES:
        _dependency(deps, "qshop", target.loader, ADDON_CORE_RANGES[row["project"]])


def validate_jar(raw: bytes, row: dict) -> None:
    target = TARGETS[row["target"]]
    try:
        with ZipFile(BytesIO(raw)) as archive:
            names = set()
            names_folded = set()
            expanded = 0
            classes = 0
            entries = archive.infolist()
            require(1 <= len(entries) <= 10000, "invalid number of JAR members")
            for info in entries:
                name = info.orig_filename
                parts = name.rstrip("/").split("/")
                require(name == info.filename and not any(ord(c) < 32 or ord(c) == 127 for c in name) and
                        "\\" not in name and ":" not in name and
                        all(p not in ("", ".", "..") for p in parts) and not name.endswith("//"),
                        f"unsafe JAR member path: {name!r}")
                folded = name.rstrip("/").casefold()
                require(folded not in names_folded, f"duplicate JAR member: {name!r}")
                names_folded.add(folded)
                names.add(name)
                kind = stat.S_IFMT(info.external_attr >> 16) if info.create_system == 3 else 0
                require(kind in (0, stat.S_IFDIR if info.is_dir() else stat.S_IFREG),
                        f"unsafe JAR member type: {name!r}")
                require(not (info.flag_bits & 1) and 0 <= info.file_size <= MEMBER_LIMIT, f"invalid JAR member: {name!r}")
                expanded += info.file_size
                require(expanded <= TOTAL_EXPANDED_LIMIT, "oversize expanded JAR")
                if name.endswith(".class"):
                    with archive.open(info) as stream:
                        header = stream.read(8)
                    require(len(header) == 8 and header[:4] == b"\xca\xfe\xba\xbe" and
                            int.from_bytes(header[6:8], "big") == target.java_major,
                            f"wrong JVM classfile version: {name!r} (need {target.java_major})")
                    classes += 1
            require(classes > 0, "JAR contains no Java classes")
            _native(archive, row, target, PROJECTS[row["project"]], names)
            require(archive.testzip() is None, "bad JAR member checksum")
    except (BadZipFile, EOFError, RuntimeError, NotImplementedError, ZlibError) as exc:
        raise GateError(f"invalid JAR ZIP: {exc}") from None

def _sha(raw: bytes) -> str:
    return sha256(raw).hexdigest()


def approval_body(path: Path, expected_sha: str) -> tuple[str, dict[tuple[str, str], dict]]:
    pin = hash_pin(expected_sha, HEX64, "approved manifest sha256")
    raw = read_file(path, MANIFEST_LIMIT)
    actual = _sha(raw)
    require(compare_digest(actual, pin), "approved manifest sha256 mismatch")
    return actual, validate_manifest(decode_json(raw))


def verify_lock(manifest: Path, expected_sha: str, artifact_dir: Path,
                project: str | None = None, target: str | None = None) -> tuple[dict, list[Path]]:
    require((project is None) == (target is None), "choose both --project and --target, or neither")
    actual, rows = approval_body(manifest, expected_sha)
    base = artifact_dir.resolve(strict=True)
    require(base.is_dir(), "--artifact-dir must be a directory")
    for row in rows.values():
        path = base / row["filename"]
        raw = read_file(path, JAR_LIMIT, row["size"])
        require(compare_digest(_sha(raw), row["sha256"]), f"artifact sha256 mismatch: {path.name}")
        validate_jar(raw, row)
    result = {"ok": True, "manifest_sha256": actual, "verified_count": len(rows)}
    if project is not None:
        selected = rows.get((project, target))
        require(selected is not None, "selected target not present in approved manifest")
        result.update(selected=selected, artifact_path=str(base / selected["filename"]))
    return result, [manifest] + [base / row["filename"] for row in rows.values()]


def _describe_row(project: str, target: str, source_sha: str, jar: Path,
                  core: dict | None = None) -> dict:
    prefix = artifact_prefix(project, target)
    require(jar.name.startswith(prefix) and jar.name.endswith(".jar"), "bad production JAR basename")
    version = jar.name[len(prefix):-4]
    raw = read_file(jar, JAR_LIMIT)
    row = {"project": project, "target": target, "version": version, "source_sha": source_sha,
           "filename": jar.name, "size": len(raw), "sha256": _sha(raw)}
    if core is not None:
        row["core"] = core
    validate_row(row)
    validate_jar(raw, row)
    return row


def describe(project: str, target: str, source_sha: str, jar: Path,
             core_source_sha: str | None, core_jar: Path | None) -> dict:
    paired = project != "qshop"
    require(paired == bool(core_source_sha) == bool(core_jar),
            "add-ons require both --core-source-sha and --core-jar; core-only takes neither")
    core = _describe_row("qshop", target, core_source_sha, core_jar) if paired else None
    row = _describe_row(project, target, source_sha, jar, core)
    body = {"schema_version": 1, "artifacts": [row] if not paired else [core, row]}
    validate_manifest(body)
    return body


def merge_proposals(candidates: list[Path]) -> dict:
    rows = {}
    for candidate in candidates:
        data = read_file(candidate, MANIFEST_LIMIT)
        for key, row in validate_manifest(decode_json(data)).items():
            if key in rows:
                require(rows[key] == row, f"conflicting candidate artifact for {key[0]} / {key[1]}")
            rows[key] = row
    body = {"schema_version": 1, "artifacts": [row for key, row in sorted(rows.items())]}
    validate_manifest(body)
    return body


def github_output(result: dict, input_paths: list[Path]) -> None:
    require("selected" in result, "--github-output requires an explicit project/target selection")
    name = os.environ.get("GITHUB_OUTPUT")
    require(name, "--github-output requires GITHUB_OUTPUT")
    path = Path(name)
    original = regular_path(path)
    require(not any(os.path.samestat(original, regular_path(p)) for p in input_paths),
            "GITHUB_OUTPUT aliases a verified input")
    selected = result["selected"]
    values = {"artifact_path": result["artifact_path"], "artifact_sha256": selected["sha256"],
              "artifact_version": selected["version"], "artifact_source_sha": selected["source_sha"],
              "manifest_sha256": result["manifest_sha256"]}
    require(all(not any(ord(c) < 32 or ord(c) == 127 for c in value) for value in values.values()),
            "unsafe control character in GitHub output value")
    flags = os.O_WRONLY | os.O_APPEND | getattr(os, "O_BINARY", 0) | getattr(os, "O_NOFOLLOW", 0)
    with os.fdopen(os.open(path, flags), "ab") as stream:
        require(os.path.samestat(original, os.fstat(stream.fileno())), "GITHUB_OUTPUT changed")
        stream.write("".join(f"{key}={value}\n" for key, value in values.items()).encode("utf-8"))


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest="command", required=True)
    proposal = sub.add_parser("describe", help="Print a candidate core-only or paired lock; not approval")
    proposal.add_argument("--project", choices=PROJECTS, required=True)
    proposal.add_argument("--target", choices=TARGETS, required=True)
    proposal.add_argument("--source-sha", required=True)
    proposal.add_argument("--jar", type=Path, required=True)
    proposal.add_argument("--core-source-sha")
    proposal.add_argument("--core-jar", type=Path)
    merge = sub.add_parser("merge", help="Combine candidate locks with exactly matching shared rows; not approval")
    merge.add_argument("candidates", nargs="+", type=Path)
    gated = sub.add_parser("verify", help="Verify approved bytes and all rows without build or network")
    gated.add_argument("--manifest", type=Path, required=True)
    gated.add_argument("--expected-manifest-sha256", required=True)
    gated.add_argument("--artifact-dir", type=Path, required=True)
    gated.add_argument("--project", choices=PROJECTS)
    gated.add_argument("--target", choices=TARGETS)
    gated.add_argument("--github-output", action="store_true")
    args = parser.parse_args(argv)
    try:
        if args.command == "describe":
            result = describe(args.project, args.target, args.source_sha, args.jar, args.core_source_sha, args.core_jar)
        elif args.command == "merge":
            result = merge_proposals(args.candidates)
        else:
            result, input_paths = verify_lock(args.manifest, args.expected_manifest_sha256, args.artifact_dir,
                                              args.project, args.target)
            if args.github_output:
                github_output(result, input_paths)
        sys.stdout.write(render_json(result))
        return 0
    except (GateError, OSError, UnicodeError) as exc:
        sys.stderr.write(render_json({"ok": False, "error": str(exc)}))
        return 2


if __name__ == "__main__":
    sys.exit(main())
