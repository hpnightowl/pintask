# Changelog

Notable changes per release. Play Store "What's new" text is derived from these, trimmed to
Play's 500-character limit — see [PLAY_STORE.md](PLAY_STORE.md).

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project
follows [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.4.0] — unreleased

A water tracker, and a preview of a redesigned Home screen. Phone `versionCode 16`, Wear
`versionCode 16` (unchanged).

### Added

- Water tracker: daily goal, glass size, and a log of today's drinks, from a new Water screen
  reachable from Home. Pace-based reminders (only when behind the daily goal) as a heads-up
  notification with a "+glass" and "Snooze 30 min" action, an opt-in full-screen alert over the
  lock screen, and an opt-in pinned/ongoing notification showing live progress with its own
  "+glass" action.
- Settings > Appearance > "New home look (preview)": an opt-in, off-by-default alternate Home
  screen (big percentage, a day strip, a raised add button) built on the same shared Compose
  code as the Android, desktop and (future) iOS apps. Classic Home remains the default; the new
  layout doesn't yet support per-list pin/unpin, swipe-to-delete or search, and its colors don't
  follow the Light/Dark/System theme picker.

### Changed

- A pinned task list's Android notification no longer shows tasks that are already ticked off.

## [1.3.0] — unreleased

Groundwork for desktop and iOS versions. No visible change. Phone `versionCode 15`, Wear
`versionCode 16`.

### Changed

- The data model, recurrence rules, restore merge and backup format moved into a new
  Kotlin Multiplatform module, `:shared` (Android, desktop, iOS). Date logic now uses
  kotlinx-datetime instead of `java.time`.
- Backup encryption now uses cryptography-kotlin instead of Google Tink. The `.ptbk` format is
  byte-for-byte the same: old backups restore, and backups made by this version restore in
  1.2.0.
- The DataStore repository, the ViewModels and every screen moved into `:shared` and a new
  Compose Multiplatform module, `:shared-ui`. Strings, fonts and icons the screens use are now
  Compose resources. Android-only work (notifications, reminders, Wear, Storage Access
  Framework backups) stays in `:app` and plugs in through small interfaces. Data is kept in
  the same `pintask_data` DataStore file, so nothing is migrated.
- Navigation uses type-safe routes from the multiplatform navigation library.
- DataStore 1.1.7 → 1.3.0; Compose Multiplatform 1.13.0.
- Kotlin 2.2.10 → 2.4.21.

### Added

- `:desktopApp`, a desktop version (Windows, macOS, Linux) of the same screens. Not
  distributed yet; run it with `./gradlew :desktopApp:run`.
- An iOS entry point (`MainViewController`) in `:shared-ui`, for an Xcode app to host. Not
  built yet: iOS needs a macOS host.

## [1.2.0] — unreleased

Capture tasks from other apps. Phone `versionCode 13`, Wear `versionCode 14`.

### Added

- **Share to pintask.** pintask appears in the Android share sheet for text and links. Sharing
  opens a small card over the current app with the text filled in and a list picker; the
  page title and URL from a browser are joined into one task.
- **"Add to pintask" in the text-selection menu** (`ACTION_PROCESS_TEXT`), so selected text in
  any app becomes a task in two taps. The selected text is left unchanged.
- The card defaults to the list you last shared to, then your first pinned list. With no lists
  yet, the first share creates an *Inbox* list.

### Security

- The share entry point is a separate activity that reads only text extras from the incoming
  intent, caps them at 500 characters and strips control characters. It never reads streams
  or forwards the intent. No new permissions.

### Fixed

- Wear `versionCode` was equal to the phone's (12) instead of above it, which Play rejects.

## [1.0.1] — unreleased

Home screen polish, plus the responsiveness work behind it. Phone `versionCode 11`, Wear
`versionCode 12`.

### Added

