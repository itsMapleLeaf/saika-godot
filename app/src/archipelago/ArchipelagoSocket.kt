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
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNamingStrategy
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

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

	val events: SharedFlow<Events>
		field = MutableSharedFlow<Events>()

	val packets get() =
		events
			.mapNotNull { it as? Events.Packet }
			.map { it.packet }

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
					events.emit(Events.ConnectionFailed)
					return@launch
				}

			try {
				currentSocket = socket
				events.emit(Events.Connected)

				while (true) {
					val packets = socket.receiveDeserialized<List<IncomingPacket>>()
					for (packet in packets) {
						events.emit(Events.Packet(packet))
					}
				}
			} finally {
				currentSocket = null
				events.emit(Events.Closed)
			}
		}
	}

	suspend fun send(vararg packets: OutgoingPacket) {
		currentSocket?.sendSerialized(packets.toList())
	}

	suspend fun tryReceivePacket(): IncomingPacket =
		events
			.mapNotNull { event ->
				when (event) {
					is Events.ConnectionFailed -> {
						throw ConnectException("Connection failed")
					}

					Events.Closed -> {
						throw ConnectException("Connection closed after opening")
					}

					is Events.Packet -> {
						event.packet
					}

					else -> {
						null
					}
				}
			}.first()

	suspend inline fun <reified T : IncomingPacket> tryReceivePacketOf(): T {
		while (true) {
			val packet = tryReceivePacket()
			if (packet is T) return packet
		}
	}

	fun yeet() {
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

	suspend fun awaitConnection(): JoinedRoomContext {
		val roomInfo =
			withTimeoutYeeted(5.seconds) {
				tryReceivePacketOf<RoomInfoPacket>()
			}

		return JoinedRoomContext(
			socket = this,
			room = roomInfo,
		)
	}

	interface ConnectedSocketContext {
		val socket: ArchipelagoSocket
		val room: RoomInfoPacket

		context(node: Node)
		fun onPacket(collector: (packet: IncomingPacket) -> Unit) =
			node.launch {
				socket.packets.collect(collector)
			}
	}

	class JoinedRoomContext(
		override val socket: ArchipelagoSocket,
		override val room: RoomInfoPacket,
	) : ConnectedSocketContext {
		val isPasswordRequired get() = room.password

		suspend fun login(
			slotName: String,
			game: GameName,
			password: String,
		): AuthenticatedContext {
			socket.send(
				ConnectPacket(
					name = slotName,
					game = game,
					password = password,
				),
			)

			val connectedPacket =
				socket.withTimeoutYeeted(5.seconds) {
					while (true) {
						when (val packet = socket.tryReceivePacket()) {
							is ConnectedPacket -> {
								return@withTimeoutYeeted packet
							}

							is ConnectionRefusedPacket -> {
								throw LoginException(packet.errors)
							}

							else -> {}
						}
					}
					@Suppress("KotlinUnreachableCode")
					error("Unreachable")
				}

			return AuthenticatedContext(socket, room, connectedPacket)
		}
	}

	class LoginException(
		val errors: List<String>,
	) : Exception("Login refused: ${errors.joinToString()}")

	class AuthenticatedContext(
		override val socket: ArchipelagoSocket,
		override val room: RoomInfoPacket,
		val auth: ConnectedPacket,
	) : ConnectedSocketContext {
		val localSlot = auth.run { slotInfo.getValue(slot) }

		suspend fun say(messageText: String) {
			socket.send(SayPacket(messageText))

			withTimeout(5.seconds) {
				while (true) {
					val packet = socket.tryReceivePacketOf<PrintJSONPacket>()
					if (packet.type == PrintJSONType.Chat &&
						packet.slot == auth.slot
					) {
						break
					}
				}
			}
		}
	}
}

@Suppress("ktlint:standard:max-line-length")
context(node: Node)
inline fun <reified T : IncomingPacket> ArchipelagoSocket.ConnectedSocketContext.onPacketOf(crossinline collector: (packet: T) -> Unit) =
	onPacket { packet ->
		if (packet is T) collector(packet)
	}
