# Iqaz – Automatic Calling Assistant (formerly Ranna)

Iqaz is a native Android app that runs a hands-free calling routine over a saved contact list with a single tap. **Version 1.6.0** adds **daily repeating schedules** on top of 1.5.0: a schedule can now call the same contacts in the same order every day at the same local time until you turn it off or delete it (first call today if the time is still ahead, otherwise tomorrow), while one-time schedules behave exactly as before. (1.5.0 renamed the app from Ranna to **Iqaz** (إيقاظ) with a new logo and identity; the package name and signing certificate never changed, so 1.6.0 is still an in-place update with all data preserved.)

Still here from 1.4.0: the **calling-order setting** (Short Ringing first by default, or Full Ringing first), **scheduled calling** (a new Schedule tab with exact alarms, reboot/time-change re-arming, and no overlap with a running session), and **flexible retries 0–3 for Short Ringing only** (Full Ringing is still always exactly one attempt, and answer detection — immediate end on `ACTIVE` — is unchanged).

What 1.3.0 added is still here:

1. **Full Ringing never retries (critical fix):** each Full Ringing contact is called **exactly once**. When a Full Ringing call ends (no answer, busy, rejected, unavailable, network error, unknown), the result is recorded and the queue moves straight to the next contact. The same contact is never re-called and duplicate Android call-state callbacks cannot restart it. Retry settings (retry count, retry delay) apply to **Short Ringing only**; there is no option to enable retries for Full Ringing. Answered calls are still ended immediately in both modes.
2. **Clear explanations for every call result:** tap any row in **History** to open a detail sheet showing what happened, possible reasons, whether the issue is on your phone / the recipient / the network, whether the recipient definitely rejected the call, whether the exact cause can be determined, and what the app did next. Uncertain causes are never stated as facts.
3. **Organised Settings that apply live:** Settings is grouped into clear sections (Language, Calling order, Calling rhythm, Rules & audio, Retry — Short Ringing only, Notifications, Display), every option explains itself and shows its current value, and changes are saved immediately and picked up from the next contact without interrupting the active call.

The calling routine itself is unchanged apart from the chosen order and retry count:

1. Call the first selected contact in the group chosen by **Calling order** (Short Ringing by default, or Full Ringing if you switch it).
2. Let a Short Ringing call ring **3 or 4 times** (configurable), then end the call if nobody answers.
3. If someone answers, end the call immediately, wait the delay between contacts (**5 s** default), and call the next contact.
4. Full Ringing contacts ring until answered, declined, or ended by the network — no short ring timer. If someone answers, the call is ended immediately. Each Full Ringing contact is called once and never retried.
5. If a Short Ringing call fails, retry that contact up to the configured **retry count** (default 1, range 0–3) after the retry delay, then continue.

Built with Kotlin, Jetpack Compose, Room, the Android Telecom framework, and a foreground `phoneCall` service. Supports Android 10+ (API 29–35) with particular attention to Samsung Galaxy A16/A18 on One UI.

---

## Download & install

| Item | Value |
| --- | --- |
| Signed release APK | `dist/Iqaz-v1.6.0-release.apk` |
| Gradle output copy | `app/build/outputs/apk/release/app-release.apk` |
| Package | `com.ranna.callingassistant` (unchanged) |
| Version | 1.6.0 (versionCode 7) |
| Min / target SDK | 29 (Android 10) / 35 (Android 15) |
| Size | ~42.4 MB (44,475,284 bytes) |
| SHA-256 | `5cd087c3761080cf6c28caa3de26feae7767e1fe93202e6214c0e97252a405c8` |
| Signing | APK Signature Scheme v2, RSA 2048, certificate `CN=Ranna, O=Ranna, L=Cairo, C=EG` |
| Certificate SHA-256 | `38e7241401c134f8db6811e1ad99f42ba87395e70445d49b89afa2162c822e9e` (identical to v1.0.0 – v1.5.0) |

The APK is signed with the same local release keystore as every earlier version (`keystore/ranna-release.jks`, credentials in `keystore.properties`). Keep that keystore safe: future updates must be signed with the same key to install over this version.

### Updating from any earlier version (v1.0.0 – v1.5.0) without losing data

The package name (`com.ranna.callingassistant`) and the signing certificate are unchanged, so Android treats v1.6.0 as an in-place update. **v1.6.0 makes no database schema change** (Room stays at v3); the only storage change is three new fields (`repeatDaily`/`repeatHour`/`repeatMinute`) in the separate schedules file, encoded backwards-compatibly — older one-time schedules stay one-time, and contacts, history, settings and schedules are all preserved exactly as they were.

- **Contacts are preserved** exactly as they are (group, order, selection, numbers, imported group names). Nothing is re-created or moved.
- **History is preserved** and keeps rendering with the localized labels.
- **Settings are preserved.** Existing keys are untouched. Retry is now stored as `retry_count`; on the first read of an old install it is derived from the old `max_attempts` value (`max_attempts − 1`, clamped to 0–3), so **max attempts 2 → 1 retry**, **1 → 0 retries**: the old behaviour is kept. Calling order defaults to **Short Ringing first** (the old behaviour). Both old and new keys are kept in sync.
- **Schedules live in a separate DataStore file** (`ranna_schedules`), so **Reset settings** in the app never deletes your schedules, and schedules are kept across updates.
- The app never deletes or resets your database during the update.

### Option A – Copy to the phone

1. Connect the Samsung phone to the PC with a USB cable (allow file transfer).
2. Copy `dist/Iqaz-v1.6.0-release.apk` to the phone's `Download` folder.
3. On the phone, open **My Files → Downloads → Iqaz-v1.6.0-release.apk** and tap **Install**. When installing over an older version, Android shows an **Update** prompt — your data stays intact.
4. If prompted, allow **Install unknown apps** for My Files. If Play Protect warns about an app from outside the store, tap **More details → Install anyway**.

### Option B – Install / update over ADB

```bash
adb install -r Iqaz-v1.6.0-release.apk
```

`-r` reinstalls while keeping app data. Do **not** run `adb uninstall` first unless you are willing to lose contacts, history, and settings.

### If Android refuses to install the update

`INSTALL_FAILED_UPDATE_INCOMPATIBLE` or "App not installed" means the installed copy was signed with a different key than this APK (for example, a debug build or a build from another machine). This cannot happen when updating from any delivered `Ranna-v1.x.x-release.apk` because all of them use the same keystore.

---

## What's new in 1.6.0

| Area | Change |
| --- | --- |
| **Daily repeating schedules** | Any schedule can now repeat daily: the same contacts (snapshot) and calling order run every day at the same local time until the schedule is disabled or deleted. The sheet shows a **Daily repeat** option (*"Call the same contacts every day at this time until you turn it off or delete it"*), a summary line (*"Repeat: every day at HH:MM"*), and the first call (*"First call: …"* — today if that time is still ahead, otherwise tomorrow). Schedule rows show a **يوميًا (daily)** badge and a *"Scheduled · repeats daily"* status. |
| **Automatic advance** | After every handled daily occurrence — started, skipped because a session was running, needs-setup/needs-action, or missed — the same schedule record advances in place to the next day at the same local wall-clock time (DST- and time-zone-safe; the stored instant is recomputed from local time). The same occurrence can never run twice, a missed occurrence is recorded and the schedule continues the next future day, and the contact snapshot/order never changes between days. |
| **One-time schedules unchanged** | Schedules without the daily flag keep the exact pre-1.6 behaviour (consumed once, never re-armed), and daily and one-time schedules do not interfere with each other. |
| **Storage compatibility** | New `repeatDaily`/`repeatHour`/`repeatMinute` fields in the separate schedules DataStore file, encoded backwards-compatibly: legacy entries without them stay one-time schedules, and a daily entry saved without an hour falls back to its trigger's local time. No Room schema change. |
| **Verification** | 92 unit tests passing on the 1.6.0 code (including new `DailyRepeatScheduleTest` and `ScheduleCoordinatorTest` coverage: daily advance, DST wall-clock, missed/skipped continuation, duplicate-delivery guard, one-time vs daily isolation, and codec round-trips) and a signed release build with the same certificate. Not yet verified on a physical device. |

