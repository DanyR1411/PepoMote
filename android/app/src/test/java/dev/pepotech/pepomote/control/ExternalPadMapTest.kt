package dev.pepotech.pepomote.control

import org.junit.Assert.assertEquals
import org.junit.Test

/** Mapa puro: gamepad → bits PMP, sin Android. */
class ExternalPadMapTest {

    private val pad = ExternalPadMap

    @Test
    fun botonesCarasYHombros() {
        assertEquals(ButtonState.A, pad.bit(ExternalPadMap.Button.A, false))
        assertEquals(ButtonState.B, pad.bit(ExternalPadMap.Button.B, false))
        assertEquals(ButtonState.X, pad.bit(ExternalPadMap.Button.X, false))
        assertEquals(ButtonState.Y, pad.bit(ExternalPadMap.Button.Y, false))
        assertEquals(ButtonState.L, pad.bit(ExternalPadMap.Button.L, false))
        assertEquals(ButtonState.R, pad.bit(ExternalPadMap.Button.R, false))
        assertEquals(ButtonState.ZL, pad.bit(ExternalPadMap.Button.ZL, false))
        assertEquals(ButtonState.ZR, pad.bit(ExternalPadMap.Button.ZR, false))
        assertEquals(ButtonState.STICK_L, pad.bit(ExternalPadMap.Button.STICK_L, false))
        assertEquals(ButtonState.STICK_R, pad.bit(ExternalPadMap.Button.STICK_R, false))
        assertEquals(ButtonState.PLUS, pad.bit(ExternalPadMap.Button.PLUS, false))
        assertEquals(ButtonState.MINUS, pad.bit(ExternalPadMap.Button.MINUS, false))
        assertEquals(ButtonState.HOME, pad.bit(ExternalPadMap.Button.HOME, false))
    }

    @Test
    fun crucetaRespetaElGiroDelMandoDeLado() {
        for (sideways in listOf(false, true)) {
            assertEquals(
                SidewaysDpad.up(sideways),
                pad.bit(ExternalPadMap.Button.UP, sideways)
            )
            assertEquals(
                SidewaysDpad.down(sideways),
                pad.bit(ExternalPadMap.Button.DOWN, sideways)
            )
            assertEquals(
                SidewaysDpad.left(sideways),
                pad.bit(ExternalPadMap.Button.LEFT, sideways)
            )
            assertEquals(
                SidewaysDpad.right(sideways),
                pad.bit(ExternalPadMap.Button.RIGHT, sideways)
            )
        }
        assertEquals(ButtonState.DPAD_UP, pad.bit(ExternalPadMap.Button.UP, false))
        assertEquals(ButtonState.DPAD_RIGHT, pad.bit(ExternalPadMap.Button.UP, true))
    }

    @Test
    fun ejesDelGamepadSiguenLaConvencionDelStick() {
        assertEquals(0 to 0, pad.stick(0f, 0f)) // zona muerta
        assertEquals(127 to 0, pad.stick(1f, 0f))
        assertEquals(-127 to 0, pad.stick(-1f, 0f))
        assertEquals(0 to 127, pad.stick(0f, -1f)) // +y arriba en el protocolo
        assertEquals(0 to -127, pad.stick(0f, 1f))
        val (x, y) = pad.stick(2f, -2f)
        assert(x in 88..92 && y in 88..92)
    }

    @Test
    fun hatDaCrucetaYDiagonales() {
        assertEquals(0, pad.dpad(0f, 0f, false))
        assertEquals(ButtonState.DPAD_RIGHT, pad.dpad(1f, 0f, false))
        assertEquals(ButtonState.DPAD_LEFT, pad.dpad(-1f, 0f, false))
        assertEquals(ButtonState.DPAD_UP, pad.dpad(0f, -1f, false))
        assertEquals(ButtonState.DPAD_DOWN, pad.dpad(0f, 1f, false))
        assertEquals(
            ButtonState.DPAD_RIGHT or ButtonState.DPAD_DOWN,
            pad.dpad(1f, 1f, false)
        )
        assertEquals(
            SidewaysDpad.right(true) or SidewaysDpad.down(true),
            pad.dpad(1f, 1f, true)
        )
    }
}
