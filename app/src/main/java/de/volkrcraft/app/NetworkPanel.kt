package de.volkrcraft.app

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.text.InputType
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import de.volkrcraft.net.ConnectionListener
import de.volkrcraft.net.MinecraftClient

/**
 * Milestone M2 in its smallest testable form: connect to a server, ping it, or
 * log in to an offline-mode server, and show exactly what came back.
 *
 * Client callbacks arrive on Netty threads, so everything is marshalled to the
 * UI thread with post {}.
 */
class NetworkPanel(context: Context) : LinearLayout(context) {
    private val hostField = EditText(context).apply {
        setText("127.0.0.1")
        hint = "server address"
        inputType = InputType.TYPE_TEXT_VARIATION_URI
    }

    private val portField = EditText(context).apply {
        setText("")
        hint = "port (blank = auto)"
        inputType = InputType.TYPE_CLASS_NUMBER
    }

    private val nameField = EditText(context).apply {
        setText("VolkrCraft")
        hint = "username"
    }

    private val logView = TextView(context).apply {
        typeface = Typeface.MONOSPACE
        textSize = 11f
        setTextColor(Color.parseColor("#B4F5B4"))
        setTextIsSelectable(true)
    }

    private val scroll = ScrollView(context).apply {
        addView(logView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
    }

    private var client: MinecraftClient? = null

    var onToggleTouchDebug: (() -> Unit)? = null
    var onToggleRenderTest: (() -> Unit)? = null

    private val listener = object : ConnectionListener {
        override fun onLog(message: String) {
            post { append("[net] $message") }
        }

        override fun onStatus(json: String) {
            // The favicon is tens of kilobytes of base64 and buries the rest of the reply.
            val readable = json.replace(FAVICON, "\"favicon\":\"<omitted>\"")
            post { append("[status] $readable") }
        }

        override fun onLoginSuccess(uuid: String, name: String) {
            post { append("[ok] logged in as $name  uuid=$uuid") }
        }

        override fun onRejected(reason: String) {
            post { append("[refused] $reason") }
        }

        override fun onEncryptionRequired() {
            post { append("[refused] online-mode server: needs a Microsoft account login, not implemented yet") }
        }

        override fun onError(error: Throwable) {
            post {
                append("[error] ${error.javaClass.simpleName}: ${error.message}")
                if (error is java.net.ConnectException) {
                    append("[hint] nothing accepted the connection: the server may be offline, or the port may be wrong")
                }
            }
        }

        override fun onClosed() {
            post { append("[closed]") }
        }
    }

    init {
        orientation = VERTICAL
        setBackgroundColor(Color.parseColor("#101216"))
        setPadding(dp(14), dp(14), dp(14), dp(14))

        addView(row(hostField, portField))
        addView(row(nameField))
        addView(
            row(
                action("Ping", ::doStatusPing),
                action("Login (offline)", ::doLogin),
                action("Clear") { logView.text = "" },
            ),
        )
        addView(
            row(
                action("Touch debug") { onToggleTouchDebug?.invoke() },
                action("Render test") { onToggleRenderTest?.invoke() },
            ),
        )
        addView(scroll, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))

        append("VolkrCraft — network gate")
        append("protocol 1.18.2 (758). Ping works against any server; login only against offline-mode servers.")
        append("Leave the port empty to use the server's SRV record (then 25565), like the Java client.")
    }

    fun shutdown() {
        client?.close()
        client = null
    }

    private fun doStatusPing() {
        withClient { it.ping() }
    }

    private fun doLogin() {
        val name = nameField.text.toString().trim().ifBlank { "VolkrCraft" }
        withClient { it.login(name) }
    }

    private fun withClient(action: (MinecraftClient) -> Unit) {
        shutdown()

        val host = hostField.text.toString().trim()
        if (host.isEmpty()) {
            append("[error] no server address")
            return
        }
        val portText = portField.text.toString().trim()
        val port = portText.toIntOrNull()
        if (portText.isNotEmpty() && (port == null || port !in 1..65535)) {
            append("[error] bad port '$portText'")
            return
        }

        append("---")
        val created = MinecraftClient(host, port, listener)
        client = created
        action(created)
    }

    private fun append(text: String) {
        if (logView.text.isNotEmpty()) logView.append("\n")
        logView.append(text)
        scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun row(vararg views: View): LinearLayout {
        val row = LinearLayout(context)
        row.orientation = HORIZONTAL
        for (view in views) {
            val params = if (view is EditText) {
                LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)
            } else {
                LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
            }
            params.marginEnd = dp(6)
            row.addView(view, params)
        }
        return row
    }

    private fun action(label: String, onClick: () -> Unit): Button =
        Button(context).apply {
            text = label
            textSize = 12f
            setOnClickListener { onClick() }
        }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private companion object {
        val FAVICON = "\"favicon\":\"data:image/[^\"]*\"".toRegex()
    }
}
