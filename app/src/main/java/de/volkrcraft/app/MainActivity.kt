package de.volkrcraft.app

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.view.WindowManager

/**
 * M1 shell: no renderer and no network yet. It exists to prove that the touch
 * pipeline and the intent bus run on a real device.
 */
class MainActivity : Activity() {
    private lateinit var surface: ControlSurfaceView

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
        setContentView(surface)
    }

    override fun onResume() {
        super.onResume()
        surface.start()
    }

    override fun onPause() {
        surface.stop()
        super.onPause()
    }
}
