package app

import godot.annotation.Script
import godot.api.Control
import godot.api.WebSocketPeer
import godot.core.Error
import godot.global.GD

@Script
class App : Control() {
	private val socket = WebSocketPeer()
	private var isOpen = true

	override fun _ready() {
		val result = socket.connectToUrl("ws://localhost:38281")
		if (result != Error.OK) {
			GD.pushError("Failed to connect")
		}
	}

	override fun _process(delta: Double) {
		if (isOpen) {
			socket.poll()
		}
		
		when (socket.getReadyState()) {
			WebSocketPeer.State.CONNECTING -> {
			}

			WebSocketPeer.State.OPEN -> {
				while (socket.getAvailablePacketCount() > 0) {
					val packetText = socket.getPacket().getStringFromUtf8()
// 					val data = JSON.parseString(packetText)
					GD.print("Data from server: $packetText")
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
}
