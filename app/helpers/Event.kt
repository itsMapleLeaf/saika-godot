package app.helpers

typealias EventListener<T> = (T) -> Unit
typealias Unlisten = () -> Unit

interface Event<T> {
	operator fun invoke(listener: EventListener<T>): Unlisten
}

class EmittableEvent<T> : Event<T> {
	private val listeners = mutableSetOf<EventListener<T>>()

	override fun invoke(listener: EventListener<T>): Unlisten {
		listeners.add(listener)
		return { listeners.remove(listener) }
	}

	fun emit(value: T) {
		for (l in listeners) l(value)
	}
}
