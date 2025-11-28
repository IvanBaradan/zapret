package com.zapret.android.vpn

import java.net.InetAddress
import java.nio.ByteBuffer
import java.nio.ByteOrder

class PacketProcessor(private val vpnService: ZapretVpnService) {
    
    private val domainFilter = DomainFilter(vpnService)
    private val dpiBypass = DpiBypass()
    
    fun processPacket(packet: ByteBuffer): ByteBuffer? {
        if (packet.remaining() < 20) return null
        
        packet.order(ByteOrder.BIG_ENDIAN)
        
        val version = (packet.get(0).toInt() shr 4) and 0x0F
        if (version != 4) return packet // Only IPv4 for now
        
        val protocol = packet.get(9).toInt() and 0xFF
        
        when (protocol) {
            6 -> return processTcp(packet) // TCP
            17 -> return processUdp(packet) // UDP
            else -> return packet
        }
    }
    
    fun shouldProcess(ip: String, port: Int, isTcp: Boolean): Boolean {
        return domainFilter.shouldProcess(ip, port, isTcp)
    }
    
    fun shouldForward(ip: String, port: Int, isTcp: Boolean): Boolean {
        return domainFilter.shouldProcess(ip, port, isTcp)
    }
    
    private fun processTcp(packet: ByteBuffer): ByteBuffer? {
        val ipHeaderLength = (packet.get(0).toInt() and 0x0F) * 4
        val tcpHeaderOffset = ipHeaderLength
        
        if (packet.remaining() < tcpHeaderOffset + 20) return packet
        
        val destPort = getShort(packet, tcpHeaderOffset + 2)
        
        // Check if destination matches our filter
        val destIp = getDestinationIp(packet)
        if (!domainFilter.shouldProcess(destIp, destPort, true)) {
            return packet
        }
        
        // Apply DPI bypass techniques
        return dpiBypass.processTcp(packet, ipHeaderLength)
    }
    
    private fun processUdp(packet: ByteBuffer): ByteBuffer? {
        val ipHeaderLength = (packet.get(0).toInt() and 0x0F) * 4
        val udpHeaderOffset = ipHeaderLength
        
        if (packet.remaining() < udpHeaderOffset + 8) return packet
        
        val destPort = getShort(packet, udpHeaderOffset)
        
        // Check if destination matches our filter
        val destIp = getDestinationIp(packet)
        if (!domainFilter.shouldProcess(destIp, destPort, false)) {
            return packet
        }
        
        // Apply DPI bypass techniques
        return dpiBypass.processUdp(packet, ipHeaderLength)
    }
    
    private fun getDestinationIp(packet: ByteBuffer): String {
        val ipBytes = ByteArray(4)
        packet.position(16)
        packet.get(ipBytes)
        return InetAddress.getByAddress(ipBytes).hostAddress ?: ""
    }
    
    private fun getShort(buffer: ByteBuffer, offset: Int): Int {
        val position = buffer.position()
        buffer.position(offset)
        val value = buffer.short.toInt() and 0xFFFF
        buffer.position(position)
        return value
    }
}

