package dev.pepotech.pepomote.control

/**
 * Mapa del mando físico (Bluetooth/USB) a los bits de [ButtonState].
 *
 * Puro, sin Android: se testea en la JVM igual que [DpadModel] o [StickMap].
 * El criterio es el mismo que el del mando universal del receptor
 * (`protocol/PROTOCOL.md`): botón por posición, no por nombre. Como los bits
 * disponibles cambian según el modo, la cruceta se pasa por [SidewaysDpad]
 * con el giro que ya usa la pantalla (`Route.sidewaysDpad`).
 */
object ExternalPadMap {
    /** Botones de un gamepad estándar que tienen equivalente en PMP. */
    enum class Button {
        A, B, X, Y,
        UP, DOWN, LEFT, RIGHT,
        L, R, ZL, ZR,
        STICK_L, STICK_R,
        PLUS, MINUS, HOME
    }

    /** Bit del protocolo de un botón, con el giro de la cruceta ya aplicado. */
    fun bit(button: Button, sideways: Boolean): Int = when (button) {
        Button.A -> ButtonState.A
        Button.B -> ButtonState.B
        Button.X -> ButtonState.X
        Button.Y -> ButtonState.Y
        Button.UP -> SidewaysDpad.up(sideways)
        Button.DOWN -> SidewaysDpad.down(sideways)
        Button.LEFT -> SidewaysDpad.left(sideways)
        Button.RIGHT -> SidewaysDpad.right(sideways)
        Button.L -> ButtonState.L
        Button.R -> ButtonState.R
        Button.ZL -> ButtonState.ZL
        Button.ZR -> ButtonState.ZR
        Button.STICK_L -> ButtonState.STICK_L
        Button.STICK_R -> ButtonState.STICK_R
        Button.PLUS -> ButtonState.PLUS
        Button.MINUS -> ButtonState.MINUS
        Button.HOME -> ButtonState.HOME
    }

    /**
     * Ejes de Android: −1..1, con +y hacia ABAJO. [StickMap] espera justo esa
     * convención (dx, dy en fracciones del radio) y devuelve +y ARRIBA, que es
     * lo que espera [ButtonState.setStick].
     */
    fun stick(x: Float, y: Float): Pair<Int, Int> = StickMap.map(x, y, 1f)

    /**
     * Hat de −1..1 → bits de cruceta. La mitad de anchura de brazo que espera
     * [DpadModel.dirs] es 0.5 (el vector de un hat ya va normalizado).
     */
    fun dpad(x: Float, y: Float, sideways: Boolean): Int =
        DpadModel.buttons(DpadModel.dirs(x, y, 0.5f), sideways)
}
