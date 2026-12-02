package app.components

import app.helpers.lazyNode
import godot.annotation.Script
import godot.api.Button
import godot.core.signal1
import godot.extension.connectLambda


@Script
class NewServerButton : Button() {
    val submit by signal1<ServerForm.Submission>()

    val dialogOverlay by lazyNode<DialogOverlay>("%DialogOverlay")
    val serverForm by lazyNode<ServerForm>("%ServerForm")

    override fun _ready() {
        serverForm.submit.connectLambda { submission ->
            submit.emit(submission)
            dialogOverlay.dismiss()
        }

        serverForm.cancel.connectLambda {
            dialogOverlay.dismiss()
        }
    }

    override fun _pressed() {
        dialogOverlay.show()
    }
}
