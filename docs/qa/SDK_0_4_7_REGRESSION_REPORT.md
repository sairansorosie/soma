# Earlier emulator and regression results

## Application ID regression

December 17–18, 2026 · Light SDK 0.4.7 · Soma 0.2.0 (3)

**106 passed, one failed and one blocked.** The [108 cases](RELEASE_REGRESSION_CASES.md) span two development builds that used the same application ID. The label changed from SOMA to Soma. The second build repeated identity, branding, launch and preference checks. These observations predate the standalone repository, later recovery work and the hardware beta. The original private evidence archives are excluded.

Two disposable Android 14 / API 34 emulators used synthetic records. One exercised upgrades and persistence. The other exercised legacy records, rollback and toolbox integration with the 0.4.7 LightOS emulator server. The dedicated server ran with the platform test signature and system UID. An ordinary Android virtual device alone cannot establish toolbox compatibility. No physical phone was tested.

## Open issues

- **REG-05-03** · Android system Back discarded an unsaved Pilates title without confirmation. The stored title remained intact. The header arrow offered confirmation. Determine whether this path is exposed on hardware.
- **REG-07-09** · On-device install, launch, touch, accessibility, offline use, in-place update and recovery are pending.

## Recorded results

| Case | Result | Observed behavior |
|---|---|--- |
| REG-00-01 · Source identity | **PASS** | Branch based on clean main 9441c22. APK and foreground activity confirmed com.sairansorosie.soma. The 0.4.7 server showed Soma with trust enabled and Built with SDK selected. The two IDs had independent UIDs and data. |
| REG-00-02 · Build and install | **PASS** | Debug assembly, lint, 73 unit tests per variant and installDebug passed. Five existing lint warnings. The toolbox opened Schedule on SomaId47B. |
| REG-00-03 · Generated v7 schema | **PASS** | Export hash 7249d58141aae40209bf8969ec33b89d. Only nullable INTEGER sections.sets added to v6. Schema exports unchanged after build. |
| REG-00-04 · Independent SQL migration | **PASS** | In-memory SQL replay covered seven versions with retained seed data, matching columns, indices and foreign keys. Seven integrity checks passed. |
| REG-01-01 · Create workout | **PASS** | Created Strength Workoutqa, reopened the saved definition and scheduled it. |
| REG-01-02 · Activity templates | **PASS** | Created and saved all twelve activity types. Strength started with five-minute bookends and 3 sets of 12. Meditation started with one ten-minute step. |
| REG-01-03 · Step editing | **PASS** | Saved the Cyclingqa step with a 2 mi target and qa note. Reopened values matched 3218688 mm with no duration. |
| REG-01-04 · Step duplication | **PASS** | Changing the duplicate to distance left the original Cycling step at 30 minutes. |
| REG-01-05 · Step reordering | **PASS** | Drag moved Cyclingqa from third to second. Move down on Warm up moved it behind Cyclingqa. Reopening showed Cyclingqa, Warm up, Cycling and Cool down in that order. |
| REG-01-06 · Step removal | **PASS** | Removed Warm up from the second position. Cyclingqa, Cycling and Cool down remained in order. |
| REG-01-07 · Empty workout | **PASS** | After removing the last Meditation step the saved workout reopened with No steps added. |
| REG-01-08 · Workout duplication | **PASS** | Duplicating the scheduled definition added an independent library item. Six sessions and two result rows remained. |
| REG-01-09 · Independent editing | **PASS** | Changed the copy title and reopened the original. The original retained its own title and steps. |
| REG-01-10 · Cancel creation | **PASS** | Header discard returned to the library and the full snapshot matched the one before starting the draft. |
| REG-01-11 · Cancel editing | **PASS** | Cancel kept the edited title until explicit discard. The database matched the pre-edit snapshot. |
| REG-01-12 · Wheel reliability | **PASS** | Fast swipes moved the wheels. Zero/zero prevented confirmation and 999 rounds produced a range error. Directly entered 99 rounds and 999 breaths survived save and reopen. |
| REG-01-13 · Library deletion | **PASS** | The unscheduled definition disappeared from the library. Only its archive metadata changed in the snapshot. |
| REG-02-01 · Schedule from Workouts | **PASS** | The library date action added Strength after Running on December 17. |
| REG-02-02 · Schedule from Calendar | **PASS** | December 16 remained selected when the library picker added Strength. |
| REG-02-03 · Schedule from Schedule | **PASS** | Tapping the December 19 rest day opened the picker. Selecting Pilates added one session on the chosen day. |
| REG-02-04 · Same-day duplicates | **PASS** | The two same-day occurrences had separate IDs. Customizing the first left its sibling unchanged. |
| REG-02-05 · Multiple workouts | **PASS** | Running preceded Strength on December 17 in Calendar and after restart. |
| REG-02-06 · Calendar indicators | **PASS** | Empty dates lacked a dot. Dates with one or two sessions showed one dot. |
| REG-02-07 · Date selection | **PASS** | Selecting December 16 and 18 changed the highlighted day and agenda without moving the month. |
| REG-02-08 · Month navigation | **PASS** | Month arrows and a horizontal swipe crossed into January 2027 and back. The month picker returned to December. |
| REG-02-09 · Today shortcut | **PASS** | Today highlighted December 17 in Calendar and restored the scrolled Schedule to the same day. |
| REG-02-10 · Session details | **PASS** | Details matched the selected occurrence and its stored revision. |
| REG-02-11 · Remove session | **PASS** | Confirming removal reduced 22 sessions to 21. The other December 19 session remained until separately removed. |
| REG-02-12 · Cancel removal | **PASS** | Cancelling removal preserved the entire 22-session snapshot. |
| REG-02-13 · Date boundaries | **PASS** | Saved December 17, 2025 and December 17, 2027 at inclusive limits. Boundary wheels constrained invalid choices. Leap-day and month-clamping unit tests passed. |
| REG-02-14 · Status indicators | **PASS** | Completed, missed and upcoming states appeared for their respective dates, including duplicate sessions. |
| REG-02-15 · Cross-tab synchronization | **PASS** | The Schedule addition appeared in Calendar. After removing both occurrences the two tabs agreed on an empty December 19. |
| REG-03-01 · Edit session terminology | **PASS** | Session options offered Edit session for an incomplete occurrence. |
| REG-03-02 · Individual session editing | **PASS** | Tomorrow’s first session retained its ID and acquired a new revision with 4 sets and 13 reps. |
| REG-03-03 · Session independence | **PASS** | Its sibling still showed 3 sets and 12 reps. The library revision stayed unchanged. |
| REG-03-04 · Library terminology | **PASS** | Library navigation used Workout options and Edit workout. |
| REG-03-05 · Upcoming warning | **PASS** | Saving the changed library title prompted for upcoming updates. The pending warning left all records unchanged. |
| REG-03-06 · Cancel update | **PASS** | Cancel retained the draft. Discard restored the original and preserved all six tables. |
| REG-03-07 · Confirm propagation | **PASS** | Confirming applied the new library revision to incomplete today and future rows without replacing any occurrence ID. |
| REG-03-08 · Customized override | **PASS** | The custom occurrence now showed the updated library prescription, including 3 sets and 12 reps. |
| REG-03-09 · Completed protection | **PASS** | The completed December 16 occurrence retained its original steps, note and timestamp. |
| REG-03-10 · Missed protection | **PASS** | The missed sibling retained its original revision after propagation. |
| REG-03-11 · Completed editing restrictions | **PASS** | Completed options exposed undo and result actions without prescription editing. |
| REG-03-12 · Unchanged save | **PASS** | Unchanged save returned directly. Changing the unscheduled copy also saved without an upcoming warning. |
| REG-03-13 · Archive protection | **PASS** | Archiving hid the source and preserved all six sessions and both logs. |
| REG-03-14 · Archived editing | **PASS** | Editing the archived occurrence added a single revision without restoring the library entry. |
| REG-03-15 · Persistence | **PASS** | All six tables matched after process restart. |
| REG-03-16 · No-op session save | **PASS** | Unchanged session save left the custom revision count and every row intact. |
| REG-03-17 · Stale edit/retry | **PASS** | Retrying the same revision was idempotent. A stale revision failed without changing the snapshot. |
| REG-04-01 · Eligible completion | **PASS** | Completed past and today occurrences separately. Each opened its own result editor. |
| REG-04-02 · Future protection | **PASS** | Future details omitted Complete workout. Future eligibility unit tests passed. |
| REG-04-03 · Skip | **PASS** | Selecting Moderate then skipping left completion intact without a new result. |
| REG-04-04 · Dismiss/restart | **PASS** | Process restart preserved completion and discarded the unsaved rating. |
| REG-04-05 · Activity eligibility | **PASS** | All 96 checks of eight fields across twelve live editor hierarchies matched the release matrix. Meditation allowed heart rate and omitted calories. |
| REG-04-06 · No default actuals | **PASS** | Blank running log showed unset values. Opening then backing out of heart rate and calories did not supply defaults. |
| REG-04-07 · Sparse values | **PASS** | Reopened the two-line note and 720-second duration. Details omitted absent fields. |
| REG-04-08 · Empty log | **PASS** | Saving the blank log left completion without an empty results section. |
| REG-04-09 · Valid zero | **PASS** | Zero time and distance showed positive-value errors. Explicit 0 ft and 0 kcal remained visible after saving. |
| REG-04-10 · Ratings | **PASS** | All five effort and satisfaction selections updated their labels and graphics. Clearing effort left satisfaction intact until separately cleared. |
| REG-04-11 · Notes | **PASS** | Both qa lines survived reopening. Removing the text removed the note while keeping duration. |
| REG-04-12 · Add and edit results | **PASS** | Added Moderate to a completed workout and reopened the editor with it preselected. |
| REG-04-13 · Cancel edit | **PASS** | Cancel after changing the rating preserved every stored row. |
| REG-04-14 · Delete results | **PASS** | Cancel preserved the log. Confirm removed the selected result and retained the completed session. |
| REG-04-15 · Undo cancel | **PASS** | Cancel at the undo prompt preserved the original completion and log. |
| REG-04-16 · Undo confirm | **PASS** | Confirm removed the result and completion together, retaining the prescription. |
| REG-04-17 · Re-completion | **PASS** | Completing again opened a blank log. The sibling remained independent. |
| REG-04-18 · Completion retry | **PASS** | Two taps within 127 ms opened one log. Only the eligible session completed. Repeating completion in the harness retained the exact timestamp and existing result. |
| REG-04-19 · Save failure | **PASS** | A synthetic SQLite abort kept completion and the Moderate draft. Save displayed an error. Retry persisted effort 3 at the original completion timestamp. |
| REG-04-20 · Actual units | **PASS** | The 5 km and 0 ft pickers reopened with their units. Changing elevation to metres survived restart with canonical values of 5000000 and 0 mm. |
| REG-04-21 · Unit clear/cancel | **PASS** | Cancelling the unit edit preserved the snapshot. Clearing distance and elevation removed both values and their units. |
| REG-04-22 · Pace metric/imperial | **PASS** | Running pace changed from 6:00/km at 5 km to 10:00/mi at 3 mi. Changing 30 to 32 minutes recomputed 10:40/mi. |
| REG-04-23 · Speed metric/imperial | **PASS** | Cycling and Skating both displayed 20.0 km/h for 10 km and 10.0 mph for 5 mi in 30 min. |
| REG-04-24 · Swimming pace | **PASS** | The ten-minute swim displayed 2:00 per 100 m at 500 m and 2:00 per 100 yd at 500 yd. Stored distances were 500000 and 457200 mm. |
| REG-04-25 · No invalid averages | **PASS** | The cleared Running result and one-minute/one-mile Strength, HIIT and Other results omitted invalid averages. |
| REG-04-26 · Historical steps | **PASS** | Historical step details still showed the saved revision after library changes. |
| REG-04-27 · Legacy unit/log recovery | **PASS** | The same-ID v5 to v7 Room harness displayed legacy miles, feet and swim yards. Completing cleared the retained stale log. |
| REG-05-01 · Primary navigation | **PASS** | Schedule launched first. Calendar retained December 16 across Workouts and Schedule switches. Back returned to Schedule with three tabs. |
| REG-05-02 · Header Back | **PASS** | Header Back presented a discard choice for a changed title. Cancel kept the draft. |
| REG-05-03 · System Back | **FAIL** | Android Back discarded the added qa title suffix on Pilates without a warning. Committed rows matched before and after. Date and step pickers and the result editor returned to their parent screens. |
| REG-05-04 · Long text | **PASS** | Long workout title wrapped on reopen with no truncation in the database. Both lines of the note reopened, and scroll exposed lower actions. |
| REG-05-05 · Details layout | **PASS** | Empty details had a single divider. Logged details grouped the date and completion mark and exposed steps without an extra Results header. |
| REG-05-06 · Log editor layout | **PASS** | Running log showed separate numeric fields and side-by-side ratings. Scrolling exposed Notes and tapping the row opened text entry without overlap. |
| REG-05-07 · Wheel alignment | **PASS** | Inspected low and high time, distance, sets, rounds, elevation and date wheels in both palettes. Selection bands and units aligned. Count wheels moved independently. |
| REG-05-08 · Duration matrix | **PASS** | All twelve duration menus matched. Five land activities excluded sets, four offered all six choices, Yoga and Pilates excluded distance and Meditation offered None, Time and Rounds & breaths. Verified 3/12 defaults, singular labels, omitted zero and invalid zero/zero. |
| REG-05-09 · Layout/touch | **PASS** | 40 px content inset and 157 px numeric rows at 480 dpi. Adjacent sessions and toolbar taps opened the intended targets. At 84 px pitch, taps at y430, 514 and 598 selected Dec 9, 16 and 23 in both normal and QA Calendar views under the approved exception. |
| REG-05-10 · Sort options | **PASS** | The four expected sorts changed list order. Recently added was the default. Tie-break unit tests passed. No extra filter or search appeared. |
| REG-05-11 · Theme and accessibility | **PASS** | Light and dark Calendar, picker, selection and scrolling captures were readable. The accessible Move action moved a step. Physical accessibility remains separate. |
| REG-05-12 · Error/loading/empty | **PASS** | Malformed synthetic binding showed a Calendar error and Retry. Retry displayed the six sessions after repair. The empty library displayed its empty state. |
| REG-06-01 · Settings entry | **PASS** | Both gear buttons opened Settings. About Soma showed version 0.2.0, repository and Light SDK credit. Three tabs and no global unit preference. |
| REG-06-02 · Week start | **PASS** | Sunday and Monday selections changed the Calendar headers and Schedule divider. The only changed row was week_start. |
| REG-06-03 · Preference persistence | **PASS** | Relaunch retained Monday in the isolated dataset. Reset later returned to Sunday. The shared emulator preference was untouched. |
| REG-06-04 · Wrong confirmation | **PASS** | Incorrect near-miss text kept each final action disabled. Tapping it left all six tables unchanged. |
| REG-06-05 · Confirmation matching | **PASS** | Lowercase confirmation with surrounding spaces enabled Delete logs, Delete workouts and Reset Soma. The near misses did not. |
| REG-06-06 · Cancel destructive action | **PASS** | Cancelling after correct text preserved every record for all three actions. |
| REG-06-07 · Delete logs | **PASS** | All nine logs disappeared. The 17 definitions, 26 revisions, 68 steps, 22 sessions and Monday preference matched their pre-delete values. |
| REG-06-08 · Delete workouts | **PASS** | After a new result save, Delete all workouts removed all five workout-related tables’ contents and kept Monday. |
| REG-06-09 · Reset Soma | **PASS** | Reset removed the new Running workout, its three steps, session, result and preference. Sunday returned and the palette was unchanged. Soma was the only third-party package. |
| REG-06-10 · Restart after deletion | **PASS** | All three post-deletion snapshots matched their respective relaunch snapshots. Deleted rows stayed absent. |
| REG-06-11 · Review isolation | **PASS** | QA Settings suppressed destructive controls. Relaunch returned to real mode with the prior synthetic database unchanged. |
| REG-07-01 · Restart persistence | **PASS** | Archived session edit, revisions, completion and preferences survived a process restart. |
| REG-07-02 · Offline core | **PASS** | With mobile data and Wi-Fi disabled and no active network, creation, scheduling, edits and result saves succeeded. |
| REG-07-03 · Date and timezone | **PASS** | Fixed instants across midnight, timezone switches and rollback preserved dates, revision identity and completion. Local day determined missed status. |
| REG-07-04 · Repository transaction rollback | **PASS** | Duplicate section, stale edit and injected result/reset failures rolled back. Successful retry cleared the disposable database. |
| REG-07-05 · Upgrade migration | **PASS** | Updated a populated v6 build compiled with the new ID to the candidate. All rows matched after adding null sets. Monday, completion and saved effort survived. |
| REG-07-06 · Integrity | **PASS** | Read-only integrity checks returned ok. No foreign-key violations appeared after upgrades, edits, undo, removal or bulk deletion. |
| REG-07-07 · QA mode isolation | **PASS** | Review fixtures changed only the review display. The real database matched the pre-fixture snapshot. |
| REG-07-08 · Release boundaries | **PASS** | The tested library, Calendar, session and completion paths exposed no recurrence, rescheduling, external integration, execution or standalone logging controls. |
| REG-07-09 · Physical device/recovery | **BLOCKED** | Only emulators connected. Physical Light Phone III acceptance and supported backup/restore remain unverified. |


## Later targeted work

On December 18, the separate [backup tests](MANUAL_BACKUP_RESTORE.md#recovery-retry-verification) covered Tool Manager browser transfer and recovery on an emulator. The later regular and beta builds reported 105 passing unit tests per variant, six Python checks and zero lint errors with six warnings. Both optimized builds reported 43 Kotlin metadata warnings. Keep these observations separate from the 108-case inventory and rerun against the new checkout before signing.
