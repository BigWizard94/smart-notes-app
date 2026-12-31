# 📱 Smart Notes: Local Notes + Bring-Your-Own-Key AI

[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](https://www.gnu.org/licenses/gpl-3.0)
[![F-Droid](https://img.shields.io/badge/F--Droid-Submission_Pending-green.svg)](https://gitlab.com/fdroid/rfp)
[![Platform: Android](https://img.shields.io/badge/Platform-Android-green.svg)]()

Break free from corporate data harvesting and cloud subscriptions. Smart Notes is a 100% open-source local notes app designed for power users, developers, and privacy advocates. Notes work fully with no account and no API key; AI features are optional and use your own key. 

Built entirely from a mobile terminal environment, Smart Notes combines voice capture with a completely decentralized AI architecture. **Your data, your keys, your rules.**

---

## 🔥 Official v2.0 Features

* **Real Backup & Export:** Back up all saved notes to a clean Markdown (`.md`) file in storage you choose, or share an export. Zero lock-in.
* **Voice Capture:** Dictate notes using your device speech recognizer when one is installed; without one, the app says so and keeps your typed text.
* **Bring Your Own Key (BYOK) Router:** Stop paying expensive monthly AI subscriptions. Plug in your own API keys for Groq (FOSS models), Google AI Studio, or OpenAI. You only pay fractions of a cent for exactly what you use.
* **Encrypted Local Storage:** Note text and AI responses are AES-256-GCM encrypted at rest with a key held in the Android Keystore; legacy plaintext notes are migrated on first launch. Your notes never leave your device unless you use an AI feature with your own key or export/backup them yourself.
* **Query Your Notes:** QUERY AI ARCHIVES sends your saved notes as context so the AI can answer from them.
* **Provider Safety:** The AI provider is chosen from your key prefix alone (AIza = Google, gsk_ = Groq, sk- = OpenAI), so a key is never sent to a different provider.
* **Strictly Open Source:** No proprietary trackers, no forced telemetry, and no ad SDKs. 

---

## 🛠️ Technical Stack & Build Info
This application was developed dynamically using mobile-first workflows (Termux on Android). 

* **UI:** Kotlin & Jetpack Compose
* **Database:** Room (KSP configured), AES-256-GCM field encryption via Android Keystore
* **Voice Capture:** Android speech recognizer
* **Target:** Java 17 / Android SDK 34
* **Metadata:** F-Droid Fastlane compliant

### Building from Source
To compile this application locally using Gradle:
```bash
git clone [https://github.com/BigWizard94/smart-notes-app.git](https://github.com/BigWizard94/smart-notes-app.git)
cd smart-notes-app

Build with JDK 21: `./gradlew assembleDebug` (Android SDK 34).

Developed by Bigwizard Media. Empowering users with transparent, decentralized, and locally hosted toolkits.
