package com.eastonseidel.joyncon.ui

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.abs

data class StickPoint(val x: Float, val y: Float)

data class GamepadTestSnapshot(
    val deviceName: String = "Press any button or move a stick…",
    val vendorId: Int = 0,
    val productId: Int = 0,
    val connected: Boolean = false,
    // Standard W3C Gamepad API order:
    // 0:A, 1:B, 2:X, 3:Y, 4:LB, 5:RB, 6:LT, 7:RT, 8:Back, 9:Start,
    // 10:L3, 11:R3, 12:Up, 13:Down, 14:Left, 15:Right, 16:Home
    val buttons: List<Float> = List(17) { 0f },
    // 0:LX, 1:LY, 2:RX, 3:RY
    val axes: List<Float> = List(4) { 0f },
    val leftTrail: List<StickPoint> = emptyList(),
    val rightTrail: List<StickPoint> = emptyList(),
    val lastKeyLabel: String = "",
)

object GamepadTesterState {
    private val _snapshot = MutableStateFlow(GamepadTestSnapshot())
    val snapshot: StateFlow<GamepadTestSnapshot> = _snapshot

    @Volatile
    var active: Boolean = false

    @Volatile
    var recordCircularity: Boolean = false

    fun clearTrails() {
        _snapshot.value = _snapshot.value.copy(leftTrail = emptyList(), rightTrail = emptyList())
    }

    fun reset() {
        _snapshot.value = GamepadTestSnapshot()
    }

    fun isGamepadSource(source: Int): Boolean =
        (source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
            (source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK

    fun onKeyEvent(event: KeyEvent): Boolean {
        if (!active) return false
        val device = event.device ?: return false
        if (!isGamepadSource(event.source) && !isGamepadSource(device.sources)) return false

        val idx = buttonIndexFor(event.keyCode) ?: return false
        val pressed = event.action == KeyEvent.ACTION_DOWN
        val value = if (pressed) 1f else 0f

        val cur = _snapshot.value
        val nextButtons = cur.buttons.toMutableList()
        nextButtons[idx] = value
        _snapshot.value = cur.copy(
            deviceName = device.name ?: "Gamepad",
            vendorId = device.vendorId,
            productId = device.productId,
            connected = true,
            buttons = nextButtons,
            lastKeyLabel = "${KeyEvent.keyCodeToString(event.keyCode)} (B$idx)",
        )
        return true
    }

    fun onMotionEvent(event: MotionEvent): Boolean {
        if (!active) return false
        val device = event.device ?: return false
        if (!isGamepadSource(event.source) && !isGamepadSource(device.sources)) return false
        if (event.action != MotionEvent.ACTION_MOVE) return false

        val lx = cleanAxis(event.getAxisValue(MotionEvent.AXIS_X))
        val ly = cleanAxis(event.getAxisValue(MotionEvent.AXIS_Y))

        val hasZ = device.getMotionRange(MotionEvent.AXIS_Z, event.source) != null
        val hasRz = device.getMotionRange(MotionEvent.AXIS_RZ, event.source) != null
        val hasRx = device.getMotionRange(MotionEvent.AXIS_RX, event.source) != null
        val hasRy = device.getMotionRange(MotionEvent.AXIS_RY, event.source) != null

        val rx = cleanAxis(
            when {
                hasZ && hasRz -> event.getAxisValue(MotionEvent.AXIS_Z)
                hasRx -> event.getAxisValue(MotionEvent.AXIS_RX)
                else -> 0f
            }
        )
        val ry = cleanAxis(
            when {
                hasZ && hasRz -> event.getAxisValue(MotionEvent.AXIS_RZ)
                hasRy -> event.getAxisValue(MotionEvent.AXIS_RY)
                else -> 0f
            }
        )

        val lt = maxOf(
            event.getAxisValue(MotionEvent.AXIS_LTRIGGER),
            event.getAxisValue(MotionEvent.AXIS_BRAKE),
        ).coerceIn(0f, 1f)
        val rt = maxOf(
            event.getAxisValue(MotionEvent.AXIS_RTRIGGER),
            event.getAxisValue(MotionEvent.AXIS_GAS),
        ).coerceIn(0f, 1f)

        val hatX = event.getAxisValue(MotionEvent.AXIS_HAT_X)
        val hatY = event.getAxisValue(MotionEvent.AXIS_HAT_Y)

        val cur = _snapshot.value
        val nextButtons = cur.buttons.toMutableList()
        nextButtons[6] = lt
        nextButtons[7] = rt
        nextButtons[12] = if (hatY < -0.5f) 1f else 0f
        nextButtons[13] = if (hatY > 0.5f) 1f else 0f
        nextButtons[14] = if (hatX < -0.5f) 1f else 0f
        nextButtons[15] = if (hatX > 0.5f) 1f else 0f

        var nextLeftTrail = cur.leftTrail
        var nextRightTrail = cur.rightTrail
        if (recordCircularity) {
            if (abs(lx) > 0.05f || abs(ly) > 0.05f) {
                nextLeftTrail = (cur.leftTrail + StickPoint(lx, ly)).takeLast(400)
            }
            if (abs(rx) > 0.05f || abs(ry) > 0.05f) {
                nextRightTrail = (cur.rightTrail + StickPoint(rx, ry)).takeLast(400)
            }
        }

        _snapshot.value = cur.copy(
            deviceName = device.name ?: "Gamepad",
            vendorId = device.vendorId,
            productId = device.productId,
            connected = true,
            buttons = nextButtons,
            axes = listOf(lx, ly, rx, ry),
            leftTrail = nextLeftTrail,
            rightTrail = nextRightTrail,
        )
        return true
    }

    private fun cleanAxis(v: Float): Float = if (abs(v) < 0.0005f) 0f else v.coerceIn(-1f, 1f)

    private fun buttonIndexFor(keyCode: Int): Int? = when (keyCode) {
        KeyEvent.KEYCODE_BUTTON_A -> 0
        KeyEvent.KEYCODE_BUTTON_B -> 1
        KeyEvent.KEYCODE_BUTTON_X -> 2
        KeyEvent.KEYCODE_BUTTON_Y -> 3
        KeyEvent.KEYCODE_BUTTON_L1 -> 4
        KeyEvent.KEYCODE_BUTTON_R1 -> 5
        KeyEvent.KEYCODE_BUTTON_L2 -> 6
        KeyEvent.KEYCODE_BUTTON_R2 -> 7
        KeyEvent.KEYCODE_BUTTON_SELECT -> 8
        KeyEvent.KEYCODE_BUTTON_START -> 9
        KeyEvent.KEYCODE_BUTTON_THUMBL -> 10
        KeyEvent.KEYCODE_BUTTON_THUMBR -> 11
        KeyEvent.KEYCODE_DPAD_UP -> 12
        KeyEvent.KEYCODE_DPAD_DOWN -> 13
        KeyEvent.KEYCODE_DPAD_LEFT -> 14
        KeyEvent.KEYCODE_DPAD_RIGHT -> 15
        KeyEvent.KEYCODE_BUTTON_MODE -> 16
        else -> null
    }
}
