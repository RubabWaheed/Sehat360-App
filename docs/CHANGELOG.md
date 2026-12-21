# Sehat Scan 360: development notes and changelog

_Older setup notes and the history of every update. The main guide is the README in the project root._

# Sehat Scan 360 - app + admin + 4 scans

Java, Android Studio, minSdk 26. Contains: splash, login (username OR email), sign-up with
guaranteed-unique usernames, forgot password, guest mode, Home, History (trend chart, filters,
swipe delete + undo, notes, share), Profile (edit name, theme, change password, delete account),
camera Heart Rate Scan, offline-first storage (Room) + background sync (WorkManager -> Firestore),
and the Admin portal (user list, search, user details, disable/enable, delete, audit log).
Scan Hub with 4 scans: Heart Rate (camera), Cough (microphone), Eyelid (camera colour) and Voice (microphone).
Cough, Eyelid and Voice use simple signal rules, not trained AI models yet; they are labelled experimental. Model training is the next step.

## 1. Firebase setup (once, ~10 minutes)
1. console.firebase.google.com -> Add project.
2. Add an Android app, package name `com.sehatscan360.app`. Download `google-services.json`
   and put it in the `app/` folder.
3. Build > Authentication > Get started > enable **Email/Password**.
4. Build > Firestore Database > Create database (production mode).
5. Firestore > Rules: paste the contents of `firebase/firestore.rules` and Publish.
6. (Optional) Storage is only needed in a later step.

## 2. Open and run
Android Studio (Koala or newer) > Open > this folder > wait for Gradle sync > Run on a phone
with a camera and flash (a real phone is needed for the heart rate scan).

## 3. Make your admin account
1. In the app, sign up normally with your own email, e.g. username `rubab`.
2. Firebase console > Firestore > `users` > open your document > change `role` from `user`
   to `admin` (this can only be done in the console, never from the app).
3. Close and reopen the app: you land in the Admin portal.
Do not use the usernames admin, sehatadmin, support, root or system (they are reserved).

## 4. How the heart rate scan works
The fingertip covers the camera and flash. Each frame's mean red value goes into
`ml/HeartRateProcessor.java` (30 Hz resample, band-pass 0.7-3.5 Hz, peak detection, FFT
cross-check, quality score 0-100). Scans below quality 60 ask for a retake. Tunable numbers are
in `app/src/main/assets/config/thresholds.json`. Unit tests: `HeartRateProcessorTest`.

## 4b. The other scans
- Cough: records 10 s, counts sudden short loud bursts (`ml/CoughAnalyzer.java`).
- Voice: records 5 s of a steady "aaah", measures pitch steadiness and tone clarity (`ml/VoiceAnalyzer.java`). Never worse than amber.
- Eyelid: 3 s of colour from the centre box, red share of the colour (`ml/EyelidAnalyzer.java`). Never worse than amber.
- Audio and camera frames stay on the phone; only the result is saved. Tests: `ScanAnalyzersTest`.

## 5. Known limits of this step
- Not compiled against the Android SDK by the author (none available in the build sandbox);
  expect to fix a small import or version warning on first sync. The signal-processing class was
  run and tested separately.
