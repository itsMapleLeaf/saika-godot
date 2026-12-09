package app.archipelago

import godot.annotation.Script
import godot.api.Node
import godot.coroutines.GodotDispatchers
import godot.coroutines.launch
import godot.global.GD
import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.websocket.*
import io.ktor.serialization.*
import io.ktor.serialization.kotlinx.*
import io.ktor.websocket.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.ClosedReceiveChannelException
import kotlinx.coroutines.withContext
import kotlinx.io.files.Path
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.*
import java.io.File
import kotlin.uuid.Uuid

@Script
class Client(
	private val serverUrl: String,
	private val onConnected: () -> Unit,
	private val onDisconnected: () -> Unit,
	private val onReceivedCommand: (IncomingCommand) -> Unit,
) : Node() {
	private var socket: DefaultClientWebSocketSession? = null
	private var connectionJob: Job? = null

	private val socketJson = Json {
		namingStrategy = JsonNamingStrategy.SnakeCase
		ignoreUnknownKeys = true
		classDiscriminator = "cmd"
		encodeDefaults = true

		@OptIn(ExperimentalSerializationApi::class)
		classDiscriminatorMode = ClassDiscriminatorMode.POLYMORPHIC
	}

	private val client = HttpClient(CIO) {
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

	fun connect() {
		if (connectionJob != null) {
			error("Already connected")
		}

		connectionJob = launch {
			val socket = try {
				client.webSocketSession(serverUrl)
			} catch (_: CancellationException) {
				GD.print("Cancelled")
				return@launch
			} catch (ex: Exception) {
				GD.printErr("Failed to connect: $ex")
				return@launch
			}

			try {
				this@Client.socket = socket
				onConnected()

				while (true) {
					val commands = try {
						socket.receiveDeserialized<List<IncomingCommand>>()
					} catch (ex: SerializationException) {
						GD.printErr("Failed to deserialize commands: $ex")
						continue
					} catch (ex: WebsocketDeserializeException) {
						GD.printErr("Failed to deserialize commands: $ex")
						continue
					} catch (_: ClosedReceiveChannelException) {
						GD.printErr("Connection lost")
						break
					} catch (_: CancellationException) {
						GD.print("Cancelled")
						break
					}

					for (command in commands) {
						onReceivedCommand(command)
					}
				}
			} finally {
				withContext(NonCancellable) {
					socket.close()
				}
			}
		}

		connectionJob!!.invokeOnCompletion { ex ->
			if (ex != null && ex !is CancellationException) {
				GD.printErr("Connection job closed: $ex")
			}
			socket = null
			connectionJob = null
			onDisconnected()
		}
	}

	fun disconnect() {
		connectionJob?.cancel()
	}

	fun send(commands: List<OutgoingCommand>) {
		launch(GodotDispatchers.MainThreadDeferred) {
			val socket = this@Client.socket
			if (socket == null) {
				GD.printErr("Not connected")
				return@launch
			}
			socket.sendSerialized(commands)
		}
	}

	fun send(vararg commands: OutgoingCommand) {
		send(commands.toList())
	}

	@Serializable
	private data class CommonData(val uuid: String)


	companion object {
		val playerUuid by lazy { resolvePlayerUuid() }

		@OptIn(ExperimentalSerializationApi::class)
		private fun resolvePlayerUuid(): String {
			val filePath = Path(getArchipelagoCacheFolder(), "common.json")
			val file = File(filePath.toString())

			return if (file.exists()) {
				val data = Json.decodeFromStream<CommonData>(file.inputStream())
				data.uuid
			} else {
				val newUuid = Uuid.random().toString()
				try {
					Json.encodeToStream(CommonData(newUuid), file.outputStream())
				} catch (e: Exception) {
					GD.pushWarning("(non-fatal) Failed to save new UUID: $e")
				}
				newUuid
			}
		}

		private fun getArchipelagoCacheFolder(): String {
			val systemName = System.getProperty("os.name").lowercase()
			val env = System.getenv()

			return when {
				systemName.contains("windows") -> {
					"${env["LOCALAPPDATA"]}/Archipelago/Cache"
				}

				systemName.contains("mac") -> {
					"${env["HOME"]}/Library/Caches/Archipelago"
				}

				else -> {
					"${env["HOME"]}/.cache/Archipelago"
				}
			}
		}
	}
}
