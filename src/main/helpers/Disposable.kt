package main.helpers

interface Disposable {
	typealias Task = () -> Unit

	fun onDispose(task: Task)

	fun dispose()
}

open class DisposableBase : Disposable {
	private val tasksOnDispose = mutableListOf<Disposable.Task>()
	private var disposed = false

	override fun onDispose(task: Disposable.Task) {
		if (disposed) task() else tasksOnDispose.add(task)
	}

	override fun dispose() {
		if (disposed) return
		disposed = true
		val tasks = tasksOnDispose.reversed()
		tasksOnDispose.clear()
		tasks.runCleanup { it() }
	}
}

class DisposableList<T : Disposable>(
	private val source: MutableList<T> = mutableListOf(),
) : List<T> by source {
	fun add(element: T): T {
		source.add(element)
		element.onDispose { source.remove(element) }
		return element
	}

	fun remove(element: T) {
		if (source.remove(element)) element.dispose()
	}

	fun clear() {
		val elements = source.toList()
		source.clear()
		elements.runCleanup { it.dispose() }
	}

	override fun toString() = source.toString()
}

private inline fun <T> Iterable<T>.runCleanup(cleanup: (T) -> Unit) {
	var failure: Throwable? = null
	for (element in this) {
		try {
			cleanup(element)
		} catch (error: Throwable) {
			val firstFailure = failure
			if (firstFailure == null) {
				failure = error
			} else {
				firstFailure.addSuppressed(error)
			}
		}
	}
	if (failure != null) throw failure
}

fun <T : Disposable> disposableListOf() = DisposableList<T>()

fun <T : Disposable> Disposable.disposableListOf(): DisposableList<T> {
	val list = DisposableList<T>()
	onDispose { list.clear() }
	return list
}
