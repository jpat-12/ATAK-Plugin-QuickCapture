# Changelog

## 1.6.3

For ATAK-CIV 5.6, 5.7, 5.8 and 5.9, one APK for each. Fixes what the phone test of 1.6.2 found. 1.6.2 was not released.

- **No silent second copy.** When the server takes a report but never answers, the retry now asks first, because the
  report may have arrived. Before, one tap could save it twice.
- **Reports keep their own name on the map.** With several buttons on one layer, every report was drawn again under the
  name and color of the button used last. Each report is now drawn once, under the button that made it. If the plugin
  can't tell which button that was, it says "QC: Report" in gray.
- **The keyboard no longer covers "Open project" and "Send report".**
- **Going back from a report asks first** when that would delete answers or photos.

**Tested on a phone**

- 1.6.2 on a Pixel 7a with ATAK 5.9, against a made-up server: reports, a spot on the map, questions, camera, photo
  retry and the token question. The four fixes above have not been on a phone yet.

## 1.6.2

For ATAK-CIV 5.6, 5.7, 5.8 and 5.9, one APK for each.

**New**

- **New look.** Report buttons look like road signs in the project's own colors, with bigger words and icons.
  Setup moved behind a gear, so the buttons come first.
- Questions and the photo open in the panel instead of in pop-ups. Pick lists are buttons. Nothing is picked for you,
  so a report no longer goes out with the first choice by accident.
- **A spot on the map** is a switch you can see. Press and hold still works. You pick the spot first, then answer.
- Each button shows when its last report was sent. If it failed, one tap sends the same report again, with its own
  time and place. This works while ATAK stays open; it is not an offline queue.
- If only the photo failed, the retry sends just the photo.

**Changed**

- The project's icons are added to ATAK's icon library from the gear page. ATAK no longer asks each time a project opens.
- With no connection, a button that wants a photo still asks for it. Before, the plugin took "no answer" to mean
  that the layer can't store photos.

**Security**

- Photos and the check for photo support now follow the same rule as everything else: the ArcGIS token goes to a
  server outside ArcGIS Online only after you approve that server. In 1.6.0 and 1.6.1 those two steps sent it without
  asking.

**Not tested yet**

- Not run on a phone: the camera and coming back from it, the message over the map, ATAK's back button, and the
  keyboard over the questions. The screens were drawn on a computer with the plugin's real code.
- The list under 1.6.0 still applies.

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
