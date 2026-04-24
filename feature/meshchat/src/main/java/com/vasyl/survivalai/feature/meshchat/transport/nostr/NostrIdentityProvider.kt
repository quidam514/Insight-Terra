package com.vasyl.survivalai.feature.meshchat.transport.nostr

import android.content.Context
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton

data class NostrIdentity(
    val privateKeyHex: String,
    val publicKeyHex: String,
)

@Singleton
class NostrIdentityProvider @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val sharedPreferences by lazy {
        context.getSharedPreferences(identityPrefsName, Context.MODE_PRIVATE)
    }

    val currentIdentity: NostrIdentity by lazy {
        sharedPreferences.getString(privateKeyPref, null)
            ?.takeIf(NostrCrypto::isValidPrivateKey)
            ?.let { privateKeyHex ->
                NostrIdentity(
                    privateKeyHex = privateKeyHex,
                    publicKeyHex = NostrCrypto.derivePublicKey(privateKeyHex),
                )
            }
            ?: generateAndPersistIdentity()
    }

    fun deriveGeohashIdentity(geohash: String): NostrIdentity {
        val seed = getOrCreateDeviceSeed()
        val geohashBytes = geohash.encodeToByteArray()
        repeat(10) { iteration ->
            val candidate = candidateKey(seed, geohashBytes, iteration)
            if (NostrCrypto.isValidPrivateKey(candidate)) {
                return NostrIdentity(
                    privateKeyHex = candidate,
                    publicKeyHex = NostrCrypto.derivePublicKey(candidate),
                )
            }
        }
        val fallback = java.security.MessageDigest.getInstance("SHA-256")
            .digest(seed + geohashBytes)
            .toHexString()
        val privateKeyHex = if (NostrCrypto.isValidPrivateKey(fallback)) {
            fallback
        } else {
            currentIdentity.privateKeyHex
        }
        return NostrIdentity(
            privateKeyHex = privateKeyHex,
            publicKeyHex = NostrCrypto.derivePublicKey(privateKeyHex),
        )
    }

    private fun generateAndPersistIdentity(): NostrIdentity {
        val (privateKeyHex, publicKeyHex) = NostrCrypto.generateKeyPair()
        sharedPreferences.edit().putString(privateKeyPref, privateKeyHex).apply()
        return NostrIdentity(privateKeyHex = privateKeyHex, publicKeyHex = publicKeyHex)
    }

    private fun getOrCreateDeviceSeed(): ByteArray {
        val existing = sharedPreferences.getString(deviceSeedPref, null)
        if (!existing.isNullOrBlank()) {
            return Base64.decode(existing, Base64.NO_WRAP)
        }
        val seed = ByteArray(32).also(SecureRandom()::nextBytes)
        sharedPreferences.edit()
            .putString(deviceSeedPref, Base64.encodeToString(seed, Base64.NO_WRAP))
            .apply()
        return seed
    }

    private fun candidateKey(seed: ByteArray, geohashBytes: ByteArray, iteration: Int): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(seed, "HmacSHA256"))
        val iterationBytes = byteArrayOf(
            (iteration and 0xFF).toByte(),
            ((iteration ushr 8) and 0xFF).toByte(),
            ((iteration ushr 16) and 0xFF).toByte(),
            ((iteration ushr 24) and 0xFF).toByte(),
        )
        return mac.doFinal(geohashBytes + iterationBytes).toHexString()
    }

    private companion object {
        const val identityPrefsName = "mesh_nostr_identity_state"
        const val privateKeyPref = "nostr_private_key"
        const val deviceSeedPref = "nostr_device_seed"
    }
}
