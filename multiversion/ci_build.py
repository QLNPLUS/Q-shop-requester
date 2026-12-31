"""Run a CI build via the same checkout-root controller used by developers. Never publish."""
import argparse
import os
from pathlib import Path
import subprocess
import sys

sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
import build_mod as b


def main():
    p=argparse.ArgumentParser()
    p.add_argument("target")
    p.add_argument("--verify",action="store_true")
    args=p.parse_args()
    lock=b.native.read_lock()
    selected=b.native.route(args.target,lock)
    dest=Path(os.environ["RUNNER_TEMP"])/"qshop-controller-inputs"
    # Public exact-version GitHub releases, matched against the recorded SHA before any native build.
    # No credentials are needed to publish; the workflow only receives contents: read.
    for side,prod in (("core","core"),("baseline",lock["product"])):
        if side not in lock or (side=="baseline" and not args.verify): continue
        release=lock[side]; pin=release["targets"][args.target]
        folder=dest/prod; folder.mkdir(parents=True,exist_ok=True)
        subprocess.run(["gh","release","download",release["tag"],"--repo",release["repository"],
                        "--pattern",pin["file"],"--dir",str(folder),"--clobber"],check=True)
        b.native.checked_file(folder/pin["file"],pin,"CI release input")
    env=dict(os.environ,JAVA25_HOME=os.environ["JAVA_HOME_25_X64"])
    jdk=os.environ["JAVA_HOME_"+str(selected["java"])+"_X64"]
    subprocess.run([sys.executable,str(b.ROOT/"build_mod.py"),"verify" if args.verify else "build",
                    args.target,"--jdk",jdk,"--artifacts",str(dest)],cwd=b.ROOT,env=env,check=True)


if __name__=="__main__":
    main()
