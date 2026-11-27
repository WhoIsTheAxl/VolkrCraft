package de.volkrcraft.app

import de.volkrcraft.input.Action
import de.volkrcraft.input.ControlBinding
import de.volkrcraft.input.ControlKind
import de.volkrcraft.input.TouchControl
import de.volkrcraft.input.TouchLayout

/**
 * Shipped layouts. These are ordinary [TouchLayout] values, so a user-edited layout
 * is the same kind of object and needs no separate code path.
 */
object DefaultLayouts {
    fun classic(): TouchLayout = TouchLayout(
        id = "classic",
        name = "Classic",
        controls = listOf(
            TouchControl(
                id = "stick",
                kind = ControlKind.MOVEMENT,
                binding = ControlBinding.Movement(deadzone = 0.15f, curveExponent = 1.4f),
                anchorX = 0.16f,
                anchorY = 0.74f,
                widthDp = 132f,
                opacity = 0.35f,
            ),
            TouchControl(
                id = "jump",
                kind = ControlKind.BUTTON,
                binding = ControlBinding.Button(Action.JUMP),
                anchorX = 0.845f,
                anchorY = 0.70f,
                widthDp = 62f,
            ),
            TouchControl(
                id = "attack",
                kind = ControlKind.BUTTON,
                binding = ControlBinding.Button(Action.ATTACK),
                anchorX = 0.70f,
                anchorY = 0.86f,
                widthDp = 68f,
            ),
            TouchControl(
                id = "use",
                kind = ControlKind.BUTTON,
                binding = ControlBinding.Button(Action.USE),
                anchorX = 0.845f,
                anchorY = 0.88f,
                widthDp = 56f,
            ),
            TouchControl(
                id = "sneak",
                kind = ControlKind.BUTTON,
                binding = ControlBinding.Button(Action.SNEAK),
                anchorX = 0.595f,
                anchorY = 0.90f,
                widthDp = 50f,
            ),
            TouchControl(
                id = "sprint",
                kind = ControlKind.BUTTON,
                binding = ControlBinding.Button(Action.SPRINT),
                anchorX = 0.955f,
                anchorY = 0.60f,
                widthDp = 46f,
            ),
            TouchControl(
                id = "inventory",
                kind = ControlKind.BUTTON,
                binding = ControlBinding.Button(Action.OPEN_INVENTORY),
                anchorX = 0.055f,
                anchorY = 0.09f,
                widthDp = 46f,
            ),
            TouchControl(
                id = "hotbar",
                kind = ControlKind.HOTBAR,
                binding = ControlBinding.Hotbar,
                anchorX = 0.5f,
                anchorY = 0.945f,
                widthDp = 312f,
                heightDp = 34f,
                opacity = 0.5f,
            ),
        ),
    )
}
