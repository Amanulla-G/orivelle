# ORIVELLE — Google Play Store Listing, Compliance & Release Guide

---

## 1. Store Listing Copy

- **App Name (<= 30 chars):** `ORIVELLE` *(8 chars)*
- **Short Description (<= 80 chars):**
  `Capture notices & documents, understand deadlines, approve actions.` *(69 chars)*
- **Category:** Productivity
- **Tags:** Productivity, Organization, Document Scanner, To-Do List, AI Assistant
- **Target Market:** India first (`en-IN`, IST, `+91` phone formatting, support for English, Hindi, Telugu, Tamil, Kannada, Malayalam), followed by global markets.

### Full Description
> **ORIVELLE — Everything connected. Nothing forgotten.**
>
> Important circulars, college announcements, utility bills, receipts, and daily responsibilities shouldn't get buried across WhatsApp chats, downloads folders, and sticky notes.
>
> ORIVELLE connects your personal information workflow in six calm, organized spaces:
>
> • **Life Home:** Your daily command center ("Your day, organized.") showing priorities, upcoming deadlines, scheduled reminders, recent documents, and customizable overview cards.
> • **Life Vault:** Capture PDFs, photos, camera scans, web links, and text notes into an isolated, searchable document library with extracted source text, tags, export tools, and clear summaries.
> • **Life Intelligence (Approval-First AI):** ORIVELLE reads the documents you capture, extracts explicit dates and plain-language summaries, and proposes tasks or reminders—and **always waits for your explicit approval** before adding anything to your planner.
> • **Life Planner:** Manage tasks, checklists, priority levels, monthly calendar agenda views, local device reminders, and pinned quick notes.
> • **Life Actions:** Review, edit, save for later, approve, or dismiss every AI-proposed action with a direct link back to the original source document.
> • **Life Circles:** Coordinate household errands, bills, and shared checklists with family or trusted members using role-scoped permissions and clean leave/revoke controls.
>
> **Privacy & Control First**
> • Your documents, tasks, and notes stay strictly isolated to your Google account.
> • Export your personal data anytime in JSON or plain-text document formats.
> • Permanently delete your account and all cloud/local data directly from Profile & Settings.
> • Zero broad storage permissions needed—ORIVELLE uses Android's built-in Photo Picker and Document Picker.

---

## 2. Visual Assets Specification (Before Play Console Upload)

| Asset | Required Size | Current Status |
| :--- | :--- | :--- |
| App Icon (Adaptive + Play Store 512x512) | 512 x 512 px PNG (32-bit, max 1024 KB) | Adaptive icon configured (`ic_launcher.xml`, `orivelle_icon_fg_1797516508493`) and Play Console asset generated at `play-store/assets/orivelle_icon_512.png` (512x512, 209 KB) |
| Feature Graphic | 1024 x 500 px PNG or JPEG | Generated at `play-store/assets/orivelle_feature_graphic_1024x500.png` (1024x500, 328 KB) |
| Phone Screenshots | 2 to 8 images (min 320 px, max 3840 px, 16:9 or 9:16) | Capture from streaming/local device: Life Home, Universal Capture Preview, Approval Queue, Life Vault Detail, Life Planner Calendar, Life Circles |
| Tablet Screenshots (Recommended) | 7-inch and 10-inch adaptive rail layout | ORIVELLE already adapts to `NavigationRail` at `>= 600.dp` |

---

## 3. Permissions Justification & Play Policy Review

ORIVELLE declares only minimal, strictly justified permissions in `AndroidManifest.xml`:

1. `android.permission.INTERNET` & `ACCESS_NETWORK_STATE` — Required for Google Sign-In, Cloud Firestore sync, and Firebase AI Logic document analysis.
2. `android.permission.POST_NOTIFICATIONS` — Requested at runtime via Compose (`PermissionsScreen`, API 33+) only when user enables scheduled reminders or processing alerts.
3. `android.permission.RECEIVE_BOOT_COMPLETED` — Used solely by `ReminderBootReceiver` to re-register user-scheduled `AlarmManager.setAndAllowWhileIdle(...)` reminders after device reboot.

