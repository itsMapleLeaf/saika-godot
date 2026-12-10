package app.helpers

import godot.api.Node

class NodeListRenderer<I, N : Node>(
    val container: Node,
    val keyOf: (I) -> ItemKey,
    val createNode: (item: I) -> N,
    val updateNode: (item: I, node: N) -> Unit,
) {
    typealias ItemKey = Any

    private val itemNodes = mutableMapOf<ItemKey, N>()

    fun render(snapshot: Iterable<I>) {
        val uncheckedKeys = snapshot.map { keyOf(it) }.toMutableSet()

        for ((snapshotIndex, item) in snapshot.withIndex()) {
            val key = keyOf(item)

            uncheckedKeys.remove(key)

            val node =
                when (val current = itemNodes[key]) {
                    null ->
                        createNode(item).also { node ->
                            itemNodes[key] = node
                            container.addChild(node)
                        }

                    else -> current
                }

            updateNode(item, node)

            val currentIndex = node.getIndex()
            if (currentIndex != snapshotIndex) {
                container.moveChild(node, snapshotIndex)
            }
        }

        for (key in uncheckedKeys) {
            itemNodes.remove(key)?.queueFree()
        }
    }
}
