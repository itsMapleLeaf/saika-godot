package app.components

import godot.annotation.Script
import godot.api.Control
import godot.api.InputEvent

@Script
class DialogOverlay : Control() {
    fun dismiss() {
        hide()
    }

    override fun _ready() {
        hide()
    }

    override fun _unhandledKeyInput(event: InputEvent) {
        if (visible && event.isActionPressed("ui_cancel")) {
            getViewport()!!.setInputAsHandled()
            dismiss()
        }
    }
}
