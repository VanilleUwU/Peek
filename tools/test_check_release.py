"""Offline release-checker branch tests; synthetic CLI output, not signed APKs."""
import contextlib
import io
import subprocess
import sys
import unittest
from unittest.mock import patch

import check_release as gate


def output(tool, version, cert="a", package=gate.PACKAGE, debug=False):
    if tool == "apksigner":
        return f"Signer #1 certificate DN: CN=Fixture\nSigner #1 certificate SHA-256 digest: {cert * 64}\n"
    return f"package: name='{package}' versionCode='{version}' versionName='example'\n" + (
        "application-debuggable\n" if debug else "")


class ReleaseCheck(unittest.TestCase):
    def invoke(self, *, candidate=None, bad_signature=False):
        def fake(args, **kwargs):
            tool = args[0]
            is_candidate = args[-1].endswith("candidate.apk")
            if is_candidate and bad_signature and tool == "apksigner":
                return subprocess.CompletedProcess(args, 1, "", "")
            opts = (candidate or {}) if is_candidate else {}
            return subprocess.CompletedProcess(args, 0, output(tool, 3 if is_candidate else 2, **opts), "")
        with patch.object(sys, "argv", ["check_release.py", "old.apk", "candidate.apk"]), \
                patch("subprocess.run", side_effect=fake), \
                contextlib.redirect_stderr(io.StringIO()), contextlib.redirect_stdout(io.StringIO()):
            return gate.main()

    def test_synthetic_valid_upgrade(self):
        self.assertEqual(self.invoke(), 0)

    def test_synthetic_invalid_signature(self):
        self.assertEqual(self.invoke(bad_signature=True), 2)

    def test_synthetic_wrong_package(self):
        self.assertEqual(self.invoke(candidate={"package": "example.wrong"}), 1)

    def test_synthetic_signer_change(self):
        self.assertEqual(self.invoke(candidate={"cert": "b"}), 1)

    def test_synthetic_debuggable(self):
        self.assertEqual(self.invoke(candidate={"debug": True}), 1)

    def test_same_version_and_debug_identity(self):
        old = (gate.PACKAGE, 2, {"fingerprint"}, False, False)
        new = (gate.PACKAGE, 2, {"fingerprint"}, False, True)
        self.assertEqual(len(gate.check(old, new)), 2)


if __name__ == "__main__":
    unittest.main()
