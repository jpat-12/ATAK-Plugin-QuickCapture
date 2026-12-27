# Changelog

## 1.6.1

For ATAK-CIV 5.6, 5.7, 5.8 and 5.9, one APK for each. The features are the same as in 1.6.0.

- **ATAK 5.8 and 5.9.** Both have their own folder, `ATAK5.8/` and `ATAK5.9/`.
- Importing a project's icons uses ATAK's own import request. The class the plugin used before is gone since
  ATAK 5.8, so the plugin could not be built for 5.8 or 5.9.
- File names follow one format: `ATAK-Plugin-QuickCapture-1.6.1-ATAK-5.9-civ-release.apk`.

**Not tested yet:** the list under 1.6.0 still applies, now for all four ATAK versions.

## 1.6.0

For ATAK-CIV 5.6 and 5.7, one APK for each. Replaces 1.5.0 (ATAK 5.6) and 1.5.2 (ATAK 5.7).

**New**

- Each ATAK version has its own folder, `ATAK5.6/` and `ATAK5.7/`, with the same features and fixes in both.
- Photos follow each button's own setting in the project: none, optional or required. They are taken with the
  phone's camera app.

**Security**

- The ArcGIS token goes only to ArcGIS Online over https. Any other server gets it only after you approve that
  server. **Send without token** is there for public layers.
- Scanned QR codes are no longer written to the log.

**Fixed**

- Android now sees each release as newer than the last. Every earlier APK carried the same internal version
  number (1). 1.6.0 is 1060006 for ATAK 5.6 and 1060007 for ATAK 5.7.
  A copy you built yourself from git may carry a higher number: uninstall that one first.

**Not tested yet**

- Neither APK has been run on a phone: loading a project, sending a report with a photo, and refusing an unknown
  server still need checking on ATAK 5.6 and on 5.7.
- A full Gradle build of the two APKs, and installing 1.6.0 over 1.5.0 or 1.5.2.

What was tested: the source compiles against the 5.6.0 SDK (and, before the version change, the 5.7.0 SDK), and
the unit tests pass.

**Known limits:** no offline queue, no ArcGIS sign-in by user name, no video, no lines or areas.

## 1.5.2

ATAK 5.7 only. Built from an older side branch.

## 1.5.0

ATAK 5.6 only.
