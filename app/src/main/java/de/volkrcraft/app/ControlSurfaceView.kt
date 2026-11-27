package de.volkrcraft.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.Choreographer
import android.view.MotionEvent
import android.view.View
import de.volkrcraft.input.ControlBinding
import de.volkrcraft.input.ControlKind
import de.volkrcraft.input.IntentBus
import de.volkrcraft.input.IntentState
import de.volkrcraft.input.TouchLayout
import java.util.Locale

/**
 * Debug surface for milestone M1: it proves the touch pipeline and the intent bus
 * on a real device with no renderer and no network underneath.
 *
 * Everything drawn here is throwaway; the layout animation geometry is not.
 */
class ControlSurfaceView(context: Context) : View(context) {
    private val density: Float = resources.displayMetrics.density
    private val layout: TouchLayout = DefaultLayouts.classic()
    private val bus = IntentBus()
    private val source = TouchInputSource(layout, density)

    private var geometry: List<ControlGeometry> = emptyList()
    private var running = false
    private var lastFrameNanos = 0L
    private var framesPerSecond = 0f
    private var state: IntentState = IntentState.EMPTY
    private var ticks = 0

    private val controlFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(48, 255, 255, 255) }
    private val controlFillActive = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(110, 110, 190, 255) }
    private val controlStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * density
        color = Color.argb(150, 255, 255, 255)
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 11f * density
        textAlign = Paint.Align.CENTER
    }
    private val debugPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(240, 180, 245, 190)
        textSize = 12f * density
        textAlign = Paint.Align.LEFT
        typeface = android.graphics.Typeface.MONOSPACE
    }
    private val panelPaint = Paint().apply { color = Color.argb(165, 0, 0, 0) }
    private val scratch = RectF()

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!running) return
            tick(frameTimeNanos)
            invalidate()
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    init {
        setBackgroundColor(Color.rgb(16, 18, 22))
        isFocusable = true
        isFocusableInTouchMode = true
    }

    fun start() {
        if (running) return
        running = true
        lastFrameNanos = 0L
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    fun stop() {
        running = false
        bus.reset()
        source.clear()
    }

    private fun tick(frameTimeNanos: Long) {
        if (lastFrameNanos != 0L) {
            val deltaSeconds = (frameTimeNanos - lastFrameNanos) / 1_000_000_000f
            if (deltaSeconds > 0f) framesPerSecond = framesPerSecond * 0.92f + (1f / deltaSeconds) * 0.08f
        }
        lastFrameNanos = frameTimeNanos

        bus.beginTick()
        source.sample(bus)
        state = bus.endTick()
        ticks++
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        geometry = ControlGeometry.build(layout, w, h, density)
        source.updateGeometry(geometry)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val index = event.actionIndex
                source.down(event.getPointerId(index), event.getX(index), event.getY(index))
            }

            MotionEvent.ACTION_MOVE -> {
                for (index in 0 until event.pointerCount) {
                    source.move(event.getPointerId(index), event.getX(index), event.getY(index))
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val index = event.actionIndex
                source.up(event.getPointerId(index))
            }

            MotionEvent.ACTION_CANCEL -> source.clear()
        }
        invalidate()
        return true
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        for (control in geometry) drawControl(canvas, control)
        drawDebug(canvas)
    }

    private fun drawControl(canvas: Canvas, geometry: ControlGeometry) {
        val control = geometry.control
        val binding = control.binding
        val active = binding is ControlBinding.Button && state.isHeld(binding.action)

        when (control.kind) {
            ControlKind.HOTBAR -> {
                val slots = 9
                val slotWidth = geometry.rect.width() / slots
                for (slot in 0 until slots) {
                    scratch.set(
                        geometry.rect.left + slot * slotWidth,
                        geometry.rect.top,
                        geometry.rect.left + (slot + 1) * slotWidth,
                        geometry.rect.bottom,
                    )
                    scratch.inset(1.5f * density, 0f)
                    val selected = state.hotbarSlot == slot
                    canvas.drawRect(scratch, if (selected) controlFillActive else controlFill)
                    canvas.drawRect(scratch, controlStroke)
                }
            }

            ControlKind.MOVEMENT -> {
                canvas.drawCircle(geometry.rect.centerX(), geometry.rect.centerY(), geometry.radius, controlFill)
                canvas.drawCircle(geometry.rect.centerX(), geometry.rect.centerY(), geometry.radius, controlStroke)
                canvas.drawText("move", geometry.rect.centerX(), geometry.rect.centerY() + 4f * density, labelPaint)
            }

            else -> {
                canvas.drawCircle(
                    geometry.rect.centerX(),
                    geometry.rect.centerY(),
                    geometry.radius,
                    if (active) controlFillActive else controlFill,
                )
                canvas.drawCircle(geometry.rect.centerX(), geometry.rect.centerY(), geometry.radius, controlStroke)
                val label = (binding as? ControlBinding.Button)?.action?.name?.lowercase(Locale.ROOT) ?: ""
                canvas.drawText(label, geometry.rect.centerX(), geometry.rect.centerY() + 4f * density, labelPaint)
            }
        }
    }

    private fun drawDebug(canvas: Canvas) {
        val lines = buildList {
            add("VolkrCraft — input debug")
            add("layout=${layout.id}  fps=${"%.0f".format(Locale.US, framesPerSecond)}  ticks=$ticks")
            add("move  x=${fmt(state.moveX)} y=${fmt(state.moveY)}")
            add("look  x=${fmt(state.lookX)} y=${fmt(state.lookY)}")
            add("held    ${names(state.held)}")
            add("pressed ${names(state.pressed)}")
            add("released ${names(state.released)}")
            add("hotbar  ${state.hotbarSlot ?: "-"}  scroll=${state.hotbarScroll}")
            add("pointers=${source.pointerCount}")
        }

        val lineHeight = 15f * density
        val padding = 10f * density
        val width = lines.maxOf { debugPaint.measureText(it) } + padding * 2f
        val height = lines.size * lineHeight + padding * 2f
        canvas.drawRect(padding, padding, padding + width, padding + height, panelPaint)

        var y = padding * 2f + 11f * density
        for (line in lines) {
            canvas.drawText(line, padding * 2f, y, debugPaint)
            y += lineHeight
        }
    }

    private fun names(actions: Set<de.volkrcraft.input.Action>): String =
        if (actions.isEmpty()) "-" else actions.joinToString(", ") { it.name.lowercase(Locale.ROOT) }

    private fun fmt(value: Float): String = String.format(Locale.US, "%+.2f", value)
}
