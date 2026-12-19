# Devlog — Kotlin Multiplatform and the water tracker

A working log of the multiplatform rewrite and the water-tracker feature built on top of it:
what changed, why, and the problems hit along the way. Written for whoever (human or Claude)
picks this branch up next. User-facing changes are in [CHANGELOG.md](CHANGELOG.md); this is the
"how we got there" version.

Branch: `feature/water`, based on `feature/kmp`. Roadmap, in order, each as its own Play release:
**Kotlin Multiplatform groundwork (1.3.0) → water tracker (1.4.0) → Drive sync (1.5.0)**.

## Why multiplatform at all

The ask was: add a water tracker, with on-device-encrypted sync to Drive, "in a post-quantum
secure way," and turn pintask into a Kotlin Multiplatform project along the way. Decisions made
up front (see git history / chat log, not repeated here):

- Targets: Android (unchanged), desktop (new), iOS (new, compiled only on a Mac).
- Sync transport: Drive `appDataFolder` over OAuth, hand-rolled client-side encryption — not
  planned yet, that's release 3.
- Crypto stance: keep the existing symmetric design (AES-256-GCM + HKDF-SHA256) for the backup
  format. If a public-key exchange is ever needed for sync, use hybrid X25519 + ML-KEM-768
  (post-quantum) rather than plain X25519. Nothing public-key exists yet — there's nothing to
  attack by not having it, and it's cheaper to add when sync is actually designed.
- Ship one feature per Play release, in order, rather than one giant multiplatform-plus-features
  branch.

## Phase A — extract `:shared` (commit `628d51f`, 1.3.0)

Moved the platform-neutral core into a new KMP module, with **no visible change** to the shipped
app:

- `:shared` holds the data model, `Repeat`/`DueDate` rules, `BackupCrypto` (now
  [cryptography-kotlin](https://github.com/whyoleg/cryptography-kotlin) instead of Google Tink,
  so it can run outside the JVM/Android), `RestorePreview`, and the `TaskRepository` interface.
- Built with AGP's `com.android.kotlin.multiplatform.library` plugin (the newer KMP-native
  Android library plugin, not the classic `kotlin("multiplatform")` + `com.android.library`
  pair) — targets Android, desktop JVM, and iOS (arm64 + simulator arm64).
- Kotlin bumped 2.2.10 → 2.4.21 (needed for the KMP plugin and Compose Multiplatform 1.13).
- Dates switched from `java.time` to `kotlinx-datetime`, since `java.time` isn't available on
  iOS or in common code.

### Problems hit

- **R8 missing `ZoneRulesProvider`.** `kotlinx-datetime` still touches `java.time.zone` classes
  that don't exist on older Android, and R8 flagged them as missing. Fixed with a `-dontwarn`
  (the class is actually unreachable at runtime on the paths pintask uses).
- **R8 would rename the cryptography-kotlin ServiceLoader file.** cryptography-kotlin looks up
  its JVM provider via `META-INF/services`, keyed by class name; R8's default obfuscation would
  rename the class without updating the service file. Added a `-keep` rule for
  `CryptographyProviderContainer` and its implementations.
