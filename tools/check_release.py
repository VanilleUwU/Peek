#!/usr/bin/env python3
"""Check a proposed direct APK update without installing, signing or publishing it."""
import argparse
import re
import subprocess
import sys
from pathlib import Path

PACKAGE = "com.vanilletee.peek"


def read_apk(apk, tools):
    def run(tool, *args):
        path = str(tools / tool) if tools else tool
        result = subprocess.run([path, *args, str(apk.resolve())], capture_output=True, text=True)
        if result.returncode:
            raise ValueError(f"{apk.name}: {tool} failed ({result.returncode})")
        return result.stdout

    verified = run("apksigner", "verify", "--print-certs")
    certs = set(re.findall(r"^Signer #\d+ certificate SHA-256 digest: ([0-9a-fA-F]{64})$", verified, re.M))
    if not certs:
        raise ValueError(f"{apk.name}: no verified signer fingerprint")
    subjects = re.findall(r"^Signer #\d+ certificate DN: (.*)$", verified, re.M)
    if len(subjects) != len(certs):
        raise ValueError(f"{apk.name}: incomplete signer details")
    debug_signer = any(re.search(r"(?:^|,\s*)CN=Android Debug(?:,|$)", dn, re.I) for dn in subjects)
    info = run("aapt", "dump", "badging")
    header = re.search(r"^package: (.*)$", info, re.M)
    fields = dict(re.findall(r"(\w+)='([^']*)'", header.group(1))) if header else {}
    if not fields.get("versionCode", "").isdigit() or not fields.get("name"):
        raise ValueError(f"{apk.name}: missing package name or numeric version code")
    return (fields["name"], int(fields["versionCode"]), {v.lower() for v in certs},
            "application-debuggable" in info.splitlines(), debug_signer)


def check(previous, candidate):
    old_package, old_version, old_certs, _, _ = previous
    package, version, certs, debuggable, debug_signer = candidate
    problems = []
    if old_package != PACKAGE or package != PACKAGE:
        problems.append(f"both APKs must use {PACKAGE}")
    if version <= old_version:
        problems.append(f"candidate versionCode {version} must exceed {old_version}")
    if debuggable:
        problems.append("candidate is debuggable")
    if debug_signer:
        problems.append("candidate uses an Android Debug certificate subject")
    if certs != old_certs:
        problems.append("signing certificates differ; a rotation or migration needs separate review")
    return problems


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("previous", type=Path, help="trusted, previously distributed APK")
    parser.add_argument("candidate", type=Path, help="signed release candidate APK")
    parser.add_argument("--build-tools", type=Path, help="Android SDK build-tools directory (default: PATH)")
    args = parser.parse_args()
    try:
        problems = check(read_apk(args.previous, args.build_tools), read_apk(args.candidate, args.build_tools))
    except (OSError, ValueError) as error:
        print(f"Cannot verify update: {error}", file=sys.stderr)
        return 2
    if problems:
        print("\n".join(f"FAIL: {p}" for p in problems), file=sys.stderr)
        return 1
    print("PASS: verified signatures, unchanged signer set and package, higher versionCode, non-debuggable.")
    print("This is an artifact check, not an installation or functional smoke test.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
