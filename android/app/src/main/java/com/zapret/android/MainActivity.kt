package com.zapret.android

import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.zapret.android.vpn.ZapretVpnService
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    
    private lateinit var statusText: TextView
    private lateinit var toggleButton: Button
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        
        statusText = findViewById(R.id.statusText)
        toggleButton = findViewById(R.id.toggleButton)
        
        toggleButton.setOnClickListener {
            if (ZapretVpnService.isRunning) {
                stopVpn()
            } else {
                startVpn()
            }
        }
        
        observeVpnStatus()
        updateUI()
    }
    
    private fun observeVpnStatus() {
        lifecycleScope.launch {
            ZapretVpnService.statusFlow.collect { status ->
                updateUI()
            }
        }
    }
    
    private fun updateUI() {
        when {
            ZapretVpnService.isRunning -> {
                statusText.text = getString(R.string.vpn_status_connected)
                toggleButton.text = getString(R.string.button_stop)
            }
            ZapretVpnService.isConnecting -> {
                statusText.text = getString(R.string.vpn_status_connecting)
                toggleButton.text = getString(R.string.button_stop)
            }
            else -> {
                statusText.text = getString(R.string.vpn_status_disconnected)
                toggleButton.text = getString(R.string.button_start)
            }
        }
    }
    
    private fun startVpn() {
        val intent = VpnService.prepare(this)
        if (intent != null) {
            AlertDialog.Builder(this)
                .setTitle(R.string.vpn_permission_title)
                .setMessage(R.string.vpn_permission_message)
                .setPositiveButton(android.R.string.ok) { _, _ ->
                    startActivityForResult(intent, VPN_REQUEST_CODE)
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        } else {
            onActivityResult(VPN_REQUEST_CODE, RESULT_OK, null)
        }
    }
    
    private fun stopVpn() {
        val intent = Intent(this, ZapretVpnService::class.java)
        intent.action = ZapretVpnService.ACTION_STOP
        startService(intent)
    }
    
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == VPN_REQUEST_CODE && resultCode == RESULT_OK) {
            val intent = Intent(this, ZapretVpnService::class.java)
            intent.action = ZapretVpnService.ACTION_START
            startForegroundService(intent)
        }
    }
    
    companion object {
        private const val VPN_REQUEST_CODE = 1
    }
}

