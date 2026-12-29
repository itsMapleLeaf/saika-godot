package main.helpers

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

class DeferException(
	val errors: List<Exception>,
) : Exception()

class DeferScope(
	private val tasks: MutableList<() -> Unit>,
) {
	fun defer(task: () -> Unit) {
		tasks.add(task)
	}
}

inline fun <T> withDefer(crossinline block: DeferScope.() -> T): T {
	val tasks = mutableListOf<() -> Unit>()
	var bodyException: Exception? = null

	try {
		return block(DeferScope(tasks))
	} catch (e: Exception) {
		bodyException = e
	} finally {
		val errors = mutableListOf<Exception>()

		for (task in tasks.reversed()) {
			try {
				task()
			} catch (e: Exception) {
				errors.add(e)
			}
		}

		if (bodyException != null) {
			for (error in errors) bodyException.addSuppressed(error)
			throw bodyException
		}

		if (errors.isNotEmpty()) {
			throw DeferException(errors)
		}
	}

	error("Unreachable")
}

class SuspendDeferScope(
	private val tasks: MutableList<suspend () -> Unit>,
) {
	fun defer(task: suspend () -> Unit) {
		tasks.add(task)
	}
}

suspend inline fun <T> withDeferSuspending(
	crossinline block: suspend SuspendDeferScope.() -> T,
): T {
	val tasks = mutableListOf<suspend () -> Unit>()
	var bodyException: Exception? = null

	try {
		return block(SuspendDeferScope(tasks))
	} catch (e: Exception) {
		bodyException = e
	} finally {
		val errors = mutableListOf<Exception>()

		withContext(NonCancellable) {
			for (task in tasks.reversed()) {
				try {
					task()
				} catch (e: Exception) {
					errors.add(e)
				}
			}
		}

		if (bodyException != null) {
			for (error in errors) bodyException.addSuppressed(error)
			throw bodyException
		}

		if (errors.isNotEmpty()) {
			throw DeferException(errors)
		}
	}

	error("Unreachable")
}