- **Spotless filename check.** `standard:filename` failed on a file named `RestoreMerge.kt`
  (didn't match its top-level declaration name) — renamed to `RestorePreview.kt`.
- **`TimeZone.currentSystemDefault()` deprecated** in the kotlinx-datetime version pulled in —
  switched to `TimeZoneContext.System.currentTimeZone()` (note: needs the parentheses, it's a
  property read through a method, easy to typo).
- **"Filename too long" from `git add`.** `shared/build/` produced paths that tripped Windows'
  path-length limit under `git add -A`. Added `shared/build` to `.gitignore` (should have been
  there from the start, just hadn't existed before).

Verified: 39 shared tests (desktop + Android host), full app test suite, lint, spotless, and a
minified release build tested by hand on the emulator — share → Inbox, backup, delete, restore
with a backup created pre-migration (decrypts fine; the `.ptbk` format didn't change, only the
crypto library producing/consuming it).

## Phase B — shared UI and a desktop app (commit `e9dbc7a`, 1.3.0)

Moved the Compose screens into a new `:shared-ui` module (Compose Multiplatform 1.13) and added
a runnable desktop app. Android still looks and behaves the same.

- `:shared-ui`: theme, components (`Pill`, `TaskRow`, `RepeatPicker`), the Home/Editor/
  Share/Settings screens, their ViewModels, and `PintaskApp` (theme + navigation, with
  type-safe `@Serializable` routes via JetBrains' multiplatform `navigation-compose`).
- `:desktopApp`: a `Window` around `PintaskApp`, its own `DataStore` file under the OS's
  app-data directory (`%APPDATA%\pintask`, `~/Library/Application Support/pintask`, or
  `$XDG_DATA_HOME/pintask`).
- An iOS `MainViewController()` entry point in `:shared-ui`, for an Xcode shell to host — written
  but **never compiled**, since this machine is Windows. Treat it as unverified until it's built
  on a Mac.
- Platform injection: a small `AppServices` class (repository, `PinnedListNotifier`,
  `CoroutineScope`) is built once per process and handed down via `LocalAppServices`. Android
  work that has to run after a write (Wear push, reminder scheduling) goes through a
  `TaskDataListener` the platform supplies; desktop/iOS pass no-ops.
- Compose resources: strings/fonts/icons moved to `shared-ui/src/commonMain/composeResources/`,
  generated as `com.hpnightowl.pintask.ui.resources.Res`. Android keeps ~30 Android-only
  strings (notification text, toasts, backup filenames) in `app/src/main/res/values/strings.xml`.

### Problems hit

- **`DrawableResource` vs `Int`.** Compose Multiplatform's resource system returns
  `DrawableResource`, not an Android resource `Int`; every icon-typed parameter
  (`TaskRow`'s `MetaChip`, `HomeScreen`'s `SectionHeader`) needed its type changed.
- **`LocalResources`/`stringArrayResource` don't exist in common code.** Non-composable string
  lookups (a snackbar message built outside a `@Composable`) need the suspend `getString(...)`
  from `org.jetbrains.compose.resources` instead.
- **No wildcard imports.** ktlint forbids `import ...*`, so every `Res.string.x` / `Res.drawable.x`
  needs its own explicit import line. Mechanical, but a lot of them.
- **`ExposedDropdownMenu` isn't resolvable from common code** (it's an Android-only Material3
  extension in some versions). The share-sheet list picker was rewritten with a plain
  `DropdownMenu` + `Modifier.exposedDropdownSize()`. Visually close enough on Android that it
  wasn't worth a platform-specific branch — this is the one behavior change `:app` users will
  notice.
- **Desktop crash: `IllegalAccessException` on a private `@Serializable` nav route.**
  `HomeDestination`/`EditorDestination`/`SettingsDestination` were `private data object`/
  `data class`; navigation-compose reflects into them to deserialize, and a private class fails
  that on the JVM. Made them `internal`. **This would have crashed the Android release build
  too** — it happened to not be caught by `:app:assembleRelease` passing, because that doesn't
  exercise navigation at runtime. Lesson: a KMP/Compose change that only touches `:shared-ui`
  still needs an on-device check, not just a green build.
- **Desktop error dialog: "Invalid color value `@android:color/transparent`".** One vector
  drawable (`ic_pin_outline.xml`) referenced an Android-only color resource. Compose
  Multiplatform's resource loader on desktop doesn't understand it. Replaced with the literal
  `#00000000`.
- **`:shared-ui:checkAndroidMainAarMetadata` failed.** `androidx.compose.animation` 1.13.0 (a
  transitive of Compose Multiplatform) requires `compileSdk` 37.1 ("minor API level" 1, a
  concept introduced by newer AGP). Bumped `compileSdk` to `37.1` in both `:shared` and
  `:shared-ui` (`compileSdk { version = release(37) { minorApiLevel = 1 } }`).
- **DataStore: "multiple DataStores active for the same file."** Writing a desktop repository
  test that reopens the same file to check persistence across a restart hit this — DataStore
  only allows one instance per file per process, and release is asynchronous after the owning
  scope is cancelled. `cancelAndJoin()` on the scope wasn't enough (the release happens after
  that returns); a `delay(1000)` "worked" but would be flaky in CI. **Fix:** the test copies the
  file to a second path and opens a fresh `DataStore` on the copy, rather than trying to reopen
  the same path. No production code changed — this only affected the test.
- **A `perl` multi-line in-place edit silently corrupted a CRLF file.** Switched to doing the
  edit with Python/`Edit` instead of chained `perl -i` substitutions on Windows-line-ending
  files; worth remembering for any future scripted edit on this repo, since most source files
  are CRLF.
- **UI-test tap landed on the file picker's own "Preview" icon**, opening Android's "Open with"
  sheet instead of the restore flow. Backed out and tapped a safer coordinate. Not a code bug —
  just a reminder that `adb shell input tap` against a `uiautomator dump` is exact-coordinate,
  fragile, and worth double-checking against a screenshot before trusting it.

Verified: `:shared:desktopTest` (46/46) and `:shared:testAndroidHostTest` (42/42), app unit
tests, lint, `spotlessApply`, `:app:assembleRelease`, and manual passes on both a Pixel emulator
(minified release, signed with the debug key, installed over the existing 1.3.0 data — confirmed
the DataStore upgrade didn't touch user data) and the desktop app (create a list, restart, confirm
it persisted, toggle a task, switch themes).

## Water tracker (in progress, targeting 1.4.0)

Design answers settled by the user up front:

- Alert style: heads-up notification by default, **with an opt-in full-screen alert** — not
  full-screen for everyone, because Play restricts that (see below).
- Schedule: **pace-based**, not a fixed timer — remind only when intake is behind where it
  should be for the time of day, within configurable "active hours" (default 8:00–22:00).
- Placement: a card on Home, an optional pinned/ongoing notification, and a details screen with
  today's log.
- Separately requested: pinned-list notifications should stop showing tasks once they're
  ticked off (done tasks still exist in the app, just not in the shade).

### Why pace-based, not a fixed interval

A fixed "every 90 minutes" reminder either nags someone who's already ahead or stays silent too
long for someone who hasn't had anything since breakfast. The rule implemented in
[`shared/.../data/model/Water.kt`](shared/src/commonMain/kotlin/com/hpnightowl/pintask/data/model/Water.kt)
(`WaterRules`) instead:

1. Spread the daily goal evenly across the active-hours window — at any `minuteOfDay`, you
   "should" have drunk `goal × elapsed / windowLength`.
2. A reminder is due once actual intake falls more than half a glass behind that line.
3. Nothing fires within 45 minutes of the last drink (`AFTER_DRINK_MILLIS`), so logging a glass
   always buys a quiet stretch.
4. If still behind after that, it repeats hourly (`REPEAT_MILLIS`) until you catch up or the
   active window ends.
5. Snoozing holds it off for 30 minutes (`SNOOZE_MILLIS`); reaching the goal stops reminders for
   the day; the whole thing resets at the start of the next day's window.

This is pure and takes `now`/`TimeZone` as parameters (`WaterRules.nextReminderAt`,
`WaterRules.isDue`) rather than reading the clock — same pattern as the existing `Repeat`/`DueDate`
rules — so it's unit-testable without mocking time. 11 tests cover it
(`shared/src/commonTest/.../WaterRulesTest.kt`), including hand-worked-out trigger times (goal
2000 ml, active 8:00–22:00, 250 ml glass → first reminder at 8:53).

### Storage

`WaterData` (settings + a capped rolling log of entries + a `quietUntil` timestamp) lives under
its own `water_data` key in the **same DataStore file** as tasks (`pintask_data`), via a new
`WaterRepositoryImpl` — same shape as `TaskRepositoryImpl` (a `Mutex`-guarded read-modify-write,
a `WaterDataListener` callback after every change so the platform can reschedule). It is
deliberately **not** part of `AppData`/backups and not pushed to the watch — it has its own
retention policy (`KEEP_DAYS = 35`, pruned on every write) and didn't seem worth coupling to the
task backup format. This means **water data is not currently backed up** — flagged as a known
gap, likely addressed together with Drive sync in release 3 rather than added to the existing
`.ptbk` format now.

### Full-screen reminders and Play policy (researched this session)

Before building the full-screen option, checked current policy (Android 14+ / Play, as of this
session — re-verify if picking this up much later, Google revises these periodically):

- `USE_FULL_SCREEN_INTENT` is granted by default on Android 14+ **only** to apps whose core
  function is calling or alarms. A water-reminder app doesn't qualify, so the permission is
  revoked by default and the user has to grant it manually via
  `ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT` (Settings → Special app access → Full screen
  notifications). Without the grant, Android falls back to a normal heads-up notification for
  ~60 seconds — never silently drops it.
- Apps targeting Android 14+ that use the permission must complete a declaration on Play
  Console's App content page (required since 2024-05-31; the automatic-grant restriction itself
  took effect 2025-01-22).