## What's new in 1.5.0

| Area | Change |
| --- | --- |
| **Rename: Ranna → Iqaz** | The app is now called **إيقاظ (Iqaz)** on the device (its former name was Ranna). The package name (`com.ranna.callingassistant`), namespace and signing certificate are unchanged, so v1.5.0 installs in place over any earlier version with contacts, history, settings and schedules preserved. |
| **New logo** | A new launcher icon ships at every density (foreground + round): a deep-navy roundel with a crescent-and-mosque skyline under a gold arch, and the إيقاظ wordmark. |
| **New colors** | The palette is extracted from the logo: deep navy `#05162A` backgrounds/surfaces, royal blue secondaries, cream-gold `#F2D8A7` primary actions and dawn-amber highlights, in a unified dark theme (the old teal/green accents are gone). |
| **Contacts screen redesign** | The Contacts screen is restyled in the new identity (group tabs, hero/session cards, contact rows and status chips) with the same features and behaviour: Short/Full Ringing groups, import from the phone and from contact groups, reordering, moving between groups, and per-contact statuses. |
| **Calling logic unchanged** | No behaviour change to ringing (Short/Full), end-on-answer, retries, calling order or scheduling. Verified with the full unit suite on the 1.5.0 code (72 tests, 0 failures, including scheduling, ordering, migration and localization tests) and a signed release build with the same certificate. Not yet verified on a physical device. |

## What's new in 1.4.0

| Area | Change |
| --- | --- |
| **Calling order** | New setting **Calling order**: *Short Ringing first* (default, original behaviour) or *Full Ringing first*. `QueueOrder.buildQueue(contacts, order)` only changes which group is processed first; a contact's ringing mode and group membership are never changed, the saved order inside each group is kept, and every selected contact appears exactly once. The same rule applies to scheduled sessions (`QueueOrder.buildScheduledQueue`). |
| **Scheduled calling** | New **Schedule** tab. Create a one-shot schedule: pick a future date and time, select contacts (with quick *Select all Short / Full* buttons), choose the calling order, and review the summary (time, contact count, order) before saving. The list shows upcoming schedules and past/executed ones with their status; each can be edited, switched on/off, or deleted (with confirmation). Stored in a separate DataStore file (`ranna_schedules`, JSON via `ScheduleCodec`). |
| **How schedules run** | Each enabled schedule is registered with `AlarmManager.setExactAndAllowWhileIdle(RTC_WAKEUP, …)` (falling back to `setAndAllowWhileIdle` when exact alarms are not allowed). `ScheduleAlarmReceiver` hands the alarm to `ScheduleCoordinator`, which re-reads the schedule, checks it is due, **marks it consumed (disabled + recorded) before starting** so a duplicate alarm can never run it twice, then starts the normal foreground calling service with the schedule's own order. `ScheduleRescheduleReceiver` re-arms everything on boot, app update, time/time-zone change, and exact-alarm permission change; the app also reconciles on launch/resume. |
| **Outcomes & honesty** | Every due schedule records one outcome: `Calling` (started), `Skipped – another session was running` (never overlaps a running session), `Needs setup` (permissions / default phone app missing), `Needs action` (Android refused the background start; the notification offers **Start now**), or `Missed` (time passed while the phone was off or the alarm was delayed beyond the 2-minute on-time window — it is never started late and never reported as executed). Notifications are posted for started, busy, needs-setup, needs-action, and missed. |
| **Time zones & DST** | The picked local date/time is converted to an absolute UTC instant once, at creation (`SchedulePlanner.toEpochMillis` via `ZonedDateTime`). A nonexistent spring-forward time moves forward; an ambiguous fall-back time uses the earlier offset. Later time-zone or DST changes never shift the stored instant; the UI shows it in the device's current zone. |
| **Flexible retry count** | Retry is now a **retry count** (0, 1, 2, or 3; default 1) instead of "max attempts 1–2". 0 = original attempt only, never retried; 1 = original + one retry; and so on up to 3 retries (4 attempts). **Short Ringing only** — Full Ringing is still always exactly one attempt. The classifier clamps the cap to 1–4 attempts, and the service never interrupts a call in progress when settings change. |
| **Settings UI** | New **Calling order** card (two choices with a description of the selected one and a note that groups are not changed). The retry card's first stepper is now **Retry count** (`No retry` / `1 retry` / `N retries`). The idle dashboard card shows an order chip when both groups have selected contacts. |
| **Data compatibility** | No Room schema change (stays v3). New DataStore keys `retry_count` and `call_order`; the legacy `max_attempts` is still written and used as a fallback so old installs keep their behaviour. Schedules are stored separately so *Reset settings* never deletes them. |
| **Arabic & English** | Every new screen, dialog, status, notification, and error exists in both languages with full RTL/LTR support. |

### Scheduled calling — Android and Samsung restrictions (honest notes)

Android does not guarantee that any background alarm runs at an exact time. Ranna is built to be transparent about this rather than pretend otherwise:

- **Exact alarms permission (Android 12+):** `SCHEDULE_EXACT_ALARM` is granted by the user (not at install). If it is not allowed, the Schedule tab shows a warning card with a button that opens the system screen; until then Ranna falls back to an **inexact** alarm, which Android may delay by several minutes. Android 14+ may also revoke it; Ranna re-arms when it is granted again.
- **Doze and One UI battery management:** even exact alarms can be delayed in deep Doze. On Samsung, keep Ranna set to **Unrestricted** battery and in **Never sleeping apps** (see setup) to make on-time firing more likely. A delay of up to 2 minutes still runs; anything later is recorded as **Missed** instead of calling people late.
- **Phone switched off / reboot:** `BOOT_COMPLETED` re-arms future schedules when Android delivers it (after the user unlocks the phone for the first time on some devices). Schedules whose time passed while the phone was off are marked **Missed** and a notification is shown — they are not run silently on boot.
- **Background start limits (Android 12+):** if Android refuses the foreground-service start from the alarm receiver (rare, but possible on some OEM builds), the schedule is recorded as **Needs action** and a high-priority notification offers **Start now**; the alarm itself is never retried automatically.
- **Running session:** if a calling session is already running when a schedule fires, the schedule is skipped with a notification; it never overlaps or queues behind the running session.
- **One-shot only:** each schedule fires once and is then disabled; to repeat, edit the time and enable it again. There is no recurring schedule.
- **Edits and deletions** cancel/replace the pending alarm. Contacts are snapshotted when the schedule is saved, so later changes to the contact list do not change an existing schedule.
- **Schedules are not restored by Android backup** (backup is disabled by design; everything is stored locally).

## What's new in 1.3.0

