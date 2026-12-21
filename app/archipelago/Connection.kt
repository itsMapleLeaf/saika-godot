package app.archipelago

import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.websocket.*
import io.ktor.serialization.kotlinx.*
import io.ktor.websocket.*
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.ClassDiscriminatorMode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNamingStrategy

suspend fun connectToArchipelagoServer(
	url: String,
	password: String,
): ArchipelagoRoom {
	val socket = httpClient.webSocketSession(url)
	val remainingCommands = mutableListOf<IncomingCommand>()

	var roomInfo: IncomingCommand.RoomInfo? = null
	while (roomInfo == null) {
		val commands = socket.receiveDeserialized<List<IncomingCommand>>()
		for (command in commands) {
			if (command is IncomingCommand.RoomInfo) {
				roomInfo = command
			} else {
				remainingCommands.add(command)
			}
		}
	}

	return ArchipelagoRoom(url, password, socket, roomInfo, remainingCommands)
}

private suspend fun DefaultClientWebSocketSession.sendArchipelagoCommand(
	command: OutgoingCommand,
	vararg otherCommands: OutgoingCommand,
) {
	sendSerialized(listOf(command) + otherCommands)
}

class ArchipelagoRoom(
	val url: String,
	val password: String,
	val socket: DefaultClientWebSocketSession,
	val roomInfo: IncomingCommand.RoomInfo,
	val remainingCommands: MutableList<IncomingCommand>,
) {
	suspend fun login(
		name: String,
		game: GameName,
	): ArchipelagoConnectedSlot {
		socket.sendArchipelagoCommand(
			OutgoingCommand.Connect(
				name = name,
				game = game,
				password = password,
				itemsHandling = ItemsHandling.All,
			),
		)

		var connectedInfo: IncomingCommand.Connected? = null
		while (connectedInfo == null) {
			val commands = socket.receiveDeserialized<List<IncomingCommand>>()
			for (command in commands) {
				when (command) {
					is IncomingCommand.Connected -> {
						connectedInfo = command
					}

					is IncomingCommand.ConnectionRefused -> {
						throw ArchipelagoLoginException(command.errors)
					}

					else -> {
						remainingCommands.add(command)
					}
				}
			}
		}

		return ArchipelagoConnectedSlot(
			socket,
			roomInfo,
			connectedInfo,
			remainingCommands,
		)
	}
}

class ArchipelagoConnectedSlot(
	val socket: DefaultClientWebSocketSession,
	val roomInfo: IncomingCommand.RoomInfo,
	val connectedInfo: IncomingCommand.Connected,
	val remainingCommands: MutableList<IncomingCommand>,
) {
	// large TODO
}

class ArchipelagoLoginException(
	@Suppress("CanBeParameter")
	val errors: List<String>,
) : Throwable("AP login failed: ${errors.joinToString(",")}}")

private val socketJson =
	Json {
		namingStrategy = JsonNamingStrategy.SnakeCase
		ignoreUnknownKeys = true
		classDiscriminator = "cmd"
		encodeDefaults = true

		@OptIn(ExperimentalSerializationApi::class)
		classDiscriminatorMode =
			ClassDiscriminatorMode.POLYMORPHIC
	}

private val httpClient =
	HttpClient(CIO) {
		install(WebSockets.Plugin) {
			pingIntervalMillis = 10_000
			contentConverter = KotlinxWebsocketSerializationConverter(socketJson)

			extensions {
				install(WebSocketDeflateExtension.Companion)
			}
		}

		install(HttpTimeout) {
			connectTimeoutMillis = 1_000
			requestTimeoutMillis = 1_000
		}
	}
