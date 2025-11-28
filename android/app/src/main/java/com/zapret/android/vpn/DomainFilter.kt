package com.zapret.android.vpn

import android.content.Context
import kotlinx.coroutines.runBlocking
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.util.concurrent.ConcurrentHashMap

class DomainFilter(private val context: Context) {
    
    private val generalDomains = mutableSetOf<String>()
    private val googleDomains = mutableSetOf<String>()
    private val excludedDomains = mutableSetOf<String>()
    private val excludedIps = mutableSet<String>()
    private val domainToIpCache = ConcurrentHashMap<String, String>()
    private val ipToDomainCache = ConcurrentHashMap<String, String>()
    private val dnsHandler = DnsHandler()
    
    private val targetPorts = setOf(80, 443, 2053, 2083, 2087, 2096, 8443)
    private val targetUdpPorts = setOf(443, 19294, 50000)
    
    init {
        loadDomains()
    }
    
    private fun loadDomains() {
        // Load general domains
        loadResourceFile("list-general.txt") { generalDomains.add(it.trim()) }
        
        // Load Google/YouTube domains
        loadResourceFile("list-google.txt") { googleDomains.add(it.trim()) }
        
        // Load excluded domains
        loadResourceFile("list-exclude.txt") { excludedDomains.add(it.trim()) }
        
        // Load excluded IPs
        loadResourceFile("ipset-exclude.txt") { 
            val ip = it.trim()
            if (ip.isNotEmpty() && !ip.startsWith("#")) {
                excludedIps.add(ip.split("/")[0])
            }
        }
    }
    
    private fun loadResourceFile(filename: String, action: (String) -> Unit) {
        try {
            val inputStream = context.assets.open(filename)
            
            inputStream.use { stream ->
                BufferedReader(InputStreamReader(stream)).use { reader ->
                    reader.forEachLine { line ->
                        val trimmed = line.trim()
                        if (trimmed.isNotEmpty() && !trimmed.startsWith("#")) {
                            action(trimmed)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
    
    fun shouldProcess(ip: String, port: Int, isTcp: Boolean): Boolean {
        // Check excluded IPs
        if (excludedIps.contains(ip)) {
            return false
        }
        
        // Check port
        val targetPortsSet = if (isTcp) targetPorts else targetUdpPorts
        if (!targetPortsSet.contains(port)) {
            return false
        }
        
        // Try to get domain from cache
        var domain = ipToDomainCache[ip]
        
        // If not in cache, try reverse DNS
        if (domain == null) {
            domain = resolveIpToDomain(ip)
            if (domain != null) {
                ipToDomainCache[ip] = domain
                domainToIpCache[domain] = ip
            }
        }
        
        if (domain != null) {
            // Check excluded domains
            if (excludedDomains.any { domain.contains(it) }) {
                return false
            }
            
            // Check if domain is in our target lists
            return generalDomains.any { domain.contains(it) } ||
                   googleDomains.any { domain.contains(it) }
        }
        
        // If we can't resolve domain, process by default for target ports
        // This allows processing of IPs that might be in our target lists
        return true
    }
    
    private fun resolveIpToDomain(ip: String): String? {
        return try {
            val addr = InetAddress.getByName(ip)
            val hostName = addr.canonicalHostName
            if (hostName != ip && !hostName.contains("in-addr.arpa")) {
                hostName
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }
    
    fun resolveDomain(domain: String): String? {
        // Check cache first
        domainToIpCache[domain]?.let { return it }
        
        // Resolve via DNS (blocking call - should be called from coroutine)
        val ip = runBlocking { dnsHandler.resolveDomain(domain) }
        if (ip != null) {
            domainToIpCache[domain] = ip
            ipToDomainCache[ip] = domain
        }
        
        return ip
    }
}

