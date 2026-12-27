package app.archipelago.v1

import app.archipelago.types.GameName
import app.archipelago.types.ItemsHandling
import app.helpers.Event
import app.helpers.UnitEvent
import app.helpers.mutableEventOf
import godot.global.GD
import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.websocket.*
import io.ktor.serialization.kotlinx.*
import io.ktor.websocket.*
import kotlinx.coroutines.channels.ClosedReceiveChannelException
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.ClassDiscriminatorMode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNamingStrategy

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

class ArchipelagoClient(
	val url: String,
	val password: String,
	var socket: DefaultClientWebSocketSession,
) {
	val onConnect: Event<IncomingCommand.RoomInfo>
		field = mutableEventOf()

	val onDisconnect: UnitEvent
		field = mutableEventOf()

	val onLoginSuccess: Event<IncomingCommand.Connected>
		field = mutableEventOf()

	val onLoginError: Event<List<String>>
		field = mutableEventOf()

	private var disconnectedManually = false

	companion {
		suspend fun connect(
			url: String,
			password: String,
		): ArchipelagoClient {
			val socket = httpClient.webSocketSession(url)
			return ArchipelagoClient(url, password, socket)
		}
	}

	suspend fun receiveCommands() {
		try {
			while (true) {
				val commands = socket.receiveDeserialized<List<IncomingCommand>>()
				for (command in commands) {
					handleCommand(command)
				}
			}
		} catch (ex: ClosedReceiveChannelException) {
			if (!disconnectedManually) {
				GD.printErr("Error when receiving command: ${ex.message}")
			}
		}
	}

	suspend fun login(
		name: String,
		game: GameName,
	) {
		send(
			OutgoingCommand.Connect(
				name = name,
				game = game,
				password = password,
				itemsHandling = ItemsHandling.All,
			),
		)
	}

	suspend fun disconnect() {
		disconnectedManually = true
		socket.close()
	}

	private suspend fun send(
		command: OutgoingCommand,
		vararg otherCommands: OutgoingCommand,
	) {
		socket.sendSerialized(listOf(command) + otherCommands)
	}

	private fun handleCommand(command: IncomingCommand) {
		when (command) {
			is IncomingCommand.RoomInfo -> {
				onConnect.emit(command)
			}

			is IncomingCommand.Connected -> {
				onLoginSuccess.emit(command)
			}

			is IncomingCommand.ConnectionRefused -> {
				onLoginError.emit(command.errors)
			}

			else -> {}
		}
	}
}
