package app.helpers

import godot.api.CanvasItem
import godot.api.InstancePlaceholder
import godot.api.Node
import godot.extension.getNodeAs
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KMutableProperty1
import kotlin.reflect.KProperty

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


inline fun <V, reified N : Node> Node.nodeProperty(
	nodePath: String,
	targetProperty: KMutableProperty1<N, V>,
	crossinline getFallback: () -> V,
) =
	object : ReadWriteProperty<Node, V> {
		val targetNode get() = getNodeAs<N>(nodePath)

		override fun getValue(thisRef: Node, property: KProperty<*>): V {
			return targetNode?.let { targetProperty.get(it) } ?: getFallback()
		}

		override fun setValue(thisRef: Node, property: KProperty<*>, value: V) {
			targetNode?.let {
				targetProperty.set(it, value)
			}
		}
	}
