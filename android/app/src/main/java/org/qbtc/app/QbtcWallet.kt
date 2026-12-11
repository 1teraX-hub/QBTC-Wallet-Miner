package org.qbtc.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.bouncycastle.jce.provider.BouncyCastleProvider
import org.bouncycastle.jcajce.spec.MLDSAParameterSpec
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Security
import java.security.Signature
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Experimental QBTC test wallet.
 *
 * ML-DSA-65 is real FIPS 204 signing via Bouncy Castle. The derived address is
 * only a prototype display identifier; it is NOT a consensus address format.
 * No transaction signing/broadcast is enabled.
 */
class QbtcWallet(context: Context) {
    private val prefs = context.getSharedPreferences("qbtc_wallet_v08", Context.MODE_PRIVATE)
    private val alias = "qbtc_wallet_aes_gcm_v08"

    init {
        if (Security.getProvider("BC") == null) Security.addProvider(BouncyCastleProvider())
    }

    data class WalletInfo(val address: String, val publicKeyHex: String)

    fun hasWallet(): Boolean = prefs.contains("private_ciphertext") && prefs.contains("public_key")

    fun createWallet(): WalletInfo {
        check(!hasWallet()) { "A wallet already exists on this installation." }
        val generator = KeyPairGenerator.getInstance("MLDSA", "BC")
        generator.initialize(MLDSAParameterSpec.ml_dsa_65)
        val pair = generator.generateKeyPair()
        persist(pair)
        return info(pair)
    }

    fun loadWallet(): WalletInfo {
        val pubBytes = Base64.decode(prefs.getString("public_key", null)
            ?: throw IllegalStateException("No wallet exists yet."), Base64.NO_WRAP)
        val publicKey = KeyFactory.getInstance("MLDSA", "BC")
            .generatePublic(X509EncodedKeySpec(pubBytes))
        return WalletInfo(addressFor(pubBytes), pubBytes.toHex())
    }

    fun signAndVerifyLocalTest(message: ByteArray): Boolean {
        val privateBytes = decryptPrivate(
            Base64.decode(prefs.getString("private_ciphertext", null)
                ?: throw IllegalStateException("No wallet exists yet."), Base64.NO_WRAP),
            Base64.decode(prefs.getString("gcm_iv", null)
                ?: throw IllegalStateException("Wallet data is incomplete."), Base64.NO_WRAP)
        )
        val privateKey = KeyFactory.getInstance("MLDSA", "BC")
            .generatePrivate(PKCS8EncodedKeySpec(privateBytes))
        val pubBytes = Base64.decode(prefs.getString("public_key", null)!!, Base64.NO_WRAP)
        val publicKey = KeyFactory.getInstance("MLDSA", "BC")
            .generatePublic(X509EncodedKeySpec(pubBytes))

        val signer = Signature.getInstance("MLDSA", "BC")
        signer.initSign(privateKey)
        signer.update(message)
        val signature = signer.sign()

        val verifier = Signature.getInstance("MLDSA", "BC")
        verifier.initVerify(publicKey)
        verifier.update(message)
        return verifier.verify(signature)
    }

    private fun persist(pair: KeyPair) {
        val ivAndCiphertext = encryptPrivate(pair.private.encoded)
        prefs.edit()
            .putString("public_key", Base64.encodeToString(pair.public.encoded, Base64.NO_WRAP))
            .putString("private_ciphertext", Base64.encodeToString(ivAndCiphertext.second, Base64.NO_WRAP))
            .putString("gcm_iv", Base64.encodeToString(ivAndCiphertext.first, Base64.NO_WRAP))
            .apply()
    }

    private fun info(pair: KeyPair): WalletInfo {
        val pub = pair.public.encoded
        return WalletInfo(addressFor(pub), pub.toHex())
    }

    private fun addressFor(encodedPublicKey: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(encodedPublicKey)
        // Display-only identifier pending QBTC consensus address specification.
        return "qbtc-test1" + digest.copyOfRange(0, 20).toHex()
    }

    private fun getOrCreateAesKey(): SecretKey {
        val ks = java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = ks.getKey(alias, null) as? SecretKey
        if (existing != null) return existing
        val kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        kg.init(KeyGenParameterSpec.Builder(
            alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)
            .build())
        return kg.generateKey()
    }

    private fun encryptPrivate(plain: ByteArray): Pair<ByteArray, ByteArray> {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateAesKey())
        return Pair(cipher.iv, cipher.doFinal(plain))
    }

    private fun decryptPrivate(ciphertext: ByteArray, iv: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateAesKey(), GCMParameterSpec(128, iv))
        return cipher.doFinal(ciphertext)
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
}
