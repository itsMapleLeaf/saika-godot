package app.components

import godot.api.Control
import godot.core.Signal1

@JvmInline
value class FormField(val control: Control) {
    @Suppress("UNCHECKED_CAST")
    val inputTextChanged
        get() = control.get("input_text_changed") as Signal1<String>

    var labelText
        get() = control.get("label_text") as String
        set(value) = control.set("label_text", value)

    var inputText
        get() = control.get("input_text") as String
        set(value) = control.set("input_text", value)

    var inputPlaceholder
        get() = control.get("input_placeholder") as String
        set(value) = control.set("input_placeholder", value)
}
