#!/usr/bin/env python3
"""QShop-family multi-version build entry. Select an existing Stonecutter node; never publish."""
import argparse
import json
import os
from pathlib import Path
import subprocess
import sys
import zipfile

ROOT = Path(__file__).resolve().parent
MV = ROOT / "multiversion"
sys.path.insert(0, str(MV))
import native_entry as native  # authoritative discovery + original direct-wrapper adapter


def properties(lock, node, args):
    route = native.route(node, lock)  # rejects typos, unsupported targets and task injection
    result = {"entryPython": sys.executable}
    def pin(explicit, product, identity, flag):
        file = explicit
        if file is None and args.artifacts is not None:
            file = args.artifacts / product / identity["file"]
        return str(native.checked_file(file, identity, flag))
    if args.action != "plan":
        if route["core"]:
            result["entryCore"] = pin(args.core, "core", route["core"], "matching Core JAR")
        else:
            native.require(args.core is None, "Core does not consume --core")
        if args.action == "verify":
            result["entryReference"] = pin(args.reference, lock["product"], route["baseline"], "reference JAR")
        elif args.reference is not None:
            raise ValueError("--reference requires verify; build does not freeze development output")
        for key, name in (("entryJdk","jdk"), ("entryJade","jade"), ("entryMavenMirror","maven_mirror")):
            value = getattr(args, name)
            if value is not None:
                result[key] = str(value.resolve(strict=True))
        if args.offline:
            result["entryOffline"] = "true"
    return result


def outer_java():
    raw = os.environ.get("JAVA25_HOME") or os.environ.get("JAVA_HOME")
    native.require(bool(raw), "set JAVA25_HOME (Stonecutter JDK 25); select native JDK separately")
    j = Path(raw).resolve(strict=True)
    version = native.props(j / "release").get("JAVA_VERSION","").strip('"').split(".")[0]
    native.require(version == "25", "outer Stonecutter wrapper requires JDK 25; set JAVA25_HOME")
    return j


def command(node, action, props, jdk, offline):
    native.require(node in native.discover(), "unknown native target: "+node)
    task = {"plan":"nativePlan", "build":"nativeCheckBuild", "verify":"nativeCheckBuild"}[action]
    wrapper = [str(MV / "gradlew.bat")] if os.name == "nt" else ["bash", str(MV / "gradlew")]
    return [*wrapper, "--console=plain", "--max-workers=2", "-Dorg.gradle.java.home="+str(jdk),
            *(["--offline"] if offline else []), ":"+node+":"+task,
            *["-P"+key+"="+value for key,value in sorted(props.items())]]


def main():
    cli = argparse.ArgumentParser(description=__doc__)
    subs = cli.add_subparsers(dest="action", required=True)
    subs.add_parser("list", help="emit the existing loader/MC targets as JSON")
    for action in ("plan","build","verify"):
        p = subs.add_parser(action)
        p.add_argument("target", help="one exact loader-MC target; see list")
        p.add_argument("--offline", action="store_true", help="apply to outer and native Gradle")
        for flag in ("artifacts","core","reference","jdk","jade","maven-mirror"):
            p.add_argument("--"+flag, type=Path)
    args = cli.parse_args()
    lock = native.read_lock()
    if args.action == "list":
        print(json.dumps(native.discover()))
        return
    props = properties(lock, args.target, args)
    j = outer_java()
    env = dict(os.environ, JAVA_HOME=str(j), PATH=str(j/"bin")+os.pathsep+os.environ.get("PATH",""))
    # Native JDK choice is independent from the outer runtime (including JAVA_HOME fallback).
    if args.action != "plan" and "entryJdk" not in props:
        major = str(lock["baseline"]["targets"][args.target]["java"])
        home = os.environ.get("JAVA"+major+"_HOME") or os.environ.get("JAVA_HOME")
        native.require(bool(home), "set JAVA"+major+"_HOME or --jdk for "+args.target)
        props["entryJdk"] = str(Path(home).resolve(strict=True))
    subprocess.run(command(args.target, args.action, props, j, args.offline), cwd=MV, env=env, check=True)
    if args.action == "verify":
        reference = Path(props["entryReference"])
        candidate = native.PLATFORMS / args.target / "build/libs" / lock["baseline"]["targets"][args.target]["file"]
        # The native node already compared every class/resource entry against this exact reference.
        # The independently pinned name is used even if --reference points to a renamed copy.
        with zipfile.ZipFile(candidate) as z:
            entries = [e.filename for e in z.infolist() if not e.is_dir()]
        print("QSHOP_CONTROLLER_VERIFIED="+json.dumps(dict(product=lock["product"], target=args.target,
              sha256=native.sha(candidate), referenceSHA256=native.sha(reference),
              pairedCoreSHA256=lock.get("core",{}).get("targets",{}).get(args.target,{}).get("sha256"),
              entries=len(entries), classes=sum(e.endswith(".class") for e in entries)), sort_keys=True))


if __name__ == "__main__":
    try:
        main()
    except (ValueError, OSError, KeyError, subprocess.CalledProcessError, zipfile.BadZipFile) as error:
        sys.exit("build_mod: "+str(error))
