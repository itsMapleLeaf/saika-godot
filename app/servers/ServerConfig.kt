package app.servers

import io.ktor.http.*
import kotlinx.serialization.Serializable
import java.net.URI

@Serializable
data class ServerConfig(
	val addressInput: String,
	val password: String,
	val aliasInput: String,
) {
	val alias: String
		get() = aliasInput.ifEmpty { addressInput }

	/**
	 * Resolved from the input [addressInput], used to actually connect to the server.
	 * Provides a default protocol and port based on input,
	 * while preserving the original URL as entered (user/pass, path, etc.)
	 */
	val address: String
		get() {
			// using URI because it parses 'incomplete' address inputs the way we want it to:
			// - "localhost" ->       host = localhost, protocol = null, port = -1
			// - "wss://localhost" -> host = localhost, protocol = wss,  port = -1
			// - "localhost:12345" -> host = localhost, protocol = null, port = 12345
			val uri = URI(addressInput)

			// ...then using Ktor's URLBuilder to edit it, to preserve _everything_ from the old URL,
			// because making derived URI objects is annoying for some reason
			val resolved = URLBuilder(Url(uri))
			resolved.protocol = if (isLocalhost(uri.host)) URLProtocol.WS else URLProtocol.WSS
			resolved.port = uri.port.takeIf { uri.port != -1 } ?: 38281

			return resolved.toString()
		}
}

private val localhostAddresses = setOf("localhost", "127.0.0.1", "::1")

private fun isLocalhost(host: String) = host.trim() in localhostAddresses
