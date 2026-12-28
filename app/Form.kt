package app

import app.helpers.KtSignal
import app.helpers.emit
import app.helpers.ktSignal
import app.helpers.ktSignalOf
import godot.annotation.Script
import godot.api.*
import godot.extension.connectLambda
import kotlin.reflect.KMutableProperty0

@Script
class Form(
	submitButtonText: String = "Submit",
) : VBoxContainer() {
	val onSubmit = ktSignal()

	private val fieldContainer = VBoxContainer().also(::addChild)
	private val actionContainer = HBoxContainer().also(::addChild)

	private val submitButton =
		Button().apply {
			actionContainer.addChild(this)
			text = submitButtonText
			pressed.connectLambda { onSubmit.emit() }
		}

	fun <V> addField(field: FormField<V>): FormField<V> {
		fieldContainer.addChild(field.node)
		return field
	}

	fun addAction(
		label: String,
		onPressed: () -> Unit,
	) {
		actionContainer.addChild(
			Button().apply {
				text = label
				pressed.connectLambda { onPressed() }
			},
		)

		// keep the submit button at the end
		submitButton.moveToFront()
	}
}

interface FormField<V> {
	val node: Node
	var currentValue: V
	val onChange: KtSignal<V>
	val onSubmitValue: KtSignal<V>

	fun Form.bind(property: KMutableProperty0<V>) {
		currentValue = property.get()

		onChange { value ->
			property.set(value)
		}

		onSubmitValue { value ->
			property.set(value)
			onSubmit.emit()
		}
	}

	context(form: Form)
	infix fun boundTo(property: KMutableProperty0<V>) {
		form.bind(property)
	}
}

class LineEditField(
	editable: Boolean = true,
) : FormField<String> {
	override var currentValue: String
		get() = node.text
		set(value) {
			node.text = value
		}

	override val node =
		LineEdit().apply {
			this.editable = editable
		}

	override val onChange = node.ktSignalOf<String>()

	override val onSubmitValue = node.ktSignalOf<String>()

	init {
		node.textChanged.connectLambda { text -> onChange.emit(text) }
		node.textSubmitted.connectLambda { text -> onSubmitValue.emit(text) }
	}
}

fun Form.addLineEdit(editable: Boolean = true) =
	addField(
		LineEditField(
			editable = editable,
		),
	)
