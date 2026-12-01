package app.components

import app.shared.ensureNodeAs
import app.shared.lazyNode
import godot.annotation.Export
import godot.annotation.Script
import godot.api.*
import godot.core.Key
import godot.core.signal0
import godot.core.signal1
import godot.extension.connectLambda


@Script
class NewServerButton : Button() {
    val submit by signal1<Submission>()
    val cancel by signal0()

    val dialogOverlay by lazyNode<Control>("%DialogOverlay")
    val nameField by lazy { FormField(ensureNodeAs("%NameField")) }
    val hostField by lazy { FormField(ensureNodeAs("%HostField")) }
    val portField by lazy { FormField(ensureNodeAs("%PortField")) }
    val passwordField by lazy { FormField(ensureNodeAs("%PasswordField")) }
    val connectButton by lazyNode<Button>("%ConnectButton")
    val cancelButton by lazyNode<Button>("%CancelButton")

    override fun _ready() {
        connectButton.pressed.connectLambda {
            val submission = Submission(
                alias = nameField.inputText,
                host = hostField.inputText,
                port = portField.inputText.toInt(),
                password = passwordField.inputText,
            )

            submit.emit(submission)
            dialogOverlay.hide()
        }

        cancelButton.pressed.connectLambda {
            cancel.emit()
            dialogOverlay.hide()
        }
    }

    override fun _pressed() {
        dialogOverlay.show()
    }

    override fun _unhandledKeyInput(event: InputEvent) {
        if (
            dialogOverlay.visible
            && event is InputEventKey
            && event.keycode == Key.ESCAPE
            && event.isPressed()
            && !event.echo
        ) {
            getViewport()!!.setInputAsHandled()
            cancel.emit()
            dialogOverlay.hide()
        }
    }

    @Script("NewServerButtonSubmission")
    class Submission(
        @Export val alias: String,
        @Export val host: String,
        @Export val port: Int,
        @Export val password: String,
    ) : Resource()
}
