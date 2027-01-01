# Dromite 0.21 for Android ARM64

On phones, Library groups history, downloads, bookmarks and available recent tabs.
Submenus use the current panel at widths below 600 dp. Appearance now contains
Canvas, including a system color toggle and individual palette choices.
Android 12 and later supply the system accent colors. Filter descriptions and
the GitHub catalog now use the same themed surfaces as settings.

## 0.20

The standard phone page menu keeps History, Downloads and Bookmarks at the
top level. More tools holds tab grouping, recent tabs, bookmark all,
extensions, quick deletion, view source and exit when available.
New tab customization already lives there. The compact layout depends on
the native More tools entry. Other menu modes retain their existing actions.

Settings groups Canvas, Ads and trackers and Pulse under Dromite.
Run python tests/compact_menu.py with a Java 17+ JDK to exercise the
menu transformation. Verify native submenu actions on a phone separately.

## 0.19

In Ads and trackers, open Catalog to select [AdAway](https://github.com/AdAway/adaway.github.io)
and the [EasyPrivacy third-party server list](https://github.com/easylist/easylist/blob/master/easyprivacy/easyprivacy_trackingservers_thirdparty.txt).
These optional sources download only on request. Confirming replaces the GitHub
selection and retains TXT rules. Unchecking a custom URL removes it from the
selection. Keep a copy to add it back. The merged custom group has one switch.
Restart to apply network rules. Counts refer to accepted lines before Rust compilation.

ClearURLs is an independent opt-in subset of [global tracking parameters](https://github.com/ClearURLs/Rules).
It handles explicit HTTP(S) URLs in TabImpl.loadUrl without POST data.
Page-internal navigation, redirects, provider-specific rewrites and scriptlets
are outside this hook. Recognized signed and authorization queries are skipped.
Disable it for links that require the original query.

Dromite Canvas adds Lotus, Forest and Focus presets. Each replaces the draft.
Fine-tune the colors, shape, motion, date card, clock face, search field
and shortcuts before saving. Existing choices are preserved on upgrade.

## 0.18

This Chromium 153.0.8010.37 fork uses the application ID org.dromite.browser.
Cr Labs (org.cromite.express) and Dromite use separate profiles. The local
build uses the same developer key. The source APK emitted directly by
Chromium uses a different signer. Use the packaged APK for local installs.

## Dromite Pulse

Open Settings → Dromite Pulse. Balanced is the default. Eligible hidden
regular tabs can freeze after 15 minutes, or 5 minutes with Android Battery
Saver active. Saver uses 5 minutes. Performance stops the Pulse scheduler
and releases its own freezes. Chromium and Android retain their own policies.

Checks run in batches of 12 while a regular tabbed activity is resumed.
The first pass starts after 12 seconds, then about once a minute. Pulse
uses the Chromium performance graph and proactive discard eligibility
checks. Pinned tabs, media, capture, WebRTC, edited forms, postbacks,
related windows and active locks are among the exclusions. Android
automatically thaws visible pages. The bridge avoids Cromite's broader
WebContents Java freeze path, which also stops service workers.

Unloading is opt-in. Under system memory pressure, Pulse probes one of
its frozen tabs per pass. The pressure flag or available memory at most
125% of the Android low-memory threshold triggers a check. A candidate
must have been hidden for 30 minutes and use at least 96 MiB of estimated
private memory. The callback rechecks ownership, WebContents identity,
visibility, activity, page guards and pressure. A discarded page will
reload and can lose unsaved state not detected by Chromium.

The panel lists normal tabs in batches of eight. Tap a tab to request
a private-memory estimate from Chromium. A dash means no estimate is
available. No tab titles, URLs or measurements are saved by Pulse.
Run python3 expressive/native/tests/pulse.py inside CrLabsAndroid after
apply-ui.py. The scheduler test uses a host JVM with simulated time,
pressure and JNI. It does not measure phone performance.

## Home and menus

Version 0.17 collapses the frequently visited shelf after measurement when
there are no visible tiles. The child grid remains attached so it can fill
later. The overflow menu uses connected groups and the main settings XML
omits the old AdBlockPreferences entry. Run tests/shelf.py in CrLabsAndroid
after applying the overlay to check empty, populated and hidden states.

## Wireless deployment

After successful packaging and checks, package-ui.ps1 runs install-wireless.py
only when .local/dromite-target.sha256 is present. This local opt-in contains
the fingerprint of the enrolled Pixel, never the temporary pairing code.
Remove the opt-in to stop automatic Dromite updates without changing ADB.
Keep wireless debugging enabled and the PC and phone on the same trusted
Wi-Fi network during deployment. ADB discovers the current TLS endpoint
over mDNS. The script pins the transport, updates the existing package
with install -r and checks the installed base APK against the local SHA-256.
An offline phone skips installation. Run the installer with the verified
APK path after reconnecting. There is no background queue.

## Personalization

Version 0.16 adds Settings → Personalization. StylePanel previews a local
draft. Done writes one application-wide dromite.style.v1 integer. Closing
discards the draft, including a pending reset. The original theme is zero.
StyleOptions stores the palette in bits 0–2, corner mode in 3–4, decorative
motion in 5–6 and hidden clock, bookmarks and downloads in bits 7–9. Bits 10 and 11 hide the search field and dial.
Each custom palette has separate light and dark accents. Theme.apply
refreshes attached Dromite views via weak callbacks. Keep the callback
strongly referenced by its owning view or layout listener during use.

Motion applies to Dromite decoration and respects Android's animator
setting. Native navigation, site animations, system dialogs and Chromium
compositor transitions remain independent. Incognito keeps its own colors.
The toolbar remains available with the home search field hidden.

Run tests/StyleOptionsTest.java with ui/StyleOptions.java on a host JVM
with assertions enabled. Check save, cancel, rotation, large fonts and
existing tabs on an Android device separately.

## New tab and feedback

Version 0.15 uses the on-primary tone for the clock hands and hour marks,
allows the search and shortcut rows to grow for large text and adapts
private-tab card corners to the row orientation. dromite_feedback.py adds
five white vector notification icons to chrome_java_resources.gni. The
system owns the notification layout. Dangerous downloads keep the original
Chromium warning. Snackbar changes leave the native drag handlers and
accessibility timeouts in place. Run tests/feedback.py in CrLabsAndroid.

## Actions and tab groups

Version 0.14 installs dromite_actions.py. The list inside a context menu
moves on attach so the popup anchor stays under Chromium control. Prompts
keep their original button placement, text spans and native delegates.
Active downloads use tabular figures and press feedback on their controls.
The tab group drop target animates its label without scaling the hit area.
Run tests/actions.py in CrLabsAndroid to check the installed overlay, XML
and group target transitions with a stub animator on the host JVM.

## Browser panels

Version 0.13 adds dromite_panels.py to apply-ui.py. The phone find bar
keeps Chromium's result counter and accessibility announcements. Previous
and next share a split background that mirrors in RTL. Bookmark selection
uses a cached tonal layer over the existing background. Site information
keeps the original icons and skips neutral badges for tinted warnings.
Run python3 expressive/native/tests/panels.py in CrLabsAndroid to check
overlay stability, find control labels and site info tint hooks.

## Tab switcher and navigation

The 0.12 overlay in dromite_motion.py is applied by apply-ui.py. The
compositor uses elapsed milliseconds for toolbar swipe smoothing, a dynamic
gap and distance-dependent settling from the displayed position. Gesture
thresholds and Chromium navigation callbacks are retained. The bubble
changes apply to in-page history gestures only. Android system navigation
and predictive back animations are owned by the platform.

The native hub coordinates thumbnail zoom, corner rounding and toolbar
position. Grid dismissal tilts with horizontal travel and clears rotation
when a card is released. The press feedback in settings runs on the icon
background without staging headings on scroll. Shared-axis animations
use shorter travel in settings and other activities using these resources.

Run tests/motion.py in CrLabsAndroid after installing the overlay. It checks
the installed interpolation code on a host JVM, plus XML and reset hooks.
On device, test repeated reversals and cancellation at both toolbar positions,
incognito, grouped tabs, disabled animations, font scaling and RTL. Check
actual frame time with a device trace before drawing performance conclusions.

## Filter controls

Open Settings → Security → Ads and trackers. The switches show the saved selection.
Restart to apply appears only while a change is pending. GitHub edits
the link group and TXT opens the document picker. At larger font sizes
the actions stack when there is insufficient space for two columns.
The trash action still requires confirmation. List limits are shown
on import errors. The review dialog counts skipped entries.
Both lists default to on. Restart only after saving open work. The restart
action requires confirmation. All regular and private tabs share the setting.
Turning off this switch controls only the Dromite Rust filter.

The browser reads dromite.network_lists.v1 on startup. It forwards a numeric
mask via dromite-filter-mask to Android renderer processes. The values are
0 for off, bit 1 for ads, bit 2 for privacy and bit 4 for custom rules. The off path skips throttle
creation. Each renderer lazily loads the corresponding combined snapshot,
keeping cross-list exceptions in the same engine. A full browser restart
prevents old renderers from continuing to use a previous setting.

## Imported lists

Select up to six UTF-8 files through Android or enter up to six public
GitHub file links, one per line. Only github.com blob/raw and
raw.githubusercontent.com HTTPS paths are accepted. No credentials, query
strings or redirects. The Android downloader contacts GitHub only on request.
Submitting saved links again refreshes the group. Confirming replaces that
source and enables the combined custom group. Existing other-source lines are
carried over. Limits are 4 MiB read, 1 MiB normalized and 30,000 unique lines.
Preflight counts may exceed the number of rules understood by adblock-rust.
Only basic network rules and exceptions are supported. Import trusted lists.
Conditional sections, cosmetic rules, scriptlets and regex-only lines are skipped.
On Apply, a worker calls Rust through JNI to compile the normalized text.
A successful write is renamed into a private .v1.dat file before committing
the revision. Deferred native startup prepares a missing cache for active
0.8 imports. Each renderer receives read-only descriptors for the immutable
text and optional DAT, both pinned for its lifetime. Only locally generated
data can be a DAT. A renderer restores the mapped cache on first use and
falls back to TXT if absent, over 16 MiB or rejected by adblock-rust.
Keep these mappings alive and never truncate or overwrite a published file.
Restart after changing the selected lists.

## Omnibox and toolbar

apply-ui.py calls dromite_omnibox.py to install eight Android vectors, the
phone field radius and focus stroke, and suggestion styling. The typed
text, Chromium security indicators, keyboard selection, URL direction,
completion actions and ranking stay on the original code paths. The
existing dropdown alpha controls scale as well. Attach uses the current
fraction and detach restores identity. Full-color favicons and large
artwork bypass the small icon tint. Incognito uses a fixed violet tone.

Run tests/omnibox_views.py in CrLabsAndroid after applying the overlay.
It checks the vector references and runs the reveal and recycling logic
in a host JVM. tests/omnibox_preview.py renders illustrative layouts
from the same path data in light and dark colors. On device, check focus
and cancellation with top and bottom toolbars, fast edits, RTL, keyboard
selection, large fonts, incognito, real favicons and reduced motion.


MatchTermInString passes normalized UTF-16 to dromite_offsets on Android ARM64.
The Rust matcher scans groups of eight candidates and returns overlapping
positions in the first 2048 code units. Ranking, URL display, networking
and other suggestion providers stay in Chromium. The output buffer has an
extra slot for the empty query. tests/omnibox_bench.cc compares the two
implementations on synthetic local history. Build engine/src/omnibox.rs
with rustc --edition 2021 --crate-type staticlib -C opt-level=s -C panic=abort
and link the resulting archive into the C++20 harness with -O2 -ldl -lpthread.
Run cargo test --release -- --include-ignored --nocapture in engine for
the DAT microbenchmark. Host timings do not establish device performance.

The standard Android toolbar draws a 9 dp wave using Chromium progress and
foreground color. The alternate composited progress feature retains Chromium
rendering. The wave mirrors for RTL, settles at completion and stops animating
when system animations are disabled. Run tests/wave_preview.py with a JDK
and FFmpeg for the desktop geometry check and two-theme GIF.

## Compact phone build

The Android XR feature module is omitted. The APK deflates libchrome.so and
sets extractNativeLibs so the Android package manager extracts it at install.
This reduces download size but can increase total installed storage. Check
launch and installed storage on a device before distribution.

## Local packaging

For a first build use the Chromium output at
`/work/chromium/src/out/CrLabs/apks/ChromePublic.apk` on a separate test
device or Android profile without Dromite installed. You can sign your own
copy with your own Android key. Keep it for subsequent upgrades. The
maintainer's private key and the 0.17 reference build are not in Git.

The following step is for the maintainer's existing checkout only.
On Windows run `pwsh -File expressive/native/package-ui.ps1` after a successful
build. This exports ChromePublic.apk from CrLabsAndroid and signs a new copy
at .local/Dromite-0.21-arm64.apk. It verifies the package, version, certificate
digest and 16 KiB zip alignment. The local 0.17 APK provides the signing and provider baseline. check-ui.py checks layouts and classes, icons,
preferences and filter keys. These checks do not establish device behavior.
Keep the keystore private. The public 0.17 artifact is a development preview.

For UI iterations from the project root, run dromite.py and apply-ui.py
with python3 in CrLabsAndroid before autoninja. dromite.py installs Android
branding, filters and launcher assets. It uses gdk-pixbuf-thumbnailer for
density-specific PNGs. The SVG is the source for both adaptive icon layers.
apply-ui.py registers the Java views and installs the settings and startup hooks.
Rebuild the ARM64 archive if the Rust code, ABI or lists change.

## Network filtering

The queue drops all six Eyeo patches and removes the remaining extension
dependency. The independent Bromite subresource blocker stays unchanged.
The renderer calls adblock 0.14.0 through a single C ABI function. The
request uses the initiator origin, destination type and HTTP method.
HTTP(S) subresources and their redirects are eligible. Frame loads,
opaque initiators and browser-side requests are outside scope. Empty
destinations are approximated as XHR. This is not a full uBO implementation.

The two original GPL-3.0 lists from [uAssets](https://github.com/uBlockOrigin/uAssets/tree/99329de649a692939b8442a2e023e3abd75edef6/filters)
are under engine/lists alongside their license. Cargo compiles supported
network rules into three serialized snapshots. Conditional blocks are skipped.
Cosmetic rules, scriptlets, resource substitutions, parameter stripping,
and live updates are not implemented. Only the engine's
block decision is used, including exceptions. A redirect rule that also
blocks may therefore leave a resource missing. Each renderer initializes
one shared engine at first eligible request. No URLs are logged.

## Local build

Use PowerShell 7.4+, Python 3.11+, Rust with aarch64-linux-android and
Android NDK 28.2.13676358. Run commands from the repository root.
Use a checkout with LF line endings and install gdk-pixbuf-thumbnailer
with SVG support in WSL. Create .local/android-source before step 1.
The scripts assume a dedicated WSL distribution named CrLabsAndroid.

1. Use Chromium b75a5a95ea1a1b55bdbfd6d9f42d47be7507fb8b and copy the
   original chrome/renderer/url_loader_throttle_provider_impl.cc and
   chrome/renderer/BUILD.gn as .local/android-source/url_loader_throttle_provider_impl.cc
   and .local/android-source/chrome_renderer_BUILD.gn with LF endings.
   prepare.py verifies both SHA-256 digests.
2. Run `pwsh -File expressive/native/build-engine.ps1`. This checks the
   engine on the host, builds an Android archive, isolates runtime symbols
   with the NDK, checks linking and emits .local/android-no-eyeo.
3. In the dedicated CrLabsAndroid Ubuntu WSL instance use /work/depot_tools
   and /work/chromium/src at the pinned revision, with an unmanaged src
   solution and target_os = ["android"] in /work/chromium/.gclient.
   Install Chromium build/install-build-deps.py --android and mark success
   with /work/deps.ready. The /work markers belong only to this checkout.
4. Run `wsl.exe -d CrLabsAndroid -- bash expressive/native/android.sh`.
   The script checks out dependencies, runs hooks, applies the queue,
   compiles the final ARM64 archive using build-bti.sh, generates GN files
   and builds with four jobs. Chromium requires BTI for every linked object.
   The Windows NDK archive is only a local check. The WSL script uses the
   pinned Chromium Rust compiler to rebuild std and the engine with BTI,
   verifies the ELF property and checks the linker with -z force-bti.
   To refresh just this archive, run bash expressive/native/build-bti.sh
   from the Cromite root in CrLabsAndroid before resuming autoninja.
   It resumes previously
   applied patches only if their digests match. Do not reuse markers on
   a different checkout. First-run logs are in /work/android.log,
   /work/deps.log and /work/chromium/checkout.log.

The first build omits PGO, ThinLTO, linker maps and debug symbols. Compare
startup, RAM, APK size and page load times before adopting release flags.
The Windows volume needs room for the expanding WSL disk. The script checks
for 45 GiB free between major stages, not continuously.
