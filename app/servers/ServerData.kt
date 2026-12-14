package app.servers

import app.helpers.URISerializer
import kotlinx.serialization.Serializable
import java.net.URI

@Serializable
data class ServerData(
	@Serializable(URISerializer::class) val address: URI,
	val password: String,
	val aliasInput: String,
) {
	val alias: String
		get() = aliasInput.ifEmpty { address.toString() }

	val resolvedAddress: URI
		get() {
			val scheme = address.scheme ?: getDefaultScheme()
			val port = address.port.takeIf { address.port != -1 } ?: 38281
			return URI("$scheme://${address.host}:$port")
		}
}

private fun ServerData.getDefaultScheme(): String =
	when (address.host) {
		"localhost",
		"127.0.0.1",
		"::1",
		-> "ws"

		else -> "wss"
	}
