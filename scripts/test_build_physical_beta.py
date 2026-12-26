"""Exercise the beta build gates without Gradle, signing keys or a device."""
import os
from pathlib import Path
import subprocess
import tempfile
import unittest
from unittest.mock import patch
from zipfile import ZipFile

from scripts import build_physical_beta as beta


BADGING = """package: name='com.sairansorosie.soma.beta' versionCode='3'
application-label:'Soma Beta'
meta-data: name='com.thelightphone.sdk.LIGHT_SERVER_PACKAGE' value='com.lightos'
native-code: 'arm64-v8a'"""


class BetaBuildTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.output = Path(temp.name) / "soma-beta-unsigned.apk"

    def test_badging(self):
        beta.verify_badging(BADGING.splitlines())
        for invalid in (
            BADGING.replace(".soma.beta", ".soma"),
            BADGING.replace("Soma Beta", "Soma"),
            BADGING.replace("com.lightos", "com.thelightphone.sdk.emulator"),
            BADGING.replace("LIGHT_SERVER_PACKAGE", "OTHER"),
            BADGING + "\n" + BADGING.splitlines()[2],
            BADGING + " 'x86_64'",
            BADGING + "\napplication-debuggable",
        ):
            with self.subTest(invalid=invalid), self.assertRaises(ValueError):
                beta.verify_badging(invalid.splitlines())

    def test_mislabeled_native_library_and_signature_files(self):
        for name in ("lib/arm64-v8a/libinvalid.so", "META-INF/CERT.RSA", "META-INF/CERT.SF"):
            with ZipFile(self.output, "w") as apk:
                apk.writestr("classes.dex", b"fixture")
                apk.writestr(name, b"invalid")
            with self.subTest(name=name), self.assertRaises(ValueError):
                beta.verify_contents(self.output)

    def test_signing_block_marker_is_rejected(self):
        with ZipFile(self.output, "w") as apk:
            apk.writestr("classes.dex", b"fixture")
            # Simulate the trailer immediately before the ZIP central directory.
            apk.writestr("trailer", b"APK Sig Block 42")
        with self.assertRaisesRegex(ValueError, "signing block"):
            beta.verify_contents(self.output)

    def test_invalid_signature_is_not_unsigned(self):
        with patch.object(beta.subprocess, "check_output", return_value=BADGING), \
                patch.object(beta, "verify_contents"), patch.object(beta.subprocess, "run") as run:
            for code, message in [(0, "Verified"), (1, "DOES NOT VERIFY\nERROR: Bad signature")]:
                run.return_value = subprocess.CompletedProcess([], code, message)
                with self.assertRaises(ValueError):
                    beta.verify_apk(self.output, Path("tools"))

    def test_missing_tools_retire_previous_output(self):
        self.output.write_bytes(b"old")
        with patch.dict(os.environ, ANDROID_HOME=str(self.output.parent)):
            with self.assertRaises(FileNotFoundError):
                beta.build_beta(self.output)
        self.assertFalse(self.output.exists())

    def test_network_is_opt_in_without_changing_the_beta_target(self):
        with patch.dict(os.environ, ANDROID_HOME="sdk"), patch.object(os, "access", return_value=True), \
                patch.object(beta, "prepare"), patch.object(beta.subprocess, "run") as run:
            run.side_effect = subprocess.CalledProcessError(1, "gradlew")
            for options, offline in [({}, True), ({"online": True}, False)]:
                with self.subTest(options=options):
                    with self.assertRaises(subprocess.CalledProcessError):
                        beta.build_beta(self.output, **options)
                    argv = run.call_args.args[0]
                    self.assertEqual("--offline" in argv, offline)
                    self.assertIn("-DlightSdk.unsigned=true", argv)
                    self.assertIn("-DlightSdk.toolOnly=true", argv)
                    self.assertIn("-DlightSdk.abiFilters=arm64-v8a", argv)
                    self.assertIn(":tool:lintRelease", argv)
                    self.assertFalse(self.output.exists())

    @patch("builtins.print")
    def test_verification_precedes_publication(self, _print):
        def stage_build(stage):
            build = stage / "tool/build"
            apk = build / "outputs/apk/release/tool-release-unsigned.apk"
            apk.parent.mkdir(parents=True)
            apk.write_bytes(b"new")
            (build / "reports").mkdir()
            (build / "reports/lint-results-release.txt").write_text("fixture")

        def reject(candidate, tools):
            self.assertFalse(self.output.exists())
            self.assertEqual(b"new", candidate.read_bytes())
            raise ValueError("rejected")

        self.output.write_bytes(b"old")
        with patch.dict(os.environ, ANDROID_HOME="sdk"), patch.object(os, "access", return_value=True), \
                patch.object(beta, "prepare", stage_build), patch.object(beta.subprocess, "run") as run, \
                patch.object(beta, "verify_apk", side_effect=reject):
            with self.assertRaisesRegex(ValueError, "rejected"):
                beta.build_beta(self.output)
            self.assertEqual([], list(self.output.parent.iterdir()))
            self.output.write_bytes(b"old")
            run.side_effect = subprocess.CalledProcessError(1, "gradlew")
            with self.assertRaises(subprocess.CalledProcessError):
                beta.build_beta(self.output)
            self.assertFalse(self.output.exists())
