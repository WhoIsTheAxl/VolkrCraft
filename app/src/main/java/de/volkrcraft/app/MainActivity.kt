package de.volkrcraft.app

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout

/**
 * Three debug surfaces, one app:
 *  - the network gate (milestone M2): Netty, handshake, status ping, offline login
 *  - the touch pipeline (milestone M1): intent bus driven by real pointer events
 *  - the GL surface (milestone M3): EGL, a GLES 3.1 context, a cleared frame
 *
 * None of them is a game yet, and that is deliberate.
 */
class MainActivity : Activity() {
    private lateinit var surface: ControlSurfaceView
    private lateinit var panel: NetworkPanel
    private lateinit var render: RenderTestScreen

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            )

        surface = ControlSurfaceView(this)
        panel = NetworkPanel(this)
        panel.onToggleTouchDebug = { toggleTouchDebug() }
        panel.onToggleRenderTest = { toggleRenderTest() }

        render = RenderTestScreen(this)
        render.onExit = { toggleRenderTest() }

        val root = FrameLayout(this)
        root.addView(panel, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        root.addView(surface, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        root.addView(render, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        surface.visibility = View.GONE
        render.visibility = View.GONE
        setContentView(root)
    }

    private fun toggleTouchDebug() {
        if (surface.visibility == View.VISIBLE) {
            surface.stop()
            surface.visibility = View.GONE
        } else {
            surface.visibility = View.VISIBLE
            surface.start()
        }
    }

    private fun toggleRenderTest() {
        if (render.visibility == View.VISIBLE) {
            render.onHidden()
        } else {
            render.onShown()
        }
    }

    override fun onResume() {
        super.onResume()
        if (surface.visibility == View.VISIBLE) surface.start()
    }

    override fun onPause() {
        surface.stop()
        panel.shutdown()
        super.onPause()
    }

    override fun onDestroy() {
        render.shutdown()
        super.onDestroy()
    }
}
