package com.hpnightowl.pintask

import com.hpnightowl.pintask.data.backup.BackupCrypto
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * Pins the `.ptbk` format. The primitives moved to Google Tink and then to cryptography-kotlin; these tests prove that
 * move changed nothing observable, so backups written by earlier versions still restore.
 *
 * If you have to change a vector here, existing user backups become unreadable. Say so.
 */
class BackupCryptoTest {
    private fun hex(hexString: String) = hexString.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    private fun ByteArray.hex() = joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }

    // ── The KDF is standard HKDF-SHA256 ───────────────────────────────────────────────────

    /**
     * RFC 5869 Appendix A.1. Runs the primitive directly rather than through [BackupCrypto],
     * which pins a fixed info string — this is what proves the HKDF in use is the textbook one.
     */
    @Test
    fun `hkdf matches RFC 5869 test case 1`() {
        val ikm = ByteArray(22) { 0x0b }
        val salt = hex("000102030405060708090a0b0c")
        val info = hex("f0f1f2f3f4f5f6f7f8f9")

        val okm = BackupCrypto.hkdfSha256(ikm, salt, info, 42)

        assertEquals(
            "3cb25f25faacd57a90434f64d0362f2a" +
                "2d2d0a90cf1a5a4c5db02d56ecc4c5bf" +
                "34007208d5b887185865",
            okm.hex()
        )
    }

    /** RFC 5869 Appendix A.3 — zero-length salt and info. */
    @Test
    fun `hkdf matches RFC 5869 test case 3`() {
        val ikm = ByteArray(22) { 0x0b }

        val okm = BackupCrypto.hkdfSha256(ikm, ByteArray(0), ByteArray(0), 42)

        assertEquals(
            "8da4e775a563c18f715f802a063c5a31" +
                "b8a11f5c5ee1879ec3454e5f3c738d2d" +
                "9d201395faa4b61a96c8",
            okm.hex()
        )
    }

    /** pintask's own derivation, pinned so the app's info string cannot drift silently. */
    @Test
    fun `deriveKey is stable for a known recovery key and salt`() {
        val ikm = BackupCrypto.decodeCrockford("H8K2M4P6R8T0V2W4Y6Z8")
        val salt = ByteArray(32) { it.toByte() }

        assertEquals(
            "c9845a92318c3ba7c911247f1ba45ada77f09466cd9a0bc3e92873a8107a78ad",
            BackupCrypto.deriveKey(ikm, salt).hex()
        )
    }

    // ── Backward compatibility ────────────────────────────────────────────────────────────

    /**
     * A `.ptbk` produced by the pre-Tink implementation (hand-rolled HKDF + `javax.crypto`
     * AES-GCM). It must still decrypt. This is the regression test for the whole crypto swap.
     */
    @Test
    fun `decrypts a backup written before the Tink migration`() {
        val legacyEnvelope = hex(
            "5054424b010101000102030405060708090a0b0c0d0e0f101112131415161718" +
                "191a1b1c1d1e1f6465666768696a6b6c6d6e6f157327c75e3135c67020a4c963" +
                "390010f24a953861656607b7c78ca25ed444fa3bd37d4b12cc6fe5c5678b94e2" +
                "5f39d4d22ba6070ac74ba1a0fb"
        )

        val plaintext = BackupCrypto.decrypt(legacyEnvelope, "H8K2M4P6R8T0V2W4Y6Z8")

        assertEquals("""{"version":3,"lists":[],"customLabels":[]}""", plaintext.decodeToString())
    }

    // ── Envelope layout ───────────────────────────────────────────────────────────────────

    @Test
    fun `envelope carries the documented header`() {
        val envelope = BackupCrypto.encrypt(
            "hello".encodeToByteArray(),
            BackupCrypto.generateRecoveryKey()
        )

        assertEquals("PTBK", envelope.copyOfRange(0, 4).decodeToString())
        assertEquals(1, envelope[4].toInt()) // format version
        assertEquals(1, envelope[5].toInt()) // cipher: AES-256-GCM
        assertEquals(1, envelope[6].toInt()) // kdf: HKDF-SHA256
        // 7 header + 32 salt + 12 nonce + 5 plaintext + 16 tag
        assertEquals(72, envelope.size)
    }

    @Test
    fun `round trips`() {
        val key = BackupCrypto.generateRecoveryKey()
        val plaintext = """{"version":3,"lists":[{"id":"a","name":"Groceries"}]}""".encodeToByteArray()

        val restored = BackupCrypto.decrypt(BackupCrypto.encrypt(plaintext, key), key)

        assertContentEquals(plaintext, restored)
    }

    @Test
    fun `same plaintext encrypts differently every time`() {
        val key = BackupCrypto.generateRecoveryKey()
        val plaintext = "same".encodeToByteArray()

        // Fresh salt and nonce per call, so two envelopes must never collide.
        assertNotEquals(
            BackupCrypto.encrypt(plaintext, key).hex(),
            BackupCrypto.encrypt(plaintext, key).hex()
        )
    }

    // ── Rejection paths ───────────────────────────────────────────────────────────────────

    @Test
    fun `wrong key is rejected`() {
        val envelope = BackupCrypto.encrypt(
            "secret".encodeToByteArray(),
            BackupCrypto.generateRecoveryKey()
        )
        assertFailsWith<BackupCrypto.BadKeyException> {
            BackupCrypto.decrypt(envelope, BackupCrypto.generateRecoveryKey())
        }
    }

    @Test
    fun `tampered ciphertext is rejected`() {
        val key = BackupCrypto.generateRecoveryKey()
        val envelope = BackupCrypto.encrypt("secret".encodeToByteArray(), key)
        envelope[envelope.size - 1] = (envelope[envelope.size - 1].toInt() xor 0xFF).toByte()

        assertFailsWith<BackupCrypto.BadKeyException> { BackupCrypto.decrypt(envelope, key) }
    }

    @Test
    fun `foreign file is rejected`() {
        assertFailsWith<BackupCrypto.BadFormatException> {
            BackupCrypto.decrypt(ByteArray(80) { 0x41 }, BackupCrypto.generateRecoveryKey())
        }
    }

    @Test
    fun `truncated envelope is rejected`() {
        val key = BackupCrypto.generateRecoveryKey()
        val envelope = BackupCrypto.encrypt("secret".encodeToByteArray(), key)

        assertFailsWith<BackupCrypto.BadFormatException> {
            BackupCrypto.decrypt(envelope.copyOfRange(0, 20), key)
        }
    }

    @Test
    fun `future cipher id is rejected`() {
        val key = BackupCrypto.generateRecoveryKey()
        val envelope = BackupCrypto.encrypt("secret".encodeToByteArray(), key)
        envelope[5] = 2 // a cipher this version does not know

        assertFailsWith<BackupCrypto.UnsupportedFormatException> { BackupCrypto.decrypt(envelope, key) }
    }

    // ── Recovery keys ─────────────────────────────────────────────────────────────────────

    @Test
    fun `generated key is 32 crockford characters`() {
        val key = BackupCrypto.generateRecoveryKey()

        assertEquals(32, key.length) // 20 bytes -> 160 bits -> 32 base32 chars
        assertTrue(key.all { it in "0123456789ABCDEFGHJKMNPQRSTVWXYZ" })
        assertNotEquals(key, BackupCrypto.generateRecoveryKey())
    }

    @Test
    fun `crockford round trips`() {
        val bytes = ByteArray(20) { (it * 7 + 3).toByte() }

        assertContentEquals(bytes, BackupCrypto.decodeCrockford(BackupCrypto.encodeCrockford(bytes)))
    }

    /**
     * A user reading a key aloud or off a screen cannot reliably tell I from 1 or O from 0, so
     * those fold before decoding. A key typed back with the wrong glyphs must still work.
     */
    @Test
    fun `ambiguous characters and formatting fold away`() {
        val key = BackupCrypto.generateRecoveryKey()
        val envelope = BackupCrypto.encrypt("data".encodeToByteArray(), key)

        val asTyped = BackupCrypto
            .format(key)
            .lowercase()
            .replace('1', 'l')
            .replace('0', 'o')

        assertContentEquals("data".encodeToByteArray(), BackupCrypto.decrypt(envelope, asTyped))
    }

    @Test
    fun `format groups the key for display`() {
        assertEquals("ABCD-EFGH-JKMN", BackupCrypto.format("ABCDEFGHJKMN"))
    }
}
