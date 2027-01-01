package app

import app.archipelago.ArchipelagoSocket
import app.archipelago.PrintJSONPacket
import app.archipelago.onPacketOf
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

	fun setup(context: ArchipelagoSocket.AuthenticatedContext) {
		setupChatInput(context)
		setupChatContent(context)
	}

	private fun setupChatContent(context: ArchipelagoSocket.AuthenticatedContext) {
		val chatContent = getNodeChecked<RichTextLabel>("%ChatContent")
		chatContent.text = ""

		context.onPacketOf<PrintJSONPacket> { packet ->
			chatContent.appendText(
				packet.data.joinToString("") { it.text } + "\n",
			)
		}
	}

	private fun setupChatInput(context: ArchipelagoSocket.AuthenticatedContext) {
		val messageSubmitPending = MutableStateFlow(false)

		val messageInput =
			getNodeChecked<LineEdit>("%MessageInput").apply {
				placeholderText = "Chatting as ${context.localSlot.name}..."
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
	}
}
