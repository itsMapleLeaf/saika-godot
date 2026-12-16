package app.servers

import app.helpers.PackedSceneCompanion
import app.helpers.lazyEnsureNode
import godot.annotation.Script
import godot.api.Control
import godot.api.Label

@Script
class ServerNavItem : Control() {
	companion object : PackedSceneCompanion<ServerNavItem>("uid://bcmbghm0j70q4")

	val headingLabel by lazyEnsureNode<Label>("%Heading")
	val itemListContainer by lazyEnsureNode<Control>("%Items")

	fun addItem(item: Control) {
		itemListContainer.addChild(item)
	}
}
