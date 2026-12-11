package app.session

import app.helpers.deferLambda
import app.helpers.ensureNode
import godot.annotation.Emit
import godot.annotation.Script
import godot.api.Button
import godot.api.Control
import godot.api.LineEdit
import godot.core.signal1
import godot.extension.connectLambda

@Script
class ChatMessageInput : Control() {
    @Emit("text") val submit by signal1<String>()

    private val input by lazy { ensureNode<LineEdit>("%Input") }
    private val sendButton by lazy { ensureNode<Button>("%SendButton") }

    override fun _ready() {
        input.textSubmitted.connectLambda {
            submit()
            deferLambda { input.grabFocus() }
        }

        sendButton.pressed.connectLambda { submit() }
    }

    private fun submit() {
        submit.emit(input.text)
        input.text = ""
    }
}
