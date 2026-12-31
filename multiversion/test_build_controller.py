"""Controller forwarding and failure gates, independent of Gradle's own route/payload tests."""
import argparse
import json
import os
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import build_mod as b


class Controller(unittest.TestCase):
    def setUp(self):
        self.lock = b.native.read_lock()
        self.args = argparse.Namespace(action="plan", artifacts=None, core=None, reference=None, jdk=None,
                                       jade=None, maven_mirror=None, offline=False)

    def test_exact_gradle_selector_not_a_reconstructed_source_route(self):
        for t in b.native.discover():
            args = b.command(t, "verify", {"entryCore":"a b.jar"}, Path("outer jdk"), True)
            self.assertIn(":"+t+":nativeCheckBuild",args)
            self.assertEqual(1, sum("nativeCheckBuild" in x for x in args))
            self.assertIn("-PentryCore=a b.jar",args)
            self.assertIn("--offline",args)
        for name in ("all","clean","fabric-1.21.1:publish","forge-1.21.1"):
            with self.assertRaises(ValueError):
                b.command(name,"build",{},Path("."),False)

    def test_list_is_same_authority_used_by_shipped_native_entry(self):
        cmd = [sys.executable,str(b.ROOT/"build_mod.py"),"list"]
        listed=json.loads(subprocess.check_output(cmd, cwd=b.ROOT.parent))
        self.assertEqual(listed,b.native.discover())
        self.assertEqual(len(listed),24)

    def test_missing_or_substituted_verification_inputs_fail_before_gradle(self):
        t=b.native.discover()[0]; self.args.action="verify"
        with tempfile.TemporaryDirectory() as temp:
            self.args.artifacts=Path(temp)
            with self.assertRaises((ValueError,OSError)):
                b.properties(self.lock,t,self.args)
            for which,product in (("baseline",self.lock["product"]),("core","core")):
                if which not in self.lock: continue
                p=Path(temp)/product/self.lock[which]["targets"][t]["file"]
                p.parent.mkdir(exist_ok=True)
                p.write_bytes(b"wrong-loader")
            with self.assertRaisesRegex(ValueError,"bytes do not match"):
                b.properties(self.lock,t,self.args)

    def test_outer_jdk_does_not_choose_native_jdk(self):
        with tempfile.TemporaryDirectory() as temp, patch.dict(os.environ,{"JAVA25_HOME":temp}):
            r=Path(temp)/"release"; r.write_text('JAVA_VERSION="21.0.9"')
            with self.assertRaisesRegex(ValueError,"JDK 25"): b.outer_java()
            r.write_text('JAVA_VERSION="25.0.1"')
            self.assertEqual(b.outer_java(),Path(temp).resolve())
        self.assertEqual(self.lock["baseline"]["targets"]["forge-1.20.1"]["java"],17)