- `SCHEDULE_EXACT_ALARM` is in the same boat: not pre-granted to apps that aren't calendar/alarm
  apps on Android 13+ targets. Rather than asking for it, the water reminder uses
  `AlarmManager.setAndAllowWhileIdle()` (inexact, no special permission) — being a few minutes
  late firing a drink reminder is fine, unlike a task due-date alert.

Implementation (`app/src/main/java/com/hpnightowl/pintask/water/`):

- `WaterNotifications.canUseFullScreen()` checks `NotificationManager.canUseFullScreenIntent()`
  before attaching a full-screen intent, and the Settings toggle sends the user to
  `ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT` when it's off.
- `WaterAlertActivity` is the full-screen UI itself (`setShowWhenLocked` +
  `setTurnScreenOn`), shown only when a full-screen intent actually fires (phone locked / screen
  off) — Android shows a normal heads-up notification otherwise, by design, not as a fallback we
  wrote.
- One `AlarmManager` alarm is kept scheduled at a time (`WaterScheduler`), recomputed after every
  water change, every boot, and at the midnight rollover (alarms don't survive reboot, and "today"
  rolling over changes the pace calculation).

### Pinned-notification change (done, not water-specific)

Ticked-off tasks no longer appear in a pinned list's notification (`PinNotificationManager`
sorts/pages only `TaskList.pinnedTasks()` — new helper in
[`shared/.../data/model/PinnedView.kt`](shared/src/commonMain/kotlin/com/hpnightowl/pintask/data/model/PinnedView.kt),
also used for the page-count math so the notification's pagination and its content can't drift
apart). Done tasks are unaffected inside the app itself.

