package com.vasyl.survivalai.feature.meshchat.transport.nostr

import com.google.crypto.tink.subtle.XChaCha20Poly1305
import java.math.BigInteger
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import org.bouncycastle.crypto.agreement.ECDHBasicAgreement
import org.bouncycastle.crypto.ec.CustomNamedCurves
import org.bouncycastle.crypto.generators.ECKeyPairGenerator
import org.bouncycastle.crypto.params.ECDomainParameters
import org.bouncycastle.crypto.params.ECKeyGenerationParameters
import org.bouncycastle.crypto.params.ECPrivateKeyParameters
import org.bouncycastle.crypto.params.ECPublicKeyParameters
import org.bouncycastle.math.ec.ECPoint

object NostrCrypto {
    private val secureRandom = SecureRandom()
    private val secp256k1Curve = CustomNamedCurves.getByName("secp256k1")
    private val secp256k1Params = ECDomainParameters(
        secp256k1Curve.curve,
        secp256k1Curve.g,
        secp256k1Curve.n,
        secp256k1Curve.h,
    )

    fun generateKeyPair(): Pair<String, String> {
        val generator = ECKeyPairGenerator()
        generator.init(ECKeyGenerationParameters(secp256k1Params, secureRandom))
        val keyPair = generator.generateKeyPair()
        val privateKey = keyPair.private as ECPrivateKeyParameters
        val publicKey = keyPair.public as ECPublicKeyParameters
        val privateKeyBytes = normalizeTo32Bytes(privateKey.d.toByteArray())
        val publicKeyPoint = publicKey.q.normalize()
        return privateKeyBytes.toHexString() to publicKeyPoint.xCoord.encoded.toHexString()
    }

    fun derivePublicKey(privateKeyHex: String): String {
        val privateKeyBigInt = BigInteger(1, privateKeyHex.hexToByteArray())
        val publicKeyPoint = secp256k1Params.g.multiply(privateKeyBigInt).normalize()
        return publicKeyPoint.xCoord.encoded.toHexString()
    }

    fun performECDH(privateKeyHex: String, publicKeyHex: String): ByteArray {
        val privateKeyBytes = privateKeyHex.hexToByteArray()
        val publicKeyBytes = publicKeyHex.hexToByteArray()
        val privateKeyBigInt = BigInteger(1, privateKeyBytes)
        val privateKeyParams = ECPrivateKeyParameters(privateKeyBigInt, secp256k1Params)
        val publicKeyPoint = recoverPublicKeyPoint(publicKeyBytes) ?: error("Invalid public key.")
        val publicKeyParams = ECPublicKeyParameters(publicKeyPoint, secp256k1Params)
        val agreement = ECDHBasicAgreement()
        agreement.init(privateKeyParams)
        val sharedSecret = agreement.calculateAgreement(publicKeyParams)
        return normalizeTo32Bytes(sharedSecret.toByteArray())
    }

    fun deriveNip44Key(sharedSecret: ByteArray): ByteArray {
        val prk = hkdfExtract(salt = ByteArray(0), ikm = sharedSecret)
        return hkdfExpand(prk = prk, info = "nip44-v2".encodeToByteArray(), length = 32)
    }

    fun encryptNip44(
        plaintext: String,
        recipientPublicKeyHex: String,
        senderPrivateKeyHex: String,
    ): String {
        val sharedPoint = computeSharedPointWithParity(
            privateKeyHex = senderPrivateKeyHex,
            publicKeyHex = recipientPublicKeyHex,
            preferOddY = false,
        )
        val secretMaterial = compressedPoint(sharedPoint)
        val key = deriveNip44Key(secretMaterial)
        val aead = XChaCha20Poly1305(key)
        val ciphertext = aead.encrypt(plaintext.encodeToByteArray(), null)
        return "v2:${Base64.getUrlEncoder().withoutPadding().encodeToString(ciphertext)}"
    }

    fun decryptNip44(
        ciphertext: String,
        senderPublicKeyHex: String,
        recipientPrivateKeyHex: String,
    ): String {
        require(ciphertext.startsWith("v2:")) { "Invalid NIP-44 version prefix." }
        val encryptedPayload = Base64.getUrlDecoder().decode(ciphertext.removePrefix("v2:"))
        var lastError: Throwable? = null
        listOf(false, true).forEach { preferOddY ->
            try {
                val sharedPoint = computeSharedPointWithParity(
                    privateKeyHex = recipientPrivateKeyHex,
                    publicKeyHex = senderPublicKeyHex,
                    preferOddY = preferOddY,
                )
                val secretMaterial = compressedPoint(sharedPoint)
                val key = deriveNip44Key(secretMaterial)
                val aead = XChaCha20Poly1305(key)
                return aead.decrypt(encryptedPayload, null).decodeToString()
            } catch (error: Throwable) {
                lastError = error
            }
        }
        throw IllegalStateException("NIP-44 decryption failed.", lastError)
    }

