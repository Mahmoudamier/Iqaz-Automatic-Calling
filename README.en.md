# Ranna – Automatic Calling Assistant

Ranna is a native Android app that runs a hands-free calling routine over a saved contact list with a single tap. **Version 1.1.0** adds full Arabic/English support, reliable call-audio speakerphone control, and two independent calling modes per contact.

1. Call the first selected contact in the **Short Ringing** group.
2. Let the phone ring **3 or 4 times** (configurable), then end the call if nobody answers.
3. Wait **5 seconds** (configurable) and call the next contact.
4. After all Short Ringing contacts, call the **Full Ringing** contacts, which ring until answered, declined, or ended by the network — no short ring timer.
5. Answered calls are **never** ended by Ranna automatically; the queue pauses while the call is active and asks before continuing (unless automatic continuation is enabled in Settings).

Built with Kotlin, Jetpack Compose, Room, the Android Telecom framework, and a foreground `phoneCall` service. Supports Android 10+ (API 29–35) with particular attention to Samsung Galaxy A16/A18 on One UI.

---

## Download & install

| Item | Value |
| --- | --- |
| Signed release APK | `dist/Ranna-v1.1.0-release.apk` |
| Gradle output copy | `app/build/outputs/apk/release/app-release.apk` |
| Package | `com.ranna.callingassistant` (unchanged) |
| Version | 1.1.0 (versionCode 2) |
| Min / target SDK | 29 (Android 10) / 35 (Android 15) |
| Size | ~41.4 MB |
| SHA-256 | `8fabb85342e8a6a358e1f40ffd115b3eb84800d61b5d1fd744ddf3685418983a` |
| Signing | APK Signature Scheme v2, RSA 2048, certificate `CN=Ranna, O=Ranna, L=Cairo, C=EG` |
| Certificate SHA-256 | `38e7241401c134f8db6811e1ad99f42ba87395e70445d49b89afa2162c822e9e` (identical to v1.0.0) |

The APK is signed with the same local release keystore as v1.0.0 (`keystore/ranna-release.jks`, credentials in `keystore.properties`). Keep that keystore safe: future updates must be signed with the same key to install over this version.

### Updating from v1.0.0 without losing data

The package name (`com.ranna.callingassistant`) and the signing certificate are unchanged, so Android treats v1.1.0 as an in-place update:

- **Existing contacts** are migrated into the **Short Ringing** group in their old order.
- **Existing call history** is kept and shown with the new localized labels (old English history strings are translated when the app is in Arabic).
- **Existing settings** are kept. The old "Pause when someone answers" switch maps to the new "Continue automatically after an answered call" switch with the opposite value, so the behaviour you had in v1.0.0 stays the same. The new "Automatic Speakerphone" setting starts **on**.
- The app never deletes or resets your database during the update. The Room database is upgraded with a v1 → v2 migration (`ALTER TABLE` only).

### Option A – Copy to the phone

1. Connect the Samsung phone to the PC with a USB cable (allow file transfer).
2. Copy `dist/Ranna-v1.1.0-release.apk` to the phone's `Download` folder.
3. On the phone, open **My Files → Downloads → Ranna-v1.1.0-release.apk** and tap **Install**. When installing over v1.0.0, Android shows an **Update** prompt — your data stays intact.
4. If prompted, allow **Install unknown apps** for My Files. If Play Protect warns about an app from outside the store, tap **More details → Install anyway**.

### Option B – Install / update over ADB

```bash
adb install -r Ranna-v1.1.0-release.apk
```

`-r` reinstalls while keeping app data. Do **not** run `adb uninstall` first unless you are willing to lose contacts, history, and settings.

### If Android refuses to install the update

`INSTALL_FAILED_UPDATE_INCOMPATIBLE` or "App not installed" means the installed copy was signed with a different key than this APK (for example, a debug build or a build from another machine). This cannot happen when updating from the delivered `Ranna-v1.0.0-release.apk` because both use the same keystore. If the keystore were ever lost, a new key could not update the old install; the only options would be to restore the original keystore, or uninstall (losing data) and install the new build.

---

## What's new in 1.1.0

