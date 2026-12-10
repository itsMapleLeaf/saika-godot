package app.session

import app.archipelago.IncomingCommand
import app.helpers.PackedSceneCompanion
import app.helpers.lazyNode
import godot.annotation.Script
import godot.api.Label
import godot.api.RichTextLabel

@Script
class ChatMessage : RichTextLabel() {
    private val senderLabel by lazyNode<Label>("%Sender")
    private val bodyLabel by lazyNode<RichTextLabel>("%Body")

    fun render(message: Session.Message) {
        senderLabel.text = message.sender ?: "System"
        bodyLabel.text = message.getBody()
        bodyLabel.bbcodeEnabled = message.source.type != IncomingCommand.PrintJSONType.Chat
    }

    companion object : PackedSceneCompanion<ChatMessage>("uid://bcqsgugp5wyxn")
}
