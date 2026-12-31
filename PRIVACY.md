# 🔒 Privacy & Security

Smart Notes is built with a "Privacy-First" philosophy. As a FOSS (Free and Open Source Software) application, transparency is our priority.

## 🛡️ Data Handling
* **Zero Telemetry:** This app does not contain trackers, analytics, or crash-reporting SDKs. We do not collect, store, or transmit any data about your usage.
* **Local-first:** Notes are stored locally on your device, AES-256-GCM encrypted at rest with an Android Keystore key. Notes work with no account and no API key. Nothing is sent anywhere unless you add your own AI provider key and use an AI feature (the note/query text then goes to that provider), or you export/backup/share a file yourself.
* **No Proprietary Locks:** Your data is yours. We use standard Android file formats to ensure no vendor lock-in.

## 🎙️ Permissions Transparency
Smart Notes requests the following permissions only when necessary:

| Permission | Purpose |
| :--- | :--- |
| `INTERNET` | Used only for the optional bring-your-own-key AI features. The provider is chosen from your key prefix alone (AIza = Google, gsk_ = Groq, sk- = OpenAI), so your key is never sent to a different provider. Notes, voice capture, save, export, and backup work offline with no key. |

Voice capture uses your device speech recognizer app via an Android intent; Smart Notes itself requests no microphone permission. If no recognizer is installed, voice capture reports that and keeps your typed text.

## 💾 Backup Security
Android Auto Backup is disabled (`android:allowBackup="false"`), so the note database is not included in system/cloud backups. Use the in-app BACKUP button to save all notes to a Markdown file you control; that file is plaintext, so store it somewhere safe.

## 📜 License
This project is licensed under the **GNU General Public License v3.0 (GPLv3)**, ensuring that the software remains free and open for everyone to inspect, modify, and share.

---

## 📋 Audit & Compliance

Smart Notes has undergone a comprehensive FOSS compliance audit. You can review the full audit report here:
* **[Full FOSS Audit Report](FOSS_AUDIT_REPORT.md)**

### Compliance Status: ✅ **FULLY COMPLIANT**
- ✅ No telemetry or tracking
- ✅ No proprietary dependencies
- ✅ Minimal, justified permissions
- ✅ Full source code transparency
- ✅ GPLv3 licensed

---

**Questions about privacy?** Open an issue on our [GitHub repository](https://github.com/BigWizard94/smart-notes-app) and we'll be happy to answer.
