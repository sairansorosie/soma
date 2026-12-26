# Soma release regression cases

Use the [release baseline](../RELEASE_BASELINE.md) for approved behavior. Compare against [prior results](SDK_0_4_7_REGRESSION_REPORT.md), then record a new dated report with the exact revision, build type, LightOS version or emulator configuration, steps, observations and any blockers. Preserve the historical case IDs and results.

Run group 00 first, then prioritize groups 03–07 and repeat groups 01–02. Use only disposable synthetic records in an isolated environment. Do not wipe, uninstall or clear data. Keep personal data and raw device logs out of Git. For each case use PASS, FAIL, BLOCKED or NOT RUN. All required assertions must pass before marking PASS. Record unit, emulator and physical results separately.

## Group 00: Build and database gates (4 cases)

Local checkout, running API34 emulator; preserve local changes and generated schemas.

| ID | Scenario | Execution | Expected outcome |
|---|---|---|---|
| REG-00-01 | Source identity | Record HEAD, branch, git status, client SDK, device identity, server revision if known and trust settings; pull fast-forward only if safe. | Light SDK 0.4.7 client from `f42dc89c`, exact source and local changes recorded. Distinguish the installed server from the client. |
| REG-00-02 | Build and install | Run assembleDebug, lintDebug, testDebugUnitTest, installDebug with -DlightSdk.allowAltServerPackage=true; inspect reports. | All tasks succeed; APK installed on intended emulator; test counts, warnings, skipped/failing tests recorded. |
| REG-00-03 | Generated v7 schema | Compare actual generated 7.json against 6.json and FormMigration.kt. | Only nullable sections.sets added; existing entities/indexes/FKs preserved, generated hash not invented. |
| REG-00-04 | Independent SQL migration | Use disposable SQLite fixtures from actual schema exports; run actual migration SQL 1–7 with synthetic records and FK enforcement; compare schema metadata. | Old values/references preserved; new nullable fields null; integrity_check and foreign_key_check pass. SQL-only evidence, not Room runtime proof. |

## Group 01: Workout creation and editing (13 cases)

Owner reported all 13 passed; retain owner evidence separately and rerun feasible cases on final source.

| ID | Scenario | Execution | Expected outcome |
|---|---|---|---|
| REG-01-01 | Create workout | Create named workout, save, reopen. | One definition with exact title/activity/steps. |
| REG-01-02 | Activity templates | Create each of 12 activities; inspect starter steps and title. | Strength Warm up 5 mins, Workout 1 3 sets × 12 reps, Cool down 5 mins; meditation single 10-min step; remaining templates match WorkoutTemplate.kt. |
| REG-01-03 | Step editing | Edit title, target type/value and notes; save/reopen. | Exact values persist. |
| REG-01-04 | Step duplication | Duplicate step, edit copy. | Original unchanged. |
| REG-01-05 | Step reordering | Reorder via drag and accessible fallback, save/reopen. | Exact order persists; no missing/duplicate steps. |
| REG-01-06 | Step removal | Remove middle step, save. | Only selected step removed. |
| REG-01-07 | Empty workout | Remove all steps and save. | Valid zero-step definition. |
| REG-01-08 | Workout duplication | Duplicate library workout with sessions/results. | Independent prescription; no sessions or logs copied. |
| REG-01-09 | Independent editing | Edit duplicate and inspect original. | Original unchanged. |
| REG-01-10 | Cancel creation | Change draft, discard via header. | No record created. |
| REG-01-11 | Cancel editing | Edit saved workout and discard. | Saved prescription unchanged. |
| REG-01-12 | Wheel reliability | Use direct entry, min/max, rapid scroll, Done; reopen. | Committed values match selection; invalid input rejected. |
| REG-01-13 | Library deletion | Archive unscheduled disposable workout. | Hidden from library; unrelated records intact. |

## Group 02: Scheduling and Calendar (15 cases)

Owner reported all 15 passed; use disposable workouts and local dates.

