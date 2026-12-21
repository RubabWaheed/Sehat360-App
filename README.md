<p align="center">
  <img src="docs/images/banner.svg" alt="Sehat Scan 360" width="100%"/>
</p>

<p align="center">
  <img alt="Platform" src="https://img.shields.io/badge/Platform-Android%208.0%2B-0A6F73?style=for-the-badge&logo=android&logoColor=white"/>
  <img alt="Language" src="https://img.shields.io/badge/Language-Java%2017-1FA39A?style=for-the-badge&logo=openjdk&logoColor=white"/>
  <img alt="Backend" src="https://img.shields.io/badge/Firebase-Spark%20(free)-FF8A5B?style=for-the-badge&logo=firebase&logoColor=white"/>
  <img alt="Offline" src="https://img.shields.io/badge/Works-Offline-0A6F73?style=for-the-badge"/>
  <img alt="Languages" src="https://img.shields.io/badge/UI-English%20%7C%20%D8%A7%D8%B1%D8%AF%D9%88%20%7C%20Roman%20Urdu-FF8A5B?style=for-the-badge"/>
</p>

<p align="center">
  <b>A free, offline-first health companion for Android: simple screening scans, a multilingual health assistant, food and lifestyle tools, and an admin portal.</b>
</p>

> [!IMPORTANT]
> **Screening and awareness only. Sehat Scan 360 is not a medical device and does not diagnose any condition.** Results are rough indications. If you feel unwell, see a doctor. In an emergency call **1122**.

---

> 🎓 **Academic project**  
> **Submitted to:** Mr Uzair Hassan  
> **Submitted by:** Rubab Waheed · **Roll No:** 242201041 · **Class:** BSCS-5-A  
> Full project report: [REPORT.md](REPORT.md)

## 📑 Table of contents

