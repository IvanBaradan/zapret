package com.zapret.android.vpn

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.*
import java.nio.ByteBuffer
import java.nio.ByteOrder

class PacketForwarder {
    
    private val tcpConnections = mutableMapOf<String, Socket>()
    private val udpSockets = mutableMapOf<Int, DatagramSocket>()
    
    suspend fun forwardTcpPacket(
        packet: ByteBuffer,
        sourceIp: String,
        destIp: String,
        sourcePort: Int,
        destPort: Int
    ): ByteBuffer? = withContext(Dispatchers.IO) {
        try {
            val connectionKey = "$sourceIp:$sourcePort-$destIp:$destPort"
            val socket = tcpConnections.getOrPut(connectionKey) {
                Socket().apply {
                    connect(InetSocketAddress(destIp, destPort), 5000)
                    soTimeout = 30000
                }
            }
            
            // Extract TCP payload
            val originalPosition = packet.position()
            packet.position(0)
            val ipHeaderLength = (packet.get(0).toInt() and 0x0F) * 4
            val tcpHeaderOffset = ipHeaderLength
            packet.position(tcpHeaderOffset)
            val tcpHeaderLength = ((packet.get(12).toInt() shr 4) and 0xF) * 4
            val payloadOffset = tcpHeaderOffset + tcpHeaderLength
            
            if (packet.capacity() > payloadOffset) {
                val payloadSize = packet.capacity() - payloadOffset
                if (payloadSize > 0) {
                    val payload = ByteArray(payloadSize)
                    packet.position(payloadOffset)
                    packet.get(payload)
                
                    // Send payload through socket
                    socket.getOutputStream().write(payload)
                    socket.getOutputStream().flush()
                    
                    // Read response
                    val responseBuffer = ByteArray(8192)
                    val responseLength = socket.getInputStream().read(responseBuffer)
                    
                    if (responseLength > 0) {
                        // Create response packet
                        return@withContext createTcpResponsePacket(
                            responseBuffer,
                            responseLength,
                            destIp,
                            sourceIp,
                            destPort,
                            sourcePort
                        )
                    }
                }
            }
            
            packet.position(originalPosition)
            null
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
    
    suspend fun forwardUdpPacket(
        packet: ByteBuffer,
        sourceIp: String,
        destIp: String,
        sourcePort: Int,
        destPort: Int
    ): ByteBuffer? = withContext(Dispatchers.IO) {
        try {
            val socket = udpSockets.getOrPut(sourcePort) {
                DatagramSocket(sourcePort)
            }
            
            // Extract UDP payload
            val originalPosition = packet.position()
            packet.position(0)
            val ipHeaderLength = (packet.get(0).toInt() and 0x0F) * 4
            val udpHeaderOffset = ipHeaderLength
            val payloadOffset = udpHeaderOffset + 8
            
            if (packet.capacity() > payloadOffset) {
                val payloadSize = packet.capacity() - payloadOffset
                if (payloadSize > 0) {
                    val payload = ByteArray(payloadSize)
                    packet.position(payloadOffset)
                    packet.get(payload)
                
                    // Send packet
                    val datagramPacket = DatagramPacket(
                        payload,
                        payload.size,
                        InetAddress.getByName(destIp),
                        destPort
                    )
                    socket.send(datagramPacket)
                    
                    // Receive response
                    val responseBuffer = ByteArray(8192)
                    val responsePacket = DatagramPacket(responseBuffer, responseBuffer.size)
                    socket.receive(responsePacket)
                    
                    if (responsePacket.length > 0) {
                        // Create response packet
                        return@withContext createUdpResponsePacket(
                            responseBuffer,
                            responsePacket.length,
                            destIp,
                            sourceIp,
                            destPort,
                            sourcePort
                        )
                    }
                }
            }
            
            packet.position(originalPosition)
            null
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
    
    private fun createTcpResponsePacket(
        data: ByteArray,
        dataLength: Int,
        sourceIp: String,
        destIp: String,
        sourcePort: Int,
        destPort: Int
    ): ByteBuffer {
        val ipHeaderLength = 20
        val tcpHeaderLength = 20
        val totalLength = ipHeaderLength + tcpHeaderLength + dataLength
        
        val packet = ByteBuffer.allocate(totalLength)
        packet.order(ByteOrder.BIG_ENDIAN)
        
        // IP Header
        packet.put(0x45.toByte()) // Version + IHL
        packet.put(0x00) // TOS
        packet.putShort(totalLength.toShort()) // Total Length
        packet.putShort(0) // Identification
        packet.putShort(0x4000.toShort()) // Flags + Fragment Offset
        packet.put(64.toByte()) // TTL
        packet.put(6.toByte()) // Protocol (TCP)
        packet.putShort(0) // Checksum (will be calculated)
        
        // Source IP
        val sourceIpBytes = InetAddress.getByName(sourceIp).address
        packet.put(sourceIpBytes)
        
        // Destination IP
        val destIpBytes = InetAddress.getByName(destIp).address
        packet.put(destIpBytes)
        
        // TCP Header
        packet.putShort(sourcePort.toShort())
        packet.putShort(destPort.toShort())
        packet.putInt(0) // Sequence Number
        packet.putInt(0) // Acknowledgment Number
        packet.put(0x50.toByte()) // Data Offset + Reserved
        packet.put(0x10.toByte()) // Flags (ACK)
        packet.putShort(8192.toShort()) // Window Size
        packet.putShort(0) // Checksum
        packet.putShort(0) // Urgent Pointer
        
        // TCP Payload
        packet.put(data, 0, dataLength)
        
        // Calculate IP checksum
        packet.position(0)
        var checksum = 0
        for (i in 0 until ipHeaderLength step 2) {
            checksum += (packet.get(i).toInt() and 0xFF shl 8) or (packet.get(i + 1).toInt() and 0xFF)
        }
        while (checksum ushr 16 != 0) {
            checksum = (checksum and 0xFFFF) + (checksum ushr 16)
        }
        packet.putShort(10, (checksum.inv() and 0xFFFF).toShort())
        
        packet.flip()
        return packet
    }
    
    private fun createUdpResponsePacket(
        data: ByteArray,
        dataLength: Int,
        sourceIp: String,
        destIp: String,
        sourcePort: Int,
        destPort: Int
    ): ByteBuffer {
        val ipHeaderLength = 20
        val udpHeaderLength = 8
        val totalLength = ipHeaderLength + udpHeaderLength + dataLength
        
        val packet = ByteBuffer.allocate(totalLength)
        packet.order(ByteOrder.BIG_ENDIAN)
        
        // IP Header
        packet.put(0x45.toByte()) // Version + IHL
        packet.put(0x00) // TOS
        packet.putShort(totalLength.toShort()) // Total Length
        packet.putShort(0) // Identification
        packet.putShort(0x4000.toShort()) // Flags + Fragment Offset
        packet.put(64.toByte()) // TTL
        packet.put(17.toByte()) // Protocol (UDP)
        packet.putShort(0) // Checksum (will be calculated)
        
        // Source IP
        val sourceIpBytes = InetAddress.getByName(sourceIp).address
        packet.put(sourceIpBytes)
        
        // Destination IP
        val destIpBytes = InetAddress.getByName(destIp).address
        packet.put(destIpBytes)
        
        // UDP Header
        packet.putShort(sourcePort.toShort())
        packet.putShort(destPort.toShort())
        packet.putShort((udpHeaderLength + dataLength).toShort()) // Length
        packet.putShort(0) // Checksum
        
        // UDP Payload
        packet.put(data, 0, dataLength)
        
        // Calculate IP checksum
        packet.position(0)
        var checksum = 0
        for (i in 0 until ipHeaderLength step 2) {
            checksum += (packet.get(i).toInt() and 0xFF shl 8) or (packet.get(i + 1).toInt() and 0xFF)
        }
        while (checksum ushr 16 != 0) {
            checksum = (checksum and 0xFFFF) + (checksum ushr 16)
        }
        packet.putShort(10, (checksum.inv() and 0xFFFF).toShort())
        
        packet.flip()
        return packet
    }
    
    fun closeConnections() {
        tcpConnections.values.forEach { 
            try { it.close() } catch (e: Exception) {}
        }
        tcpConnections.clear()
        
        udpSockets.values.forEach { 
            try { it.close() } catch (e: Exception) {}
        }
        udpSockets.clear()
    }
}

