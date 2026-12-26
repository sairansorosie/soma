# Soma

An offline workout planner for the Light Phone III. Build a workout once, put it on your calendar and decide how much you want to record when you finish.

**Looking for Light Phone III testers and a developer to help with the release.** The emulator checks are documented below. The phone build still needs signing and on-device testing. There is no installable beta in this repository.

[What to test](docs/qa/PHONE_TESTING.md) · [Developer handoff](CONTRIBUTING.md) · [First build](CONTRIBUTING.md#first-build)

| Plan | Schedule | Log |
| :---: | :---: | :---: |
| ![Walking workout with warm-up, walk and cool-down steps](docs/screenshots/01-New-Workout.png) | ![December calendar with Pilates on the selected date](docs/screenshots/02-Calendar.png) | ![Optional workout log with effort, satisfaction and notes](docs/screenshots/03-Log-Workout.png) |

*Earlier emulator builds, December 9–12, 2026. The calendar shows sample data in QA mode. Layout and labels may differ in the beta.*

## A week with Soma

- **Workouts** · Choose from 12 activities, including running, strength, yoga and meditation. Adjust the steps, targets and notes. Duplicate a routine to make a variation.
- **Schedule and Calendar** · See workouts and rest days, add a session to a date or edit just that occurrence. Choose whether the week starts on Sunday or Monday.
- **Results** · Mark a session complete and stop there, or log details such as duration, distance, effort and how it felt. You can add results later.

Soma is a planner and manual log. It does not record a route, run a live timer or sync to an external calendar. Workouts and notes stay on the phone unless you choose to export them. No account is needed. Keep [manual backups](docs/qa/MANUAL_BACKUP_RESTORE.md) private because they contain unencrypted workout data.

## What has been tested

**Soma 0.2.0 (3) · Light SDK 0.4.7 · December 2026**

These are results from the earlier development builds. Repeat the checks for this standalone checkout and record any differences.

| Check | Recorded result |
| --- | --- |
| [108 regression cases](docs/qa/SDK_0_4_7_REGRESSION_REPORT.md#application-id-regression) across two development builds | 106 passed, one failed and one was blocked. The checks included offline use, scheduling, logging, persistence and upgrades on Android 14 emulators. |
| [Tool Manager transfer and recovery](docs/qa/MANUAL_BACKUP_RESTORE.md#recovery-retry-verification) | Later emulator checks covered export, browser transfer, restore, restart and recovery after interrupted writes. |
| [Phone build preparation](CONTRIBUTING.md#build-soma-beta) | The unsigned ARM64 build passed packaging checks. Debug and release each passed 105 unit tests for both the regular and beta builds. |
| [Physical Light Phone III](docs/qa/PHONE_TESTING.md) | Pending. We need feedback on the real screen, input, reopening offline, upgrades and recovery. |

**Known issue** · Android system Back can discard an unsaved edit without asking. Use the back arrow inside Soma to get the confirmation prompt. Whether the system shortcut is accessible on the phone still needs checking.

See the [release baseline](docs/RELEASE_BASELINE.md) and [all 108 test cases](docs/qa/RELEASE_REGRESSION_CASES.md). The regression count predates the backup and packaging checks.


## Project map

- [Developer handoff](CONTRIBUTING.md) covers the first build, phone signing, installation, open issues and submission.
- [Phone testing](docs/qa/PHONE_TESTING.md) includes a [fillable checklist](docs/qa/SOMA-Tester-Checklist.pdf). Volunteers only need the signed beta, setup details and the checklist.
- [Release baseline](docs/RELEASE_BASELINE.md) records product decisions, data compatibility and the remaining checks.
- [Tool source](tool/src/main) contains Soma. The SDK modules in this repository are the subset needed for a local tool build.

## Credits and license

Soma’s original code is by **sairansorosie**, under the [MIT license](LICENSE). This project incorporates [Light SDK 0.4.7](https://github.com/lightphone/light-sdk/tree/f42dc89cbe4bfcf8661b3bea8538708b7b311f74) by The Light Phone under the same license. The upstream notice is retained. This is an independent community project.

Most activity icons are by Pictogrammers and contributors. The Pilates icon is original to Soma. See [icon credits](tool/src/main/assets/licenses/mdi/ATTRIBUTION.txt) and the [Pictogrammers](tool/src/main/assets/licenses/mdi/LICENSE-Pictogrammers.txt) and [Apache 2.0](tool/src/main/assets/licenses/mdi/LICENSE-Apache-2.0.txt) notices.
