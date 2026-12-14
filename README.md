# ClinicQueue — Firebase development track

This repository is the Firebase-based replacement track. The existing Cloudflare/D1 production application is a separate repository and is not modified by this workflow.

## Automated validation

Every relevant push and pull request runs two independent checks:

1. Android debug APK compilation and JVM unit tests.
2. Firestore security-rules tests against the Firestore emulator.

The Android debug APK is retained as a GitHub Actions artifact for 14 days after a successful build. CI runs are de-duplicated per branch/ref: a newer run cancels an older in-progress run for the same ref. Markdown-only and documentation-only changes do not trigger the pipeline.

## Test discipline

- Run the Android unit-test task once per CI run; do not separately rerun the same task unless a failure is fixed or the environment failed before completion.
- Run the Firestore rules suite once per CI run; do not duplicate it in another job.
- When a test fails, fix the cause first, then rerun only the failed job or test suite. A full rerun is reserved for cross-cutting changes.
- A green CI result is evidence of compilation and the automated tests only. It is not proof of live Firebase deployment, production data migration, or real-device acceptance.

## Current implementation boundary

The Android app and Firestore rules are present. A patient-facing PWA and trusted server-side Firebase Functions are not yet present in this repository's tracked source tree. They are required before this can be considered the complete three-client system. Do not point production traffic at this repository until those components, authorization rules, emulator tests, and deployment checks are complete.