[✨ Features](#-features) · [📱 Tour the app](#-tour-the-app) · [🧠 How it works](#-how-it-works) · [🚀 Quick start](#-quick-start) · [🔐 Firebase setup](#-firebase-setup-10-minutes) · [👑 Admin portal](#-admin-portal) · [🗂 Project structure](#-project-structure) · [🧪 Tests](#-tests) · [📊 Honest model status](#-honest-model-status) · [🧬 Models and datasets](#-models-and-datasets) · [⚠️ Known limits](#️-known-limits) · [🤝 Contributing](#-contributing) · [📄 Licence](#-licence)

---

## ✨ Features

| | Feature | What it does |
|---|---|---|
| ❤️ | **Heart Rate Scan** | Place a fingertip on the camera and flash. Signal processing estimates your pulse and rates the signal quality. |
| 😮‍💨 | **Cough Scan** | Counts cough bursts from a 10 second recording. |
| 👁 | **Eyelid Scan** | Looks at the colour of the inner eyelid for a possible anaemia hint (TensorFlow Lite model). |
| 🎙 | **Voice Check** | Measures pitch steadiness and clarity of a held vowel. |
| 🧩 | **Quick tests** | Breath hold, hearing, reaction time, tumbling-E vision test. |
| 📝 | **Self-check quizzes** | Stress, sleep, diabetes risk, heart habits, hydration, posture, overthinking. |
| 🧠 | **Brain, eye and balance** | Memory test, Amsler grid, one-leg balance test, step counter. |
| 🤖 | **Offline health assistant** | Answers in **English, Urdu and Roman Urdu** with no internet. Emergency and self-harm messages are handled first. Optional Smart mode with your own free Gemini key. |
| 🥗 | **Food diary and Check my food** | Tick your meals for a daily score, or type any food and get a verdict with reasons and better choices. Allergy and condition aware, halal. |
| 🍲 | **Recipes, drinks, Sunnah foods** | 28 healthy recipes, 11 drinks (with homemade ORS), Sunnah foods explained. |
| 📚 | **Guides** | Myth or fact (33), home care, conditions, vitamins, habits, seasons, first aid, vaccines, overthinking and a calm mind. |
| 💊 | **Medicine reminders** | Every day, every N days, or one-time follow-up. Real alarms with sound. |
| 📊 | **History and trends** | Filter, chart, notes, export to CSV, PDF report. |
| 🧘 | **Wellness tools** | Calm breathing, BMI, water tracker, fasting timer, heart-rate zones, quit smoking, body and waist, worry journal. |
| 👑 | **Admin portal** | Users, scans, restore requests, audit log. |
| 🔒 | **Privacy first** | Audio and camera frames are analysed on the phone and never uploaded. Guest mode is temporary. |

---

## 📱 Tour the app

<details>
<summary><b>🏠 Home</b> · your wellness score, last pulse, tip of the day, scan history card</summary>

A gradient hero card with your **wellness score**, quick stats (total scans, this week, last pulse), a daily health tip, and a shortcut to **My scan history**.
</details>

<details>
<summary><b>🩺 Scan</b> · heart, cough, voice and eyelid scans plus many quick tests and health checks</summary>

- **Heart rate, Cough, Eyelid, Voice** with a coloured result (green, amber, red), a zone bar, plain explanation and "What you can do".
- **Quick tests:** breath hold, hearing, reaction, vision.
- **More health checks:** seven questionnaires, memory test, Amsler grid, balance test, step counter.
</details>

<details>
<summary><b>🌿 Wellness</b> · food, guides, body tools, safety tools</summary>

- **Food and drink:** Food diary, Check my food, recipes, drinks, diet and allergies, food label check, calorie needs, vitamins.
- **Guides:** Sunnah foods, myth or fact, overthinking help, worry journal, home care, conditions, first aid, vaccines, habits, seasons.
- **Body and exercise:** body and waist, heart-rate zones, home workout, fasting timer, quit smoking, blood groups, eye exercises, desk stretches, unit converter.
- **Safety tools:** emergency numbers, medicine reminders, medical ID.
</details>

<details>
<summary><b>💬 Ask AI</b> · multilingual offline assistant with voice input</summary>

Ask in English, Urdu or Roman Urdu (type or use the mic). It covers 60+ topics (fever, diabetes, BP, dengue, Ramadan, anxiety, overthinking, recipes and more) and your own scan results. It is a **knowledge base**, not a large language model. Smart mode (optional) uses your own Gemini API key.
</details>

<details>
<summary><b>👤 Profile</b> · account, language, theme, reminders, privacy</summary>

Edit name or phone, change password, sync now, deleted scans and restore requests, theme, **app language (English, Urdu, Roman Urdu)**, medical ID, achievements, daily reminder, privacy and "About the AI".
</details>

### 📸 Screenshots

> Interface previews in the app's teal and coral theme.

<p align="center">
  <img src="docs/screenshots/home.png" width="190" alt="Home"/>
  <img src="docs/screenshots/scan.png" width="190" alt="Scan"/>
  <img src="docs/screenshots/wellness.png" width="190" alt="Wellness"/>
  <img src="docs/screenshots/assistant.png" width="190" alt="Ask AI"/>
</p>
<p align="center">
  <img src="docs/screenshots/heart_rate.png" width="190" alt="Heart rate"/>
  <img src="docs/screenshots/food_diary.png" width="190" alt="Food diary"/>
  <img src="docs/screenshots/medicine.png" width="190" alt="Medicine reminders"/>
  <img src="docs/screenshots/profile.png" width="190" alt="Profile"/>
</p>

---

## 🧠 How it works

```mermaid
flowchart LR
  A[📱 Camera / Microphone] --> B[On-device analysis<br/>signal processing + TFLite]
  B --> C[(Room database<br/>offline first)]
  C --> D{Signed in<br/>and online?}
  D -- yes --> E[WorkManager sync]
  E --> F[(Firebase Firestore)]
  D -- no --> C
  F --> G[👑 Admin portal]
  C --> H[Verdict engine<br/>green · amber · red]
  H --> I[🏠 Home · History · PDF]
```

- **Offline first:** every scan is written to a local Room database first, then synced in the background when you are online.
- **Privacy:** only the result (numbers and level) is saved. Raw audio and camera frames stay on the phone.
- **Guest mode:** scans are erased the next time the app starts; the admin only sees anonymous daily counts.
- **Soft delete:** when a signed-in user deletes a scan it is hidden, not erased. The user can request a restore.

```mermaid
flowchart TD
  U[User opens app] --> L{Logged in?}
  L -- no --> G[Guest: temporary, local only]
  L -- yes, role = user --> H[Home · Scan · Wellness · AI · Profile]
  L -- yes, role = admin --> P[Admin portal]
  P --> P1[Users] & P2[All scans] & P3[Restore requests] & P4[Audit log]
```

---

## 🚀 Quick start

<details open>
<summary><b>For everyone: run the app (about 10 minutes)</b></summary>

1. Install **Android Studio** (Koala 2024.1.1 or newer) and **JDK 17** (bundled with Android Studio).
2. Clone and open:
   ```bash
   git clone https://github.com/RubabWaheed/Sehat360-App.git
   ```
   Android Studio → **File → Open** → choose the project folder → wait for **Gradle sync**.
3. Add your **own** `google-services.json` to the `app/` folder (see [Firebase setup](#-firebase-setup-10-minutes)). Use `app/google-services.json.example` as a guide.
4. Connect a real phone (Android 8.0+, with camera and flash) or start an emulator.
5. Press **▶ Run**.

> Without `google-services.json` the project still builds, and the app tells you that Firebase is missing. Scans, the assistant and all tools work offline; login and sync need Firebase.
</details>

<details>
<summary><b>For developers: command line</b></summary>

```bash
./gradlew assembleDebug        # build the APK  -> app/build/outputs/apk/debug/
./gradlew testDebugUnitTest    # run unit tests
```
On Windows use `gradlew.bat`.
</details>

---

## 🔐 Firebase setup (10 minutes)

The free **Spark** plan is enough.

- [ ] Go to <https://console.firebase.google.com> → **Add project**.
- [ ] **Add an Android app** with the package name `com.sehatscan360.app`. Download `google-services.json` and put it in `app/`.
- [ ] **Build → Authentication → Get started** → enable **Email/Password**.
- [ ] **Build → Firestore Database → Create database** (production mode).
- [ ] **Firestore → Rules** → paste everything from [`firebase/firestore.rules`](firebase/firestore.rules) → **Publish**.

> 🔒 **Never commit `app/google-services.json`.** It is already listed in `.gitignore`.

---

## 👑 Admin portal

1. In the app, **sign up** normally with your own email (for example username `rubab`).
2. Firebase console → **Firestore → `users`** → open your document → change `role` from `user` to `admin`. (This can only be done in the console, never from the app.)
3. Close and reopen the app: you land in the **Admin portal**.

The admin can: view, create, edit, disable and delete users; see **all registered users' scans** (newest first, with filters); approve or reject restore requests; read the audit log. Every admin action is recorded. Reserved usernames: `admin`, `sehatadmin`, `support`, `root`, `system`.

---

## 🗂 Project structure

```text
SehatScan360/
├── app/src/main/
│   ├── java/com/sehatscan360/app/
│   │   ├── ml/          signal processing, analyzers, assistant, food and quiz logic (pure Java, unit tested)
│   │   ├── ui/          home, scan, care (Wellness), assistant, profile, admin, tools, auth
│   │   ├── data/        Room database, repositories, Firestore helpers
│   │   ├── sync/        background sync with Firestore
│   │   └── reminder/    daily reminder and medicine alarms
│   ├── assets/
│   │   ├── health_kb.txt        offline assistant knowledge base (EN / Roman Urdu / Urdu)
│   │   ├── models/              TensorFlow Lite models
│   │   └── config/thresholds.json
│   └── res/             layouts, strings (English, Urdu, Roman Urdu), colours, themes
├── ml_training/                 Python scripts used to train and test the models
├── firebase/firestore.rules     security rules to publish
├── docs/                        changelog, trained-model reports, images
├── README.md · REQUIREMENTS.md · REPORT.md
└── app/google-services.json.example
```

---

## 🧪 Tests

64 JUnit tests cover the pure-Java logic: heart-rate processing, cough/voice/eyelid analysers, wellness score, vitals rules, the assistant (every topic in three languages), food classifier, diet analyzer, quizzes, medicine schedule maths, life calculators.

```bash
./gradlew testDebugUnitTest
```

> The author could not run the full Android build in the authoring environment (no Android SDK). If Android Studio shows an error after the first sync, open an Issue with the exact message.

---

## 📊 Honest model status

| Scan | What the app uses | Measured |
|---|---|---|
| Heart rate | signal processing (band-pass, peak detection, FFT cross-check) | no model; compare with a smartwatch |
| Eyelid | `nazar_eye_v3.tflite` (MobileNetV3) | AUC about 0.87 to 0.91 on 202 patients; unknown overlap with its training data |
| Cough | signal rules (burst count) | an experimental trained head scored AUC 0.52 and is **off by default** |
| Voice | signal rules (clarity, pitch variation) | a trained MLP reached 48% on 3 classes and is **not used** |

Reports for the trained but unused models are in [`docs/trained_models`](docs/trained_models). The app shows this under **Profile → About the AI**.

---

## 🧬 Models and datasets

Which model and which dataset each feature uses, and what was really done with them.

| Feature | Model | Dataset (licence) | What was done | Where |
|---|---|---|---|---|
| ❤️ Heart rate | **No ML model.** Band-pass filter, peak detection, FFT cross-check | none | Signal processing on the camera brightness signal | `ml/` |
| 👁 Eyelid (anaemia hint) | `nazar_eye_v3.tflite`, **MobileNetV3-Large**, one sigmoid output, input 224×224 RGB | [Eyes-defy-anemia](https://ieee-dataport.org/documents/eyes-defy-anemia), IEEE DataPort, DOI 10.21227/t5s2-4j73 (CC BY 4.0), used for **testing** | The model file was supplied with the project. We evaluated it on 202 patients with WHO haemoglobin cut-offs (patient-wise split, seed 42) | `app/src/main/assets/models/`, `ml_training/eyelid_eval.py` |
| 😮‍💨 Cough (experimental) | **YAMNet** (frozen, Google, Apache 2.0) + a small dense head (521 → 128 → 2) | [COUGHVID](https://zenodo.org/records/4048312), Zenodo 4048312 (CC BY 4.0) | Transfer learning: YAMNet is a frozen feature extractor, only the head was trained. Result was weak (AUC 0.52), so it is **off by default** | `ml_training/train_cough.py`, `docs/trained_models/cough/` |
| 🎙 Voice (not used) | MLP 5 → 32 → 16 → 3 on hand-made voice features | [RAVDESS](https://zenodo.org/records/1188976) (CC BY-NC-SA 4.0) | Trained on acted speech. Reached 48% on 3 classes, **not used** in the app | `ml_training/train_voice.py`, `docs/trained_models/voice/` |
| 🤖 Assistant | **No LLM.** Offline knowledge base (about 64 topics, 3 languages) | written for this project | Keyword matching with an emergency check first. Optional Smart mode calls Google Gemini with the user's own key | `assets/health_kb.txt` |

**Base models used**

- YAMNet: <https://huggingface.co/litert-community/MediaPipe-AudioClassifier-YAMNet> (Apache 2.0)
- MobileNetV3 (ImageNet weights, Apache 2.0) is the backbone family of the eyelid model.

**Train it yourself** (Python 3.10/3.11, TensorFlow):

```bash
cd ml_training
pip install -r requirements.txt
python prepare_cough.py && python train_cough.py                       # cough head
python prepare_eyelid.py && python train_eyelid.py --weights imagenet  # optional eyelid retraining
python train_voice.py                                                  # voice MLP
python eyelid_eval.py                                                  # honest eyelid evaluation
```

Detailed steps: [`ml_training/README.md`](ml_training/README.md). Raw datasets are **not** stored in this repository; download them from the links above.

> ⚠️ None of these models is a medical device. The honest numbers are in the table above and in [REPORT.md](REPORT.md).

---

## ⚠️ Known limits

- Not a diagnosis. Phone-based measurements are estimates.
- The assistant is an offline knowledge base, not an LLM. Health content is general awareness.
- Only the main screens are translated to Urdu and Roman Urdu; other screens stay in English.
- A client app cannot delete another user's Firebase Auth record. After an admin deletes a user, remove the Auth record in the Firebase console if you want it gone at once.

---

## 👩‍💻 Author

**Rubab Waheed** — student project, built with Android Studio, Java and a free Firebase Spark plan.

---

## 🛠 Built with

Java 17 · Android SDK 35 (min 26) · Material 3 · Room · WorkManager · CameraX · TensorFlow Lite · Firebase Auth and Firestore · AlarmManager · Mermaid diagrams in this README.

See [REQUIREMENTS.md](REQUIREMENTS.md) for the full list.

---

## 🤝 Contributing

1. Fork the repository and create a branch: `git checkout -b feature/my-idea`
2. Keep health content safe: no diagnoses, no medicine doses, always point to a doctor for serious signs. No content on topics that are not suitable for a general family audience.
3. Run `./gradlew testDebugUnitTest` before opening a pull request.

---

## 📄 Licence

Released under the **MIT Licence** (see [LICENSE](LICENSE)). Third-party models and data keep their own licences: YAMNet (Apache 2.0), COUGHVID (CC BY 4.0), RAVDESS (CC BY-NC-SA 4.0).

<p align="center"><sub>Made with care for better health. 🩺 Stay well.</sub></p>
