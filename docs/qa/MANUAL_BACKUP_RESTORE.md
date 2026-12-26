# Soma manual backup and restore

The procedure applies to both installations. Use **Soma Beta** in Tool Manager for phone testing. Physical recovery remains unverified. The test reports below describe earlier emulator builds on Light SDK 0.4.7.

## Using the feature

1. In **Settings → Backup and restore**, choose **Create backup**. Each successful export replaces the previous local `soma-backup.json`. Keep the previous download until the new one is verified.
2. Open LightOS Tool Manager and follow its browser instructions. Under **Soma → Download backups**, select `soma-backup.json` and choose **Download**. Tool Manager saves a ZIP even for one file. Extract `soma-backup.json` on the computer. Keep both files private because the JSON contains unencrypted records and notes. A file only on the phone will not survive loss of the device.
3. Under **Soma → Upload for restore → Upload file**, choose the trusted, unedited JSON named exactly `soma-backup.json`. Do not upload the ZIP. Replace any previous upload. Upload alone never applies changes.
4. Choose **Restore backup** in Soma. Review the creation time in the phone's local time zone and the counts, including archived workouts. Cancel to keep current data or type **RESTORE** and tap **Restore** to replace all records and preferences. Restoring an empty backup also removes existing records.
5. After a successful restore, use `before-restore.json` to recover the outgoing data. If Soma names a pending file instead, use that exact file, for example `pending-restore-1.json`. An older `before-restore.json` may still be present.
6. After an interruption, download all safety and pending files before trying again. Extract each into a separate folder. The numeric suffix identifies an unused filename, not the age of the backup. Rename a trusted candidate to `soma-backup.json`, upload it and review the date and counts. Cancel if they do not match. If a file is damaged, try another trusted backup. **Do not reset Soma to clear a damaged file.**
7. Once the database commits and the new safety copy passes verification, Soma removes older pending files, including damaged ones. Keep independent downloads and remove old uploads in Tool Manager when done.

The two Delete actions retain backup files. **Reset Soma** commits the database reset before it removes the export, upload, safety copy and all managed pending files. A database failure leaves all files intact. If a file cannot be deleted, the screen lists the remaining paths. **Retry cleanup** retries only those paths without resetting records again. Closing the screen dismisses the retry option. A process interruption after commit can leave files behind. Independent downloads and unrelated uploads remain untouched.

## Implementation and compatibility

- `tool/lighttool.toml` and `tool/src/main/kotlin/com/sairansorosie/form/ToolEntryPoint.kt` enable the SDK Tool Manager provider. Only the download directory is read-only. Both directories opt out of cloud backup. No new account, network permission or automatic import.
- Under the same Kotlin source root, `data/local/BackupDao.kt` reads all six Room v7 tables in stable order. `data/backup/BackupCodec.kt` and `BackupValidation.kt` preserve IDs, immutable revisions, ordered steps, sessions, results, original units, legacy nulls and preferences. No raw database, WAL, drafts or QA fixtures are exported.
- Format 1 accepts Soma's exact UTF-8 JSON representation, including key order, for `com.sairansorosie.soma` and database version 7. SHA-256 covers the serialized snapshot and detects accidental corruption. It does not establish who created a file. Limits are 4 MiB, 20,000 rows and 65,536 UTF-16 code units per free-text field. Oversized datasets cannot be restored over if their safety snapshot would exceed the limits. Room counts rows and measures UTF-8 field bytes before loading records. The encoder separately bounds the complete JSON including escaping and checksum. Keep the original synthetic Tool Manager download in `tool/src/test/resources/backup/soma-v1.json` unchanged for compatibility tests.
- `data/backup/BackupFiles.kt` uses SDK atomic writes and byte-for-byte readback. `BackupRepository.kt` checks the preview against the file and live data, saves the safety copy and replaces all six tables in a single Room transaction with a final equality check. A failed transaction preserves the previous safety copy. If publishing the new copy fails after commit, the verified temporary file remains downloadable. Each attempt uses an unused path, starting with `pending-restore.json` and then `pending-restore-1.json`, `pending-restore-2.json` and so on. Soma never reads an older pending file as a prerequisite for restoring. Rollback cleans up only the new attempt. Cancellation may leave an extra file because the commit outcome can be uncertain. Repeated interruptions can consume storage until a successful restore cleans up. No merge or partial import.
- `ui/settings/BackupScreen.kt` and `SettingsScreen.kt` use SDK navigation and text input. The entry is hidden during QA fixture review. Confirmation is case-insensitive after trimming. Identical data skips replacement.

