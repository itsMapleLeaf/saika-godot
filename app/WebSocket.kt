package app

import godot.annotation.Script
import godot.api.Node
import godot.core.signal0
import godot.core.signal1
import godot.coroutines.launch
import godot.global.GD
import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.websocket.*
import io.ktor.websocket.*
import java.net.ConnectException

@Script
class WebSocket : Node() {
	val connected by signal0()
	val connectionFailed by signal0()
	val closed by signal0()
	val receivedMessage by signal1<String>()

	private val client =
		HttpClient(CIO) {
			install(WebSockets.Plugin) {
				pingIntervalMillis = 10_000
// 			contentConverter = KotlinxWebsocketSerializationConverter(socketJson)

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
			try {
				val socket =
					try {
						client.webSocketSession(url)
					} catch (ex: ConnectException) {
						GD.printErr("Connection failed: $ex")
						connectionFailed.emit()
						return@launch
					}

				currentSocket = socket
				connected.emit()

				for (frame in socket.incoming) {
					if (frame !is Frame.Text) {
						GD.printErr("Expected text frame, received ${frame::class.simpleName}; skipping.")
						continue
					}
					receivedMessage.emit(frame.readText())
				}
			} finally {
				if (currentSocket != null) {
					currentSocket = null
					isActive = false
					closed.emit()
				}
			}
		}
	}

	fun send(data: String) {
		launch {
			currentSocket?.send(Frame.Text(data))
		}
	}
}