- **Expandable list previews.** Home shows the first five tasks of a list; `+N more` is now a
  real control that expands the rest in place and collapses again. Previously it was inert
  text, so tasks past the fifth could not be reached from Home at all.
- **Swipe to delete** a task on Home, with the same undo snackbar as before. This replaces the
  per-row `×` button — an unconfirmed destructive action sitting under the thumb, next to the
  priority badge.

### Changed

- Lists on Home are grouped into cards. Previously only whitespace separated one list from the
  next, so long lists ran together.
- Priority badges now appear only where a priority was actually chosen. `MEDIUM` is the
  default for a new task, so badging it put a label on every untouched row and drowned out the
  ones that mattered.
- The **Wear OS** section in Settings is marked *Coming soon*, and its description says the
  watch app is not published yet. Sending to a paired watch still works for anyone running a
  sideloaded build.
- Per-list pin and delete buttons meet the 48dp minimum touch target.
- Task rows expose a checkbox role, so TalkBack announces them as checkboxes with their
  checked state instead of as unlabelled buttons.

### Fixed

- **Tasks beyond the fifth in a list were unreachable from Home.** The preview was capped and
  the "more" label did nothing, which read as the list refusing to scroll.
- The inline *Add task* field could open behind the keyboard on a list low on the screen, with
  no way to scroll it into view. Edge-to-edge opts the window out of `adjustResize`, so the
  field now applies the IME inset itself.
- Home ignored horizontal window insets, so content sat under the navigation bar or a display
  cutout in landscape.
- A cold start briefly showed the "No lists yet" empty state before saved data loaded, which
  looked like data loss.
- The floating action button covered the inline *Add task* field's confirm and cancel buttons.
  It now steps aside while that field is open.

### Performance

- Saving no longer serialises the whole task graph on the main thread; reads and writes run on
  the IO dispatcher.
- Watch sync no longer blocks saving. The push was awaited while the repository lock was held,
  with a ten-second timeout, so an unreachable watch stalled every following write. Pushes are
  now handed to the application scope, ordered and collapsed to the newest snapshot.
- Home no longer re-sorts every list on each recomposition.
- Screens collect state lifecycle-aware, so flows stop while the app is backgrounded.

## [1.0.0] — unreleased

First public release. Phone `versionCode 1`, Wear `versionCode 2`.

### Added

- **Pinned lists.** An ongoing notification per list, with checkable rows and paging once a
  list runs past four tasks. Tick things off without opening the app.
- **Recurring tasks.** Repeat every day, or on chosen weekdays. Completing a repeating task
  moves it to its next occurrence and re-opens it on the day.
- **Due dates and reminders**, scheduled with WorkManager — a heads-up the day before.
- **Priorities and labels**, with a compact two-column quick-list layout.
- **Search** across list names and task text.
- **Wear OS companion**, built and shipping in the repository but **not yet on the Play
  Store** — the phone app marks it *Coming soon*, and the watch APK is available from the
  release build for sideloading. View pinned lists and tick tasks from the watch. Ticks apply
  immediately and reconcile with the phone, so the watch never appears frozen waiting for a
  round trip; when the phone is unreachable the watch says so rather than looking empty.
- **Encrypted backup and restore.** AES-256-GCM with a per-device recovery key, written to any
  destination the Storage Access Framework can reach, including cloud providers. Optional
  daily auto-sync.
- Light, dark and system themes, with optional Material You dynamic colour.

### Security

- No `INTERNET` permission, no analytics, no ad SDKs. All data stays on the device unless you
  explicitly export a backup.
- Backup cryptography is [Google Tink](https://github.com/tink-crypto/tink-java)
  (`subtle.Hkdf`, `subtle.AesGcmJce`), not hand-written. The `.ptbk` envelope is pinned by
  tests against RFC 5869 vectors so the format cannot drift silently.
- The recovery key is generated from `SecureRandom` and stored wrapped by a non-extractable
  Android Keystore key.