| Area | Change |
| --- | --- |
| **Full Ringing fix** | Full Ringing contacts are called exactly once. `CallOutcomeClassifier` returns "not retryable" for `CallingMode.FULL` regardless of outcome, and the service caps attempts at 1 for Full Ringing (`attemptsFor`). Any network end after ringing is recorded as final and the queue advances; the same contact is never re-called. Answered calls still disconnect immediately. |
| **Result explanations** | New `ExplanationCode` (22 codes) + `ResultExplanation` (title, summary, what happened, possible reasons, source, can the rejection be confirmed?, can the exact cause be determined?, what the app did next) in `domain/model/CallExplanation.kt` and `i18n/Explanations.kt`, mapped from stored history codes (and legacy v1 English strings) by `CallResultExplainer`. Arabic and English wording explicitly avoids claiming unknown causes as facts. |
| **Call result detail sheet** | Tapping a history row opens `CallResultSheet` with the explanation sections and the recorded result (reason, note, mode, ring time, talk time when answered). |
| **Settings** | Reorganised into Calling rhythm, Rules & audio, Retry settings (Short Ringing only), Notifications, Display. All settings can be changed while a session is running; the service re-reads settings before each contact, so changes apply from the next call without interrupting the current one. Reset to defaults stays disabled during a session. |
| **New settings** | `Detailed notifications during calls` (`notify_call_details`, default ON — when off, the required ongoing notification shows generic text) and `Show explanation when tapping a result` (`show_explanations`, default ON — when off, tapping a history row shows a hint instead of the sheet). |
| **Arabic wording** | Results avoid over-claiming: `الخط مشغول`, `تم رفض المكالمة، إذا تأكد ذلك`, `الرقم غير متاح حاليًا`, `مشكلة في الشبكة`, `فشل الاتصال – السبب غير مؤكد`, `فشل الاتصال`, `انتهت المكالمة من جهة الطرف الآخر أو الشبكة`. |

## What's new in 1.2.0

| Area | Change |
| --- | --- |
| **End on answer** | New global setting **Automatically end calls when answered** (ON by default) for both Short Ringing and Full Ringing. As soon as Telecom reports `ACTIVE`/`HOLDING`, Ranna calls `Call.disconnect()` through its default-dialer `InCallService`. Ranna never disconnects in `DIALING`/`CONNECTING`/`RINGING`. |
| **Retry** | One automatic retry for failed calls, after a configurable delay (default 5 s). Maximum attempts per contact is capped at **2** (original + one retry). Answered and normally unanswered calls are never retried. |
| **Retry settings** | New **RETRY ON FAILURE** section in Settings with **Maximum attempts per contact** (1–2) and **Wait before retrying** (1–60 s), plus two notes explaining the retry policy and the voicemail limitation. |
| **Import contact groups** | New **Import Contact Groups** button on the Contacts tab. Step 1: list phone groups with name, account (Google / Phone / account name) and callable contact count. Step 2: list the people inside, select the whole group or individual numbers, choose Short Ringing or Full Ringing, and import. Imported groups are summarised in an **Imported groups** card. |
| **Per-contact statuses** | `Waiting`, `Calling`, `Ringing`, `Answered – Call Ended`, `Retry Pending`, `Retrying`, `Failed`, `Skipped`, `Completed` — shown on each contact row, plus an `Attempt 2 of 2` chip on the contact being retried and on the active session card. |
| **History** | New reasons/notes: `Answered — call ended immediately`, `Answered on the retry attempt`, `Attempt failed — retry scheduled`, `Retry failed — contact skipped`, `Retry attempt`, and `Could not end the call after it was answered…`. |
| **Data** | Room v2 → v3 migration adds the nullable `sourceGroup` column; existing data untouched. |
| **Dashboard** | Idle card chips now show end-on-answer state and the retry policy alongside ring count, delay, and speakerphone. |
| **Arabic & English** | Every new string, status, error, and history code exists in both languages; Arabic stays fully RTL. |

---

## How automatic call termination on answer works

### What Android exposes

Only the **default phone app** can observe and control calls, through `InCallService` callbacks (`Call.Callback.onStateChanged`) and `TelecomManager`. Ranna implements a full `InCallService` (`RannaInCallService`) and holds the `ROLE_DIALER` role, so `CallSessionManager` receives every state change of the outgoing call.

### Ranna's exact rule

1. Ranna places the call with `TelecomManager.placeCall()` and tracks the outgoing `Call` by sequence number.
2. It watches the real call state: `STATE_DIALING`/`STATE_CONNECTING`/`STATE_SELECTING_PHONE_ACCOUNT` → `STATE_RINGING` → `STATE_ACTIVE` (or `STATE_HOLDING`).
3. **The first time the call reports `ACTIVE` or `HOLDING`**, Ranna marks the attempt as answered, cancels the Short Ringing ring timer, sets the status to `Answered — ending call…`, and calls `Call.disconnect()` on that call (the official default-dialer hang-up path).
4. It then waits for the call to reach `DISCONNECTED`. If the disconnect has not taken effect after **5 seconds**, it re-issues `Call.disconnect()` up to **3 times** in total. If the call is still active after that, the session stops with the error *"Could not end the call after it was answered. Check the default phone app role."* rather than leaving a live conversation running.
5. The contact is recorded as **Answered** with the reason `Answered — call ended immediately` (or `Answered on the retry attempt` if it answered on attempt 2), then Ranna waits the delay between contacts and continues.
6. **No timer is used to guess an answer.** The Short Ringing timer only decides when to end an *unanswered* call. It is cancelled the moment `ACTIVE` arrives, and a separate flag tracks timer-driven hangups so a late answer can never be mistaken for a timer expiry. As an extra guard for coalesced callbacks, a non-zero `Call.Details.connectTimeMillis` on the final call also counts as answered.
7. **Ranna never disconnects in `DIALING`, `CONNECTING`, or `RINGING`** because of the answer rule — the answer hang-up is only requested from the `ACTIVE`/`HOLDING` branch. The only other ways a not-yet-answered call is ended are: the Short Ringing timer expiring, pressing Pause or Stop, or the network ending the call.

### Full Ringing

Full Ringing has **no short ring timeout**. An unanswered call rings until the network ends it (decline, busy, missed, unavailable, or the 15-minute anti-stuck safety cap). If someone answers at any point, the call is ended immediately by the rule above. A long ringing period is never classified as a failure and never triggers a retry by itself — Ranna only classifies the attempt once the call actually ends.

### Turning it off (legacy behaviour)

**Settings → Automatically end calls when answered → Off** restores the v1.1 behaviour: an answered call stays connected, the queue pauses while you talk, and after the call ends Ranna either asks you to tap Resume or continues automatically if **Continue automatically after an answered call** is on. In this mode only the explicit **Stop** button (or the other party hanging up) ends an answered call.

### Voicemail and automated answering — documented limitation

Android and mobile networks **do not reliably tell a person apart from voicemail, an IVR, or an automated answering service**. Both a human answer and a voicemail greeting transition the call to `ACTIVE`. Ranna therefore treats **any** `ACTIVE`/`HOLDING` transition as answered and ends the call immediately — the same as for a person. This is the safe behaviour for a "short call, no conversation" assistant: if voicemail picks up, the call is ended right away and nothing is recorded. Ranna does **not** attempt to guess voicemail by audio, timers, or dial-tone tricks, because those workarounds are unreliable and undocumented. If the carrier does not report `ACTIVE` for a voicemail (some networks report `RINGING` until the greeting ends), the call follows the normal unanswered rules (Short Ringing timer or network termination) instead.

