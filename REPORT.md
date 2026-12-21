# Sehat Scan 360: Project Report

**Submitted to:** Mr Uzair Hassan
**Submitted by:** Rubab Waheed
**Roll No:** 242201041
**Class:** BSCS-5-A
**Course:** Mobile Application
**Date:** December 2026
**Repository:** https://github.com/RubabWaheed/Sehat360-App

---

## 1. Abstract

Sehat Scan 360 is an Android health-awareness application written in Java. It uses the phone camera and microphone to give quick screening hints (heart rate, cough pattern, voice clarity, possible anaemia from the inner eyelid), and adds an offline health assistant in English, Urdu and Roman Urdu, a food diary, medicine alarms, quizzes, quick body tests and an admin portal. The app works offline first and uses a free Firebase Spark plan for login and optional cloud sync. It is a screening and awareness tool only. It does not diagnose any disease.

## 2. Problem statement and objectives

Many people do not check basic health signs until a problem becomes serious, and health information is often only in English. Objectives:

1. Provide simple scans using hardware every phone already has.
2. Explain every result in plain language with a green, amber or red level.
3. Work without internet and in Urdu and Roman Urdu.
4. Keep user privacy: raw audio and camera frames never leave the phone.
5. Cost nothing to run (free tiers only).
6. Be honest about accuracy and limits.

## 3. Features

| Area | Features |
|---|---|
| Scans | Heart rate (camera + flash), cough (microphone), voice check, eyelid scan (camera, TensorFlow Lite) |
| Quick tests | Breath hold, hearing, reaction time, tumbling-E vision, memory, Amsler grid, balance, step counter |
| Self-check quizzes | Stress, sleep, diabetes risk, heart habits, hydration, posture, overthinking |
| Assistant | Offline knowledge base, about 64 topics, English / Urdu / Roman Urdu, emergency messages handled first, optional Gemini Smart mode |
| Food | Daily diary with score, Check my food, 28 recipes, 11 drinks, Sunnah foods, allergy and condition aware diet chart, halal |
| Guides | 33 myth or fact cards, home care, conditions, vitamins, habits, seasons, first aid, vaccines |
| Medicine | Every day, every N days, course length, one-time; real alarms (AlarmManager) that ring when the app is closed and after phone restart |
| History | Filters, trend charts, notes, CSV export, PDF report, soft delete with restore request |
| Accounts | Sign up with username, login by username or email, password reset, guest mode |
| Admin portal | Users, all scans (collection-group query), restore requests, audit log |
| Language | English, Urdu, Roman Urdu switch |

## 4. System design

```
Camera / Microphone
      |
On-device analysis (signal processing + TensorFlow Lite)
      |
Room database (offline first)  ----> WorkManager sync ----> Firebase Firestore ----> Admin portal
      |
Verdict engine (green / amber / red) ----> Home, History, PDF
```

- **Offline first:** each scan is saved in Room first, then synced when online and signed in.
- **Privacy:** only results (numbers and level) are saved.
- **Guest mode:** local and temporary; admin only sees anonymous counts.
- **Security:** Firestore rules decide who can read or write; roles are set only in the Firebase console.
- **Structure:** pure Java logic in `ml/` (no Android classes) so it can be unit tested; UI in `ui/`; database in `data/`; reminders in `reminder/`; sync in `sync/`.

## 5. Technologies

Java, Android Studio, Gradle 8.7, AGP 8.5.2, minSdk 26 (Android 8.0), target 35, Material Components, Room 2.6.1, WorkManager 2.9.1, CameraX 1.3.4, TensorFlow Lite 2.16.1, Firebase (Authentication, Firestore) on the free Spark plan, JUnit 4. Full list with versions: `REQUIREMENTS.md`.

## 6. Models and datasets (what was actually done)

