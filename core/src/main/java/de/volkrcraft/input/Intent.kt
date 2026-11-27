/*
 * VolkrCraft (not part of upstream Minosoft)
 *
 * Device-independent player intents. Game logic consumes these and never asks
 * which device produced them; see docs/INPUT-AND-VERSIONS in the chat artifact
 * for the design.
 */

package de.volkrcraft.input

/** A discrete player action. Every input device maps onto these. */
enum class Action {
    JUMP,
    SNEAK,
    SPRINT,
    ATTACK,
    USE,
    INTERACT,
    DROP_ITEM,
    SWAP_OFFHAND,
    OPEN_INVENTORY,
    OPEN_CHAT,
    TOGGLE_PERSPECTIVE,
    PICK_BLOCK,
    PAUSE,
    ;

    companion object {
        val ALL: List<Action> = entries.toList()
    }
}

/** Continuous inputs. Movement axes are normalised to -1..1, look axes are deltas. */
enum class Axis {
    MOVE_X,
    MOVE_Y,
    LOOK_X,
    LOOK_Y,
}

/**
 * An immutable snapshot of what the player wants this tick.
 *
 * Edge sets are computed once, by [IntentBus], so that every device gets identical
 * press/release semantics regardless of its native event model.
 */
class IntentState(
    val moveX: Float = 0f,
    val moveY: Float = 0f,
    val lookX: Float = 0f,
    val lookY: Float = 0f,
    val held: Set<Action> = emptySet(),
    val pressed: Set<Action> = emptySet(),
    val released: Set<Action> = emptySet(),
    val hotbarSlot: Int? = null,
    val hotbarScroll: Int = 0,
) {
    fun isHeld(action: Action): Boolean = action in held

    fun wasPressed(action: Action): Boolean = action in pressed

    fun wasReleased(action: Action): Boolean = action in released

    /** True when anything directional is being asked for. */
    val hasMovement: Boolean get() = moveX != 0f || moveY != 0f

    val hasLook: Boolean get() = lookX != 0f || lookY != 0f

    companion object {
        val EMPTY: IntentState = IntentState()
    }
}