    fun randomizeTimestampUpToPast(maxPastSeconds: Int = 172_800): Int {
        val now = (System.currentTimeMillis() / 1000L).toInt()
        val offset = if (maxPastSeconds > 0) secureRandom.nextInt(maxPastSeconds + 1) else 0
        return now - offset
    }

    fun isValidPrivateKey(privateKeyHex: String): Boolean = runCatching {
        val privateKeyBytes = privateKeyHex.hexToByteArray()
        if (privateKeyBytes.size != 32) {
            false
        } else {
            val privateKeyBigInt = BigInteger(1, privateKeyBytes)
            privateKeyBigInt > BigInteger.ZERO && privateKeyBigInt < secp256k1Params.n
        }
    }.getOrDefault(false)

    fun isValidPublicKey(publicKeyHex: String): Boolean = runCatching {
        val publicKeyBytes = publicKeyHex.hexToByteArray()
        publicKeyBytes.size == 32 && recoverPublicKeyPoint(publicKeyBytes) != null
    }.getOrDefault(false)

    fun schnorrSign(messageHash: ByteArray, privateKeyHex: String): String {
        require(messageHash.size == 32) { "Message hash must be 32 bytes." }
        val privateKeyBytes = privateKeyHex.hexToByteArray()
        require(privateKeyBytes.size == 32) { "Private key must be 32 bytes." }
        val d = BigInteger(1, privateKeyBytes)
        require(d > BigInteger.ZERO && d < secp256k1Params.n) { "Invalid private key." }

        val publicPoint = secp256k1Params.g.multiply(d).normalize()
        val adjustedPrivateKey = if (hasEvenY(publicPoint)) d else secp256k1Params.n.subtract(d)
        val publicKeyBytes = publicPoint.xCoord.encoded

        val nonce = generateNonce(adjustedPrivateKey, messageHash, publicKeyBytes)
        val noncePoint = secp256k1Params.g.multiply(nonce).normalize()
        val adjustedNonce = if (hasEvenY(noncePoint)) nonce else secp256k1Params.n.subtract(nonce)
        val rBytes = noncePoint.xCoord.encoded

        val challengeData = ByteArray(96).apply {
            System.arraycopy(rBytes, 0, this, 0, 32)
            System.arraycopy(publicKeyBytes, 0, this, 32, 32)
            System.arraycopy(messageHash, 0, this, 64, 32)
        }
        val challenge = BigInteger(1, taggedHash("BIP0340/challenge", challengeData)).mod(secp256k1Params.n)
        val s = adjustedNonce.add(challenge.multiply(adjustedPrivateKey)).mod(secp256k1Params.n)
        return rBytes.toHexString() + normalizeTo32Bytes(s.toByteArray()).toHexString()
    }

    fun schnorrVerify(messageHash: ByteArray, signatureHex: String, publicKeyHex: String): Boolean = runCatching {
        require(messageHash.size == 32) { "Message hash must be 32 bytes." }
        val signatureBytes = signatureHex.hexToByteArray()
        require(signatureBytes.size == 64) { "Signature must be 64 bytes." }
        val publicKeyBytes = publicKeyHex.hexToByteArray()
        require(publicKeyBytes.size == 32) { "Public key must be 32 bytes." }

        val rBytes = signatureBytes.copyOfRange(0, 32)
        val s = BigInteger(1, signatureBytes.copyOfRange(32, 64))
        val rBigInt = BigInteger(1, rBytes)
        if (rBigInt >= secp256k1Params.curve.field.characteristic || s >= secp256k1Params.n) {
            return false
        }

        val publicPoint = liftX(publicKeyBytes) ?: return false
        val challengeData = ByteArray(96).apply {
            System.arraycopy(rBytes, 0, this, 0, 32)
            System.arraycopy(publicKeyBytes, 0, this, 32, 32)
            System.arraycopy(messageHash, 0, this, 64, 32)
        }
        val challenge = BigInteger(1, taggedHash("BIP0340/challenge", challengeData)).mod(secp256k1Params.n)
        val point = secp256k1Params.g.multiply(s).subtract(publicPoint.multiply(challenge)).normalize()
        hasEvenY(point) && rBytes.contentEquals(point.xCoord.encoded)
    }.getOrDefault(false)

