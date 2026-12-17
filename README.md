# QuickCapture

[![Release v1.5.0](https://img.shields.io/badge/Release-v1.5.0-blue?style=for-the-badge)](https://github.com/jpat-12/ATAK-Plugin-QuickCapture/releases/tag/v1.5.0)

ATAK CIV 5.6 plugin that downloads ArcGIS QuickCapture project definitions and
renders their capture-button interface in an ATAK half-screen dropdown.

## Implemented

- Camera QR scanning inside ATAK
- QuickCapture deep links, ArcGIS item links, bare item IDs, and direct
  `FeatureServer` layer URLs
- Public projects and private projects with a supplied ArcGIS token
- The token is only sent over https: automatically to ArcGIS Online
  (`arcgis.com` and its subdomains), and to any other host (for example an
  ArcGIS Enterprise portal) only after you approve that host in a prompt. Choose
  "Send without token" for public layers. Approvals are cleared with **Clear**.
- Project `dataSources`, `templateGroups`, `templates`, `fieldInfos`, and
  `userInputs`
- Native-style grouped button grid using project labels, colors, and columns
- Required text/numeric inputs and coded-value pickers
- ATAK self-marker geometry and variable substitution for callsign, timestamp,
  project name, latitude, longitude, and altitude
- ArcGIS Feature Service `addFeatures` submission
- Photos per button, as the project's `cameraInfo` sets them: no photo step, optional,
  or required (up to `maxMedia` photos). Photos are taken with the device's own camera
  app and uploaded with `addAttachment` after the feature is created. Layers without
  attachments skip the photo step.
- Last-project restore

## Screenshots

**Project setup and capture buttons**
![Project Setup and Capture Buttons](screenshots/ProjectSetupAndProjectButtons.png)

**Plugin loaded with toast notification and icon placement**
![Plugin Loaded](screenshots/PluginLoaded-FireHazardToastNotificationAndIcon.png)

**Hazard toast notification and icon placement**
![Hazard Toast and Icon](screenshots/HazardToastNotification&IconPlacement.png)

**Manual drop via long-hold with toast notification**
![Manual Drop Long-Hold](screenshots/ManualDrop-LongHold-ToastNotification.png)

**Pop-up information panel**
![Pop-up Information](screenshots/PopUpInformation.png)

## Build

Copy `local.properties.example` to `local.properties` and set the paths for
your environment:

```properties
sdk.dir=/path/to/android-sdk
takrepo.url=...
```

The ATAK SDK (`main.jar`) goes in `app/libs/`. See the ATAK developer guide for
SDK setup details.

Build the debug APK:

```powershell
.\gradlew.bat CivDebug
```

## Remaining Native-Parity Work

Esri OAuth sign-in/token refresh, project image resources, video attachments,
photo resizing (`imageSize`), gallery picks, continuous line/polygon captures, tracking, offline replicas/edit
queueing, and advanced project rules are not yet implemented.
