# Cryptography references

- NIST FIPS 204: ML-DSA standard (the signature algorithm selected for QBTC).
- Android Keystore API documentation: https://developer.android.com/reference/android/security/keystore/KeyGenParameterSpec
- Bouncy Castle Java downloads and version 1.87: https://www.bouncycastle.org/download/bouncy-castle-java/
- Bouncy Castle ML-DSA package documentation: https://downloads.bouncycastle.org/java/docs/bcprov-jdk15to18-javadoc/org/bouncycastle/pqc/crypto/mldsa/package-summary.html

This project uses Bouncy Castle's Java provider for ML-DSA-65. Device-native Android Keystore ML-DSA support is hardware/OS-dependent and is not assumed.