- Admin "delete user" removes all their data and frees the username right away; the Firebase
  Auth record is removed the next time that person tries to log in (a client app cannot delete
  another user's Auth record). To remove it immediately, delete it in Firebase console >
  Authentication.
- Heart rate from a phone camera is an estimate, not a medical measurement.

---

## Update 3: what is new

**IMPORTANT: publish the new rules.** Open `firebase/firestore.rules`, copy everything, and paste it in
Firebase console, Firestore Database, Rules, then press **Publish**. Without this, guest counts, restore
requests and the new admin features are refused. Keep your own `app/google-services.json`.

- **Guest mode is temporary.** All guest scans are erased every time the app starts. The admin only sees
  anonymous counts (sessions and scans per day) on the "Guest scans" card.
- **Data is never lost for signed-in users.** When a user deletes a scan it is hidden, not removed: the admin keeps
  it. The user can open Profile, Deleted scans, and send a **restore request**. The admin approves or rejects it in
  Admin, Restore requests.
- **Admin sees everything and has full CRUD**: users (create, view, edit, disable, delete, reset password email),
  every scan including deleted ones (view, add, edit, restore, delete permanently). Every action is audited.
- **Users have limited CRUD**: add scans, edit their note, delete (soft), undo within 5 minutes, request restore.
- **AI verdict**: Home and the Health Snapshot screen show one clear verdict (green, amber, red) with the reasons and
  the next steps, a confidence value, an emergency call button, and a PDF report. It is a transparent rule engine,
  not a medical diagnosis.
- **Daily reminder** switch in Profile.

The code was not compiled in the build environment. If Android Studio shows an error, send it to me.

## Eyelid model (nazar_eye_v3.tflite)
`app/src/main/assets/models/nazar_eye_v3.tflite` is a MobileNetV3-Large with one sigmoid output. Read from the file:
input `float32 [1,224,224,3]` raw RGB 0..255 (rescaling is inside the model), output `float32 [1,1]`.
The app crops the centre square of the upright camera frame, runs the model about 5 times during the 3 second scan
and averages. Risk bands: below 0.35 low, 0.35 to 0.65 medium, above 0.65 high, 0.45 to 0.55 unclear (retake).
It never makes the verdict worse than amber. If the file is missing, the old colour rule is used.
Two things the .tflite file cannot tell: whether the output means P(anemic), and how the training photos were cropped.
`EyelidClassifier.OUTPUT_IS_ANEMIA` is false: tested on the Eyes-defy-anemia photos (202 patients) the output behaves as P(normal) (AUC 0.09 to 0.13 as P(anemic)), so the app uses 1 - output. If the model was trained on those patients, those numbers are optimistic.

## Final model status (measured, honest)
| Scan | What the app uses | Measured |
|---|---|---|
| Heart rate | signal processing | no model |
| Eyelid | `nazar_eye_v3.tflite` (given model, output = P(normal), app uses 1 - output) | AUC about 0.87 to 0.91 on the 202-patient Eyes-defy-anemia photos, unknown overlap with its training data |
| Cough | signal rules (count); trained head only as an experimental hint, OFF by default (Profile switch), never changes the verdict | trained head failed: test AUC 0.52, accuracy 48% (COUGHVID status labels, 452 recordings) |
| Voice | signal rules (clarity, pitch variation) | trained MLP: 48% for 3 classes (RAVDESS); not used: it needs spoken sentences, the app records a held vowel |
| Nail Hb model (Nazar folder) | not in the app | correlation 0.17, MAE 2.0 g/dL on 50 patients |
The app shows this under Profile, About the AI.
Trained but unused or experimental models, with their metrics, are kept in docs/trained_models/ for the report.

## Update 4: polish and wellness tools

- **Home:** gradient hero card, quick stats (total scans, scans this week, last pulse), a daily health tip (nine tips in `strings.xml`, one per day of the year) and a short fade-in animation.
- **Wellness tools:** a guided *Calm breathing* screen (in 4 s, hold 4 s, out 6 s, with a cycle counter) and an adult *BMI calculator* (WHO bands, inputs range-checked, nothing is stored).
- **Onboarding:** three intro pages shown once on first launch (`ui/onboarding`).
- **History:** filter by type (Heart, Cough, Eyelid, Voice) as well as by colour, a one-line summary of what is shown, and **Export** to a CSV file (shared through the system share sheet; spreadsheet formulas in notes are neutralised).
- **Stability:** swipe-to-delete ignores `NO_POSITION`; guest data is purged when a guest returns after more than 20 s away (besides the purge at process start).
- `app/google-services.json` for the Firebase project `sehatscan360androidstudio` is included in this zip.

## Update 5: rich results

- **Every result screen** (heart, cough, eyelid, voice) now has a coloured banner (Good / Watch / Attention), a zone bar with a marker, a plain explanation that depends on the value, a short "What you can do" list and a details table. Shared code: `ui/common/ZoneBarView`, `ResultUi`, `ScanResultDialog.Extras`.
- **Heart rate:** the result says whether the pulse is very low, low, normal, high or very high and compares it with the average of your last resting scans. The processor now refines peak positions to sub-sample accuracy and falls back to the frequency estimate when beat counting disagrees with a clean spectrum. The scan also analyses the green channel and keeps the cleaner of red and green. In a simulation (synthetic pulses 48 to 160 bpm, noise and drift) the mean error went from 1.25 bpm to about 0.01 to 1 bpm. This is not a replacement for testing on a real finger: compare with a smartwatch or a 30 second manual count.
- **BMI:** colour per band (underweight amber, healthy green, overweight amber, obese range red), a zone bar, the healthy weight range for your height and how far you are from it, and tips for your band.
- **History:** the trend chart follows the type filter (heart bpm, cough count, eyelid risk %, voice clarity %).
- **Home:** each scan tile shows when it was last used, in the colour of its last result.

## Update 6: cough fix and more tools

- **Cough detection rewritten (`CoughAnalyzer` v2).** The old version merged a quick run of coughs ("khan khan khan") into one long sound and discarded it, and it needed a loud microphone. Now each burst is found as its own energy peak, judged relative to the recording's own background level, with clicks, long steady sounds and clearly voiced speech left out. In a synthetic test: 4 quick coughs, old 0 / new 4; quiet microphone, old 0 / new 3; keyboard clicks 0. Not yet validated on real recordings.
- The microphone source is now `VOICE_RECOGNITION` (least processed sound, no auto volume) with a fallback to `MIC`, the level meter is more sensitive and a live **Coughs heard** counter runs during the recording.
- **New tools on Home:** Water tracker (goal and last 7 days), Symptom check (rule-based advice with serious-sign detection and a one-tap call to 1122), Medical ID (blood group, allergies, conditions, medicines, emergency contact; stored on the phone only), Nearby hospitals (opens Maps), Achievements (8 badges worked out from your scans).
- Unit tests: 19 JUnit tests (4 new cough tests) pass.

## Update 7/8 — navigation, assistant, quick tests, new login/profile

**System bars fix.** On Android 15 (target 35) apps draw edge-to-edge, so screens slid under the status bar and the
bottom gesture/nav bar. `SehatApp` now pads every activity's content by the system-bar, cut-out and keyboard insets.

**5 tabs:** Home · Scan · Assistant · History · Profile. The bottom bar stays on every main screen.
The **Scan** tab lists all scans plus four quick tests that need no trained model:
reaction time, breath-hold timer, vision (tumbling E) and hearing (tone ramp). They are rough self-checks, not diagnoses,
and are kept out of the overall verdict.

**Sehat Assistant (Assistant tab).** Answers in English, Roman Urdu or Urdu script (Auto detects, or pick a chip).
* Default = *offline guide*: a hand-written knowledge base (`assets/health_kb.txt`, 40+ topics, 3 languages) matched by
  keywords. It is NOT a language model and says so. Emergencies (chest pain, cannot breathe…) and self-harm are checked first.
  It can also explain your latest scan ("my last scan", "meri dhadkan", "میری دھڑکن").
* Optional **Smart mode**: Profile → Smart mode → paste your own free Google AI Studio (Gemini) key. Then questions are
  also sent to Google (emergencies never are). Any error falls back to the offline answer. Model name is editable.
  This network path could not be tested in the build sandbox.
* To add knowledge: edit `health_kb.txt` (format at the top of the file). Unit tests: `HealthAssistantTest`.

**Login / Sign-up / Profile** redesigned (gradient headers, card form, grouped Settings rows, Medical ID, Achievements,
assistant language, privacy text).

## Update 9 — Vitals diary and voice input
* **Vitals diary** (Scan tab): type in blood pressure, blood sugar (fasting or after meal), weight (shows change) and sleep.
  Reference ranges are general adult ranges for awareness (`VitalsRules`, unit tested); very abnormal values show a 1122 warning.
  Readings are saved like scans, so they sync and appear in History. They do not feed the overall verdict.
* **Assistant mic button**: uses the phone's own speech recogniser (Urdu, or English). Needs Google's speech service on the phone.

## Update 10 — eye scan fix, wellness score, medicine reminders
* **Eyelid scan fixes.** (1) If the TFLite model failed on any frame the scan stayed at 0% forever; now a failing model is ignored and the colour rules finish the scan. (2) The quality check was too strict (hand shake or camera auto-exposure gave "could not read colour" again and again); the first 0.6 s is now skipped and the limits are looser. (3) The model loads while you aim the camera. (4) Live light hint before Start (too dark / too bright / good).
* **Wellness score** ring on Home (`HealthScore`, unit tested): recent scan results 70%, water 10%, streak 20%. For motivation only.
* **Medicine reminders** (Scan tab): name + time, daily notification via WorkManager, works offline, no dosage advice.

## Update 11 — new colours, Vision test rebuilt, diet/allergy chart and more
* **New colour theme:** deep teal with a coral accent (light and dark mode). Colours live in `res/values/colors.xml` and `values-night/colors.xml`.
* **Vision test rebuilt:** the E is drawn by `TumblingEView` at a real size in millimetres (5 arcminutes for 20/20 at 50 cm, using the phone's real pixel density), eight levels from 20/200 to 20/20, 3 of 4 right to pass a level. Still a screen self-check, not a clinical chart.
* **Health tools** (Scan tab): Diet and allergy chart (9 allergens, 6 conditions, halal notes, hidden sources, sample day plan, `DietGuide`), Food label check (allergens, may-contain traces, haram and doubtful ingredients), Calorie needs (`Nutrition`), First aid (12 topics, with Roman Urdu lines), Emergency numbers (Pakistan, tap to call), Vaccination guide, Myth or fact, Home workout with timer.
* **Mood** added to the Vitals diary.
* All food and health content is general awareness, hand written, and not medical advice. Check numbers and schedules locally before relying on them.

## Update 12
- Edit profile now shows clear labels, help text and examples; profile rows have subtitles.
- All pregnancy / period / cycle content intentionally removed everywhere (app, assistant, tests).
- New "Food and lifestyle" section (Scan tab): Food diary (daily score, allergy/condition warnings, tips, 7-day average), Sunnah foods, Healthy drinks (incl. homemade ORS), Healthy recipes, Home care guide with warning signs, Eye exercises, Desk stretches, Body and waist, Heart-rate zones, Fasting timer, Quit smoking, Blood groups, Unit converter.
- Offline assistant: 14 new topics (cold/flu, diarrhoea, vomiting, back pain, vitamin D, kidney stone, gas, hair fall, anxiety, earache, allergy, Sunnah, detox, recipes, home remedies, diary help) in English, Roman Urdu and Urdu.
- Not yet built/tested on a device. Content is general awareness, not medical advice.

## Update 13
- New bottom tab "Wellness" (food, guides, body tools, safety tools). Scan history moved to a card on Home. Scan tab gets more checks.
- Medicine reminders: every day, every N days (skip days in between), course length, or a one-time reminder after N days.
- Check my food: type any food (English or Roman Urdu), choose portion, get a verdict, reasons, better choices and what to do now.
- More scans: Stress, Sleep, Diabetes-risk, Heart-habit, Hydration and Posture questionnaires, Memory test, Amsler grid, Balance test, Step counter.
- Body and waist fixed (hip and neck are now optional, clear messages, scrolls to result).
- Truth or myth: 33 full explanations; 28 recipes; new guides: Vitamins, Conditions explained, Healthy habits, Seasons. All lists are searchable.
- Logout asks for confirmation (user and admin). Language option: English, Urdu, Roman Urdu (core screens translated; other screens stay English).
- Admin: "All user scans" screen (newest first, filters). Guest scans are only counted, never stored. If it shows an error, publish firebase/firestore.rules in the Firebase console.
- Not built or tested on a device here (no Android SDK). 64 JUnit tests for the pure logic pass.

## Update 14
- Admin: scan upload (sync) no longer stops on one bad value (org.json lists are converted for Firestore); one failing scan never blocks the others; Profile "Sync now" reports problems. Admin "All user scans" falls back to reading each user's scans if the collection-group rule is not published.
- Medicine reminders now use real alarms (AlarmManager, exact, alarm sound, vibration, repeats until opened), survive reboot, and have a "Test the alarm now" button.
- Overthinking: guide (CBT-style steps, grounding, breathing, dhikr and dua, when to get help), Overthinking check quiz, Worry journal, assistant topic.
