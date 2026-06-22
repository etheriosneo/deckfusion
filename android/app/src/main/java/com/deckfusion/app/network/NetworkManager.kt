package com.deckfusion.app.network

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.util.Base64
import android.util.Log
import io.ktor.client.*
import io.ktor.client.engine.okhttp.*
import io.ktor.client.plugins.websocket.*
import io.ktor.serialization.kotlinx.*
import io.ktor.websocket.*
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json

enum class ConnectionStatus {
    DISCONNECTED,
    DISCOVERING,
    CONNECTING,
    CONNECTED
}

class NetworkManager(private val context: Context) {
    private val TAG = "NetworkManager"
    
    // Configurable state
    private val _status = MutableStateFlow(ConnectionStatus.DISCONNECTED)
    val status: StateFlow<ConnectionStatus> = _status

    private val _telemetry = MutableStateFlow(Telemetry())
    val telemetry: StateFlow<Telemetry> = _telemetry

    private val _audioSessions = MutableStateFlow<List<AudioSession>>(emptyList())
    val audioSessions: StateFlow<List<AudioSession>> = _audioSessions

    var token = "DeckFusionSecretKey123!"
    var hostIp: String? = null
    var hostPort: Int = 8080

    private val client = HttpClient(OkHttp) {
        install(WebSockets)
    }

    private var nsdManager: NsdManager? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private var multicastLock: WifiManager.MulticastLock? = null
    
    private var networkScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var socketSession: DefaultClientWebSocketSession? = null
    private var connectionJob: Job? = null
    private var isResolving = false

    init {
        nsdManager = context.getSystemService(Context.NSD_SERVICE) as NsdManager
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        multicastLock = wifi.createMulticastLock("deckfusion_multicast_lock").apply {
            setReferenceCounted(true)
        }
    }

    fun updateToken(newToken: String) {
        if (newToken.isNotBlank()) {
            token = newToken
            Log.d(TAG, "Security token updated.")
            // Trigger reconnect to authenticate with new token
            if (_status.value == ConnectionStatus.CONNECTED) {
                reconnect()
            }
        }
    }

    fun setStaticIp(ip: String, port: Int) {
        // Sanitize input: remove protocol prefixes if present
        hostIp = ip.replace("http://", "")
                  .replace("https://", "")
                  .replace("ws://", "")
                  .replace("wss://", "")
                  .split("/")[0] // Remove trailing paths
        hostPort = port
        reconnect()
    }

    /**
     * Expected format: "deckfusion:IP:PORT:TOKEN"
     */
    fun pairViaQr(data: String): Boolean {
        return try {
            if (!data.startsWith("deckfusion:")) return false
            val parts = data.removePrefix("deckfusion:").split(":")
            if (parts.size < 3) return false
            
            hostIp = parts[0]
            hostPort = parts[1].toInt()
            token = parts[2]
            
            Log.d(TAG, "Paired via QR: $hostIp:$hostPort")
            reconnect()
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse QR data: $data", e)
            false
        }
    }

    fun startDiscovery() {
        stopDiscovery()
        _status.value = ConnectionStatus.DISCOVERING
        
        try {
            multicastLock?.acquire()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to acquire multicast lock", e)
        }

        discoveryListener = object : NsdManager.DiscoveryListener {
            override fun onStartDiscoveryFailed(serviceType: String?, errorCode: Int) {
                Log.e(TAG, "Discovery Start Failed: $errorCode")
                _status.value = ConnectionStatus.DISCONNECTED
            }

            override fun onStopDiscoveryFailed(serviceType: String?, errorCode: Int) {
                Log.e(TAG, "Discovery Stop Failed: $errorCode")
            }

            override fun onDiscoveryStarted(serviceType: String?) {
                Log.d(TAG, "Service discovery started")
            }

            override fun onDiscoveryStopped(serviceType: String?) {
                Log.d(TAG, "Service discovery stopped")
            }

            override fun onServiceFound(serviceInfo: NsdServiceInfo?) {
                Log.d(TAG, "Service found: ${serviceInfo?.serviceName}")
                if (serviceInfo?.serviceType?.contains("deckfusion") == true) {
                    resolveService(serviceInfo)
                }
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo?) {
                Log.d(TAG, "Service lost: ${serviceInfo?.serviceName}")
                if (serviceInfo?.serviceName?.contains("DeckFusion") == true) {
                    disconnect()
                }
            }
        }

        try {
            nsdManager?.discoverServices("_deckfusion._tcp", NsdManager.PROTOCOL_DNS_SD, discoveryListener)
        } catch (e: Exception) {
            Log.e(TAG, "Error starting service discovery", e)
            _status.value = ConnectionStatus.DISCONNECTED
        }
    }

