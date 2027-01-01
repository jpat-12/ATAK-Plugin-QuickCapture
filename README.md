# QuickCapture for ATAK

[![Version 1.6.3](https://img.shields.io/badge/Version-1.6.3-blue?style=for-the-badge)](https://github.com/jpat-12/ATAK-Plugin-QuickCapture/releases)

Report what you see with one tap, from inside ATAK. This plugin loads an **ArcGIS QuickCapture**
project (a set of big buttons such as "Fire hazard" or "Road blocked") into ATAK. Tap a button and
your position, the time and your callsign are saved to your organization's ArcGIS map.

<img src="docs/images/report-buttons.png" width="800" alt="A QuickCapture project open beside the ATAK map, with report buttons that look like road signs for fire hazard, road blocked, power line down and flooding">

*Simulated: drawn from the plugin's real screen, with a made-up map and project.*

**New to these tools?**

- **ATAK** (Team Awareness Kit for Android) is a map app that teams use to see each other and share
  points on a live map. A **plugin** is an add-on you install next to it.
- **[ArcGIS QuickCapture](https://www.esri.com/en-us/arcgis/products/arcgis-quickcapture/overview)**
  is Esri's app for fast field reporting. Someone in your organization designs the buttons once, and
  everyone in the field uses them.

## What you need

- An Android phone or tablet with **ATAK-CIV 5.6, 5.7, 5.8 or 5.9**. The version is shown on ATAK's start-up screen.
- A **QuickCapture project** made by you or your ArcGIS administrator, and its QR code or link.
- For a private project, an **ArcGIS token** from your ArcGIS administrator. Public projects need none.
- An internet connection when you open the project and send reports. A report that didn't send can be tried again
  while ATAK stays open. There is no offline queue yet.

## Install

1. On the Android device, open the [Releases page](https://github.com/jpat-12/ATAK-Plugin-QuickCapture/releases)
   and download the APK that matches your ATAK version. A plugin built for one version won't load in another.
   The ATAK version is in the file name:

   | Your ATAK | File name ends with |
   |---|---|
   | 5.9 | `ATAK-5.9-civ-release.apk` |
   | 5.8 | `ATAK-5.8-civ-release.apk` |
   | 5.7 | `ATAK-5.7-civ-release.apk` |
   | 5.6 | `ATAK-5.6-civ-release.apk` |

2. Open the downloaded file and tap **Install**. If Android asks, allow your browser or file manager to
   install apps.
3. Open ATAK. If it asks whether to load the new plugin, accept. If it doesn't ask, open ATAK's menu (☰),
   choose **Plugins** and turn on **QuickCapture**.
4. The QuickCapture icon is now in ATAK's toolbar or menu.

## Use it

1. Tap the QuickCapture icon. A panel opens beside the map.
2. Tap **Scan project code** and point the camera at the project's QR code. No code? Tap **Paste a link instead**.
   For a private project, paste its access token on that page too.
3. The project's buttons appear. Tap one to report it at your position.
4. If the project has questions or wants a photo, they open in the panel. Answer them and tap **Send report**.
5. The button shows **Sent just now**, and an icon appears on your map.

**To report something that isn't where you are,** choose **A spot on the map** at the bottom, tap a button, then tap
the place on the map. Pressing and holding a button does the same.

**If a button says "Not sent, retry",** tap it to send the same report again, with the time and place it had.
Press and hold it to delete the report or to make a new one. Closing ATAK forgets reports that weren't sent.

The gear opens the project's page:

| Row | What it does |
|---|---|
| **Get everyone's reports** | Puts the newest reports from the server on your map |
| **Add these icons to ATAK** | Adds the project's icons to ATAK's icon library |
| **Open another project** | Scan another code or paste another link |
| **Remove this project** | Forgets the project, its token and any servers you approved |

The last project loads again by itself the next time you open the panel.

## If something goes wrong

| What you see | What to do |
|---|---|
| The plugin isn't listed, or ATAK won't load it | The APK's ATAK version (such as `ATAK-5.9` in the file name) must match your ATAK |
| "ATAK doesn't know your position yet" | Wait for ATAK to show your position, or choose **A spot on the map** |
| "The project didn't open" | Check the internet connection and the link, then tap **Try again** |
| "This project is private" or "ArcGIS refused the access token" | Ask your ArcGIS administrator for a token. Tokens expire |
| "Allow ATAK to use the camera" | Android **Settings → Apps → ATAK → Permissions → Camera** |
| "Not sent, retry" on a button | Check the connection and tap the button. If it keeps failing, check that your account or the public may add records to that layer |
| "No answer from the server. It may have arrived" | Get everyone's reports from the gear page and look for it on the map. Then tap the button and choose **Send again** or **It arrived** |

To remove the plugin, uninstall **QuickCapture** in Android's **Settings → Apps**.

## More screenshots

| Questions and photo | Report sent | Not sent: one tap tries again |
|---|---|---|
| ![Questions about a blocked road as large buttons, with a photo and a Send report button](docs/images/questions-and-photo.png) | ![The Road blocked button says Sent just now and its icon is on the map](docs/images/report-sent.png) | ![The Power line down button has a dashed edge and says Not sent, retry](docs/images/not-sent.png) |

| First time you open it | The project's page | A spot on the map |
|---|---|---|
| ![A Scan project code button and a Paste a link instead button](docs/images/first-open.png) | ![Rows to get reports, add icons, open another project or remove this one](docs/images/project-page.png) | ![A message over the map: Tap the map to report Road blocked](docs/images/spot-on-the-map.png) |

These are simulated: the plugin's real screens, drawn on a computer with a made-up map and project. This one is from a
phone, and shows the details of a point:

<img src="screenshots/PopUpInformation.png" width="400" alt="Pop-up information of a point">

## What is supported

- Camera QR scanning, QuickCapture links, ArcGIS item links, item IDs and direct `FeatureServer` layer addresses
- The project's own button groups, labels, colors and columns
- Required text and number fields, and pick lists
- Automatic callsign, time, project name, latitude, longitude and altitude

**New in 1.6.0** (older APKs don't have these; see [CHANGELOG.md](CHANGELOG.md) for what is still untested):

- Photos per button, as the project sets them: none, optional or required
- The ArcGIS token goes only to ArcGIS Online over https. Any other server gets it only after you approve
  that server in a prompt. Choose **Send without token** for public layers

**Not supported yet:** signing in to ArcGIS with a user name, video, resizing photos, picking photos from the
gallery, lines and areas, tracking, and saving captures while offline.

## Build it yourself (developers)

You need JDK 17, the Android SDK, and the **ATAK-CIV SDK**, 5.6.0, 5.7.0, 5.8.0 or 5.9.0, from [tak.gov](https://tak.gov) (free account).

Each ATAK version has its own folder with its own copy of the plugin: `ATAK5.6/`, `ATAK5.7/`, `ATAK5.8/` and
`ATAK5.9/`. Work in the folder for the ATAK you are building for:

1. In that folder, copy `local.properties.example` to `local.properties` and set `sdk.dir`, `sdk.path` and
   `takdev.plugin` for your computer, pointing at that version's SDK. The comments in the file explain each one.
2. Copy `main.jar` from that same SDK to the folder's `app/libs/`.
3. Build and test from that folder: `./gradlew assembleCivDebug testCivDebugUnitTest` (on Windows, `.\gradlew.bat`).

The APK is written under that folder's `app/build/outputs/apk/`. A fix goes into all four folders. An APK you build is signed with a developer key, so it
loads in the developer ATAK that comes with the SDK, not in ATAK from Google Play. Never commit
`local.properties`, `main.jar` or a keystore.