## Reproduction and evidence

Use JDK 17, an isolated disposable API 34 AVD and the [SDK server signing and toolbox instructions](../../CONTRIBUTING.md#emulator-checks). Confirm the selected serial, AVD name, application ID and synthetic-only records before any replacement. Keep the shared device untouched.

```sh
./gradlew -DlightSdk.toolOnly=true :tool:assembleDebug :tool:lintDebug :tool:testDebugUnitTest :tool:testReleaseUnitTest -DlightSdk.allowAltServerPackage=true
adb -s "$ISOLATED_SERIAL" install -r --no-incremental tool/build/outputs/apk/debug/tool-debug.apk
```

### Initial verification · December 18, 2026

Gradle ran offline against an isolated source copy checked against the working tree. Main debug APK SHA-256 was `4c8c49d6cdcb630661cd5d47141fac7ec4dee587ff5a9002497fd56401083bd2`. The initial feature build was `d486599b15ad5f06a9edaf3f40b92208e64eb998218f299a457a3f7c41529b30`. The pre-hardening build after preview label, Compose naming and test fixture refinements was `f491f2d761d4d106b72d9666a20c90ed0fa78f81e23f27b6fbafe46aeb9c360a`.

| Check | Outcome | Observation |
|---|---|---|
| Build, schema and unit tests | PASS | Debug assembly succeeded. All exported schemas unchanged. Both debug and release ran 85 tests including 12 backup tests each, with zero skipped, failed or errored. |
| Debug lint | PASS | Zero errors, six warnings. Four existing editor warnings and generated manifest warnings for the app icon and exported provider. The SDK provider checks for system UID 1000. No suppression or SDK changes. |
| In-place upgrade | PASS | Isolated `SomaBackupQA` API 34 AVD, initially no third-party packages. Created a synthetic three-step Running workout on main, scheduled, completed, logged Moderate and selected Monday. All six tables matched after the first upgrade. Changed to Sunday before installing the final build and confirmed it persisted. |
| Create and preview | PASS | Missing upload prompted for a file. Both builds produced 2,480-byte files with independently verified SHA-256 snapshot checksums. The pre-hardening build displayed the initial export’s timestamp and correct counts. |
| Invalid and cancelled restore | PASS | Editing Monday to Sunday without updating the checksum failed. Cancel and truncating the upload between preview and confirmation left every table unchanged. |
| Restore and restart | PASS | Typed confirmation restored the original rows and Monday preference. The verified safety snapshot matched the outgoing Sunday data. Repeating restore skipped identical data. After force-stop and launch the Calendar started on Monday, the workout remained completed with Moderate effort and all rows matched. |
| Late database failure | PASS | A temporary abort trigger on the isolated database rejected the final preference insert. All six tables rolled back, the safety copy matched the outgoing records and the manual export remained unchanged. Removed the test trigger and checked its absence. |
| Empty database recovery | PASS | Confirmed Reset Soma on the synthetic fixture. All three named local files were absent, the database was empty and Sunday was selected. Reimport restored the exact original six tables and saved an empty safety copy. SQLite integrity and foreign-key checks were clean. |
| Browser transfer | PASS | The [browser retest](#tool-manager-browser-retest) resolved the initial DNS failure. Tool Manager downloaded the ZIP and accepted the extracted JSON. |
| Physical Light Phone III | BLOCKED | Repeat the browser download and upload with a signed release candidate and isolated test records. Verify transfer permissions, safety-copy recovery, restart, offline use, upgrade, themes, input and accessibility on hardware. |

### Tool Manager browser retest

**PASS · December 18, 2026.** The installed APK matched the pre-hardening build above. The initial two certificate downloads failed because the isolated emulator could not resolve `local-ip.co`. The earlier local recovery checks used ADB to stage synthetic files. The retest used the browser for both transfers and ADB for read-only file and database comparisons.

The first two inherited DNS servers timed out. Both remaining resolvers worked. With `ANDROID_AVD_HOME` pointing to the isolated QA directory and port 5576 free, launch the disposable AVD with the following session-only override. Repeat the flag on subsequent boots if needed.

```sh
emulator -avd SomaBackupQA -port 5576 -read-only -no-snapshot -no-boot-anim -dns-server 8.8.8.8,8.8.4.4
```

In a second terminal, confirm the AVD name is `SomaBackupQA` before adding the SDK forwards. Open Tool Manager and use its displayed browser link. Remove only the forwards created for this session when finished.

```sh
adb -s emulator-5576 emu avd name
adb -s emulator-5576 forward --no-rebind tcp:54448 tcp:54448
adb -s emulator-5576 forward --no-rebind tcp:54449 tcp:54449
# After the browser test
adb -s emulator-5576 forward --remove tcp:54448
adb -s emulator-5576 forward --remove tcp:54449
```

- The SDK fetched the certificates and missing intermediate. Chromium validated TLS 1.3 and received HTTP 200. No SDK or trust settings changed.
- **Download backups** offered only download. The ZIP contained one 2,480-byte `soma-backup.json`. The extracted JSON matched the fresh export byte for byte and passed its internal checksum. Its file SHA-256 was `65487bd983739a4d2e0c200426030ede5e7625c9f7f19082df156af62d1e0594`.
- **Upload for restore** replaced the previous synthetic upload with the same bytes. Live records retained Sunday until typed confirmation. The safety copy preserved that outgoing state.
- After restore and process restart, all six tables matched the pre-export records. Settings and Calendar showed Monday. The completed workout retained Moderate effort. SQLite integrity and foreign-key checks passed.

### Hardening verification

December 18, 2026 · **PASS on two disposable sessions of SomaBackupQA, API 34.** APK SHA-256 `ed572d15a1cb81922318677939321cfa1a99fe6fb5d3de473868d6b33805c8f9`. Debug assembly passed. Debug and release each passed 96 unit tests with no skips, including 11 new hardening tests. Lint reported zero errors and the same six warnings. Exported schemas remained unchanged.

| Check | Result |
|---|---|
| Format and limits | The frozen 2,480-byte v1 export decoded and re-encoded byte for byte. Unit tests covered the exact 4 MiB limit, one byte over, escaped text and the 20,000-row boundary. Separate oversized row and text fixtures on Android prompted a limit warning and left the previous export intact. |
| Safety copy | A final-insert failure rolled back all six tables, preserved the previous safety copy and manual export byte for byte and removed the temporary file. A subsequent successful restore saved the outgoing data and survived restart. Unit tests simulated interrupted replacement, failed writes, failed readback and temporary file cleanup failure. |
| Reset | An injected database deletion failure preserved all files and records. A non-empty test directory then blocked one file deletion after a successful reset. Soma listed that path, removed the other files and retried only the failed path. A preference inserted after the reset survived retry. |
| Browser recovery | The hardened APK downloaded a ZIP through Tool Manager over validated TLS 1.3. The extracted JSON matched the export and browser upload, SHA-256 `2bf9bddbaa3556ea707ac09e0b1e8114ec66b26d9bf57c081b8768770303807a`. Upload left Sunday intact. Confirmed restore recovered Monday and all six original tables after restart, including the completed workout with Moderate effort. |

### Recovery retry verification

December 18, 2026 · Disposable `SomaBackupQA` on API 34. The recovery-fix APK had SHA-256 `ac323851273a429c0d5190a9203bd2f0a67da417aae669a7b38ab394412895cc`. Assembly passed, lint reported zero errors and six existing warnings, and both debug and release passed 100 unit tests each with no skips. The v1 compatibility fixture and Room schemas are unchanged.

- **Rollback after interruption.** A unit test cancelled a restore, changed the live data and failed the next replacement. The emulator test seeded the equivalent pending-file state with synthetic data, changed Monday to Sunday and forced a final preference insert failure. All six tables rolled back. The previous safety copy, pending file and manual export were byte-identical.
- **Damaged pending file.** With a valid pending file and a corrupt numbered one present, the next confirmed restore recovered Monday without reset. The new safety copy matched the Sunday records, the pending files were removed and restart preserved the restored data. Unit tests also covered oversized pending files and repeated interruptions.
- **Failure after commit.** Tool Manager transferred the same JSON through browser download, extraction and upload. SHA-256 was `55ca57d16b270da543d3f5c5d5df68b755da62686b6aaf14f160d30988cb8112`. After upload, QA preserved the previous safety copy as a pending file and blocked the normal safety destination with a test directory. The restore committed, Soma identified `pending-restore-1.json` and its contents matched the outgoing Monday data. The earlier pending file, numbered copy and all restored Sunday records survived restart.
- **Reset cleanup.** After the restart check, a confirmed reset removed the managed pending files, upload and export. A similarly named unrelated file remained untouched.
