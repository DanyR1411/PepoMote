package dev.pepotech.pepomote.control

import android.os.Looper
import android.view.InputDevice
import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@LooperMode(LooperMode.Mode.PAUSED)
class ExternalPadTest {

    private val noFeedback: (Int, Boolean) -> Unit = { _, _ -> }

    @Before
    fun setUp() {
        ExternalPad.releaseAll()
        ButtonState.reset()
    }

    private fun key(
        action: Int,
        keyCode: Int,
        repeat: Int = 0,
        device: Int = 7,
        source: Int = InputDevice.SOURCE_GAMEPAD
    ) = KeyEvent(0L, 0L, action, keyCode, repeat, 0, device, 0, 0, source)

    @Test
    fun pulsaYConsumeSoloBotonesDeMando() {
        assertTrue(ExternalPad.key(key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_A), true, false, noFeedback))
        assertEquals(ButtonState.A, ButtonState.current() and ButtonState.A)

        // El auto-repetido del SO no vuelve a disparar el latch.
        assertTrue(ExternalPad.key(key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_A, repeat = 2), true, false, noFeedback))
        assertEquals(ButtonState.A, ButtonState.current() and ButtonState.A)

        // La cruceta de un teclado no se coge (sí un BUTTON_A mal etiquetado).
        assertFalse(
            ExternalPad.key(
                key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_UP, source = InputDevice.SOURCE_KEYBOARD),
                true, false, noFeedback
            )
        )

        assertTrue(ExternalPad.key(key(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BUTTON_A), true, false, noFeedback))
        shadowOf(Looper.getMainLooper()).idleFor(100L, TimeUnit.MILLISECONDS)
        assertEquals(0, ButtonState.current() and ButtonState.A)
    }

    @Test
    fun inactivoNoConsumeNada() {
        assertFalse(ExternalPad.key(key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_A), false, false, noFeedback))
        assertEquals(0, ButtonState.current())
    }

    @Test
    fun ignoraUnSegundoMando() {
        assertTrue(ExternalPad.key(key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_A, device = 7), true, false, noFeedback))
        assertFalse(ExternalPad.key(key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_B, device = 9), true, false, noFeedback))
        assertEquals(ButtonState.A, ButtonState.current() and ButtonState.A)
        assertEquals(0, ButtonState.current() and ButtonState.B)
    }

    @Test
    fun crucetaUsaElMismoGiroQueLaPantalla() {
        assertTrue(ExternalPad.key(key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_UP), true, true, noFeedback))
        assertEquals(ButtonState.DPAD_RIGHT, ButtonState.current() and ButtonState.DPAD_RIGHT)
        assertEquals(0, ButtonState.current() and ButtonState.DPAD_UP)
    }

    @Test
    fun soltarTodoDejaLosBotonesYSticksEnReposo() {
        assertTrue(ExternalPad.key(key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_X), true, false, noFeedback))
        assertEquals(ButtonState.X, ButtonState.current() and ButtonState.X)
        ExternalPad.releaseAll()
        shadowOf(Looper.getMainLooper()).idleFor(100L, TimeUnit.MILLISECONDS)
        assertEquals(0, ButtonState.current())
        assertEquals(0, ButtonState.stickX())
        assertEquals(0, ButtonState.stickY())
        assertEquals(0, ButtonState.stickRX())
        assertEquals(0, ButtonState.stickRY())
    }

    @Test
    fun ecoVisualLlegaAlRegistroDeLaPantalla() {
        val seen = mutableListOf<Pair<Int, Boolean>>()
        assertTrue(
            ExternalPad.key(key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_B), true, false) { bit, down ->
                seen.add(bit to down)
            }
        )
        assertEquals(listOf(ButtonState.B to true), seen)
    }
}
