package app

import godot.annotation.Script
import godot.api.Node
import godot.api.WebSocketPeer
import godot.core.Error
import godot.core.signal0
import godot.core.signal1
import godot.global.GD

@Script
class WebSocket : Node() {
	val connected by signal0()
	val closed by signal0()
	val receivedMessage by signal1<String>()
	val connectionFailed by signal0()

	private val socket = WebSocketPeer()
	private var isOpen = false
	private var lastState = WebSocketPeer.State.CONNECTING

	fun connect(url: String) {
		check(!isOpen) { "Connection already active" }

		val result = socket.connectToUrl(url)
		if (result == Error.OK) {
			isOpen = true
			GD.print("Connecting to $url")
		} else {
			connectionFailed.emit()
			GD.printErr("""Failed to start connection to "$url" - $result""")
		}
	}

	fun send(data: String) {
		socket.sendText(data)
	}

	override fun _process(delta: Double) {
		if (!isOpen) return

		socket.poll()

		val state = socket.getReadyState()

		if (state != lastState) {
			GD.print("state changed: $state")

			when (state) {
				WebSocketPeer.State.OPEN -> {
					connected.emit()
				}

				WebSocketPeer.State.CLOSED -> {
					closed.emit()
				}

				else -> {}
			}

			lastState = state
		}

		when (state) {
			WebSocketPeer.State.CONNECTING -> {
			}

			WebSocketPeer.State.OPEN -> {
				while (socket.getAvailablePacketCount() > 0) {
					val message = socket.getPacket().getStringFromUtf8()
					receivedMessage.emit(message)
				}
			}

			WebSocketPeer.State.CLOSING -> {
			}

			WebSocketPeer.State.CLOSED -> {
				val code = socket.getCloseCode()
				GD.print("Socket closed with code $code")
				isOpen = false
			}
		}
	}

	override fun _exitTree() {
		GD.print("Exited tree")
		socket.close()
	}
}
