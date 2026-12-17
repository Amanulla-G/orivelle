# ORIVELLE Privacy Policy

**Effective Date:** December 17, 2026  
**Application:** ORIVELLE (Android Package: `com.aistudio.orivelle.qrmtvk`)  
**Tagline:** Everything connected. Nothing forgotten.

## 1. Introduction

ORIVELLE ("we", "our", or "the app") is a Personal Life Infrastructure platform designed to help you capture documents, understand deadlines, organize tasks and reminders, and coordinate shared responsibilities inside Life Circles. Protecting your privacy and keeping your personal records under your explicit control are core principles of ORIVELLE.

## 2. Information We Collect & Process

When you sign in and use ORIVELLE, we process only the data strictly necessary to provide the features you choose to use:

### A. Account & Profile Information
- **Google Account Authentication:** Name, email address, and unique Firebase User ID (`uid`) via Google Sign-In and Firebase Authentication.
- **Profile Preferences:** Optional phone number, display name, preferred language (e.g., English, Hindi, Telugu, Tamil, Kannada, Malayalam), timezone (e.g., `Asia/Kolkata`), theme mode, and notification preferences stored in Cloud Firestore and encrypted/isolated app DataStore preferences.

### B. User-Generated & Captured Content
- **Life Vault Documents:** Titles, categories, tags, extracted text, reference URLs, AI-generated summaries, and extracted dates from PDFs, photos, camera scans, links, and notes you explicitly upload or share into ORIVELLE.
- **Life Planner & Actions:** Tasks, checklists, due dates, reminders, notes, and pending/approved action suggestions.
- **Life Intelligence Conversations:** Prompts you send to ORIVELLE Assistant and replies grounded in your personal Vault items.
- **Life Circles (Optional Sharing):** Circle names, descriptions, invite codes, member labels, member User IDs, and shared checklist items when you explicitly create or join a Circle.

### C. Diagnostics & Abuse Prevention
- **Firebase App Check:** Device attestation / reCAPTCHA signals used strictly to protect backend Cloud Firestore and Gemini AI endpoints against unauthorized abuse.

## 3. How We Use Your Information & AI Processing

- **Core Functionality:** Syncing your Vault documents, tasks, reminders, notes, notifications, and Circles across your sessions.
- **AI Document Intelligence & Assistant:** Content you explicitly analyze or ask about is sent securely over TLS via Firebase AI Logic to Gemini models solely to generate summaries, extract dates/suggested actions, and answer your personal questions.
- **Approval-First Architecture:** ORIVELLE never automatically creates tasks or reminders from your documents without your explicit confirmation.
- **No Advertising & No Model Training Resale:** ORIVELLE displays no third-party ads and never sells or shares your personal documents with data brokers or advertisers.

## 4. Storage, Backup & Security Measures

- **Encryption in Transit & At Rest:** All network communication uses HTTPS/TLS. Cloud Firestore encrypts data at rest and enforces per-user security rules (`request.auth.uid == userId`).
- **Media & Storage Permissions:** ORIVELLE uses Android's zero-permission Photo Picker and Storage Access Framework (`OpenDocument` / `CreateDocument`) rather than broad device storage permissions.
- **Device Backups:** Sensitive local auth/token stores, reminder schedules, and temporary exported files are excluded from Android cloud backups and device transfers via `backup_rules.xml` and `data_extraction_rules.xml`.

## 5. Your Rights: Export & Permanent Deletion

- **Data Export:** Inside the app, go to **Profile & Settings → Privacy, Storage & Data Export → Export All Personal Data (JSON)** to copy or download all your records.
- **In-App Account Deletion:** Go to **Profile & Settings → Delete Account & All Data**, type `DELETE`, and confirm (completing recent Google re-authentication if prompted). This permanently deletes your Firebase Authentication account, Cloud Firestore records (`users/{uid}` and all subcollections), owned Life Circles, Circle memberships, and local app preferences/schedules.
- **Web Deletion Request:** Users who no longer have the app installed can submit a deletion request via our hosted Account Deletion page (`account-deletion.html` URL configured in Google Play Console).

## 6. Children's Privacy

ORIVELLE is a general productivity platform and is not directed at children under the age of 13 (or the applicable digital consent age in your jurisdiction).

## 7. Contact Information

Before publishing to Google Play Store, replace the placeholder contact email below with your monitored support email address:

- **Developer / Support Email:** `support@orivelle.example` *(replace with your real monitored support email prior to Play Console submission)*
