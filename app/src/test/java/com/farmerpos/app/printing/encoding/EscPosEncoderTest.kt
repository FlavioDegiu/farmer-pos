
package com.farmerpos.app.printing.encoding

import org.junit.Assert.assertArrayEquals
import org.junit.Test

class EscPosEncoderTest {

    @Test
    fun initializeProducesCorrectCommand() {

        val result = EscPosEncoder()
            .initialize()
            .build()

        assertArrayEquals(
            byteArrayOf(0x1B, 0x40),
            result
        )
    }

    @Test
    fun cutProducesCorrectCommand() {

        val result = EscPosEncoder()
            .cut()
            .build()

        assertArrayEquals(
            byteArrayOf(0x1D, 0x56, 0x00),
            result
        )
    }

    @Test
    fun lineAppendsLineFeed() {

        val result = EscPosEncoder()
            .line("TEST")
            .build()

        assertArrayEquals(
            byteArrayOf(
                0x54, 0x45, 0x53, 0x54, 0x0A
            ),
            result
        )
    }

    @Test
    fun commandsAreEncodedInCorrectOrder() {

        val result = EscPosEncoder()
            .initialize()
            .bold(true)
            .line("OK")
            .bold(false)
            .cut()
            .build()

        val expected = byteArrayOf(
            0x1B, 0x40,
            0x1B, 0x45, 0x01,
            0x4F, 0x4B, 0x0A,
            0x1B, 0x45, 0x00,
            0x1D, 0x56, 0x00
        )

        assertArrayEquals(expected, result)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUnsupportedCharacters() {

        EscPosEncoder().text("Caffè")
    }
}
