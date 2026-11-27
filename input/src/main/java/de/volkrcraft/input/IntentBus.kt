/*
 * VolkrCraft (not part of upstream Minosoft)
 *
 * The narrow waist between input devices and game logic.
 */

package de.volkrcraft.input

import kotlin.math.abs
import kotlin.math.pow

/** Per-device axis shaping. Applied by sources, so each device stays separately tunable. */
object AxisShaping {
    /** Rescales a raw axis so that values below [threshold] read as zero and the rest spans 0..1 smoothly. */
    fun deadzone(value: Float, threshold: Float): Float {
        if (threshold <= 0f) return value
        val magnitude = abs(value)
        if (magnitude <= threshold) return 0f
        val scaled = (magnitude - threshold) / (1f - threshold)
        return if (value < 0f) -scaled else scaled
    }

    /** Non-linear response curve. [exponent] of 1 is linear, above 1 is finer near the centre. */
    fun curve(value: Float, exponent: Float): Float {
        if (exponent == 1f) return value
        val magnitude = abs(value).pow(exponent)
        return if (value < 0f) -magnitude else magnitude
    }

    /**
     * Converts a pointer delta in pixels into a look delta for this tick.
     * [sensitivity] is a multiplier where 1.0 is the calibrated default.
     */
    fun lookDelta(pixels: Float, sensitivity: Float): Float = pixels * sensitivity
}

/**
 * Accumulates device input for one tick and produces a single [IntentState].
 *
 * Sources call the `add*`/`hold` methods; the game reads [state] after [endTick].
 * Both touch and gamepad can feed the same bus in the same tick: continuous inputs
 * sum and clamp, actions union.
 */
class IntentBus {
    private var moveX = 0f
    private var moveY = 0f
    private var lookX = 0f
    private var lookY = 0f
    private var heldActions = HashSet<Action>()
    private var hotbarSlot: Int? = null
    private var hotbarScroll = 0

    private var previouslyHeld: Set<Action> = emptySet()
    private var tapped: Set<Action> = emptySet()

    var state: IntentState = IntentState.EMPTY
        private set

    /** Clears the accumulators. Call once per tick, before sampling sources. */
    fun beginTick() {
        moveX = 0f
        moveY = 0f
        lookX = 0f
        lookY = 0f
        heldActions = HashSet()
        hotbarSlot = null
        hotbarScroll = 0
        tapped = emptySet()
    }

    fun addMovement(x: Float, y: Float) {
        moveX += x
        moveY += y
    }

    fun addLook(dx: Float, dy: Float) {
        lookX += dx
        lookY += dy
    }

    /** Marks an action as held for this tick. Sources call this for as long as the control is down. */
    fun hold(action: Action) {
        heldActions += action
    }

    /** A one-shot action (a tap, a key press) without repeating on the next tick. */
    fun tap(action: Action) {
        heldActions += action
        tapped += action
    }

    fun selectHotbar(slot: Int) {
        hotbarSlot = slot
    }

    fun scrollHotbar(delta: Int) {
        hotbarScroll += delta
    }

    /** Closes the tick: clamps axes, derives press/release edges, returns the snapshot. */
    fun endTick(): IntentState {
        val currentHeld = heldActions.toSet()
        val pressed = (currentHeld - previouslyHeld) + tapped
        val released = previouslyHeld - currentHeld
        previouslyHeld = currentHeld
        tapped = emptySet()

        state = IntentState(
            moveX = clampAxis(moveX),
            moveY = clampAxis(moveY),
            lookX = lookX,
            lookY = lookY,
            held = currentHeld,
            pressed = pressed,
            released = released,
            hotbarSlot = hotbarSlot,
            hotbarScroll = hotbarScroll,
        )
        return state
    }

    /** Drops all state, e.g. when the window loses focus or the player opens a menu. */
    fun reset() {
        beginTick()
        previouslyHeld = emptySet()
        state = IntentState.EMPTY
    }

    private fun clampAxis(value: Float): Float = when {
        value > 1f -> 1f
        value < -1f -> -1f
        else -> value
    }
}
