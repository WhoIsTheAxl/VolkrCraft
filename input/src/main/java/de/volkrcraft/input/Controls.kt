/*
 * VolkrCraft (not part of upstream Minosoft)
 *
 * Touch layouts and gamepad mappings as data. Both are user-editable; nothing here
 * knows about Android or about gameplay.
 */

package de.volkrcraft.input

/** Where a control is meaningful. Controls are filtered by context before they are drawn or sampled. */
enum class GameContext {
    IN_GAME,
    INVENTORY,
    CHAT,
    MENU,
}

enum class ControlKind {
    BUTTON,
    MOVEMENT,
    LOOK_AREA,
    HOTBAR,
}

/** What a touch control feeds into the intent layer. */
sealed interface ControlBinding {
    data class Button(val action: Action) : ControlBinding

    data class Movement(
        val floating: Boolean = false,
        val deadzone: Float = 0.15f,
        val curveExponent: Float = 1f,
    ) : ControlBinding

    data object Look : ControlBinding

    data object Hotbar : ControlBinding
}

/**
 * One on-screen control.
 *
 * [anchorX]/[anchorY] are fractions of the safe area (0..1), so a layout survives any
 * screen size, aspect ratio or notch. Sizes are in dp, not pixels.
 */
data class TouchControl(
    val id: String,
    val kind: ControlKind,
    val binding: ControlBinding,
    val anchorX: Float,
    val anchorY: Float,
    val widthDp: Float,
    val heightDp: Float = widthDp,
    val opacity: Float = 0.6f,
    val sizeGroup: String = "default",
    val visibleIn: Set<GameContext> = setOf(GameContext.IN_GAME),
) {
    init {
        require(id.isNotBlank()) { "control id must not be blank" }
        require(anchorX in 0f..1f) { "anchorX must be 0..1, was $anchorX" }
        require(anchorY in 0f..1f) { "anchorY must be 0..1, was $anchorY" }
        require(widthDp > 0f) { "widthDp must be positive, was $widthDp" }
        require(heightDp > 0f) { "heightDp must be positive, was $heightDp" }
        require(opacity in 0f..1f) { "opacity must be 0..1, was $opacity" }
    }
}

enum class BreakMode {
    /** Hold to break, the Bedrock default. */
    HOLD,

    /** Tap to start breaking, tap again to stop. */
    TAP,
}

/** A complete touch layout. Presets are just instances of this. */
data class TouchLayout(
    val id: String,
    val name: String,
    val controls: List<TouchControl>,
    val lookSensitivity: Float = 1f,
    val invertLookY: Boolean = false,
    val movementSensitivity: Float = 1f,
    val breakMode: BreakMode = BreakMode.HOLD,
    val autoJump: Boolean = false,
    val leftHanded: Boolean = false,
) {
    fun controlsFor(context: GameContext): List<TouchControl> = controls.filter { context in it.visibleIn }

    /** Mirrors anchors horizontally, for left-handed play. */
    fun mirrored(): TouchLayout = copy(
        id = "$id-left",
        leftHanded = true,
        controls = controls.map { it.copy(anchorX = 1f - it.anchorX, id = "${it.id}-left") },
    )
}

/** Physical gamepad controls. Axes are reported separately because they are continuous. */
enum class GamepadControl {
    A, B, X, Y,
    LEFT_BUMPER, RIGHT_BUMPER, LEFT_TRIGGER, RIGHT_TRIGGER,
    BACK, START, LEFT_STICK_BUTTON, RIGHT_STICK_BUTTON,
    DPAD_UP, DPAD_DOWN, DPAD_LEFT, DPAD_RIGHT,
}

/** One gamepad control bound to either an action or an axis. */
data class GamepadBinding(
    val control: GamepadControl,
    val action: Action? = null,
    val axis: Axis? = null,
    val scale: Float = 1f,
    val invert: Boolean = false,
) {
    init {
        require((action == null) != (axis == null)) { "a binding is either an action or an axis, not both" }
    }
}

/** Stick configuration, kept separate from the button table because it is tuned differently. */
data class StickSettings(
    val deadzone: Float = 0.15f,
    val curveExponent: Float = 1.6f,
    val lookSensitivity: Float = 1f,
    val invertLookY: Boolean = false,
)

data class GamepadMapping(
    val id: String,
    val name: String,
    val buttons: List<GamepadBinding>,
    val leftStick: StickSettings = StickSettings(curveExponent = 1.6f),
    val rightStick: StickSettings = StickSettings(curveExponent = 1f),
) {
    fun actionFor(control: GamepadControl): Action? = buttons.firstOrNull { it.control == control }?.action
}
