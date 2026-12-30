package tests

import godot.api.Button
import godot.api.CanvasItem
import godot.api.LineEdit
import godot.api.Node
import godot.coroutines.awaitNextFrame
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

fun LineEdit.enterText(value: String) {
	check(editable) { "LineEdit is read-only" }
	text = value
	textChanged.emit(value)
}

fun Button.press() {
	check(isInsideTree()) { "Button is not in tree" }
	check(visible) { "Button is not visible" }
	check(!disabled) { "Button is disabled" }
	pressed.emit()
}

/**
 * Usage:
 * ```kt
 * // Wait until an input is editable, then return it
 * waitFor {
 *    val input = getNodeAs<LineEdit>("%SomeInput")
 *    if (input.editable) found(input) else null
 * }
 * ```
 */
suspend inline fun <T> waitFor(
	timeout: Duration = 5.seconds,
	noinline block: WaitForScope.() -> WaitForScope.Found<T>?,
): T =
	withTimeoutOrNull(timeout) {
		var found: WaitForScope.Found<T>?
		do {
			found = block(WaitForScope())
			if (found == null) awaitNextFrame()
		} while (found == null)
		found.result
	} ?: throw AssertionError("Timed out after $timeout")

class WaitForScope {
	data class Found<T>(
		val result: T,
	)

	fun <T> found(result: T): Found<T> = Found(result)
}

suspend inline fun <reified N : Node> Node.waitForNode(
	path: String,
	timeout: Duration = 5.seconds,
): N =
	waitFor(timeout) {
		if (!hasNode(path)) return@waitFor null
		val node = getNode(path)
		if (node is N) found(node) else null
	}

fun CanvasItem.assertVisibleInTree() =
	assertTrue(
		isVisibleInTree(),
		"Assertion failed: Node at ${getPath()} is not visible in tree",
	)

fun Node.assertHasNode(path: String) =
	assertTrue(
		hasNode(path),
		"""Node not found at "$path". Available nodes:
		${getTreeString()}
		""".trimMargin(),
	)
