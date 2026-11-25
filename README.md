# 💬 PingRoom — Firebase Spark Free-Tier Architecture & Deployment Guide

A native Android messaging and calling application built in Kotlin with **Jetpack Compose**, **Material 3**, **MVVM + Coroutines & Flow**, **Firebase Spark (Free-Tier)** (Auth, Firestore, Realtime Database, Storage), and **WebRTC** for real-time 1-to-1 HD voice & video calls.

Strictly engineered to operate with **zero paid Firebase services**, **zero backend servers**, and **zero Cloud Functions**.

---

## ⚡ 1. Spark Free-Tier Architecture Highlights

To strictly honor Firebase's Spark (Free) plan limits (50k reads/day, 20k writes/day for Firestore):

1. **Presence & Typing via Realtime Database (RTDB):**
   - User online/offline state and last-seen timestamps are managed via RTDB (`/status/{uid}`) using `.info/connected` and native `onDisconnect()` handlers.
   - Ephemeral typing indicators are stored at `/typing/{chatId}/{uid}` and auto-removed on disconnect.
   - **Cost Savings:** Eliminates thousands of Firestore document writes per user session, keeping Firestore writes far below the Spark 20,000 writes/day quota.

2. **Atomic Friend System:**
   - **Unique Friend Codes:** Deterministic `/friend_codes/{code}` lookup with Firestore Transaction guarantees unique codes (e.g. `PR-7K9A2X`) without a server-side generator.
   - **QR Invitations:** Deep link invitation tokens (`pingroom://invite/{code}`).
   - **Friend Requests:** Request lifecycle (`PENDING` -> `ACCEPTED` / `REJECTED`) secured by Firestore rules.
   - **Blocked Users:** Local and remote enforcement preventing messaging and calling.

3. **Disappearing Messages (Client-Side Best-Effort Cleanup):**
   - Each message stores `createdAt` and `expiresAt` (e.g., 24h, 7d, 90d).
   - Chat queries and UI flows filter `expiresAt == null || expiresAt > currentTimeMillis()`.
   - Authorized participants perform best-effort batch garbage collection when opening a conversation.
   - *Limitation Disclosure:* Documented as client-side best effort since automated microsecond cron deletion requires paid Cloud Functions/Scheduler.

4. **WebRTC Video & Voice Calling:**
   - Peer-to-peer 1-to-1 HD video and audio calling with adaptive bitrates.
   - Signaling uses Firestore `/calls/{callId}` document (~4-6 writes per call).
   - Public Google STUN server (`stun:stun.l.google.com:19302`) with configurable TURN placeholder.

5. **Security & Notifications:**
   - No private keys or service account secrets inside the APK.
   - Fallback to real-time Firestore/RTDB listeners and Android in-app notifications.

---

## 🛠️ 2. Tech Stack

- **UI:** Jetpack Compose + Material 3 (WhatsApp Dark signature theme)
- **Architecture:** MVVM + Clean Architecture + Repository Pattern
- **Async & Reactive:** Kotlin Coroutines, StateFlow, callbackFlow
- **Authentication:** Firebase Auth (Email/Password with Verification Gate & Google Sign-In)
- **Database:** Cloud Firestore (documents) + Firebase Realtime Database (presence)
- **Storage:** Firebase Cloud Storage with strict client-side compression (`MediaCompressor`)
- **Calling:** WebRTC (`stream-webrtc-android:1.2.2`)
- **Image Loading:** Coil Compose

---

## 🚀 3. Firebase Setup & Deployment

### Step 1: Create a Firebase Project
1. Go to the [Firebase Console](https://console.firebase.google.com/).
2. Create a project on the **Spark (Free)** plan.
3. Add an Android app with package name: `com.example.pingroom`.

### Step 2: Add `google-services.json`
Place your `google-services.json` in `app/google-services.json`.

### Step 3: Enable Authentication
In the Firebase Console under **Build → Authentication**:
1. Enable **Email/Password** (with email verification).
2. Enable **Google**. Set SHA-1 fingerprint obtained via `./gradlew signingReport`.

### Step 4: Deploy Security Rules
Deploy both rules files to your Firebase Spark project:
```bash
# Deploy Cloud Firestore rules
firebase deploy --only firestore:rules

# Deploy Realtime Database rules
firebase deploy --only database
```

---

## 🔒 4. Security Rules Summary

### Cloud Firestore (`firestore.rules`)
- `/users/{userId}`: Public read for user discovery; write strictly locked to `request.auth.uid == userId`.
- `/users/{userId}/friends/{friendUid}`: Accessible only to the involved friends.
- `/friend_codes/{code}`: Atomic create-if-not-exists rule; immutable once claimed.
- `/friend_requests/{requestId}`: Readable and manageable only by sender and receiver.
- `/chats/{chatId}` & `/messages/{messageId}`: Readable and writable only by authorized participants.
- `/calls/{callId}`: Accessible only to caller and receiver.

### Realtime Database (`database.rules.json`)
```json
{
  "rules": {
    "status": {
      "$uid": {
        ".read": "auth != null",
        ".write": "auth != null && auth.uid === $uid"
      }
    },
    "typing": {
      "$chatId": {
        ".read": "auth != null",
        "$uid": {
          ".write": "auth != null && auth.uid === $uid"
        }
      }
    }
  }
}
```

---

## 🧪 5. Testing & Verification

Run the unit test suite:
```bash
./gradlew testDebugUnitTest
```

Build the debug APK:
```bash
./gradlew assembleDebug
```