    private fun recoverPublicKeyPoint(xOnlyBytes: ByteArray): ECPoint? {
        require(xOnlyBytes.size == 32) { "X-only public key must be 32 bytes." }
        return runCatching {
            val compressed = ByteArray(33)
            compressed[0] = 0x02
            System.arraycopy(xOnlyBytes, 0, compressed, 1, 32)
            secp256k1Curve.curve.decodePoint(compressed)
        }.getOrElse {
            runCatching {
                val compressed = ByteArray(33)
                compressed[0] = 0x03
                System.arraycopy(xOnlyBytes, 0, compressed, 1, 32)
                secp256k1Curve.curve.decodePoint(compressed)
            }.getOrNull()
        }
    }

    private fun liftX(xBytes: ByteArray): ECPoint? {
        val point = recoverPublicKeyPoint(xBytes) ?: return null
        val normalized = point.normalize()
        return if (hasEvenY(normalized)) normalized else normalized.negate()
    }

    private fun recoverPublicKeyPointWithParity(
        xOnlyBytes: ByteArray,
        preferOddY: Boolean,
    ): ECPoint {
        require(xOnlyBytes.size == 32) { "X-only public key must be 32 bytes." }
        val compressed = ByteArray(33)
        compressed[0] = if (preferOddY) 0x03 else 0x02
        System.arraycopy(xOnlyBytes, 0, compressed, 1, 32)
        return secp256k1Curve.curve.decodePoint(compressed)
    }

    private fun computeSharedPointWithParity(
        privateKeyHex: String,
        publicKeyHex: String,
        preferOddY: Boolean,
    ): ECPoint {
        val privateKeyBigInt = BigInteger(1, privateKeyHex.hexToByteArray())
        val point = recoverPublicKeyPointWithParity(publicKeyHex.hexToByteArray(), preferOddY)
        return point.multiply(privateKeyBigInt).normalize()
    }

    private fun compressedPoint(point: ECPoint): ByteArray {
        val normalized = point.normalize()
        val xCoord = normalized.xCoord.encoded
        val compressed = ByteArray(33)
        compressed[0] = if (hasEvenY(normalized)) 0x02 else 0x03
        System.arraycopy(xCoord, 0, compressed, 1, 32)
        return compressed
    }

    private fun hkdfExtract(
        salt: ByteArray,
        ikm: ByteArray,
    ): ByteArray {
        val actualSalt = if (salt.isNotEmpty()) salt else ByteArray(32)
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(actualSalt, "HmacSHA256"))
        return mac.doFinal(ikm)
    }

    private fun hkdfExpand(
        prk: ByteArray,
        info: ByteArray,
        length: Int,
    ): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(prk, "HmacSHA256"))
        mac.update(info)
        mac.update(0x01)
        return mac.doFinal().copyOf(length)
    }

    private fun taggedHash(tag: String, data: ByteArray): ByteArray {
        val digest = MessageDigest.getInstance("SHA-256")
        val tagHash = digest.digest(tag.toByteArray(Charsets.UTF_8))
        return digest.digest(tagHash + tagHash + data)
    }

    private fun hasEvenY(point: ECPoint): Boolean {
        val yCoord = point.normalize().yCoord.encoded
        return (yCoord.last().toInt() and 1) == 0
    }

    private fun generateNonce(
        privateKey: BigInteger,
        messageHash: ByteArray,
        publicKeyBytes: ByteArray,
    ): BigInteger {
        val randomBytes = ByteArray(32).also(secureRandom::nextBytes)
        val privateKeyBytes = privateKey.toByteArray()
        val nonceInput = ByteArray(privateKeyBytes.size + messageHash.size + publicKeyBytes.size + randomBytes.size)
        var offset = 0
        System.arraycopy(privateKeyBytes, 0, nonceInput, offset, privateKeyBytes.size)
        offset += privateKeyBytes.size
        System.arraycopy(messageHash, 0, nonceInput, offset, messageHash.size)
        offset += messageHash.size
        System.arraycopy(publicKeyBytes, 0, nonceInput, offset, publicKeyBytes.size)
        offset += publicKeyBytes.size
        System.arraycopy(randomBytes, 0, nonceInput, offset, randomBytes.size)
        val nonce = BigInteger(1, MessageDigest.getInstance("SHA-256").digest(nonceInput))
        return if (nonce >= secp256k1Params.n) nonce.mod(secp256k1Params.n) else nonce
    }

    private fun normalizeTo32Bytes(bytes: ByteArray): ByteArray {
        val normalized = ByteArray(32)
        if (bytes.size <= 32) {
            val srcStart = maxOf(0, bytes.size - 32)
            val destStart = maxOf(0, 32 - bytes.size)
            val length = minOf(bytes.size, 32)
            System.arraycopy(bytes, srcStart, normalized, destStart, length)
        } else {
            System.arraycopy(bytes, bytes.size - 32, normalized, 0, 32)
        }
        return normalized
    }
}