| ID | Scenario | Execution | Expected outcome |
|---|---|---|---|
| REG-02-01 | Schedule from Workouts | Add to calendar and choose date. | Exact chosen date and prescription. |
| REG-02-02 | Schedule from Calendar | Select date, tap plus, select existing workout. | Session on selected date, anchor retained. |
| REG-02-03 | Schedule from Schedule | Tap rest day, select workout. | Session replaces rest on correct day. |
| REG-02-04 | Same-day duplicates | Schedule identical workout twice. | Two independent occurrences. |
| REG-02-05 | Multiple workouts | Schedule different workouts same day. | Stable append order. |
| REG-02-06 | Calendar indicators | Compare empty and populated dates, multiple sessions. | One uniform dot per populated date. |
| REG-02-07 | Date selection | Tap dates with distinct workouts and empty day. | Correct selected-day list/rest/count. |
| REG-02-08 | Month navigation | Arrows, swipes, month/year picker. | Correct months and selected date preserved while browsing. |
| REG-02-09 | Today shortcut | Use Today in both tabs. | Today restored. |
| REG-02-10 | Session details | Open sessions from both tabs. | Exact scheduled prescription. |
| REG-02-11 | Remove session | Remove one incomplete duplicate. | Only chosen session removed, library and sibling retained. |
| REG-02-12 | Cancel removal | Cancel confirmation. | No mutation. |
| REG-02-13 | Date boundaries | Test first/last supported dates and month/day clamping; use leap-year domain tests. | Inclusive today ±1 year, valid selected date, no invalid calendar date. |
| REG-02-14 | Status indicators | Compare completed, missed and upcoming. | Correct status, past not auto-completed. |
| REG-02-15 | Cross-tab synchronization | Add/remove sessions in each tab, switch. | Both display current saved state. |

## Group 03: Session editing and historical integrity (17 cases)

Create one named workout A with an identifiable original step. Schedule yesterday twice (complete one with results, leave one missed), today once and tomorrow twice. Create unrelated workout B. Record each date, title, prescription, status and log; use disposable data only.

| ID | Scenario | Execution | Expected outcome |
|---|---|---|---|
| REG-03-01 | Edit session terminology | Open scheduled overflow and edit. | Session options; Edit session. |
| REG-03-02 | Individual session editing | Edit tomorrow occurrence #1 only (change step title and sets/reps). | Exact selected occurrence changes; library unchanged. |
| REG-03-03 | Session independence | Open tomorrow occurrence #2 and other dates. | All other sessions unchanged. |
| REG-03-04 | Library terminology | Open Workouts details and edit. | Workout options; Edit workout. |
| REG-03-05 | Upcoming warning | Change library draft; Save. | Explicit upcoming-update confirmation before any write. |
| REG-03-06 | Cancel update | Cancel warning; inspect draft, then discard and inspect sessions. | Draft retained until discard; library and all occurrences unchanged. |
| REG-03-07 | Confirm propagation | Change library and confirm warning. | All incomplete today/future sessions receive new revision; no identity/date changes. |
| REG-03-08 | Customized override | Inspect customized tomorrow #1 after confirmation. | Customized prescription replaced by approved library update. |
| REG-03-09 | Completed protection | Inspect yesterday completed and results. | Original prescription/log/completion unchanged. |
| REG-03-10 | Missed protection | Inspect yesterday incomplete. | Original prescription unchanged. |
| REG-03-11 | Completed editing restrictions | Open completed options and results. | No prescription edit or removal; Add/Edit results available. |
| REG-03-12 | Unchanged save | Save library unchanged; separately edit disposable unscheduled definition. | No warning for unchanged or no-upcoming save. |
| REG-03-13 | Archive protection | Archive A from library. | All existing sessions/history retained; A hidden only from library. |
| REG-03-14 | Archived editing | Edit an incomplete archived session. | Only selected session changes. |
| REG-03-15 | Persistence | Restart and inspect all A and B sessions. | Exact correct prescriptions, dates, status and logs survive. |
| REG-03-16 | No-op session save | Open incomplete session editor and save unchanged. | No unintended new revision/binding if verifiable. |
| REG-03-17 | Stale edit/retry | Use safe isolated repository harness if available to attempt stale edit and repeated same request. | Reject stale revision; idempotent retry, no duplicate revision. BLOCKED if no supported runtime harness. |

