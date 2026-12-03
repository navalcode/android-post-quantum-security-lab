package dev.navalcode.pqlab

import dev.navalcode.pqlab.core.ExchangeKind
import dev.navalcode.pqlab.core.ExchangePacket
import java.util.Base64
import org.json.JSONObject

internal object ExchangeCodec {
    fun read(source: ByteArray): ExchangePacket {
        require(source.size in 1..ExchangePacket.MAX_BYTES)
        val json = JSONObject(source.decodeToString(throwOnInvalidSequence = true))
        require(json.opt("schema") == 1)
        val kind = ExchangeKind.entries.single { it.label == json.getString("kind") }
        require(json.getString("algorithm") == kind.algorithm)
        return ExchangePacket(
            kind,
            requireNotNull(decode(json, "publicKey")),
            decode(json, "payload"),
            decode(json, "proof"),
        )
    }

    fun write(packet: ExchangePacket): ByteArray =
        JSONObject()
            .apply {
                put("schema", 1)
                put("kind", packet.kind.label)
                put("algorithm", packet.kind.algorithm)
                put("publicKey", Base64.getEncoder().encodeToString(packet.publicKey))
                packet.payload?.let { put("payload", Base64.getEncoder().encodeToString(it)) }
                packet.proof?.let { put("proof", Base64.getEncoder().encodeToString(it)) }
            }
            .toString(2)
            .encodeToByteArray()

    private fun decode(json: JSONObject, field: String): ByteArray? =
        if (json.isNull(field)) null
        else {
            val raw = json.getString(field)
            Base64.getDecoder().decode(raw).also {
                require(Base64.getEncoder().encodeToString(it) == raw)
            }
        }
}
