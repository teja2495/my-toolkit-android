# My Toolkit Android - AI Agent Guide

Follow these instructions before making code changes in this repository.

## Hard Rules

- Never run `git add` or `git commit` unless the user explicitly asks for it.
- Follow the existing code architecture, folder structure, and UI design patterns already present in this repo.
- Keep changes focused and incremental. Do not refactor unrelated features while implementing a request.
- This app is for the user's personal needs. Features in this repo may be completely unrelated to each other, so do not force unrelated features into a shared abstraction unless the codebase already supports that pattern.
- Don't add helper, hint, or instructional text to the UI (for example "Hold and drag to reorder"). I'm the only user and know how the app works. Add it only when I ask.

## Public repository

This repository is public, including its commit history.

- Before writing anything private to a tracked file, stop and warn me, and suggest keeping it out of the repo (local settings, the keychain, or an ignored file). This holds even when I gave you the value myself and asked for it. Private means real names, email addresses, phone numbers, addresses, or account details of me or anyone else, as well as API keys, tokens, passwords, and personal data in tests, fixtures, screenshots, or logs.
- Before any commit or push, check the full diff and the commit message for the same things, and warn me before going ahead if you find any.
- If something private was already pushed, tell me right away. Removing it in a new commit isn't enough, as it stays in the history.

## Product Context

- This is a personal Android utility app with multiple independent features.
- Some features may act as companion functionality for the macOS app in `/Users/teja2495/Projects/my-toolkit-mac`.
- When a feature clearly has a macOS counterpart, inspect the matching code in `my-toolkit-mac` and preserve the intended behavior unless the user asks for Android-specific changes.
- When a feature is Android-only, treat this repo as the source of truth and follow the existing local implementation style.

## Implementation Guidance

- Prefer extending the existing feature/package structure over introducing new top-level architecture.
- Keep UI code aligned with the current Compose and Material 3 patterns already used in the app.
- Keep reusable logic close to the feature unless it is already shared across multiple parts of the app.
- If a new request touches only one feature, avoid introducing cross-feature coupling.

## Required Verification

Run this from the repo root after every implementation task:

```bash
~/.local/bin/android-personal my-toolkit-android --install
```

This builds the debug APK, signs it with the personal key, then installs and launches it. Signing asks the user for Touch ID; if it is cancelled or times out, ask them before running it again. With more than one device connected, set `ANDROID_SERIAL`.

Never install `app/build/outputs/apk/debug/app-debug.apk` directly: it is signed with the debug key, while the installed app uses the personal key, which the Quick Search vault integration requires. Don't uninstall the app to get around a signature mismatch, as that deletes its data. To check only that the code builds, run `./gradlew assembleDebug`.

If it fails because of code or build issues, fix them before finishing.
