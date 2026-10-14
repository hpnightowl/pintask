# Security policy

## Reporting a vulnerability

Please report security issues **privately**, not as a public issue.

Use GitHub's [private vulnerability reporting](https://docs.github.com/en/code-security/security-advisories/guidance-on-reporting-and-writing-information-about-vulnerabilities/privately-reporting-a-security-vulnerability)
("Security" tab → "Report a vulnerability"). Include what you did, what happened, and what you
expected. A proof-of-concept APK or a `.ptbk` file that triggers the issue is welcome.

There is no bounty programme. Expect a first response within a couple of weeks; this is a
side project.

## Scope

pintask requests no `INTERNET` permission, ships no analytics or ad SDKs, and talks to no
server. That removes most of the usual attack surface. What is left, and therefore in scope:

- **The backup file format.** `.ptbk` files are AES-256-GCM with an HKDF-SHA256-derived key
  (see [SYNC.md](SYNC.md)). Anything that lets a backup be decrypted without the recovery key,
  or that lets a malicious `.ptbk` compromise the app on restore, is in scope.
- **Recovery key handling.** Keys are generated with `SecureRandom` and stored wrapped by a
  non-extractable Android Keystore key. Key leakage or predictability is in scope.
- **The Wear Data Layer surface.** `PhoneListenerService` accepts messages from paired nodes.
  Payload handling bugs are in scope.
- **Exported components.** Anything reachable by a third-party app that should not be.

Out of scope: attacks that require physical access to an unlocked device, root, or a
malicious build of the app itself.

## What is deliberately public

There are no secrets in this repository. The backup format, the HKDF info string, the salt and
nonce lengths, and the Android Keystore alias are all published on purpose — security rests on
the recovery key, which is generated per device and never leaves it. A scheme that needed
these kept quiet would already be broken by shipping a decompilable APK.

What is genuinely secret lives outside the repository: the release signing keystore (named by
`keystore.properties`, which is gitignored) and each user's recovery key.

## Losing a recovery key

There is no reset path, by design. pintask cannot decrypt your backups and neither can anyone
else. This is a deliberate trade-off, not a bug.
