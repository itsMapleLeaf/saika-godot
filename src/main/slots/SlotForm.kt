package main.slots

import godot.annotation.Script
import godot.api.Button
import godot.api.Control
import godot.api.OptionButton
import godot.core.Key
import godot.coroutines.launch
import godot.extension.connectLambda
import godot.global.GD
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import main.archipelago.GameName
import main.helpers.PackedSceneCompanion
import main.helpers.ensureNode
import main.helpers.isKeyPressed
import main.helpers.observed
import main.ui.getFormField

@Script
class SlotForm : Control() {
	companion object : PackedSceneCompanion<SlotForm>("uid://c22phusepa6af")

	var onSubmit: suspend (Data) -> Unit = { }

	var gameOptions = listOf<GameName>()
		set(value) {
			field = value.filter { it.string != "Archipelago" }.sorted()
			populateGameSelect()
		}

	val nameField by lazy { getFormField("%NameField") }

	private val gameSelect by lazy {
		ensureNode<Control>("%GameField").ensureNode<OptionButton>("Select")
	}

	private val submitButton by lazy { ensureNode<Button>("%SubmitButton") }

	// TODO because I'm literally too lazy to open Godot and add a label element right now
	// private val errorLabel by lazy { ensureNode<Label>("%ErrorLabel") }

	private var hasSubmitted = false
	private var hasErrors = false

	private var isSubmitting by observed(false) { isSubmitting ->
		nameField.inputNode.editable = !isSubmitting
		gameSelect.disabled = isSubmitting
		submitButton.disabled = isSubmitting
	}

	var errorMessage = ""

	class SubmitError(
		val userMessage: String,
		cause: Throwable? = null,
	) : Throwable(userMessage, cause)

	override fun _ready() {
		nameField.submitted.connectLambda { submit() }
		nameField.useValue { if (hasSubmitted) validate() }

		gameSelect.itemSelected.connectLambda { validate() }
		gameSelect.guiInput.connectLambda { event ->
			if (event.isKeyPressed(Key.ENTER)) {
				submit()
			}
		}

		submitButton.pressed.connectLambda { submit() }

		populateGameSelect()
	}

	private fun validate() {
		hasErrors = false

		val name = nameField.value.trim()
		if (name.isEmpty()) {
			nameField.errorText = "Please enter a slot name"
			hasErrors = true
		} else {
			nameField.errorText = ""
		}
	}

	private fun populateGameSelect() {
		gameSelect.clear()
		for ([index, option] in gameOptions.withIndex()) {
			gameSelect.addItem(label = option.string, id = index)
		}
	}

	private fun submit() {
		hasSubmitted = true

		validate()

		if (hasErrors) return

		launch {
			isSubmitting = true

			try {
				onSubmit(
					Data(
						name = nameField.value.trim(),
						game = gameOptions[gameSelect.getSelected()],
					),
				)
// 				errorLabel.text = ""
			} catch (e: Throwable) {
				if (e is CancellationException) {
					ensureActive()
				}

// 				errorLabel.text =
// 					if (e is SubmitError) {
// 						e.userMessage
// 					} else {
// 						"Something went wrong, try again."
// 					}

				getWindow()!!.popupCenteredClamped()

				GD.printErr("Submission failed: $e")
			} finally {
				isSubmitting = false
			}
		}
	}

	data class Data(
		val name: String,
		val game: GameName,
	)
}
