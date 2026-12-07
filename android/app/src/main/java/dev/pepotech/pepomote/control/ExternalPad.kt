package dev.pepotech.pepomote.control

import android.view.InputDevice
import android.view.InputEvent
import android.view.KeyEvent
import android.view.MotionEvent

private typealias PadButton = ExternalPadMap.Button

/**
 * Mando físico HID (Bluetooth/USB) conectado al móvil: traduce `KeyEvent` y
 * `MotionEvent` a [ButtonState], por donde ya pasan los toques de pantalla.
 * No toca [dev.pepotech.pepomote.sensor.MotionEngine], `ButtonDelivery`, el
 * códec ni la red: la pulsación mínima y el empaquetado ya están ahí.
 *
 * Solo se usan eventos de un mando (`SOURCE_GAMEPAD`/`SOURCE_JOYSTICK`) y del
 * primer dispositivo que envía algo, para que un segundo mando o un teclado
 * no muevan los botones. Android solo entrega estos eventos a la Activity en
 * foco: con la app en segundo plano no hay eventos (el enlace sigue vivo,
 * como con la doble pantalla).
 */
object ExternalPad {
    private const val NO_DEVICE = -1

    /** Bits que esta fuente puede mantener; se recorren en [publish]. */
    private val BUTTON_BITS = intArrayOf(
        ButtonState.A, ButtonState.B, ButtonState.X, ButtonState.Y,
        ButtonState.DPAD_UP, ButtonState.DPAD_DOWN, ButtonState.DPAD_LEFT, ButtonState.DPAD_RIGHT,
        ButtonState.L, ButtonState.R, ButtonState.ZL, ButtonState.ZR,
        ButtonState.STICK_L, ButtonState.STICK_R,
        ButtonState.PLUS, ButtonState.MINUS, ButtonState.HOME
    )

    private var deviceId = NO_DEVICE
    private var keyHeld = 0
    private var motionHeld = 0
    private var held = 0
    private var stickL = 0 to 0
    private var stickR = 0 to 0
    private var feedback: (Int, Boolean) -> Unit = { _, _ -> }

    /**
     * Tecla de un mando. @return true si la hemos consumido (el `DOWN` no debe
     * mover el foco de Compose ni llegar a los atajos del sistema).
     */
    fun key(
        event: KeyEvent,
        active: Boolean,
        sideways: Boolean,
        feedback: (Int, Boolean) -> Unit
    ): Boolean {
        // Algunos mandos reportan sus botones como KEYBOARD; los BUTTON_*
        // se aceptan igual, pero la cruceta de un teclado no (isGamepadButton
        // de Android también cuenta DPAD_* como botón de mando).
        if (!active || !(isGamepad(event) || isGamepadButtonCode(event.keyCode)) ||
            !owns(event.deviceId)
        ) return false
        this.feedback = feedback
        val button = mapKey(event.keyCode, event) ?: return false
        val bit = ExternalPadMap.bit(button, sideways)
        when (event.action) {
            KeyEvent.ACTION_DOWN -> {
                // La repetición del SO no debe re-disparar el PressLatch.
                if (event.repeatCount > 0) return true
                keyHeld = keyHeld or bit
            }

            KeyEvent.ACTION_UP -> keyHeld = keyHeld and bit.inv()

            else -> return false
        }
        publish()
        return true
    }

    /**
     * Ejes del mando: stick izquierdo (X/Y), derecho (Z/RZ), hat (HAT_X/Y) y
     * gatillos analógicos (LTRIGGER/RTRIGGER, con umbral 0.5 para ZL/ZR).
     * Solo se leen los ejes que el dispositivo declara: así un evento del
     * stick derecho no pone a cero el izquierdo.
     */
    fun motion(
        event: MotionEvent,
        active: Boolean,
        sideways: Boolean,
        feedback: (Int, Boolean) -> Unit
    ): Boolean {
        if (!active || !isGamepad(event) || event.actionMasked != MotionEvent.ACTION_MOVE) return false
        if (!owns(event.deviceId)) return false
        this.feedback = feedback

        var used = false
        if (hasAxis(event, MotionEvent.AXIS_X) && hasAxis(event, MotionEvent.AXIS_Y)) {
            stickL = ExternalPadMap.stick(
                event.getAxisValue(MotionEvent.AXIS_X),
                event.getAxisValue(MotionEvent.AXIS_Y)
            )
            ButtonState.setStick(stickL.first, stickL.second)
            used = true
        }
        if (hasAxis(event, MotionEvent.AXIS_Z) && hasAxis(event, MotionEvent.AXIS_RZ)) {
            stickR = ExternalPadMap.stick(
                event.getAxisValue(MotionEvent.AXIS_Z),
                event.getAxisValue(MotionEvent.AXIS_RZ)
            )
            ButtonState.setStick2(stickR.first, stickR.second)
            used = true
        }

        var mask = 0
        if (hasAxis(event, MotionEvent.AXIS_HAT_X) && hasAxis(event, MotionEvent.AXIS_HAT_Y)) {
            mask = mask or ExternalPadMap.dpad(
                event.getAxisValue(MotionEvent.AXIS_HAT_X),
                event.getAxisValue(MotionEvent.AXIS_HAT_Y),
                sideways
            )
        }
        // Si el mando da gatillo analógico, manda el eje; si no, manda el botón.
        if (hasAxis(event, MotionEvent.AXIS_LTRIGGER) &&
            event.getAxisValue(MotionEvent.AXIS_LTRIGGER) > 0.5f
        ) mask = mask or ButtonState.ZL
        if (hasAxis(event, MotionEvent.AXIS_RTRIGGER) &&
            event.getAxisValue(MotionEvent.AXIS_RTRIGGER) > 0.5f
        ) mask = mask or ButtonState.ZR

        if (mask != motionHeld) {
            motionHeld = mask
            publish()
        }
        return used || mask != 0
    }

