"""Build an unsigned Soma beta without changing the normal :tool checkout."""
import argparse
import fcntl
import hashlib
import os
from pathlib import Path
import re
import shutil
import subprocess
import tempfile
import xml.etree.ElementTree as ET
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
SOMA = "com.sairansorosie.soma"
BETA = SOMA + ".beta"
LABEL = "Soma Beta"


def prepare(stage):
    # Copy just the inputs for the SDK's toolOnly build. No local.properties,
    # signing keys, emulator server, Git history or previous generated files.
    inputs = [
        "gradlew", "gradle", "gradle.properties", "settings.gradle.kts", "build.gradle.kts",
        "plugin", "lint-rules", "sdk/client", "sdk/ui", "sdk/shared",
        "tool/build.gradle.kts", "tool/lighttool.toml", "tool/src", "tool/schemas",
    ]
    paths = subprocess.check_output(
        ["git", "ls-files", "-z", "--cached", "--others", "--exclude-standard", "--", *inputs],
        cwd=ROOT,
    ).decode().split("\0")
    for name in filter(None, paths):
        source = ROOT / name
        if not source.exists():  # Unstaged deletion
            continue
        if source.is_symlink() or not source.is_file():
            raise ValueError(f"Expected a regular file: {name}")
        target = stage / name
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(source, target)

    metadata = stage / "tool/lighttool.toml"
    lines = metadata.read_text().splitlines()
    for old, new in [
        (f'id = "{SOMA}"', f'id = "{BETA}"'),
        ('label = "Soma"', f'label = "{LABEL}"'),
        ('serverPackage = "com.thelightphone.sdk.emulator"', 'serverPackage = "com.lightos"'),
    ]:
        if lines.count(old) != 1:
            raise ValueError(f"Review the beta configuration. Expected {old}")
        lines[lines.index(old)] = new
    metadata.write_text("\n".join(lines) + "\n")

    # Tool Manager has a separate title for its backup transfer roots.
    entry = stage / "tool/src/main/kotlin/com/sairansorosie/form/ToolEntryPoint.kt"
    text = entry.read_text()
    if text.count('title = "Soma"') != 1:
        raise ValueError("Review the Tool Manager title before building the beta")
    entry.write_text(text.replace('title = "Soma"', f'title = "{LABEL}"'))

    # Light derives the namespace from tool.id. Only generated Android symbols
    # move. The v1 backup format, Room classes and Kotlin packages stay stable.
    symbol = re.compile(r"\b" + re.escape(SOMA) + r"\.(BuildConfig|R)\b")
    for path in (stage / "tool/src").rglob("*.kt"):
        text = path.read_text()
        updated = symbol.sub(BETA + r".\1", text)
        if updated != text:
            path.write_text(updated)


def verify_badging(lines):
    server = "meta-data: name='com.thelightphone.sdk.LIGHT_SERVER_PACKAGE'"
    packages = [line for line in lines if line.startswith("package:")]
    if len(packages) != 1 or not packages[0].startswith(f"package: name='{BETA}' "):
        raise ValueError("Unexpected beta package ID")
    if [line for line in lines if line.startswith(server)] != [server + " value='com.lightos'"]:
        raise ValueError("Expected one Light SDK server targeting com.lightos")
    if f"application-label:'{LABEL}'" not in lines or "application-debuggable" in lines:
        raise ValueError("Expected a non-debuggable Soma Beta release")
    if [line for line in lines if line.startswith("native-code:")] != ["native-code: 'arm64-v8a'"]:
        raise ValueError("Expected ARM64 native code only")


def verify_contents(apk):
    with ZipFile(apk) as archive:
        names = archive.namelist()
        if len(set(names)) != len(names) or "classes.dex" not in names or archive.testzip():
            raise ValueError("Invalid APK contents")
        for name in names:
            if name.startswith("lib/") and name.endswith(".so"):
                with archive.open(name) as lib:
                    header = lib.read(20)
                # ELF64, little endian, EM_AARCH64.
                if (not name.startswith("lib/arm64-v8a/") or
                        header[:6] != b"\x7fELF\x02\x01" or header[18:20] != b"\xb7\x00"):
                    raise ValueError(f"Unexpected native library: {name}")
            if re.fullmatch(r"META-INF/(MANIFEST\.MF|[^/]+\.(SF|RSA|DSA|EC))", name, re.I):
                raise ValueError("Unexpected JAR signing files")
        with apk.open("rb") as stream:
            stream.seek(archive.start_dir - 16)
            if stream.read(16) == b"APK Sig Block 42":
                raise ValueError("Unexpected APK signing block")


def verify_apk(apk, tools):
    """Inspect the packaged release, independently of the staged TOML."""
    badging = subprocess.check_output([
        tools / "aapt2", "dump", "badging", "--include-meta-data", apk,
    ], text=True)
    verify_badging(badging.splitlines())
    verify_contents(apk)
    # A tool error or invalid signature is not evidence of an unsigned APK.
    result = subprocess.run([tools / "apksigner", "verify", apk],
                            stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
    if result.returncode != 1 or result.stdout.splitlines() != [
        "DOES NOT VERIFY", "ERROR: Missing META-INF/MANIFEST.MF"
    ]:
        raise ValueError(f"Cannot confirm unsigned APK: {result.stdout.strip()}")
    subprocess.run([tools / "zipalign", "-c", "4", apk], check=True)


def build_beta(output, *, online=False):
    # Retire the last candidate even if staging, Gradle or verification fails.
    output.unlink(missing_ok=True)
    tools = Path(os.environ["ANDROID_HOME"]) / "build-tools/36.0.0"
    for name in ("aapt2", "apksigner", "zipalign"):
        if not os.access(tools / name, os.X_OK):
            raise FileNotFoundError(tools / name)
    with tempfile.TemporaryDirectory(prefix="soma-beta-") as directory:
        stage = Path(directory)
        prepare(stage)
        subprocess.run([
            "./gradlew", ":tool:assembleRelease", ":tool:lintRelease",
            ":tool:testDebugUnitTest", ":tool:testReleaseUnitTest",
            "-DlightSdk.toolOnly=true", "-DlightSdk.unsigned=true",
            "-DlightSdk.abiFilters=arm64-v8a", "--max-workers=4",
            *([] if online else ["--offline"]),
        ], cwd=stage, check=True)
        build = stage / "tool/build"
        for variant in ("Debug", "Release"):
            reports = build / f"test-results/test{variant}UnitTest"
            tests = sum(int(ET.parse(f).getroot().get("tests")) for f in reports.glob("TEST-*.xml"))
            print(f"{variant}: {tests} unit tests")
        print((build / "reports/lint-results-release.txt").read_text().strip().splitlines()[-1])
        apk = build / "outputs/apk/release/tool-release-unsigned.apk"
        # Verify the exact copy that will be renamed on the output filesystem.
        with tempfile.TemporaryDirectory(dir=output.parent) as pending:
            candidate = Path(pending) / "candidate.tmp"
            shutil.copyfile(apk, candidate)
            verify_apk(candidate, tools)
            digest = hashlib.sha256(candidate.read_bytes()).hexdigest()
            candidate.replace(output)
    print("Verified unsigned ARM64 beta for com.lightos", output, digest)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--online", action="store_true",
                        help="Allow Gradle to fetch missing dependencies on a fresh checkout.")
    args = parser.parse_args()
    output = ROOT / "build/physical-beta/soma-beta-unsigned.apk"
    output.parent.mkdir(parents=True, exist_ok=True)
    with (output.parent / ".build.lock").open("a") as lock:
        fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
        build_beta(output, online=args.online)


if __name__ == "__main__":
    main()
