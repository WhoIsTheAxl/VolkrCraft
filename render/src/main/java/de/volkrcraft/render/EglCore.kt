/*
 * VolkrCraft (not part of upstream Minosoft)
 *
 * A small EGL 1.4 wrapper: one display, one ES 3.1 config, one context and one
 * window surface, all of them created from an Android Surface.
 *
 * GLSurfaceView is not used on purpose: Minosoft's `Rendering.start()` owns its
 * own thread, so the port has to own the context too rather than borrow one
 * from a view that drives its own loop.
 */

package de.volkrcraft.render

import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.opengl.GLES30
import android.view.Surface

internal class EglCore {
    private var display: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var config: EGLConfig? = null
    private var context: EGLContext = EGL14.EGL_NO_CONTEXT
    private var window: EGLSurface = EGL14.EGL_NO_SURFACE

    /** Binds the context to [surface] and reports what the driver gave us. */
    fun start(surface: Surface): GlInfo {
        display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        check(display != EGL14.EGL_NO_DISPLAY) { "EGL: no display" }

        val version = IntArray(2)
        check(EGL14.eglInitialize(display, version, 0, version, 1)) {
            "EGL: eglInitialize failed (0x${Integer.toHexString(EGL14.eglGetError())})"
        }

        val attributes = intArrayOf(
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT,
            EGL14.EGL_RENDERABLE_TYPE, EGL_OPENGL_ES3_BIT,
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_DEPTH_SIZE, 24,
            EGL14.EGL_STENCIL_SIZE, 8,
            EGL14.EGL_NONE,
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val count = IntArray(1)
        check(
            EGL14.eglChooseConfig(display, attributes, 0, configs, 0, 1, count, 0) &&
                count[0] > 0 &&
                configs[0] != null,
        ) { "EGL: no ES 3 window config" }

        val chosen = configs[0]!!
        config = chosen

        // Ask for 3.1 exactly; fall back to "highest ES 3.x" when a driver will
        // not take the minor version, and let GlInfo report the truth.
        context = createContext(chosen, minor = 1)
            ?: createContext(chosen, minor = null)
            ?: error("EGL: no ES 3 context (0x${Integer.toHexString(EGL14.eglGetError())})")

        val created = EGL14.eglCreateWindowSurface(display, chosen, surface, intArrayOf(EGL14.EGL_NONE), 0)
        check(created != null && created != EGL14.EGL_NO_SURFACE) {
            "EGL: no window surface (0x${Integer.toHexString(EGL14.eglGetError())})"
        }
        window = created

        check(makeCurrent()) { "EGL: eglMakeCurrent failed (0x${Integer.toHexString(EGL14.eglGetError())})" }
        return queryInfo()
    }

    private fun createContext(chosen: EGLConfig, minor: Int?): EGLContext? {
        val attributes = if (minor == null) {
            intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE)
        } else {
            intArrayOf(
                EGL_CONTEXT_MAJOR_VERSION_KHR, 3,
                EGL_CONTEXT_MINOR_VERSION_KHR, minor,
                EGL14.EGL_NONE,
            )
        }
        val created = EGL14.eglCreateContext(display, chosen, EGL14.EGL_NO_CONTEXT, attributes, 0)
        if (created == null || created == EGL14.EGL_NO_CONTEXT) {
            // Drain the error so the fallback attempt starts clean.
            EGL14.eglGetError()
            return null
        }
        return created
    }

    private fun queryInfo(): GlInfo {
        val major = IntArray(1)
        val minor = IntArray(1)
        GLES30.glGetIntegerv(GLES30.GL_MAJOR_VERSION, major, 0)
        GLES30.glGetIntegerv(GLES30.GL_MINOR_VERSION, minor, 0)

        return GlInfo(
            version = GLES20.glGetString(GLES20.GL_VERSION) ?: "unknown",
            vendor = GLES20.glGetString(GLES20.GL_VENDOR) ?: "unknown",
            renderer = GLES20.glGetString(GLES20.GL_RENDERER) ?: "unknown",
            major = major[0],
            minor = minor[0],
        )
    }

    fun makeCurrent(): Boolean =
        EGL14.eglMakeCurrent(display, window, window, context)

    fun swapBuffers(): Boolean =
        EGL14.eglSwapBuffers(display, window)

    fun release() {
        if (display != EGL14.EGL_NO_DISPLAY) {
            EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            if (window != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, window)
            if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
            EGL14.eglTerminate(display)
        }
        display = EGL14.EGL_NO_DISPLAY
        config = null
        context = EGL14.EGL_NO_CONTEXT
        window = EGL14.EGL_NO_SURFACE
    }

    private companion object {
        /** `EGL_OPENGL_ES3_BIT_KHR`; EGL14 only names the ES2 bit. */
        const val EGL_OPENGL_ES3_BIT = 0x0040
        const val EGL_CONTEXT_MAJOR_VERSION_KHR = 0x3098
        const val EGL_CONTEXT_MINOR_VERSION_KHR = 0x30FB
    }
}
