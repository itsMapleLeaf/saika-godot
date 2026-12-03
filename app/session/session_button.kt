package app.session

import app.helpers.PackedSceneCompanion
import app.helpers.ensureNode
import godot.annotation.Export
import godot.annotation.Script
import godot.annotation.Tool
import godot.api.Button
import godot.api.Control
import godot.api.InputEvent
import godot.api.Label
import godot.core.Color
import godot.core.signal0
import godot.extension.connectLambda

@Script
@Tool
class SessionButton : Control() {
    companion object : PackedSceneCompanion<SessionButton>("uid://88e2icnyd2co")

    val activate by signal0()
    val close by signal0()

    @Export
    var nameText = ""
        set(value) {
            field = value
            render()
        }

    @Export
    var active = false
        set(value) {
            field = value
            render()
        }

    private var isHovered = false

    private val activateButton by lazy { ensureNode<Button>("%ActivateButton") }
    private val closeButton by lazy { ensureNode<Button>("%CloseButton") }
    private val nameLabel by lazy { ensureNode<Label>("%NameLabel") }

    override fun _ready() {
        activateButton.pressed.connectLambda { activate.emit() }

        activateButton.mouseEntered.connectLambda {
            isHovered = true
            render()
        }

        activateButton.mouseExited.connectLambda {
            isHovered = false
            render()
        }

        closeButton.pressed.connectLambda {
            close.emit()
        }

        render()
    }

    override fun _guiInput(event: InputEvent) {
    }

    private fun render() {
        if (!isNodeReady()) return

        nameLabel.text = nameText
        closeButton.visible = active

        modulate = when {
            active -> Color.white
            isHovered -> Color.white.darkened(0.3)
            else -> Color.white.darkened(0.5)
        }
    }
}
