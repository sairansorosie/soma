# Taking over Soma

The next milestone is a signed **Soma Beta** running on a physical Light Phone III. Start by reproducing the build, then try the [six everyday checks](docs/qa/PHONE_TESTING.md). Please send a report even if you cannot complete a step. The [scope and data contract](docs/RELEASE_BASELINE.md) and [previous results](docs/qa/SDK_0_4_7_REGRESSION_REPORT.md) are included.

## First build

Use a fresh Git clone on macOS or Linux. The staging script relies on Git’s file list. Use JDK 17, Python 3.9 or later, the Android SDK with platform 36, Build Tools 36.0.0 and platform-tools. Point `JAVA_HOME` to the JDK and `ANDROID_HOME` to the Android SDK. Put platform-tools on your PATH for ADB.

Run all commands on this page from the root of the Soma checkout unless stated otherwise. Start with a clean working tree and note the commit. The beta builder includes local, non-ignored files in its input directories.

```sh
git status --short
git rev-parse HEAD
java -version
python3 -B -m unittest -v scripts.test_build_physical_beta
./gradlew check :tool:assembleDebug -DlightSdk.toolOnly=true -DlightSdk.allowAltServerPackage=true
```

The checkout includes only the modules required to build the tool. The SDK’s tool-only flag is set in [Gradle properties](gradle.properties). The server target in [tool metadata](tool/lighttool.toml) is the emulator. Keep the alternate-server flag explicit for emulator builds. If Android Studio sync needs it, add `systemProp.lightSdk.allowAltServerPackage=true` to a local Gradle user properties file dedicated to this development checkout. Keep that override out of the repository and release builds. Run `clean` separately from assembly if needed.

The [GitHub workflow](.github/workflows/pr-check.yml) checks pull requests to main. A maintainer can also select **Actions → PR Check → Run workflow** on GitHub to verify the unsigned phone build. The workflow does not sign, publish or upload an APK.

## Emulator checks

With only your intended disposable Android 14 / API 34 emulator connected, use the following commands.

```sh
adb devices
./gradlew :tool:installDebug -DlightSdk.toolOnly=true -DlightSdk.allowAltServerPackage=true
```

