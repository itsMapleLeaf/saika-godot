package app.helpers

typealias EventListener<T> = (data: T) -> Unit
typealias UnlistenFn = () -> Unit

interface Event<T> {
	fun listen(listener: EventListener<T>): UnlistenFn
}

typealias UnitEvent = Event<Unit>

class MutableEvent<T> : Event<T> {
	private val listeners = mutableSetOf<EventListener<T>>()

	override fun listen(listener: EventListener<T>): UnlistenFn {
		listeners.add(listener)
		return { listeners.remove(listener) }
	}

	fun emit(data: T) {
		for (listener in listeners) listener(data)
	}
}

fun MutableEvent<Unit>.emit() = emit(Unit)

fun <T> mutableEventOf() = MutableEvent<T>()

fun mutableEvent() = MutableEvent<Unit>()

fun <T> Event<T>.invoke(listener: EventListener<T>) = listen(listener)
