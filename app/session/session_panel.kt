package app.session

import app.helpers.NodeListRenderer
import app.helpers.PackedSceneCompanion
import app.helpers.ensureNode
import godot.annotation.Script
import godot.api.CheckBox
import godot.api.Control
import godot.api.Label
import godot.api.RichTextLabel
import godot.core.VerticalAlignment


@Script
class SessionPanel : Control() {
    companion object : PackedSceneCompanion<SessionPanel>("uid://dxtj8fr33ld78")

    private val items by lazy {
        NodeListRenderer(
            ensureNode("%Items"),
            keyOf = Session.Item::id,
            createNode = { Label() },
            updateNode = { item, node ->
                node.text = item.name
                if (item.count > 1) {
                    node.text += " (x${item.count})"
                }
            },
        )
    }

    private val locations by lazy {
        NodeListRenderer(
            ensureNode("%Locations"),
            keyOf = Session.Location::id,
            createNode = { CheckBox() },
            updateNode = { item, node ->
                node.text = item.name
                node.setPressedNoSignal(item.checked)
            },
        )
    }

    private val messages by lazy {
        NodeListRenderer(
            ensureNode("%Messages"),
            keyOf = Session.Message::id,
            createNode = {
                RichTextLabel().apply {
                    bbcodeEnabled = true
                    fitContent = true
                    scrollActive = false
                    verticalAlignment = VerticalAlignment.CENTER
                }
            },
            updateNode = { message, node ->
                node.text = message.text
            },
        )
    }

    fun render(session: Session) {
        items.render(session.items.values.sortedBy { it.name.lowercase() })
        locations.render(session.locations.values.sortedBy { it.name.lowercase() })
        messages.render(session.messages)
    }
}