---

## How the smart retry system works

### Attempt flow (per contact)

```
Attempt 1 → Answered?         → end immediately, mark Answered – Call Ended, next contact
          → No answer?        → mark Completed, next contact (no retry)
          → Cancelled?        → mark Skipped / pause / stop as appropriate
          → Failed (retryable)? → record the failed attempt (retry scheduled)
                                  wait retry delay (default 5 s)
                                  next attempt, up to retryCount retries (0–3)
                                    → Answered  → mark Answered – Call Ended, next contact
                                    → No answer → mark Completed, next contact
                                    → Failed    → retry again while retries remain, else mark Failed, next contact
                                    → Cancelled → pause/stop handling
          → Failed (fatal)?   → stop the session with a clear error
```

- **Retry count is 0, 1, 2, or 3** (default 1) for Short Ringing. 0 = original attempt only, never retried; 1 = original + one retry; 2 = original + two retries; 3 = original + three retries (4 attempts total). The value is clamped to 0–3 in settings and to 1–4 attempts in the classifier, so a larger number can never happen. **Full Ringing is always exactly one attempt** regardless of this setting. Example with retry count 1: Ahmed fails → 5 s wait → Ahmed fails again → Ahmed is marked Failed and skipped → Mohamed is called. The retry delay setting still applies between attempts; changing settings during a session applies from the next contact and never interrupts a call in progress.
- The wait is shown live: status `Attempt 1 failed · retrying in 5s`, contact chip `Retry Pending`, then `Retrying (attempt 2 of 2)…` and the chip `Retrying`.
- **Pause during the retry delay** holds the queue and re-applies the full retry delay after Resume. **Stop during the retry delay** marks that contact `Skipped` and ends the session safely.
- A blocking call (incoming call or another call already active) during the retry delay pauses the queue with the usual incoming/other-call pause reason.

### What counts as a failure (and what does not)

Ranna classifies the attempt only from what Telecom actually reports as the disconnect cause — it never invents a reason.

| Telecom disconnect kind | Classification | Retried? |
| --- | --- | --- |
| `BUSY` | Failed — Line busy | Yes — Short Ringing only, up to the retry count |
| `REJECTED` | Failed — Call declined | Yes — Short Ringing only, up to the retry count |
| `RESTRICTED` | Failed — Call restricted | Yes — Short Ringing only, up to the retry count |
| `ERROR` | Failed — Call error | Yes — Short Ringing only, up to the retry count |
| `NOT_SUPPORTED` | Failed — Calling not supported | Yes — Short Ringing only, up to the retry count |
| `OTHER` | Failed — Other network reason | Yes — Short Ringing only, up to the retry count |
| `REMOTE` / `UNKNOWN` **before** the call ever rang | Failed — Ended by the other side / unknown failure (reason stored as unknown, not guessed) | Yes — Short Ringing only, up to the retry count |
| `REMOTE` / `UNKNOWN` **after** ringing started | No answer (Short: `Ended by the other side`; Full: `No answer — call ended by the network`) | No — it was a normal unanswered call |
| `MISSED` | No answer — Missed call | No |
| `ANSWERED_ELSEWHERE` | No answer — Answered elsewhere | No |
| `LOCAL` / `CANCELED` / `PULLED` | Cancelled | No |
| `ACTIVE`/`HOLDING` (answered) | Answered — call ended immediately | Never |
| Short Ringing timer expired | No answer after N estimated rings | No |
| Full Ringing 15-minute safety cap | No answer — ended by the safety limit | No |
| Fatal errors (permission lost, Telecom unavailable, could not end the call) | Failed — session stops with an error | No |

Notes:

- "Switched off", "unavailable", "network error", and "call could not be completed" are not exposed as distinct Android constants. Telecom reports them as `REMOTE`, `ERROR`, `UNKNOWN`, or `OTHER`; Ranna maps `ERROR`/`OTHER` to retryable failures and pre-ring `REMOTE`/`UNKNOWN` to an unknown/remote failure that is retried once, and stores exactly that — it does not claim to know the exact carrier reason.
- If the phone could not place the call at all (`placeCall` threw) or the call never appeared in Telecom within 12 seconds, that is recorded as a failed attempt (`Could not place the call` / `Call did not start`) and is retried once like any other non-fatal failure.
- A retried contact's final history row carries the note `Retry attempt` (unanswered on retry), `Retry failed — contact skipped` (failed on retry), or `Answered on the retry attempt`.

---

## Importing contact groups from the phone

### What it does

1. Tap **Import Contact Groups** on the Contacts tab (below *Phone contacts* and *Add manually*). If `READ_CONTACTS` has not been granted yet, Ranna requests it and explains why if you decline.
2. **Step 1 – Groups:** Ranna reads the groups from Android's `ContactsContract.Groups` and counts, for each group, the member contacts that have at least one callable phone number. Each row shows the group title, `N contacts · Google/Phone/account`, and only groups with at least one callable member are listed.
3. **Step 2 – People:** tap a group to see its members (one row per phone number, so a contact with two numbers appears twice and each number can be selected individually). Use **Select entire group** / **Clear selection** or tick individual rows. Choose the target Ranna group — **Short Ringing** or **Full Ringing** — and tap Import.
4. **Result:** contacts are added to the chosen Ranna group and tagged with the source group name. The **Imported groups** card on the Contacts tab summarises them (`Family · 12`). Duplicates are skipped automatically (by normalized number), so importing the same group again adds nothing twice. Existing Ranna contacts are never modified or removed.

### How it is implemented

- `DeviceContactsDataSource.loadContactGroups()` reads `ContactsContract.Groups` (`_ID`, `TITLE`, `ACCOUNT_TYPE`, `ACCOUNT_NAME`, with a `DELETED = 0` selection and an automatic fallback without that selection for providers that reject the column), reads group memberships from `ContactsContract.Data` where `MIMETYPE = vnd.android.cursor.item/group_membership` (`GROUP_ROW_ID`, `CONTACT_ID`), and reads phone numbers from `CommonDataKinds.Phone` (`CONTACT_ID`, `DISPLAY_NAME`, `NUMBER`).
- `ContactGroupAssembler` (pure Kotlin, unit-tested) assembles the lists: counts only members with callable numbers, hides empty groups and groups with blank titles, collapses duplicate rows for the same title in the same account, keeps the same title in a different account as a separate group, expands multi-number contacts into one entry per number, and deduplicates by normalized number.
- **Read-only:** Ranna only queries the provider. It never inserts, updates, or deletes any phone contact or phone group.

### Samsung / ContactsProvider limitations (honest notes)

- Only groups that the device's Contacts Provider actually exposes through `ContactsContract.Groups` are listed. Local phone groups and Google-synced groups are normally available.
- **Samsung account / One UI "categories" or some synced groups may not be exposed** as `ContactsContract` groups, or may be exposed with an account type Ranna shows by account name. If a group you see in Samsung Contacts does not appear in the import list, the provider does not expose it to third-party apps; use **Phone contacts** to pick those people individually.
- Groups with no members that have a callable phone number are hidden (they would import nothing).
- Group titles are shown exactly as stored by the provider; two groups with the same title in different accounts are listed separately.
- The group list is a snapshot taken when the sheet opens; use **Try again** or reopen the sheet after changing groups in Samsung Contacts.

---

## First-run setup on the Samsung phone

