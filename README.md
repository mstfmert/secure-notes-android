# Secure Notes for Android

[![CI](https://github.com/mstfmert/secure-notes-android/actions/workflows/ci.yml/badge.svg)](https://github.com/mstfmert/secure-notes-android/actions/workflows/ci.yml)
![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)
![minSdk](https://img.shields.io/badge/minSdk-26-3DDC84?logo=android&logoColor=white)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

A privacy-first notes app written in **native Kotlin and Jetpack Compose**. Notes live in an
encrypted database that only this device can open, and they can be shared with a phone next to
you **without the internet**, end-to-end encrypted with X25519 key agreement and AES-256-GCM,
with Signal-style safety numbers to rule out a man in the middle.

I built it as a compact, fully tested reference for the things Android roles keep asking about:
Compose, MVVM, Coroutines/Flow, Hilt, Room, the Android Keystore, applied cryptography,
peer-to-peer connectivity, WorkManager and CI.

<p align="center">
  <img src="docs/screenshots/list.png" width="19%" alt="Notes list with self-destruct timers" />
  <img src="docs/screenshots/editor.png" width="19%" alt="Note editor with timer options" />
  <img src="docs/screenshots/share.png" width="19%" alt="Nearby share discovery" />
  <img src="docs/screenshots/session.png" width="19%" alt="Encrypted session with safety number" />
  <img src="docs/screenshots/identity.png" width="19%" alt="Identity key and trusted devices" />
</p>

<sub>Screenshots from a Pixel 7 emulator (Android 16). The session screen needs two physical
phones, so it was rendered from the real `NearbyShareScreen` composable with freshly generated keys.</sub>

## Features

- **Encrypted at rest** - Room on top of **SQLCipher** (AES-256, per-page HMAC). The 256-bit
  database key is random and wrapped by a non-exportable **Android Keystore** key.
- **Offline nearby sharing** - **Google Nearby Connections** (Bluetooth, BLE, Wi-Fi Direct) with
  an app-level **end-to-end encryption** layer that does not trust the transport.
- **Key verification** - 60-digit **safety numbers**, a list of trusted devices, and a warning
  when a verified name shows up with a different identity key.
- **Self-destructing notes** - 1 hour, 1 day or 7 days; a periodic **WorkManager** job deletes
  expired notes from disk even if the app is never opened again.
- **Screen security** - `FLAG_SECURE` on by default (no screenshots, hidden in Recents);
  backups and device-to-device transfer are disabled.
- Search, Material 3 with dynamic color, edge-to-edge, dark theme.

## Tech stack

| Area | Choice |
| --- | --- |
| Language / UI | Kotlin 2.4, Jetpack Compose, Material 3, Navigation Compose (type-safe routes) |
| Architecture | MVVM, unidirectional data flow, `StateFlow`, repository pattern |
| Async | Kotlin Coroutines and Flow |
| DI | Hilt (including `@HiltWorker` and `@HiltViewModel`) |
| Storage | Room 2.8 + SQLCipher 4, SharedPreferences for non-secret settings |
| Keys | Android Keystore (AES-256-GCM, non-exportable) |
| Crypto | X25519 (Tink), HKDF-SHA256 (RFC 5869, own implementation), AES-256-GCM (JCA) |
| P2P | Google Play services Nearby Connections, `P2P_POINT_TO_POINT` |
| Background | WorkManager periodic work with constraints and backoff |
| Tests | JUnit 4, Truth, Turbine, coroutines-test, Robolectric, Compose UI Test, AndroidX Test |
| Build / CI | Gradle 9 (Kotlin DSL, version catalog), AGP 9, KSP, GitHub Actions with an emulator job |

## Architecture

```mermaid
flowchart TB
    subgraph UI["UI layer (Jetpack Compose)"]
        NS[NotesScreen] --> NVM[NotesViewModel]
        ES[NoteEditorScreen] --> EVM[NoteEditorViewModel]
        SS[NearbyShareScreen] --> SVM[NearbyShareViewModel]
        IS[IdentityScreen] --> IVM[IdentityViewModel]
    end

    subgraph Domain["Domain / data layer"]
        NR[NoteRepository]
        PR[PeerRepository]
        SM[ShareSessionManager]
        SET[SettingsRepository]
    end

    subgraph Security["Security"]
        IKP[IdentityKeyProvider<br/>X25519 identity]
        WSS[WrappedSecretStore]
        KW[AndroidKeystoreKeyWrapper<br/>AES-256-GCM, non-exportable]
        SC[SecureChannel<br/>X25519 + HKDF + AES-GCM]
    end

    subgraph Infra["Infrastructure"]
        DB[(Room + SQLCipher)]
        NC[NearbyConnectionsTransport]
        WM[ExpiredNotesCleanupWorker<br/>WorkManager]
    end

    NVM --> NR
    EVM --> NR
    SVM --> SM
    IVM --> PR & IKP & SET
    SM --> SC & NR & PR & IKP
    SM -->|PeerTransport| NC
    NR & PR --> DB
    DB -. "key unwrapped by" .-> WSS
    IKP --> WSS --> KW
    WM --> NR
```

- **Screens are stateless.** Each `*Route` collects a `StateFlow` from its ViewModel and passes
  plain state and callbacks to a `*Screen` composable, which is what the UI tests render.
- **`PeerTransport` is an interface.** The production implementation is Nearby Connections; the
  tests plug in an in-memory pair so two real `ShareSessionManager`s can talk to each other on the JVM.
- **Everything time-based goes through `Clock`**, so expiry and cleanup are deterministic in tests.

## Security design

### Threat model

| In scope | Out of scope |
| --- | --- |
| Lost or stolen phone that is locked or powered off, or an attacker copying the app's files | A compromised OS, a rooted device or malware with accessibility rights |
| Someone nearby sniffing, injecting or replaying Bluetooth / Wi-Fi traffic | Users who skip the safety-number check (trust on first use only) |
| A man in the middle during the nearby exchange | Hiding *that* two devices talked, and the display names they advertise |
| Screenshots, the Recents preview and cloud backups leaking content | Side channels and hardware attacks on the TEE/StrongBox |

### Data at rest

1. On first launch the app generates a random **32-byte database key** with `SecureRandom`.
2. The key is encrypted with an **AES-256-GCM key in the Android Keystore**
   (`AndroidKeystoreKeyWrapper`, random IV per wrap, key material never leaves secure hardware)
   and stored in `noBackupFilesDir` with an `AtomicFile`.
3. Room opens the database through SQLCipher's `SupportOpenHelperFactory`. Because the key is
   already uniformly random it is passed as a **raw key** (`x'…'`), which skips SQLCipher's
   password KDF (PBKDF2, 256k iterations) and saves about a second on every cold start.
4. The long-term **X25519 identity private key** is stored the same way (the Keystore cannot hold
   X25519 keys on every API level, so it guards the key instead).
5. `allowBackup="false"` and `data_extraction_rules.xml` exclude everything: a backup would be
   useless anyway, because the Keystore key cannot be exported to another device.

An instrumented test (`EncryptedDatabaseTest`) checks on a real device that the database file does
not start with the SQLite header, does not contain the plaintext, and cannot be opened with a
wrong key.

### Nearby exchange: handshake and transport encryption

```mermaid
sequenceDiagram
    participant A as Device A
    participant N as Nearby Connections (untrusted)
    participant B as Device B
    A->>N: advertise / discover, connect
    N->>B: connection request (both sides auto-accept)
    A->>B: Hello { identityKey I_A, ephemeralKey E_A, name }
    B->>A: Hello { identityKey I_B, ephemeralKey E_B, name }
    Note over A,B: role A = lower identity key (no initiator needed)<br/>ikm = DH(eA,EB) ‖ DH(iA,EB) ‖ DH(eA,IB)<br/>salt = SHA-256(E_A ‖ E_B)<br/>k_AB ‖ k_BA = HKDF-SHA256(ikm, salt, "SecureNotes/v1/session", 64)
    Note over A,B: both screens show the same 60-digit safety number<br/>derived from I_A and I_B; users compare and tap "verified"
    A->>B: [v1][0x02][seq][nonce][AES-256-GCM(k_AB, note JSON, aad = header)]
    B->>A: [v1][0x02][seq][nonce][AES-256-GCM(k_BA, ack JSON, aad = header)]
```

- **Key agreement** - three X25519 agreements, as in X3DH / Noise KK: the ephemeral-ephemeral term
  gives **forward secrecy** (ephemeral private keys are wiped right after the session keys exist);
  the two identity-ephemeral terms bind both identity keys, so only the holders of the identity
  private keys can compute the session keys (implicit mutual authentication).
- **Directional keys** - separate keys for A to B and B to A, so a frame cannot be reflected
  back to its sender.
- **AEAD framing** - AES-256-GCM with a fresh 96-bit random nonce per frame. The 10-byte header
  (version, type, 64-bit sequence number) is the associated data, so it cannot be changed.
- **Replay protection** - sequence numbers must strictly increase per direction.
- **Fail closed** - any frame that fails decoding or authentication ends the session; nothing is stored.
- **Input checks** - wrong key lengths, low-order X25519 points (all-zero shared secret),
  reflected identity keys and unknown protocol versions are rejected.
- **Safety numbers** - `SHA-512` iterated 5,200 times over the sorted identity keys, cut into
  twelve 5-digit groups. Identical on both phones regardless of who connected first.
- **Trust states** - `New`, `Unverified`, `Verified`, and `KeyChanged` when a display name that
  was verified before arrives with a different identity key.

Nearby Connections already encrypts its own link (UKEY2), but the app does not rely on it: the
transport only ever sees public keys and AES-GCM ciphertext.

### Known limitations

- Without comparing safety numbers, the first exchange is trust-on-first-use.
- Display names and the Hello message (public keys only) are visible to nearby devices.
- The app has no app-level lock yet; it relies on the device lock screen (see the roadmap).
- Notes are limited to about 30 KB per share (one Nearby `BYTES` payload).
- This is a portfolio project and has not had an external security audit.

## Testing

**92 automated tests**: 84 on the JVM and 8 on a device or emulator.

| Suite | Runs on | What it covers |
| --- | --- | --- |
| `HkdfTest`, `X25519KeyPairTest` | JVM | RFC 5869 and RFC 7748 test vectors, low-order point rejection |
| `AeadCipherTest`, `SessionKeysTest`, `SafetyNumberTest` | JVM | Tampering, wrong AAD/key, forward secrecy, MITM key substitution, reflection |
| `SecureChannelTest` | JVM | Wire format, replay and header tampering, malformed frames |
| `ShareSessionManagerTest` | JVM | Two real session managers over an in-memory transport: handshake, encrypted transfer, ack, trust states, tampering on the wire |
| `NotesViewModelTest`, `NoteEditorViewModelTest` | JVM | State, search, expiry rules (Turbine, coroutines-test) |
| `NoteDaoTest`, `PeerRepositoryTest` | Robolectric | Room queries, ordering, search, expiry deletion |
| `ExpiredNotesCleanupWorkerTest` | Robolectric | Worker result and unique periodic scheduling (WorkManager testing) |
| `WrappedSecretStoreTest` | Robolectric | Secret creation, reuse, only wrapped bytes on disk |
| `NotesScreenTest`, `NoteEditorScreenTest`, `SessionSectionTest` | Robolectric | Compose UI tests |
| `EncryptedDatabaseTest` | Device | Real SQLCipher: file is not plaintext, wrong key fails |
| `AndroidKeystoreKeyWrapperTest` | Device | Real Keystore: round trip, fresh IV, tamper detection, key not exportable |
| `CreateNoteEndToEndTest` | Device | Compose UI to SQLCipher through the real Hilt graph |

CI (`.github/workflows/ci.yml`) builds the app, runs the JVM tests and lint on every push and
pull request, then runs the instrumented tests on an API 34 emulator.

## Build and run

Requirements: **JDK 17+** and the Android SDK with **platform 37.2**
(`sdkmanager "platforms;android-37.2"`, or Android Studio's SDK Manager). Android Studio is optional.

```bash
git clone https://github.com/mstfmert/secure-notes-android.git
cd secure-notes-android

./gradlew assembleDebug            # APK in app/build/outputs/apk/debug/
./gradlew testDebugUnitTest        # JVM + Robolectric + Compose UI tests
./gradlew connectedDebugAndroidTest  # needs a running emulator or device
./gradlew installDebug             # install on a connected device
```

On Windows use `gradlew.bat` (or `.\gradlew` in PowerShell). If Gradle cannot find the SDK,
create `local.properties` with `sdk.dir=C:/path/to/Android/Sdk` (it is git-ignored).

To try nearby sharing you need two phones with Google Play services: open a note, tap the share
icon, choose **Be visible** on one phone and **Find devices** on the other, compare the safety
number, then send.

## Project structure

```
app/src/main/java/io/github/mstfmert/securenotes/
├── core/        Clock, hex helpers, coroutine scope qualifier
├── crypto/      HKDF, AES-GCM, X25519 key pairs, session key derivation, safety numbers
├── security/    Android Keystore wrapper, wrapped secret store, identity key provider
├── data/        Domain models, repositories, Room entities/DAOs, SQLCipher database
├── share/       ShareSessionManager, wire protocol (Frame, SecureChannel), transports
├── work/        Expired-notes cleanup worker and scheduler
├── di/          Hilt modules
└── ui/          Compose screens, ViewModels, theme, navigation
```

## Roadmap

- Biometric app lock with a Keystore key bound to user authentication
- Encrypted export and import with a user password (Argon2id)
- Attachments over Nearby `FILE` payloads with streaming AES-GCM
- Wycheproof test vectors for the AEAD and X25519 code paths

## License

[MIT](LICENSE)
