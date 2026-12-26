# Soma engineering instructions

## Authority and scope

The product owner retains final approval for each screen. Use the release baseline and the checked-in tests for this handoff. Access to private planning documents is unnecessary for building and testing. For new scope, consult the latest approved PRD (**SOMA | Product Requirements**), UX specification (**SOMA | UX & Design System**), technical architecture (**SOMA | Technical Architecture**) and backlog/acceptance criteria (**SOMA | Backlog & Decision Log**). Source code and pinned SDK govern API feasibility; report conflicts instead of inventing APIs. For current-release QA, [RELEASE_BASELINE.md](docs/RELEASE_BASELINE.md) consolidates the latest owner-approved behavior and supersedes contradictory historical plans. Preserve deferred requirements as backlog, not release blockers unless explicitly reapproved.

P0 is entirely local, no accounts, network dependency or external calendar sync. No unapproved product changes. No personal data, credentials or machine-specific files in Git.

## Engineering

Keep app code in :tool. Use Kotlin, Compose, SDK-native screens, ViewModels, typography and navigation. Verify the actual SDK implementation before use. Keep SDK restrictions, lint and dependency policies intact. Preserve upstream licenses. Prefer small domain services, repositories, transaction boundaries and explicit non-destructive Room migrations with exported schemas. Preserve stable identities, immutable historical revisions and logs except for explicit approved deletion (including atomic undo completion). Do not persist drafts. No unrelated refactors.

## Screen-by-screen delivery

1. Review approved requirements and acceptance criteria for one screen; surface unresolved dependencies.
2. Implement only that screen and necessary supporting logic. Clearly distinguish temporary test fixtures from working behavior.
3. Add tests and run build, lint and available test commands; do not claim execution without evidence.
4. Provide exact file paths, revision, install instructions and screen-specific visual, interaction, functional and edge-case QA.
5. Product owner tests in emulator, defects are addressed, and explicit approval is obtained.
6. Only approved changes are integrated to main; record the QA status and send the maintainer a summary through the agreed review channel. Do not commit, push, merge or publish without authorization. For remote testing, use an explicitly authorized isolated review branch; do not equate review commits with approval.
7. Proceed to the next screen only after approval and documentation.

Keep M0 test evidence and outstanding limitations distinct from production readiness. Do not change other tools or the shared emulator system.

## Release QA delegation

For local regression testing, follow docs/RELEASE_BASELINE.md and execute every applicable case in docs/qa/RELEASE_REGRESSION_CASES.md. No production modifications during QA without separate approval. Do not clear application data, uninstall or wipe emulator. Destructive settings tests require verified isolated test data. Record blocked tests honestly, preserve SDK policy and separate owner acceptance from automated and physical verification.
