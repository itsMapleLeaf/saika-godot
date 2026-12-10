package app.helpers

import godot.api.InstancePlaceholder
import godot.api.Node
import godot.api.PackedScene
import godot.core.asNodePath
import godot.core.asStringName
import godot.extension.getNodeAs
import godot.global.GD
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KMutableProperty1
import kotlin.reflect.KProperty

fun Number.toStringName() = toString().asStringName()

fun Number.toNodePath() = toString().asNodePath()

inline fun <reified T : Node> Node.ensureNode(nodePath: String): T {
    require(isNodeReady()) { "Attempt to get node before ready" }

    val node = getNode(nodePath) ?: error("Failed to find node at path \"$nodePath\"")
    return node as? T
        ?: error(
            "Expected instance of %s, got %s".format(T::class.simpleName, node.getGodotClass()),
        )
}

inline fun <reified T : Node> Node.lazyNode(nodePath: String) = lazy { ensureNode<T>(nodePath) }

inline fun <V, reified N : Node> Node.nodeProperty(
    nodePath: String,
    targetProperty: KMutableProperty1<N, V>,
    crossinline getFallback: () -> V,
) =
    object : ReadWriteProperty<Node, V> {
        val targetNode
            get() = getNodeAs<N>(nodePath)

        override fun getValue(thisRef: Node, property: KProperty<*>): V {
            return targetNode?.let { targetProperty.get(it) } ?: getFallback()
        }

        override fun setValue(thisRef: Node, property: KProperty<*>, value: V) {
            targetNode?.let {
                targetProperty.set(it, value)
            }
        }
    }

fun <T : Node> loadSceneAs(path: String) = TypedPackedScene<T>(path)

class TypedPackedScene<T : Node>(val path: String) {
    val scene = GD.load<PackedScene>(path) ?: error("Failed to load packed scene at \"$path\"")

    fun instantiate(): T {
        val instance =
            scene.instantiate() ?: error("Failed to instantiate packed scene at \"$path\"")

        @Suppress("UNCHECKED_CAST")
        return instance as T
    }
}

open class PackedSceneCompanion<N : Node>(val scenePath: String) {
    fun loadScene(): TypedPackedScene<N> = loadSceneAs(scenePath)

    fun create(): N = loadScene().instantiate()
}

fun <T : Node> Node.getInstancePlaceholder(path: String) =
    TypedInstancePlaceholder<T>(ensureNode<InstancePlaceholder>(path))

fun <T : Node> Node.lazyInstancePlaceholder(path: String) = lazy { getInstancePlaceholder<T>(path) }

class TypedInstancePlaceholder<T>(val placeholder: InstancePlaceholder) {
    @Suppress("UNCHECKED_CAST")
    fun createInstance(): T = (placeholder.createInstance() ?: error("No instance created")) as T
}
