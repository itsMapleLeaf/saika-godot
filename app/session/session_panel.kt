package app.session

import app.helpers.PackedSceneCompanion
import app.helpers.ensureNode
import godot.annotation.Script
import godot.api.CheckBox
import godot.api.Control
import godot.api.Label
import godot.api.Node


@Script
class SessionPanel : Control() {
    private val items by lazy {
        NodeListRenderer<Session.Item, Label>(
            ensureNode<Control>("%Items"),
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
        NodeListRenderer<Session.Location, CheckBox>(
            ensureNode<Control>("%Locations"),
            createNode = { CheckBox() },
            updateNode = { item, node ->
                node.text = item.name
                node.setPressedNoSignal(item.checked)
            },
        )
    }

    fun render(session: Session) {
        items.render(session.items)
        locations.render(session.locations)
    }

    private class NodeListRenderer<V, N : Node>(
        val container: Node,
        val createNode: (value: V) -> N,
        val updateNode: (value: V, node: N) -> Unit,
    ) {
        val itemNodes = mutableMapOf<Any, N>()

        fun render(entries: Map<*, V>) {
            val uncheckedItems = itemNodes.keys.toMutableSet()

            for ((key, value) in entries) {
                uncheckedItems.remove(key)

                var isNew = false
                val node = itemNodes.getOrPut(key!!) {
                    isNew = true
                    createNode(value)
                }

                if (isNew) {
                    container.addChild(node)
                }

                updateNode(value, node)
            }

            for (item in uncheckedItems) {
                itemNodes[item]?.queueFree()
                itemNodes.remove(item)
            }
        }
    }


    companion object : PackedSceneCompanion<SessionPanel>("uid://dxtj8fr33ld78")
}