Ranna needs a few system grants before it can place and end calls by itself. Open Ranna and tap the setup banner at the top of the Contacts tab (or **Settings → Setup & permissions**); it walks through every step and shows a green check when each one is done.

### 1. Phone permissions

Allow **Phone** (`CALL_PHONE`, `READ_PHONE_STATE`, `READ_CALL_LOG`, `ANSWER_PHONE_CALLS`) and, optionally, **Contacts** (`READ_CONTACTS`, only needed to import phone contacts and contact groups).

### 2. Make Ranna the default phone app

Tap **Choose Ranna** and select **Ranna** in the system dialog. Android 10+ only lets the default phone app observe and end calls through Telecom. Ranna implements a full `InCallService` and in-call screen, so it works as a real dialer. Without this role, calls cannot be placed or ended automatically at all.

Samsung path if the dialog does not appear: **Settings → Apps → Choose default apps → Phone app → Ranna**.

### 3. Notifications

Needed for the ongoing calling notification with Pause/Resume/Stop and for the incoming-call screen.

### 4. Battery: Unrestricted (important on Samsung)

Tap **Allow background use**, then on One UI also add Ranna to **Never sleeping apps** (**Settings → Battery → Background usage limits**) and turn off **Remove permissions if app isn't used** in App info.

### 5. Add contacts

- **Phone contacts** – import from the address book (searchable, multi-select, duplicates skipped). The import sheet lets you choose the target group: **Short Ringing (3–4 rings)** or **Full Ringing**.
- **Import Contact Groups** – import a whole phone contact group or selected people from it (see above).
- **Add manually** – type a name and number; the dialog also lets you choose the group.
- Contacts can be moved between groups, reordered inside their group, and removed from the row's ⋮ menu.

---

## Using Ranna

### Dashboard (Contacts tab)

- **Setup banner** – only shown while something is missing.
- **Session card** – when idle: ready count, description of the routine, chips for Short Ringing ring count, selected Full Ringing count, delay, speakerphone mode, end-on-answer state, and the retry policy; plus the last session summary. While running: current contact, number, mode pill, `Attempt 2 of 2` pill when retrying, live status, ring dots (Short Ringing only), `current / total` progress, counts, **PAUSE/RESUME**, **STOP**, and the **Speaker: ON/OFF** button.
- **Today card** – today's attempts, answered and no-answer counts, with a shortcut to History.
- **Action buttons** – **Phone contacts**, **Add manually**, and **Import Contact Groups**.
- **Imported groups card** – appears once contacts have been imported from a phone group; each chip shows `Group name · count`.
- **Group sections** – **Short Ringing** and **Full Ringing**, each with its own header (title, badge, count, Select all / Clear all) and empty state with Add / Import buttons.

### Contact rows

Each row shows a checkbox, avatar, name, number, mode badge (e.g. `3 rings` or `Full`), and — during and after a session — that contact's live status:

| Status | Meaning |
| --- | --- |
| **Waiting** | Queued, not called yet. |
| **Calling** | Placing the call / dialing. |
| **Ringing** | The call is ringing at the other end. |
| **Answered – Call Ended** | The contact answered and Ranna ended the call immediately. |
| **Retry Pending** | Attempt 1 failed; waiting the retry delay before the single retry. |
| **Retrying** | The retry attempt is in progress (with an `Attempt 2 of 2` chip). |
| **Failed** | All attempts failed; the contact was skipped. |
| **Skipped** | Not completed because you paused or stopped before an answer. |
| **Completed** | The call cycle finished without an answer (Short timer or network end). |

The ⋮ menu offers **Move to Full Ringing / Move to Short Ringing**, **Move up**, **Move down**, and **Remove**. Duplicate numbers are rejected.

### Calling order and queue safety

- Selected contacts are queued in the order chosen by the **Calling order** setting: **Short Ringing first** (default) or **Full Ringing first**; inside each group the order shown on screen is kept. A contact's ringing mode and group never change. The list is locked while a session is running.
- Scheduled sessions use their own saved order (chosen when the schedule was created) and their own contact snapshot; a schedule never starts while another session is running.
- Strictly **one outgoing call at a time**: the engine waits until the current call is fully `DISCONNECTED` before it starts the delay or the retry countdown, and it refuses to dial while any other call (incoming or external) is active — it pauses instead.
- Call updates are matched by Telecom call sequence, so repeated or late callbacks cannot trigger a duplicate attempt or a second simultaneous call.
- There are no infinite loops: a contact is called at most twice, and every wait (ring timer, hang-up timeout, retry delay, between-call delay) has a bounded duration or stops on Pause/Stop.

### Buttons and their exact behavior

| Control | Behavior |
| --- | --- |
| **START CALLING** | Starts from the first selected Short Ringing contact, then the Full Ringing contacts. Refuses to start if setup is incomplete, nothing is selected, or another call is active. |
| **Pause** | If a call is still dialing/ringing, that attempt is ended and will be retried after Resume. If the call is answered, with end-on-answer ON the call is already being disconnected; with end-on-answer OFF the answered call stays connected and the queue waits. During the retry delay, Pause holds the queue and the full retry delay is re-applied after Resume. |
| **Resume** | Continues from the paused contact after the configured delay. |
| **Stop** | Ends the session immediately. If a call placed by Ranna is active or answered, Stop hangs it up. During the retry delay the waiting contact is marked Skipped. |
| **Speaker: ON / OFF** | Manual speakerphone toggle for the current call (enabled while a call is up). Always overrides the automatic speakerphone for that call. |

### Two calling modes in detail

**Short Ringing (3–4 rings)** — the timer starts when Telecom reports `RINGING`, or after an 8-second dialing grace period if the carrier never reports it. When `rings × seconds-per-ring` elapses and the call is still unanswered, Ranna disconnects. **If the call is answered at any point, the timer is cancelled and the call is ended immediately** (end-on-answer ON) — the timer is never waited out after an answer.

**Full Ringing** — no 3–4 ring timer and no artificial short timeout. Ranna keeps the call ringing until:
- the contact answers → the call is ended immediately (end-on-answer ON); with end-on-answer OFF it stays connected and only Stop or the other party ends it;
- the contact declines, the line is busy, the network rejects/ends the call → the attempt is classified (see the retry table) and either retried once (failures) or recorded as unanswered with the specific reason;
- **anti-stuck guards**:
  - if Telecom removes the call from its call list without a state change, Ranna waits a 2-second grace period and then treats the call as ended, so the queue cannot hang;
  - a **15-minute safety cap** per call ends a call that never produced any termination event (recorded as `No answer — ended by the 15-minute safety limit`). This is an anti-stuck guard for broken network signalling, not a ring limit.

### Settings tab

- **Language** – English / العربية. Can be changed at any time, including during a session.
- **Calling order** – **Short Ringing first** (default) or **Full Ringing first**. Never changes a contact's ringing type or group; each group keeps its saved order.
- **Short Ringing group**
  - **Rings before ending** – 3 or 4 (default 3).
  - **Wait between calls** – default 5 s (range 1–60).
  - **Seconds per ring (estimate)** – default 4 s (range 2–8).
  - Shows the estimated ringing time (`rings × seconds-per-ring`) and explains Full Ringing behaviour.