| Feature | Model | Dataset | Work done | Result |
|---|---|---|---|---|
| Heart rate | No ML. Band-pass filter, peak detection, FFT cross-check | none | Signal processing | Compare with a smartwatch; phone estimate only |
| Eyelid | `nazar_eye_v3.tflite`, MobileNetV3-Large, input 224x224 RGB (scaling inside), one sigmoid output | Eyes-defy-anemia (IEEE DataPort, DOI 10.21227/t5s2-4j73, CC BY 4.0): 218 photos, Italy 123, India 95, with lab haemoglobin | Model file supplied with the project. Evaluated on 202 patients, WHO haemoglobin cut-offs for the anaemia label, split by patient (70/15/15, seed 42). We found the output behaves as P(normal), so the app uses 1 - output | AUC about 0.87 to 0.91. Training data overlap is unknown, so these numbers may be optimistic |
| Cough | YAMNet (frozen, Apache 2.0) producing 521 AudioSet scores, then a dense head 521 - 128 - 2 | COUGHVID (Zenodo 4048312, CC BY 4.0), status labels | Transfer learning: only the head was trained | Failed: AUC 0.52, accuracy 48% on 452 recordings. Kept only as an experimental hint, **off by default**. The app counts cough bursts with signal rules |
| Voice | MLP 5 - 32 - 16 - 3 on pitch, pitch variation, energy variation, pause ratio, syllable rate | RAVDESS acted speech (Zenodo 1188976, CC BY-NC-SA 4.0) | Trained as calm / tired / stressed | 48% accuracy for 3 classes, macro-F1 0.46. **Not used**: it needs spoken sentences and the app records a held vowel. The app uses signal rules |
| Nail haemoglobin (side experiment) | regression | 50 patients | tested | correlation 0.17, MAE 2.0 g/dL, **not used** |
| Assistant | No LLM; keyword knowledge base | written for the project | Topics in three languages, emergency check first | Unit tested |

**On "fine-tuning":** in this project YAMNet was used as a frozen feature extractor (transfer learning, no fine-tuning of its layers). The cough head and the voice MLP were trained from scratch on top of fixed inputs. The eyelid model file was provided already trained; the original training run is not part of this repository, so it is not claimed as our training. The scripts for training and evaluation are in `ml_training/`.

[Rubab: if you trained or fine-tuned the eyelid model yourself in your earlier Nazar project, write your steps here: dataset, epochs, augmentation, learning rate, final accuracy.]

Why the weak models were not hidden: a model with AUC 0.52 is no better than a coin flip. Reporting it and keeping it out of the verdict is the honest choice.

## 7. Testing

- **64 JUnit tests** for the pure Java logic: heart-rate processing, cough, voice and eyelid analysers, wellness score, vitals rules, assistant (every topic in three languages), food classifier, diet analyser, quizzes, medicine schedule maths, life calculators. These were run and pass.
- Static checks of resources (all strings, ids and manifest entries exist, XML is well-formed).
- **Not done in the authoring environment:** a full Android SDK build and on-device tests of camera, microphone, alarms and Firebase. These must be tested on a real phone.

## 8. How the project was built (process)

1. Design brief, theme (teal #0A6F73, secondary #1FA39A, coral #FF8A5B) and screens.
2. Core app: login, Room database, heart rate scan, history.
3. Cough, voice and eyelid scans; model training and honest evaluation.
4. Offline assistant and knowledge base in three languages.
5. Wellness features: food diary, recipes, guides, quizzes, quick tests.
6. Medicine reminders, first with WorkManager, then replaced by AlarmManager because alarms did not ring.
7. Cloud sync and admin portal; fixed a sync bug where non-Firestore types blocked uploads.
8. Language option, polish, unit tests, documentation.
9. Upload to GitHub (section 10).

## 9. Limitations

- Not a diagnosis. Phone measurements are estimates.
- Cough and voice models are weak and not used for the verdict.
- The assistant is a knowledge base, not an LLM; Smart mode needs the user's own Gemini key.
- Only the main screens are translated to Urdu and Roman Urdu.
- Needs testing on more phones and more people.

## 10. Version control and GitHub

1. Created the repository `Sehat360-App` on GitHub.
2. Excluded private files with `.gitignore`: `google-services.json` (Firebase keys), `local.properties`, build folders, keystores.
3. Set `git config user.name` and `user.email` (GitHub no-reply address, because GitHub blocks pushes that expose a private email).
4. Built the history in logical steps (skeleton, database, scans, assistant, alarms, admin, tests, docs).
5. `git remote add origin ...` then `git push -u origin main`.
6. Check the history: `git log --oneline`, and the count: `git rev-list --count HEAD`.

## 11. Future work

Real phone screenshots and user testing, more Urdu translation, a larger and cleaner dataset for cough and voice, comparing the heart rate with a pulse oximeter, and a published privacy policy.

## 12. References

1. Eyes-defy-anemia dataset, IEEE DataPort, DOI 10.21227/t5s2-4j73.
2. COUGHVID dataset, Zenodo record 4048312 (Orlandic et al.).
3. RAVDESS, Zenodo record 1188976 (Livingstone and Russo).
4. YAMNet, Google, AudioSet ontology (Apache 2.0).
5. Howard et al., "Searching for MobileNetV3", 2019.
6. WHO, "Haemoglobin concentrations for the diagnosis of anaemia", 2011.
7. Android Developers documentation: Room, WorkManager, CameraX, AlarmManager.
8. Firebase documentation: Authentication, Cloud Firestore.
