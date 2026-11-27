package de.volkrcraft.app

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.TextView
import de.volkrcraft.render.GlInfo
import de.volkrcraft.render.RenderSurfaceView
import de.volkrcraft.render.backends.ClearColorBackend

/**
 * Milestone M3, first step: a real EGL window with a GLES 3.1 context clearing
 * to a colour, plus the driver strings so the tablet can tell us what it actually
 * runs. The GL work is behind `RenderSurfaceView` + `RenderBackend`, so this
 * screen is throwaway and the backend is not.
 */
class RenderTestScreen(context: Context) : FrameLayout(context) {
    private val surface = RenderSurfaceView(context, ClearColorBackend.factory())

    private val status = TextView(context).apply {
        typeface = Typeface.MONOSPACE
        textSize = 12f
        setTextColor(Color.WHITE)
        setBackgroundColor(Color.parseColor("#80000000"))
        setPadding(dp(12), dp(8), dp(12), dp(8))
        text = "starting EGL…"
    }

    private val exit = Button(context).apply {
        text = "Close"
        textSize = 12f
        setOnClickListener { onExit?.invoke() }
    }

    var onExit: (() -> Unit)? = null

    private var surfaceDims: String = ""

    init {
        // Swallow touches so the panel underneath cannot be tapped through.
        isClickable = true

        addView(surface, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        addView(
            status,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.TOP or Gravity.START
                topMargin = dp(12)
                marginStart = dp(12)
            },
        )

        addView(
            exit,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.BOTTOM or Gravity.END
                bottomMargin = dp(16)
                marginEnd = dp(16)
            },
        )

        surface.listener = object : RenderSurfaceView.Listener {
            override fun onGlReady(info: GlInfo) {
                post { status.text = describe(info) }
            }

            override fun onGlFailure(error: Throwable) {
                post {
                    status.text = "GL failed\n${error.javaClass.simpleName}: ${error.message}"
                }
            }

            override fun onSize(width: Int, height: Int) {
                post {
                    surfaceDims = "$width×$height"
                    status.append("\nsurface $width×$height")
                }
            }
        }
    }

    private fun describe(info: GlInfo): String = buildString {
        append(info.apiName)
        if (info.atLeast31) append(" ✓") else append(" (below 3.1)")
        append('\n')
        append(info.renderer)
        append('\n')
        append(info.vendor)
        append('\n')
        append(info.version)
        if (surfaceDims.isNotEmpty()) {
            append("\nsurface ")
            append(surfaceDims)
        }
    }

    fun onShown() {
        visibility = View.VISIBLE
        surface.requestFrame()
    }

    fun onHidden() {
        visibility = View.GONE
    }

    /** The activity is going away for good: stop the GL thread with it. */
    fun shutdown() {
        surface.shutdown()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
