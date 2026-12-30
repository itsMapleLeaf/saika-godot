package app

import app.helpers.KtSignal
import app.helpers.bindTo
import app.helpers.ktSignalOf
import app.helpers.whenReady
import godot.annotation.Script
import godot.api.*
import godot.core.asStringName
import godot.coroutines.async
import godot.coroutines.launch
import godot.extension.connectLambda
import godot.global.GD
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlin.reflect.KMutableProperty0

@Script
class Form(
	submitButtonText: String = "Submit",
	private val submitHandler: SubmitHandler,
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
				submit()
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

	fun submit() {
		submitHandler.handleSubmit(this)
	}

	companion {
		context(node: Node)
		fun <Result> asyncSubmitHandler(
			doSubmit: suspend () -> Result,
			afterSubmit: (result: Result) -> Unit,
		) = object : SubmitHandler {
			override fun handleSubmit(form: Form) {
				form.pending.value = true

				val deferred = node.async { doSubmit() }

				deferred.invokeOnCompletion { ex ->
					form.pending.value = false

					if (ex != null) {
						GD.printErr("Submission failed: $ex")
					} else {
						@OptIn(ExperimentalCoroutinesApi::class)
						afterSubmit(deferred.getCompleted())
					}
				}
			}
		}
	}

	interface SubmitHandler {
		fun handleSubmit(form: Form)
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
			submit()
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
