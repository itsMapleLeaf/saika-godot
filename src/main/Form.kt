package main

import godot.annotation.Script
import godot.api.*
import godot.core.asStringName
import godot.coroutines.launch
import godot.extension.connectLambda
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import main.helpers.KtSignal
import main.helpers.bindTo
import main.helpers.ktSignalOf
import main.helpers.whenReady
import kotlin.reflect.KMutableProperty0

@Script
class Form(
	submitButtonText: String = "Submit",
	private val handleSubmit: suspend () -> Unit,
) : VBoxContainer() {
	var pending = MutableStateFlow(false)

	private val fieldContainer = VBoxContainer().also(::addChild)
	private val actionContainer = HBoxContainer().also(::addChild)

	private val submitButton =
		Button().apply {
			actionContainer.addChild(this)
			text = submitButtonText
			name = (submitButtonText.replace(" ", "") + "Button").asStringName()
			pressed.connectLambda {
				launch { submit() }
			}
		}

	override fun _ready() {
		for (control in fieldContainer.getChildren() + submitButton) {
			control.owner = getParent()
			control.uniqueNameInOwner = true
		}

		launch {
			pending.bindTo(submitButton::disabled)
		}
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

	suspend fun submit() {
		pending.value = true
		try {
			handleSubmit()
		} finally {
			pending.value = false
		}
	}
}

interface FormField<V> {
	val node: Node
	var currentValue: V
	val onChange: KtSignal<V>
	val onSubmitValue: KtSignal<V>

	fun Form.bind(property: KMutableProperty0<V>) {
		node.name =
			(property.name.replaceFirstChar { it.uppercase() } + "Input").asStringName()
		currentValue = property.get()

		onChange { value ->
			property.set(value)
		}

		onSubmitValue { value ->
			property.set(value)
			launch { submit() }
		}
	}

	context(form: Form)
	infix fun boundTo(property: KMutableProperty0<V>) {
		form.bind(property)
	}
}

fun Form.addLineEdit(editable: Boolean = true) =
	addField(
		LineEditField(this, editable = editable),
	)

class LineEditField(
	val form: Form,
	val editable: Boolean = true,
) : FormField<String> {
	override val node =
		LineEdit().apply {
			editable = this@LineEditField.editable
			whenReady {
				if (this@LineEditField.editable) {
					form.pending.map(Boolean::not).bindTo(::editable)
				}
			}
		}

	override var currentValue: String
		get() = node.text
		set(value) {
			node.text = value
		}

	override val onChange = node.ktSignalOf<String>()

	override val onSubmitValue = node.ktSignalOf<String>()

	init {
		node.textChanged.connectLambda { text -> onChange.emit(text) }
		node.textSubmitted.connectLambda { text -> onSubmitValue.emit(text) }
	}
}
