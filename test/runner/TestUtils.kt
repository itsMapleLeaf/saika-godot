package test.runner

import app.helpers.getNodeChecked
import godot.api.Button
import godot.api.LineEdit
import godot.api.Node
import godot.coroutines.await
import kotlinx.coroutines.withTimeout
import kotlin.time.Duration.Companion.seconds

fun LineEdit.enterText(value: String) {
	assert(editable) { "LineEdit is read-only" }
	text = value
	textChanged.emit(value)
}

fun Button.press() {
	assert(isInsideTree()) { "Button is not in tree" }
	assert(visible) { "Button is not visible" }
	assert(!disabled) { "Button is disabled" }
	pressed.emit()
}

suspend inline fun <reified N : Node> Node.waitFor(path: String): N {
	val tree = checkNotNull(getTree())
	return withTimeout(1.seconds) {
		while (!hasNode(path)) {
			tree.processFrame.await()
		}
		return@withTimeout getNodeChecked<N>(path)
	}
}
