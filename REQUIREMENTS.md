# Requirements: Sehat Scan 360

This document lists what you need to **build**, **run** and **use** the app, and what the app is required to do.

---

## 1. Development environment

| Item | Required | Notes |
|---|---|---|
| Operating system | Windows 10/11, macOS 12+ or Linux (64-bit) | |
| **Android Studio** | **Koala 2024.1.1 or newer** | Includes the Android Gradle Plugin support for AGP 8.5.2 |
| **JDK** | **17** | The JDK bundled with Android Studio is fine |
| **Gradle** | 8.7 | Downloaded automatically by the Gradle wrapper (`gradlew`) |
| **Android Gradle Plugin** | 8.5.2 | Set in the root `build.gradle` |
| **Android SDK** | Platform **35** (compile and target), build-tools 35.x | Install through **Tools → SDK Manager** |
| Free disk space | about 6 GB | SDK, Gradle caches and emulator images |
| RAM | 8 GB minimum, 16 GB recommended | |
| Internet | Needed for the first Gradle sync | Offline builds work after dependencies are cached |
| Git | Any recent version | Needed to clone and push to GitHub |

## 2. Device requirements (to run the app)

| Item | Requirement |
|---|---|
| Android version | **8.0 (API 26) or newer**, tested target API 35 |
| Camera and flash | Needed for the Heart Rate and Eyelid scans (a real phone is required; emulators cannot measure a pulse) |
| Microphone | Needed for Cough, Voice, hearing test and assistant voice input |
| Step sensor | Optional (Step counter). The app says so when the phone has none |
| Notifications | Needed for medicine and daily reminders (Android 13+ asks for permission) |
| Internet | Optional. Everything except login, sync, admin and Smart mode works offline |

### Permissions used

| Permission | Why |
|---|---|
| `CAMERA` | Heart rate and eyelid scans (frames are never uploaded) |
| `RECORD_AUDIO` | Cough, voice, hearing test, voice input (audio is never uploaded) |
| `INTERNET`, `ACCESS_NETWORK_STATE` | Login, sync, optional Gemini Smart mode |
| `POST_NOTIFICATIONS` | Reminders (Android 13+) |
| `USE_EXACT_ALARM`, `SCHEDULE_EXACT_ALARM` (Android 12 and 12L) | Medicine alarms that ring on time |
| `RECEIVE_BOOT_COMPLETED` | Set medicine alarms again after the phone restarts |
| `ACTIVITY_RECOGNITION` | Step counter |
| `VIBRATE` | Haptic feedback and alarms |

## 3. Cloud requirements (free)

| Service | Plan | Setup |
|---|---|---|
| Firebase project | **Spark (free)** | One project with an Android app `com.sehatscan360.app` |
| Firebase Authentication | Free | Enable **Email/Password** |
| Cloud Firestore | Free | Production mode, then publish `firebase/firestore.rules` |
| `google-services.json` | Your own file | Place in `app/`. It is **git-ignored**; see `app/google-services.json.example` |
| Google Gemini API key | Optional, free tier | Entered by the user inside the app (Profile → Smart mode). Never stored in the code |

No paid service, Cloud Functions or Firebase Storage upload is required.

## 4. Libraries (from `app/build.gradle`)

| Library | Version | Used for |
|---|---|---|
| Firebase BoM, Auth, Firestore | 33.7.0 | Login, sync, admin |
| Room | 2.6.1 | Offline database |
| WorkManager | 2.9.1 | Background sync, daily reminder |
| CameraX (core, camera2, lifecycle, view) | 1.3.4 | Heart rate and eyelid camera |
| TensorFlow Lite | 2.16.1 | Eyelid model |
| Material Components | 1.12.0 | Material 3 UI |
| AppCompat | 1.7.0 | Activities, app language |
| ConstraintLayout | 2.2.0 | Layouts |
| RecyclerView | 1.3.2 | Lists |
| Fragment | 1.8.5 | Tabs |
| Lifecycle LiveData | 2.8.7 | Observing data |
| Guava (Android) | 33.0.0 | CameraX futures |
| JUnit (tests) | 4.13.2 | Unit tests |

Bundled models in `app/src/main/assets/models/`: `nazar_eye_v3.tflite` (eyelid), `yamnet.tflite` and `cough_head.tflite` (experimental cough hint, off by default).

## 5. Functional requirements

| ID | Requirement |
|---|---|
| FR-1 | A user can sign up with a unique username, email and password, log in with username or email, reset a forgotten password, or continue as a guest. |
| FR-2 | The app provides core scans (heart rate and eyelid with the camera, cough and voice with the microphone) plus quick tests (breath hold, hearing, reaction, vision, memory, Amsler, balance) and body checks (BMI, waist, steps). Each shows a green, amber or red result with an explanation. |
| FR-3 | Scans are saved on the phone first and synced to Firestore when online. |
| FR-4 | The user can view, filter, annotate, delete (soft), undo and export scan history, and request a restore of a deleted scan. |
| FR-5 | Guest scans are erased on the next app start; the admin sees only anonymous counts. |
| FR-6 | An offline assistant answers health questions in English, Urdu and Roman Urdu and handles emergency or self-harm messages first. |
| FR-7 | The app offers food tools: diary with daily score, a free-text food checker, recipes, drinks, Sunnah foods, allergy and condition aware diet chart. |
| FR-8 | The app offers self-check quizzes, quick tests (breath hold, hearing, reaction, vision, memory, Amsler, balance) and a step counter. |
| FR-9 | Medicine reminders support every day, every N days, a course length and a one-time reminder, and ring as alarms even when the app is closed. |
| FR-10 | An admin can manage users, see all registered users' scans, handle restore requests and read an audit log. |
| FR-11 | The app language can be switched between English, Urdu and Roman Urdu. |
| FR-12 | Logging out asks for confirmation. |

## 6. Non-functional requirements

| Area | Requirement |
|---|---|
| **Safety** | The app never claims to diagnose. Every result carries a disclaimer and advises seeing a doctor for serious signs. No medicine doses are given. |
| **Privacy** | Raw audio and camera frames never leave the phone. Only the result is stored. Health content avoids sensitive topics unsuitable for a general family audience. |
| **Offline** | Scans, assistant, guides, food tools and reminders work without internet. |
| **Security** | Role changes are only possible in the Firebase console. Firestore rules enforce every permission, not only the app screens. |
| **Cost** | Runs entirely on free tiers. |
| **Accessibility** | Large touch targets, light and dark themes, plain language. |
| **Maintainability** | Core logic is in pure Java classes under `ml/` with unit tests. |

## 7. Testing and quality

- 64 JUnit tests for the pure-Java logic. Run with `./gradlew testDebugUnitTest`.
- Screens, camera, microphone, alarms, Firebase and the admin portal must be tested on a real device. They were not run in the authoring environment.
- Phone-based pulse is an estimate: compare it with a smartwatch or a 30 second manual count.

## 8. Before you publish your own copy

- [ ] Use your own Firebase project and keep `google-services.json` out of Git.
- [ ] Publish `firebase/firestore.rules`.
- [ ] Do not commit API keys, keystores or `local.properties`.
- [ ] Keep the "screening only, not a diagnosis" disclaimers.
