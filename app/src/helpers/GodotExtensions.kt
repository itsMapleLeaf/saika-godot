package app.helpers

import godot.api.*
import godot.core.Key
import godot.core.asCallable
import godot.core.asNodePath
import godot.core.asStringName
import godot.coroutines.GodotDispatchers
import godot.coroutines.await
import godot.coroutines.launch
import godot.extension.connectLambda
import godot.extension.getNodeAs
import godot.global.GD
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KMutableProperty0
import kotlin.reflect.KMutableProperty1
import kotlin.reflect.KProperty

fun Number.toStringName() = toString().asStringName()

fun Number.toNodePath() = toString().asNodePath()

operator fun Node.get(index: Int) = getChild(index)

inline fun <reified T : Node> Node.ensureNode(nodePath: String): T {
	//    require(isNodeReady()) { "Attempt to get node before ready" }

	val node =
		getNode(nodePath) ?: error("Failed to find node at path \"$nodePath\"")
	return node as? T
		?: error(
			"Expected instance of %s, got %s"
				.format(T::class.simpleName, node.getGodotClass()),
		)
}

inline fun <reified N : Node> Node.getNodeChecked(path: String): N {
	val node =
		getNode(path).checkNotNull {
			"Failed to find node at path \"$path\""
		}

	check(node is N) {
		"""
		Expected node at path "$path" to be "${N::class.simpleName}",
		found "${node::class.simpleName}"
		""".trimIndent()
	}

	return node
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
	{ requireNotNull(getNodeAs<N>(nodePath)) },
	getFallback,
)

fun <T : Node> loadSceneAs(path: String) = TypedPackedScene<T>(path)

class TypedPackedScene<T : Node>(
	val path: String,
) {
	val scene =
		GD.load<PackedScene>(path)
			?: error("Failed to load packed scene at \"$path\"")

	fun instantiate(): T {
		val instance =
			scene.instantiate()
				?: error("Failed to instantiate packed scene at \"$path\"")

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

fun <T : Node> Node.lazyInstancePlaceholder(path: String) =
	lazy { getInstancePlaceholder<T>(path) }

class TypedInstancePlaceholder<T>(
	val placeholder: InstancePlaceholder,
) {
	@Suppress("UNCHECKED_CAST")
	fun createInstance(): T =
		(placeholder.createInstance() ?: error("No instance created")) as T
}

fun Node.isEmpty() = getChildCount() == 0

class GroupNode<Child : Node>(
	val container: Node,
	val childClass: Class<Child>,
) {
	val children
		get() = container.getChildren().map(childClass::cast)

	val childCount
		get() = container.getChildCount()

	val size get() = childCount // alias

	fun add(child: Child): Child {
		container.addChild(child)
		return child
	}

	fun remove(child: Child) {
		container.removeChild(child)
	}

	fun isEmpty(): Boolean = container.isEmpty()

	operator fun get(index: Int): Child? =
		container.getChild(index)?.let(childClass::cast)
}

inline fun <reified Child : Node> Node.asGroupOf() =
	GroupNode(this, Child::class.java)

fun Node.afterProcessFrame(block: suspend () -> Unit) {
	launch {
		getTree().checkNotNull().processFrame.await()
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

typealias KtSignalCallback<Data> = (Data) -> Unit
typealias KtSignalUnlisten = () -> Unit

/**
 * Simple replacement for Godot signals,
 * which don't support Kotlin native objects and structures
 */
class KtSignal<Data>(
	owner: Node,
) {
	private val callbacks = mutableSetOf<KtSignalCallback<Data>>()

	init {
		owner.treeExited.connectLambda {
			callbacks.clear()
		}
	}

	fun listenUnbound(listener: KtSignalCallback<Data>): KtSignalUnlisten {
		callbacks.add(listener)
		return { callbacks.remove(listener) }
	}

	fun bindTo(
		listener: Node,
		callback: KtSignalCallback<Data>,
	): KtSignalUnlisten {
		val dispose = listenUnbound(callback)
		listener.treeExiting.connect(dispose.asCallable())
		return dispose
	}

	context(listener: Node)
	fun listen(callback: KtSignalCallback<Data>): KtSignalUnlisten =
		bindTo(
			listener,
			callback,
		)

	context(node: Node)
	operator fun invoke(listener: KtSignalCallback<Data>): KtSignalUnlisten =
		listen(listener)

	fun emit(data: Data) {
		for (fn in callbacks) fn(data)
	}
}

fun <Data> Node.ktSignalOf() = KtSignal<Data>(this)

fun Node.ktSignal() = KtSignal<Unit>(this)

fun KtSignal<Unit>.emit() = emit(Unit)

fun <T> Node.listenTo(
	signal: KtSignal<T>,
	callback: KtSignalCallback<T>,
): KtSignalUnlisten = signal.bindTo(this, callback)

@Suppress("DeprecatedCallableAddReplaceWith")
@Deprecated("Use syncProp instead")
context(node: Node)
fun <T> Flow<T>.bindTo(property: KMutableProperty0<T>) =
	node.launch {
		collect { property.set(it) }
	}

@Suppress("DeprecatedCallableAddReplaceWith")
@Deprecated("Use syncProp instead")
context(node: Node)
inline fun <In, Out> Flow<In>.bindTo(
	property: KMutableProperty0<Out>,
	crossinline transform: suspend (In) -> Out,
) = map(transform).bindTo(property)

fun <T> Node.syncProp(
	source: Flow<T>,
	destination: KMutableProperty0<T>,
) = launch {
	source.collect { destination.set(it) }
}

inline fun <In, Out> Node.syncProp(
	source: Flow<In>,
	destination: KMutableProperty0<Out>,
	crossinline transform: suspend (In) -> Out,
) = launch {
	source.map(transform).collect { destination.set(it) }
}

fun Node.launchDeferred(block: suspend () -> Unit) =
	launch(GodotDispatchers.MainThreadDeferred) { block() }