| Area | Change |
| --- | --- |
| **Language** | Full Arabic and English UI, notifications, errors, status lines, and history. Switch from the top-bar language pill or **Settings → Language**, at any time, with no restart. Arabic switches the whole layout to RTL, English to LTR; the choice is saved. |
| **Speakerphone** | Clear speaker button on the active-session card and on the in-call screen, with ON/OFF status. New **Automatic Speakerphone** setting turns the loudspeaker on when each outgoing call starts; a manual toggle during a call always wins. Uses official Telecom call-audio APIs only. |
| **Two calling modes** | Each contact belongs to **Short Ringing (3–4 rings)** or **Full Ringing** (rings until answered, declined, or ended by the network). Each group has its own select/clear, add, import, move, and reorder controls. |
| **Answered calls** | Never auto-terminated. The queue pauses while the call is active; after the call ends Ranna pauses and asks you to tap Resume unless **Continue automatically after an answered call** is enabled. |
| **Dashboard** | App name, language switch, setup status, two group counts, large START, PAUSE/RESUME, STOP, current contact and number, current calling mode, progress (`5 / 30`), live status, speaker toggle, and a daily summary card with a shortcut to History. |
| **History** | Each row shows the outcome, the calling mode, duration/ring time, and a localized reason. |
| **Data** | Room v1 → v2 migration preserves contacts, history, and settings. |

---

## First-run setup on the Samsung phone

Ranna needs a few system grants before it can place and end calls by itself. Open Ranna and tap the setup banner at the top of the Contacts tab (or **Settings → Setup & permissions**); it walks through every step and shows a green check when each one is done.

### 1. Phone permissions

Allow **Phone** (`CALL_PHONE`, `READ_PHONE_STATE`, `READ_CALL_LOG`, `ANSWER_PHONE_CALLS`) and, optionally, **Contacts** (`READ_CONTACTS`, only needed to import phone contacts).

### 2. Make Ranna the default phone app

Tap **Choose Ranna** and select **Ranna** in the system dialog. Android 10+ only lets the default phone app observe and end calls through Telecom. Ranna implements a full `InCallService` and in-call screen, so it works as a real dialer.

Samsung path if the dialog does not appear: **Settings → Apps → Choose default apps → Phone app → Ranna**.

### 3. Notifications

Needed for the ongoing calling notification with Pause/Resume/Stop and for the incoming-call screen.

### 4. Battery: Unrestricted (important on Samsung)

Tap **Allow background use**, then on One UI also add Ranna to **Never sleeping apps** (**Settings → Battery → Background usage limits**) and turn off **Remove permissions if app isn't used** in App info.

### 5. Add contacts

- **Phone contacts** – import from the address book (searchable, multi-select, duplicates skipped). The import sheet lets you choose the target group: **Short Ringing (3–4 rings)** or **Full Ringing**.
- **Add manually** – type a name and number; the dialog also lets you choose the group.
- Contacts can be moved between groups, reordered inside their group, and removed from the row's ⋮ menu.

---

## Using Ranna

### Dashboard (Contacts tab)

- **Setup banner** – only shown while something is missing.
- **Session card** – when idle: ready count, description of the routine, chips for Short Ringing ring count, selected Full Ringing count, delay, speakerphone mode, and answered-call handling; plus the last session summary. While running: current contact, number, mode pill, live status, ring dots (Short Ringing only), `current / total` progress, counts, **PAUSE/RESUME**, **STOP**, and the **Speaker: ON/OFF** button.
- **Today card** – today's attempts, answered and no-answer counts, with a shortcut to History.
- **Group sections** – **Short Ringing** and **Full Ringing**, each with its own header (title, badge, count, Select all / Clear all) and empty state with Add / Import buttons.

### Contact rows

Each row shows a checkbox, avatar, name, number, mode badge (e.g. `3 rings` or `Full`), and — during and after a session — that contact's live status (`Queued`, `Calling…`, `Answered`, `No answer`, `Failed`, `Cancelled`). The ⋮ menu offers **Move to Full Ringing / Move to Short Ringing**, **Move up**, **Move down**, and **Remove**. Duplicate numbers are rejected.

### Calling order

Selected contacts are queued **Short Ringing first, then Full Ringing**, each group in the order shown on screen. The list is locked while a session is running.

### Buttons and their exact behavior

