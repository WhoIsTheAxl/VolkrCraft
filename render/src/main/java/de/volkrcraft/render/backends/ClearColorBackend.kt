/*
 * VolkrCraft (not part of upstream Minosoft)
 *
 * Milestone M3's smallest honest backend: prove that an ES 3.1 context is real
 * on this device by clearing it. The sky colour is the one Minosoft's default
 * render settings use, so the next backend (quad, then textures) starts from
 * the same frame the game would.
 */

package de.volkrcraft.render.backends

import android.opengl.GLES31
import de.volkrcraft.render.GlInfo
import de.volkrcraft.render.RenderBackend
import de.volkrcraft.render.RenderBackendFactory

class ClearColorBackend(
    private val red: Float = 0.47f,
    private val green: Float = 0.65f,
    private val blue: Float = 1.0f,
    private val alpha: Float = 1.0f,
) : RenderBackend {

    override fun create(info: GlInfo) {
        GLES31.glClearColor(red, green, blue, alpha)
        GLES31.glDisable(GLES31.GL_SCISSOR_TEST)
        GLES31.glClear(GLES31.GL_COLOR_BUFFER_BIT or GLES31.GL_DEPTH_BUFFER_BIT)
    }

    override fun resize(width: Int, height: Int) {
        GLES31.glViewport(0, 0, width, height)
    }

    override fun drawFrame() {
        GLES31.glClear(GLES31.GL_COLOR_BUFFER_BIT or GLES31.GL_DEPTH_BUFFER_BIT)
    }

    companion object {
        fun factory(
            red: Float = 0.47f,
            green: Float = 0.65f,
            blue: Float = 1.0f,
        ): RenderBackendFactory = RenderBackendFactory { ClearColorBackend(red, green, blue) }
    }
}
