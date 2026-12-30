package app

import app.archipelago.ConnectedPacket
import app.helpers.PackedSceneCompanion
import app.helpers.getNodeChecked
import godot.annotation.Script
import godot.api.Control
import godot.api.LineEdit

@Script
class Tracker : Control() {
	companion object : PackedSceneCompanion<Tracker>("uid://bw40ddfyruno")

	fun render(
		context: ArchipelagoSocketContext,
		connected: ConnectedPacket,
	) {
		val localSlot = connected.slotInfo.getValue(connected.slot)

		val messageInput = getNodeChecked<LineEdit>("%MessageInput")
		messageInput.placeholderText =
			"Chatting as ${localSlot.name}..."
	}
}
