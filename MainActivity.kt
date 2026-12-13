package com.example.simplevpn

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import java.util.concurrent.Executors

// One backend per process, so the connection state survives screen rotation.
private object Vpn : Tunnel {
    private var backend: GoBackend? = null
    val worker = Executors.newSingleThreadExecutor()
    fun backend(context: Context) =
        backend ?: GoBackend(context.applicationContext).also { backend = it }
    override fun getName() = "simplevpn"
    override fun onStateChange(newState: Tunnel.State) {}
}

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var input: EditText
    private lateinit var button: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        status = TextView(this).apply { textSize = 28f }
        input = EditText(this).apply {
            hint = "Paste your WireGuard config"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            minLines = 10
            gravity = Gravity.TOP
            setText(getPreferences(MODE_PRIVATE).getString("config", ""))
        }
        button = Button(this).apply {
            setOnClickListener {
                // Android asks the user to approve any VPN the first time.
                val consent = VpnService.prepare(this@MainActivity)
                if (consent != null) startActivityForResult(consent, 1) else refresh(toggle = true)
            }
        }
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 96, 48, 48)
            addView(status)
            addView(input)
            addView(button)
        }
        setContentView(ScrollView(this).apply { addView(column) })
        refresh(toggle = false)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == 1 && resultCode == RESULT_OK) refresh(toggle = true)
    }

    // Tunnel calls can block, so they run off the main thread.
    private fun refresh(toggle: Boolean) {
        val text = input.text.toString()
        button.isEnabled = false
        Vpn.worker.execute {
            val backend = Vpn.backend(this)
            val failure = runCatching {
                if (toggle) {
                    if (backend.getState(Vpn) == Tunnel.State.UP) {
                        backend.setState(Vpn, Tunnel.State.DOWN, null)
                    } else {
                        backend.setState(Vpn, Tunnel.State.UP, Config.parse(text.byteInputStream()))
                        getPreferences(MODE_PRIVATE).edit().putString("config", text).apply()
                    }
                }
            }.exceptionOrNull()
            val up = backend.getState(Vpn) == Tunnel.State.UP
            runOnUiThread {
                status.text = when {
                    failure != null -> "Failed: ${failure.javaClass.simpleName}"
                    up -> "VPN on"
                    else -> "VPN off"
                }
                button.text = if (up) "Disconnect" else "Connect"
                button.isEnabled = true
            }
        }
    }
}
