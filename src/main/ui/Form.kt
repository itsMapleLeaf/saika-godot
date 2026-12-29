package main.ui

import godot.api.Control
import godot.api.Node
import godot.api.VBoxContainer
import godot.core.Dictionary
import godot.core.HorizontalAlignment
import godot.core.signal1
import main.helpers.loadSceneAs
import main.helpers.whenReady
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

private val formFieldScene = loadSceneAs<Control>("uid://caed6g1oksc2y")

open class Form : VBoxContainer() {
	val submit by signal1<Dictionary<String, String>>()

	private val fields = mutableMapOf<String, String>()

	fun field(
		label: String,
		placeholder: String = "",
		alignment: HorizontalAlignment = HorizontalAlignment.LEFT,
		initialText: String = "",
	): ReadWriteProperty<Node, FormField> {
		whenReady {
			val field = FormField(formFieldScene.instantiate())
			field.labelText = label
			field.inputPlaceholder = placeholder
			field.inputText = initialText
			field.inputAlignment = alignment
			addChild(field.control)
		}

		return object : ReadWriteProperty<Node, FormField> {
			override fun getValue(
				thisRef: Node,
				property: KProperty<*>,
			): FormField {
				TODO("Not yet implemented")
			}

			override fun setValue(
				thisRef: Node,
				property: KProperty<*>,
				value: FormField,
			) {
				TODO("Not yet implemented")
			}
		}
	}
}
