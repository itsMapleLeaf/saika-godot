package app.archipelago

import app.helpers.emit
import app.helpers.ktSignal
import app.helpers.ktSignalOf
import godot.annotation.Script
import godot.api.Node
import godot.coroutines.launch
import godot.global.GD
import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.websocket.*
import io.ktor.serialization.kotlinx.*
import io.ktor.websocket.*
import kotlinx.coroutines.NonCancellable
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
class ArchipelagoSocket(
	val url: String,
) : Node() {
	val onConnected = ktSignal()
	val onConnectionFailed = ktSignal()
	val onClosed = ktSignal()
	val onPacket = ktSignalOf<IncomingPacket>()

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

	private var currentSocket: DefaultClientWebSocketSession? = null
	private var wasYeeted = false

	override fun _ready() {
		var failed = false

		// job is automatically canceled when node exits the tree,
		// which then closes the socket
		launch {
			val socket =
				try {
					client.webSocketSession(url)
				} catch (ex: ConnectException) {
					GD.printErr("Connection failed: $ex")
					failed = true
					onConnectionFailed.emit()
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
			// prevent unnecessary logging and closing steps
			if (wasYeeted || failed) {
				return@invokeOnCompletion
			}

			if (ex != null) {
				GD.printErr("Job completed with exception: $ex")
			}

			if (currentSocket != null) {
				currentSocket = null
				onClosed.emit()
			}
		}
	}

	fun send(vararg packets: OutgoingPacket) {
		launch {
			currentSocket?.sendSerialized(packets.toList())
		}
	}

	fun yeet() {
		wasYeeted = true
		launch(NonCancellable) {
			currentSocket?.close()
		}.invokeOnCompletion {
			queueFree()
		}
	}
}
