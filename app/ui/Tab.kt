package app.ui

import app.helpers.loadSceneAs
import godot.api.Control
import godot.core.Signal0

private val scene by lazy {
	loadSceneAs<Control>("uid://bep7uu8jr50og")
}

class Tab(
	val node: Control = scene.instantiate(),
) {
	val activate = node.Signal0("activate")
	val close = node.Signal0("close")

	var title: String
		get() = node.get("title") as String
		set(value) {
			node.set("title", value)
		}

	var active: Boolean
		get() = node.get("active") as Boolean
		set(value) {
			node.set("active", value)
		}

	var closeable: Boolean
		get() = node.get("closeable") as Boolean
		set(value) {
			node.set("closeable", value)
		}
}