**Explicitly NOT requested (Google Play Compliant):**
- No `READ_EXTERNAL_STORAGE`, `WRITE_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, or `READ_MEDIA_VIDEO` (uses Android Photo Picker + `OpenDocument` / `CreateDocument`).
- No `SCHEDULE_EXACT_ALARM` / `USE_EXACT_ALARM` (uses battery-friendly inexact `setAndAllowWhileIdle`).
- No `CAMERA` runtime permission declared because ORIVELLE uses `ActivityResultContracts.TakePicture()` delegating to the system camera app via `FileProvider`.

---

## 4. Play Console Declarations (App Content)

- **Ads:** No, my app does not contain ads.
- **Account Deletion URL:** Host `play-store/account-deletion.html` on HTTPS and enter the public URL in Play Console Data Safety.
- **Privacy Policy URL:** Host `play-store/privacy-policy.html` on HTTPS and enter the public URL in Play Console.
- **Data Safety Disclosure:**
  - *Personal info:* Name, Email address, User ID, optional Phone number (collected, encrypted in transit, user can request deletion).
  - *Files and docs / User-generated content:* Captured PDFs/images/notes/tasks (encrypted in transit, isolated per user, exportable & deletable).
  - *App activity / Diagnostics:* Firebase App Check attestation tokens (fraud prevention & security).
  - *Shared with third parties:* Processed via Google Cloud / Firebase & Gemini API solely as data processor to provide core app functionality; never sold or used for advertising.
- **App Access (Play Reviewers):** Sign in using any standard Google account via the **Continue with Google** button on the Welcome screen (create a non-2FA Google test reviewer account in Play Console App Access if needed).
- **Target Audience & Content Rating:** General audience (ages 13+ / Teen+ due to user-uploaded documents & AI chat); complete IARC questionnaire in Play Console.

---

## 5. Release Signing & Signed AAB Generation Instructions

`app/build.gradle.kts` reads release upload signing credentials strictly from environment variables (never hardcoded):

- `KEYSTORE_PATH` (defaults to `${rootDir}/my-upload-key.jks`)
- `STORE_PASSWORD`
- `KEY_PASSWORD`

### Step A: Generate Upload Keystore (Run once locally, store securely outside Git!)
```bash
keytool -genkey -v \
  -keystore my-upload-key.jks \
  -alias upload \
  -keyalg RSA -keysize 2048 -validity 10000
```

### Step B: Configure Firebase Production SHA-1 / SHA-256 & Play App Signing
1. Print your upload key SHA fingerprints:
   ```bash
   keytool -list -v -keystore my-upload-key.jks -alias upload
   ```
2. Add the **Upload Key** SHA-1 & SHA-256 **AND** the **Play App Signing** SHA-1 & SHA-256 (shown in Play Console → Setup → App integrity after first upload) to Firebase Console → Project Settings → Android App (`com.aistudio.orivelle.qrmtvk`) so Google Sign-In (`CredentialManager`) and Firebase App Check verify production builds cleanly.
3. Also register your **Release SHA-256 / App Check provider** (`PlayIntegrityAppCheckProviderFactory` recommended if enrolling Play Integrity, or valid reCAPTCHA site key matching `R.string.recaptcha_site_key` in Firebase Console App Check).

### Step C: Build Signed Release AAB
```bash
export KEYSTORE_PATH="/secure/path/to/my-upload-key.jks"
export STORE_PASSWORD="<your-keystore-password>"
export KEY_PASSWORD="<your-key-password>"
./gradlew :app:bundleRelease
```
Signed output bundle: `app/build/outputs/bundle/release/app-release.aab`.

Verify the signature before uploading to Google Play Console:
```bash
jarsigner -verify -verbose -certs app/build/outputs/bundle/release/app-release.aab
```

---

## 6. Final Pre-Submission Checklist

- [ ] Replace `support@orivelle.example` in `PRIVACY_POLICY.md`, `privacy-policy.html`, and `account-deletion.html` with your monitored support email.
- [ ] Host `privacy-policy.html` and `account-deletion.html` at public HTTPS URLs.
- [ ] Add Release Upload Key + Play App Signing SHA-1 & SHA-256 to Firebase Console and confirm `default_web_client_id` / Google Sign-In works on a release APK/AAB test track.
- [ ] Confirm Firebase App Check provider (`Recaptcha` or Play Integrity) is active for the `release` build in Firebase Console.
- [ ] Capture phone + 7"/10" tablet screenshots on a real device/emulator and upload alongside `play-store/assets/orivelle_icon_512.png` and `play-store/assets/orivelle_feature_graphic_1024x500.png` to Google Play Console.
- [ ] Deploy `./gradlew :app:bundleRelease` (signed) to **Internal Testing** track first and verify Google Sign-In, Capture + AI Summary, Approval Queue, Scheduled Reminder, Document Edit/Export, and Delete Account (including recent-login re-authentication) on a real Android device.
