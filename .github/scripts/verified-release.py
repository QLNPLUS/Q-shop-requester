"""Fixed Shade1 RC-B CurseForge submission. Never rebuild or retry an ambiguous upload.
The release channel writes only the frozen manifest assets, in submit mode.
"""
from __future__ import annotations

import hashlib
import io
import json
import os
from pathlib import Path
import re
import secrets
import sys
import tomllib
from datetime import datetime, timezone
from urllib.error import HTTPError
from urllib.parse import urlencode, urlparse, quote
from urllib.request import Request, urlopen, build_opener, HTTPRedirectHandler
from zipfile import ZipFile

MANIFEST = Path(__file__).with_name("verified-release.json")
m = json.loads(MANIFEST.read_text(encoding="utf-8"))
CF_PUBLIC = "https://www.curseforge.com/api/v1/mods"
CF_AUTHOR = "https://minecraft.curseforge.com"
MAX_BODY = 12_000_000

class Stop(Exception):
    pass

def need(ok, msg):
    if not ok:
        raise Stop(msg)

def digest(data):
    return hashlib.sha256(data).hexdigest()

def utc():
    return datetime.now(timezone.utc).isoformat()

class NoRedirect(HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None

def send(url, *, method="GET", headers=None, data=None, label="request", limit=MAX_BODY, asset=False):
    h = {"Accept": "application/json", "User-Agent": "shade1-fixed-release/1", **(headers or {})}
    need(urlparse(url).scheme == "https", f"{label}: expected HTTPS")
    request = Request(url, data=data, headers=h, method=method)
    try:
        # Authenticated endpoints never redirect our credentials. Public assets can
        # redirect to GitHub's CDN, with no secret supplied.
        with (urlopen(request, timeout=65) if asset else build_opener(NoRedirect()).open(request, timeout=65)) as response:
            end = urlparse(response.geturl())
            need(end.scheme == "https" and (not asset or end.hostname in {"github.com","release-assets.githubusercontent.com","objects.githubusercontent.com","github-releases.githubusercontent.com"}), f"{label}: unexpected location")
            result = response.read(limit+1)
            need(len(result) <= limit, f"{label}: response too large")
            return result
    except HTTPError as e:
        # Do not emit authorization headers or arbitrary response bodies.
        raise Stop(f"{label}: HTTP {e.code}") from None
    except Stop:
        raise
    except Exception as e:
        raise Stop(f"{label}: {type(e).__name__}; reconcile before retry") from None

def gh(path, repo=None):
    token = os.environ.get("GH_READ_TOKEN","")
    need(token and "\n" not in token, "No GitHub read token")
    return json.loads(send(f"https://api.github.com/repos/{repo or m['repo']}{path}",
                      headers={"Authorization":f"Bearer {token}","X-GitHub-Api-Version":"2022-11-28"},label="GitHub read"))

def cf_public(path):
    return json.loads(send(f"{CF_PUBLIC}/{path}",label="CurseForge read"))

def cf_auth():
    t = os.environ.get("CF_UPLOAD_TOKEN", "")
    need(t and "\n" not in t and "\r" not in t, "No configured CurseForge upload token")
    return {"X-Api-Token":t}

def validate_bytes(row, b):
    need(len(b)==row["bytes"] and digest(b)==row["sha256"],f"{row['jar']}: frozen SHA/size mismatch")
    with ZipFile(io.BytesIO(b)) as z:
        need(z.testzip() is None and len(z.namelist())==len(set(z.namelist())),"Invalid or duplicate ZIP entry")
        if row["loader"]=="fabric":
            config=json.loads(z.read("fabric.mod.json")); ident=config["id"]; ver=config["version"]
            deps={k:config[k] for k in ["depends","recommends","suggests","breaks","conflicts"] if k in config}
            need(config["depends"]["minecraft"]==row["mcVersion"],"Wrong Minecraft target")
        else:
            filename="META-INF/mods.toml" if row["loader"]=="forge" else "META-INF/neoforge.mods.toml"
            config=tomllib.loads(z.read(filename).decode("utf-8"))
            manifest=z.read("META-INF/MANIFEST.MF").decode("utf-8").replace("\r\n ","").replace("\n ","")
            match=re.search(r"(?m)^Implementation-Version: ([^\r\n]+)",manifest)
            mods=config["mods"];need(len(mods)==1,"Invalid mod list")
            ident=mods[0]["modId"];ver=mods[0]["version"].replace("$"+"{file.jarVersion}",match[1] if match else "")
            deps=config["dependencies"][ident]
            need(any(x["modId"]=="minecraft" and x["versionRange"].lstrip("[(").startswith(row["mcVersion"]) for x in deps),"Wrong Minecraft range")
        need(ident==row["embeddedModId"] and ver==m["version"]==row["embeddedVersion"],"Incorrect embedded Mod or version")
        need(deps==row["embeddedDependencyMetadata"],"Embedded dependency mismatch")
        need(not any(a.startswith("dev/sightplane/ui/") or a.endswith(".jar") for a in z.namelist()),"Unexpected bundled dependency")
        need(row["loader"]+"-"+row["mcVersion"] in row["jar"],"Unexpected target")
    return True

ids={'fabric-api':('fabric-api',306612),'qshop':('q-shop',1654563),'sightplane_ui':('sightplane-ui-library',1911170),'bubble':('bubble-anyway',1687035),'jade':('jade',324717),'jei':('jei',238222),'cobbledollars':('cobbledollars',859232),'ftblibrary':('ftb-library-fabric',438495),'ftbteams':('ftb-teams-fabric',438497)}
def relations(row):
    loader=row['loader']; mc=row['mcVersion']; d=row['embeddedDependencyMetadata']
    mapping={**ids,'ftbquests':('ftb-quests-fabric',438496) if loader=='fabric' else ('ftb-quests-forge',289412),'kubejs':('kubejs-fabric',395864) if loader=='fabric' else ('kubejs',238086)}
    if loader=='fabric':
        mods={**{k:'requiredDependency' for k in d['depends']},**{k:'optionalDependency' for k in {**d.get('recommends',{}),**d.get('suggests',{})}}}
    else:
        mods={entry['modId']:('requiredDependency' if entry.get('mandatory') or entry.get('type')=='required' else 'optionalDependency') for entry in d}
    if (loader,mc) in {('forge','1.20.1'),('neoforge','1.21.1'),('neoforge','26.1.2'),('fabric','1.20.1'),('fabric','1.21.1')}:
        mods['bubble']='optionalDependency'
    ignore={'java','forge','neoforge','fabricloader','minecraft'}
    assert set(mods)-ignore <= set(mapping)
    return [{'slug':mapping[key][0],'projectID':mapping[key][1],'type':mods[key]} for key in sorted(set(mods)-ignore)]


def check_relation_ids():
    for row in m["assets"]:
        need(row["relations"]==relations(row),"Relation table mismatch")
        need(all(type(r["projectID"]) is int for r in row["relations"]),"Wrong projectID type")

def check_run():
    check_relation_ids()
    need(os.environ.get("GITHUB_REPOSITORY","").lower()==m["repo"].lower(),"Wrong repo")
    need(os.environ.get("GITHUB_REF")=="refs/heads/"+m["branch"],"Wrong branch")
    channel_check()
    need(os.environ.get("GITHUB_RUN_ATTEMPT")=="1","Re-runs prohibited")
    versions={"1.21.1","1.21.4","1.21.5","1.21.8","1.21.10","1.21.11","26.1.2","26.2","26.3","26.4","26.4.1"}
    targets={("forge","1.20.1"),("fabric","1.20.1")}|{(l,v) for l in ("fabric","neoforge") for v in versions}
    need(len(m["assets"])==24 and targets=={(r["loader"],r["mcVersion"]) for r in m["assets"]},"Wrong target matrix")
    need(re.fullmatch(r"[0-9]+\.[0-9]+\.[0-9]+",m["version"]) and m["tag"]=="v"+m["version"],"Invalid stable version")
    need(all(r["sourceCommit"]==m["sourceCommit"] and r["embeddedVersion"]==m["version"] and r["curseForgeProjectId"]==m["projectId"] for r in m["assets"]),"Manifest identity mismatch")

def artifacts():
    result=gh("/actions/artifacts?"+urlencode({"name":m["attemptMarker"],"per_page":100}))
    a=result.get("artifacts")
    need(type(a) is list and result.get("total_count")==len(a) and all(x["name"]==m["attemptMarker"] for x in a),"Unknown attempt ledger")
    return a

def no_attempt():
    need(not artifacts(),"A prior attempt exists. Reconcile on CurseForge, never retry automatically")

def exclusive_marker():
    run=os.environ["GITHUB_RUN_ID"]
    marker=os.environ.get("ATTEMPT_ID","")
    a=artifacts()
    need(marker.isdigit() and len(a)==1 and str(a[0]["id"])==marker and not a[0]["expired"] and str(a[0]["workflow_run"]["id"])==run,"No exclusive one-time attempt marker")

class IncompletePublicListing(Stop):
    pass

def page_need(ok,msg):
    if not ok:
        raise IncompletePublicListing(msg)

def public_pages_size(size):
    total=None
    seen=set()
    version=re.compile(r"(?<![\w.])"+re.escape(m["version"])+r"(?![\w.])",re.I)
    # Also check exact filename and display name, including when followed by .jar.
    keys={r["jar"].casefold() for r in m["assets"]}|{r["jar"][:-4].casefold() for r in m["assets"]}
    for index in range(100):
        q=urlencode({"pageIndex":index,"pageSize":size,"sort":"dateCreated","sortDescending":"true"})
        result=cf_public(f"{m['projectId']}/files?{q}")
        p=result["pagination"]
        rows=result["data"]
        n=p.get("totalCount")
        page_need(type(n) is int and n>0 and (total is None or total==n) and p.get("index")==index and p.get("pageSize")==size and len(rows)==min(size,n-len(seen)),"Incomplete public file listing")
        total=n
        for r in rows:
            need(r["projectId"]==m["projectId"] and type(r["id"]) is int,"Invalid CF public row")
            page_need(r["id"] not in seen,"Transient or tied duplicate at page boundary")
            seen.add(r["id"])
            names=[r["fileName"],r["displayName"]]
            need(all(type(x) is str and x for x in names),"Incomplete duplicate evidence")
            need(not any(x.casefold() in keys or version.search(x.removesuffix(".jar")) for x in names),f"Potential duplicate CurseForge ID {r['id']}")
        if len(seen)==total:
            print(f"Checked all {total} public files; none matching {m['version']}")
            return
    raise IncompletePublicListing("Public listing exceeds safety cap")

def public_pages():
    for size in (40,25,50):
        try:
            return public_pages_size(size)
        except IncompletePublicListing as e:
            print(f"Read-only listing incomplete at page size {size}: {e}; restarting")
    raise Stop("Failed to establish complete unique public file listing")

def fetch_frozen():
    tag=m["tag"]
    rel=gh("/releases/tags/"+quote(tag,safe=""))
    ref=gh("/git/ref/tags/"+quote(tag,safe=""))["object"]
    need(rel["tag_name"]==tag and rel["target_commitish"]==m["sourceCommit"] and not rel["prerelease"] and not rel["draft"],"Not exact stable release")
    need(ref["type"]=="commit" and ref["sha"]==m["sourceCommit"],"Release tag does not certify exact source SHA")
    assets={a["name"]:a for a in rel["assets"]}
    need(len(rel["assets"])==24 and set(assets)=={r["jar"] for r in m["assets"]},"Unexpected asset set")
    data={}
    for r in m["assets"]:
        a=assets[r["jar"]]
        url=f"https://github.com/{m['repo']}/releases/download/{tag}/{quote(r['jar'],safe='')}"
        need(a["state"]=="uploaded" and a["size"]==r["bytes"] and a["digest"]=="sha256:"+r["sha256"] and a["browser_download_url"]==url,"Public release asset metadata wrong")
        b=send(url,asset=True,limit=r["bytes"]+5,label="GitHub release asset")
        validate_bytes(r,b)
        data[r["jar"]]=b
        print(f"Verified asset {a['id']} {r['jar']} {r['sha256']}")
    return data

def verify_core():
    if m["role"]=="core":
        return
    rows=m.get("core_acceptance",[])
    need(len(rows)==24 and len({a["id"] for a in rows})==24,"Need both exact QShop CurseForge receipts before add-ons")
    run=m.get("core_successful_run")
    need(type(run) is int and run>0,"No verified QShop Action")
    info=gh("/actions/runs/"+str(run),"QLNPLUS/Q-shop")
    need(info["conclusion"]=="success" and info["status"]=="completed" and info["head_branch"]=="ops/cf-auto-release" and info["head_sha"]==m.get("core_workflow_sha"),"Core submission Action did not succeed")
    expected={a["jar"]:a for a in m["core_expected"]}
    need(set(expected)=={a["jar"] for a in rows},"Core receipt name mismatch")
    for row in rows:
        exp=expected[row["jar"]]
        need(type(row["id"]) is int and row["id"]>0 and row["projectId"]==1654563 and row["sha256"]==exp["sha256"] and row.get("state")=="accepted" and row["releaseType"]=="release" and row.get("sourceCommit")==exp["sourceCommit"],"Invalid core receipt")
        # Read authoritative file detail when visible. Normal moderation may
        # keep newly accepted files out of the public index.
        try:
            d=cf_public(f"1654563/files/{row['id']}")["data"]
        except Stop as e:
            if str(e)=="CurseForge read: HTTP 404":
                print(f"Core ID {row['id']} accepted by successful action, public detail pending")
                continue
            raise
        if d is None:
            print(f"Core ID {row['id']} accepted by successful action, public detail pending")
            continue
        need(d["id"]==row["id"] and d["projectId"]==1654563 and d["fileName"]==exp["jar"] and d["fileLength"]==exp["bytes"] and d["releaseType"]==1 and exp["mcVersion"] in d["gameVersions"] and {"forge":"Forge","neoforge":"NeoForge","fabric":"Fabric"}[exp["loader"]] in d["gameVersions"],"Core CF receipt detail mismatch")

def channel_check(ready=False):
    cert=json.loads(Path(".github/release-channel.json").read_text(encoding="utf-8"))
    need(cert.get("schema")==1 and cert.get("state") in ("staged","ready"),"Unknown channel state")
    need(cert.get("tested_manifest_sha256")==digest(MANIFEST.read_bytes()),"Release manifest does not match tested handoff")
    need(cert.get("verified_source")==m["sourceCommit"] and cert.get("verified_assets")=={a["jar"]:a["sha256"] for a in m["assets"]},"Mismatched test subject")
    need(cert.get("qa_passed") is True and re.fullmatch(r"[0-9a-f]{64}",cert.get("qa_index_sha256","")),"Missing exact test receipt")
    need(os.environ.get("GITHUB_ACTOR_ID")=="92414532" and os.environ.get("GITHUB_REF")=="refs/heads/ops/cf-auto-release","Untrusted release origin")
    need(os.environ.get("GITHUB_RUN_ATTEMPT")=="1" and os.environ.get("GITHUB_EVENT_NAME") in ("push","workflow_dispatch"),"Not an original release channel run")
    if ready: need(cert["state"]=="ready","Read-only staged candidate")
    return cert

def channel():
    c=channel_check()
    check_run()
    need(re.fullmatch(r"[a-zA-Z0-9_.-]{1,110}",m["attemptMarker"]) is not None,"Invalid attempt marker")
    no_attempt()
    fetch_frozen()
    public_pages()
    if c["state"]=="ready":
        verify_core()
    with open(os.environ["GITHUB_OUTPUT"],"a",encoding="utf-8") as f:
        print("ready="+str(c["state"]=="ready").lower(),file=f)
        print("marker="+m["attemptMarker"],file=f)
    print("Channel check: "+c["state"]+"; no upload performed by preflight.")

def game_versions():
    rows=json.loads(send(CF_AUTHOR+"/api/game/versions",headers=cf_auth(),label="CurseForge game-version registry"))
    expected={tag["id"]:tag for row in m["assets"] for tag in row["tags"]}
    live={t["id"]:{k:t[k] for k in ("id","name","gameVersionTypeID")} for t in rows if t["id"] in expected}
    need(len(live)==len(expected) and live==expected,"Live CurseForge Java version ID, label or type changed; no upload")
    for row in m["assets"]:
        keys=[row["mcVersion"],{"forge":"Forge","fabric":"Fabric","neoforge":"NeoForge"}[row["loader"]],"Client","Server"]
        need(keys==row["gameTagNames"]==[t["name"] for t in row["tags"]] and row["tags"][0]["gameVersionTypeID"] not in (1,615),"Incorrect declared Java game tags")

def meta(row):
    ret={"displayName":row["jar"][:-4],"releaseType":"release","changelogType":"markdown","changelog":row["changelog"],"gameVersions":[x["id"] for x in row["tags"]]}
    if row["relations"]:
        ret["relations"]={"projects":row["relations"]}
    return ret

def multipart(row,b):
    bnd="shade1-"+secrets.token_hex(20)
    meta_bytes=json.dumps(meta(row),ensure_ascii=False).encode()
    lead=(f"--{bnd}\r\nContent-Disposition: form-data; name=\"metadata\"\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n").encode()
    mid=(f"\r\n--{bnd}\r\nContent-Disposition: form-data; name=\"file\"; filename=\"{row['jar']}\"\r\nContent-Type: application/java-archive\r\n\r\n").encode()
    return lead+meta_bytes+mid+b+f"\r\n--{bnd}--\r\n".encode(),f"multipart/form-data; boundary={bnd}"

def preflight():
    check_run()
    no_attempt()
    verify_core()
    fetch_frozen()
    public_pages()
    print("Preflight complete: fixed exact 24 assets; no CF write attempted.")

def arm():
    check_run()
    channel_check(ready=True)
    verify_core()
    no_attempt()
    fetch_frozen()
    public_pages()

def submit():
    check_run()
    channel_check(ready=True)
    exclusive_marker()
    verify_core()
    data=fetch_frozen()
    public_pages()
    game_versions()
    out=Path(os.environ["RUNNER_TEMP"])/"shade1-receipts.jsonl"
    for row in m["assets"]:
        body,content_type=multipart(row,data[row["jar"]])
        rec={"state":"attempted","utc":utc(),"projectId":m["projectId"],"jar":row["jar"],"sha256":row["sha256"],"sourceCommit":row["sourceCommit"],"releaseType":"release","metadata":meta(row)}
        with out.open("a",encoding="utf-8") as f:
            f.write(json.dumps(rec)+"\n");f.flush();os.fsync(f.fileno())
        try:
            reply=json.loads(send(f"{CF_AUTHOR}/api/projects/{m['projectId']}/upload-file",
                                  method="POST",headers={**cf_auth(),"Content-Type":content_type},data=body,
                                  label="CurseForge upload",limit=128*1024))
            need(type(reply.get("id")) is int and reply["id"]>0,"No accepted file ID")
        except Exception as e:
            rec.update(state="unknown-or-rejected",error=str(e) if isinstance(e,Stop) else type(e).__name__)
            with out.open("a",encoding="utf-8") as f:f.write(json.dumps(rec)+"\n")
            raise Stop("Upload did not confirm acceptance; no retries; reconcile author dashboard") from None
        rec.update(state="accepted",id=reply["id"],utc=utc())
        with out.open("a",encoding="utf-8") as f:f.write(json.dumps(rec)+"\n");f.flush();os.fsync(f.fileno())
        print(json.dumps(rec),flush=True)
    print("Exactly 24 files accepted (not a claim of public moderation approval).")

if __name__=="__main__":
    try:
        {"channel":channel,"preflight":preflight,"verify-attempt-free":arm,"submit":submit}[sys.argv[1]]()
    except Stop as e:
        print(str(e),file=sys.stderr)
        sys.exit(2)