## Group 04: Completion and results logging (27 cases)

Create disposable sessions across all 12 activities; maintain independent past/today/future and same-day duplicates. Save evidence before destructive operations; never modify personal records.

| ID | Scenario | Execution | Expected outcome |
|---|---|---|---|
| REG-04-01 | Eligible completion | Complete today and missed sessions; inspect both tabs while/after optional log. | Exact session pinned/completed before log save; status updates. |
| REG-04-02 | Future protection | Open future session. | No Complete workout action; domain validation rejects future completion. |
| REG-04-03 | Skip | Complete and enter optional values, then Skip. | Completion survives; unsaved log absent. |
| REG-04-04 | Dismiss/restart | Complete, enter unsaved values, dismiss or force-stop and reopen. | Completion retained; unsaved values not persisted. |
| REG-04-05 | Activity eligibility | For each of 12 activities open log; compare all eight possible fields to RELEASE_BASELINE.md. | 96 eligibility comparisons; exact matrix, meditation HR allowed despite no prescribed HR target. |
| REG-04-06 | No default actuals | Open blank log of structured workout; inspect all fields, HR/calorie pickers and cancel without selection. | No planned data copied or default actuals saved; wheel starting values not recorded until confirmed. |
| REG-04-07 | Sparse values | Save only duration and notes; reopen. | Only supplied fields visible; absent fields hidden. |
| REG-04-08 | Empty log | Save all fields empty or clear existing log and save. | No empty result section; completed state retained. |
| REG-04-09 | Valid zero | Save elevation 0 and calories 0 on eligible activity. | Both shown; not confused with null; zero duration/distance rejected. |
| REG-04-10 | Ratings | Choose each effort/satisfaction level; clear each independently. | Correct five labels/graphics; no default; clear hides value. |
| REG-04-11 | Notes | Enter multiline notes, save/reopen, then blank and save. | Text persists, blank omitted. |
| REG-04-12 | Add and edit results | Skip completion log, then Add results; save, reopen Edit results. | Correct labels, saved values prefilled; completion and prescription unchanged. |
| REG-04-13 | Cancel edit | Change saved result, Cancel. | Previous saved results unchanged. |
| REG-04-14 | Delete results | Cancel Delete results then confirm. | Cancel keeps log; confirmation removes log only, completion retained. |
| REG-04-15 | Undo cancel | Open Undo completion and cancel. | Status and log unchanged. |
| REG-04-16 | Undo confirm | Confirm warning on completed session with saved log; check sibling. | Only selected completion and log removed atomically; pinned revision/date/ID retained; incomplete result actions hidden. |
| REG-04-17 | Re-completion | Complete undone session and inspect log; Skip then complete separate fixture with Save. | Blank actuals after undo; Skip leaves no log; Save creates optional record. |
| REG-04-18 | Completion retry | Rapid tap eligible action; use supported isolated harness for repeated complete with already saved results. | Single completion timestamp, no duplicate log/session or erased saved result. |
| REG-04-19 | Save failure | Safely simulate result-save failure in isolated supported environment. | Completion remains, draft retained for retry, error visible; no corrupt partial write. BLOCKED if unsafe/unavailable. |
| REG-04-20 | Actual units | Save mixed distance km and elevation ft, reopen pickers, edit elevation to m, restart. | Each selected unit persists independently; unchanged values retain canonical precision. |
| REG-04-21 | Unit clear/cancel | Clear distance/elevation then save; separately cancel unit-only edit. | Clear removes quantity and associated unit; cancel preserves old values. |
| REG-04-22 | Pace metric/imperial | Run 30 min/5 km then 30 min/3 mi; edit duration. | 6:00 /km and 10:00 /mi respectively, recomputed after edit. |
| REG-04-23 | Speed metric/imperial | Cycle/skate 30 min/10 km and 30 min/5 mi. | 20.0 km/h and 10.0 mph; derived only. |
| REG-04-24 | Swimming pace | Swim 10 min/500 m then 10 min/500 yd. | 2:00 /100 m or /100 yd. |
| REG-04-25 | No invalid averages | Remove duration or distance; check strength/HIIT/other with both. | No average with missing/invalid inputs or unsupported activity. |
| REG-04-26 | Historical steps | Open completed Workout steps after library edit. | Exact historical prescription, read-only; back retains details. |
| REG-04-27 | Legacy unit/log recovery | Use isolated migrated v5/v6 data with null unit or retained incomplete log. | Imperial fallback correct; new completion discards legacy retained log, repeated completed request preserves saved results. BLOCKED if no safe fixture. |

