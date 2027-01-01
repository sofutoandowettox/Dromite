![Dromite — An expressive browser for Android](docs/dromite/cover.svg)

<p align="center">
  <a href="https://github.com/sofutoandowettox/Dromite/releases/tag/v0.21"><strong>Download the Android preview</strong></a> &nbsp; / &nbsp;
  <a href="README.ru.md">По-русски</a> &nbsp; / &nbsp;
  <a href="expressive/native/README.md">Build from source</a> &nbsp; / &nbsp;
  <a href="https://github.com/uazo/cromite">Upstream</a>
</p>

Dromite is an independent Android fork of [Cromite](https://github.com/uazo/cromite). Pick a palette, shape the new tab page around the shortcuts you use, and decide which network filters run in your browser.

**0.21 preview**  |  Android 10+  |  ARM64  |  Chromium 153.0.8010.37  |  `org.dromite.browser`

## A closer look

<table>
<tr>
<td width="34%" align="center"><img src="docs/dromite/style.png" width="270" alt="Mint palette with controls for shape, motion and shortcuts"></td>
<td width="33%" align="center"><img src="docs/dromite/tabs.gif" width="270" alt="A tab card follows a swipe and the remaining cards settle into place"></td>
<td width="33%" align="center"><img src="docs/dromite/search.gif" width="270" alt="Search suggestion animation"></td>
</tr>
<tr><th>Make it yours</th><th>Switch tabs</th><th>Find a page</th></tr>
</table>

*Design illustrations with Russian sample text. Colors and layouts depend on the device.*

- **Personalization** gives you Android's system colors and four custom palettes, three corner styles and three levels of decorative motion. Keep the date, bookmarks and downloads you want on your new tab page.
- **Navigation** includes a wavy loading indicator, animated suggestions, swipe feedback and a tab grid that rearranges as cards close.
- **Ads and trackers** uses [adblock-rust](https://github.com/brave/adblock-rust) with network rules from two [uBlock Origin lists](expressive/native/engine/lists/NOTICE). Import custom rules from TXT files or GitHub and review skipped entries before applying.

The Rust filter covers eligible subresource requests. It does not implement the full uBlock Origin extension, cosmetic filtering or scriptlets. Regular and private tabs share the filter selection. Restart the browser after changing lists.

## New in 0.21

Library brings history, downloads and bookmarks together. Phone menus navigate within one panel. Canvas is now part of Appearance, with system wallpaper colors and individual palettes. The filter catalog, protection descriptions and focused address bar have been refreshed.

## New in 0.20

Dromite Pulse manages inactive tabs. Canvas offers presets and control over the new tab page. The filter catalog supports optional AdAway and EasyPrivacy lists, and opt-in ClearURLs removes selected tracking parameters from supported navigations. The menu and settings have been redesigned.

## Try 0.21

1. Download [Dromite-0.21-arm64.apk](https://github.com/sofutoandowettox/Dromite/releases/download/v0.21/Dromite-0.21-arm64.apk) and compare its SHA-256 with the checksum on the release page.
2. Install the APK on an ARM64 Android device. Dromite uses a separate profile from Cromite.
3. Open **Settings → Personalization** or **Settings → Ads and trackers**.

This experimental build uses a development signing certificate. Updates are manual. A future signing-key change may require a fresh installation. Use a test profile and keep an up-to-date stable browser for sensitive activity.

In 0.17 the frequently visited sites panel collapses when empty, the overflow menu groups related commands and settings expose one Dromite filter panel.

## Inside the fork

| Area | Source |
| --- | --- |
| Android views and themes | [Java UI](expressive/native/ui) |
| Rule compilation and matching | [Rust engine](expressive/native/engine) and [renderer integration](expressive/native/filter.cc.in) |
| Chromium patch queue | [Preparation](expressive/native/prepare.py) and [Android build](expressive/native/android.sh) |
| Verification | [Host checks](expressive/native/tests) and [APK checks](expressive/native/check-ui.py) |

Start with the [build guide](expressive/native/README.md#local-build). The repository contains Cromite's patch set and the Dromite overlay. The Chromium checkout is separate.

## Credits and licensing

Built on [Chromium](https://www.chromium.org/), [Bromite](https://github.com/bromite/bromite) and [Cromite](https://github.com/uazo/cromite). See the [original Cromite README](CROMITE.md), [GPLv3 license](LICENSE), [uAssets notices](expressive/native/engine/lists/NOTICE) and [adblock-rust license](https://github.com/brave/adblock-rust/blob/master/LICENSE). Third-party components retain their respective licenses.
