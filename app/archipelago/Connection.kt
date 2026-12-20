package app.archipelago

import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.websocket.*
import io.ktor.serialization.kotlinx.*
import io.ktor.websocket.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.ClassDiscriminatorMode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNamingStrategy

suspend fun connectToArchipelagoServer(
	url: String,
	block: suspend (ArchipelagoServerConnection) -> Unit,
): ArchipelagoServerConnection {
	val socket = httpClient.webSocketSession(url)
	val connection = ArchipelagoServerConnection(url, socket)

	block(connection)

	while (true) {
		val commands = socket.receiveDeserialized<List<IncomingCommand>>()
		for (command in commands) {
			connection.handleCommand(command)
		}
	}
}

class ArchipelagoServerConnection(
	val url: String,
	val socket: DefaultClientWebSocketSession,
) {
	var onCommand: (IncomingCommand) -> Unit = {}

	fun handleCommand(command: IncomingCommand) {
		when (command) {
			is IncomingCommand.RoomInfo -> {}
			else -> {}
		}
		onCommand(command)
	}

	fun send(
		command: OutgoingCommand,
		vararg otherCommands: OutgoingCommand,
	) {
		runBlocking {
			socket.sendSerialized(listOf(command) + otherCommands)
		}
	}
}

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
