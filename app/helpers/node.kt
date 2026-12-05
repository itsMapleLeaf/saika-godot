package app.helpers

import godot.api.CanvasItem
import godot.api.InstancePlaceholder
import godot.api.Node

inline fun <reified T : Node> Node.ensureNode(nodePath: String): T {
    require(isNodeReady()) { "Attempt to get node before ready" }

    val node = getNode(nodePath) ?: error("Failed to find node at path \"$nodePath\"")
    return node as? T ?: error(
        "Expected instance of %s, got %s".format(T::class.simpleName, node.getGodotClass())
    )
}

inline fun <reified T : Node> Node.lazyNode(nodePath: String) =
    lazy { ensureNode<T>(nodePath) }


fun Node.replaceChildren(
    newChildren: Iterable<Node>,
    removePlaceholders: Boolean = false,
) {
    getChildren().forEach {
        if (it !is InstancePlaceholder || removePlaceholders) {
            it.queueFree()
        }
    }
    newChildren.forEach(::addChild)
}

fun <T> Node.mapToChildren(
    iterable: Iterable<T>,
    removePlaceholders: Boolean = false,
    toChild: (T) -> Node,
) {
    replaceChildren(
        iterable.map(toChild),
        removePlaceholders,
    )
}


class VisibleSwitch(vararg val nodes: CanvasItem) {
    fun showOnly(shownNode: CanvasItem) {
        for (node in nodes) {
            node.visible = shownNode == node
        }
    }
}