- **Automation & audio**
  - **Automatically end calls when answered** – default **ON**. On: disconnect the moment Telecom reports `ACTIVE`, for both groups. Off: legacy behaviour (call stays connected, queue pauses).
  - **Automatic speakerphone** – default on. Turns the loudspeaker on at the start of each outgoing call; off keeps the earpiece (or connected headset).
  - **Continue automatically after an answered call** – default off. Only applies when end-on-answer is off.
  - **Skip unanswered & failed calls** – default on. Off pauses after an unsuccessful call until you tap Resume.
  - A note explains the ACTIVE rule and the voicemail limitation.
- **Retry on failure (Short Ringing only)**
  - **Retry count** – default 1, range 0–3 (`No retry`, `1 retry`, `N retries`). 0 = never retried; 1 = original + one retry; 2–3 = that many extra attempts. Full Ringing is always one attempt.
  - **Wait before retrying** – default 5 s, range 1–60.
  - Notes explain which failures are retried and the voicemail/automated-answer limitation.
- **Setup & permissions** – opens the setup sheet.
- **How ring counting works** – the platform limitation, Ranna's estimate, and the retry rule.
- **About** – version, privacy note, and **Reset settings to defaults** (keeps the selected language).

### Schedule tab

- **New schedule** – opens a sheet: date picker, time picker, contact selection (individual rows plus *Select all Short*, *Select all Full*, *Clear*), calling order (Short first / Full first), and a summary of time, contacts, and order. Save is enabled only when at least one contact is selected and the time is in the future.
- **Upcoming** – enabled schedules that have not fired yet, with date/time, contact counts, order, a preview of names, and a switch to enable/disable. Each card has **Edit** and **Delete** (with confirmation).
- **Past & results** – fired, disabled, or missed schedules with a status chip: `Scheduled`, `Disabled`, `Calling`, `Skipped – another session was running`, `Needs setup`, `Needs action`, or `Missed`.
- **Exact alarm card** – shown only when exact alarms are not allowed, with a button to open the system permission screen.
- **Limits note** – explains honestly that Android may delay alarms, that the phone must be on, and that missed schedules are never run late.

### History tab

Every attempt is stored locally with contact, number, outcome, calling mode, time, duration/ring time, and a localized reason. Grouped by day with Today/Yesterday labels in the selected language, a daily summary, and Clear. A failed attempt that is about to be retried appears as `Failed · Attempt failed — retry scheduled`, and the retry appears as a second row with the note `Retry attempt` (or its final result).

### Keypad (manual dialer)

