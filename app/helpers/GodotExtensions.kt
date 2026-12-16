package app.helpers

import godot.api.*
import godot.core.Key
import godot.core.asNodePath
import godot.core.asStringName
import godot.coroutines.await
import godot.coroutines.launch
import godot.extension.connectLambda
import godot.extension.getNodeAs
import godot.global.GD
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KMutableProperty1
import kotlin.reflect.KProperty

fun Number.toStringName() = toString().asStringName()

fun Number.toNodePath() = toString().asNodePath()

operator fun Node.get(index: Int) = getChild(index)

inline fun <reified T : Node> Node.ensureNode(nodePath: String): T {
	//    require(isNodeReady()) { "Attempt to get node before ready" }

	val node = getNode(nodePath) ?: error("Failed to find node at path \"$nodePath\"")
	return node as? T
		?: error(
			"Expected instance of %s, got %s".format(T::class.simpleName, node.getGodotClass()),
		)
}

inline fun <reified T : Node> Node.lazyEnsureNode(nodePath: String) =
	lazy {
		ensureNode<T>(nodePath)
	}

inline fun <V, reified N : Node> Node.nodeProperty(
	targetProperty: KMutableProperty1<N, V>,
	crossinline getNode: () -> N,
	crossinline getFallback: () -> V,
) = object : ReadWriteProperty<Node, V> {
	val targetNode
		get() = getNode()

	override fun getValue(
		thisRef: Node,
		property: KProperty<*>,
	): V =
		targetNode.let {
			targetProperty.get(it)
		} ?: getFallback()

	override fun setValue(
		thisRef: Node,
		property: KProperty<*>,
		value: V,
	) {
		targetNode.let {
			targetProperty.set(it, value)
		}
	}
}

inline fun <V, reified N : Node> Node.nodeProperty(
	targetProperty: KMutableProperty1<N, V>,
	nodePath: String,
	crossinline getFallback: () -> V,
) = nodeProperty(
	targetProperty,
	{ requireNotNull(getNodeAs(nodePath)) },
	getFallback,
)

fun <T : Node> loadSceneAs(path: String) = TypedPackedScene<T>(path)

class TypedPackedScene<T : Node>(
	val path: String,
) {
	val scene = GD.load<PackedScene>(path) ?: error("Failed to load packed scene at \"$path\"")

	fun instantiate(): T {
		val instance =
			scene.instantiate() ?: error("Failed to instantiate packed scene at \"$path\"")

		@Suppress("UNCHECKED_CAST")
		return instance as T
	}
}

open class PackedSceneCompanion<N : Node>(
	val scenePath: String,
) {
	fun loadScene(): TypedPackedScene<N> = loadSceneAs(scenePath)

	fun create(): N = loadScene().instantiate()
}

fun <T : Node> Node.getInstancePlaceholder(path: String) =
	TypedInstancePlaceholder<T>(ensureNode<InstancePlaceholder>(path))

fun <T : Node> Node.lazyInstancePlaceholder(path: String) = lazy { getInstancePlaceholder<T>(path) }

class TypedInstancePlaceholder<T>(
	val placeholder: InstancePlaceholder,
) {
	@Suppress("UNCHECKED_CAST")
	fun createInstance(): T = (placeholder.createInstance() ?: error("No instance created")) as T
}

fun Node.isEmpty() = getChildCount() == 0

class NodeGroup<T : Node>(
	val container: Node,
) {
	@Suppress("UNCHECKED_CAST")
	val children
		get() = container.getChildren().toList() as List<T>

	val childCount
		get() = container.getChildCount()

	fun add(child: T): T {
		container.addChild(child)
		return child
	}

	fun remove(child: T) {
		container.removeChild(child)
	}

	fun isEmpty(): Boolean = container.isEmpty()

	@Suppress("UNCHECKED_CAST")
	operator fun get(index: Int) = container.getChild(index) as T
}

fun <Item : Node> Node.emptyNodeGroup(): NodeGroup<Item> {
	val group = NodeGroup<Item>(Node())
	addChild(group.container)
	return group
}

fun <N : Node> Node.nodeGroupOf(atNodePath: String) = NodeGroup<N>(ensureNode(atNodePath))

fun <N : Node> Node.asGroupOf() = NodeGroup<N>(this)

fun Node.afterProcessFrame(block: suspend () -> Unit) {
	launch {
		getTree()!!.processFrame.await()
		block()
	}
}

fun Node.whenReady(block: () -> Unit) {
	if (isNodeReady()) {
		block()
	} else {
		ready.connectLambda { block() }
	}
}

fun InputEvent.isKeyPressed(key: Key) =
	this is InputEventKey &&
		keycode == key &&
		pressed && !echo

val InputEvent.keyPressed: Key?
	get() =
		if (this is InputEventKey && pressed && !echo) {
			keycode
		} else {
			null
		}