| Control | Behavior |
| --- | --- |
| **START CALLING** | Starts from the first selected Short Ringing contact, then the Full Ringing contacts. Refuses to start if setup is incomplete, nothing is selected, or another call is active. |
| **Pause** | If a Short Ringing call is still dialing/ringing, that attempt is ended and will be retried after Resume. If the call was answered, Pause does **not** hang it up; the call stays connected and the queue waits. |
| **Resume** | Continues from the paused contact after the configured delay. |
| **Stop** | Ends the session immediately. If a call placed by Ranna is active or answered, Stop hangs it up — this explicit action is the only way Ranna ends an answered call. |
| **Speaker: ON / OFF** | Manual speakerphone toggle for the current call (enabled while a call is up). Always overrides the automatic speakerphone for that call. |

### Two calling modes in detail

**Short Ringing (3–4 rings)** — existing v1 behaviour, now selectable between 3 and 4 rings. The timer starts when Telecom reports `RINGING`, or after an 8-second dialing grace period if the carrier never reports it. When `rings × seconds-per-ring` elapses and the call is still unanswered, Ranna disconnects. If the call is answered at any point, the timer is cancelled and the call is never auto-ended.

**Full Ringing** — no 3–4 ring timer and no artificial short timeout. Ranna keeps the call ringing until:
- the contact answers → the call stays connected until either side ends it (never auto-ended; Stop is the only exception);
- the contact declines, the line is busy, the network rejects/ends the call → recorded with the specific reason (`Busy`, `Declined`, `Missed`, `Restricted`, `Answered elsewhere`, `Ended by the other side`, …);
- **anti-stuck guards**:
  - if Telecom removes the call from its call list without a state change, Ranna waits a 2-second grace period and then treats the call as ended, so the queue cannot hang;
  - a **15-minute safety cap** per call ends a call that never produced any termination event (recorded as `No answer — ended by the 15-minute safety limit`). This is an anti-stuck guard for broken network signalling, not a ring limit.

### Answered calls

- Ranna never hangs up an answered call automatically.
- While the answered call is active, the queue is paused (`CallActive`).
- When the call ends, Ranna records the talk time and — unless **Continue automatically after an answered call** is on — pauses with "Call with … ended. Tap Resume to continue."
- With automatic continuation on, Ranna waits the configured delay after the call ends and moves to the next contact.

### Settings tab

- **Language** – English / العربية. Can be changed at any time, including during a session.
- **Short Ringing group**
  - **Rings before ending** – 3 or 4 (default 3).
  - **Wait between calls** – default 5 s (range 1–60).
  - **Seconds per ring (estimate)** – default 4 s (range 2–8).
  - Shows the estimated ringing time (`rings × seconds-per-ring`) and explains Full Ringing behaviour.
- **Automation & audio**
  - **Automatic speakerphone** – default on. Turns the loudspeaker on at the start of each outgoing call; off keeps the earpiece (or connected headset).
  - **Continue automatically after an answered call** – default off (pause and ask after an answered call ends).
  - **Skip unanswered & failed calls** – default on. Off pauses after an unsuccessful call until you tap Resume.
  - Note that answered calls are never ended by Ranna's timer.
- **Setup & permissions** – opens the setup sheet.
- **How ring counting works** – the platform limitation and Ranna's estimate.
- **About** – version, privacy note, and **Reset settings to defaults** (keeps the selected language).

### History tab

Every attempt is stored locally with contact, number, outcome, calling mode, time, duration/ring time, and a localized reason. Grouped by day with Today/Yesterday labels in the selected language, a daily summary, and Clear.

### Keypad (manual dialer)