    /** Todo suelto: se pierde el foco, se cierra el teclado, se apaga el ajuste. */
    fun releaseAll() {
        keyHeld = 0
        motionHeld = 0
        stickL = 0 to 0
        stickR = 0 to 0
        deviceId = NO_DEVICE
        ButtonState.setStick(0, 0)
        ButtonState.setStick2(0, 0)
        publish()
    }

    /** Tras un `ButtonState.reset()` (cambio de modo, scanner…) con el mando aún pulsado. */
    fun reapply() {
        ButtonState.setStick(stickL.first, stickL.second)
        ButtonState.setStick2(stickR.first, stickR.second)
        publish()
    }

    private fun owns(id: Int): Boolean {
        if (deviceId == NO_DEVICE) deviceId = id
        return deviceId == id
    }

    // Los SOURCE_* comparten bits de clase (SOURCE_CLASS_MASK), así que un
    // `source and GAMEPAD != 0` coge también un teclado. isFromSource compara
    // clase y tipo como Android espera.
    private fun isGamepad(event: InputEvent): Boolean =
        event.isFromSource(InputDevice.SOURCE_GAMEPAD) ||
            event.isFromSource(InputDevice.SOURCE_JOYSTICK)

    /** Solo los keycodes BUTTON_* (96..110): ni DPAD_* ni teclas de teclado. */
    private fun isGamepadButtonCode(keyCode: Int): Boolean =
        keyCode in KeyEvent.KEYCODE_BUTTON_A..KeyEvent.KEYCODE_BUTTON_MODE

    private fun hasAxis(event: MotionEvent, axis: Int): Boolean =
        event.device?.getMotionRange(axis) != null

    private fun mapKey(keyCode: Int, event: KeyEvent): PadButton? = when (keyCode) {
        KeyEvent.KEYCODE_BUTTON_A -> PadButton.A
        KeyEvent.KEYCODE_BUTTON_B -> PadButton.B
        KeyEvent.KEYCODE_BUTTON_X -> PadButton.X
        KeyEvent.KEYCODE_BUTTON_Y -> PadButton.Y
        KeyEvent.KEYCODE_DPAD_UP -> PadButton.UP
        KeyEvent.KEYCODE_DPAD_DOWN -> PadButton.DOWN
        KeyEvent.KEYCODE_DPAD_LEFT -> PadButton.LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT -> PadButton.RIGHT
        KeyEvent.KEYCODE_BUTTON_L1 -> PadButton.L
        KeyEvent.KEYCODE_BUTTON_R1 -> PadButton.R
        KeyEvent.KEYCODE_BUTTON_L2 ->
            if (hasAxis(event, MotionEvent.AXIS_LTRIGGER)) null else PadButton.ZL

        KeyEvent.KEYCODE_BUTTON_R2 ->
            if (hasAxis(event, MotionEvent.AXIS_RTRIGGER)) null else PadButton.ZR

        KeyEvent.KEYCODE_BUTTON_THUMBL -> PadButton.STICK_L
        KeyEvent.KEYCODE_BUTTON_THUMBR -> PadButton.STICK_R
        KeyEvent.KEYCODE_BUTTON_START -> PadButton.PLUS
        KeyEvent.KEYCODE_BUTTON_SELECT -> PadButton.MINUS
        KeyEvent.KEYCODE_BUTTON_MODE -> PadButton.HOME
        else -> null
    }

    private fun hasAxis(event: KeyEvent, axis: Int): Boolean =
        event.device?.getMotionRange(axis) != null

    /** Un solo flanco por bit, con el eco visual y sonoro que ya hace la pantalla. */
    private fun publish() {
        val wanted = keyHeld or motionHeld
        val diff = held xor wanted
        held = wanted
        for (bit in BUTTON_BITS) {
            if (diff and bit == 0) continue
            val down = wanted and bit != 0
            ButtonState.set(bit, down)
            feedback(bit, down)
        }
    }
}
