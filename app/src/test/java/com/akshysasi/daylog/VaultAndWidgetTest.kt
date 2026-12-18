package com.akshysasi.daylog

import com.akshysasi.daylog.data.Routine
import com.akshysasi.daylog.data.RoutineCompletion
import com.akshysasi.daylog.data.backup.AesGcmBackupCipher
import com.akshysasi.daylog.data.backup.VaultAuthException
import com.akshysasi.daylog.data.backup.VaultFormatException
import com.akshysasi.daylog.widget.DaylogWidgetStateBuilder
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class VaultAndWidgetTest {

    private val cipher = AesGcmBackupCipher(iterations = 2_000) // fast for tests only

    @Test
    fun `round trip preserves unicode and multiline content`() {
        val plain = "മലയാളം വാക്കുകൾ\nsecond line \"quoted\"".toByteArray(Charsets.UTF_8)
        val encrypted = runBlocking { cipher.encrypt(plain, "correct horse".toCharArray()) }
        val decrypted = runBlocking { cipher.decrypt(encrypted, "correct horse".toCharArray()) }
        assertArrayEquals(plain, decrypted)
    }

    @Test
    fun `wrong password fails authentication`() {
        val encrypted = runBlocking { cipher.encrypt("hello".toByteArray(), "right-password".toCharArray()) }
        val error = runCatching {
            runBlocking { cipher.decrypt(encrypted, "wrong-password".toCharArray()) }
        }.exceptionOrNull()
        assertTrue(error is VaultAuthException)
    }

    @Test
    fun `tampered ciphertext is rejected`() {
        val encrypted = runBlocking { cipher.encrypt("sensitive journal".toByteArray(), "pw123456".toCharArray()) }
        val tampered = encrypted.copyOf()
        tampered[tampered.lastIndex] = (tampered[tampered.lastIndex].toInt() xor 1).toByte()
        val error = runCatching {
            runBlocking { cipher.decrypt(tampered, "pw123456".toCharArray()) }
        }.exceptionOrNull()
        assertTrue(error is VaultAuthException)
    }

    @Test
    fun `truncated and foreign files are format errors`() {
        val truncated = runCatching {
            runBlocking { cipher.decrypt(byteArrayOf(1, 2, 3), "pw123456".toCharArray()) }
        }.exceptionOrNull()
        assertTrue(truncated is VaultFormatException)

        val foreign = runCatching {
            runBlocking { cipher.decrypt("not a vault file at all......".toByteArray(), "pw123456".toCharArray()) }
        }.exceptionOrNull()
        assertTrue(foreign is VaultFormatException)
    }

    @Test
    fun `unsupported version is rejected`() {
        val encrypted = runBlocking { cipher.encrypt("data".toByteArray(), "pw123456".toCharArray()) }
        val future = encrypted.copyOf()
        future[8] = 99 // version byte right after the 8-byte magic
        val error = runCatching {
            runBlocking { cipher.decrypt(future, "pw123456".toCharArray()) }
        }.exceptionOrNull()
        assertTrue(error is VaultFormatException)
    }

    @Test
    fun `empty and large payloads round trip`() {
        val empty = runBlocking {
            cipher.decrypt(cipher.encrypt(ByteArray(0), "pw123456".toCharArray()), "pw123456".toCharArray())
        }
        assertEquals(0, empty.size)

        val large = ByteArray(200_000) { (it % 251).toByte() }
        val encrypted = runBlocking { cipher.encrypt(large, "pw123456".toCharArray()) }
        val decrypted = runBlocking { cipher.decrypt(encrypted, "pw123456".toCharArray()) }
        assertArrayEquals(large, decrypted)
    }

    @Test
    fun `each encryption uses fresh salt and nonce`() {
        val a = runBlocking { cipher.encrypt("same".toByteArray(), "pw123456".toCharArray()) }
        val b = runBlocking { cipher.encrypt("same".toByteArray(), "pw123456".toCharArray()) }
        assertTrue(!a.contentEquals(b))
    }

    @Test
    fun `widget state reflects today completions`() {
        val routines = listOf(Routine(id = 1, title = "Walk"), Routine(id = 2, title = "Read"))
        val completions = listOf(
            RoutineCompletion(1L, "2026-12-17", true),
            RoutineCompletion(2L, "2026-12-17", false),
            RoutineCompletion(2L, "2026-12-16", true)
        )
        val state = DaylogWidgetStateBuilder.build(routines, completions, LocalDate.of(2026, 12, 17))
        assertEquals(1, state.completedCount)
        assertEquals(2, state.totalCount)
        assertEquals(50, state.percent)
        assertTrue(state.routines[0].completed)
        assertTrue(!state.routines[1].completed)
    }

    @Test
    fun `widget handles no routines`() {
        val state = DaylogWidgetStateBuilder.build(emptyList(), emptyList(), LocalDate.of(2026, 12, 17))
        assertEquals(0, state.percent)
        assertTrue(state.routines.isEmpty())
    }
}
