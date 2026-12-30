package app

import app.archipelago.ConnectedPacket
import app.archipelago.PrintJSONPacket
import app.helpers.PackedSceneCompanion
import app.helpers.getNodeChecked
import godot.annotation.Script
import godot.api.Control
import godot.api.LineEdit
import godot.api.RichTextLabel
import godot.coroutines.launch
import godot.global.GD

@Script
class Tracker : Control() {
	companion object : PackedSceneCompanion<Tracker>("uid://bw40ddfyruno")

	fun init(
		context: ArchipelagoConnectedSocketContext,
		connected: ConnectedPacket,
	) {
		val localSlot = connected.slotInfo.getValue(connected.slot)

		val messageInput = getNodeChecked<LineEdit>("%MessageInput")
		messageInput.placeholderText =
			"Chatting as ${localSlot.name}..."

		val chatContent = getNodeChecked<RichTextLabel>("%ChatContent")
		chatContent.text = ""

		launch {
			context.socket.packetFlow().collect { packet ->
				when (packet) {
					// is BouncedPacket -> TODO()
					// is ConnectedPacket -> TODO()
					// is ConnectionRefusedPacket -> TODO()
					// is DataPackagePacket -> TODO()
					// is InvalidPacket -> TODO()
					// is LocationInfoPacket -> TODO()

					is PrintJSONPacket -> {
						chatContent.appendText(
							packet.data.joinToString("") { it.text } + "\n",
						)
					}

					// is ReceivedItemsPacket -> TODO()
					// is RetrievedPacket -> TODO()
					// is RoomInfoPacket -> TODO()
					// is RoomUpdatePacket -> TODO()
					// is SetReplyPacket -> TODO()

					else -> {
						GD.print("Unhandled packet: $packet")
					}
				}
			}
		}
	}
}