## Group 05: Navigation, UI and accessibility (12 cases)

Use both themes where supported, actual emulator screenshots, disposable long titles/notes, empty and populated lists. Do not alter SDK or other tools.

| ID | Scenario | Execution | Expected outcome |
|---|---|---|---|
| REG-05-01 | Primary navigation | Switch repeatedly across three tabs, inspect landing/back. | Schedule landing, no extra tab/stack buildup, Calendar selection retained. |
| REG-05-02 | Header Back | Edit dirty workout and step; exercise header Back, discard/save as intended. | Approved discard behavior, no unintended write; step editor saves into draft via header. |
| REG-05-03 | System Back | Repeat dirty editor, step picker, scheduling, result editor with Android Back. | No silently lost committed data; compare expected header behavior. Record actual SDK bypass or inconsistent navigation as defect/limitation, not assumed pass. |
| REG-05-04 | Long text | Enter long titles and multiline notes; inspect scroll and reopening. | Readable, no clipping or loss, controls reachable. |
| REG-05-05 | Details layout | Screenshot completed with no results and populated result grid. | Date/check grouped; one divider when empty, two when results shown; no Results heading; historical steps reachable. |
| REG-05-06 | Log editor layout | Screenshot running log and rating selection, scroll to notes. | Consistent compact spacing, full-field tap, ratings side-by-side when width permits; no overlap. |
| REG-05-07 | Wheel alignment | Inspect time/distance/sets/rounds/elevation/date pickers at endpoints, both themes. | Correct selection lines, labels, fade and independent scroll; no × between count wheels. |
| REG-05-08 | Duration matrix | Open duration type menu for all 12 activities; test sets/rounds, singular/plural and zero/zero. | Exact current matrix and labels; 3/12 new defaults; null omission and disabled Done; legacy values unchanged. |
| REG-05-09 | Layout/touch | Measure actual screenshot GU and target bounds; test adjacent compact rows and toolbar taps. | Matches LAYOUT_SPACING.md; 48dp where applicable; compact exception explicitly measured/tap tested, not assumed. |
| REG-05-10 | Sort options | Inspect four sorts and deterministic ties with disposable titles. | A–Z, Activity, Recently added default, Recently modified; no search, filter or shortest duration. |
| REG-05-11 | Theme and accessibility | Inspect monochrome contrast, selected states, labels, scroll, fallback actions. | Readable, accessible controls; no false status or clipped content. |
| REG-05-12 | Error/loading/empty | Observe reachable safe empty/loading states, simulate failure only via isolated harness. | No false rest/empty state on load failure; retry visible where specified; label blocked if untestable. |

## Group 06: Settings and data management (11 cases)

Non-destructive tests on existing emulator allowed. Destructive tests only on verified separate disposable emulator/database with no personal records. Review fixture mode hides destructive controls; never disable safety checks. Otherwise mark destructive cases BLOCKED.