Because Ranna is the default phone app it also provides a keypad from the top bar. Manual calls also follow the **Automatic Speakerphone** setting (through Telecom's official extra and `CallSessionManager`). The keypad can fall back to the system dialer when Ranna is not the default phone app. Manual calls are not queued and are not auto-ended by the answer rule.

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
5. **Manual override**: tapping the speaker button sets a per-call override flag; the automatic rule will not fight the user for the rest of that call.

**Limits to be aware of**

- Call-audio routing is ultimately granted by Telecom and the device's audio HAL. On some Samsung/Bluetooth combinations the route change can take a moment or be deferred while a Bluetooth SCO link is connecting; Ranna's status follows what Telecom reports.
- With end-on-answer ON, a call lasts only moments after it becomes `ACTIVE`, so the speaker route may barely be audible before the call is disconnected — that is expected.

---

## How ring counting works (Short Ringing)

### The restriction Android imposes

Android does not expose how many times the phone has rung at the other end. Call state comes from the modem/Telecom stack, and the timing of the `RINGING` state (or its absence) varies by carrier, VoLTE, Wi-Fi Calling, and network conditions. Any app claiming an exact remote ring count is estimating.

### Ranna's approach

1. Ranna places the call through `TelecomManager.placeCall()` as the default dialer.
2. It watches the call through its own `InCallService` / `CallSessionManager`.
3. **If Telecom reports `STATE_RINGING`**: the ring timer starts at that moment.
4. **If Telecom never reports `STATE_RINGING`**: Ranna waits an 8-second dialing grace period and starts the estimate anyway; the status line says "(estimated)".
5. The hang-up moment is `rings × secondsPerRing` after the timer starts. With defaults that is `3 × 4 s = 12 s` of estimated ringing (or `4 × 4 s = 16 s` with 4 rings).
6. Ranna disconnects via `Call.disconnect()` only while the call is still unanswered. A 6-second hang-up timeout guards against a stuck disconnect; if the call still cannot be ended, the session stops with a clear error instead of continuing blindly.
7. **The instant Telecom reports `ACTIVE` or `HOLDING`, the ring timer is cancelled and the call is ended immediately** (when end-on-answer is ON) or kept connected and paused (when it is OFF).

### Tuning and limitations

- Ring cadence differs by carrier/country (roughly 3–5 s of ringback plus a pause). Default 4 s per ring is a good average; tune **Seconds per ring** if calls end too early or ring too long.
- If a person answers just before the estimate expires, there is an inherent sub-second race; Ranna re-checks the latest call state before every timer-driven hang-up and cancels it if the call is answered.
- VoLTE / Wi-Fi Calling may start ringback before or after the `RINGING` state; the 8-second grace fallback covers missing `RINGING`.
- Carrier announcements ("the number you dialed…") count as ringing time.
- These estimates apply **only** to Short Ringing contacts. Full Ringing contacts have no ring timer.

---

## Permissions explained

| Permission | Why Ranna needs it |
| --- | --- |
| `CALL_PHONE` | Place calls via Telecom and the manual dialer. |
| `READ_PHONE_STATE` | Check whether another call is already active before starting a session. |
| `READ_CALL_LOG` | Required by Android for an app holding the default-dialer role. Ranna does not read or upload your call log. |
| `ANSWER_PHONE_CALLS` | Answer/decline incoming calls from Ranna's in-call screen. |
| `READ_CONTACTS` | Optional: import names/numbers from the address book and read phone contact groups. Read-only. |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_PHONE_CALL` | Keep the calling routine alive between calls and during calls. |
| `MANAGE_OWN_CALLS` | Telecom capability required for a calling app. |
| `POST_NOTIFICATIONS` | Ongoing session notification with Pause/Resume/Stop and incoming-call notifications. |
| `USE_FULL_SCREEN_INTENT` | Show the incoming-call screen over the lock screen. |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Ask the user (in setup) for the battery exemption needed on Samsung devices. |
| `SCHEDULE_EXACT_ALARM` | Fire a scheduled session at its exact time (user-granted on Android 12+; Ranna falls back to an inexact alarm and explains this in the Schedule tab when not allowed). |
| `RECEIVE_BOOT_COMPLETED` | Re-arm future schedules after a reboot or app update, and mark schedules missed while the phone was off. |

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
│   ├── model/                   AppLanguage, Contact (+CallingMode, sourceGroup, PhoneGroup), CallOrder, CallSettings, SessionModels, TelecomModels, CallHistory, AttemptResult, CallExplanation, ScheduledSession
│   ├── repository/              Repository interfaces (including ScheduleRepository)
│   └── usecase/                 Contact / History / Settings / Session use cases
├── data/
│   ├── local/                   Room entities, DAOs, RannaDatabase (v3 + MIGRATION_1_2, MIGRATION_2_3)
│   └── repository/              Repository implementations, DeviceContactsDataSource, ScheduleRepositoryImpl + ScheduleCodec (separate DataStore file)
├── schedule/
│   ├── ScheduleAlarmScheduler.kt AlarmManager arming/cancelling, exact-alarm capability
│   ├── ScheduleCoordinator.kt    At-most-once firing, reconcile, outcomes, notifications
│   ├── ScheduleNotifier.kt       Schedule notifications and "Start now" action
│   ├── ScheduleAlarmReceiver.kt  Alarm receiver → coordinator
│   └── ScheduleRescheduleReceiver.kt Boot / update / time / time-zone / permission re-arm
├── service/
│   ├── CallSessionManager.kt    Live Telecom calls, disconnect classification, endActiveCall, speakerphone routing
│   ├── RannaInCallService.kt    InCallService: call/audio/endpoint callbacks, in-call UI
│   ├── RannaCallService.kt      Foreground phoneCall service: queue engine, auto-end on answer, retry loop, history
│   └── CallNotificationHelper.kt Localized notification channels and builders
├── system/DeviceStatus.kt       Permission, role, notification, battery checks
├── util/                        PhoneNumbers, TimeFormat, QueueOrder, CallOutcomeClassifier, ContactGroupAssembler, SchedulePlanner
└── ui/
    ├── MainActivity.kt          Top bar (language + setup + keypad), tabs, launchers, setup flow
    ├── MainViewModel.kt         UI state from repositories + session + language + audio + group import
    ├── InCallActivity.kt        Full-screen call UI (answer/decline/end/mute/speaker status)
    ├── components/              Shared Compose components
    ├── screens/                 Contacts (two groups, imported groups), Schedule + ScheduleSheet, History, Settings, Import contacts sheet, Import groups sheet, Setup sheet, Dialer sheet
    └── theme/                   Material 3 theme, RTL layout direction, Arabic typography
```

### How a session flows

1. `MainViewModel` collects selected contacts and calls `StartCallingSessionUseCase`, which orders them with `QueueOrder.buildQueue` using the saved `CallOrder` (Short Ringing first by default, or Full Ringing first) and starts `RannaCallService` with the queue JSON (including each contact's mode). A due schedule starts the same service through `RannaCallService.startIntent` with the queue built by `SchedulePlanner.buildQueue`.
2. `RannaCallService` calls `startForeground()` with a `phoneCall` notification, then runs the queue in a coroutine. `retryCount` is read from settings (0–3) and turned into `maxAttempts = retryCount + 1`; Full Ringing is always capped at 1 attempt.
3. For each contact, an attempt loop runs: `manager.prepareOutgoingCall(settings.autoSpeakerphone)`, then `TelecomManager.placeCall()` with the speakerphone extra, tracking the outgoing call through `CallSessionManager.snapshot` and a `Channel` of updates.
4. Short Ringing attempts run the ring ticker (250 ms) and disconnect at `rings × secondsPerRing` if still unanswered; Full Ringing attempts poll every 500 ms with the 15-minute safety cap and absent-call guard.
5. When the call reports `ACTIVE`/`HOLDING`:
   - end-on-answer ON → `requestAnswerHangup()` calls `manager.endActiveCall(seq)`, status `AnsweredEnding`, re-issued up to 3 × 5 s, then `AttemptResult.Answered(endedByAnswer = true)`;
   - end-on-answer OFF → legacy `CallActive` pause/continue flow.
6. The attempt result is classified by `CallOutcomeClassifier`: answers and normal no-answers end the contact; retryable failures (`AttemptResult.Failed`, not fatal) record a `FAILED` history row with the note `retry_scheduled`, set the contact status `RETRY_PENDING`, run `waitBeforeRetry(...)`, and loop for attempt 2. Fatal failures break the loop with a `SessionStatus.Failure`.
7. The final result of the contact is written to Room history with a stable reason code and the calling mode; the UI renders statuses and history in the current language. Then the between-calls delay runs and the next contact is called.
8. On completion, stop, or error, the service records final counts, removes the ongoing notification, and stops itself.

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
- Release APK: `app/build/outputs/apk/release/app-release.apk` (copied to `dist/Iqaz-v1.6.0-release.apk`)

Release signing reads `keystore.properties` (store file `keystore/ranna-release.jks`, alias `ranna`). Debug builds use the `.debug` applicationId suffix and debug signing, so debug and release can be installed side by side.

### Verification status

Verified automatically in this build environment:

- `testDebugUnitTest`: **72/72 tests passed** (0 skipped, 0 failed)
  - `PhoneNumbersTest` (13) – number cleaning/validation, dedupe keys, initials, settings clamping (rings 3–4, delay 1–60, retry delay 1–60, **retry count 0–3 → max attempts 1–4**), defaults (3 rings, 5 s delay, 4 s per ring, auto speaker on, auto-continue off, end on answer on, **retry count 1, calling order Short Ringing first**), legacy `max_attempts` → `retryCount` mapping, duration formatting.
  - `QueueOrderTest` (8) – Short Ringing first (default), **Full Ringing first**, mode/group never changed by ordering, saved order inside each group kept, 10 Short + 5 Full example in both orders with no duplicates or skips, unselected excluded, deterministic tie-break, scheduled snapshot queue in both orders.
  - `CallOutcomeClassifierTest` (9) – every disconnect kind maps to the documented outcome; retryable failures are retried **up to the configured retry count (0, 1, 2, 3)** and capped at 3 retries / 4 attempts; **never retried for Full Ringing**; answers, unanswered calls, cancellations, and fatal failures are never retried.
  - `ScheduleTest` (17, Robolectric SDK 34 for the JSON codec) – local time → instant in the chosen zone, DST spring-forward moves forward, fall-back uses the earlier offset, stored instant does not shift when the time zone changes, out-of-range time clamped, `isFuture`; `fireOutcome` ignores missing/disabled/consumed/not-due/too-late and returns STARTED / SKIPPED_BUSY / NEEDS_SETUP; `isMissed` boundary at the 2-minute window and never for disabled/consumed schedules; schedule queue in both orders with modes kept; snapshot selects only chosen contacts in saved group order; codec round-trip (pending and consumed/missed), empty/corrupt input, invalid entries skipped, unknown order/outcome/mode fall back safely.
  - `ContactGroupAssemblerTest` (5) – group counts only callable members; empty, blank-title, and duplicate groups hidden; same title in different accounts kept separate; multi-number contacts expand to one entry per number; duplicate numbers collapse; blank names fall back to the number.
  - `LocalizationTest` (9) – every English and Arabic string (including the new Schedule, order, retry, and notification strings) non-blank and structurally identical; Arabic text really in Arabic script; technical tokens stay Latin; `fmt` placeholders; all history codes localized; legacy v1 English history strings translated; session statuses (`AnsweredEnding`, `Retrying(attempt, maxAttempts)`, `RetryPending`), errors, calling-order labels, schedule outcomes, and all per-contact statuses localized in both languages.
  - `CallResultExplainerTest` (7) – every explanation code and legacy history string maps to a complete, non-over-claiming explanation in both languages.
  - `RannaDatabaseMigrationTest` (4, Robolectric SDK 34, real SQLite files) – v1 → v3 and v2 → v3 migrations keep contacts, modes, sort order, and history; importing with a source group after v2 → v3 stores `sourceGroup` and re-importing the same group adds no duplicates. (Room schema is unchanged in v1.4.0.)
- `lintDebug`: **0 errors, 43 warnings** (all dependency-version notices and obsolete-SDK hints; no functional or permission warnings).
- `assembleRelease`: **BUILD SUCCESSFUL**; APK verified with `apksigner verify` (v2 scheme, certificate SHA-256 `38e72414…` identical to v1.0.0 – v1.3.0) and `aapt2 dump badging` (`com.ranna.callingassistant`, versionCode 5, versionName 1.4.0, minSdk 29, targetSdk 35, declares `SCHEDULE_EXACT_ALARM` and `RECEIVE_BOOT_COMPLETED`).

**Not verified on a physical device:** no Android phone or emulator was attached to this environment, and in particular **no Samsung Galaxy device was available**. The following items were **not** runtime-tested here and need a real Android 10–15 phone (ideally the Samsung Galaxy A16/A18):

1. Installing v1.4.0 over v1.3.0 (and older versions) and seeing contacts/history/settings/schedules intact, with the old retry setting mapped to the same behaviour.
2. Calling order Short Ringing first vs Full Ringing first with a mixed selection: only the group order changes; each contact keeps its mode; saved order inside each group; no duplicates or skips.
3. Retry count 0 on a failing Short Ringing contact → no retry; retry count 2 → two retries; Full Ringing contact with retry count 3 → still exactly one attempt.
4. Answering during Short Ringing before the timer → call disconnects immediately, status `Answered – Call Ended`, queue continues after the delay.
5. Answering during Full Ringing → call disconnects immediately, queue continues.
6. Short Ringing with no answer → disconnects after the estimated ringing duration.
7. Full Ringing with no answer → rings until the network ends it (no short timeout).
8. Voicemail / automated answer → verify whether the carrier reports `ACTIVE` (call ends immediately) or keeps `RINGING` (normal unanswered flow), and note the result for your carrier.
9. Creating, editing, enabling/disabling, and deleting a schedule in both languages, including the summary before saving and the past-time validation.
10. Closing and reopening the app → schedules are still listed; reboot → future schedules re-arm, schedules whose time passed while the phone was off are marked `Missed` with a notification and are not run.
11. Granting/revoking exact-alarm permission → warning card appears/disappears and schedules are re-armed.
12. Schedule firing while idle → session starts with the schedule's order and a "started" notification; firing while another session is running → skipped with a notification, no overlap.
13. Importing a whole contact group / selected people / re-importing the same group → no duplicates; contacts with several numbers listed individually.
14. Pause / Resume / Stop (including during a retry delay), repeated Telecom callbacks, and long-queue battery behaviour on One UI.

Please run through these on the phone; the sections above describe the expected behaviour for each.

---

## Testing checklist (for the phone)

| # | Check | Expected |
| --- | --- | --- |
| 1 | Install over v1.1.0 | Update installs; contacts, history, and settings are intact; new settings show End on answer ON, retry delay 5 s, max attempts 2. |
| 2 | Short Ringing, answer before the timer | Call disconnects within a moment of answering; row shows `Answered – Call Ended`; next contact is called after the delay. |
| 3 | Full Ringing, answer | Same: immediate disconnect, `Answered – Call Ended`, queue continues. |
| 4 | Short Ringing, no answer | Call ends after the estimated duration; row shows `Completed`; history says `No answer after N estimated rings`. |
| 5 | Full Ringing, no answer, network ends the call | No short timeout; call rings until declined/missed/ended by the network; `Completed`; no retry. |
| 6 | Contact switched off / unavailable / network failure | `Retry Pending` → `Retrying` (`Attempt 2 of 2`) after 5 s. |
| 7 | Busy / rejected | One retry after 5 s; if it fails again → `Failed`, next contact called. |
| 8 | Second attempt also fails | Contact `Failed`; history has `Attempt failed — retry scheduled` and `Retry failed — contact skipped`; next contact called. |
| 9 | Second attempt answers | `Answered – Call Ended`; history note `Answered on the retry attempt`. |
| 10 | Voicemail / automated answer | Call ends immediately if the network reports `ACTIVE`; otherwise follows the unanswered rules. |
| 11 | Import whole group | All members with phone numbers are added to the chosen Ranna group; `Imported groups` chip appears. |
| 12 | Import selected people | Only ticked rows are added. |
| 13 | Re-import the same group | No duplicates added; message says how many were skipped. |
| 14 | Contact with multiple numbers | Appears once per number in the group list; each number can be ticked separately. |
| 15 | Pause / Resume | Paused: no new calls. Resume continues after the delay; a retry delay restarts after Resume. |
| 16 | Stop | Session stops safely; an active call is ended; a contact waiting for retry is marked `Skipped`. |
| 17 | Repeated callbacks / long queue | No duplicate or simultaneous calls; progress counts stay accurate. |
| 18 | Switch English ↔ العربية | All new screens, statuses, notes, and history codes switch instantly; layout flips RTL/LTR. |

---

## Troubleshooting on the phone

| Symptom | Fix |
| --- | --- |
| Setup pill says the default phone app is missing | Settings → Apps → Choose default apps → Phone app → Ranna. |
| Session stops between calls | Battery → Background usage limits → Never sleeping apps → add Ranna; set Ranna's battery to Unrestricted. |
| "Could not end the call after it was answered" | Ranna lost the ability to disconnect; check that Ranna is still the default phone app and restart the session. |
| Call stays connected after an answer | Check **Settings → Automatically end calls when answered** is ON, and that Ranna is the default phone app. |
| A contact is not retried after a failure | Normal unanswered calls (phone rang, nobody picked up) are not retried; only failures are. Check history for the recorded reason. |
| Short Ringing calls end too early or ring too long | Adjust **Seconds per ring** in Settings (4 s default; try 5 s if the other side hears too few rings, 3 s if too many). |
| Full Ringing call still ends after 15 minutes | That is the anti-stuck safety cap for calls with no termination event from the network; the history reason says so. |
| A Samsung contact group is missing from Import Contact Groups | The Samsung Contacts Provider does not expose that group to apps; import those people via **Phone contacts** instead. |
| App says a call is already active | A call is in progress on the phone; end it and start again. |
| No in-call screen on the lock screen | Allow notifications and full-screen intents for Ranna in Settings → Apps → Ranna. |

---

## Known limitations

- **Voicemail / automated answering cannot be distinguished from a person.** Any `ACTIVE`/`HOLDING` transition ends the call immediately; this is by design and documented above.
- **Exact failure reasons are limited by Android.** "Switched off", "unavailable", and "network error" surface only as `REMOTE`, `ERROR`, `UNKNOWN`, or `OTHER`; Ranna retries safely without inventing a cause.
- Remote ring count is not observable on Android; the Short Ringing timer is an estimate, documented above.
- Full Ringing has a 15-minute per-call safety cap so a missing network termination event cannot freeze the queue forever.
- If disconnecting an answered call fails three times (5 s apart), the session stops with an error instead of leaving a live call running.
- **Contact groups depend on the Contacts Provider.** Some Samsung account or synced groups may not be exposed through `ContactsContract.Groups`; those can only be imported person by person via **Phone contacts**.
- Speakerphone routing depends on Telecom and the device audio stack; with end-on-answer ON, a call lasts only moments after `ACTIVE`.
- No bundled Arabic font: Arabic is rendered with the device's system font (Noto Naskh/Droid Arabic on Samsung), which shapes Arabic correctly.
- The first call after a reboot requires Ranna to have been opened at least once (Android does not deliver dialer role bindings to a stopped app until launch).
- Some Samsung regional firmware may reset the default phone app after major system updates; re-select Ranna if prompted.
- No multi-SIM selection UI: calls use the system default SIM.
- No manual call is auto-ended or retried: the answer rule and retry system apply to queued contacts only.
