# Zaghlol Caller

A GetContact-style caller ID + "who saved my number" app — free, no ads — built for your own circle. Android only (Kotlin + Jetpack Compose, minSdk 24).

## What it does (v1.0.0 MVP)

- **Caller ID popup** — when someone calls, a window shows the caller's name: from your own contacts first, then from the circle's shared spam/safe tags. Runs as a foreground service; asks for the overlay permission and explains why.
- **Number search** — type any number: local contact name, the circle's spam/safe votes, and who in the circle has it saved.
- **Spam tagging** — tag any number as spam or safe; tags sync to the whole circle.
- **Who saved my number** — after onboarding (your number + explicit consent), your contacts upload to the shared database. The screen shows who in the circle has your number saved — and who deleted it (their older upload had it, the newest one doesn't).
- **Privacy screen** — exactly what is stored, a delete-my-data button (wipes your uploads, profile and votes from the server), and an opt-out that stops sync.
- **Settings** — caller-ID popup on/off, contacts sync on/off, permission status.

## The server is NOT connected yet in v1.0.0

This build ships with a **placeholder** `app/google-services.json` (fake project id), so the shared features show a clear "server not connected yet" state instead of crashing. Local features work: caller ID from your own contacts, local spam list, number search in your address book.

To connect the real Firebase (one-time, ~10 minutes):

1. Create a free Firebase project at console.firebase.google.com. Enable **Anonymous** sign-in (Authentication → Sign-in method) and create a **Cloud Firestore** database.
2. Add an Android app with package name `com.ahmed.zaghlolcaller`, download `google-services.json`.
3. Replace `app/google-services.json` with the real file and rebuild. **Never commit the real file** — it is gitignored. The app detects the real config automatically; no code change.
4. Paste `firestore.rules` from this repo into Firestore Database → Rules.

## Honest MVP limits

- The shared database starts empty — a number is only identified once circle members install the app and share contacts. Caller ID for unknown numbers only works once the circle grows.
- Any signed-in circle member can read the circle's uploads — that is exactly what "who saved my number" needs. The circle is anyone who installs this MVP build; an invite-code gate is a later step.
- Android only: iPhone limits caller ID heavily (CallKit directory extension).

## Build

Push to `main` — GitHub Actions builds the debug APK and publishes it on the release. Or locally: `./gradlew assembleDebug` (needs Android SDK 35 + JDK 17).

## Privacy

Uploaded to the circle, only after explicit consent: contact names + phone numbers — nothing else (no messages, photos, call log, location). Delete anytime from the Privacy screen.
