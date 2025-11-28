package com.zapret.android.vpn

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.nio.ByteBuffer
import java.nio.ByteOrder

class DnsHandler {
    
    private val dnsServers = listOf("8.8.8.8", "1.1.1.1", "8.8.4.4")
    
    suspend fun resolveDomain(domain: String): String? = withContext(Dispatchers.IO) {
        try {
            for (dnsServer in dnsServers) {
                val socket = DatagramSocket()
                socket.soTimeout = 2000
                
                // Create DNS query
                val query = createDnsQuery(domain)
                val packet = DatagramPacket(
                    query,
                    query.size,
                    InetAddress.getByName(dnsServer),
                    53
                )
                
                socket.send(packet)
                
                val response = ByteArray(512)
                val responsePacket = DatagramPacket(response, response.size)
                socket.receive(responsePacket)
                
                socket.close()
                
                // Parse DNS response
                val ip = parseDnsResponse(response, responsePacket.length)
                if (ip != null) {
                    return@withContext ip
                }
            }
            
            null
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
    
    private fun createDnsQuery(domain: String): ByteArray {
        val buffer = ByteBuffer.allocate(512)
        buffer.order(ByteOrder.BIG_ENDIAN)
        
        // DNS Header
        buffer.putShort(0x1234) // Transaction ID
        buffer.putShort(0x0100) // Flags (standard query)
        buffer.putShort(1) // Questions
        buffer.putShort(0) // Answer RRs
        buffer.putShort(0) // Authority RRs
        buffer.putShort(0) // Additional RRs
        
        // Question
        val parts = domain.split(".")
        for (part in parts) {
            buffer.put(part.length.toByte())
            buffer.put(part.toByteArray())
        }
        buffer.put(0) // End of domain name
        
        buffer.putShort(1) // Type (A record)
        buffer.putShort(1) // Class (IN)
        
        val result = ByteArray(buffer.position())
        buffer.flip()
        buffer.get(result)
        return result
    }
    
    private fun parseDnsResponse(response: ByteArray, length: Int): String? {
        if (length < 12) return null
        
        val buffer = ByteBuffer.wrap(response, 0, length)
        buffer.order(ByteOrder.BIG_ENDIAN)
        
        // Skip header
        buffer.position(12)
        
        // Skip question section
        while (buffer.hasRemaining()) {
            val len = buffer.get().toInt() and 0xFF
            if (len == 0) break
            if (len >= 0xC0) {
                // Compression pointer
                buffer.position(buffer.position() - 1)
                buffer.getShort()
                break
            }
            buffer.position(buffer.position() + len)
        }
        
        // Skip QTYPE and QCLASS
        if (buffer.remaining() < 4) return null
        buffer.position(buffer.position() + 4)
        
        // Parse answer
        if (buffer.remaining() < 12) return null
        
        // Skip name (compressed)
        val nameLen = buffer.get().toInt() and 0xFF
        if (nameLen >= 0xC0) {
            buffer.position(buffer.position() - 1)
            buffer.getShort()
        } else {
            buffer.position(buffer.position() + nameLen)
        }
        
        val type = buffer.short.toInt() and 0xFFFF
        buffer.getShort() // Class
        buffer.getInt() // TTL
        val dataLength = buffer.short.toInt() and 0xFFFF
        
        if (type == 1 && dataLength == 4) { // A record
            val ipBytes = ByteArray(4)
            buffer.get(ipBytes)
            return InetAddress.getByAddress(ipBytes).hostAddress
        }
        
        return null
    }
}

