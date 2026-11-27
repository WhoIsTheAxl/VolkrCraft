/*
 * VolkrCraft (not part of upstream Minosoft)
 *
 * The render seam.
 *
 * `RenderSurfaceView` owns the EGL display, the GLES context and the thread that
 * talks to them; a `RenderBackend` only ever gets called with that context
 * current. That split is the Android answer to Minosoft's own
 * `de.bixilon.minosoft.gui.rendering.system.base.RenderSystem` + `RenderSystemFactory`
 * + `WindowFactory` seams: the window and the drawing live on opposite sides of
 * an interface, so replacing the clear-colour backend with the real Minosoft
 * `RenderSystem` adapter does not touch the surface code.
 */

package de.volkrcraft.render

/** What the driver actually gave us, once the context is current. */
data class GlInfo(
    /** The full `GL_VERSION` string, driver quirks included. */
    val version: String,
    val vendor: String,
    val renderer: String,
    val major: Int,
    val minor: Int,
) {
    /** GLES 3.1 is the floor the renderer plan is built on. */
    val atLeast31: Boolean get() = major > 3 || (major == 3 && minor >= 1)

    val apiName: String get() = "OpenGL ES $major.$minor"
}

/**
 * Everything drawn goes through here. Calls arrive on the GL thread, in this
 * order: [create], [resize] (always before the first [drawFrame]), [drawFrame]…
 * and finally [close] when the window goes away. Nothing may be called on the
 * UI thread.
 */
interface RenderBackend : AutoCloseable {
    fun create(info: GlInfo)

    fun resize(width: Int, height: Int)

    fun drawFrame()

    override fun close() = Unit
}

fun interface RenderBackendFactory {
    fun create(): RenderBackend
}
