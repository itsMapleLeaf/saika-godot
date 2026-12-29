package main.ui

import godot.api.Control
import godot.api.Label
import godot.api.LineEdit
import godot.api.Node
import godot.core.HorizontalAlignment
import godot.core.Signal1
import godot.extension.connectLambda
import main.helpers.ensureNode

class FormField(
	val control: Control,
) {
	val changed
		get() = control.Signal1<String>("input_text_changed")

	val submitted
		get() = control.Signal1<String>("submitted")

	var labelText
		get() = control.get("label_text") as String
		set(value) = control.set("label_text", value)

	var inputText
		get() = control.get("input_text") as String
		set(value) = control.set("input_text", value)

	var inputPlaceholder
		get() = control.get("input_placeholder") as String
		set(value) = control.set("input_placeholder", value)

	var inputAlignment
		get() = control.get("input_alignment") as HorizontalAlignment
		set(value) = control.set("input_alignment", value)

	var inputIsSecret
		get() = control.get("input_is_secret") as Boolean
		set(value) = control.set("input_is_secret", value)

	// alias
	var value by ::inputText

	var errorText
		get() = control.get("error_text") as String
		set(value) = control.set("error_text", value)

	val inputNode
		get() = control.get("_input") as LineEdit

	val labelNode
		get() = control.get("label") as Label

	fun useValue(fn: (String) -> Unit) {
		fn(value)
		changed.connectLambda { value -> fn(value) }
	}
}

fun Node.getFormField(nodePath: String) =
	FormField(ensureNode<Control>(nodePath))
