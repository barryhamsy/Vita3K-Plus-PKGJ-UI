package org.vita3k.emulator.ui.vita

import android.view.KeyEvent

enum class VitaNavAction {
    Up,
    Down,
    Left,
    Right,
    Confirm,
    Back,
    Menu,
    Install,
    Settings
}

object VitaControllerBus {
    @Volatile
    var isActive: Boolean = false

    @Volatile
    var onAction: ((VitaNavAction) -> Unit)? = null

    fun isHandledKey(keyCode: Int): Boolean {
        return when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_BUTTON_A,
            KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_BUTTON_B,
            KeyEvent.KEYCODE_BUTTON_X,
            KeyEvent.KEYCODE_BUTTON_Y,
            KeyEvent.KEYCODE_BUTTON_START,
            KeyEvent.KEYCODE_MENU -> true
            else -> false
        }
    }

    fun dispatchKey(keyCode: Int): Boolean {
        if (!isActive) return false
        val handler = onAction ?: return false
        val action = when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> VitaNavAction.Up
            KeyEvent.KEYCODE_DPAD_DOWN -> VitaNavAction.Down
            KeyEvent.KEYCODE_DPAD_LEFT -> VitaNavAction.Left
            KeyEvent.KEYCODE_DPAD_RIGHT -> VitaNavAction.Right
            KeyEvent.KEYCODE_BUTTON_A,
            KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_DPAD_CENTER -> VitaNavAction.Confirm
            KeyEvent.KEYCODE_BUTTON_B -> VitaNavAction.Back
            KeyEvent.KEYCODE_BUTTON_X -> VitaNavAction.Install
            KeyEvent.KEYCODE_BUTTON_Y -> VitaNavAction.Menu
            KeyEvent.KEYCODE_BUTTON_START,
            KeyEvent.KEYCODE_MENU -> VitaNavAction.Settings
            else -> return false
        }
        handler(action)
        return true
    }

    fun dispatchDirection(dx: Int, dy: Int): Boolean {
        if (!isActive) return false
        val handler = onAction ?: return false
        var emitted = false
        if (dx < 0) { handler(VitaNavAction.Left); emitted = true }
        if (dx > 0) { handler(VitaNavAction.Right); emitted = true }
        if (dy < 0) { handler(VitaNavAction.Up); emitted = true }
        if (dy > 0) { handler(VitaNavAction.Down); emitted = true }
        return emitted
    }
}
