package com.zapret.android.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import com.zapret.android.MainActivity
import com.zapret.android.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

class ZapretVpnService : VpnService() {
    
    private var vpnInterface: ParcelFileDescriptor? = null
    private val packetProcessor = PacketProcessor(this)
    private val packetForwarder = PacketForwarder()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    
    companion object {
        const val ACTION_START = "com.zapret.android.START"
        const val ACTION_STOP = "com.zapret.android.STOP"
        const val VPN_ADDRESS = "10.0.0.2"
        const val VPN_ROUTE = "0.0.0.0"
        const val VPN_MTU = 1500
        const val NOTIFICATION_ID = 1
        const val CHANNEL_ID = "zapret_vpn_channel"
        
        private var _isRunning = false
        var isRunning: Boolean
            get() = _isRunning
            private set(value) {
                _isRunning = value
                _statusFlow.value = if (value) Status.CONNECTED else Status.DISCONNECTED
            }
        
        private var _isConnecting = false
        var isConnecting: Boolean
            get() = _isConnecting
            private set(value) {
                _isConnecting = value
                if (value) _statusFlow.value = Status.CONNECTING
            }
        
        private val _statusFlow = MutableStateFlow<Status>(Status.DISCONNECTED)
        val statusFlow: StateFlow<Status> = _statusFlow.asStateFlow()
    }
    
    enum class Status {
        DISCONNECTED,
        CONNECTING,
        CONNECTED
    }
    
    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }
    
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startVpn()
            ACTION_STOP -> stopVpn()
        }
        return START_STICKY
    }
    
    private fun startVpn() {
        if (isRunning) return
        
        isConnecting = true
        startForeground(NOTIFICATION_ID, createNotification())
        
        try {
            val builder = Builder()
            builder.setSession("Zapret VPN")
                .addAddress(VPN_ADDRESS, 30)
                .addRoute(VPN_ROUTE, 0)
                .setMtu(VPN_MTU)
                .setBlocking(false)
            
            vpnInterface = builder.establish()
            
            if (vpnInterface != null) {
                isConnecting = false
                isRunning = true
                
                serviceScope.launch {
                    processPackets()
                }
            } else {
                stopVpn()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            stopVpn()
        }
    }
    
    private fun stopVpn() {
        isConnecting = false
        isRunning = false
        
        packetForwarder.closeConnections()
        
        vpnInterface?.close()
        vpnInterface = null
        
        stopForeground(true)
        stopSelf()
    }
    
    private suspend fun processPackets() {
        val vpnInput = FileInputStream(vpnInterface!!.fileDescriptor)
        val vpnOutput = FileOutputStream(vpnInterface!!.fileDescriptor)
        val buffer = ByteArray(VPN_MTU)
        
        try {
            while (isRunning && vpnInterface != null) {
                val length = vpnInput.read(buffer)
                if (length > 0) {
                    val packet = ByteBuffer.wrap(buffer, 0, length).duplicate()
                    packet.order(ByteOrder.BIG_ENDIAN)
                    
                    // Parse packet headers
                    val packetInfo = parsePacket(packet)
                    if (packetInfo != null) {
                        // Process packet for DPI bypass
                        val processedPacket = packetProcessor.processPacket(packet)
                        
                        if (processedPacket != null && packetInfo.shouldForward) {
                            // Forward modified packet through real network
                            val response = when (packetInfo.protocol) {
                                6 -> packetForwarder.forwardTcpPacket(
                                    processedPacket,
                                    packetInfo.sourceIp,
                                    packetInfo.destIp,
                                    packetInfo.sourcePort,
                                    packetInfo.destPort
                                )
                                17 -> packetForwarder.forwardUdpPacket(
                                    processedPacket,
                                    packetInfo.sourceIp,
                                    packetInfo.destIp,
                                    packetInfo.sourcePort,
                                    packetInfo.destPort
                                )
                                else -> null
                            }
                            
                            // Write response back to VPN interface
                            if (response != null && response.hasRemaining()) {
                                val responseArray = ByteArray(response.remaining())
                                val position = response.position()
                                response.get(responseArray)
                                response.position(position)
                                vpnOutput.write(responseArray)
                                vpnOutput.flush()
                            }
                        } else if (processedPacket != null) {
                            // Modified packet that doesn't need forwarding - write back
                            val array = ByteArray(processedPacket.remaining())
                            val position = processedPacket.position()
                            processedPacket.get(array)
                            processedPacket.position(position)
                            vpnOutput.write(array)
                            vpnOutput.flush()
                        } else {
                            // Original packet, write as-is
                            vpnOutput.write(buffer, 0, length)
                            vpnOutput.flush()
                        }
                    } else {
                        // Can't parse, forward as-is
                        vpnOutput.write(buffer, 0, length)
                        vpnOutput.flush()
                    }
                } else if (length < 0) {
                    // EOF or error
                    break
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            try {
                vpnInput.close()
            } catch (e: Exception) {
                e.printStackTrace()
            }
            try {
                vpnOutput.close()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
    
    private data class PacketInfo(
        val protocol: Int,
        val sourceIp: String,
        val destIp: String,
        val sourcePort: Int,
        val destPort: Int,
        val shouldForward: Boolean
    )
    
    private fun parsePacket(packet: ByteBuffer): PacketInfo? {
        if (packet.remaining() < 20) return null
        
        val version = (packet.get(0).toInt() shr 4) and 0x0F
        if (version != 4) return null // Only IPv4
        
        val protocol = packet.get(9).toInt() and 0xFF
        val ipHeaderLength = (packet.get(0).toInt() and 0x0F) * 4
        
        // Get source and destination IP
        val sourceIpBytes = ByteArray(4)
        val destIpBytes = ByteArray(4)
        packet.position(12)
        packet.get(sourceIpBytes)
        packet.get(destIpBytes)
        
        val sourceIp = InetAddress.getByAddress(sourceIpBytes).hostAddress ?: return null
        val destIp = InetAddress.getByAddress(destIpBytes).hostAddress ?: return null
        
        var sourcePort = 0
        var destPort = 0
        
        when (protocol) {
            6 -> { // TCP
                if (packet.remaining() < ipHeaderLength + 20) return null
                packet.position(ipHeaderLength)
                sourcePort = (packet.getShort().toInt() and 0xFFFF)
                destPort = (packet.getShort().toInt() and 0xFFFF)
            }
            17 -> { // UDP
                if (packet.remaining() < ipHeaderLength + 8) return null
                packet.position(ipHeaderLength)
                sourcePort = (packet.getShort().toInt() and 0xFFFF)
                destPort = (packet.getShort().toInt() and 0xFFFF)
            }
            else -> return null
        }
        
        // Check if we should forward this packet
        val shouldForward = packetProcessor.shouldForward(destIp, destPort, protocol == 6)
        
        return PacketInfo(protocol, sourceIp, destIp, sourcePort, destPort, shouldForward)
    }
    
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Zapret VPN",
                NotificationManager.IMPORTANCE_LOW
            )
            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager.createNotificationChannel(channel)
        }
    }
    
    private fun createNotification(): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.vpn_notification_title))
            .setContentText(getString(R.string.vpn_notification_text))
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }
    
    override fun onDestroy() {
        stopVpn()
        super.onDestroy()
    }
}

