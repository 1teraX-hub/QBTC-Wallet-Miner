# QBTC Android Wallet + Native Miner v0.8 (source)

This source package adds an experimental ML-DSA-65 test wallet to the QBTC native miner Android Studio project.

### Build
Open `android/` in Android Studio with Android SDK 35, NDK and CMake 3.22.1. Gradle downloads Bouncy Castle `bcprov-jdk18on:1.87`. Build > Build APK(s).

### Wallet functions
- Generate ML-DSA-65 key pair using Bouncy Castle.
- Display a prototype test address and encoded public key.
- Encrypt private key bytes using AES-GCM; AES key stored in Android Keystore.
- Sign and verify a local self-test message.

### Limitations
No production QBTC address format, transaction signing/broadcast, UTXO balance, recovery backup or audit. Do not use real funds. Existing native miner still connects to the local prototype node. This is source code, not a compiled APK.

### Optional phone-only cloud build
The repository includes `.github/workflows/build-apk.yml`. Push this project to a GitHub repository, then open Actions > Build QBTC Android APK > Run workflow. Download the `QBTC-wallet-miner-debug` artifact after the workflow succeeds. This cloud build is not signed for production distribution.
