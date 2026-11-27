package de.volkrcraft.app

import android.graphics.RectF
import de.volkrcraft.input.ControlKind
import de.volkrcraft.input.GameContext
import de.volkrcraft.input.TouchControl
import de.volkrcraft.input.TouchLayout

/**
 * A layout control resolved to pixels for the current surface.
 *
 * The layout itself stores fractions of the safe area, so geometry is recomputed
 * whenever the surface size changes rather than being stored in the layout.
 */
class ControlGeometry(
    val control: TouchControl,
    val rect: RectF,
) {
    val radius: Float get() = minOf(rect.width(), rect.height()) / 2f

    fun contains(x: Float, y: Float): Boolean {
        if (control.kind == ControlKind.HOTBAR) return rect.contains(x, y)
        val dx = x - rect.centerX()
        val dy = y - rect.centerY()
        // Movement sticks are grabbable slightly outside their visual circle.
        val tolerance = if (control.kind == ControlKind.MOVEMENT) radius * 1.5f else radius
        return dx * dx + dy * dy <= tolerance * tolerance
    }

    companion object {
        fun build(layout: TouchLayout, width: Int, height: Int, density: Float): List<ControlGeometry> =
            layout.controlsFor(GameContext.IN_GAME)
                .filter { it.kind != ControlKind.LOOK_AREA }
                .map { control ->
                    val w = control.widthDp * density
                    val h = control.heightDp * density
                    val cx = control.anchorX * width
                    val cy = control.anchorY * height
                    ControlGeometry(
                        control = control,
                        rect = RectF(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f),
                    )
                }
    }
}
