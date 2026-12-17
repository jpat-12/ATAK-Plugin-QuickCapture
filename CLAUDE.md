# CLAUDE.md: ATAK-Plugin-QuickCapture

Facts the code can't show. Features and remaining work: README.md.

## Framework
Plugin work follows the TAK-Template-AgentWorkspace framework: its root CLAUDE.md plus
`templates/claude/CLAUDE.atak.md`. Run the template's secret-scan preflight and stage
files by name before every commit.

## Build environment
- Single ATAK plugin, `ATAK_VERSION` 5.6.0 (`app/build.gradle`), takdev plugin `3.+`.
- Copy `local.properties.example` to `local.properties` (gitignored): `sdk.dir`, plus
  `sdk.path` and `takdev.plugin` pointing at the ATAK-CIV-5.6.0 SDK.
- `main.jar` goes in `app/libs/` (compileOnly, gitignored). Never commit it.
- Build and test: `./gradlew assembleCivDebug testCivDebugUnitTest`
  (README's short form: `.\gradlew.bat CivDebug`).

## Versioning
- `PLUGIN_VERSION` in `app/build.gradle` (APK name and versionName come from it).
- Bump PATCH only (1.5.1 -> 1.5.2) per build unless Jon asks otherwise.

## Never run without Jon asking
- Anything that pushes, tags, or publishes an APK.
- Never commit `local.properties`, `main.jar`, keystores, built APKs, or real
  QuickCapture project/feature-service data (tests use synthetic fixtures).

## Done means
- `assembleCivDebug` succeeds and `testCivDebugUnitTest` passes.
- Secret-scan preflight clean; staged diff reviewed.