Use 1080 × 1240 and no Google Play Services. An ordinary Android emulator covers layout and basic interaction. Toolbox, trust and Tool Manager testing require the matching LightOS emulator server or a physical phone. For the server use a **separate** [upstream SDK checkout](https://github.com/lightphone/light-sdk/tree/f42dc89cbe4bfcf8661b3bea8538708b7b311f74) and its [system app instructions](https://github.com/lightphone/light-sdk/blob/f42dc89cbe4bfcf8661b3bea8538708b7b311f74/docs/system_app/README.md). Do not modify a shared device or use an emulator key for distribution.

## Build Soma Beta

For the first build, allow Gradle to fetch missing dependencies. The builder stages a temporary copy targeting `com.lightos` and `com.sairansorosie.soma.beta`. It leaves the regular app, its local data and its ID alone.

```sh
python3 scripts/build_physical_beta.py --online
```

For subsequent offline builds, run `python3 scripts/build_physical_beta.py` with a populated cache. The script checks packaging, lint, both unit test variants, ARM64, alignment, the server name and the absence of a signature. Stop if any step fails. Keep the printed SHA-256 with the revision and the test logs. The output `build/physical-beta/soma-beta-unsigned.apk` cannot be installed until signed.

## Signing for a private test

Agree who will maintain the beta signing key before distributing a build. If that person already has one, use it. Otherwise the designated signer can run this **once** on their own machine. Passwords are entered at the prompts. Keep the key and a protected backup outside the checkout. Do not send the key, its password or your developer account to testers.

```sh
umask 077
mkdir -p "$HOME/.soma-beta"
keytool -genkeypair -keystore "$HOME/.soma-beta/phone.p12" -storetype PKCS12 \
  -alias soma-beta -keyalg RSA -keysize 3072 -validity 3650 -dname "CN=Soma Beta"
```

After a successful unsigned build, sign and verify it in the same terminal. The SDK’s shared emulator fixture is public and unsuitable for device distribution. Use the same beta key for upgrades. The following block uses a fresh output directory and stops on the first failure.

```sh
(
  set -eu
  tools="$ANDROID_HOME/build-tools/36.0.0"
  out=$(mktemp -d build/physical-beta/signed.XXXXXXXX)
  apk="$out/soma-beta.apk"
  "$tools/apksigner" sign --ks "$HOME/.soma-beta/phone.p12" --ks-key-alias soma-beta \
    --out "$apk" build/physical-beta/soma-beta-unsigned.apk
  "$tools/apksigner" verify --verbose --print-certs "$apk"
  "$tools/zipalign" -c 4 "$apk"
  shasum -a 256 "$apk"
)
```

Record **both** the signer certificate SHA-256 and the signed APK SHA-256. The former identifies the signer for Tool Manager. The latter verifies the exact file you send. See [Android’s apksigner reference](https://developer.android.com/tools/apksigner).

## Device installation

Use the [official Light SDK 0.4.7 instructions](https://github.com/lightphone/light-sdk/blob/f42dc89cbe4bfcf8661b3bea8538708b7b311f74/docs/sideloading/README.md) with a compatible phone and a trusted computer. The pinned USB workflow requires LightOS 610 or later. Follow the phone’s current prompts if they differ.

1. Confirm the source, build ID, signed file digest and developer certificate fingerprint with the signer over a trusted channel. A developer key authorizes other tools signed by that key. Proceed only if you trust the signer.
2. The phone owner enables Developer Mode on their dashboard, connects by USB, opens **Settings → Developer → Tool Manager** and pairs their browser. Never share the pairing code.
3. In **Developer → Developer Keys**, use the verified signer certificate SHA-256 as a text file containing only its 64 hex characters. Never upload the private key. Use **Upload Tools** to install the verified signed beta.
4. Open **Soma Beta** from the toolbox. Complete the [device checklist](docs/qa/PHONE_TESTING.md). Stop on a trust error, unexpected package or existing personal records. Do not relax security settings or uninstall an existing app to force an upgrade.

## What remains

- **REG-05-03** · Check whether the phone exposes Android system Back. On the emulator it can discard an unsaved edit. Compare it with the header arrow. Keep the SDK restrictions in place.
- **REG-07-09** · Verify touch, scrolling, text entry, accessibility, offline restart and a same-key in-place beta update. Use isolated, disposable records for [backup and recovery](docs/qa/MANUAL_BACKUP_RESTORE.md). A confirmed restore replaces all destination records and preferences.
- **Optimized builds** · Earlier regular and beta builds logged Kotlin metadata warnings. Confirm the release build launches, registers both Tool Manager roots and preserves Room data. Record warnings and failed or blocked checks separately.
- **Submission** · Obtain owner approval for any public release. Review [Light’s current requirements](https://github.com/lightphone/light-sdk#submitting-your-tool) and the [tool guidelines](TOOL_GUIDELINES.md). Use the permanent ID `com.sairansorosie.soma`, the production server `com.lightos` and a reviewed compatible SDK. Retest the exact production candidate. Never submit the beta ID or the current emulator-targeted checkout unchanged.

## Return your work

Send the maintainer the revision, environment, build ID and a short list of passed, failed and untested cases. Report reproducible defects and proposed fixes in separate focused pull requests. Keep personal data, credentials, device identifiers and unredacted logs out of issues. See the [code of conduct](CODE_OF_CONDUCT.md).

Keep app changes inside `:tool` and preserve exported Room schemas, migrations, the synthetic backup fixture, upstream attribution and the [engineering instructions](AGENTS.md). Use the [upstream process](https://github.com/lightphone/light-sdk/blob/main/CONTRIBUTING.md) for confirmed SDK defects.
