package main.helpers

typealias EventListener<T> = (data: T) -> Unit
typealias UnlistenFn = () -> Unit

interface Event<T> {
	fun listen(listener: EventListener<T>): UnlistenFn

	operator fun invoke(listener: EventListener<T>) = listen(listener)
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

class Observable<T>(
	initialValue: T,
	handleChange: EventListener<T>? = null,
) {
	val onChange: Event<T>
		field = mutableEventOf()

	var value = initialValue
		set(value) {
			field = value
			onChange.emit(value)
		}

	init {
		if (handleChange != null) onChange(handleChange)
	}
}

fun <T> observableOf(
	initialValue: T,
	handleChange: EventListener<T>? = null,
) = Observable(initialValue, handleChange)
