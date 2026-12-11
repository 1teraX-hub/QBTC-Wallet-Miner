# QBTC Wallet v0.8 — Test wallet implementation

## Implemented in source
- Bouncy Castle Java 1.87 provider.
- ML-DSA-65 (FIPS 204) keypair generation.
- X.509 public key display.
- AES-GCM encryption of PKCS#8 private key bytes.
- AES key generated and retained in Android Keystore.
- ML-DSA signing and verification self-test.
- Prototype address display: `qbtc-test1` + first 20 bytes of SHA-256(X.509 public key).

## Not implemented / not safe to claim
- This displayed identifier is NOT the final QBTC consensus address format.
- No transaction serialization, UTXO model, transaction signing or network broadcast.
- No seed phrase / recovery export. Key loss is permanent if app data or Keystore key is lost.
- No independent cryptographic audit or Android device compatibility test.
- No balance query; wallet does not hold real coins.

## Build
Open `android/` in Android Studio. Install SDK 35, NDK and CMake 3.22.1. Gradle resolves `org.bouncycastle:bcprov-jdk18on:1.87`. Build a debug APK. Test key generation and signature self-test on device before proceeding.

## Security caveat
The private key is encrypted at rest with AES-GCM and a non-exportable Android Keystore AES key. This does not make the wallet production-ready. Android Keystore hardware backing varies by device; verify device capabilities and threat model before real use.
