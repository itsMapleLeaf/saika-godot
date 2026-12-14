package app.servers

import app.helpers.ensureNode
import app.ui.getFormField
import godot.annotation.Script
import godot.api.Button
import godot.api.Control
import godot.api.Label
import godot.extension.connectLambda
import java.net.URI

@Script
class ServerForm : Control() {
	var onSubmit: (ServerConfig) -> Unit = {}

	private val addressField by lazy { getFormField("%AddressField") }
	private val passwordField by lazy { getFormField("%PasswordField") }
	private val aliasField by lazy { getFormField("%AliasField") }
	private val submitButton by lazy { ensureNode<Button>("%SubmitButton") }
	private val formErrorLabel by lazy { ensureNode<Label>("%Error") }

	private var hasSubmitted = false

	override fun _ready() {
		addressField.submitted.connectLambda { submit() }

		addressField.useValue { address ->
			aliasField.inputPlaceholder = address.ifEmpty { "The MultiWorld of All Time" }
			if (hasSubmitted) {
				addressField.errorText = validateAddress(addressField.value)
			}
		}

		passwordField.submitted.connectLambda { submit() }

		aliasField.submitted.connectLambda { submit() }

		submitButton.pressed.connectLambda { submit() }
	}

	private fun submit() {
		var hasErrors = false

		addressField.errorText = validateAddress(addressField.value)
		if (addressField.errorText.isNotEmpty()) {
			hasErrors = true
		}

		hasSubmitted = true

		if (!hasErrors) {
			onSubmit(
				ServerConfig(
					addressInput = addressField.value,
					password = passwordField.value,
					aliasInput = aliasField.value,
				),
			)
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

fun isValidUri(text: String) =
	try {
		URI(text)
		true
	} catch (_: Exception) {
		false
	}
