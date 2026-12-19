# pintask backup & cross-device sync

## Phone ↔ watch (Wear OS)

This is separate from the backup file sync below. It runs over the Play Services **Data Layer**
and needs no network — only Bluetooth to a paired watch.

The phone is the single source of truth. It owns storage, notifications and reminders; the
watch renders a snapshot and sends intents back.

**Phone → watch.** Every write publishes the full task data as a DataItem on `/pintask/lists`.
DataItems are *persisted and replicated by Play Services*, so a change made while the watch is
out of range is queued and delivered on reconnect — the phone writes it unconditionally rather
than checking for a connected watch first. The watch receives `DATA_CHANGED` in
`WatchListenerService`, and also re-reads on every resume in case the item arrived while the
watch app was not running.

**Watch → phone.** Ticking a task sends a message on `/pintask/toggle`. Messages use
`MessageClient`, which needs a live connection and does **not** queue — so a tap made out of
range is reported as failed rather than silently lost.

**Why a tap looks instant.** The full round trip is: message → phone writes → phone publishes →
watch receives. That is far too slow to redraw against, so the watch applies the tick locally as
a *pending* override, and drops it once the phone's snapshot confirms it. If the message never
lands, the override is reverted and the watch says so. The watch never shows a state the phone
has rejected, and never appears frozen while waiting.

**The watch is read-and-tick only.** It shows *pinned* lists and lets you check tasks off. It
cannot create tasks: composing text on a watch is worse than reaching for the phone, and the
round trip made it unreliable. A manual **Sync now** button forces a re-read — Wear OS reserves
the downward swipe for the system shade, so there is no pull-to-refresh.

**Adding a task on the phone shows on the watch once it is saved.** The home screen's inline
add writes immediately. The editor is a draft: tasks added there reach storage — and the watch —
only when you tap **Save List**, and closing the editor with unsaved work now asks first.
Also note that a task added to a list that is not pinned will never appear on the watch.

**Both apps must be the same build type.** The Data Layer only delivers between a phone app and
a watch app sharing an application id *and* a signing certificate. See README.md.

---

## How it works today

pintask never talks to a server and requests no `INTERNET` permission. Sync is achieved
entirely through the Android Storage Access Framework (SAF): the app writes an encrypted
backup file to a location you pick, and if that location is a cloud provider (Google Drive,
Dropbox, Nextcloud, …), that provider's own app does the uploading. pintask only writes a
local content URI — it never sees your Google account or the network.

- **Manual backup** — Settings → Create backup. Encrypts and writes a one-off file.
- **Daily auto-sync** — Settings → Daily auto-sync. You pick a cloud file once; pintask takes
  a *persistable* write permission on it and schedules a `WorkManager` job that re-writes the
  encrypted backup to that same file about once a day. Survives reboot (WorkManager persists
  its queue).
- **Sync now** — pushes immediately to the chosen file.
- **Restore** — Settings → Restore backup. Reads the file, decrypts with your recovery key,
  and merges into on-device data.

## Cross-device model

This is a **file-sync**, last-write-wins-per-list model, not live collaborative sync:

1. Device A enables daily auto-sync to a Drive file.
2. Device B (with the same recovery key) restores from that same Drive file.
3. Merge is by `TaskList.id`, keeping whichever copy has the newer `lastModifiedAt`.

For two devices that both edit, run auto-sync on the primary and restore on the others; the
merge preserves the newest version of each list. Truly simultaneous multi-writer sync would
need a conflict-resolving backend, which is intentionally out of scope for a no-server app.

## The backup file format (`.ptbk`) — why Linux/desktop is "future ready"

The encrypted file is self-describing and uses only standard primitives, so any platform can
read it with the recovery key. No pintask-specific runtime is required.

```
bytes 0-3    magic "PTBK"
byte  4      format version (1)
byte  5      cipher id (1 = AES-256-GCM)
byte  6      kdf id    (1 = HKDF-SHA256)
bytes 7-38   salt (32 bytes)
bytes 39-50  nonce (12 bytes)
remainder    AES-256-GCM ciphertext + 16-byte tag
```

- **Key derivation:** HKDF-SHA256(recoveryKey, salt, info=`"pintask-backup"`) → 32-byte AES
  key. The recovery key is 20 random bytes shown as Crockford base32 (`XXXX-XXXX-…`).
- **Plaintext:** the full app data as JSON (`AppData`).

Both primitives come from [cryptography-kotlin](https://github.com/whyoleg/cryptography-kotlin)
(JDK provider on Android and desktop, CryptoKit/CommonCrypto on iOS) rather than being
implemented here; versions before 1.3.0 used Google Tink's `subtle.Hkdf` and
`subtle.AesGcmJce`. They are standard, so the layout above is exactly what an independent
decoder should expect. One implementation note: the AES-GCM cipher generates its own 12-byte
nonce and returns `nonce ‖ ciphertext ‖ tag`, which is already the envelope's tail layout, so
it is written through unchanged.

`BackupCryptoTest` pins this format against the RFC 5869 HKDF vectors and against a `.ptbk`
file written before the Tink migration, on every platform the shared module builds for. A
backup written by 1.3.0 was also decrypted with the Tink primitives 1.2.0 ships, so devices on
different versions can restore each other's files. If those tests ever have to change,
existing user backups stop being readable — treat that as a format break, not a refactor.

### Schema versions

`AppData.version` is 3 as of app 1.1.0, which added `Task.repeat` and `Task.repeatDays` for
recurring tasks. The change is backward and forward compatible in both directions: every
decoder (phone, Wear) sets `ignoreUnknownKeys`, and both new fields have defaults, so a v2
backup restores into 1.1.0 as non-repeating tasks and a v3 backup restores into 1.0.x with
the recurrence fields dropped.

A future Linux/desktop client would: base32-decode the recovery key → HKDF with the file's
salt → AES-256-GCM-decrypt → parse JSON. The cipher/kdf ids leave room to add new algorithms
without breaking old files. This is why the format was chosen up front — the desktop client is
additive, not a rewrite.

## What was intentionally NOT built

- **In-app Google sign-in / Drive REST API.** That would require an OAuth client, a Google
  Cloud project with your app's SHA-1 registered, the `INTERNET` permission, and a privacy-
  policy change (pintask would then handle your account). The SAF approach above delivers
  "back up to my Google Drive, daily or on demand" without any of that. If you later want
  true in-app Drive with a signed-in account, that's a separate, larger piece of work.