    private fun resolveService(serviceInfo: NsdServiceInfo) {
        if (isResolving) return
        isResolving = true
        
        nsdManager?.resolveService(serviceInfo, object : NsdManager.ResolveListener {
            override fun onResolveFailed(serviceInfo: NsdServiceInfo?, errorCode: Int) {
                Log.e(TAG, "Resolve failed: $errorCode")
                isResolving = false
                if (errorCode == 3) { // Already active
                    networkScope.launch {
                        delay(1000)
                        resolveService(serviceInfo!!)
                    }
                }
            }

            override fun onServiceResolved(resolvedServiceInfo: NsdServiceInfo?) {
                Log.d(TAG, "Service resolved: ${resolvedServiceInfo?.host?.hostAddress}")
                isResolving = false
                hostIp = resolvedServiceInfo?.host?.hostAddress
                hostPort = resolvedServiceInfo?.port ?: 8080
                connectToHost()
            }
        })
    }

    fun stopDiscovery() {
        discoveryListener?.let {
            try {
                nsdManager?.stopServiceDiscovery(it)
            } catch (e: Exception) {
                Log.e(TAG, "Error stopping discovery", e)
            }
        }
        discoveryListener = null
        try {
            if (multicastLock?.isHeld == true) {
                multicastLock?.release()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error releasing multicast lock", e)
        }
    }

    private fun connectToHost() {
        connectionJob?.cancel()
        connectionJob = networkScope.launch {
            val ip = hostIp ?: return@launch
            _status.value = ConnectionStatus.CONNECTING
            var delayMs = 1000L

            while (isActive) {
                try {
                    Log.d(TAG, "Attempting connection to ws://$ip:$hostPort")
                    client.webSocket(host = ip, port = hostPort, path = "/") {
                        socketSession = this
                        _status.value = ConnectionStatus.CONNECTED
                        Log.d(TAG, "WebSocket connected successfully")
                        delayMs = 1000L // reset retry delay

                        // Frame reading loop
                        for (frame in incoming) {
                            if (frame is Frame.Text) {
                                handleIncomingFrame(frame.readText())
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Connection error: ${e.message}. Retrying in ${delayMs}ms...")
                    _status.value = ConnectionStatus.CONNECTING
                } finally {
                    socketSession = null
                }
                delay(delayMs)
                delayMs = (delayMs * 2).coerceAtMost(30000L) // exponential backoff
            }
            _status.value = ConnectionStatus.DISCONNECTED
        }
    }

    private fun handleIncomingFrame(base64Data: String) {
        val decrypted = decryptPayload(base64Data, token) ?: return
        try {
            val push = Json.decodeFromString<StatePush>(decrypted)
            _telemetry.value = push.telemetry
            _audioSessions.value = push.audioSessions
        } catch (e: Exception) {
            Log.e(TAG, "Failed parsing JSON packet: ${e.message}")
        }
    }

    fun sendAction(payload: ActionPayload) {
        networkScope.launch {
            val session = socketSession
            if (session != null && _status.value == ConnectionStatus.CONNECTED) {
                try {
                    val rawJson = Json.encodeToString(ActionPayload.serializer(), payload)
                    val encryptedBase64 = encryptPayload(rawJson, token)
                    session.send(Frame.Text(encryptedBase64))
                } catch (e: Exception) {
                    Log.e(TAG, "Failed sending action: ${e.message}")
                }
            } else {
                Log.w(TAG, "Connection not active, action dropped.")
            }
        }
    }

    fun reconnect() {
        disconnect()
        if (hostIp != null) {
            connectToHost()
        } else {
            startDiscovery()
        }
    }

    fun disconnect() {
        stopDiscovery()
        connectionJob?.cancel()
        connectionJob = null
        networkScope.launch {
            try {
                socketSession?.close()
            } catch (e: Exception) {
                // Ignore close exceptions
            }
            socketSession = null
            _status.value = ConnectionStatus.DISCONNECTED
        }
    }

    // Encryption & Decryption Core helpers
    private fun getSecretKeySpec(token: String): SecretKeySpec {
        val digest = MessageDigest.getInstance("SHA-256")
        val hashedBytes = digest.digest(token.toByteArray(Charsets.UTF_8))
        return SecretKeySpec(hashedBytes.take(16).toByteArray(), "AES")
    }

    private fun encryptPayload(plainText: String, secretToken: String): String {
        return try {
            val keySpec = getSecretKeySpec(secretToken)
            val iv = ByteArray(12)
            SecureRandom().nextBytes(iv)
            val parameterSpec = GCMParameterSpec(128, iv)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, parameterSpec)
            
            val cipherText = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            val combined = iv + cipherText
            Base64.encodeToString(combined, Base64.NO_WRAP)
        } catch (e: Exception) {
            Log.e(TAG, "Payload encryption failed: ${e.message}")
            ""
        }
    }

    private fun decryptPayload(encryptedBase64: String, secretToken: String): String? {
        return try {
            val keySpec = getSecretKeySpec(secretToken)
            val combined = Base64.decode(encryptedBase64, Base64.NO_WRAP)
            
            val iv = combined.sliceArray(0 until 12)
            val cipherText = combined.sliceArray(12 until combined.size)
            
            val parameterSpec = GCMParameterSpec(128, iv)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, keySpec, parameterSpec)
            
            val decryptedBytes = cipher.doFinal(cipherText)
            String(decryptedBytes, Charsets.UTF_8)
        } catch (e: Exception) {
            Log.e(TAG, "Payload decryption failed: ${e.message}")
            null
        }
    }
}
