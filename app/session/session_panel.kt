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
        items.render(session.receivedItems)
        locations.render(session.locations)
    }

    private class NodeListRenderer<I, N : Node>(
        val container: Node,
        val createNode: (item: I) -> N,
        val updateNode: (item: I, node: N) -> Unit,
    ) {
        val itemNodes = mutableMapOf<I, N>()

        fun render(items: Iterable<I>) {
            val uncheckedItems = itemNodes.keys.toMutableSet()

            for (item in items) {
                uncheckedItems.remove(item)

                var isNew = false
                val node = itemNodes.getOrPut(item) {
                    isNew = true
                    createNode(item)
                }

                if (isNew) {
                    container.addChild(node)
                }

                updateNode(item, node)
            }

            for (item in uncheckedItems) {
                itemNodes[item]?.queueFree()
                itemNodes.remove(item)
            }
        }
    }


    companion object : PackedSceneCompanion<SessionPanel>("uid://dxtj8fr33ld78")
}
