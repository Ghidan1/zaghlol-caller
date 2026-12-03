# Zaghlol Caller

A GetContact-style caller ID + "who saved my number" app — free, no ads — built for your own circle. Android only (Kotlin + Jetpack Compose, minSdk 24).

## What it does (v1.0.0 MVP)

- **Caller ID popup** — when someone calls, a window shows the caller's name: from your own contacts first, then from the circle's shared spam/safe tags. Runs as a foreground service; asks for the overlay permission and explains why.
- **Number search** — type any number: local contact name, the circle's spam/safe votes, and who in the circle has it saved.
- **Spam tagging** — tag any number as spam or safe; tags sync to the whole circle.
- **Who saved my number** — after onboarding (your number + explicit consent), your contacts upload to the shared database. The screen shows who in the circle has your number saved — and who deleted it (their older upload had it, the newest one doesn't).
- **Privacy screen** — exactly what is stored, a delete-my-data button (wipes your uploads, profile and votes from the server), and an opt-out that stops sync.
- **Settings** — caller-ID popup on/off, contacts sync on/off, permission status.

## The server: real Firebase, injected at build time

The repo ships a **placeholder** `app/google-services.json` (fake project id), so anyone can build it and the shared features degrade to a clear "server not connected yet" state. The **release build** injects the real config from the `GOOGLE_SERVICES_JSON` GitHub Actions secret (base64 of the real file) into `app/google-services.json` before compiling — the real file is never committed to this public repo.

Before the shared features work, finish the one-time console setup in the Firebase project:

1. Enable **Anonymous** sign-in (Authentication → Sign-in method).
2. Create a **Cloud Firestore** database.
3. Paste `firestore.rules` from this repo into Firestore Database → Rules.

Local builds use the placeholder unless you replace `app/google-services.json` locally with the real file (gitignored — never commit it).

## Data model (matches firestore.rules exactly)

All phone numbers are E.164 (`+2010...`):

- `users/{uid}` — profile: phone number + display name (owner only).
- `users/{uid}/contacts/{phone}` — that user's uploaded contacts (owner only).
- `savedBy/{phone}/savers/{uid}` — who-saved-me index: one entry per contact (uploader uid + name + timestamp). Any signed-in user can read; only the uploader writes their own entry.
- `tags/{phone}/votes/{uid}` — one spam/safe vote per user per number (counts are computed from the votes; there is no counters document).

"Who deleted my number" is detected on-device: the app keeps the last known savers list, and a saver who disappears between refreshes is flagged.

## Honest MVP limits

- The shared database starts empty — a number is only identified once circle members install the app and share contacts. Caller ID for unknown numbers only works once the circle grows.
- Any signed-in circle member can read the circle's uploads — that is exactly what "who saved my number" needs. The circle is anyone who installs this MVP build; an invite-code gate is a later step.
- Android only: iPhone limits caller ID heavily (CallKit directory extension).

## Build

Push to `main` — GitHub Actions builds the debug APK and publishes it on the release. Or locally: `./gradlew assembleDebug` (needs Android SDK 35 + JDK 17).

## Privacy

Uploaded to the circle, only after explicit consent: contact names + phone numbers — nothing else (no messages, photos, call log, location). Delete anytime from the Privacy screen.
