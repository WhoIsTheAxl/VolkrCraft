/*
 * VolkrCraft (not part of upstream Minosoft)
 *
 * A SurfaceView whose EGL context and frames live on their own thread. The view
 * only forwards window lifecycle events; the backend never sees the Android UI.
 */

package de.volkrcraft.render

import android.content.Context
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class RenderSurfaceView(
    context: Context,
    private val backendFactory: RenderBackendFactory,
) : SurfaceView(context), SurfaceHolder.Callback {

    interface Listener {
        /** The context is current and the first frame has been presented. */
        fun onGlReady(info: GlInfo)

        /** The driver refused something; the view has released everything it made. */
        fun onGlFailure(error: Throwable) {}

        fun onSize(width: Int, height: Int) {}
    }

    var listener: Listener? = null

    private val glThread = HandlerThread("volkrcraft-gl").apply { start() }
    private val glHandler = Handler(glThread.looper)
    private val egl = EglCore()

    private var backend: RenderBackend? = null
    private var width = 0
    private var height = 0

    init {
        holder.addCallback(this)
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        val surface = holder.surface
        val frame = holder.surfaceFrame
        glHandler.post { startGl(surface, frame.width(), frame.height()) }
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        glHandler.post { resizeGl(width, height) }
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        // The window becomes invalid the moment this returns, so the GL thread
        // has to have let go of it first.
        runOnGl { stopGl() }
    }

    /** Draws once on demand; nothing is redrawn in the background. */
    fun requestFrame() {
        glHandler.post { drawGl() }
    }

    /** Tears the GL thread down for good. The view cannot be reused afterwards. */
    fun shutdown() {
        runOnGl { stopGl() }
        glThread.quitSafely()
    }

    private fun startGl(window: Surface, surfaceWidth: Int, surfaceHeight: Int) {
        try {
            val info = egl.start(window)
            width = surfaceWidth
            height = surfaceHeight

            val created = backendFactory.create()
            backend = created
            created.create(info)
            created.resize(width, height)
            drawGl()

            val ready = info
            post { listener?.onGlReady(ready) }
        } catch (error: Throwable) {
            stopGl()
            post { listener?.onGlFailure(error) }
        }
    }

    private fun resizeGl(newWidth: Int, newHeight: Int) {
        val current = backend ?: return
        width = newWidth
        height = newHeight
        try {
            current.resize(newWidth, newHeight)
            drawGl()
            post { listener?.onSize(newWidth, newHeight) }
        } catch (error: Throwable) {
            stopGl()
            post { listener?.onGlFailure(error) }
        }
    }

    private fun drawGl() {
        val current = backend ?: return
        try {
            current.drawFrame()
            egl.swapBuffers()
        } catch (error: Throwable) {
            stopGl()
            post { listener?.onGlFailure(error) }
        }
    }

    private fun stopGl() {
        backend?.let { runCatching { it.close() } }
        backend = null
        egl.release()
    }

    /** Runs [block] on the GL thread and waits, bounded, for it to finish. */
    private fun runOnGl(block: () -> Unit) {
        if (Looper.myLooper() == glThread.looper) {
            block()
            return
        }
        if (!glThread.isAlive) return

        val done = CountDownLatch(1)
        glHandler.post {
            try {
                block()
            } finally {
                done.countDown()
            }
        }
        try {
            done.await(2, TimeUnit.SECONDS)
        } catch (interrupted: InterruptedException) {
            Thread.currentThread().interrupt()
        }
    }
}
