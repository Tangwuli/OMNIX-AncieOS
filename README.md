# OMNIX · AncieOS SpaceCore Probe

A minimal Android test application for evaluating the SpaceCore SDK integration path used by the OMNIX AncieOS project.

## Current behavior

- Starts with a diagnostic UI without initializing SpaceCore automatically.
- Allows manual SDK initialization.
- Can select an APK, install it into the SpaceCore sandbox, launch/stop it, and query installed applications.
- Records the last startup/initialization stage and captures uncaught Java exceptions.

## Build prerequisite

The SpaceCore SDK AAR is not committed to this public repository because its redistribution terms have not yet been verified. Obtain a properly licensed copy and place it at `app/libs/SpaceCore-SDK.aar` before building.

Build with Android Gradle Plugin 8.9.2 and Android SDK Platform 35:

```sh
gradle assembleDebug
```

## Project status

This is an integration probe, not the finished AncieOS launcher or runtime. Device compatibility and SDK initialization must be validated on target devices before relying on it.
