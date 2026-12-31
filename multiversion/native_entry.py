"""Shadow entry for one native target. No network downloads, release or source generation of its own."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import zipfile

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent
PLATFORMS = ROOT / "platforms"
LOCK = HERE / "release-inputs.lock.json"
TARGET = re.compile(r"(fabric|forge|neoforge)-([0-9]+(?:\.[0-9]+)+)")
APPLY = re.compile(r"""apply\s+from\s*:\s*['"]([^'"\n]+\.gradle)['"]""")
ENTRY = re.compile(r"""(?m)^\s*apply\s+from\s*:\s*['"](\.\./[^./][^/]+/[^/'"]+\.gradle)['"]""")


def require(ok, message):
    if not ok:
        raise ValueError(message)


def sha(path):
    with path.open("rb") as f:
        return hashlib.file_digest(f, "sha256").hexdigest()


def props(path):
    return dict(line.split("=", 1) for raw in path.read_text("utf-8-sig").splitlines()
                if (line := raw.strip()) and not line.startswith(("#", "!")) and "=" in line)


def discover():
    # A missing wrapper/script must fail against the released inventory rather than hide a node.
    return sorted(p.name for p in PLATFORMS.iterdir() if p.is_dir() and TARGET.fullmatch(p.name))


def read_lock():
    lock = json.loads(LOCK.read_text("utf8"))
    require(lock["schema"] == 1 and lock["product"] in {"core","requester","sellbox"}, "unknown schema or product")
    for section in ("baseline",) if lock["product"] == "core" else ("baseline","core"):
        s = lock[section]
        require(re.fullmatch(r"[a-f0-9]{40}", s["commit"]), "invalid source pin")
        require(set(s["targets"]) == set(discover()), section + " differs from native target inventory")
        for key, artifact in s["targets"].items():
            file = artifact["file"]
            require(Path(file).name == file and key in file and file.endswith("-"+s["tag"].removeprefix("v")+".jar"), "wrong artifact for "+key)
            require(re.fullmatch(r"[a-f0-9]{64}", artifact["sha256"]), "invalid digest for "+key)
            require(artifact["java"] in (17,21,25), "unknown native bytecode level for "+key)
    return lock


def route(node, lock):
    require(node in discover(), "unknown native target: "+node)
    loader, mc = TARGET.fullmatch(node).groups()
    base = PLATFORMS / node
    for f in ("gradlew","gradlew.bat","build.gradle","gradle.properties","gradle/wrapper/gradle-wrapper.jar"):
        require((base/f).is_file(), node+" missing "+f)
    pr = props(base/"gradle.properties")
    build = (base/"build.gradle").read_text("utf-8-sig")
    direct = ENTRY.findall(build)
    require(len(direct) <= 1, "ambiguous native entry "+node)
    actual = pr.get("minecraft_version")
    if loader == "forge":
        coord = re.search(r"net\.minecraftforge:forge:([0-9.]+)-([0-9.]+)",build)
        require(coord is not None, "missing Forge dependency for "+node)
        actual,loader_ver = coord.groups()
    elif loader == "neoforge":
        hard = re.search(r"""(?m)^\s*version\s*=\s*['"]([0-9]+\.[0-9]+\.[0-9.]+)['"]""",build)
        loader_ver = pr.get("neo_version") or (hard.group(1) if hard else None)
        if not actual and loader_ver:
            # Early native NeoForge projects specify only the loader, not a MC property.
            # Cross-check the shipped exact target using its Minecraft dependency below.
            actual = node.partition("-")[2]
            expected = mc.removeprefix("1.") if mc.startswith("1.") else mc
            require(loader_ver.startswith(expected+"."), "embedded NeoForge target disagrees: "+node)
    else:
        loader_ver = pr.get("loader_version")
    require(actual == mc and loader_ver and re.fullmatch(r"[0-9]+(?:\.[0-9]+)+(?:[-+][\w.-]+)?",loader_ver), "wrong MC or loader: "+node)
    wrapper = props(base/"gradle/wrapper/gradle-wrapper.properties")
    wrapper_url = wrapper["distributionUrl"].replace(r"\:",":")
    require(re.fullmatch(r"https://services\.gradle\.org/distributions/gradle-[0-9.]+-(?:bin|all)\.zip",wrapper_url), "unexpected wrapper: "+node)
    # This is the dispatch boundary, not a reimplementation of the native source transforms.
    # Preserve the exact build script and all local Gradle scripts it may execute.
    todo=[base/"build.gradle"]; scripts={}
    while todo:
        path=todo.pop().resolve()
        require(path.is_relative_to(ROOT) and path.is_file(), "native script is missing/outside checkout: "+str(path))
        key=path.relative_to(ROOT).as_posix()
        if key in scripts: continue
        data=path.read_text("utf-8-sig")
        scripts[key]=hashlib.sha256(data.replace("\r\n","\n").encode()).hexdigest()
        for inc in APPLY.findall(data):
            if "$" not in inc: todo.append(base/inc)
    pin=lock["baseline"]["targets"][node]
    result=dict(target=node,loader=loader,minecraft=mc,loaderVersion=loader_ver,
                type="derived" if direct else "native", nativeEntry=(base/"build.gradle").relative_to(ROOT).as_posix(),
                sourceRoute=(base/direct[0]).resolve().relative_to(ROOT).as_posix() if direct else (base/"build.gradle").relative_to(ROOT).as_posix(),
                nativeScripts=dict(sorted(scripts.items())), nativeWrapper=(base/"gradlew").relative_to(ROOT).as_posix(),wrapperUrl=wrapper_url,
                wrapperJarSha256=sha(base/"gradle/wrapper/gradle-wrapper.jar"), java=pin["java"],
                baseline=pin, core=None if "core" not in lock else lock["core"]["targets"][node])
    return result


