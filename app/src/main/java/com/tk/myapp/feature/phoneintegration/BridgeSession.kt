package com.tk.myapp.feature.phoneintegration

/** Each direction advances independently. The sender holds the socket write lock. */
internal class BridgeSession {
    private var nextIn = 0L
    private var nextOut = 0L

    fun outgoing(): String = "phone:" + nextOut++

    fun receive(marker: String) {
        require(marker == "mac:$nextIn") { "Unexpected bridge frame" }
        nextIn++
    }

    companion object {
        fun validId(id: String): Boolean =
            id.length == 36 && runCatching { java.util.UUID.fromString(id).toString() == id.lowercase() }.getOrDefault(false)

        fun matchesIdentity(id: String, key: String, trusted: List<TrustedPhonePeer>): Boolean =
            trusted.none { (it.id == id) != (it.publicKeyBase64 == key) }
    }
}
