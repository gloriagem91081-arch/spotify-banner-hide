# Spotify Slow Connection Banner Hide

[繁體](README.md) | [简体](README.zh-CN.md) | [English](README.en.md)

[![LSPosed](https://img.shields.io/badge/LSPosed-API%20101%2B-green)](https://github.com/LSPosed/LSPosed)
[![Android](https://img.shields.io/badge/Android-8.0%2B-blue)](https://www.android.com)
[![License](https://img.shields.io/badge/License-MIT-yellow)](LICENSE)
[![Version](https://img.shields.io/badge/Version-1.10-orange)](#changelog)

An LSPosed module that does one thing: hide the "Slow connection" banner Spotify shows at the bottom when the network is slow, so the bottom navigation bar returns to its native position, flush with the screen edge.

When the network slows down while listening, a banner pops up at the bottom and pushes the whole interface up. It takes up space, lifts the navigation bar, and looks wrong. This module removes it completely — no blank space left behind, no spacing changed — restoring the interface to exactly how it looked before the banner appeared.

## Features

- **Hides the banner text**: Intercepts "Slow connection" and its localized variants so the message never shows.
- **Collapses the reserved height**: The banner container's height is synchronously collapsed to 0, so the bottom navigation bar is no longer pushed up and the native layout is restored.
- **No flash**: The container is collapsed within the same frame it appears.
- **Touches only the banner itself**: Spacing, margins, and alignment of every other element are left alone. Restoration uses the original layout parameters; no invented values.
- **Spotify only**: The scope is only `com.spotify.music`; no other app is affected.
- **Does not touch account or permissions**: No ad blocking, no Premium unlock, no playback-permission changes, no account-state changes. It only hides one UI banner; Spotify's servers see nothing abnormal.

## How it works

Spotify uses a Compose UI, so the banner text does not go through the usual `TextView.setText`; it is read through resource channels such as `Resources.getString`. The module therefore intercepts several paths:

1. **Resources strings**: Hooks all overloads of `Resources.getString / getText / getQuantityString / getQuantityText` and returns an empty string when the value contains "Slow connection" or its localized variants. Compose's `stringResource()` goes through this path.
2. **Toast and TextView**: Hooks `Toast.makeText` and `TextView.setText`; matching banner text is not displayed and its container is collapsed.
3. **Synchronous container collapse**: The slow-connection banner lives in its own layer below the navigation bar (`limited_experience_indicator_container`, measured at 82px tall). Removing the text alone is not enough — the height remains and the navigation bar stays lifted. The module hooks `View.onAttachedToWindow`, `View.setVisibility`, and `View.setLayoutParams` so that as soon as the container appears it is synchronously set to `GONE` with height 0 and top/bottom margin and padding cleared, before drawing. A periodic check runs as a fallback.
4. **Native layout restoration**: Before collapsing, each view's original visibility, height, margin, and padding are saved and restored item by item when the text disappears, returning to the native interface from before the banner.

## Installation

1. Download the APK from Releases and install it.
2. Open LSPosed Manager and enable "Spotify Slow Connection Banner Hide".
3. Tick **Spotify** (`com.spotify.music`) in the scope — only this one, nothing else.
4. Force-stop Spotify and reopen it.
5. When the network is slow and the banner would normally appear, confirm there is no banner at the bottom, the navigation bar is flush with the screen edge, and there is no lift or flash.

After updating the module, force-stop and reopen Spotify the same way. No phone reboot is needed.

## Scope

| App | Package | Notes |
| --- | --- | --- |
| Spotify | `com.spotify.music` | The only scope; must be ticked |

Do not expand the module's scope to the system framework or other apps. There is no need, and it may cause unexpected UI problems.

## Compatibility

- **Android**: 8.0 (API 26) and above.
- **Framework**: LSPosed API 101+ (module targetApiVersion 102); official LSPosed works.
- **Spotify**: Compose UI versions. Tested on MIUI 13 / Android 12 with the current Spotify version: banner text, reserved height, and flash are all resolved, and the navigation bar's bottom edge sits back at the screen bottom.
- If a future Spotify update renames the banner container or changes the text channel, the module may stop working and its interception targets will need updating. Failure only means the banner reappears; playback is unaffected.

## Recommended companion

- **Spotify Immersive** (`io.github.dsavdai.spotifyimmersive`): Immersive status bar on the now-playing screen for a cleaner interface. It shares the Spotify scope with this module, does not conflict, and works well together. Search for it in the LSPosed module repository.

## FAQ

**The banner text is gone, but the bottom is still lifted**
Older versions only removed the text without collapsing the container. Update to v1.9 or later, which collapses the container height as well.

**The banner appears for an instant before disappearing**
Polling-based collapse was half a beat too slow. v1.10 switches to synchronous collapse: the container is collapsed the moment it appears, without waiting for the next check. Force-stop and reopen Spotify after updating.

**Installed but not working?**
Check in order: is the module enabled, is Spotify ticked in the scope, and did you force-stop and reopen Spotify? If it still does not work, check this module's records in the LSPosed log to confirm `loaded` and each hook were loaded, and whether synchronous-collapse records appear when the banner shows. No records mean Spotify's banner implementation has changed in your version; please report with your Spotify version number and logs.

**Will my account be banned?**
This module only hides a local UI banner. It does not block ads, unlock Premium playback permissions, or change account state, so the server sees nothing abnormal. It is different in nature from unlock-type modules. However, the risk of using any Xposed module is borne by the user; see the disclaimer.

**Does it affect playback or audio quality?**
No. The module does not touch playback, network, or account logic; it only handles the banner's text and container height.

**Do I need to reboot the phone?**
No. After installing or updating, force-stop Spotify and reopen it.

## Building

Requires JDK 17, Android SDK build-tools (d8/aapt/zipalign/apksigner), android.jar, and the libxposed API jar:

```bash
export ANDROID_JAR=/path/to/android.jar
export LIBXPOSED_JAR=/path/to/libxposed-api.jar
export KEYSTORE=/path/to/keystore.jks KEY_ALIAS=k KEYSTORE_PASS=... KEY_PASS=...
./build.sh
```

## Changelog

- **v1.10**: Synchronous banner-container collapse; fixes the lift flash.
- **v1.9**: Located the banner container `limited_experience_indicator_container`; collapses its 82px reserved height so the navigation bar returns to the screen edge.
- **v1.8**: Navigation-bar baseline-height collapse.
- **v1.4**: Renamed to "Spotify 連接提示隱藏".
- **v1.3**: Expanded interception to Resources strings for the Compose UI.
- **v1.1**: Container-height collapse with native spacing restoration.
- **v1.0**: First release; Toast/TextView text interception.

## Disclaimer

This module is for personal learning and UI customization. It is not affiliated with Spotify or its affiliates, and is not authorized or endorsed by them. The module only hides a local UI banner; it provides no Premium benefits and does not modify account subscription state or server-side permissions. Any consequences of using this module (including but not limited to app malfunctions and account risk) are borne by the user. Please comply with Spotify's terms of service and support a legitimate subscription.

## License

MIT