### Status at time of writing

Verified end-to-end on a Pixel_10a emulator: the Water screen's settings (goal, glass size,
active hours), the "Send a test reminder" action firing a heads-up notification with working
"+glass" and "Snooze 30 min" actions, the same alert showing as a full-screen activity over a
locked/off screen (triggered directly via `adb shell am broadcast -a
com.hpnightowl.pintask.water.CHECK`), and the pinned/ongoing notification with a live progress
bar and a "+glass" action that updates the real DataStore state (confirmed by watching the Home
card update after tapping it from the notification shade, with the app never in the
foreground). The "done tasks disappear from a pinned list's notification" change was confirmed
by reading `TaskList.pinnedTasks()`'s filter rather than live, since the emulator was
unavailable at that point in the session — it is a one-line `tasks.filter { !it.isDone }`, low
risk, and covered by the repository/rule test suite's green run.

Full CI-equivalent build is green: `spotlessCheck`, `:shared:desktopTest`,
`:shared:testAndroidHostTest`, `:app:testDebugUnitTest`, `:app:lintRelease`, `:wear:lintRelease`,
`:wear:assembleDebug`, `:app:assembleRelease`. Version bumped to `versionCode 16` / `1.4.0`
(phone only — wear didn't change this release). See the CHANGELOG for the 1.4.0 entry.

Still open: the full-screen-intent Play Console declaration decision (see below), and iOS has
still never been compiled.

## The "habit tracker" home redesign (behind a Settings toggle)

Explored whether a dark, big-percentage, day-strip-style home screen fits pintask. Went through
three stages: an HTML mockup, a throwaway demo build, then a real, wired-in alternate screen:

- [`HabitStyleHomeScreen.kt`](shared-ui/src/commonMain/kotlin/com/hpnightowl/pintask/ui/screen/HabitStyleHomeScreen.kt)
  — a Compose screen in `:shared-ui` (big percentage, Monday–Sunday day strip, two pills, every
  list shown as its own section in one scrollable column, a bottom bar with a raised center
  button). `HabitStyleHomeRoute` builds it from the real `HomeViewModel`/`WaterViewModel`, the
  same way `HomeRoute` builds the classic `HomeScreen`.
- Reachable for real: a `homeLayoutV2` boolean preference
  (`TaskRepository.homeLayoutV2`/`setHomeLayoutV2`, stored the same way as `themeMode` and
  `dynamicColor`) drives a toggle in Settings → Appearance, **"New home look (preview)"**.
  `PintaskApp`'s `HomeDestination` picks `HabitStyleHomeRoute` or the classic `HomeRoute` based on
  it. Off by default — switching to it is the user's choice, not an unannounced change to the
  screen a live Play Store app opens to.
  - Deliberately out of scope for this layout, by design: per-list pin/unpin, swipe-to-delete,
    and search. Use the classic layout for those; the habit-tracker shell groups all lists into
    one scrollable list of sections instead.
  - Known tradeoff, not a bug: the layout's colors are hardcoded dark (matching the reference
    design), so it ignores the Light/Dark/System theme picker right above it in Settings. A user
    on Light theme who enables it gets a dark Home. Revisit if this becomes the default.
