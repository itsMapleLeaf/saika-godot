package main.testing

import godot.api.Button
import godot.api.LineEdit
import godot.api.Node
import godot.coroutines.await
import kotlinx.coroutines.withTimeoutOrNull
import main.helpers.getNodeChecked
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

suspend inline fun <reified N : Node> Node.waitFor(path: String): N {
	val tree = checkNotNull(getTree())

	val node =
		withTimeoutOrNull(1.seconds) {
			while (!hasNode(path)) {
				tree.processFrame.await()
			}
			getNodeChecked<N>(path)
		}

	return node
		?: throw IllegalStateException("Timed out waiting for node at path \"$path\"")
}
