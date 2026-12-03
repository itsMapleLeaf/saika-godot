package app.session

import app.components.FormField
import app.helpers.ensureNode
import godot.annotation.Export
import godot.annotation.Script
import godot.api.Button
import godot.api.Control
import godot.api.Resource
import godot.core.signal0
import godot.core.signal1
import godot.extension.connectLambda

@Script
class NewSessionForm : Control() {
    @Export
    var cancellable = true
        set(value) {
            field = value
            cancelButton.visible = value
        }

    val submit by signal1<Submission>()
    val cancel by signal0()

    //    val aliasField by lazy { FormField(ensureNode("%AliasField")) }
    val hostField by lazy { FormField(ensureNode("%HostField")) }
    val portField by lazy { FormField(ensureNode("%PortField")) }
    val passwordField by lazy { FormField(ensureNode("%PasswordField")) }
    val slotField by lazy { FormField(ensureNode("%SlotField")) }
    val gameField by lazy { FormField(ensureNode("%GameField")) }
    val submitButton by lazy { ensureNode<Button>("%SubmitButton") }
    val cancelButton by lazy { ensureNode<Button>("%CancelButton") }

    override fun _ready() {
        submitButton.pressed.connectLambda {
            val submission = Submission(
//                alias = aliasField.inputText,
                host = hostField.inputText,
                port = portField.inputText,
                password = passwordField.inputText,
                gameName = gameField.inputText,
                slotName = slotField.inputText,
            )

            submit.emit(submission)
        }

        cancelButton.pressed.connectLambda {
            cancel.emit()
        }

        cancellable = cancellable
    }

    @Script("NewSessionForm.Submission")
    class Submission(
//        @Export val alias: String,
        @Export val host: String,
        @Export val port: String,
        @Export val password: String,
        @Export val gameName: String,
        @Export val slotName: String,
    ) : Resource()
}
