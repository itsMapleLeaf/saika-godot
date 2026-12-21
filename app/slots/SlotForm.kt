package app.slots

import app.archipelago.GameName
import app.helpers.PackedSceneCompanion
import app.helpers.ensureNode
import app.helpers.isKeyPressed
import app.ui.getFormField
import godot.annotation.Script
import godot.api.Button
import godot.api.Control
import godot.api.OptionButton
import godot.core.Key
import godot.coroutines.launch
import godot.extension.connectLambda

@Script
class SlotForm : Control() {
	companion object : PackedSceneCompanion<SlotForm>("uid://c22phusepa6af")

	var onSubmit: suspend (Data) -> Unit = {}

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

	private var hasSubmitted = false
	private var hasErrors = false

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
			onSubmit(
				Data(
					name = nameField.value.trim(),
					game = gameOptions[gameSelect.getSelected()],
				),
			)
		}
	}

	data class Data(
		val name: String,
		val game: GameName,
	)
}