Because Ranna is the default phone app it also provides a keypad from the top bar. Manual calls also follow the **Automatic Speakerphone** setting (through Telecom's official extra and `CallSessionManager`). The keypad can fall back to the system dialer when Ranna is not the default phone app.

### Language & RTL behaviour

- The in-app language is stored in DataStore (`app_language`) and applied instantly without restarting the Activity or the app.
- Arabic uses `LayoutDirection.Rtl`; every screen, row, dialog, bottom sheet, notification action, and the in-call screen mirror automatically. English uses LTR.
- Arabic typography resets letter spacing to zero and increases line height so cursive joining is not clipped.
- Session statuses, errors, and history are stored as language-neutral codes, so switching language re-renders existing history and the live status line. Legacy v1 English history strings are mapped to localized text.
- Numbers, phone numbers, `CALL_PHONE`-style permission names, VoLTE/Wi-Fi terms, and keypad letters (ABC, DEF…) stay in Latin script by design.

---

## Speakerphone: how it works and its limits

Ranna never touches media volume and never uses deprecated audio-manager hacks. It routes the real cellular call audio through the official Telecom APIs:

1. **Request**: before every outgoing call, Ranna passes `TelecomManager.EXTRA_START_CALL_WITH_SPEAKERPHONE` (true/false according to the setting) to `TelecomManager.placeCall()`.
2. **Enforce on Android 14+ (API 34+, including Galaxy A16/A18 on Android 14/15)**: `InCallService` reports `CallEndpoint`s. Ranna picks `CallEndpoint.TYPE_SPEAKER` and calls `InCallService.requestCallEndpointChange(endpoint, executor, OutcomeReceiver)`. If the endpoint list has not arrived yet, Ranna waits briefly and, if the device ignored the extra, falls back once (guarded) to the legacy route call.
3. **Enforce on Android 10–13 (API 29–33)**: Ranna uses `InCallService.setAudioRoute(CallAudioState.ROUTE_SPEAKER)` — the only public call-audio routing API on those releases — and `ROUTE_EARPIECE` / the previous headset route when turning the speaker off.
4. **State display**: the ON/OFF status comes from Telecom's actual `CallEndpoint` / `CallAudioState` callbacks, not from a local guess, with an optimistic update while an endpoint change is pending.
5. **Manual override**: tapping the speaker button sets a per-call override flag; the automatic rule will not fight the user for the rest of that call. Turning the speaker off restores the previous non-speaker endpoint (Bluetooth headset → wired headset → earpiece) when still available.

**Limits to be aware of**

- Call-audio routing is ultimately granted by Telecom and the device's audio HAL. On some Samsung/Bluetooth combinations the route change can take a moment or be deferred while a Bluetooth SCO link is connecting; Ranna's status follows what Telecom reports.
- The fallback in step 2 exists for Android 14+ devices that do not publish endpoints promptly; it is guarded to run at most once per call.
- During an incoming call, the speaker state follows the same call-audio APIs; answering uses the current route.
- These flows could not be exercised on a physical Galaxy A16/A18 in this build environment (see Verification status); the code paths are compile-checked and lint-clean, and the API usage follows the official Telecom contracts.

---

## How the automatic ring-and-hang-up actually works (Short Ringing)

### The restriction Android imposes

Android does not expose how many times the phone has rung at the other end. Call state comes from the modem/Telecom stack, and the timing of the `RINGING` state (or its absence) varies by carrier, VoLTE, Wi-Fi Calling, and network conditions. Any app claiming an exact remote ring count is estimating.

### Ranna's approach

1. Ranna places the call through `TelecomManager.placeCall()` as the default dialer.
2. It watches the call through its own `InCallService` / `CallSessionManager`.
3. **If Telecom reports `STATE_RINGING`**: the ring timer starts at that moment.
4. **If Telecom never reports `STATE_RINGING`**: Ranna waits an 8-second dialing grace period and starts the estimate anyway; the status line says "(estimated)".
5. The hang-up moment is `rings × secondsPerRing` after the timer starts. With defaults that is `3 × 4 s = 12 s` of estimated ringing (or `4 × 4 s = 16 s` with 4 rings).
6. Ranna disconnects via `Call.disconnect()` only while the call is still unanswered. A 6-second hang-up timeout guards against a stuck disconnect; if the call still cannot be ended, the session stops with a clear error instead of continuing blindly.
7. **The instant Telecom reports `ACTIVE` or `HOLDING`, the ring timer is cancelled and the call is treated as answered.** Ranna never hangs up an answered call automatically.

### Tuning and limitations

- Ring cadence differs by carrier/country (roughly 3–5 s of ringback plus a pause). Default 4 s per ring is a good average; tune **Seconds per ring** if calls end too early or ring too long.
- If a person answers just before the estimate expires, there is an inherent sub-second race; Ranna re-checks the latest call state immediately before hanging up and cancels if answered.
- VoLTE / Wi-Fi Calling may start ringback before or after the `RINGING` state; the 8-second grace fallback covers missing `RINGING`.
- Carrier announcements ("the number you dialed…") count as ringing time.
- These estimates apply **only** to Short Ringing contacts. Full Ringing contacts have no ring timer.

### Platform limits Ranna respects

- **Background activity starts**: Ranna uses a foreground service and notifications (with full-screen incoming-call notifications when allowed).
- **Foreground service type `phoneCall`**: declared with `FOREGROUND_SERVICE_PHONE_CALL` and `MANAGE_OWN_CALLS`.
- **Default dialer role**: requested through `RoleManager.ROLE_DIALER` with an explanation.
- **`InCallService` UI**: Ranna's in-call screen is shown by its `InCallService`; the system ringtone plays normally.
- **Battery optimization**: requested through the official system dialog, not silently forced.

---

## Permissions explained

| Permission | Why Ranna needs it |
| --- | --- |
| `CALL_PHONE` | Place calls via Telecom and the manual dialer. |
| `READ_PHONE_STATE` | Check whether another call is already active before starting a session. |
| `READ_CALL_LOG` | Required by Android for an app holding the default-dialer role. Ranna does not read or upload your call log. |
| `ANSWER_PHONE_CALLS` | Answer/decline incoming calls from Ranna's in-call screen. |
| `READ_CONTACTS` | Optional: import names/numbers from the address book. |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_PHONE_CALL` | Keep the calling routine alive between calls and during calls. |
| `MANAGE_OWN_CALLS` | Telecom capability required for a calling app. |
| `POST_NOTIFICATIONS` | Ongoing session notification with Pause/Resume/Stop and incoming-call notifications. |
| `USE_FULL_SCREEN_INTENT` | Show the incoming-call screen over the lock screen. |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Ask the user (in setup) for the battery exemption needed on Samsung devices. |

Ranna stores contacts, history, and settings only on the device (Room database + DataStore). Cloud backup and device transfer are disabled via backup rules; there is no internet permission, no analytics, and no network code.

---

## Architecture

Clean Architecture with manual dependency injection and a single-activity Compose UI:

```
app/src/main/java/com/ranna/callingassistant/
├── RannaApplication.kt          Application: container, notification channels, AppLocale mirror
├── di/AppContainer.kt           Manual DI graph
├── i18n/
│   ├── AppStrings.kt            Compile-checked English + Arabic string tables
│   └── Localization.kt          LocalStrings/LocalAppLanguage, AppLocale, status/error/history localization
├── domain/
│   ├── model/                   AppLanguage, Contact (+CallingMode), CallSettings, SessionModels, TelecomModels, CallHistory, AttemptResult
│   ├── repository/              Repository interfaces
│   └── usecase/                 Contact / History / Settings / Session use cases
├── data/
│   ├── local/                   Room entities, DAOs, RannaDatabase (v2 + MIGRATION_1_2)
│   └── repository/              Repository implementations, DeviceContactsDataSource
├── service/
│   ├── CallSessionManager.kt    Live Telecom calls, disconnect classification, speakerphone routing
│   ├── RannaInCallService.kt    InCallService: call/audio/endpoint callbacks, in-call UI
│   ├── RannaCallService.kt      Foreground phoneCall service: queue engine, Short/Full modes, history
│   └── CallNotificationHelper.kt Localized notification channels and builders
├── system/DeviceStatus.kt       Permission, role, notification, battery checks
├── util/                        PhoneNumbers, TimeFormat, QueueOrder
└── ui/
    ├── MainActivity.kt          Top bar (language + setup + keypad), tabs, launchers, setup flow
    ├── MainViewModel.kt         UI state from repositories + session + language + audio
    ├── InCallActivity.kt        Full-screen call UI (answer/decline/end/mute/speaker status)
    ├── components/              Shared Compose components
    ├── screens/                 Contacts (two groups), History, Settings, Import sheet, Setup sheet, Dialer sheet
    └── theme/                   Material 3 theme, RTL layout direction, Arabic typography
```

### How a session flows

1. `MainViewModel` collects selected contacts and calls `StartCallingSessionUseCase`, which orders them with `QueueOrder.buildQueue` (Short Ringing first, then Full Ringing) and starts `RannaCallService` with the queue JSON (including each contact's mode).
2. `RannaCallService` calls `startForeground()` with a `phoneCall` notification, then runs the queue in a coroutine.
3. For each contact it calls `manager.prepareOutgoingCall(settings.autoSpeakerphone)`, then `TelecomManager.placeCall()` with the speakerphone extra, and tracks the outgoing call through `CallSessionManager.snapshot` and a `Channel` of updates.
4. Short Ringing attempts run the ring ticker (250 ms) and disconnect at `rings × secondsPerRing`; Full Ringing attempts poll every 500 ms with the 15-minute safety cap and absent-call grace.
5. Answered calls cancel any ring timer, keep the call connected, and pause the queue (`CallActive`). After the call ends the engine either pauses with `Paused(ANSWERED, name)` or continues automatically, based on the setting.
6. Each attempt is written to Room history with a stable reason code and the calling mode; the UI renders statuses and history in the current language.
7. On completion, stop, or error, the service records final counts, removes the ongoing notification, and stops itself.

### Tech stack

- Kotlin 2.0.21, AGP 8.7.3, Gradle 8.11.1, JDK 17
- compileSdk / targetSdk 35, minSdk 29
- Jetpack Compose (BOM 2024.12.01, Material 3 1.3.1), Activity Compose 1.9.3, Lifecycle 2.8.7
- Room 2.6.1 (KSP), DataStore Preferences 1.1.1, Kotlin Coroutines
- Android Telecom APIs, foreground service, notifications

---

## Build from source

Requirements: JDK 17, Android SDK with platform 35 and build-tools 35.0.0. Android Studio creates `local.properties` automatically with `sdk.dir` pointing to your SDK (never commit this file).

```bash
cd Ranna-Automatic-Calling
./gradlew.bat testDebugUnitTest lintDebug assembleRelease --console=plain
```

- Unit tests: `app/build/reports/tests/testDebugUnitTest/index.html`
- Lint report: `app/build/reports/lint-results-debug.html`
- Release APK: `app/build/outputs/apk/release/app-release.apk` (copied to `dist/Ranna-v1.1.0-release.apk`)

Release signing reads `keystore.properties` (store file `keystore/ranna-release.jks`, alias `ranna`). Debug builds use the `.debug` applicationId suffix and debug signing, so debug and release can be installed side by side.

### Verification status

Verified automatically in this build environment:

- `testDebugUnitTest`: **25/25 tests passed**
  - `PhoneNumbersTest` – number cleaning/validation, dedupe keys, initials, settings clamping (3–4 rings), defaults (3 rings, 5 s delay, 4 s per ring, auto speaker on, auto-continue off), calling-mode helpers, duration formatting.
  - `QueueOrderTest` – Short Ringing always before Full Ringing, saved order within each group, unselected excluded, deterministic tie-break.
  - `LocalizationTest` – every English and Arabic string non-blank and structurally identical; Arabic text really in Arabic script; technical tokens stay Latin; `fmt` placeholders; all history codes localized; legacy v1 English history strings translated; session statuses, errors, and domain labels localized.
  - `RannaDatabaseMigrationTest` (Robolectric, SDK 34, real SQLite file created with the exact v1 schema) – runs `MIGRATION_1_2` and verifies contacts and history survive with `mode = SHORT` and `sortOrder = id`; then moves a migrated contact to Full Ringing, adds a new contact, rejects duplicates, and reorders inside a group.
- `lintDebug`: **0 errors, 43 warnings** (all dependency-version notices and obsolete-SDK hints; no functional or permission warnings).
- `assembleRelease`: **BUILD SUCCESSFUL**; APK verified with `apksigner verify` (v2 scheme, certificate SHA-256 `38e72414…` identical to v1.0.0) and `aapt2 dump badging` (`com.ranna.callingassistant`, versionCode 2, versionName 1.1.0, minSdk 29, targetSdk 35).

**Not verified on a physical device:** no Android phone or emulator was attached to this environment. The following items require a real Galaxy A16/A18 (or other Android 10–15 device) and were **not** runtime-tested here:

1. Installing v1.1.0 over v1.0.0 and seeing old contacts/history/settings in the upgraded app.
2. Actual ring-and-hang-up timing on Short Ringing with 3 and 4 rings.
3. Full Ringing until answer/decline/busy/network end, including the 15-minute safety guard.
4. Answered-call handling: queue pause, Resume prompt, and automatic continuation.
5. Speakerphone turning on automatically at call start and manual ON/OFF during an active call (especially on Samsung Android 14/15).
6. RTL layout and Arabic text rendering on a physical screen, and notification text after switching language.
7. Background/battery behaviour on One UI.

Please run through these on the phone; the sections above describe the expected behaviour for each.

---

## Testing checklist (for the phone)

| # | Check | Expected |
| --- | --- | --- |
| 1 | Install over v1.0.0 | Update installs; old contacts appear under Short Ringing in the old order; history and settings are intact. |
| 2 | Switch English ↔ العربية in Settings and from the top bar | All screens, dialogs, sheets, notifications, and the in-call screen switch instantly; layout flips RTL/LTR; choice survives app restart. |
| 3 | Short Ringing with 3 rings and with 4 rings | Unanswered call ends after the estimated window (`rings × seconds/ring`); status shows the ring dots and "estimated" when applicable. |
| 4 | Full Ringing, unanswered but network ends call (busy/decline) | Call rings without the short timer; outcome recorded with the specific reason; queue moves on. |
| 5 | Full Ringing, answered | Call stays connected; queue pauses; after hang-up, Resume prompt appears (unless auto-continue is on). |
| 6 | Short Ringing, answered before the timer | Call is never hung up; same answered-call flow as #5. |
| 7 | Pause during a ringing call | The ringing call ends, the contact is marked cancelled and retried after Resume. |
| 8 | Pause during an answered call | Call stays connected; queue waits; Resume keeps the call. |
| 9 | Stop during an answered call | The call ends; session stops; summary shows counts. |
| 10 | Automatic Speakerphone ON | Each outgoing call starts on the loudspeaker; status pill shows "Speaker on". |
| 11 | Automatic Speakerphone OFF | Each outgoing call starts on the earpiece (or connected headset); status shows "Earpiece". |
| 12 | Manual speaker toggle during a call | Toggles the real call audio; automatic setting does not override the manual choice for that call. |
| 13 | Move contact between groups / reorder / remove / multi-select | Group counts update; calling order follows Short first then Full; duplicates rejected; removal keeps history. |

---

## Troubleshooting on the phone

| Symptom | Fix |
| --- | --- |
| Setup pill says the default phone app is missing | Settings → Apps → Choose default apps → Phone app → Ranna. |
| Session stops between calls | Battery → Background usage limits → Never sleeping apps → add Ranna; set Ranna's battery to Unrestricted. |
| Short Ringing calls end too early or ring too long | Adjust **Seconds per ring** in Settings (4 s default; try 5 s if the other side hears too few rings, 3 s if too many). |
| No ringing state, call cut at the wrong time | Carrier/VoLTE may not report `RINGING`; Ranna uses the 8 s grace period + estimate. |
| Full Ringing call still ends after 15 minutes | That is the anti-stuck safety cap for calls with no termination event from the network; the history reason says so. |
| Speakerphone does not switch on some calls | Check that a call is actually up (the button is enabled while a call exists); Bluetooth headsets may take a moment to connect; the status pill reflects Telecom's real route. |
| App still shows English after switching | The switch is instant; if a notification was already showing, it updates with the next state change. Reopen the app if a system-cached notification lingers. |
| App says a call is already active | A call is in progress on the phone; end it and start again. |
| No in-call screen on the lock screen | Allow notifications and full-screen intents for Ranna in Settings → Apps → Ranna. |

---

## Known limitations

- Remote ring count is not observable on Android; the Short Ringing timer is an estimate, documented above.
- Answered calls are never ended automatically by design; only the explicit Stop action (or the other party hanging up) ends them.
- Full Ringing has a 15-minute per-call safety cap so a missing network termination event cannot freeze the queue forever.
- Speakerphone routing depends on Telecom and the device audio stack; the automatic rule uses the official extra plus `CallEndpoint` (Android 14+) or `setAudioRoute` (Android 10–13) and a single guarded fallback on Android 14+.
- No bundled Arabic font: Arabic is rendered with the device's system font (Noto Naskh/Droid Arabic on Samsung), which shapes Arabic correctly.
- The first call after a reboot requires Ranna to have been opened at least once (Android does not deliver dialer role bindings to a stopped app until launch).
- Some Samsung regional firmware may reset the default phone app after major system updates; re-select Ranna if prompted.
- No multi-SIM selection UI: calls use the system default SIM.
