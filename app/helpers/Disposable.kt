package app.helpers

interface Disposable {
	typealias Task = () -> Unit

	fun onDispose(task: Task)

	fun dispose()
}

open class DisposableBase : Disposable {
	private val tasksOnDispose = mutableListOf<Disposable.Task>()
	private var disposed = false

	override fun onDispose(task: Disposable.Task) {
		tasksOnDispose.add(task)
	}

	override fun dispose() {
		if (disposed) return
		disposed = true
		for (task in tasksOnDispose.reversed()) {
			task()
		}
	}
}

class DisposableList<T : Disposable>(
	private val source: MutableList<T> = mutableListOf(),
) : List<T> by source {
	fun add(element: T): T {
		source.add(element)
		element.onDispose { remove(element) }
		return element
	}

	fun remove(element: T) {
		element.dispose()
		source.remove(element)
	}

	fun clear() {
		for (element in source) element.dispose()
		source.clear()
	}

	override fun toString() = source.toString()
}

fun <T : Disposable> disposableListOf() = DisposableList<T>()

fun <T : Disposable> Disposable.disposableListOf(): DisposableList<T> {
	val list = DisposableList<T>()
	onDispose { list.clear() }
	return list
}
