"""Independent shadow check against the unmodified native Gradle wrappers plus failure tests."""
import hashlib
import json
from pathlib import Path
import re
import subprocess
import tempfile
import unittest
from unittest import mock
import zipfile

import native_entry as e


class Shadow(unittest.TestCase):
    def setUp(self):
        self.lock=e.read_lock()

    def test_native_authority_and_release(self):
        # Independent inventory: start from actual wrapper distributions, not the selector.
        expected={p.parents[2].name for p in e.PLATFORMS.glob("*/gradle/wrapper/gradle-wrapper.properties")}
        actual=e.discover()
        self.assertEqual(expected,set(actual))
        self.assertEqual(24,len(actual))
        count=0
        for t in actual:
            base=e.PLATFORMS/t
            r=e.route(t,self.lock)
            wrapper=e.ROOT/r["nativeWrapper"]
            self.assertEqual(base,wrapper.parent)
            self.assertEqual(base/"build.gradle",e.ROOT/r["nativeEntry"])
            inc=re.findall(r"(?m)^\s*apply from:\s*'(../(?:shared|native)-[^']+)'",(base/"build.gradle").read_text("utf-8-sig"))
            if not inc:count+=1
            self.assertEqual((base/inc[0] if inc else base/"build.gradle").resolve(),e.ROOT/r["sourceRoute"])
            self.assertEqual("derived" if inc else "native",r["type"])
            self.assertEqual((base/"gradle/wrapper/gradle-wrapper.properties").read_text("utf-8-sig").split("distributionUrl=")[1].splitlines()[0].replace("\\:",":"),r["wrapperUrl"])
            # This explicitly checks the frozen Java 17/21/25 release classes against
            # the independently known native MC ABI, not a single JDK for all 24.
            mc=t.partition("-")[2]
            self.assertEqual(r["java"],17 if mc=="1.20.1" else 21 if mc.startswith("1.") else 25)
            if r["core"]:
                self.assertEqual(self.lock["core"]["targets"][t],r["core"])
                self.assertNotEqual(r["core"]["sha256"],r["baseline"]["sha256"])
                self.assertEqual(r["java"],r["core"]["java"])
        self.assertEqual(6,count)

    def test_unknown_and_traversal(self):
        for t in ("fabric-9.9.9","../forge-1.20.1","fabric-1.20.1:publish",""):
            with self.assertRaises(ValueError):e.route(t,self.lock)

    def test_wrong_and_missing_core_or_reference(self):
        with tempfile.TemporaryDirectory() as td:
            p=Path(td)/"renamed.jar";p.write_bytes(b"another MC or loader, renamed")
            pin=self.lock["baseline"]["targets"]["fabric-1.20.1"]
            for val in (None,p):
                with self.assertRaises(ValueError):e.checked_file(val,pin,"selected artifact")
            self.assertEqual(p.resolve(),e.checked_file(p,{"file":p.name,"sha256":hashlib.sha256(p.read_bytes()).hexdigest()},"test"))

    def test_inventory_mismatch_fails_closed(self):
        with mock.patch.object(e,"discover",return_value=["fabric-1.20.1"]):
            with self.assertRaises(ValueError):e.read_lock()

    def test_real_class_or_metadata_drift_is_never_normalised(self):
        with tempfile.TemporaryDirectory() as td:
            a,b=(Path(td)/x for x in ("a.jar","b.jar"))
            for k in ("com/qshop/Demo.class","fabric.mod.json","META-INF/MANIFEST.MF"):
                for p,body in ((a,b"good"),(b,b"different")):
                    with zipfile.ZipFile(p,"w") as z:z.writestr(k,body)
                with self.assertRaises(ValueError):e.check_payload(a,b,"forge-1.20.1")

    def test_no_native_sources_or_workflows_changed_since_release(self):
        # Phase-one snapshot only. Do not retain as a gate once development changes native inputs.
        # Run explicitly when the release reference is present (e.g. full-history PR CI).
        import os
        if os.environ.get("CHECK_PHASE1_BASELINE")!="1":
            self.skipTest("set CHECK_PHASE1_BASELINE=1 for the one-time release audit")
        rev=self.lock["baseline"]["commit"]
        code=subprocess.run(["git","diff","--quiet",rev,"--","platforms","common","src","gradle","multiversion/src",
                             ":(glob).github/workflows/*publish*","build.gradle","settings.gradle"],cwd=e.ROOT)
        self.assertEqual(0,code.returncode)


if __name__=="__main__":unittest.main()
