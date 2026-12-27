package app.archipelago

import app.archipelago.types.IncomingPacket
import app.archipelago.types.OutgoingPacket
import app.helpers.emit
import app.helpers.ktSignal
import app.helpers.ktSignal0
import godot.annotation.Script
import godot.api.Node
import godot.coroutines.launch
import godot.global.GD
import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.websocket.*
import io.ktor.serialization.kotlinx.*
import io.ktor.websocket.*
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNamingStrategy
import java.net.ConnectException

private val socketJson =
	Json {
		namingStrategy = JsonNamingStrategy.SnakeCase
		ignoreUnknownKeys = true
		classDiscriminator = "cmd"
		encodeDefaults = true
	}

@Script
class ArchipelagoSocket : Node() {
	val onConnected = ktSignal0()
	val onConnectFailed = ktSignal0()
	val onClosed = ktSignal0()
	val onPacket = ktSignal<IncomingPacket>()

	private val client =
		HttpClient(CIO) {
			install(WebSockets.Plugin) {
				pingIntervalMillis = 10_000
				contentConverter = KotlinxWebsocketSerializationConverter(socketJson)

				extensions {
					install(WebSocketDeflateExtension.Companion)
				}
			}
		}

	private var isActive = false
	private var currentSocket: DefaultClientWebSocketSession? = null

	fun connect(url: String) {
		check(!isActive) { "Connection already active" }

		isActive = true

		// job is automatically canceled when node exits the tree,
		// which then closes the socket
		launch {
			val socket =
				try {
					client.webSocketSession(url)
				} catch (ex: ConnectException) {
					GD.printErr("Connection failed: $ex")
					onConnectFailed.emit()
					return@launch
				}

			currentSocket = socket
			onConnected.emit()

			while (true) {
				val packets = socket.receiveDeserialized<List<IncomingPacket>>()
				for (packet in packets) {
					onPacket.emit(packet)
				}
			}
		}.invokeOnCompletion { ex ->
			if (ex != null) {
				GD.printErr("Job completed with exception: $ex")
			}

			if (currentSocket != null) {
				currentSocket = null
				isActive = false
				onClosed.emit()
			}
		}
	}

	fun send(vararg packets: OutgoingPacket) {
		launch {
			currentSocket?.sendSerialized(packets.toList())
		}
	}
}
