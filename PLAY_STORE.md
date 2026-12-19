# pintask — Play Store submission notes

Reference for filling in the Google Play Console listing. Nothing here is code; it's the
copy and answers to have ready.

## Build artifacts

- Phone: `./gradlew :app:bundleRelease` → `app/build/outputs/bundle/release/app-release.aab`
- Wear: `./gradlew :wear:bundleRelease` → `wear/build/outputs/bundle/release/wear-release.aab`
- Upload both under the **same** Play app (they share `applicationId com.hpnightowl.pintask`).
  Wear uses a higher `versionCode` (11) than phone (10), as Play requires. Both ship as
  `versionName 1.0.0`.
- **Version codes are burned on upload and can never be reused.** Play refuses any code less
  than or equal to one already uploaded to *any* track, including internal testing and drafts
  that were never rolled out. There is no way to delete an uploaded artifact or reclaim its
  code — always bump, never try to reuse. Codes 1 and 2 are already spent on this app, which
  is why the first public build is 10/11.
- **Never delete the app to start over.** Play permanently retires the package name; you could
  never publish `com.hpnightowl.pintask` again.
- **Check the certificates before uploading.** Both artifacts must be signed with the same key,
  and neither may carry the Android debug key — a release build type pointed at the debug
  signing config has slipped in once already:

  ```bash
  apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk
  apksigner verify --print-certs wear/build/outputs/apk/release/wear-release.apk
  ```

  The `release` GitHub Actions workflow fails the build on either problem.
- Signing: create `keystore.properties` from `keystore.properties.example` and a release
  keystore before building release. Enroll in Play App Signing; keep `mapping.txt`
  (`app/build/outputs/mapping/release/`) for each upload for crash de-obfuscation.

## Store listing copy

**App name:** pintask

**Short description (≤80 chars):**
Pin your task lists to the notification shade. Check off without opening an app.

