package app.session

import app.helpers.PackedSceneCompanion
import app.helpers.lazyEnsureNode
import godot.annotation.Export
import godot.annotation.Script
import godot.api.Control
import godot.api.Label
import godot.api.RichTextLabel

@Script
class ChatMessage : Control() {
	@Export
	var senderText = "Sender Text"
		set(value) {
			field = value
			senderLabel.text = value
		}

	@Export
	var bodyText = "Body Text"
		set(value) {
			field = value
			bodyLabel.text = value
		}

	@Export
	var bbcodeEnabled = false
		set(value) {
			field = value
			bodyLabel.bbcodeEnabled = value
		}

	private val senderLabel by lazyEnsureNode<Label>("%Sender")
	private val bodyLabel by lazyEnsureNode<RichTextLabel>("%Body")

	companion object : PackedSceneCompanion<ChatMessage>("uid://bcqsgugp5wyxn")
}
