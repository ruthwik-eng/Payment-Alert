# Payment Alert

An Android app that listens for notifications from UPI payment apps (Google Pay, PhonePe, Paytm) and **speaks the payment amount aloud** using Sarvam AI's text-to-speech API — e.g. *"Payment received of ₹500"* — the moment a credit notification lands.

---

## What the app does

1. Registers a `NotificationListenerService` that receives every status-bar notification.
2. Filters to only three UPI package names (GPay, PhonePe, Paytm).
3. Combines the notification title + text and checks for **received / credited** keywords while excluding **sent / debited / paid-to** keywords.
4. Extracts the rupee amount from the notification text (regex `₹|Rs.|INR`).
5. Calls the **Sarvam AI TTS API** to synthesise `"Payment received of ₹<amount>"` (or `"Payment received"` if no amount is found) into WAV audio, then plays it via `MediaPlayer`.
6. **Falls back silently to a tone beep** if the network is unavailable, the API key is missing/invalid, or Sarvam returns an error — so the app is never silent.
7. Stores the last 50 captured notification payloads in a debug log viewable inside the app.

---

## Setup — two things required

### 1. Notification access (mandatory)

Android does **not** allow apps to request `BIND_NOTIFICATION_LISTENER_SERVICE` at runtime. You must grant it yourself:

1. Install and open the app.
2. Tap **Enable Notification Access**.
3. Find **Payment Alert** in the list and toggle it on.
4. Confirm the system dialog.

The status indicator at the top of the app turns green once access is granted.

### 2. Sarvam AI API key (for spoken alerts)

Without a key the app still works — it just beeps instead of speaking.

1. Create a free account at [https://console.sarvam.ai](https://console.sarvam.ai) and copy your API key.
2. Open `local.properties` (in the project root — **never committed to git**) and replace the placeholder:
   ```
   sarvamApiKey=YOUR_REAL_KEY_HERE
   ```
3. Rebuild: `./gradlew assembleDebug` and reinstall the APK.

> `local.properties` is listed in `.gitignore`. The key is injected into the app at build time as `BuildConfig.SARVAM_API_KEY` and is never stored in source code.

---

## Tuning the keyword lists

> **Important:** GPay, PhonePe, and Paytm's notification wording is **not publicly documented**. The exact strings vary by app version, account type, language, and transaction type.

The debug log inside the app captures the raw `android.title` and `android.text` from every UPI notification. Use it to:

1. Trigger a few real transactions (send ₹1 to a friend, have them send ₹1 back).
2. Open the app and tap **Refresh** to see what text arrived.
3. Edit [`PaymentNotificationListener.kt`](app/src/main/java/com/example/paymentalert/PaymentNotificationListener.kt) — adjust `receivedKeywords` and `ignoreKeywords` to match what you see.
4. Rebuild and reinstall.

---

## Voice / language customisation

Edit [`SarvamTtsClient.kt`](app/src/main/java/com/example/paymentalert/SarvamTtsClient.kt) to change the speaker or language:

| Field | Options |
|-------|---------|
| `speaker` | **Male:** `shubh` (default), `aditya`, `rahul`, `rohan` · **Female:** `ritu`, `priya`, `neha`, `pooja` |
| `target_language_code` | `en-IN` (default), `hi-IN`, `ta-IN`, `bn-IN`, `te-IN`, `mr-IN`, `gu-IN`, `kn-IN`, `ml-IN`, `od-IN` |

Full voice list: [docs.sarvam.ai](https://docs.sarvam.ai/api-reference/text-to-speech)

---

## Platform support

This app works on **Android only** (minSdk 24 / Android 7.0+). `NotificationListenerService` is an Android-specific API with no iOS equivalent.

---

## Building & sideloading

```bash
# Build
./gradlew assembleDebug

# Sideload over USB (USB debugging must be enabled on the phone)
adb install app/build/outputs/apk/debug/app-debug.apk
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`
