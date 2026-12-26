# Test Soma on a Light Phone III

Use the [fillable tester checklist](SOMA-Tester-Checklist.pdf) or follow the six steps below. You can try the entire flow without leaving your chair.

**Before you start** · Wait for the maintainer to provide a signed **Soma Beta** build, its identifier and setup instructions. The unsigned developer output cannot be installed. Use a test workout with no personal information. See the [developer setup](../../CONTRIBUTING.md#device-installation) if you are preparing the build. If you see only the regular Soma app, stop and check with the maintainer.

## Everyday test

| Step | Try this | What to look for |
| --- | --- | --- |
| 1 | Open **Soma Beta** from the toolbox for the first time. | **Schedule** opens. The bottom tabs are readable and easy to tap. |
| 2 | Open **Workouts**, tap **+**, choose **Walking** and name it **Test walk**. Tap **Save**. | You can type comfortably. The workout has a warm-up, a walk and a cool-down. |
| 3 | Open the workout’s three-dot menu, choose **Add to calendar**, select today and tap **Done**. | **Test walk** appears once on today’s Schedule and Calendar. |
| 4 | Tap nearby dates in the same month and then return to today. | The highlighted date and the list below it agree. Note any taps that land on the wrong day. |
| 5 | Open today’s session in **Schedule**. Tap **Complete workout**, set **Effort** to **Moderate** and tap **Save**. | The session shows as completed and retains that effort when reopened. |
| 6 | From Schedule or Calendar, open the gear and set **Week starts on** to **Monday**. Leave Soma, then reopen it offline when convenient. | The week still starts on Monday. The workout, date, completion and effort are intact. |

If you have time, try a second session and choose **Skip** when asked to log it. It should stay complete. You can add results later.

**Watch for** awkward scrolling, text cut off by the keyboard and controls that need a second tap. Use Soma’s own back arrow while editing. Android system Back has discarded unsaved changes in emulator tests. Skip reset, deletion and restore during this test.

## Send feedback

Reply to the person who shared the build. Include the following, even for a successful run.

- LightOS version and Soma Beta build identifier
- Steps that worked, failed or were skipped
- For a problem, the step, what you expected, what happened and whether it happened twice
- Anything awkward to tap, read or scroll

Share only cropped screenshots of test data if needed. Keep backup files, serial numbers, pairing codes, private notes and credentials out of messages and issue reports.

## Developer checks

These checks require coordination with the maintainer. Keep them separate from the everyday test. Record a pass, failure or reason for skipping each one.

- **Install and launch** · Verify the intended signed ARM64 package `com.sairansorosie.soma.beta` targets `com.lightos`. Record the revision, signed artifact digest and LightOS version. Check the toolbox entry, cold launch and access to both **Soma Beta** file areas in Tool Manager.
- **Input and readability** · Exercise the keyboard, time and date wheels, scrolling under a fixed footer, adjacent calendar dates, available themes and accessibility settings. Check whether the phone exposes a system Back action. If available, compare it with Soma’s header arrow on a disposable edit. Do not mark an unavailable path as passed.
- **Persistence and upgrade** · Seed a completed walk, a future workout and a Monday preference. Reopen offline after an interruption, then after a restart. With a compatible later build signed by the same beta signer, test an in-place update. Verify the dates, steps, results and preference again. Do not clear app data or uninstall.
- **Recovery** · Use only an isolated beta installation with disposable records. Follow the [manual transfer instructions](MANUAL_BACKUP_RESTORE.md#using-the-feature) under **Soma Beta**. Keep an independent export, change a preference and preview the original backup. Cancel first and verify nothing changed. Only on this test installation, confirm a restore and verify the original workout, results and preference after restart. Confirm the outgoing safety copy is available. Stop on an unexpected file, date or record count.

Restore replaces the destination’s records and preferences. Never run this check on personal data. Preserve recovery files privately if interrupted. Report any failure before retrying.

See the [regression report](SDK_0_4_7_REGRESSION_REPORT.md#application-id-regression) for REG-05-03 and REG-07-09. Hardware results apply only to the build and phone tested.
