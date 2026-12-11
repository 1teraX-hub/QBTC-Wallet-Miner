# QBTC Native App v0.7 — implementation status

## Included
- Android Studio project with Kotlin UI.
- NDK/CMake C++ SHA-256 proof-of-work implementation.
- JNI bridge to native mining function.
- Explicit Start/Stop controls.
- Foreground service and persistent notification.
- Node template fetch and candidate submission to the existing QBTC local prototype.
- Live hashrate, total hashes and accepted block counters.
- Wallet milestone placeholder; no key generation or transaction signing.

## Important limitations
- This is source code for an Android APK build, not a compiled/signed APK.
- It connects to the existing local prototype HTTP API; it is not a production network.
- It currently has no thermal-sensor polling or battery safeguards. Do not run unattended; stop if warm/hot.
- The app uses a partial wake lock only while mining is explicitly active.
- The native SHA-256 header serialization must be checked against the Python prototype before any consensus-critical use.
- The next wallet milestone must integrate audited NIST FIPS 204 ML-DSA-65, address encoding, UTXO transaction signing and encrypted key backup. Do not store real funds in this prototype.

## Build
Open `android/` in Android Studio with Android SDK 35, NDK and CMake 3.22.1 installed. Build > Build Bundle(s) / APK(s) > Build APK(s).
