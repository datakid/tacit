<img src="fastlane/metadata/android/en-US/images/icon.png" width="96" height="96" alt="Wick icon">

# Wick

A keyboard-first, offline, Android launcher in warm charcoal and coral. You type, press Enter, and it's done. Inspired by KISS Launcher, built for F-Droid. "Raycast for Android."

> Wick is a fork of [Tacit](https://github.com/nickburser122/tacit). CI builds it and runs the unit and device tests on Android 14, 15 and 16 emulators. Nothing has been measured on a real phone. See `docs/HANDOFF.md`.

## Screenshots

<table>
<tr><td><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="240" alt="Wick results, dark"></td><td><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" width="240" alt="Wick home, dark"></td><td><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" width="240" alt="Wick calculator, dark"></td></tr>
<tr><td><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.png" width="240" alt="Wick results, light"></td><td><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/5.png" width="240" alt="Wick home, light"></td><td><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/6.png" width="240" alt="Wick calculator, light"></td></tr>
</table>

## Features
- **First run**: a small card over the list says what Wick does and offers to make it your home app. It shows once per install.
- **Search screen**: a single search field with the keyboard already up and autocorrect suppressed (`TYPE_TEXT_VARIATION_FILTER`, or the stricter `textVisiblePassword` option). Results sit next to the bar, which is at the bottom by default. Clock and date are optional.
- **Fuzzy search tiers**: exact alias > alias prefix > exact name > name prefix > word prefix > initials > letters in order > typo on a word prefix.
  - Typo budget: no typos for 1–2 letters, 1 edit for 3–5, 2 edits for 6+. The first letter must match unless two letters are swapped.
  - Multi-word queries match each word in any order.
  - Examples: `gos` → Asmaa Gouda, `ag`, `asm gou`, `wfi` → Wi-Fi, `blutooth`, `yt` → YouTube.
- **Arabic**: letter folding (أ/إ/آ→ا, ة→ه, ى→ي, harakat, tatweel, Arabic-Indic and Persian digits). Arabic names also get Latin sound-alike variants (g/j, q/k, vowel forms), so `asmaa` finds أسماء جودة. This can be turned off.
- **Apps**: all profiles (work profile, Android 15 Private Space label). Searches app shortcuts when Wick is the default home app. Long-press gives aliases, pin, app info, notifications, uninstall and hide.
- **Contacts** (opt-in): Call (dialer, or a direct call if enabled), Message (SMS app), WhatsApp and WhatsApp Business.
  - WhatsApp opens the chat directly through WhatsApp's own contact entry; otherwise it uses `wa.me` with the default country code.
  - A contact with several numbers uses the marked primary number, otherwise you pick one.
  - Typing a raw phone number gives Call, Message and WhatsApp rows.
  - On a narrow screen the buttons that don't fit move into a More button, so the name always keeps at least 140 dp.
- **Settings search** from six sources:
  - a curated list with synonyms (Arabic included)
  - every `Settings.ACTION_*` the device resolves
  - the Settings app's exported screens
  - Settings shortcut targets
  - Android 10+ panels
  - per-app info, notification and in-app settings pages

  Also: a flashlight toggle, and a "Search system settings" row where the device supports it.
- **Files** (opt-in): two ways to grant access. **All files access** indexes every shared volume (skipping Android/data and Android/obb): MediaStore first, which takes a fraction of a second, then a walk of the disk at most once a day and whenever you press Rescan. **Choose folders** is for people who decline that: grant individual folders through Android's picker, and Wick remembers them across reboots (persisted tree grants walked with DocumentsContract). Android won't let you pick the storage root or the Download root this way. Granted folders can be added or removed in Settings.
  - The index is a compact binary file. A scan runs on its own low-priority thread; the first one shows "Indexing files… N found" and early results, and the index refreshes on its own when you open Wick or Settings and Android reports changes. Search runs on another thread and cancels on each keystroke.
  - Filters: `ext:pdf`, `in:download`, `*.jpg`, `report pdf`.
  - Opens files through Wick's own read-only provider. Long-press gives share, open folder, copy path.
- **Clipboard history** (opt-in):
  - Saved when Wick's window gets focus, and only when the clip's timestamp is new, which avoids repeated "pasted" toasts.
  - Detects card numbers (Luhn), IBANs (mod-97), one-time codes, tokens, private keys, and Android's own "sensitive" flag. Policy per setting: never store, delete after 1 minute, or store with the preview hidden.
  - Encrypted with AES-256-GCM (key in Android Keystore). Retention in days and/or items, where 0 means forever.
  - FLAG_SECURE while the clipboard is visible (`cb ` prefix).
  - Optional **lock**: fingerprint, face or screen lock (platform `BiometricPrompt`, no library) before the clipboard is shown. It locks again whenever Wick leaves the screen.
- **Quicklinks**: your own rows (Settings → Quicklinks, or Create quicklink in any row's long-press menu). A quicklink opens a web address, an app deep link, a file, a folder, a setting, an app, a screen inside another app (pick it from a list, with a Settings explorer), a custom intent (action, data, type, categories, component and extras, with Try), a shortcut made by an older app (Legacy shortcut), or a contact action (call, SMS, WhatsApp). Each has an icon: standard, the app's icon, or one or two letters. Web templates take `{query}`, `{clipboard}` and `{date}`. A link whose target is gone opens its editor instead of failing. It can be pinned to the home screen; while Wick is the home app, a shortcut another app pins is added to Wick after a confirmation and can be removed from its long-press menu; renaming it updates the pinned shortcut and deleting it disables the shortcut with a message.
- **Aliases**:
  - Several per item, comma-separated (Arabic comma works too). One table per category: Apps, Contacts, Settings, Snippets, Shortcuts.
  - One alias can sit on several items; all of them rank at the top, and shared aliases are listed above the table.
  - Bulk "Fill initials", filter, CSV export and import (matched by key or by name). Also editable from any result's long-press menu.
- **Snippets**: trigger, title and body, with `{date}`, `{time}`, `{datetime}`, `{clipboard}` and optional formats like `{date:dd/MM/yyyy}`. Selecting one copies it. CSV import and export.
- **Calculator** (BigDecimal, no AI):
  - Arithmetic with `^ ! mod sqrt sin cos tan ln log abs round floor ceil π e`.
  - Natural phrasing: `15% of 340`, `340 + 15%`, `50 is what % of 200`, `half of 90`, `twice 12`, `5 plus 3 times 2`.
  - Units: length, mass, volume, area (incl. feddan), speed, data, time, temperature.
  - Number bases (`255 in hex`), time zones (`5pm dubai in tokyo`, `time in cairo`), dates (`days until dec 25`, `next friday + 3 weeks`, `today - 2024-01-01`).
  - Enter copies the result.
- **Web search**: DuckDuckGo (default), Google, Wikipedia, YouTube, OpenStreetMap. Engines are editable in Settings. The query opens in your browser.
- **Row size and app drawer**: rows are Comfortable (64 dp, large icons) by default or Compact (48 dp, small icons, the subtitle on the same line), in Settings → Look or on the first-run card. An optional app drawer, off by default, adds an Apps button beside Settings: an A–Z list of installed apps with a letter strip. Long-press works as in search. A System settings tab can be added next to Apps (Settings → Look). Touching the Apps button builds the list and starts drawing the first screenful of icons before the drawer opens. There is no Files tab (decision 85).
- **Ways to open it**: default Home, Assistant (minimal voice service stub, no voice features), Quick Settings tile, Wick's own search-bar widget for other launchers, launcher app shortcuts, hardware keys (↑ ↓ Enter Tab Esc).
- Export and import of everything as one JSON file. Import first shows how many aliases, snippets and quicklinks the file holds and replaces your data only after you confirm. Offline crash log with "Share last crash". Backup is disabled.
- **Arabic** translation of every screen; RTL layout.

## Prefixes (editable)
Typed actions (no prefix): `timer 10 tea` · `alarm 7:30` · `event dentist tomorrow 3pm` · `uuid` · `pass 20` · `roll 2d6` · `flip` · `rand 1 10` · `upper`/`lower`/`title`/`reverse`/`slug`/`b64`/`unb64`/`urlenc`/`urldec` (a keyword alone transforms the clipboard) · `export` (contacts as vCard, CSV or numbers)

`=` calculator · `>` settings · `@` contacts · `/` files · `;` snippets · `cb␠` clipboard · `ddg␠ g␠ w␠ yt␠ map␠` web

Web prefixes need the trailing space, so `ytmusic` still finds the app.

## Entry points (manifest)
| Component | Purpose |
|---|---|
| `ui.SearchActivity` | LAUNCHER, HOME, ASSIST, SEARCH_LONG_PRESS |
| `ui.SettingsActivity`, `ui.AliasesActivity`, `ui.SnippetsActivity` | internal screens (Settings and Aliases are also launcher shortcuts) |
| `system.TacitTile` | Quick Settings tile |
| `system.SearchWidget` | search-bar widget for other launchers |
| `system.AssistService` + session + recognition stubs | lets Wick be picked as the default assistant |
| `actions.TacitFileProvider` | read-only `content://app.wick.files/<path>` for opening files |

## Privacy
- No manifest declares the INTERNET permission, and `RepoRulesTest` fails the build if one does. Web search, links and WhatsApp open in your browser or in the other app.
- Everything is stored on the device (see below). Android backup is disabled.
- Clipboard history is opt-in and encrypted with AES-256-GCM, with the key in the Android Keystore. Contacts, files and the call action are opt-in too.
- The crash log stays on the device. "Share last crash" sends it only when you choose to.

## Data (all on the device)
| File | Contents |
|---|---|
| SharedPreferences `tacit` | settings, pins, hidden items |
| `files/aliases.csv` | `key,aliases` |
| `files/snippets.csv` | `id,trigger,title,body` |
| `files/clips.bin` | clipboard history, AES-GCM encrypted |
| `files/files.bin` | file index |
| `cache/index.bin` | search index snapshot so the first frame doesn't wait on content providers |
| SharedPreferences `granted_trees` | folders granted with "Choose folders" (not exported in the backup, since the grants can't move between devices) |

Item keys look like `app:<component>:<userSerial>`, `contact:<lookupKey>`, `setting:<action>`, `snippet:<id>`, `shortcut:<pkg>:<id>:<serial>`.

## Dependencies
- **Runtime: none** (platform APIs only).
- **JVM tests:** JUnit 4.13.2.
- **Device tests:** androidx.test runner/rules/core 1.7.0, ext-junit 1.3.0, Espresso core and intents 3.7.0, UI Automator 2.4.0.
- **Benchmark module:** androidx.benchmark macro-junit4 1.5.0.

All versions come from the verified data sheet.

`RepoRulesTest` fails if:
- a runtime `implementation(...)` is added to the app
- any `//` or `/* */` comment appears in any Kotlin source set or the benchmark module
- INTERNET appears in any manifest
- an English string is missing from the Arabic translation

## Tests
| Suite | Where | Command |
|---|---|---|
| JVM unit tests: scorer, calculator, parsing, detectors, CSV, files, file index format and migration, matcher equivalence and speed, search prefilter equivalence and speed, folder-grant names, keystroke budget on 1,000 apps + 3,000 contacts, golden ranking (`golden/ranking.tsv`) and golden file search (`golden/files.tsv`, 50,000 entries) | CI | `./gradlew testDebugUnitTest` |
| Device tests: search screen (Espresso), settings, aliases, quicklinks, actions, drawer and first-run card (UI Automator), screenshots, backup compatibility (formats 1 and 2), app screens, custom intents and the intent sanitizer, pin requests, intent and platform contracts; written but not in the CI list: entry points (one test crashes, see `docs/HANDOFF.md`) and keyboard | CI emulators (API 34, 35, 36) or phone | `./gradlew connectedDebugAndroidTest` |
| Speed: cold, warm and hot startup; frames for a 30-keystroke script; `tacit.query`, `tacit.cache.read`, `tacit.buildViews` and `tacit.firstQuery` trace time; KISS comparison | **your phones** (CI runs it on an API 35 emulator as a non-blocking trend, never as a measurement) | `./gradlew :benchmark:connectedBenchmarkAndroidTest` |
| Speed profile: baseline profile generator | your phone | `./gradlew :benchmark:connectedBenchmarkAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=app.tacit.benchmark.BaselineProfileGenerator`, then copy the generated `*-baseline-prof.txt` over `app/src/main/baseline-prof.txt` |

The fixtures (`app/src/sharedTest/.../Fixtures.kt`, `FileFixtures.kt`) are generated from a fixed seed, so benchmark numbers are comparable between devices and runs. Performance limits live in `Budgets.kt`; golden files, `Budgets.kt`, the workflow and its scripts, `lint-baseline.xml`, `app/build.gradle.kts` and the manifest are protected files that a pull request must list (decisions 66 to 68).

## Not done yet
- **Phone testing and real numbers.** Everything was checked on emulators. Benchmarks are written but need your phones (one flagship, one budget, plus KISS installed).
- **Applying the speed profile on F-Droid installs.** `app/src/main/baseline-prof.txt` is a hand-written starter. Play installs pick it up automatically; F-Droid installs need `androidx.profileinstaller`, which isn't in the verified version sheet. Add it once you confirm the version.
- **F-Droid submission.** The listing text is in `fastlane/` and a draft recipe is in `docs/fdroid/`; the recipe has not been run through F-Droid's tools, and reproducibility on F-Droid's builder is unproven (see `docs/SIGNING.md`).
- detekt and ktlint (versions not in the sheet; `RepoRulesTest` covers the no-comment rule meanwhile)
- FileObserver for files (decision 75)
- Signal and Telegram buttons (the code paths exist, but the buttons aren't shown)
- Third-party widget hosting (deliberately skipped, see `docs/decisions.md`)

## Build
`./gradlew assembleDebug testDebugUnitTest lintDebug` (JDK 17); a new lint error fails the build, existing findings are in `app/lint-baseline.xml`. CI: `.github/workflows/android.yml` uploads the debug APK and the unsigned release APK. CI never signs: stable releases are signed by the owner on their own computer, see `docs/SIGNING.md`.

Toolchain (from `docs/kotlin-android-verified-data-2026-10-07.json`): AGP 9.4.0, Kotlin 2.4.20, Gradle 9.7.1, compileSdk 37, targetSdk 36, minSdk 29.

Licence: GPL-3.0, see `LICENSE`. Icon licences are in `NOTICE`.
