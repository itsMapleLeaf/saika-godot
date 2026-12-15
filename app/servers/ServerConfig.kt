package app.servers

import kotlinx.serialization.Serializable

private val simpleFormatRegex =
	Regex("""^(?:([a-z]+)://)?([a-z.]+)(?::(\d+))?$""", RegexOption.IGNORE_CASE)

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
			val match =
				simpleFormatRegex.matchEntire(addressInput)
					// If it doesn't match the simple format, assume it's a valid URL.
					// This is an advanced edge case for when the server isn't just localhost
					// or ap.gg
					?: return addressInput

			val [protocolMatch, host, portMatch] = match.destructured

			val protocol =
				if (protocolMatch.isNotEmpty()) {
					protocolMatch
				} else if (isLocalhost(host)) {
					"ws"
				} else {
					"wss"
				}

			val port = portMatch.ifEmpty { "38281" }

			return "$protocol://$host:$port"
		}
}

private val localhostAddresses = setOf("localhost", "127.0.0.1", "::1")

private fun isLocalhost(host: String) = host.trim() in localhostAddresses
