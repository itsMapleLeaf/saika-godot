package main.servers

import godot.annotation.Script
import godot.api.Button
import godot.api.Control
import godot.api.Label
import godot.coroutines.launch
import godot.extension.connectLambda
import godot.global.GD
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import main.helpers.PackedSceneCompanion
import main.helpers.ensureNode
import main.helpers.isValidUri
import main.helpers.observed
import main.ui.getFormField

@Script
class ServerForm : Control() {
	companion object : PackedSceneCompanion<ServerForm>("uid://cxp5k3bf7vbbc")

	/**
	 * Callback to make a form submission. Returns an error message to show in
	 * case of failure,
	 * or return an empty string on success
	 */
	var onSubmit: suspend (data: Data) -> String = { "" }

	private val addressField by lazy { getFormField("%AddressField") }
	private val passwordField by lazy { getFormField("%PasswordField") }
	private val aliasField by lazy { getFormField("%AliasField") }
	private val submitButton by lazy { ensureNode<Button>("%SubmitButton") }
	private val formErrorLabel by lazy { ensureNode<Label>("%Error") }

	private var hasSubmitted = false

	private var isPending by observed(false) { isPending ->
		addressField.inputNode.editable = !isPending
		passwordField.inputNode.editable = !isPending
		aliasField.inputNode.editable = !isPending
		submitButton.disabled = isPending
	}

	data class Data(
		val address: String,
		val password: String,
		val alias: String,
	)

	override fun _ready() {
		addressField.inputText = "ws://localhost:38281"

		addressField.submitted.connectLambda { submit() }

		addressField.useValue { address ->
			aliasField.inputPlaceholder =
				address.ifEmpty { "The MultiWorld of All Time" }
			if (hasSubmitted) {
				addressField.errorText = validateAddress(addressField.value)
			}
		}

		passwordField.submitted.connectLambda { submit() }

		aliasField.submitted.connectLambda { submit() }

		submitButton.pressed.connectLambda { submit() }
	}

	private fun setErrorMessage(errorMessage: String) {
		formErrorLabel.text = errorMessage
		formErrorLabel.visible = errorMessage.isNotEmpty()
	}

	private fun submit() {
		var hasErrors = false

		addressField.errorText = validateAddress(addressField.value)
		if (addressField.errorText.isNotEmpty()) {
			hasErrors = true
		}

		hasSubmitted = true

		if (hasErrors) return

		launch {
			isPending = true

			val data =
				Data(
					address = addressField.value,
					password = passwordField.value,
					alias = aliasField.value,
				)

			try {
				setErrorMessage(onSubmit(data))
			} catch (e: Exception) {
				setErrorMessage("Something went wrong, try again.")
				GD.printErr("Failed to submit: $e")
				if (e is CancellationException) {
					ensureActive()
				}
			} finally {
				isPending = false
			}
		}
	}
}

private fun validateAddress(address: String): String =
	if (address.trim().isEmpty()) {
		"Required"
	} else if (!isValidUri(address)) {
		"Invalid URL"
	} else {
		""
	}
