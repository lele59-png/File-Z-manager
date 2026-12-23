package com.example.data.share

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QrCodeGeneratorTest {

    @Test
    fun `empty payload returns null`() {
        assertNull(QrCodeGenerator.encode(""))
    }

    @Test
    fun `http url encodes into valid qr matrix with finder and dark module`() {
        val matrix = QrCodeGenerator.encode("http://192.168.1.45:8080")
        assertNotNull(matrix)
        val qr = matrix!!
        assertTrue(qr.size >= 25) // Version 2 (25x25) or higher for 24-byte Byte mode payload
        assertFinderPatternsIntact(qr)
        val version = (qr.size - 17) / 4
        // ISO/IEC 18004 fixed dark module at (8, 4 * version + 9)
        assertTrue(qr[8, 4 * version + 9])
    }

    @Test
    fun `wifi direct pairing payload encodes cleanly`() {
        val payload = "WIFI:S:DIRECT-FZ-TURBO;T:WPA;P:842910;;"
        val matrix = QrCodeGenerator.encode(payload)
        assertNotNull(matrix)
        val qr = matrix!!
        assertFinderPatternsIntact(qr)
        // Timing pattern alternating bits on row 6 (between separators)
        assertTrue(qr[8, 6])
        assertFalse(qr[9, 6])
        assertTrue(qr[10, 6])
    }

    private fun assertFinderPatternsIntact(qr: QrCodeGenerator.QrMatrix) {
        val origins = listOf(
            0 to 0,
            (qr.size - 7) to 0,
            0 to (qr.size - 7)
        )
        for ((ox, oy) in origins) {
            // Outer 7x7 ring must be dark
            for (i in 0..6) {
                assertTrue(qr[ox + i, oy])
                assertTrue(qr[ox + i, oy + 6])
                assertTrue(qr[ox, oy + i])
                assertTrue(qr[ox + 6, oy + i])
            }
            // Inner 3x3 center must be dark
            for (dy in 2..4) {
                for (dx in 2..4) {
                    assertTrue(qr[ox + dx, oy + dy])
                }
            }
            // White ring between outer & inner must be light
            assertFalse(qr[ox + 1, oy + 1])
            assertFalse(qr[ox + 5, oy + 5])
        }
    }
}
