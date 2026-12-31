"""Reproduce the phase-one receipt from captured approved inputs. Downloads and publishes nothing."""
import argparse
import csv
import json
from pathlib import Path
import re
import zipfile

from native_entry import discover, require, sha


def read(path):
    return json.loads(Path(path).read_text("utf-8-sig"))


def snapshot(manifest, files, receipts):
    m=read(manifest)
    index=read(files)
    selected=[r for r in receipts if r["mod"]==m["role"] and r["version"]==m["version"]]
    require(len(selected)==len(m["assets"])==len(discover()),"release receipt count mismatch")
    out={}
    for a in m["assets"]:
        file=a["jar"];target=a["loader"]+"-"+a["mcVersion"];p=Path(index[file])
        require(target not in out,"duplicate target "+target)
        matches=[r for r in selected if r["jar"]==file and r["minecraft"]==a["mcVersion"] and r["loader"]==a["loader"]]
        require(len(matches)==1,"missing/duplicate receipt for "+file)
        row=matches[0]
        require(p.is_file() and sha(p)==a["sha256"]==row["sha256"],"release bytes mismatch: "+file)
        require(row["sourceCommit"]==a["sourceCommit"]==m["sourceCommit"] and str(m["projectId"])==row["projectId"],"source/project mismatch")
        with zipfile.ZipFile(p) as z:
            levels={int.from_bytes(z.read(n)[6:8],"big")-44 for n in z.namelist()
                    if n.startswith("com/qshop/") and n.endswith(".class")}
            require(len(levels)==1 and z.testzip() is None,"bad release bytecode: "+file)
        out[target]=dict(file=file,sha256=a["sha256"],java=levels.pop(),cfFile=int(row["fileId"]))
    require(set(out)==set(discover()),"release inventory differs from native wrappers")
    require(m["tag"]=="v"+m["version"] and re.fullmatch(r"[a-f0-9]{40}",m["sourceCommit"]),"bad source pin")
    return dict(tag=m["tag"],repository=m["repo"],commit=m["sourceCommit"],targets=dict(sorted(out.items())))


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--receipt-csv",type=Path,required=True)
    parser.add_argument("--release",type=Path,required=True,help="verified release manifest")
    parser.add_argument("--files",type=Path,required=True,help="JSON mapping production filenames to local exact release jars")
    parser.add_argument("--core-release",type=Path)
    parser.add_argument("--core-files",type=Path)
    a=parser.parse_args()
    with a.receipt_csv.open(encoding="utf-8-sig",newline="") as f:receipts=list(csv.DictReader(f))
    role=read(a.release)["role"]
    require(role in ("core","requester","sellbox"),"unknown product")
    result=dict(schema=1,product=role,baseline=snapshot(a.release,a.files,receipts))
    if role!="core":
        require(a.core_release and a.core_files and read(a.core_release)["role"]=="core","add-on requires matching Core receipts")
        result["core"]=snapshot(a.core_release,a.core_files,receipts)
    print(json.dumps(result,indent=2))


if __name__=="__main__":main()
