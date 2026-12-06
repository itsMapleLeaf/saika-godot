package app.components

import godot.api.Control
import godot.core.Signal1

@JvmInline
value class FormField(val control: Control) {
    val inputTextChanged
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
}
