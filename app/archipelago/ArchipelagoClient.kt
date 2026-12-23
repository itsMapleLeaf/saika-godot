package app.archipelago

import app.helpers.EmittableEvent
import app.helpers.Event
import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.websocket.*
import io.ktor.serialization.kotlinx.*
import io.ktor.websocket.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.ClassDiscriminatorMode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNamingStrategy
import java.net.ConnectException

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

class ArchipelagoClient private constructor(
	val url: String,
	val password: String,
	var socket: DefaultClientWebSocketSession,
) {
	val onConnect: Event<IncomingCommand.RoomInfo>
		field = EmittableEvent()

	val onDisconnect: Event<Unit>
		field = EmittableEvent()

	val onLogin: Event<IncomingCommand.Connected>
		field = EmittableEvent()

	val onLoginRefused: Event<IncomingCommand.ConnectionRefused>
		field = EmittableEvent()

	sealed interface ConnectionResult

	data class ConnectionSuccess(
		val client: ArchipelagoClient,
	) : ConnectionResult

	data class SocketConnectionError(
		val cause: ConnectException,
	) : ConnectionResult

	data class UnknownConnectionError(
		val cause: Throwable,
	) : ConnectionResult

	companion {
		suspend fun connect(
			url: String,
			password: String,
		): ConnectionResult =
			runCatching {
				val socket = httpClient.webSocketSession(url)
				ConnectionSuccess(ArchipelagoClient(url, password, socket))
			}.getOrElse { error ->
				when (error) {
					is ConnectException -> SocketConnectionError(error)
					else -> UnknownConnectionError(error)
				}
			}
	}

	suspend fun run() {
		runCatching {
			while (true) {
				val commands = socket.receiveDeserialized<List<IncomingCommand>>()
				for (command in commands) {
					handleCommand(command)
				}
			}
		}.onFailure {
			onDisconnect.emit(Unit)
			if (it is CancellationException) {
				currentCoroutineContext().ensureActive()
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
				onLogin.emit(command)
			}

			is IncomingCommand.ConnectionRefused -> {
				onLoginRefused.emit(command)
			}

			else -> {}
		}
	}
}
