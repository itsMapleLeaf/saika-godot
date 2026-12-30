package app

import app.archipelago.ArchipelagoAuthenticatedContext
import app.archipelago.PrintJSONPacket
import app.helpers.PackedSceneCompanion
import app.helpers.getNodeChecked
import app.helpers.syncProp
import godot.annotation.Script
import godot.api.Button
import godot.api.Control
import godot.api.LineEdit
import godot.api.RichTextLabel
import godot.coroutines.launch
import godot.extension.connectLambda
import godot.global.GD
import kotlinx.coroutines.flow.MutableStateFlow

@Script
class Tracker : Control() {
	companion object : PackedSceneCompanion<Tracker>("uid://bw40ddfyruno")

	fun init(context: ArchipelagoAuthenticatedContext) {
		val localSlot =
			context.connectedInfo.slotInfo.getValue(
				context.connectedInfo.slot,
			)

		// TODO: move message input stuff to separate component/scene

		val messageSubmitPending = MutableStateFlow(false)

		val messageInput =
			getNodeChecked<LineEdit>("%MessageInput").apply {
				placeholderText = "Chatting as ${localSlot.name}..."
				syncProp(messageSubmitPending, ::editable) { !it }
			}

		fun submitMessage() {
			if (messageSubmitPending.value) return
			messageSubmitPending.value = true

			val messageText = messageInput.text

			launch {
				context.say(messageText)
			}.invokeOnCompletion { cause ->
				messageSubmitPending.value = false

				if (cause != null) {
					GD.printErr("Failed to send message: $cause")
				} else {
					messageInput.text = ""
				}
			}
		}

		messageInput.textSubmitted.connectLambda {
			submitMessage()
		}

		getNodeChecked<Button>("%SendMessageButton").apply {
			syncProp(messageSubmitPending, ::disabled)
			pressed.connectLambda {
				submitMessage()
			}
		}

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