**Full description:** (use the marketing copy already written for the project — it is within
Play's 4000-char limit). Mention recurring tasks — it is the headline 1.1.0 feature.

### Release name (Play Console, internal, ≤50 chars)

Not shown to users; it only labels the release in the console.

```
1.0.0 (10) — initial release
```

### 1.2.0 (phone 13, wear 14)

Release name:

```
1.2.0 (13) — share to pintask
```

Release notes (under 300 chars):

```
New: add tasks from any app.
• Share text or a link → "Add to pintask"
• Select text anywhere → "Add to pintask" in the menu
Pick the list in a small card without leaving the app you're in. Still no account, no server and no network permission.
```

### Release notes (user-facing, ≤500 chars per language)

Play counts characters per language and the limit is hard. This is 443.

A first release has no changes to report, so the notes introduce the app instead of listing
fixes — nobody has a previous version to compare against.

```
First release.

Pin a task list to your notification shade and tick things off without opening the app.

• Recurring tasks — every day, or on the weekdays you choose
• Due dates, with a reminder the day before
• Priorities, labels and a compact quick-list layout
• Wear OS — view your pinned lists and tick tasks from your watch
• Encrypted backup and restore to any location you pick
• No account, no server, no ads, and no network permission
```

Shorter alternative (240 chars) if you would rather the listing carry the detail:

```
First release.

Pin your task lists to the notification shade and check them off without opening the app.
Recurring tasks, due-date reminders, a Wear OS companion, and encrypted backups.
No account, no server, no ads, no network permission.
```

Release notes are optional on Play, but leaving them blank on a first release wastes the one
place a browsing user reads plain prose about the app.

Full history is in [CHANGELOG.md](CHANGELOG.md).

## Data safety form

- Does your app collect or share any user data? **No.**
- Data processed ephemerally? No collection at all.
- All storage is on-device; optional backups are encrypted and written only to a
  user-chosen destination (user-initiated file placement, not developer collection).
- No advertising or analytics SDKs.

## Permissions declaration

- `POST_NOTIFICATIONS` — core feature: renders pinned task lists as checkable notifications.
- `RECEIVE_BOOT_COMPLETED` — re-pins the user's notifications after a device reboot, and
  catches up the recurring-task rollover for any midnight that passed while powered off.
- No network/`INTERNET` permission is requested.
- No exact-alarm permission: recurrence uses WorkManager, not `AlarmManager`, so no
  `SCHEDULE_EXACT_ALARM` declaration or Play exemption form is needed.

## Content rating

- Expected: **Everyone**. No ads, no user-to-user content, no data collection, not directed
  at children specifically but safe for all ages.

## Privacy policy

- Host `PRIVACY_POLICY.md` at a public URL (e.g. GitHub Pages) and link it in the listing.
  Play requires a reachable privacy-policy URL.

## Listing assets

Committed under `docs/store/`, all captured or generated from the real app rather than mocked:

| Asset | File |
| --- | --- |
| Feature graphic (1024×500, no alpha) | `docs/store/feature-graphic.png` |
| Screenshots (1080×2424) | `docs/store/screenshots/` |

Play requires 2–8 phone screenshots; five are provided, with the notification shade first
because it is the one thing no other task app does.

To regenerate:

```bash
# Feature graphic — uses the app's own fonts and mark, so the listing matches the product.
python3 tools/generate_feature_graphic.py docs/store/feature-graphic.png

# Screenshots: seed realistic content, then capture. Needs a running emulator.
./gradlew :app:installDebug
python3 tools/seed_demo_data.py dark seed.pb
adb push seed.pb /data/local/tmp/seed.pb
adb shell "run-as com.hpnightowl.pintask.debug sh -c 'cat /data/local/tmp/seed.pb > files/datastore/pintask_data.preferences_pb'"
adb shell am force-stop com.hpnightowl.pintask.debug
```

Before capturing, put SystemUI into demo mode so the status bar is clean and reproducible:

```bash
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 0930
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false
adb shell am broadcast -a com.android.systemui.demo -e command network -e wifi show -e level 4 -e mobile hide
adb shell cmd overlay enable com.android.internal.systemui.navbar.gestural   # slim nav pill
```

## Wear OS screenshots — capture on the real watch

Play lists the Wear artifact under its own form factor with its own screenshot set, so these
are required to publish the watch app.

**Capture them on the real paired watch, not on an emulator.** Two emulators can only exchange
Data Layer items if the phone image ships Google Play Services *and* the pair has been joined
through the Wear OS companion app, which needs a Google sign-in. An AOSP phone image has no
Play Services at all, so the watch app will only ever render its "Phone not connected" state —
which is not a listing screenshot.

With the watch paired to the phone and Wi-Fi debugging enabled on the watch
(Settings → Developer options → Debug over Wi-Fi):

```bash
adb connect <watch-ip>:<port>
adb -s <watch-ip>:<port> shell am start \
    -n com.hpnightowl.pintask/com.hpnightowl.pintask.wear.WearMainActivity
adb -s <watch-ip>:<port> exec-out screencap -p > docs/store/screenshots/wear-1-tasks.png
```

Worth capturing: the pinned task list with a few real tasks, and one with a task ticked off.

Play's Wear requirements: at least one screenshot, 1:1 aspect ratio, 384×384 to 1080×1080.

## Still needed (manual, outside code)

- A promo video is optional and not provided.

## App icon

Generated from the pintask logo (pushpin + check) by `tools/generate_launcher_icons.py`,
which re-runs from the source artwork for both modules:

```bash
python3 tools/generate_launcher_icons.py --store-icon docs/brand/play-store-icon.png
python3 tools/generate_launcher_icons.py --res wear/src/main/res
```

The source artwork is `docs/brand/logo.png`; the script defaults to it.

- Adaptive icon (`mipmap-anydpi`): flat `#0A131C` background layer, mark as the foreground,
  plus a `<monochrome>` layer so Android 13+ themed icons work. The monochrome layer is a
  vector (`res/drawable/ic_launcher_monochrome.xml`), not per-density PNGs — the system
  recolours it against a solid backdrop, where a downscaled outline reads as almost nothing.
- The mark is scaled by its bounding *circle*, not its bounding box — it is a wide shape,
  and only a 66dp circle of the 108dp canvas is guaranteed visible under a round mask.
- Legacy raster icons are still generated for API 24–25, which predate adaptive icons.
- The mark is re-inked to `#B7A9F0` for the icon only. The logo's own `#585096` is about
  2.5:1 against the backdrop and reads as a faint outline at 48dp; change `INK` in the
  generator to go back to it.
- `docs/brand/play-store-icon.png` is the 512×512 listing asset.
- The notification status-bar icon (`ic_pin_small`) is the pintask mark redrawn as a solid
  silhouette: status-bar icons are flattened to one colour at ~24dp, so the logo's thin
  outline had to become three solid masses plus a 3dp check stroke to survive. It is a
  vector, hand-authored rather than generated.