| ID | Scenario | Execution | Expected outcome |
|---|---|---|---|
| REG-06-01 | Settings entry | Open gear from Schedule and Calendar; inspect About. | Both routes work; name/version/attribution; no fourth tab/global unit preference. |
| REG-06-02 | Week start | Toggle Monday then Sunday with scheduled dates around week boundary. | Both views regroup without changing any date. |
| REG-06-03 | Preference persistence | Set Monday; restart. | Monday retained; restore original owner preference after test. |
| REG-06-04 | Wrong confirmation | On isolated environment enter incorrect text for each action. | Final confirmation disabled, no write. |
| REG-06-05 | Confirmation matching | On isolated environment test lowercase and surrounding spaces, and near miss. | Case-insensitive trim match accepted for required DELETE/RESET only; wrong word rejected. |
| REG-06-06 | Cancel destructive action | Enter valid word then cancel each action. | All records/preferences unchanged. |
| REG-06-07 | Delete logs | Seed completed and incomplete sessions, logs, archived definition, Monday pref; confirm DELETE logs. | All logs/notes removed; definitions, sessions, completion and preferences kept. |
| REG-06-08 | Delete workouts | Seed again and confirm DELETE all workouts. | All workouts/revisions/steps/sessions/logs removed including archived; Monday preference kept. |
| REG-06-09 | Reset Soma | Seed again and confirm RESET. | All Soma records/preferences removed; Sunday default; no other tools/theme affected. |
| REG-06-10 | Restart after deletion | Restart after each isolated deletion. | No records reappear; correct preferences. |
| REG-06-11 | Review isolation | Enable QA fixture mode; inspect Settings. | Destructive real-data controls hidden; no personal data mutation. |

## Group 07: Persistence, reliability and offline (9 cases)

Use disposable named fixtures. Do not change host time, disable emulator connectivity or inspect private database content without verifying safety; restore any changed emulator settings.

| ID | Scenario | Execution | Expected outcome |
|---|---|---|---|
| REG-07-01 | Restart persistence | Save structured workouts, sessions, logs and preferences, force-stop Soma then reopen. | All committed values survive; no duplicate fixtures or accidental draft persistence. |
| REG-07-02 | Offline core | In verified isolated emulator disconnect network and run create/schedule/read/complete/edit; restore connectivity. | Core local flows work without account/network. |
| REG-07-03 | Date and timezone | Use safe isolated emulator/date fixtures or existing deterministic tests for midnight, timezone, rollback. | Date remains fixed, status local-date derived, completed unchanged; past revisions retained absent explicit eligible future edit. |
| REG-07-04 | Repository transaction rollback | Execute supported isolated runtime harness for section-key collision, stale revision, log-save/reset failure. | Atomic rollback, existing records preserved, retry safe; BLOCKED if SDK rejects harness. |
| REG-07-05 | Upgrade migration | Install prior compatible schema build on separate disposable emulator, seed known values then upgrade to v7 without clearing data. | Room opens migrated database, data preserved and sets nullable, actual logs/preferences retained; BLOCKED if isolated upgrade unavailable. |
| REG-07-06 | Integrity | Inspect disposable DB only with supported read-only method after edits/undo/removal/reset. | FK and integrity checks pass; expected row counts and relationships. Distinguish runtime DB vs SQL-only. |
| REG-07-07 | QA mode isolation | Compare real and review fixtures, switch modes and restart. | Fixture mode does not alter real data; restart default real; no automatic production seed. |
| REG-07-08 | Release boundaries | Verify no recurrence, reschedule/date correction, unscheduled logging, active execution, external integrations in current candidate. | Do not file absence as defect; report any unapproved functionality separately. |
| REG-07-09 | Physical device/recovery | Record availability of actual LP3 and supported backup/restore with synthetic data. | Physical launch, input, theme, offline, upgrade, accessibility and recovery evidence required for final release; mark BLOCKED/NOT RUN if unavailable. |