- Built with ordinary Compose APIs only — gradients, `Canvas`, `Modifier.blur()` — no dedicated
  "particle" API exists in Jetpack Compose; genuine particle effects would be a hand-rolled
  `Canvas` animation (portable across pintask's targets) or a library like Konfetti
  (Android-only, not multiplatform-ready). The raised center button has a soft blurred glow behind
  it (`Modifier.blur(20.dp)` on a colored circle, not a flat background — blurring a flat color is
  a no-op, there's no edge to soften).

**Bugs hit while building and verifying it:**
- The first version's bottom nav had two identical, non-functional icons (`ic_bolt` used twice,
  no `onClick`) left over from blocking out the layout, and each task row had a confusing
  trailing icon — a check for done tasks but a `+` ("add") icon for not-done ones, which reads as
  "add this task" rather than "mark done." Rebuilt the nav as four real destinations (Home/current,
  Water → the real Water screen, the raised Add → the task editor, Settings), and the row down to
  one leading toggle circle (filled+check when done, an outlined ring when not), matching the
  existing Home checkbox pattern.
- `HomeViewModel.toggleTask(list: TaskList, taskId: String)` takes a task **ID**, not a `Task` —
  an early version of the wiring called it with the whole `Task` object and failed to compile.
- The task list used `LazyColumn` with `items(rows, key = …)`. The very first visible row was
  consistently the *second* task, not the first — `LazyColumn` preserves scroll position by
  anchoring to a visible item's key across recompositions, and the screen first composes with
  `lists == null` → an empty list, then a moment later with the real task list; the jump from 0
  items to N left the scroll anchor pinning what *became* index 1 at the top. Fixed by swapping
  `LazyColumn` for a plain `Column` (now unbounded, since the layout dropped the earlier 6-row cap
  and scrolls instead) — there's no virtualization benefit here, and a plain `Column` has no
  scroll state to go stale. Worth remembering for any other list fed by a flow that starts `null`.
- The "PT" avatar and the `Pill` buttons (Water/New task) showed a square ripple poking out past
  their rounded shape on press. Both passed `Modifier.clickable(...)` straight to `Surface`'s
  `modifier` parameter instead of using `Surface`'s own `onClick` overload; `Surface`'s internal
  shape clip is applied *after* the caller's modifier in the chain, so a ripple added by a plain
  `.clickable()` draws outside that clip. Fixed by adding `.clip(shape)` before `.clickable(...)`
  on both. Worth checking for anywhere else a `Surface`/`Card` gets a manually-added `.clickable()`
  instead of its built-in clickable overload.

Verified on both the real desktop app (`./gradlew :desktopApp:run`, toggle flipped on in Settings,
added a list, toggled a task, opened Water through the new nav icon) and the Android emulator
(Pixel_10a, debug build) — same shared Compose code renders identically on both, confirming the
whole point of the `:shared-ui` module.

## Play Store policy audit (`android-skills:play-policy-insights`, this session)

Ran the skill's automated two-phase audit against the full codebase. Result: **🟢 Compliant**,
zero critical findings. One Data Safety suggestion (exempt, not required): the Storage Access
Framework-based encrypted backup/restore flow in `AndroidSettingsSections.kt` is user-initiated
(so it doesn't need in-app disclosure) but should still be listed under "Files and docs" in the
Play Console Data Safety form, since the SAF destination the user picks can be a cloud-backed
provider. Everything else flagged (a `trackColor` styling parameter, a local-only "sync failed"
toast, the random local `Uuid` used for list/task IDs) was a false positive, confirmed and
dismissed by the critic pass. No login/account system exists anywhere in the app, so the
"User Account" policy domain had nothing to report.

**One gap the automated scan doesn't cover**, found by reading its `scanner_config.json`: its
restricted-permission watchlist tracks exact-alarm, foreground-service and accessibility
permissions, but not `USE_FULL_SCREEN_INTENT` — so it never flagged the one permission this
release actually introduces. Since 2024-05-31 Play Console has required a declaration for apps
requesting it, and since 2025-01-22 Android 14+/15+ no longer auto-grants it to apps outside the
calling/alarm categories (the user has to grant it manually in Settings) — see the "Full-screen
reminders and Play policy" section above. This needs a manual Play Console declaration before
submission; the automated audit's "Compliant" verdict doesn't cover it.

## Open items for whoever continues this

- [ ] Fill out the Play Console Data Safety form: declare "Files and docs" for the encrypted
      backup flow, and submit the `USE_FULL_SCREEN_INTENT` permission declaration (see above —
      not caught by the automated policy scan).
- [ ] Decide whether the water tracker ships to Play with the full-screen-intent declaration, or
      ships heads-up-only for v1 and adds full-screen later once there's real usage data to
      justify the Play Console conversation. The toggle exists and works either way; this is a
      store-listing decision, not a code change.
- [ ] Commit the water tracker + home-redesign-toggle work on `feature/water` (still uncommitted
      as of this writing) and open the PR.
- [ ] iOS: build `MainViewController()` on a Mac for the first time; it has never been compiled.
- [ ] Water data currently isn't backed up or synced to the watch — revisit when Drive sync
      (release 3) is designed.
