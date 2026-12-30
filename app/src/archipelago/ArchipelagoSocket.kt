package app.archipelago

import godot.annotation.Script
import godot.api.Node
import godot.coroutines.launch
import godot.global.GD
import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.websocket.*
import io.ktor.serialization.kotlinx.*
import io.ktor.websocket.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNamingStrategy
import kotlin.time.Duration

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
	private val client =
		HttpClient(CIO) {
			install(WebSockets.Plugin) {
				pingIntervalMillis = 10_000
				contentConverter =
					KotlinxWebsocketSerializationConverter(socketJson)

				extensions {
					install(WebSocketDeflateExtension.Companion)
				}
			}
		}

	private var currentSocket: DefaultClientWebSocketSession? = null

	val events: ReceiveChannel<Events>
		field = Channel()

	sealed interface Events {
		object Connected : Events

		object ConnectionFailed : Events

		object Closed : Events

		class Packet(
			val packet: IncomingPacket,
		) : Events
	}

	class ConnectException(
		message: String,
	) : Exception(message)

	override fun _ready() {
		// job is automatically canceled when node exits the tree,
		// which then closes the socket
		launch {
			val socket =
				try {
					client.webSocketSession(url)
				} catch (ex: ConnectException) {
					GD.printErr("Connection failed: $ex")
					events.send(Events.ConnectionFailed)
					return@launch
				}

			try {
				currentSocket = socket
				events.send(Events.Connected)

				while (true) {
					val packets = socket.receiveDeserialized<List<IncomingPacket>>()
					for (packet in packets) {
						events.send(Events.Packet(packet))
					}
				}
			} finally {
				events.send(Events.Closed)
				currentSocket = null
			}
		}
	}

	fun send(vararg packets: OutgoingPacket) {
		launch {
			currentSocket?.sendSerialized(packets.toList())
		}
	}

	suspend fun tryReceivePacket(): IncomingPacket {
		while (true) {
			when (val event = events.receive()) {
				is Events.ConnectionFailed -> {
					throw ConnectException("Connection failed")
				}

				Events.Closed -> {
					throw ConnectException("Connection closed after opening")
				}

				is Events.Packet -> {
					return event.packet
				}

				else -> {}
			}
		}
	}

	fun packetFlow() =
		events
			.receiveAsFlow()
			.mapNotNull { it as? Events.Packet }
			.map { it.packet }

	suspend inline fun <reified T : IncomingPacket> tryReceivePacketOf(): T {
		while (true) {
			val packet = tryReceivePacket()
			if (packet is T) return packet
		}
	}

	fun yeet() {
		events.cancel()
		launch(NonCancellable) {
			currentSocket?.close()
		}.invokeOnCompletion {
			queueFree()
		}
	}

	suspend fun <T> withTimeoutYeeted(
		duration: Duration,
		block: suspend CoroutineScope.() -> T,
	): T =
		try {
			withTimeout(duration, block)
		} catch (e: TimeoutCancellationException) {
			yeet()
			throw e
		}
}
