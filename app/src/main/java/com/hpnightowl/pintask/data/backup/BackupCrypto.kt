package com.hpnightowl.pintask.data.backup

import com.google.crypto.tink.subtle.AesGcmJce
import com.google.crypto.tink.subtle.Hkdf
import java.nio.ByteBuffer
import java.security.SecureRandom

object BackupCrypto {
    private val MAGIC =
        byteArrayOf('P'.code.toByte(), 'T'.code.toByte(), 'B'.code.toByte(), 'K'.code.toByte())
    private const val FORMAT_VERSION = 1
    private const val CIPHER_AES_GCM = 1
    private const val KDF_HKDF_SHA256 = 1

    private const val HEADER_LEN = 7
    private const val SALT_LEN = 32
    private const val NONCE_LEN = 12
    private const val KEY_LEN = 32

    private const val RECOVERY_KEY_BYTES = 20
    private const val CROCKFORD = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"

    /** Domain separation for the KDF. Public on purpose; it is not a secret. */
    private val HKDF_INFO = "pintask-backup".toByteArray()

    /** Tink's AEAD interface takes associated data; the envelope header is not authenticated. */
    private val NO_ASSOCIATED_DATA = ByteArray(0)

    class BadKeyException : Exception("Recovery key could not decrypt this backup")

    class BadFormatException : Exception("Not a valid pintask backup file")

    class UnsupportedFormatException(version: Int, cipher: Int, kdf: Int) :
        Exception(
            "Backup uses format $version/cipher $cipher/kdf $kdf, " +
                "which this version of pintask cannot read"
        )

    fun generateRecoveryKey(): String {
        val bytes = ByteArray(RECOVERY_KEY_BYTES).also { SecureRandom().nextBytes(it) }
        return encodeCrockford(bytes)
    }

    fun encrypt(plaintext: ByteArray, recoveryKey: String): ByteArray {
        val salt = ByteArray(SALT_LEN).also { SecureRandom().nextBytes(it) }
        val aead = AesGcmJce(deriveKey(decodeCrockford(recoveryKey), salt))
        val sealed = aead.encrypt(plaintext, NO_ASSOCIATED_DATA)

        return ByteBuffer
            .allocate(HEADER_LEN + SALT_LEN + sealed.size)
            .apply {
                put(MAGIC)
                put(FORMAT_VERSION.toByte())
                put(CIPHER_AES_GCM.toByte())
                put(KDF_HKDF_SHA256.toByte())
                put(salt)
                put(sealed) // first NONCE_LEN bytes are the nonce
            }.array()
    }

    fun decrypt(envelope: ByteArray, recoveryKey: String): ByteArray {
        if (envelope.size < HEADER_LEN + SALT_LEN + NONCE_LEN) throw BadFormatException()
        val buffer = ByteBuffer.wrap(envelope)
        val magic = ByteArray(4).also { buffer.get(it) }
        if (!magic.contentEquals(MAGIC)) throw BadFormatException()
        val version = buffer.get().toInt()
        val cipherId = buffer.get().toInt()
        val kdfId = buffer.get().toInt()
        if (version != FORMAT_VERSION || cipherId != CIPHER_AES_GCM || kdfId != KDF_HKDF_SHA256) {
            throw UnsupportedFormatException(version, cipherId, kdfId)
        }
        val salt = ByteArray(SALT_LEN).also { buffer.get(it) }
        val sealed = ByteArray(buffer.remaining()).also { buffer.get(it) }

        return try {
            AesGcmJce(deriveKey(decodeCrockford(recoveryKey), salt))
                .decrypt(sealed, NO_ASSOCIATED_DATA)
        } catch (e: Exception) {
            throw BadKeyException()
        }
    }

    fun format(recoveryKey: String): String = recoveryKey.chunked(4).joinToString("-")

    fun normalize(input: String): String = input
        .uppercase()
        .replace("-", "")
        .replace(" ", "")
        .replace('I', '1')
        .replace('L', '1')
        .replace('O', '0')

    /** HKDF-SHA256 (RFC 5869), from Tink. Internal so the format tests can pin it. */
    internal fun deriveKey(ikm: ByteArray, salt: ByteArray): ByteArray =
        Hkdf.computeHkdf("HMACSHA256", ikm, salt, HKDF_INFO, KEY_LEN)

    /**
     * Crockford base32 — an encoding, not a cipher, and no audited library ships it. Chosen so a
     * recovery key can be read aloud and typed back without I/L/O ambiguity; [normalize] folds
     * those characters before decoding.
     */
    internal fun encodeCrockford(bytes: ByteArray): String {
        val sb = StringBuilder()
        var buffer = 0
        var bits = 0
        for (b in bytes) {
            buffer = (buffer shl 8) or (b.toInt() and 0xFF)
            bits += 8
            while (bits >= 5) {
                bits -= 5
                sb.append(CROCKFORD[(buffer shr bits) and 0x1F])
            }
        }
        if (bits > 0) sb.append(CROCKFORD[(buffer shl (5 - bits)) and 0x1F])
        return sb.toString()
    }

    internal fun decodeCrockford(input: String): ByteArray {
        val normalized = normalize(input)
        val out = ArrayList<Byte>()
        var buffer = 0
        var bits = 0
        for (c in normalized) {
            val v = CROCKFORD.indexOf(c)
            require(v >= 0) { "Invalid recovery key character" }
            buffer = (buffer shl 5) or v
            bits += 5
            if (bits >= 8) {
                bits -= 8
                out.add(((buffer shr bits) and 0xFF).toByte())
            }
        }
        return out.toByteArray()
    }
}
