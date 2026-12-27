# CLAUDE.md: ATAK-Plugin-QuickCapture

Facts the code can't show. Features and remaining work: README.md.

## Framework
Plugin work follows the TAK-Template-AgentWorkspace framework: its root CLAUDE.md plus
`templates/claude/CLAUDE.atak.md`. Run the template's secret-scan preflight and stage
files by name before every commit.

## Build environment
- Single ATAK plugin, takdev plugin `3.+`. One folder per ATAK version, each a full Gradle project:
  `ATAK5.6/` builds for 5.6.0, and so on up to `ATAK5.9/` (Jon, 2026-12-23: one shared source didn't work well).
  Every fix goes into all four folders; keep them in step unless a version's API forces a difference. Release all four APKs.
- In each folder, copy `local.properties.example` to `local.properties` (gitignored): `sdk.dir`, plus
  `sdk.path` and `takdev.plugin` pointing at that folder's ATAK-CIV SDK.
- `main.jar` (same SDK version) goes in that folder's `app/libs/` (compileOnly, gitignored). Never commit it.
- Build and test from the version folder: `./gradlew assembleCivDebug testCivDebugUnitTest`
  (README's short form: `.\gradlew.bat CivDebug`).

## Versioning
- `PLUGIN_VERSION` in every `ATAK5.x/app/build.gradle` (APK name, versionName and versionCode come from it). Keep the
  README badge and the top entry of `CHANGELOG.md` the same.
- Bump PATCH only (1.5.1 -> 1.5.2) per build unless Jon asks otherwise.

## Never run without Jon asking
- Anything that pushes, tags, or publishes an APK.
- Never commit `local.properties`, `main.jar`, keystores, built APKs, or real
  QuickCapture project/feature-service data (tests use synthetic fixtures).

## Done means
- `assembleCivDebug` succeeds and `testCivDebugUnitTest` passes.
- Secret-scan preflight clean; staged diff reviewed.