def checked_file(p, pin, description):
    require(p is not None, "supply "+description)
    p=Path(p).resolve(strict=True)
    require(p.is_file() and sha(p)==pin["sha256"],description+": bytes do not match selected target "+pin["file"])
    return p


def check_payload(candidate, reference, node):
    """Compare every uncompressed entry, ignoring only the old native timestamp for direct Forge/Neo targets."""
    with zipfile.ZipFile(candidate) as a, zipfile.ZipFile(reference) as b:
        def entries(z):
            paths=[i.filename for i in z.infolist() if not i.is_dir()]
            require(len(paths)==len(set(paths)) and z.testzip() is None, "corrupt/duplicate ZIP entry")
            return set(paths)
        require(entries(a)==entries(b),"artifact entries changed for "+node)
        for k in sorted(entries(a)):
            av,bv=a.read(k),b.read(k)
            if av==bv: continue
            if k=="META-INF/MANIFEST.MF" and node in {"forge-1.20.1","neoforge-1.21.1","neoforge-26.1.2"}:
                pat=rb"(?m)^Implementation-Timestamp: \d{4}-\d\d-\d\dT\d\d:\d\d:\d\d[+-]\d{4}(?=\r?$)"
                a2,an=re.subn(pat,b"Implementation-Timestamp: <native>",av)
                b2,bn=re.subn(pat,b"Implementation-Timestamp: <native>",bv)
                if an==bn==1 and a2==b2: continue
            raise ValueError("payload differs: "+node+" "+k)


def make_command(r, lock, a):
    p=PLATFORMS/r["target"]
    j=Path(a.jdk or os.environ.get("JAVA"+str(r["java"])+"_HOME") or os.environ.get("JAVA_HOME") or "").resolve()
    release=j/"release"
    require(release.is_file() and props(release).get("JAVA_VERSION","").strip('"').split(".")[0]==str(r["java"]),
            "select JDK "+str(r["java"])+" for "+r["target"]+" using --jdk")
    wrapper=[str(p/"gradlew.bat")] if os.name=="nt" else ["bash",str(p/"gradlew")]
    cmd=[*wrapper, "--no-daemon","--max-workers=2","--console=plain",
         "-Dorg.gradle.java.home="+str(j)]
    if r["core"]:
        paired=checked_file(a.core,r["core"],"--core release JAR")
        if lock["product"]=="requester":
            cmd += ["-PqshopJar="+str(paired),"-PqshopJarSha256="+r["core"]["sha256"]]
        else:
            cmd += ["-Pqshop_jar="+str(paired),"-Pqshop_sha256="+r["core"]["sha256"],
                    "-Pqshop_version="+lock["core"]["tag"].removeprefix("v")]
    else:require(not a.core,"Core does not consume --core")
    if a.jade:
        jade=str(Path(a.jade).resolve(strict=True))
        cmd+=["-Pjade_jar="+jade]
        if lock["product"]=="requester":cmd+=["-PrequesterJadeJar="+jade]
    if a.maven_mirror:
        mirror=Path(a.maven_mirror).resolve(strict=True).as_posix()
        cmd+=["-PqshopJeiMaven="+mirror,"-PqshopJeiLocalRepo="+mirror]
    if a.offline:cmd+=["--offline"]
    cmd+=["--init-script",str(HERE/"inspect-native.init.gradle"),"-PentryExpectedJava="+str(r["java"])]
    work=[] if a.action=="inspect" else ["clean","check","build"]
    return p,j,cmd+work+["inspectSelectedNativeRoute"]


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    sub=parser.add_subparsers(dest="action",required=True)
    sub.add_parser("list")
    sub.add_parser("verify")
    for name in ("plan","build","inspect","verify-payload"):
        arg=sub.add_parser(name);arg.add_argument("target")
        if name in ("build","inspect"):
            for k in ("core","reference","jdk","jade","maven-mirror"):arg.add_argument("--"+k)
            arg.add_argument("--offline",action="store_true")
        if name=="verify-payload":
            arg.add_argument("candidate",type=Path);arg.add_argument("reference",type=Path)
    a=parser.parse_args();lock=read_lock();nodes=discover()
    if a.action=="list": print(json.dumps(nodes));return
    if a.action=="verify":
        rows=[route(t, lock) for t in nodes]
        print(json.dumps(rows,indent=2));return
    r=route(a.target,lock)
    if a.action=="plan":print(json.dumps(r,indent=2));return
    if a.action=="verify-payload":
        check_payload(a.candidate,checked_file(a.reference,r["baseline"],"reference"),a.target);return
    reference=checked_file(a.reference,r["baseline"],"--reference") if a.reference else None
    cwd,j,cmd=make_command(r,lock,a)
    env={**os.environ,"JAVA_HOME":str(j),"PATH":str(j/"bin")+os.pathsep+os.environ.get("PATH","")}
    subprocess.run(cmd,cwd=cwd,env=env,check=True)
    if reference and a.action=="build":
        check_payload(cwd/"build/libs"/r["baseline"]["file"],reference,a.target)


if __name__=="__main__":
    try: main()
    except (ValueError,OSError,KeyError,subprocess.CalledProcessError,zipfile.BadZipFile) as e:
        sys.exit("native entry: "+str(e))
