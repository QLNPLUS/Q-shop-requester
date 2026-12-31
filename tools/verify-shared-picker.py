"""Check shared picker ownership and EMI's optional UI boundary (no game required)."""
from pathlib import Path
import os
import shutil
import subprocess
import tempfile


ROOT = Path(__file__).resolve().parents[1]
SOURCES = ROOT / "common/src/main/java/com/qshop/requester"
CLASSES = ("RequesterQShopBridge", "client/RequesterEmiCompat", "client/RequesterPickerClient")


def main():
    for name in CLASSES:
        path = Path(name + ".java")
        if not (SOURCES / path).is_file():
            raise SystemExit(f"Missing shared source: {path}")
        # Only check committed source roots, not derived Gradle build directories.
        roots = (ROOT / "platforms").glob("*/src/main/java/com/qshop/requester")
        if any((root / path).exists() for root in roots):
            raise SystemExit(f"Platform copy shadows the shared source: {path}")
    java_home = os.environ.get("JAVA_HOME")
    java = str(Path(java_home, "bin", "java")) if java_home else shutil.which("java")
    javac = str(Path(java_home, "bin", "javac")) if java_home else shutil.which("javac")
    if not (java and javac):
        raise SystemExit("JDK >= 17 required")
    with tempfile.TemporaryDirectory() as scratch:
        tmp = Path(scratch)
        emi = tmp / "EmiConfig.java"
        emi.write_text("package dev.emi.emi.config; public class EmiConfig { public static boolean enabled; }", encoding="utf-8")
        fixture = tmp / "PickerEmiCheck.java"
        fixture.write_text("""
package com.qshop.requester.client;
public class PickerEmiCheck {
    private static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    public static void main(String[] args) throws Exception {
        if (args.length == 0) {
            RequesterEmiCompat.setSettingsScreen(true);
            RequesterEmiCompat.setSettingsScreen(false);
            return;
        }
        var enabled = Class.forName("dev.emi.emi.config.EmiConfig").getField("enabled");
        for (boolean initial : new boolean[]{true, false}) {
            enabled.setBoolean(null, initial);
            RequesterEmiCompat.setSettingsScreen(true);
            RequesterEmiCompat.setSettingsScreen(true);
            check(!enabled.getBoolean(null));
            RequesterEmiCompat.setSettingsScreen(false);
            check(enabled.getBoolean(null) == initial);
            RequesterEmiCompat.setSettingsScreen(false);
            check(enabled.getBoolean(null) == initial);
        }
    }
}
""", encoding="utf-8")
        for folder in ("client", "emi"):
            (tmp / folder).mkdir()
        subprocess.run([javac, "--release", "17", "-d", tmp / "client",
                        SOURCES / "client/RequesterEmiCompat.java", fixture], check=True)
        subprocess.run([javac, "--release", "17", "-d", tmp / "emi", emi], check=True)
        run = [java, "-cp"]
        check = "com.qshop.requester.client.PickerEmiCheck"
        subprocess.run([*run, tmp / "client", check], check=True)
        subprocess.run([*run, os.pathsep.join(map(str, (tmp / "client", tmp / "emi"))), check, "present"], check=True)
    print("One shared picker source per class; EMI absent and both initial enabled states passed.")


if __name__ == "__main__":
    main()
