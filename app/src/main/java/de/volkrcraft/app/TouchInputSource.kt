package de.volkrcraft.app

import de.volkrcraft.input.AxisShaping
import de.volkrcraft.input.ControlBinding
import de.volkrcraft.input.ControlKind
import de.volkrcraft.input.IntentBus
import de.volkrcraft.input.TouchControl
import de.volkrcraft.input.TouchLayout
import kotlin.math.hypot

/**
 * Translates Android pointer events into intents.
 *
 * A pointer either lands on a control or it does not. Pointers that miss every
 * control are look drags, which is what gives the scheme its "drag anywhere on
 * the right to look" feel without reserving a visible region for it.
 */
class TouchInputSource(
    private val layout: TouchLayout,
    private val density: Float,
) {
    private class Stick(val centerX: Float, val centerY: Float, val radius: Float) {
        var x: Float = centerX
        var y: Float = centerY
    }

    private val pointers = HashMap<Int, TouchControl?>()
    private val sticks = HashMap<Int, Stick>()
    private val lastX = HashMap<Int, Float>()
    private val lastY = HashMap<Int, Float>()

    private var geometry: List<ControlGeometry> = emptyList()
    private var lookAccumulatorX = 0f
    private var lookAccumulatorY = 0f
    private var pendingHotbarSlot: Int? = null

    private val movementBinding: ControlBinding.Movement =
        (layout.controls.firstOrNull { it.kind == ControlKind.MOVEMENT }?.binding as? ControlBinding.Movement)
            ?: ControlBinding.Movement()

    val pointerCount: Int get() = pointers.size

    fun updateGeometry(value: List<ControlGeometry>) {
        geometry = value
    }

    fun down(id: Int, x: Float, y: Float) {
        val hit = geometry.lastOrNull { it.contains(x, y) }
        pointers[id] = hit?.control
        lastX[id] = x
        lastY[id] = y
        if (hit != null) {
            when (hit.control.kind) {
                ControlKind.MOVEMENT -> sticks[id] = Stick(hit.rect.centerX(), hit.rect.centerY(), hit.rect.width() / 2f)
                ControlKind.HOTBAR -> pendingHotbarSlot = slotAt(hit, x)
                else -> Unit
            }
        }
    }

    fun move(id: Int, x: Float, y: Float) {
        if (!pointers.containsKey(id)) return
        val control = pointers[id]
        val previousX = lastX[id]
        val previousY = lastY[id]

        when {
            control == null -> {
                if (previousX != null && previousY != null) {
                    lookAccumulatorX += (x - previousX) / density * layout.lookSensitivity
                    val invert = if (layout.invertLookY) -1f else 1f
                    lookAccumulatorY += (y - previousY) / density * layout.lookSensitivity * invert
                }
            }

            control.kind == ControlKind.MOVEMENT -> {
                sticks[id]?.let {
                    it.x = x
                    it.y = y
                }
            }

            control.kind == ControlKind.HOTBAR -> {
                geometry.firstOrNull { it.control === control }?.let { pendingHotbarSlot = slotAt(it, x) }
            }

            else -> Unit
        }

        lastX[id] = x
        lastY[id] = y
    }

    fun up(id: Int) {
        pointers.remove(id)
        sticks.remove(id)
        lastX.remove(id)
        lastY.remove(id)
    }

    /** Called once per tick, after [IntentBus.beginTick] and before [IntentBus.endTick]. */
    fun sample(bus: IntentBus) {
        for ((_, stick) in sticks) {
            val radius = if (stick.radius > 0f) stick.radius else 1f
            var dx = (stick.x - stick.centerX) / radius
            var dy = (stick.y - stick.centerY) / radius

            val length = hypot(dx, dy)
            if (length > 1f) {
                dx /= length
                dy /= length
            }

            dx = AxisShaping.curve(AxisShaping.deadzone(dx, movementBinding.deadzone), movementBinding.curveExponent)
            dy = AxisShaping.curve(AxisShaping.deadzone(dy, movementBinding.deadzone), movementBinding.curveExponent)

            // Screen y grows downwards; forward movement is negative y.
            bus.addMovement(dx * layout.movementSensitivity, -dy * layout.movementSensitivity)
        }

        if (lookAccumulatorX != 0f || lookAccumulatorY != 0f) {
            bus.addLook(lookAccumulatorX, lookAccumulatorY)
            lookAccumulatorX = 0f
            lookAccumulatorY = 0f
        }

        for (control in pointers.values) {
            val binding = control?.binding
            if (binding is ControlBinding.Button) bus.hold(binding.action)
        }

        pendingHotbarSlot?.let {
            bus.selectHotbar(it)
            pendingHotbarSlot = null
        }
    }

    fun clear() {
        pointers.clear()
        sticks.clear()
        lastX.clear()
        lastY.clear()
        lookAccumulatorX = 0f
        lookAccumulatorY = 0f
        pendingHotbarSlot = null
    }

    private fun slotAt(geometry: ControlGeometry, x: Float): Int {
        val slots = 9
        val slotWidth = geometry.rect.width() / slots
        if (slotWidth <= 0f) return 0
        return ((x - geometry.rect.left) / slotWidth).toInt().coerceIn(0, slots - 1)
    }
}
