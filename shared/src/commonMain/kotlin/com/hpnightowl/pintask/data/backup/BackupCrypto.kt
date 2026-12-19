package com.hpnightowl.pintask.data.backup

import dev.whyoleg.cryptography.BinarySize.Companion.bytes
import dev.whyoleg.cryptography.CryptographyProvider
import dev.whyoleg.cryptography.algorithms.AES
import dev.whyoleg.cryptography.algorithms.HKDF
import dev.whyoleg.cryptography.algorithms.SHA256
import dev.whyoleg.cryptography.random.CryptographyRandom

/**
 * The `.ptbk` backup envelope, shared by every platform:
 *
 * ```
 * "PTBK" | version 1 | cipher 1 (AES-256-GCM) | kdf 1 (HKDF-SHA256) | salt[32] | nonce[12] | ciphertext | tag[16]
 * ```
 *
 * The key is HKDF-SHA256(recoveryKey, salt, "pintask-backup"). Only symmetric primitives are
 * used, so the format does not depend on any public-key algorithm a quantum computer could
 * break; AES-256 keeps a 128-bit margin against Grover's search.
 *
 * Primitives come from cryptography-kotlin: the JDK provider on Android and desktop, Apple's
 * CryptoKit/CommonCrypto on iOS. Earlier versions used Tink's `AesGcmJce` and `Hkdf`, which
 * produce the same bytes; `BackupCryptoTest` holds the vectors that prove it.
 */
object BackupCrypto {
    private val MAGIC = "PTBK".encodeToByteArray()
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
    private val HKDF_INFO = "pintask-backup".encodeToByteArray()

    private val provider get() = CryptographyProvider.Default

    class BadKeyException : Exception("Recovery key could not decrypt this backup")

    class BadFormatException : Exception("Not a valid pintask backup file")

    class UnsupportedFormatException(version: Int, cipher: Int, kdf: Int) :
        Exception(
            "Backup uses format $version/cipher $cipher/kdf $kdf, " +
                "which this version of pintask cannot read"
        )

    fun generateRecoveryKey(): String = encodeCrockford(CryptographyRandom.nextBytes(RECOVERY_KEY_BYTES))

    fun encrypt(plaintext: ByteArray, recoveryKey: String): ByteArray {
        val salt = CryptographyRandom.nextBytes(SALT_LEN)
        // The cipher generates a fresh 12-byte nonce and prepends it: nonce | ciphertext | tag.
        val sealed = gcm(deriveKey(decodeCrockford(recoveryKey), salt)).encryptBlocking(plaintext)

        return byteArrayOf(
            *MAGIC,
            FORMAT_VERSION.toByte(),
            CIPHER_AES_GCM.toByte(),
            KDF_HKDF_SHA256.toByte()
        ) + salt + sealed
    }

    fun decrypt(envelope: ByteArray, recoveryKey: String): ByteArray {
        if (envelope.size < HEADER_LEN + SALT_LEN + NONCE_LEN) throw BadFormatException()
        if (!envelope.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)) throw BadFormatException()
        val version = envelope[4].toInt()
        val cipherId = envelope[5].toInt()
        val kdfId = envelope[6].toInt()
        if (version != FORMAT_VERSION || cipherId != CIPHER_AES_GCM || kdfId != KDF_HKDF_SHA256) {
            throw UnsupportedFormatException(version, cipherId, kdfId)
        }
        val salt = envelope.copyOfRange(HEADER_LEN, HEADER_LEN + SALT_LEN)
        val sealed = envelope.copyOfRange(HEADER_LEN + SALT_LEN, envelope.size)

        return try {
            gcm(deriveKey(decodeCrockford(recoveryKey), salt)).decryptBlocking(sealed)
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

    private fun gcm(key: ByteArray) = provider
        .get(AES.GCM)
        .keyDecoder()
        .decodeFromByteArrayBlocking(AES.Key.Format.RAW, key)
        .cipher()

    internal fun deriveKey(ikm: ByteArray, salt: ByteArray): ByteArray = hkdfSha256(ikm, salt, HKDF_INFO, KEY_LEN)

    /** HKDF-SHA256 (RFC 5869). Internal so the format tests can run it against the RFC vectors. */
    internal fun hkdfSha256(ikm: ByteArray, salt: ByteArray, info: ByteArray, length: Int): ByteArray = provider
        .get(HKDF)
        .secretDerivation(SHA256, length.bytes, salt, info)
        .deriveSecretToByteArrayBlocking(ikm)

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
