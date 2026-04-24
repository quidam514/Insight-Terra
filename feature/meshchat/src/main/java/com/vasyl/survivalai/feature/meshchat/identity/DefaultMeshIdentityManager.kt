package com.vasyl.survivalai.feature.meshchat.identity

import android.content.Context
import com.vasyl.survivalai.core.data.preferences.AppPreferencesRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.Signature
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

@Singleton
class DefaultMeshIdentityManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferencesRepository: AppPreferencesRepository,
) : MeshIdentityManager {
    private val sharedPreferences by lazy {
        context.getSharedPreferences(identityPrefsName, Context.MODE_PRIVATE)
    }

    private val keyPair: KeyPair by lazy { loadOrCreateKeyPair() }

    override val publicKey: ByteArray by lazy { keyPair.public.encoded }

    override val localPeerId: String by lazy {
        runBlocking {
            val existing = preferencesRepository.observePreferences().first().meshLocalPeerId
            if (existing.isNotBlank()) {
                existing
            } else {
                buildPeerId(keyPair.public).also { generatedId ->
                    preferencesRepository.setMeshProfile(localPeerId = generatedId)
                }
            }
        }
    }

    override val displayName: String by lazy {
        runBlocking {
            preferencesRepository.setMeshProfile()
            preferencesRepository.observePreferences().first().meshDisplayName
                .ifBlank { "Device ${localPeerId.takeLast(4)}" }
        }
    }

    override fun sign(payload: ByteArray): ByteArray = Signature.getInstance(signatureAlgorithm).run {
        initSign(keyPair.private)
        update(payload)
        sign()
    }

    override fun verify(payload: ByteArray, signature: ByteArray?, publicKey: ByteArray?): Boolean {
        if (signature == null || publicKey == null) return false
        return runCatching {
            val keySpec = X509EncodedKeySpec(publicKey)
            val resolvedKey = KeyFactory.getInstance(keyAlgorithm).generatePublic(keySpec)
            Signature.getInstance(signatureAlgorithm).run {
                initVerify(resolvedKey)
                update(payload)
                verify(signature)
            }
        }.getOrDefault(false)
    }

    private fun loadOrCreateKeyPair(): KeyPair {
        val privateKeyBytes = sharedPreferences.getString(privateKeyPref, null)
            ?.let { Base64.getDecoder().decode(it) }
        val publicKeyBytes = sharedPreferences.getString(publicKeyPref, null)
            ?.let { Base64.getDecoder().decode(it) }
        if (privateKeyBytes != null && publicKeyBytes != null) {
            return runCatching {
                val factory = KeyFactory.getInstance(keyAlgorithm)
                val privateKey = factory.generatePrivate(PKCS8EncodedKeySpec(privateKeyBytes))
                val publicKey = factory.generatePublic(X509EncodedKeySpec(publicKeyBytes))
                KeyPair(publicKey, privateKey)
            }.getOrElse { generateAndPersistKeyPair() }
        }
        return generateAndPersistKeyPair()
    }

    private fun generateAndPersistKeyPair(): KeyPair {
        val generator = KeyPairGenerator.getInstance(keyAlgorithm)
        generator.initialize(keySizeBits)
        val generated = generator.generateKeyPair()
        sharedPreferences.edit()
            .putString(privateKeyPref, Base64.getEncoder().encodeToString(generated.private.encoded))
            .putString(publicKeyPref, Base64.getEncoder().encodeToString(generated.public.encoded))
            .apply()
        return generated
    }

    private fun buildPeerId(publicKey: PublicKey): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(publicKey.encoded)
        return "mesh-${digest.take(8).joinToString("") { byte -> "%02x".format(byte) }}"
    }

    private companion object {
        const val identityPrefsName = "mesh_identity_state"
        const val privateKeyPref = "mesh_private_key"
        const val publicKeyPref = "mesh_public_key"
        const val keyAlgorithm = "EC"
        const val signatureAlgorithm = "SHA256withECDSA"
        const val keySizeBits = 256
    }
}
