package app.session

import app.components.FormField
import app.helpers.ensureNode
import godot.annotation.Export
import godot.annotation.Script
import godot.api.Button
import godot.api.Control
import godot.api.Resource
import godot.core.signal1
import godot.extension.connectLambda

@Script
class NewSessionForm : Control() {
    val submit by signal1<Submission>()

    private val hostField by lazy { FormField(ensureNode("%HostField")) }
    private val portField by lazy { FormField(ensureNode("%PortField")) }
    private val passwordField by lazy { FormField(ensureNode("%PasswordField")) }
    private val slotField by lazy { FormField(ensureNode("%SlotField")) }
    private val gameField by lazy { FormField(ensureNode("%GameField")) }
    private val submitButton by lazy { ensureNode<Button>("%SubmitButton") }

    override fun _ready() {
        submitButton.pressed.connectLambda { submit() }
        slotField.submitted.connectLambda { submit() }
        gameField.submitted.connectLambda { submit() }
    }

    private fun submit() {
        val submission =
            Submission(
                host = hostField.inputText,
                port = portField.inputText,
                password = passwordField.inputText,
                gameName = gameField.inputText,
                slotName = slotField.inputText,
            )
        submit.emit(submission)
    }

    @Script("NewSessionForm.Submission")
    class Submission(
        @Export val host: String,
        @Export val port: String,
        @Export val password: String,
        @Export val gameName: String,
        @Export val slotName: String,
    ) : Resource()
}
